package com.ais.vehiclediagnostics.data.ai.local

import android.content.Context
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

sealed interface LocalEngineState {
    data object Unloaded : LocalEngineState
    data object Loading : LocalEngineState
    data class Ready(val backend: String) : LocalEngineState
    data class Failed(val message: String) : LocalEngineState
}

/**
 * On-device ORION via LiteRT-LM. One single-thread executor owns the
 * Engine + Conversation (per Google's guide); init off the main thread;
 * GPU first, CPU fallback once, then honest error. Lazy: nothing loads
 * until the first local reply is requested. Unload frees ~1 GB RAM.
 */
@Singleton
class LocalAiEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val modelManager: LocalModelManager
) {
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "orion-local-ai").apply { isDaemon = true }
    }
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)
    private val mutex = Mutex()

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var conversationKey: String? = null

    private val _state = MutableStateFlow<LocalEngineState>(LocalEngineState.Unloaded)
    val state: StateFlow<LocalEngineState> = _state.asStateFlow()

    fun isReady(): Boolean = _state.value is LocalEngineState.Ready

    /** Why local cannot run right now, or null if it can. */
    fun unavailableReason(): String? = when {
        !modelManager.isInstalled() ->
            "Local ORION model is not downloaded yet. Download it in Settings, ORION AI."
        !modelManager.deviceMeetsRamGate() ->
            "This phone has under 6 GB RAM, so local ORION stays off to protect the app. Cloud ORION still works."
        else -> null
    }

    private suspend fun ensureEngine(): Engine = mutex.withLock {
        engine?.let { if (it.isInitialized()) return it }
        unavailableReason()?.let { throw IllegalStateException(it) }
        _state.value = LocalEngineState.Loading
        val cacheDir = File(context.cacheDir, "litertlm").apply { mkdirs() }.absolutePath
        var lastError: Throwable? = null
        for ((name, backend) in listOf("GPU" to Backend.GPU(), "CPU" to Backend.CPU())) {
            try {
                val candidate = Engine(
                    EngineConfig(
                        modelPath = modelManager.modelFile.absolutePath,
                        backend = backend,
                        maxNumTokens = LocalAiSpec.CONTEXT_TOKENS,
                        cacheDir = cacheDir
                    )
                )
                withContext(dispatcher) { candidate.initialize() }
                engine = candidate
                _state.value = LocalEngineState.Ready(name)
                return candidate
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Native OOM / UnsatisfiedLinkError are Errors, not Exceptions.
                lastError = e
            }
        }
        _state.value = LocalEngineState.Failed(
            "Local ORION could not load on this phone (${lastError?.message ?: "unknown error"})."
        )
        throw IllegalStateException(
            "Local ORION could not load on this phone. Cloud ORION still works."
        )
    }

    /**
     * Stream a local reply. History is trimmed to the last 8 short
     * exchanges so system prompt + history + answer fit 4096 tokens.
     * A fresh Conversation is seeded per thread key so switching
     * cars/engines keeps continuity without leaking between VINs.
     */
    suspend fun chatStream(
        threadKey: String,
        userMessage: String,
        history: List<ChatMessage>
    ): Flow<String> {
        val eng = ensureEngine()
        val initial = history
            .filter { it.content.isNotBlank() }
            .takeLast(8)
            .map { msg ->
                val text = msg.content.take(600)
                if (msg.role == MessageRole.USER) Message.user(text) else Message.model(text)
            }
        val conv = mutex.withLock {
            val existing = conversation
            if (existing != null && conversationKey == threadKey && existing.isAlive) {
                existing
            } else {
                runCatching { existing?.close() }
                eng.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(OrionLocalPrompt.SYSTEM),
                        initialMessages = initial,
                        samplerConfig = SamplerConfig(topK = 20, topP = 0.9, temperature = 0.6),
                        thinkingConfig = ThinkingConfig(enableThinking = false)
                    )
                ).also {
                    conversation = it
                    conversationKey = threadKey
                }
            }
        }
        return conv.sendMessageAsync(userMessage.take(2000))
            .map { message ->
                message.contents.contents
                    .filterIsInstance<Content.Text>()
                    .joinToString("") { it.text }
            }
            .flowOn(dispatcher)
    }

    /** Stop button: cancel native generation, keep engine loaded. */
    fun cancelGeneration() {
        runCatching { conversation?.cancelProcess() }
    }

    /** Free the model (low memory / model deleted / user unloads). */
    suspend fun unload() = mutex.withLock {
        runCatching { conversation?.close() }
        conversation = null
        conversationKey = null
        runCatching { engine?.close() }
        engine = null
        _state.value = LocalEngineState.Unloaded
    }
}
