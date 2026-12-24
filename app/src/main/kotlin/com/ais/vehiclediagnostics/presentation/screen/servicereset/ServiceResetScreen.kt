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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import com.ais.vehiclediagnostics.presentation.components.pressClickable

private data class ResetInfo(
    val title: String,
    val whenText: String,
    val detail: String,
    /** Genuinely useful things to do with no adapter connected. */
    val withoutObd: List<String>
)

private fun resetInfo(id: String): ResetInfo = when (id) {
    "epb" -> ResetInfo(
        "Electronic Parking Brake (EPB) Service Mode",
        "For rear brake work",
        "Puts the electric parking brake into service mode so rear pads can be changed safely. The exact procedure is make-specific and must be validated per vehicle before Cosmic sends any command.",
        listOf(
            "Check pad thickness through the wheel spokes",
            "Listen for grinding/squealing and note which side",
            "Look for brake-fluid leaks at each rear caliper",
            "Ask ORION for the manual EPB release method for your exact car"
        )
    )
    "bms" -> ResetInfo(
        "Battery Registration / BMS Reset",
        "After replacing the battery",
        "Tells the car a new battery was fitted so charging adapts to it. The exact procedure is make-specific and must be validated per vehicle before Cosmic sends any command.",
        listOf(
            "Read the label on the new battery (type, Ah, CCA) — ORION can record it",
            "Check terminals are tight and corrosion-free",
            "Note slow cranking, dim lights, or start-stop warnings",
            "Ask ORION whether your car even needs registration"
        )
    )
    "steering" -> ResetInfo(
        "Steering Angle Calibration",
        "After alignment or suspension work",
        "Re-centres the steering angle sensor so stability control reads straight-ahead correctly. The exact procedure is make-specific and must be validated per vehicle before Cosmic sends any command.",
        listOf(
            "Check tyre pressures and uneven tyre wear",
            "Note if the steering wheel sits off-centre going straight",
            "Look for bent tie rods or fresh suspension damage",
            "Ask ORION what an alignment shop should check"
        )
    )
    else -> ResetInfo(
        "Oil Life Reset",
        "After an oil change",
        "Resets the oil-life monitor after an oil change. Many cars also allow this from the dash menu; the OBD procedure is make-specific and must be validated per vehicle before Cosmic sends any command.",
        listOf(
            "Check oil level and colour on the dipstick",
            "Note the mileage and date of the last change",
            "Look for leaks around the filter and drain plug",
            "Ask ORION for the dash-menu reset steps for your exact car"
        )
    )
}

/**
 * Service reset page. NO simulations anywhere (Liv, 2026-12-15):
 * the page explains the function, lists what can genuinely be done
 * without OBD2, and offers Connect Adapter + Ask ORION. A real
 * reset only runs once a per-vehicle procedure is validated —
 * never a faked or simulated run.
 */
@Composable
fun ServiceResetScreen(navController: NavController, resetId: String) {
    val info = resetInfo(resetId)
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CosmicTokens.SmokedGlass)
                .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                "What you can do without OBD2",
                color = CosmicTokens.TextPrimary, fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            info.withoutObd.forEach { item ->
                Text(
                    "•  $item",
                    color = CosmicTokens.TextSecondary, fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Connect adapter",
            color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(CosmicTokens.AccentGradient)
                .pressClickable { navController.navigate("connection") }
                .padding(vertical = 14.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Once a procedure is validated for your exact vehicle, ORION will " +
                "run this reset itself and ask for your confirmation first. " +
                "Until then it won't guess — and it never simulates.",
            color = CosmicTokens.TextTertiary, fontSize = 13.sp
        )
        Spacer(Modifier.height(20.dp))
    }
}
