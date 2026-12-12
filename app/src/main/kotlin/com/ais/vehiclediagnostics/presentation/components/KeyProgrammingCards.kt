package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.data.security.BlankKeyGuide
import com.ais.vehiclediagnostics.data.security.KeyType
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.AdapterHardwareClass
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens

/**
 * Adapter tier card: read-only vs key-writing class, honestly.
 * Key writing additionally needs a validated per-car profile —
 * hardware alone never unlocks enrollment.
 */
@Composable
fun AdapterTierCard(capability: AdapterCapability, modifier: Modifier = Modifier) {
    val (headline, detail, color) = when {
        capability.canWriteKeys -> Triple(
            "Key-writing class adapter",
            "${capability.adapterName} · ${capability.hardwareClass.label}. " +
                "OBD enrollment still needs a validated procedure for this exact car.",
            CosmicTokens.Green
        )
        capability.hardwareClass == AdapterHardwareClass.J2534_CLASS -> Triple(
            "J2534-class adapter — not driven yet",
            "Cosmic has no J2534 driver yet, so this adapter cannot program keys here. " +
                "Diagnostics need an ELM/STN adapter.",
            CosmicTokens.Amber
        )
        capability.hardwareClass == AdapterHardwareClass.STN_OBDLINK -> Triple(
            "STN adapter — diagnostics, key writing gated",
            "${capability.adapterName} is key-writing class hardware, but this " +
                "connection/tier does not qualify. Reconnect over classic Bluetooth or BLE.",
            CosmicTokens.Amber
        )
        else -> Triple(
            "Diagnostics adapter — read-only for keys",
            "${capability.adapterName} · ${capability.hardwareClass.label}. " +
                "Key programming needs Full-tier STN hardware (e.g. OBDLink MX+).",
            CosmicTokens.TextTertiary
        )
    }
    Column(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(headline, color = color, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(detail, color = CosmicTokens.TextSecondary, fontSize = 13.sp)
    }
}

/** Blank-key guidance card. No store links or prices — guidance only. */
@Composable
fun BlankKeyGuidanceCard(
    oem: VehicleOem,
    keyType: KeyType = KeyType.UNKNOWN,
    modifier: Modifier = Modifier
) {
    val guide = BlankKeyGuide.forOem(oem, keyType)
    Column(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text("The blank key you need", color = CosmicTokens.TextPrimary,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(guide.headline, color = CosmicTokens.AccentCyan, fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(guide.chipNote, color = CosmicTokens.TextSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Text(guide.bladeNote, color = CosmicTokens.TextSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            "Cosmic doesn't sell blanks yet — order the correct electronic blank " +
                "for your VIN/year, cut the blade, then program. A plain metal copy " +
                "will never start a transponder car.",
            color = CosmicTokens.TextTertiary, fontSize = 12.sp
        )
    }
}
