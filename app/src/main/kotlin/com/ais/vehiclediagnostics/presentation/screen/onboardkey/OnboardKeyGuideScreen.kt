package com.ais.vehiclediagnostics.presentation.screen.onboardkey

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.security.OnboardKeyProcedures
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.components.ModuleStatusRow
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlinx.coroutines.delay

/**
 * Add a key yourself — manufacturer-published onboard procedures.
 * The car does the learning; Cosmic guides steps and runs timers.
 * No adapter needed and nothing is sent to the car. Clearly
 * separate from OBD enrollment (pay-per-key), which is not yet
 * proven on a real car.
 */
@Composable
fun OnboardKeyGuideScreen(navController: NavController) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selected = selectedId?.let { OnboardKeyProcedures.byId(it) }

    ModuleScaffold(
        title = "Add a Key Yourself",
        subtitle = selected?.let { "${it.make} · ${it.title}" }
            ?: "No adapter needed — the car learns the key",
        onBack = {
            if (selected != null) selectedId = null else navController.popBackStack()
        },
        onAskOrion = { navController.navigate("assistant") },
        orionHint = "Ask ORION about keys…"
    ) {
        if (selected == null) {
            Text(
                "These are the procedures manufacturers print in owner's manuals. " +
                    "Most need working keys you already have. Pick your make — " +
                    "each one says exactly what it needs before you start.",
                color = CosmicTokens.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp
            )
            Spacer(Modifier.height(16.dp))
            OnboardKeyProcedures.procedures.forEach { proc ->
                ModuleStatusRow(
                    title = proc.make,
                    detail = proc.title,
                    color = CosmicTokens.AccentCyan,
                    onClick = { selectedId = proc.id }
                )
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "No working key at all? Only the GM 30-minute relearn covers some of " +
                    "those cars. Everything else is a locksmith/dealer job — Cosmic's " +
                    "OBD key programming is still in development and not yet proven.",
                color = CosmicTokens.Amber, fontSize = 13.sp, lineHeight = 19.sp
            )
            Spacer(Modifier.height(20.dp))
        } else {
            ProcedureGuide(selected)
        }
    }
}

@Composable
private fun ProcedureGuide(proc: OnboardKeyProcedures.Procedure) {
    var stepIndex by remember(proc.id) { mutableIntStateOf(-1) } // -1 = prep screen
    val haptics = LocalHapticFeedback.current

    Text(proc.summary, color = CosmicTokens.TextPrimary, fontSize = 15.sp, lineHeight = 21.sp)
    Spacer(Modifier.height(14.dp))

    if (stepIndex < 0) {
        InfoBlock("Applies to", proc.appliesTo)
        Spacer(Modifier.height(10.dp))
        InfoBlock("You need", proc.requires)
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CosmicTokens.SmokedGlass)
                .border(1.dp, CosmicTokens.Amber.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Text(
                "BEFORE YOU START",
                color = CosmicTokens.Amber, fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp
            )
            proc.warnings.forEach { warning ->
                Spacer(Modifier.height(8.dp))
                Text("•  $warning", color = CosmicTokens.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        PrimaryButton("Start — step 1 of ${proc.steps.size}") { stepIndex = 0 }
        Spacer(Modifier.height(20.dp))
        return
    }

    val step = proc.steps[stepIndex]
    val isLast = stepIndex == proc.steps.lastIndex

    // Progress dots
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        proc.steps.forEachIndexed { i, _ ->
            Box(
                modifier = Modifier
                    .size(if (i == stepIndex) 10.dp else 7.dp)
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
    Spacer(Modifier.height(16.dp))
    Text(
        "STEP ${stepIndex + 1} OF ${proc.steps.size}",
        color = CosmicTokens.TextTertiary, fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp
    )
    Spacer(Modifier.height(6.dp))
    Text(step.title, color = CosmicTokens.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    Text(step.detail, color = CosmicTokens.TextSecondary, fontSize = 15.sp, lineHeight = 22.sp)

    step.windowNote?.let { note ->
        Spacer(Modifier.height(12.dp))
        Text(
            "⏱ $note",
            color = CosmicTokens.Amber, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )
    }

    step.timerSeconds?.let { total ->
        Spacer(Modifier.height(18.dp))
        StepTimer(totalSeconds = total, resetKey = proc.id + stepIndex) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Spacer(Modifier.height(22.dp))
    if (!isLast) {
        PrimaryButton("Done — next step") { stepIndex++ }
    } else {
        PrimaryButton("Finished") { stepIndex = -1 }
    }
    Spacer(Modifier.height(10.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            if (stepIndex == 0) "Back to prep" else "Previous step",
            color = CosmicTokens.AccentCyan, fontSize = 14.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { stepIndex-- }
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
        Text(
            "Start over",
            color = CosmicTokens.TextTertiary, fontSize = 14.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { stepIndex = 0 }
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }

    Spacer(Modifier.height(18.dp))
    InfoBlock("If it doesn't work", proc.ifItFails)
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun StepTimer(totalSeconds: Int, resetKey: String, onFinished: () -> Unit) {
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

    val minutes = remaining / 60
    val seconds = remaining % 60
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (remaining == 0) "Time's up — check the light, then continue"
            else "Wait timer",
            color = if (remaining == 0) CosmicTokens.Green else CosmicTokens.TextTertiary,
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "%d:%02d".format(minutes, seconds),
            color = CosmicTokens.TextPrimary, fontSize = 44.sp, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(
                when {
                    remaining == 0 -> "Restart timer"
                    running -> "Pause"
                    remaining == totalSeconds -> "Start timer"
                    else -> "Resume"
                },
                color = CosmicTokens.AccentCyan, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        if (remaining == 0) {
                            remaining = totalSeconds
                            running = true
                        } else {
                            running = !running
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
            if (remaining != totalSeconds && remaining != 0) {
                Text(
                    "Reset",
                    color = CosmicTokens.TextTertiary, fontSize = 15.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { running = false; remaining = totalSeconds }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun InfoBlock(label: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(
            label.uppercase(),
            color = CosmicTokens.TextTertiary, fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(body, color = CosmicTokens.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(50))
            .background(CosmicTokens.AccentGradient)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFF0B0E14), fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}
