package com.ais.vehiclediagnostics.presentation.screen.legal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors.background
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors.textDim
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors.textPrimary
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors.textSecondary

/**
 * LegalScreen: the full legal page, reachable any time from Settings
 * and from the key-programming (pay-per-key) screen.
 *
 * Terms of Use, Privacy Policy summary and Liability Disclaimer, all
 * in plain English. Same text as the first-run screen — one source
 * ([LegalContent]) so the two can never drift apart.
 */
@Composable
fun LegalScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AISTopBar(
            title = "Legal",
            subtitle = "Terms, privacy and liability — in plain English",
            onBackClick = { navController.popBackStack() }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LegalContent.sections.forEach { section ->
                AISCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        section.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        section.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.textSecondary, lineHeight = 22.sp
                    )
                }
            }

            Text(
                "This is a plain-English summary, not legal advice, and it " +
                    "has not been reviewed by a lawyer.",
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textDim, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(80.dp))
        }
    }
}
