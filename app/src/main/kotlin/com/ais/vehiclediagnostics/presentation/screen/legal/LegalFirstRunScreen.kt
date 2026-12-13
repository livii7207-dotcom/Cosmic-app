package com.ais.vehiclediagnostics.presentation.screen.legal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.components.CosmicBackdrop
import com.ais.vehiclediagnostics.presentation.components.motionEnabled
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens

/**
 * LegalFirstRunScreen: shown once, before the app can be used.
 *
 * Minimal by design (Liv): short plain summary on one screen, full
 * text behind one link, one accept button. Nothing else.
 */
@Composable
fun LegalFirstRunScreen(onAgreed: () -> Unit) {
    var showFullText by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicTokens.BackgroundGradient)
    ) {
        CosmicBackdrop(motionOn = motionEnabled())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = CosmicTokens.ScreenPadding, vertical = 20.dp)
        ) {
            Text(
                "Before you start",
                color = CosmicTokens.TextPrimary,
                fontSize = 24.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "The short version:",
                color = CosmicTokens.TextSecondary, fontSize = 14.sp
            )
            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(CosmicTokens.SmokedGlass)
                        .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    LegalContent.summaryPoints.forEach { point ->
                        Row(verticalAlignment = Alignment.Top) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(CosmicTokens.Green.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Check, null,
                                    tint = CosmicTokens.Green,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                point,
                                color = CosmicTokens.TextPrimary,
                                fontSize = 14.sp, lineHeight = 20.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Text(
                    if (showFullText) "Hide full terms" else "Read the full terms",
                    color = CosmicTokens.AccentTint,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showFullText = !showFullText }
                        .padding(vertical = 6.dp)
                )

                if (showFullText) {
                    LegalContent.sections.forEach { section ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(CosmicTokens.SmokedGlass)
                                .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(22.dp))
                                .padding(18.dp)
                        ) {
                            Text(
                                section.title,
                                color = CosmicTokens.TextPrimary,
                                fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                section.body,
                                color = CosmicTokens.TextSecondary,
                                fontSize = 13.sp, lineHeight = 19.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CosmicTokens.AccentGradient)
                    .clickable(onClick = onAgreed),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "I understand and agree",
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 16.sp, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
