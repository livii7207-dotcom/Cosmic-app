package com.ais.vehiclediagnostics.data.ai.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.ais.vehiclediagnostics.data.ai.AIChatResponse
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.local.LocalStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.toList
import javax.inject.Inject
import javax.inject.Singleton

data class RoutedReply(
    val response: AIChatResponse,
    val engine: OrionEngine,
    /** True when the user chose Local mode: keep out of cloud history. */
    val localOnly: Boolean
)

/**
 * One ORION, two engines.
 * AUTO: cloud when internet is validated; local when offline or the
 * cloud call fails (and the model is installed).
 * CLOUD: cloud only. LOCAL: on-device only, never touches network,
 * and its exchanges are flagged localOnly so they are never resent
 * to the cloud as history.
 */
@Singleton
class OrionEngineRouter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cloud: AIRepository,
    private val local: LocalAiEngine,
    private val modelManager: LocalModelManager,
    private val localStore: LocalStore
) {
    fun mode(): OrionEngineMode =
        runCatching { OrionEngineMode.valueOf(localStore.orionEngineMode()) }
            .getOrDefault(OrionEngineMode.AUTO)

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun localAvailable(): Boolean =
        modelManager.isInstalled() && modelManager.deviceMeetsRamGate()

    suspend fun chat(
        threadKey: String,
        userMessage: String,
        history: List<ChatMessage>
    ): Result<RoutedReply> {
        return when (mode()) {
            OrionEngineMode.LOCAL -> localReply(threadKey, userMessage, history, localOnly = true)
            OrionEngineMode.CLOUD -> cloudReply(userMessage, history)
            OrionEngineMode.AUTO -> {
                if (isOnline()) {
                    val cloudResult = cloudReply(userMessage, history)
                    if (cloudResult.isSuccess) cloudResult
                    else if (localAvailable()) {
                        // Cloud failed (quota/timeout/no route): fall back,
                        // labelled LOCAL in chat — never silently pretend.
                        localReply(threadKey, userMessage, history, localOnly = false)
                    } else cloudResult
                } else if (localAvailable()) {
                    localReply(threadKey, userMessage, history, localOnly = false)
                } else {
                    Result.failure(
                        IllegalStateException(
                            "No internet, and local ORION is not set up yet. " +
                                "Download the on-device model in Settings, ORION AI, " +
                                "or reconnect for cloud ORION."
                        )
                    )
                }
            }
        }
    }

    private suspend fun cloudReply(
        userMessage: String,
        history: List<ChatMessage>
    ): Result<RoutedReply> =
        cloud.sendRichMessage(userMessage, history).map {
            RoutedReply(it, OrionEngine.CLOUD, localOnly = false)
        }

    private suspend fun localReply(
        threadKey: String,
        userMessage: String,
        history: List<ChatMessage>,
        localOnly: Boolean
    ): Result<RoutedReply> {
        return try {
            val chunks = local.chatStream(threadKey, userMessage, history).toList()
            // LiteRT-LM may emit cumulative or delta chunks; normalise:
            // if each chunk extends the previous, take the last, else join.
            val text = if (chunks.size > 1 &&
                chunks.zipWithNext().all { (a, b) -> b.startsWith(a) }
            ) chunks.last() else chunks.joinToString("")
            val clean = text.trim().ifBlank {
                "Local ORION had no answer for that. Try asking it a shorter way."
            }
            // Same marker/card parsing as cloud so actions behave the same;
            // destructive actions still need the user's confirm tap.
            Result.success(
                RoutedReply(cloud.parseAIResponse(clean), OrionEngine.LOCAL, localOnly)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    e.message ?: "Local ORION could not answer on this phone."
                )
            )
        }
    }

    fun cancelGeneration() = local.cancelGeneration()
}
