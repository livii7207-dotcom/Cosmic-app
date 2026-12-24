package com.ais.vehiclediagnostics.presentation.screen.sound

import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Paint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaRecorder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.components.cosmicFingerDrag
import com.ais.vehiclediagnostics.presentation.components.cosmicFingerTransform
import androidx.compose.ui.layout.onSizeChanged
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import dagger.hilt.android.lifecycle.HiltViewModel
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.ais.vehiclediagnostics.presentation.components.pressClickable

// ── Diagnose by Sound ────────────────────────────────────────────────────────
// Liv asked for the feature from the video she sent: the AI hears only a
// short recording of the car — no photo, no video — says what part is most
// likely making the noise, and shows that part highlighted on a 3D model,
// pulsing in time with the clicks in the recording.
//
// How it really works here (no simulations):
//  - Record in-app (mic) or pick an audio file; both become real PCM samples.
//  - Clicks/transients are detected on-device from the actual samples and
//    marked on the waveform; playback pulses the model at those moments.
//  - The clip itself (WAV) plus the measured features go to ORION's real AI
//    path (Gemini audio input, same repository/key as chat). ORION's answer
//    names the part; the 3D axle model highlights that part.
//  - It is a best guess from sound only. The screen says so, plainly.

internal const val RECORD_SAMPLE_RATE = 16000
internal const val MAX_RECORD_SECONDS = 15
private const val MAX_UPLOAD_SECONDS = 20

data class SoundClip(val samples: ShortArray, val sampleRate: Int) {
    val durationSec: Float get() = samples.size.toFloat() / sampleRate
}

data class SoundFeatures(
    val clickCount: Int,
    val clicksPerSecond: Float,
    val regularity: String,
    val dominantHz: Int,
    val peakLevel: Float
)

data class SoundDiagnosis(
    val part: String,
    val plain: String,
    val confidence: String,
    val alternatives: String,
    val why: String,
    val checkNext: String
)

enum class HighlightPart { OUTER_CV, INNER_CV, BOOT, SHAFT, HUB, BRAKE, NONE }

@HiltViewModel
class SoundDiagnosisViewModel @Inject constructor(
    private val aiRepository: AIRepository
) : ViewModel() {

    suspend fun diagnose(
        clip: SoundClip,
        situation: String,
        features: SoundFeatures?
    ): Result<SoundDiagnosis> {
        val wav = withContext(Dispatchers.Default) { encodeWav16k(clip) }
        val prompt = buildString {
            appendLine("You are ORION. Diagnose this car ONLY from the sound in the attached recording. There is no photo or video.")
            appendLine("The driver says the noise happens while: $situation.")
            appendLine("Clip length: ${"%.1f".format(clip.durationSec)} seconds.")
            if (features != null) {
                appendLine(
                    "Measured on the phone from the same clip: ${features.clickCount} sharp clicks/transients, " +
                        "about ${"%.1f".format(features.clicksPerSecond)} per second, ${features.regularity}, " +
                        "loudest energy near ${features.dominantHz} Hz."
                )
            }
            appendLine("Listen to the actual audio. Name the single most likely faulty part in plain words")
            appendLine("(for example: worn outer CV joint — the joint at the wheel end of the axle that clicks when turning).")
            appendLine("If the clip is too quiet, too short, or you honestly cannot tell, say so instead of guessing a part.")
            appendLine("Reply with exactly these six lines and nothing else, no links, no markers:")
            appendLine("PART: <part name, plain words>")
            appendLine("PLAIN: <one or two short sentences: what it is and what it does>")
            appendLine("CONFIDENCE: <low, medium or high, plus a percent>")
            appendLine("ALTERNATIVES: <two other possible causes, separated by a semicolon>")
            appendLine("WHY: <one short sentence tying the sound you heard to that part>")
            appendLine("CHECK: <one short, safe check the driver can do to confirm before replacing anything>")
        }
        val result = withTimeoutOrNull(90_000) {
            aiRepository.diagnoseBySound(wav, prompt)
        } ?: return Result.failure(
            IllegalStateException(
                "ORION took too long to answer (over 90 seconds), so I stopped waiting. " +
                    "Your recording is still here — tap Diagnose again, or check your connection."
            )
        )
        return result.map { raw -> parseDiagnosis(raw) }
    }

    private fun parseDiagnosis(raw: String): SoundDiagnosis {
        fun field(name: String): String =
            raw.lineSequence()
                .firstOrNull { it.trim().startsWith("$name:", ignoreCase = true) }
                ?.substringAfter(':')?.trim().orEmpty()
        val part = field("PART")
        return if (part.isBlank()) {
            // Model ignored the format: show its real words, invent nothing.
            SoundDiagnosis(
                part = "ORION's answer",
                plain = raw.trim(),
                confidence = "",
                alternatives = "",
                why = "",
                checkNext = ""
            )
        } else {
            SoundDiagnosis(
                part = part,
                plain = field("PLAIN"),
                confidence = field("CONFIDENCE"),
                alternatives = field("ALTERNATIVES"),
                why = field("WHY"),
                checkNext = field("CHECK")
            )
        }
    }
}

