package com.ais.vehiclediagnostics.presentation.screen.servicereset

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.BuildConfig
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlinx.coroutines.delay

private data class ResetInfo(val title: String, val whenText: String, val detail: String)

private fun resetInfo(id: String): ResetInfo = when (id) {
    "epb" -> ResetInfo(
        "Electronic Parking Brake (EPB) Service Mode",
        "For rear brake work",
        "Puts the electric parking brake into service mode so rear pads can be changed safely. The exact procedure is make-specific and must be validated per vehicle before Cosmic sends any command."
    )
    "bms" -> ResetInfo(
        "Battery Registration / BMS Reset",
        "After replacing the battery",
        "Tells the car a new battery was fitted so charging adapts to it. The exact procedure is make-specific and must be validated per vehicle before Cosmic sends any command."
    )
    "steering" -> ResetInfo(
        "Steering Angle Calibration",
        "After alignment or suspension work",
        "Re-centres the steering angle sensor so stability control reads straight-ahead correctly. The exact procedure is make-specific and must be validated per vehicle before Cosmic sends any command."
    )
    else -> ResetInfo(
        "Oil Life Reset",
        "After an oil change",
        "Resets the oil-life monitor after an oil change. Many cars also allow this from the dash menu; the OBD procedure is make-specific and must be validated per vehicle before Cosmic sends any command."
    )
}

/**
 * Service reset page. In debug builds the flow runs as a clearly
 * labelled simulation (no vehicle commands). Release builds show the
 * same page and explanation; a real procedure only appears once it is
 * validated per vehicle — never a faked reset.
 */
@Composable
fun ServiceResetScreen(navController: NavController, resetId: String) {
    val info = resetInfo(resetId)
    var running by remember { mutableStateOf(false) }
    var step by remember { mutableIntStateOf(0) }
    var done by remember { mutableStateOf(false) }
    val steps = listOf(
        "Checking adapter connection (simulation)",
        "Identifying vehicle module (simulation)",
        "Preparing reset procedure (simulation)",
        "Verifying result (simulation)"
    )
    LaunchedEffect(running) {
        if (running) {
            done = false
            for (i in steps.indices) {
                step = i
                delay(700)
            }
            running = false
            done = true
        }
    }
    ModuleScaffold(
        title = info.title,
        subtitle = info.whenText,
        onBack = { navController.popBackStack() },
        onAskOrion = {
            navController.navigate(
                "assistant?query=" + android.net.Uri.encode("How do I do ${info.title} on my car?")
            ) { launchSingleTop = true }
        },
        orionHint = "Ask ORION about this reset…"
    ) {
        Spacer(Modifier.height(16.dp))
        Text(info.detail, color = CosmicTokens.TextSecondary, fontSize = 15.sp)
        Spacer(Modifier.height(16.dp))
        if (BuildConfig.DEBUG) {
            Text(
                "DEBUG SIMULATION — no commands are sent to the car.",
                color = CosmicTokens.Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(12.dp))
            if (running) {
                CircularProgressIndicator(color = CosmicTokens.AccentCyan)
                Spacer(Modifier.height(10.dp))
                Text(steps[step], color = CosmicTokens.TextPrimary, fontSize = 15.sp)
            } else if (done) {
                Text(
                    "Simulation complete. This is the flow the real, per-vehicle validated procedure will use.",
                    color = CosmicTokens.Green, fontSize = 15.sp
                )
                Spacer(Modifier.height(12.dp))
            }
            Text(
                if (running) "Running…" else if (done) "Run simulation again" else "Run simulation",
                color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(CosmicTokens.AccentGradient)
                    .clickable(enabled = !running) { running = true }
                    .padding(vertical = 14.dp)
            )
        } else {
            Text(
                "This reset needs a make-specific procedure validated for your exact vehicle. Ask ORION below for the manual dash-menu method for your car in the meantime.",
                color = CosmicTokens.TextPrimary, fontSize = 15.sp
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}
