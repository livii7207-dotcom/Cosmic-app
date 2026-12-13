package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors

/**
 * KeyCoverageCard: The honest answer to "which cars can this app
 * program a key for?" — shown on the Security screen and in the
 * pay-per-key flow so nobody pays $19.99 expecting a key the app
 * cannot program.
 *
 * No OEM has a validated OBD key profile yet, so roadmap brands
 * are named "listed, unvalidated" — never supported. Diagnostics
 * are separate: any 1996+
 * OBD-II car can be diagnosed. Everything else — 2020+ cars and
 * brands like Honda, Nissan, Hyundai/Kia, Mercedes and Tesla — is
 * "check by VIN, may need a locksmith/dealer", never a promise.
 * No coverage is claimed here that the app does not actually have.
 */
@Composable
fun KeyCoverageCard(modifier: Modifier = Modifier) {
    AISCard(modifier = modifier.fillMaxWidth()) {
        Text(
            "Which cars can it program a key for?",
            style = MaterialTheme.typography.titleSmall,
            color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Diagnostics work on any 1996+ car (OBD-II). OBD key programming " +
                "is listed but unvalidated for older cars — mostly pre-2018 — for GM, Ford, " +
                "Stellantis (Chrysler / Dodge / Ram / Jeep), Toyota / Lexus, " +
                "VW / Audi, and BMW / Mini.",
            style = MaterialTheme.typography.bodySmall,
            color = CosmicColors.textSecondary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Honest status: no per-make routine is validated on a real " +
                "car yet, so Cosmic will not attempt OBD enrollment — use " +
                "\"Add a Key Yourself\" where it applies. No credit is used.",
            style = MaterialTheme.typography.bodySmall,
            color = CosmicColors.textSecondary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Mazda support is coming. Honda needs a credentialed " +
                "locksmith (Cosmic identifies your key type below), and " +
                "Mercedes keys use specialist infrared hardware. For " +
                "2020+ cars and other brands, check by VIN — you may " +
                "need a locksmith or dealer.",
            style = MaterialTheme.typography.bodySmall,
            color = CosmicColors.textSecondary
        )
    }
}