internal fun highlightFor(part: String): HighlightPart {
    val p = part.lowercase()
    return when {
        "outer cv" in p -> HighlightPart.OUTER_CV
        "inner cv" in p -> HighlightPart.INNER_CV
        "cv joint" in p || "cv axle" in p -> HighlightPart.OUTER_CV
        "boot" in p -> HighlightPart.BOOT
        "wheel bearing" in p || "hub" in p -> HighlightPart.HUB
        "brake" in p || "rotor" in p || "caliper" in p -> HighlightPart.BRAKE
        "axle" in p || "half shaft" in p || "drive shaft" in p -> HighlightPart.SHAFT
        else -> HighlightPart.NONE
    }
}

@Composable
fun SoundDiagnosisScreen(
    navController: NavController,
    viewModel: SoundDiagnosisViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var situation by remember { mutableStateOf("Turning") }
    var clip by remember { mutableStateOf<SoundClip?>(null) }
    var markers by remember { mutableStateOf<List<Float>>(emptyList()) }
    var features by remember { mutableStateOf<SoundFeatures?>(null) }
    var recording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableFloatStateOf(0f) }
    var recordLevel by remember { mutableFloatStateOf(0f) }
    val keepRecording = remember { AtomicBoolean(false) }
    var playing by remember { mutableStateOf(false) }
    val playheadSec = remember { mutableFloatStateOf(0f) }
    var track by remember { mutableStateOf<AudioTrack?>(null) }
    var diagnosing by remember { mutableStateOf(false) }
    var diagnosis by remember { mutableStateOf<SoundDiagnosis?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var highlight by remember { mutableStateOf(HighlightPart.OUTER_CV) }
    var yaw by remember { mutableFloatStateOf(-0.45f) }
    var pitch by remember { mutableFloatStateOf(0.32f) }
    var zoom by remember { mutableFloatStateOf(1f) }

    fun stopPlayback() {
        track?.let { t ->
            runCatching { t.pause(); t.flush() }
            runCatching { t.release() }
        }
        track = null
        playing = false
    }

    fun playFrom(startSec: Float) {
        val c = clip ?: return
        stopPlayback()
        val startSample = (startSec * c.sampleRate).toInt()
            .coerceIn(0, max(0, c.samples.size - 1))
        val newTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(c.sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(max(1024, c.samples.size * 2))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (e: Throwable) {
            errorText = "Playback could not start: ${e.message}"
            return
        }
        newTrack.write(c.samples, 0, c.samples.size)
        runCatching { newTrack.playbackHeadPosition = startSample }
        playheadSec.floatValue = startSample.toFloat() / c.sampleRate
        track = newTrack
        playing = true
        newTrack.play()
    }

    // Playhead follows the real playback position; read only in draw
    // phases (waveform + model) so animation never recomposes the screen.
    LaunchedEffect(playing, track) {
        val t = track ?: return@LaunchedEffect
        val c = clip ?: return@LaunchedEffect
        while (playing) {
            val pos = runCatching { t.playbackHeadPosition }.getOrDefault(0)
            playheadSec.floatValue = pos.toFloat() / c.sampleRate
            if (pos >= c.samples.size - c.sampleRate / 20) {
                stopPlayback()
                playheadSec.floatValue = 0f
                break
            }
            delay(16)
        }
    }

    fun onClipReady(c: SoundClip) {
        stopPlayback()
        playheadSec.floatValue = 0f
        clip = c
        diagnosis = null
        errorText = null
        scope.launch(Dispatchers.Default) {
            val found = detectClicks(c)
            val feats = analyzeSound(c, found)
            withContext(Dispatchers.Main) {
                markers = found
                features = feats
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startRecording() {
        if (recording) return
        errorText = null
        stopPlayback()
        recording = true
        recordSeconds = 0f
        recordLevel = 0f
        keepRecording.set(true)
        scope.launch(Dispatchers.IO) {
            val minBuffer = AudioRecord.getMinBufferSize(
                RECORD_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    RECORD_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    max(minBuffer, RECORD_SAMPLE_RATE * 2)
                )
            } catch (e: Throwable) {
                null
            }
            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                withContext(Dispatchers.Main) {
                    recording = false
                    errorText = "The microphone could not start. Check that Cosmic has " +
                        "microphone permission in Android Settings, then try again."
                }
                return@launch
            }
            val collected = ArrayList<Short>(RECORD_SAMPLE_RATE * MAX_RECORD_SECONDS)
            val chunk = ShortArray(RECORD_SAMPLE_RATE / 10)
            try {
                recorder.startRecording()
                while (keepRecording.get() &&
                    collected.size < RECORD_SAMPLE_RATE * MAX_RECORD_SECONDS
                ) {
                    val read = recorder.read(chunk, 0, chunk.size)
                    if (read <= 0) break
                    var peak = 0
                    for (i in 0 until read) {
                        collected.add(chunk[i])
                        peak = max(peak, abs(chunk[i].toInt()))
                    }
                    val secs = collected.size.toFloat() / RECORD_SAMPLE_RATE
                    val level = (peak / 32768f).coerceIn(0f, 1f)
                    withContext(Dispatchers.Main) {
                        recordSeconds = secs
                        recordLevel = level
                    }
                }
            } catch (e: Throwable) {
                withContext(Dispatchers.Main) {
                    errorText = "Recording stopped early: ${e.message}"
                }
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
            }
            val samples = ShortArray(collected.size) { collected[it] }
            withContext(Dispatchers.Main) {
                recording = false
                recordLevel = 0f
                if (samples.size >= RECORD_SAMPLE_RATE / 2) {
                    onClipReady(SoundClip(samples, RECORD_SAMPLE_RATE))
                } else if (errorText == null) {
                    errorText = "That recording was too short. Record about 10 seconds " +
                        "of the noise, then tap Stop."
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecording()
        else errorText = "Microphone permission is off, so Cosmic cannot record. " +
            "You can still pick an audio file below, or turn the permission on in Android Settings."
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        errorText = null
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching { decodeAudioFile(context, uri) }.getOrNull()
            }
            if (decoded == null || decoded.samples.size < decoded.sampleRate / 2) {
                errorText = "Cosmic could not read that audio file. Try a WAV, MP3, " +
                    "M4A or OGG recording of the noise."
            } else {
                onClipReady(decoded)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            keepRecording.set(false)
            track?.release()
        }
    }

    ModuleScaffold(
        title = "Diagnose by Sound",
        subtitle = "ORION listens, then shows the part",
        onBack = { navController.cardBack() },
        onAskOrion = { navController.cardNavigate("assistant") },
        orionHint = "Ask ORION anything…"
    ) {
        Spacer(Modifier.height(14.dp))

        GlassPanel {
            Text(
                "Record the noise. ORION hears only the sound — no photo, no video — " +
                    "and names the part it most likely is.",
                color = CosmicTokens.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "About 10 seconds while the noise is happening: turning, accelerating " +
                    "or braking, whichever makes it. Hold the phone near the noise only " +
                    "when it is safe — a passenger or a mount, never in your hand while driving.",
                color = CosmicTokens.TextSecondary,
                fontSize = 13.sp
            )
        }

        Spacer(Modifier.height(CosmicTokens.CardGap))
        Text(
            "When does it make the noise?",
            color = CosmicTokens.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Turning", "Accelerating", "Braking", "Idling", "Over bumps")
                .forEach { option ->
                    val selected = situation == option
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) CosmicTokens.AccentViolet
                                else CosmicTokens.SmokedGlass
                            )
                            .border(
                                1.dp,
                                if (selected) CosmicTokens.AccentViolet
                                else CosmicTokens.CardBorder,
                                RoundedCornerShape(50)
                            )
                            .pressClickable { situation = option }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            option,
                            color = if (selected) Color.White
                            else CosmicTokens.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
        }

        Spacer(Modifier.height(CosmicTokens.CardGap))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (recording) CosmicTokens.Red else CosmicTokens.AccentViolet
                    )
                    .pressClickable {
                        if (recording) {
                            keepRecording.set(false)
                        } else if (ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            startRecording()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (recording) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (recording) "Stop  ${"%.1f".format(recordSeconds)}s"
                        else "Record the noise",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CosmicTokens.SmokedGlass)
                    .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
                    .pressClickable(enabled = !recording) { uploadLauncher.launch("audio/*") },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.UploadFile,
                        contentDescription = null,
                        tint = CosmicTokens.AccentTint,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Pick a recording",
                        color = CosmicTokens.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (recording) {
            Spacer(Modifier.height(10.dp))
            // Live level bar — real mic level, updated from the recorder.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CosmicTokens.SmokedGlass)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(recordLevel.coerceIn(0.02f, 1f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(CosmicTokens.AccentCyan)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Listening… make the noise happen now. Stops on its own at $MAX_RECORD_SECONDS seconds.",
                color = CosmicTokens.TextSecondary,
                fontSize = 12.sp
            )
        }

        errorText?.let { error ->
            Spacer(Modifier.height(CosmicTokens.CardGap))
            GlassPanel {
                Text(error, color = CosmicTokens.TextSecondary, fontSize = 13.sp)
            }
        }

        val currentClip = clip
        if (currentClip != null && !recording) {
            Spacer(Modifier.height(CosmicTokens.CardGap))
            GlassPanel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = CosmicTokens.AccentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${"%.1f".format(currentClip.durationSec)} second clip",
                        color = CosmicTokens.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CosmicTokens.AccentViolet)
                            .pressClickable {
                                if (playing) stopPlayback() else playFrom(0f)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (playing) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = if (playing) "Stop" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                WaveformView(
                    clip = currentClip,
                    markers = markers,
                    playheadSec = playheadSec,
                    onTapAt = { sec ->
                        // Tap near a click marker to hear that exact moment.
                        val nearest = markers.minByOrNull { abs(it - sec) }
                        val start = if (nearest != null && abs(nearest - sec) < 0.35f) {
                            max(0f, nearest - 0.15f)
                        } else {
                            sec
                        }
                        playFrom(start)
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        features == null -> "Finding the clicks in your clip…"
                        markers.isEmpty() ->
                            "No sharp clicks found in this clip. Tap the waveform to hear any part of it."
                        else ->
                            "${markers.size} clicks marked in amber. Tap one to hear that moment; " +
                                "the part below pulses on each click while it plays."
                    },
                    color = CosmicTokens.TextSecondary,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(CosmicTokens.CardGap))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (diagnosing) CosmicTokens.SmokedGlass
                        else CosmicTokens.AccentViolet
                    )
                    .pressClickable(enabled = !diagnosing) {
                        diagnosing = true
                        errorText = null
                        scope.launch {
                            val result = viewModel.diagnose(
                                currentClip, situation, features
                            )
                            diagnosing = false
                            result.fold(
                                onSuccess = { found ->
                                    diagnosis = found
                                    highlight = highlightFor(found.part)
                                },
                                onFailure = { e ->
                                    errorText = e.message
                                        ?: "ORION could not diagnose that clip. Try again."
                                }
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (diagnosing) {
                    ThinkingDots()
                } else {
                    Text(
                        "Ask ORION what it hears",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (diagnosing) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "ORION is listening to your clip…",
                    color = CosmicTokens.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        diagnosis?.let { found ->
            Spacer(Modifier.height(CosmicTokens.CardGap))
            GlassPanel {
                Text(
                    "Most likely part",
                    color = CosmicTokens.TextTertiary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    found.part,
                    color = CosmicTokens.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (found.plain.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        found.plain,
                        color = CosmicTokens.TextSecondary,
                        fontSize = 14.sp
                    )
                }
                if (found.why.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Why: ${found.why}",
                        color = CosmicTokens.TextSecondary,
                        fontSize = 13.sp
                    )
                }
                if (found.confidence.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Confidence: ${found.confidence}",
                        color = CosmicTokens.AccentCyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (found.alternatives.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Could also be: ${found.alternatives}",
                        color = CosmicTokens.TextSecondary,
                        fontSize = 13.sp
                    )
                }
                if (found.checkNext.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Check first: ${found.checkNext}",
                        color = CosmicTokens.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(CosmicTokens.CardGap))
        GlassPanel {
            Text(
                "The part to replace, on the axle",
                color = CosmicTokens.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (highlight == HighlightPart.NONE && diagnosis != null) {
                    "ORION named a part that is not on this axle model, so nothing is " +
                        "highlighted. Drag to turn the model; pinch or use the buttons to zoom."
                } else {
                    "The amber part is the one to replace. Drag to turn it, pinch or " +
                        "use the buttons to zoom. Play the clip and it pulses on each click."
                },
                color = CosmicTokens.TextSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            AxleModelView(
                highlight = highlight,
                highlightLabel = diagnosis?.part,
                markers = markers,
                playheadSec = playheadSec,
                playing = playing,
                yaw = yaw,
                pitch = pitch,
                zoom = zoom,
                onOrbit = { dy, dp, dz ->
                    yaw += dy
                    pitch = (pitch + dp).coerceIn(-1.1f, 1.1f)
                    zoom = (zoom * dz).coerceIn(0.6f, 2.4f)
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZoomButton("−") { zoom = (zoom * 0.85f).coerceIn(0.6f, 2.4f) }
                Spacer(Modifier.width(16.dp))
                Text(
                    "Zoom",
                    color = CosmicTokens.TextTertiary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.width(16.dp))
                ZoomButton("+") { zoom = (zoom * 1.18f).coerceIn(0.6f, 2.4f) }
            }
        }

        Spacer(Modifier.height(CosmicTokens.CardGap))
        Text(
            "Best guess from sound only — confirm before replacing parts. " +
                "ORION is not a mechanic, and a recording cannot see a torn boot, " +
                "a loose bolt, or play in a joint.",
            color = CosmicTokens.TextTertiary,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun GlassPanel(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicTokens.Corner))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(CosmicTokens.Corner))
            .padding(CosmicTokens.CardPadding)
    ) { content() }
}

@Composable
private fun ZoomButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, CircleShape)
            .pressClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = CosmicTokens.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ThinkingDots() {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(280)
            tick = (tick + 1) % 3
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(3) { i ->
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        CosmicTokens.AccentCyan.copy(
                            alpha = if (i == tick) 1f else 0.3f
                        )
                    )
            )
        }
    }
}

// ── Waveform with click markers ──────────────────────────────────────────────
// Peaks are computed once per clip. The playhead is read inside the draw
// phase only, so playback animates without recomposing the screen.

@Composable
private fun WaveformView(
    clip: SoundClip,
    markers: List<Float>,
    playheadSec: State<Float>,
    onTapAt: (Float) -> Unit
) {
    val peaks = remember(clip) {
        val columns = 160
        val perColumn = max(1, clip.samples.size / columns)
        FloatArray(columns) { col ->
            var peak = 0
            val start = col * perColumn
            val end = min(clip.samples.size, start + perColumn)
            for (i in start until end) {
                peak = max(peak, abs(clip.samples[i].toInt()))
            }
            (peak / 32768f).coerceIn(0.02f, 1f)
        }
    }
    val barColor = CosmicTokens.AccentCyan
    var waveformWidthPx by remember { mutableFloatStateOf(1f) }
    var scrubStartX by remember { mutableFloatStateOf(0f) }
    val markerColor = CosmicTokens.Amber
    val headColor = CosmicTokens.TextPrimary
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B0E1A).copy(alpha = 0.55f))
            .onSizeChanged { waveformWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .cosmicFingerDrag(
                horizontal = true,
                key = clip,
                onDragStart = { downPos -> scrubStartX = downPos.x },
                onDrag = { totalPx ->
                    val fraction = ((scrubStartX + totalPx) / waveformWidthPx).coerceIn(0f, 1f)
                    onTapAt(fraction * clip.durationSec)
                },
                onTap = { offset ->
                    val fraction = (offset.x / waveformWidthPx).coerceIn(0f, 1f)
                    onTapAt(fraction * clip.durationSec)
                }
            )
    ) {
        val midY = size.height / 2f
        val colWidth = size.width / peaks.size
        for (i in peaks.indices) {
            val x = i * colWidth + colWidth / 2f
            val half = peaks[i] * (size.height / 2f - 6f)
            drawLine(
                color = barColor.copy(alpha = 0.75f),
                start = Offset(x, midY - half),
                end = Offset(x, midY + half),
                strokeWidth = max(2f, colWidth * 0.55f),
                cap = StrokeCap.Round
            )
        }
        if (clip.durationSec > 0f) {
            for (marker in markers) {
                val x = (marker / clip.durationSec) * size.width
                drawLine(
                    color = markerColor,
                    start = Offset(x, 4f),
                    end = Offset(x, size.height - 4f),
                    strokeWidth = 2.5f
                )
                drawCircle(
                    color = markerColor,
                    radius = 5f,
                    center = Offset(x, 9f)
                )
            }
            val headX = (playheadSec.value / clip.durationSec)
                .coerceIn(0f, 1f) * size.width
            drawLine(
                color = headColor,
                start = Offset(headX, 0f),
                end = Offset(headX, size.height),
                strokeWidth = 3f
            )
        }
    }
}

// ── Interactive 3D axle model ────────────────────────────────────────────────
// The axle assembly as surfaces of revolution along one axis: transmission
// stub, inner CV joint, ribbed boots, shaft, outer CV joint, brake disc and
// wheel hub. Drag orbits, pinch/buttons zoom. The diagnosed part is amber
// and pulses when playback crosses a click marker. All motion is read in
// the draw phase; geometry is rebuilt per frame from ~600 quads, which is
// cheap and keeps the highlight pulse in sync with the audio.

private data class AxlePart(
    val key: HighlightPart,
    val label: String,
    val profile: List<Pair<Float, Float>>, // (x along axle, radius)
    val baseColor: Color,
    val labelAnchorX: Float
)

private fun bootProfile(x0: Float, x1: Float, r0: Float, r1: Float):
    List<Pair<Float, Float>> {
    val points = ArrayList<Pair<Float, Float>>()
    val ribs = 5
    for (i in 0..ribs * 2) {
        val t = i.toFloat() / (ribs * 2)
        val base = r0 + (r1 - r0) * t
        val rib = if (i % 2 == 0) 1.12f else 0.88f
        points.add((x0 + (x1 - x0) * t) to base * rib)
    }
    return points
}

private val axleParts: List<AxlePart> = listOf(
    AxlePart(
        HighlightPart.NONE, "Transmission",
        listOf(-3.3f to 0.52f, -2.55f to 0.52f, -2.45f to 0.42f),
        Color(0xFF5B6478), -2.95f
    ),
    AxlePart(
        HighlightPart.INNER_CV, "Inner CV joint",
        listOf(
            -2.45f to 0.42f, -2.35f to 0.62f, -1.95f to 0.66f,
            -1.75f to 0.58f, -1.65f to 0.44f
        ),
        Color(0xFF7C8DB0), -2.05f
    ),
    AxlePart(
        HighlightPart.BOOT, "CV boot",
        bootProfile(-1.65f, -1.05f, 0.46f, 0.27f),
        Color(0xFF2E3448), -1.35f
    ),
    AxlePart(
        HighlightPart.SHAFT, "Axle shaft",
        listOf(-1.05f to 0.23f, 1.05f to 0.23f),
        Color(0xFF9AA7C4), 0f
    ),
    AxlePart(
        HighlightPart.BOOT, "CV boot",
        bootProfile(1.05f, 1.65f, 0.27f, 0.46f),
        Color(0xFF2E3448), 1.35f
    ),
    AxlePart(
        HighlightPart.OUTER_CV, "Outer CV joint",
        listOf(
            1.65f to 0.44f, 1.78f to 0.62f, 2.2f to 0.68f,
            2.42f to 0.6f, 2.52f to 0.42f
        ),
        Color(0xFF7C8DB0), 2.08f
    ),
    AxlePart(
        HighlightPart.BRAKE, "Brake disc",
        listOf(2.58f to 1.02f, 2.72f to 1.02f),
        Color(0xFF8A93A8), 2.65f
    ),
    AxlePart(
        HighlightPart.HUB, "Wheel hub",
        listOf(2.52f to 0.4f, 2.86f to 0.4f, 2.92f to 0.3f),
        Color(0xFF6E7A96), 2.72f
    )
)

private data class ProjectedQuad(
    val points: List<Offset>,
    val depth: Float,
    val color: Color
)

@Composable
internal fun AxleModelView(
    highlight: HighlightPart,
    highlightLabel: String?,
    markers: List<Float>,
    playheadSec: State<Float>,
    playing: Boolean,
    yaw: Float,
    pitch: Float,
    zoom: Float,
    onOrbit: (Float, Float, Float) -> Unit
) {
    val amber = CosmicTokens.Amber
    val labelColor = CosmicTokens.TextSecondary
    val highlightTextColor = CosmicTokens.TextPrimary
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(270.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B0E1A).copy(alpha = 0.55f))
            .cosmicFingerTransform { pan, zoomChange ->
                onOrbit(pan.x * 0.008f, pan.y * 0.006f, zoomChange)
            }
    ) {
        // Pulse: strongest right at a click marker during playback.
        var pulse = 0f
        if (playing && markers.isNotEmpty()) {
            val now = playheadSec.value
            var nearest = Float.MAX_VALUE
            for (m in markers) nearest = min(nearest, abs(now - m))
            pulse = (1f - (nearest / 0.14f)).coerceIn(0f, 1f)
        }

        val centerX = size.width / 2f
        val centerY = size.height / 2f + size.height * 0.06f
        val scale = (size.width / 7.6f) * zoom
        val cosYaw = cos(yaw)
        val sinYaw = sin(yaw)
        val cosPitch = cos(pitch)
        val sinPitch = sin(pitch)

        fun project(x: Float, y: Float, z: Float): Pair<Offset, Float> {
            // Rotate around Y (yaw), then X (pitch), then perspective.
            val x1 = x * cosYaw + z * sinYaw
            val z1 = -x * sinYaw + z * cosYaw
            val y2 = y * cosPitch - z1 * sinPitch
            val z2 = y * sinPitch + z1 * cosPitch
            val perspective = 9f / (9f - z2)
            return Offset(
                centerX + x1 * scale * perspective,
                centerY - y2 * scale * perspective
            ) to z2
        }

        val segments = 26
        val quads = ArrayList<ProjectedQuad>()
        for (part in axleParts) {
            val isHighlighted = part.key == highlight &&
                highlight != HighlightPart.NONE
            val radiusBoost = if (isHighlighted) 1f + 0.05f * pulse else 1f
            for (step in 0 until part.profile.size - 1) {
                val (xA, rA) = part.profile[step]
                val (xB, rB) = part.profile[step + 1]
                for (seg in 0 until segments) {
                    val a0 = (seg.toFloat() / segments) * 2f * PI.toFloat()
                    val a1 = ((seg + 1).toFloat() / segments) * 2f * PI.toFloat()
                    val corners = listOf(
                        Triple(xA, cos(a0) * rA * radiusBoost, sin(a0) * rA * radiusBoost),
                        Triple(xB, cos(a0) * rB * radiusBoost, sin(a0) * rB * radiusBoost),
                        Triple(xB, cos(a1) * rB * radiusBoost, sin(a1) * rB * radiusBoost),
                        Triple(xA, cos(a1) * rA * radiusBoost, sin(a1) * rA * radiusBoost)
                    )
                    val projected = corners.map { (x, y, z) -> project(x, y, z) }
                    val depth = projected.sumOf { it.second.toDouble() }.toFloat() / 4f
                    // Simple light from upper-left-front.
                    val midAngle = (a0 + a1) / 2f
                    val light = 0.55f + 0.45f *
                        (0.6f * cos(midAngle) + 0.4f * sin(midAngle)).coerceIn(-1f, 1f)
                    val base = if (isHighlighted) amber else part.baseColor
                    val shaded = Color(
                        red = (base.red * light).coerceIn(0f, 1f),
                        green = (base.green * light).coerceIn(0f, 1f),
                        blue = (base.blue * light).coerceIn(0f, 1f),
                        alpha = if (isHighlighted) 0.82f + 0.18f * pulse else 0.96f
                    )
                    quads.add(
                        ProjectedQuad(
                            projected.map { it.first }, depth, shaded
                        )
                    )
                }
            }
            // End cap disc for the brake rotor face and hub face.
            if (part.key == HighlightPart.BRAKE || part.key == HighlightPart.HUB) {
                val (capX, capR) = part.profile.last()
                val center = project(capX, 0f, 0f)
                val ring = (0 until segments).map { seg ->
                    val a = (seg.toFloat() / segments) * 2f * PI.toFloat()
                    project(capX, cos(a) * capR, sin(a) * capR)
                }
                for (seg in 0 until segments) {
                    val p0 = ring[seg]
                    val p1 = ring[(seg + 1) % segments]
                    val isHighlighted = part.key == highlight
                    val base = if (isHighlighted) amber else part.baseColor
                    quads.add(
                        ProjectedQuad(
                            listOf(center.first, p0.first, p1.first),
                            (center.second + p0.second + p1.second) / 3f,
                            base.copy(alpha = 0.9f)
                        )
                    )
                }
            }
        }

        // Painter's algorithm: far quads first.
        quads.sortBy { it.depth }
        for (quad in quads) {
            val path = Path()
            path.moveTo(quad.points[0].x, quad.points[0].y)
            for (i in 1 until quad.points.size) {
                path.lineTo(quad.points[i].x, quad.points[i].y)
            }
            path.close()
            drawPath(path, quad.color)
        }

        // Labels with leader lines. The highlighted part gets ORION's own
        // part name when we have it; the rest keep their plain names.
        val paint = Paint().apply {
            isAntiAlias = true
            textSize = max(24f, size.minDimension * 0.038f)
            textAlign = Paint.Align.CENTER
        }
        val labelled = axleParts.filter {
            it.key == HighlightPart.INNER_CV ||
                it.key == HighlightPart.SHAFT ||
                it.key == HighlightPart.OUTER_CV ||
                it.key == HighlightPart.HUB
        }
        // Lay labels out left-to-right, clamping each inside the canvas
        // and dropping to a second row when it would overlap the
        // previous label on the same row (Inner CV / Axle shaft and
        // Outer CV / Wheel hub sat on top of each other).
        data class PlacedLabel(
            val part: AxlePart, val text: String,
            val anchor: Offset, val x: Float, val row: Int
        )
        val placed = ArrayList<PlacedLabel>()
        val rowRightEdge = floatArrayOf(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY)
        val sorted = labelled.sortedBy { project(it.labelAnchorX, 0.78f, 0f).first.x }
        for (part in sorted) {
            val isHighlighted = part.key == highlight
            val anchor = project(part.labelAnchorX, 0.78f, 0f).first
            val text = if (isHighlighted && !highlightLabel.isNullOrBlank()) {
                highlightLabel
            } else {
                part.label
            }
            paint.isFakeBoldText = isHighlighted
            val halfWidth = paint.measureText(text) / 2f
            val x = anchor.x.coerceIn(halfWidth + 4f, size.width - halfWidth - 4f)
            val row = if (x - halfWidth > rowRightEdge[0] + 8f) 0 else 1
            rowRightEdge[row] = x + halfWidth
            placed.add(PlacedLabel(part, text, anchor, x, row))
        }
        for (label in placed) {
            val part = label.part
            val isHighlighted = part.key == highlight
            val labelY = size.height * (0.09f + label.row * 0.1f)
            drawLine(
                color = if (isHighlighted) amber else labelColor.copy(alpha = 0.5f),
                start = Offset(label.x, labelY + paint.textSize * 0.7f),
                end = label.anchor,
                strokeWidth = if (isHighlighted) 3f else 1.5f
            )
            paint.color = android.graphics.Color.argb(
                255,
                ((if (isHighlighted) highlightTextColor else labelColor).red * 255).toInt(),
                ((if (isHighlighted) highlightTextColor else labelColor).green * 255).toInt(),
                ((if (isHighlighted) highlightTextColor else labelColor).blue * 255).toInt()
            )
            paint.isFakeBoldText = isHighlighted
            drawContext.canvas.nativeCanvas.drawText(
                label.text, label.x, labelY, paint
            )
        }
        // Highlight ring glow on the click pulse.
        if (pulse > 0.05f && highlight != HighlightPart.NONE) {
            val part = axleParts.firstOrNull { it.key == highlight }
            if (part != null) {
                val c = project(part.labelAnchorX, 0f, 0f).first
                drawCircle(
                    color = amber.copy(alpha = 0.35f * pulse),
                    radius = scale * (0.85f + 0.35f * pulse),
                    center = c,
                    style = Stroke(width = 4f)
                )
            }
        }
    }
}

// ── On-device sound measurement ──────────────────────────────────────────────
// Real measurements from the real samples: sharp transients (clicks), how
// regular they are, and where the loudest energy sits. These go to ORION
// alongside the audio itself; nothing here invents a diagnosis.

internal fun detectClicks(clip: SoundClip): List<Float> {
    val hop = max(1, clip.sampleRate / 200) // 5 ms frames
    val frameCount = clip.samples.size / hop
    if (frameCount < 20) return emptyList()
    val energy = FloatArray(frameCount)
    for (f in 0 until frameCount) {
        var sum = 0.0
        val start = f * hop
        for (i in start until start + hop) {
            val v = clip.samples[i] / 32768.0
            sum += v * v
        }
        energy[f] = sqrt(sum / hop).toFloat()
    }
    val sorted = energy.sortedArray()
    val median = sorted[sorted.size / 2]
    val peak = sorted.last()
    if (peak < 0.02f) return emptyList() // clip is basically silence
    // A click is a frame that jumps well above the local background and
    // well above the frame just before it.
    val threshold = max(median * 3.5f, peak * 0.28f)
    val markers = ArrayList<Float>()
    var lastFrame = -100
    val minGapFrames = max(1, (0.09f * clip.sampleRate / hop).toInt()) // 90 ms
    for (f in 2 until frameCount - 1) {
        val e = energy[f]
        if (e < threshold) continue
        if (e < energy[f - 1] || e < energy[f + 1]) continue
        if (e < energy[f - 2] * 1.8f) continue // must be a sharp rise
        if (f - lastFrame < minGapFrames) continue
        markers.add(f * hop.toFloat() / clip.sampleRate)
        lastFrame = f
        if (markers.size >= 80) break
    }
    return markers
}

internal fun analyzeSound(clip: SoundClip, markers: List<Float>): SoundFeatures {
    var peak = 0
    for (s in clip.samples) peak = max(peak, abs(s.toInt()))
    val clicksPerSecond = if (clip.durationSec > 0f) {
        markers.size / clip.durationSec
    } else {
        0f
    }
    val regularity = if (markers.size >= 4) {
        val gaps = markers.zipWithNext { a, b -> b - a }
        val mean = gaps.average()
        val variance = gaps.sumOf { (it - mean) * (it - mean) } / gaps.size
        val cv = if (mean > 0) sqrt(variance) / mean else 1.0
        when {
            cv < 0.18 -> "very regular, like clockwork with wheel rotation"
            cv < 0.4 -> "fairly regular"
            else -> "irregular timing"
        }
    } else {
        "too few clicks to judge regularity"
    }
    // Loudest frequency band via Goertzel on the loudest 1-second window.
    val windowSize = min(clip.samples.size, clip.sampleRate)
    var bestStart = 0
    var bestEnergy = -1.0
    var start = 0
    while (start + windowSize <= clip.samples.size) {
        var sum = 0.0
        var i = start
        while (i < start + windowSize) {
            val v = clip.samples[i] / 32768.0
            sum += v * v
            i += 16
        }
        if (sum > bestEnergy) {
            bestEnergy = sum
            bestStart = start
        }
        start += windowSize / 2
    }
    var dominantHz = 0
    var dominantPower = -1.0
    var freq = 80.0
    while (freq <= 6000.0) {
        val omega = 2.0 * PI * freq / clip.sampleRate
        val coeff = 2.0 * cos(omega)
        var s0 = 0.0
        var s1 = 0.0
        var s2 = 0.0
        for (i in bestStart until bestStart + windowSize) {
            s0 = clip.samples[i] / 32768.0 + coeff * s1 - s2
            s2 = s1
            s1 = s0
        }
        val power = s1 * s1 + s2 * s2 - coeff * s1 * s2
        if (power > dominantPower) {
            dominantPower = power
            dominantHz = freq.toInt()
        }
        freq *= 1.25
    }
    return SoundFeatures(
        clickCount = markers.size,
        clicksPerSecond = clicksPerSecond,
        regularity = regularity,
        dominantHz = dominantHz,
        peakLevel = peak / 32768f
    )
}

// ── WAV encoding for ORION ───────────────────────────────────────────────────
// Gemini takes audio as an inline part; WAV PCM16 mono 16 kHz keeps a
// 15-second clip small (~480 KB) and is a format it reads reliably.

internal fun encodeWav16k(clip: SoundClip): ByteArray {
    val targetRate = RECORD_SAMPLE_RATE
    val mono: ShortArray = if (clip.sampleRate == targetRate) {
        clip.samples
    } else {
        val outLength = (clip.samples.size.toLong() * targetRate /
            clip.sampleRate).toInt()
        ShortArray(outLength) { i ->
            val srcPos = i.toDouble() * clip.sampleRate / targetRate
            val idx = srcPos.toInt().coerceIn(0, clip.samples.size - 1)
            val next = min(clip.samples.size - 1, idx + 1)
            val frac = (srcPos - idx).toFloat()
            (clip.samples[idx] * (1f - frac) + clip.samples[next] * frac)
                .toInt().toShort()
        }
    }
    val dataBytes = mono.size * 2
    val buffer = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
    buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
    buffer.putInt(36 + dataBytes)
    buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
    buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
    buffer.putInt(16) // PCM fmt chunk size
    buffer.putShort(1) // PCM
    buffer.putShort(1) // mono
    buffer.putInt(targetRate)
    buffer.putInt(targetRate * 2) // byte rate
    buffer.putShort(2) // block align
    buffer.putShort(16) // bits per sample
    buffer.put("data".toByteArray(Charsets.US_ASCII))
    buffer.putInt(dataBytes)
    for (s in mono) buffer.putShort(s)
    return buffer.array()
}

// ── Decoding a picked audio file to PCM ──────────────────────────────────────
// MediaExtractor + MediaCodec handles WAV/MP3/M4A/OGG/FLAC as the phone
// supports them. Output is downmixed to mono, capped at MAX_UPLOAD_SECONDS.

private fun decodeAudioFile(context: Context, uri: Uri): SoundClip? {
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, uri, null)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        val inputFormat = format ?: return null
        if (trackIndex < 0) return null
        extractor.selectTrack(trackIndex)
        val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
        var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            .coerceAtLeast(1)
        var pcmFloat = false
        if (inputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            pcmFloat = inputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) ==
                AudioFormat.ENCODING_PCM_FLOAT
        }
        val codec = MediaCodec.createDecoderByType(mime)
        try {
            codec.configure(inputFormat, null, null, 0)
            codec.start()
            val collected = ArrayList<Short>()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val maxSamples = { sampleRate * MAX_UPLOAD_SECONDS }
            while (!outputDone && collected.size < maxSamples()) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuffer = codec.getInputBuffer(inIndex)
                        if (inBuffer == null) {
                            inputDone = true
                        } else {
                            val size = extractor.readSampleData(inBuffer, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(
                                    inIndex, 0, 0, 0,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(
                                    inIndex, 0, size,
                                    extractor.sampleTime, 0
                                )
                                extractor.advance()
                            }
                        }
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIndex >= 0 -> {
                        val outBuffer = codec.getOutputBuffer(outIndex)
                        if (outBuffer != null && info.size > 0) {
                            outBuffer.position(info.offset)
                            outBuffer.limit(info.offset + info.size)
                            if (pcmFloat) {
                                val floats = outBuffer.order(
                                    ByteOrder.nativeOrder()
                                ).asFloatBuffer()
                                val frames = floats.remaining() / channels
                                for (frame in 0 until frames) {
                                    var sum = 0f
                                    for (ch in 0 until channels) {
                                        sum += floats.get()
                                    }
                                    val v = (sum / channels).coerceIn(-1f, 1f)
                                    collected.add((v * 32767f).toInt().toShort())
                                }
                            } else {
                                val shorts = outBuffer.order(
                                    ByteOrder.nativeOrder()
                                ).asShortBuffer()
                                val frames = shorts.remaining() / channels
                                for (frame in 0 until frames) {
                                    var sum = 0
                                    for (ch in 0 until channels) {
                                        sum += shorts.get().toInt()
                                    }
                                    collected.add((sum / channels).toShort())
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFormat.getInteger(
                                MediaFormat.KEY_SAMPLE_RATE
                            )
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFormat.getInteger(
                                MediaFormat.KEY_CHANNEL_COUNT
                            ).coerceAtLeast(1)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmFloat = outFormat.getInteger(
                                MediaFormat.KEY_PCM_ENCODING
                            ) == AudioFormat.ENCODING_PCM_FLOAT
                        }
                    }
                }
            }
            if (collected.isEmpty()) return null
            val samples = ShortArray(collected.size) { collected[it] }
            return SoundClip(samples, sampleRate)
        } finally {
            runCatching { codec.stop() }
            codec.release()
        }
    } finally {
        extractor.release()
    }
}
