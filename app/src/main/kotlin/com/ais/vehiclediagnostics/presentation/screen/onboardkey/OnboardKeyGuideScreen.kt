package com.ais.vehiclediagnostics.presentation.screen.onboardkey

import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.security.OnboardKeyProcedures
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.components.ModuleStatusRow
import com.ais.vehiclediagnostics.presentation.screen.onboardkey.SimpleKeyGuideViewModel.Phase
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlinx.coroutines.delay
import com.ais.vehiclediagnostics.presentation.components.pressClickable

/**
 * Add a Key Yourself — picture-book edition.
 * Plug in -> we find your car -> one giant picture, one sentence,
 * one button. The car does the learning (manufacturer-published
 * onboard procedures); Cosmic points the way and runs the timers.
 * No jargon on screen. Manual Next only — never auto-advance.
 */
@Composable
fun OnboardKeyGuideScreen(
    navController: NavController,
    viewModel: SimpleKeyGuideViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ModuleScaffold(
        title = "Add a Key Yourself",
        subtitle = when (state.phase) {
            Phase.PICTURES -> state.selected?.let { "${it.make} · step ${state.stepIndex + 1} of ${it.steps.size}" }
            Phase.FOUND -> "We found ${state.vehicleName}"
            else -> "The car learns the key — we point the way"
        },
        onBack = {
            when (state.phase) {
                Phase.PICTURES -> viewModel.previous()
                Phase.PREP, Phase.PICK, Phase.FOUND, Phase.LOCKSMITH,
                Phase.FEEDBACK, Phase.DONE -> viewModel.backToStart()
                else -> navController.cardBack()
            }
        },
        onAskOrion = { navController.cardNavigate("assistant") },
        orionHint = "Ask ORION about keys…"
    ) {
        when (state.phase) {
            Phase.PLUG_IN -> {
                BigPicture("", "Plug the OBD2 adapter into the car",
                    "It goes in the OBD2 port under the steering wheel. Push it in until it clicks — this screen changes by itself.",
                    pulsing = true, obdPlug = true)
                if (state.message.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Text(state.message, color = CosmicTokens.Amber, fontSize = 14.sp,
                        lineHeight = 20.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton("Try again") { viewModel.readCar() }
                }
                Spacer(Modifier.height(14.dp))
                SecondaryButton("No adapter? Pick my make") { viewModel.pickManually() }
                Spacer(Modifier.height(10.dp))
                Text("These guides use the car's own built-in key learning, from the owner's manual. " +
                    "Most need a working key you already have.",
                    color = CosmicTokens.TextTertiary, fontSize = 13.sp, lineHeight = 19.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Phase.READING -> BigPicture("🔎", "Finding your car…", "Just a second!", pulsing = true)
            Phase.FOUND -> {
                BigPicture("🚗", "We found ${state.vehicleName}!",
                    "Have your new key ready? It needs to be cut already — any hardware store can cut it.")
                if (state.batteryVolts > 0) {
                    Spacer(Modifier.height(10.dp))
                    val ok = state.batteryVolts >= 12.2
                    Text(
                        "Car battery: ${"%.1f".format(state.batteryVolts)}V — " +
                            if (ok) "looking good!" else "a bit low. Charge it first, then come back.",
                        color = if (ok) CosmicTokens.Green else CosmicTokens.Amber,
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(18.dp))
                state.procedures.forEach { proc ->
                    ModuleStatusRow(
                        title = proc.title,
                        detail = proc.summary,
                        color = CosmicTokens.Green,
                        onClick = { viewModel.choose(proc) }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
            Phase.PICK -> {
                Text("Pick your make — each guide says what it needs before you start.",
                    color = CosmicTokens.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(16.dp))
                state.procedures.forEach { proc ->
                    ModuleStatusRow(
                        title = proc.make,
                        detail = proc.title,
                        color = CosmicTokens.AccentCyan,
                        onClick = { viewModel.choose(proc) }
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Text("Honda, Toyota, Nissan, Hyundai/Kia and most push-button cars need a " +
                    "locksmith or dealer tool — no do-it-yourself trick we can honestly offer.",
                    color = CosmicTokens.Amber, fontSize = 13.sp, lineHeight = 19.sp)
            }
            Phase.PREP -> state.selected?.let { proc ->
                BigPicture("🔑", proc.title, proc.summary)
                Spacer(Modifier.height(16.dp))
                InfoBlock("Works on", proc.appliesTo)
                Spacer(Modifier.height(10.dp))
                InfoBlock("You need", proc.requires)
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CosmicTokens.SmokedGlass)
                        .border(1.dp, CosmicTokens.Amber.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Text("BEFORE YOU START", color = CosmicTokens.Amber, fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
                    proc.warnings.forEach { warning ->
                        Spacer(Modifier.height(8.dp))
                        Text("•  $warning", color = CosmicTokens.TextSecondary,
                            fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                PrimaryButton("LET'S DO IT! 🚀") { viewModel.startPictures() }
            }
            Phase.PICTURES -> state.selected?.let { proc ->
                PictureStep(
                    proc = proc,
                    stepIndex = state.stepIndex,
                    icon = viewModel.guide.iconFor(proc.steps[state.stepIndex]),
                    onNext = { viewModel.next() },
                    onPrevious = { viewModel.previous() }
                )
            }
            Phase.FEEDBACK -> {
                BigPicture("🚗", "Does the car start with the NEW key?",
                    "Try it now — only the new key. This is the real test.")
                Spacer(Modifier.height(20.dp))
                PrimaryButton("YES — it starts! 🎉") { viewModel.recordFeedback(true) }
                Spacer(Modifier.height(12.dp))
                SecondaryButton("No, it doesn't") { viewModel.recordFeedback(false) }
                state.selected?.let { proc ->
                    Spacer(Modifier.height(18.dp))
                    InfoBlock("If it doesn't work", proc.ifItFails)
                }
            }
            Phase.DONE -> {
                if (state.started == true) {
                    BigPicture("🎉", "You did it!",
                        "The car learned your new key. Saved to this phone so we know this guide works on ${state.vehicleName.ifBlank { "your car" }}.")
                } else {
                    BigPicture("🤔", "Not this time",
                        "Saved to this phone. A locksmith can finish this in minutes — " +
                            "and now you know it wasn't a step you missed.")
                }
                Spacer(Modifier.height(20.dp))
                PrimaryButton("Done") { navController.cardBack() }
            }
            Phase.LOCKSMITH -> {
                BigPicture("🛠️", "This one needs a locksmith", state.message)
                Spacer(Modifier.height(20.dp))
                SecondaryButton("Pick a different make") { viewModel.pickManually() }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun PictureStep(
    proc: OnboardKeyProcedures.Procedure,
    stepIndex: Int,
    icon: String,
    onNext: () -> Unit,
    onPrevious: () -> Unit
) {
    val step = proc.steps[stepIndex]
    val isLast = stepIndex == proc.steps.lastIndex
    val haptics = LocalHapticFeedback.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        proc.steps.forEachIndexed { i, _ ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(if (i == stepIndex) 12.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            i < stepIndex -> CosmicTokens.Green
                            i == stepIndex -> CosmicTokens.AccentCyan
                            else -> CosmicTokens.TextTertiary
                        }
                    )
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    BigPicture(icon, step.title, step.detail)

    step.windowNote?.let { note ->
        Spacer(Modifier.height(12.dp))
        Text("⏱ $note", color = CosmicTokens.Amber, fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth())
    }

    step.timerSeconds?.let { total ->
        Spacer(Modifier.height(16.dp))
        WaitTimer(totalSeconds = total, resetKey = proc.id + stepIndex) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Spacer(Modifier.height(22.dp))
    PrimaryButton(if (isLast) "Done — test the key 🚗" else "Done — next ➜") { onNext() }
    Spacer(Modifier.height(10.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            if (stepIndex == 0) "Back" else "Previous step",
            color = CosmicTokens.AccentCyan, fontSize = 14.sp,
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                .pressClickable { onPrevious() }
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
        Text(
            "Step ${stepIndex + 1} of ${proc.steps.size}",
            color = CosmicTokens.TextTertiary, fontSize = 13.sp,
            modifier = Modifier.padding(vertical = 6.dp)
        )
    }
}

/** Countdown for waits only. Finishing never advances the step. */
@Composable
private fun WaitTimer(totalSeconds: Int, resetKey: String, onFinished: () -> Unit) {
    var remaining by remember(resetKey) { mutableIntStateOf(totalSeconds) }
    var running by remember(resetKey) { mutableStateOf(false) }

    LaunchedEffect(running, resetKey) {
        while (running && remaining > 0) {
            delay(1000)
            remaining--
            if (remaining == 0) {
                running = false
                onFinished()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (remaining == 0) "Time's up — check the dash light, then tap Next"
            else "⏳ just wait… don't touch anything",
            color = if (remaining == 0) CosmicTokens.Green else CosmicTokens.TextTertiary,
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "%d:%02d".format(remaining / 60, remaining % 60),
            color = CosmicTokens.TextPrimary, fontSize = 56.sp,
            fontWeight = FontWeight.Black
        )
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                remaining == 0 -> "Restart timer"
                running -> "Pause"
                remaining == totalSeconds -> "Start the wait"
                else -> "Keep waiting"
            },
            color = CosmicTokens.AccentCyan, fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                .pressClickable {
                    if (remaining == 0) {
                        remaining = totalSeconds
                        running = true
                    } else {
                        running = !running
                    }
                }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun BigPicture(icon: String, title: String, detail: String, pulsing: Boolean = false, obdPlug: Boolean = false) {
    val alpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "pulse")
        val a by transition.animateFloat(
            initialValue = 0.45f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "alpha"
        )
        a
    } else 1f

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (obdPlug) {
            ObdPlugPicture(Modifier.size(width = 190.dp, height = 170.dp)
                .graphicsLayer(alpha = alpha))
        } else {
            Text(icon, fontSize = 110.sp, modifier = Modifier.graphicsLayer(alpha = alpha))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, color = CosmicTokens.TextPrimary, fontSize = 27.sp,
            fontWeight = FontWeight.Bold, lineHeight = 34.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Text(detail, color = CosmicTokens.TextSecondary, fontSize = 16.sp,
            lineHeight = 23.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun InfoBlock(label: String, body: String) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(label.uppercase(), color = CosmicTokens.TextTertiary, fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(6.dp))
        Text(body, color = CosmicTokens.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(64.dp)
            .clip(RoundedCornerShape(50))
            .background(CosmicTokens.AccentGradient)
            .pressClickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFF0B0E14), fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SecondaryButton(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(54.dp)
            .clip(RoundedCornerShape(50))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(50))
            .pressClickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = CosmicTokens.TextPrimary, fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold)
    }
}

/**
 * A real OBD-II adapter, drawn: glossy dongle body with label and LED
 * trio, neck collar, and the trapezoidal 16-pin connector with two
 * rows of gold pins. (Not a wall-outlet plug.)
 */
@Composable
private fun ObdPlugPicture(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        rotate(degrees = -14f, pivot = Offset(cx, h / 2f)) {
            // Floor shadow
            drawOval(
                Color.Black.copy(alpha = 0.35f),
                topLeft = Offset(cx - w * 0.34f, h * 0.90f),
                size = Size(w * 0.68f, h * 0.07f)
            )
            // Dongle body — tapered glossy shell
            val body = Path().apply {
                moveTo(cx - w * 0.20f, h * 0.06f)
                lineTo(cx + w * 0.20f, h * 0.06f)
                lineTo(cx + w * 0.26f, h * 0.52f)
                lineTo(cx - w * 0.26f, h * 0.52f)
                close()
            }
            drawPath(body, Brush.horizontalGradient(
                listOf(Color(0xFF3A3F4C), Color(0xFF14161D), Color(0xFF2A2E3A)),
                startX = cx - w * 0.26f, endX = cx + w * 0.26f))
            drawPath(body, Color.White.copy(alpha = 0.18f),
                style = Stroke(width = 1.5f))
            // Grip ridges
            for (i in 0..3) {
                val y = h * (0.13f + i * 0.045f)
                drawLine(Color.White.copy(alpha = 0.10f),
                    Offset(cx - w * 0.17f, y), Offset(cx + w * 0.17f, y),
                    strokeWidth = 3f, cap = StrokeCap.Round)
            }
            // Label plate with violet/cyan stripe
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFF232733), Color(0xFF171B26))),
                topLeft = Offset(cx - w * 0.16f, h * 0.33f),
                size = Size(w * 0.32f, h * 0.15f),
                cornerRadius = CornerRadius(8f, 8f))
            drawRoundRect(
                Brush.horizontalGradient(
                    listOf(CosmicTokens.AccentViolet, CosmicTokens.AccentCyan)),
                topLeft = Offset(cx - w * 0.16f, h * 0.33f),
                size = Size(w * 0.32f, h * 0.028f),
                cornerRadius = CornerRadius(8f, 8f))
            for (i in 0..1) {
                val y = h * (0.405f + i * 0.035f)
                drawLine(Color.White.copy(alpha = 0.45f),
                    Offset(cx - w * 0.12f, y),
                    Offset(cx + w * (0.12f - i * 0.05f), y),
                    strokeWidth = 3f, cap = StrokeCap.Round)
            }
            // LED trio
            listOf(Color(0xFFF87171), Color(0xFFFBBF24), Color(0xFF34D399))
                .forEachIndexed { i, c ->
                    val lx = cx + (i - 1) * w * 0.11f
                    drawCircle(c.copy(alpha = 0.25f), w * 0.035f, Offset(lx, h * 0.545f))
                    drawCircle(c, w * 0.020f, Offset(lx, h * 0.545f))
                }
            // Neck collar
            drawRoundRect(
                Brush.horizontalGradient(
                    listOf(Color(0xFF2A2E3A), Color(0xFF101218), Color(0xFF2A2E3A)),
                    startX = cx - w * 0.22f, endX = cx + w * 0.22f),
                topLeft = Offset(cx - w * 0.22f, h * 0.58f),
                size = Size(w * 0.44f, h * 0.07f),
                cornerRadius = CornerRadius(6f, 6f))
            // Trapezoidal 16-pin OBD-II connector
            val plug = Path().apply {
                moveTo(cx - w * 0.30f, h * 0.65f)
                lineTo(cx + w * 0.30f, h * 0.65f)
                lineTo(cx + w * 0.24f, h * 0.88f)
                lineTo(cx - w * 0.24f, h * 0.88f)
                close()
            }
            drawPath(plug, Brush.horizontalGradient(
                listOf(Color(0xFF333845), Color(0xFF191C24), Color(0xFF2C303C)),
                startX = cx - w * 0.30f, endX = cx + w * 0.30f))
            drawPath(plug, Color.White.copy(alpha = 0.22f),
                style = Stroke(width = 1.5f))
            // Recessed cavity
            val cavity = Path().apply {
                moveTo(cx - w * 0.24f, h * 0.695f)
                lineTo(cx + w * 0.24f, h * 0.695f)
                lineTo(cx + w * 0.195f, h * 0.845f)
                lineTo(cx - w * 0.195f, h * 0.845f)
                close()
            }
            drawPath(cavity, Color(0xFF07080C))
            // Two rows of eight gold pins
            for (row in 0..1) {
                val y = h * (0.735f + row * 0.07f)
                val inset = w * (0.185f - row * 0.012f)
                for (i in 0..7) {
                    val x = cx - inset + (2f * inset) * i / 7f
                    drawRoundRect(
                        Brush.verticalGradient(
                            listOf(Color(0xFFF6D57A), Color(0xFFB8860B))),
                        topLeft = Offset(x - w * 0.011f, y - h * 0.016f),
                        size = Size(w * 0.022f, h * 0.032f),
                        cornerRadius = CornerRadius(2f, 2f))
                }
            }
        }
    }
}
