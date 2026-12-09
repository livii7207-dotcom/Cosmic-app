package com.ais.vehiclediagnostics.presentation.screen.legal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.theme.AISBlue
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors.background
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors.textDim
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors.textPrimary
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors.textSecondary

/**
 * LegalFirstRunScreen: shown once, before the app can be used.
 *
 * Simple-first: a short plain-English summary, the full text one tap
 * away, and one big button — "I understand and agree". Nothing else
 * to do here. Acceptance is stored locally (see [onAgreed]); users
 * who already accepted never see this screen again.
 */
@Composable
fun LegalFirstRunScreen(onAgreed: () -> Unit) {
    var showFullText by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Before you start",
                style = MaterialTheme.typography.headlineMedium,
                color = CosmicColors.textPrimary, fontWeight = FontWeight.Bold
            )
            Text(
                "A few things to know before using Cosmic. Short version " +
                    "first — the full terms are right below if you want them.",
                style = MaterialTheme.typography.bodyMedium,
                color = CosmicColors.textSecondary, lineHeight = 22.sp
            )

            AISCard(modifier = Modifier.fillMaxWidth()) {
                LegalContent.summaryPoints.forEach { point ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.Check, null,
                            tint = AISBlue, modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            point,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicColors.textPrimary, lineHeight = 22.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            OutlinedButton(
                onClick = { showFullText = !showFullText },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    if (showFullText) "Hide the full terms" else "Read the full terms",
                    color = AISBlue, fontWeight = FontWeight.SemiBold
                )
            }

            if (showFullText) {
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
            }

            Text(
                "This is a plain-English summary, not legal advice.",
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textDim, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // One clear action: agree and continue.
        Button(
            onClick = onAgreed,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AISBlue,
                contentColor = Color(0xFF080C10)
            )
        ) {
            Text("I understand and agree", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
    }
}
