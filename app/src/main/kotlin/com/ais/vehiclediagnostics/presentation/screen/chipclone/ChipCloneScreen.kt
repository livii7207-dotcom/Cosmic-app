package com.ais.vehiclediagnostics.presentation.screen.chipclone

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.components.CosmicBackdrop
import com.ais.vehiclediagnostics.presentation.components.motionEnabled
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.AISBlue
import com.ais.vehiclediagnostics.presentation.theme.BackgroundDark
import com.ais.vehiclediagnostics.presentation.theme.TextDim
import com.ais.vehiclediagnostics.presentation.theme.TextPrimary
import com.ais.vehiclediagnostics.presentation.theme.TextSecondary
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Icon
import com.ais.vehiclediagnostics.presentation.components.CosmicButton
import com.ais.vehiclediagnostics.presentation.components.CosmicOutlinedButton
import com.ais.vehiclediagnostics.presentation.components.CosmicCheckbox

/**
 * Copy a key with a Chip Kit — honest not-available screen.
 *
 * The default-branch flow copied via a simulator and claimed
 * "Copy complete". That is dropped. Cloning needs a dedicated
 * cloner device to read the physical key; Cosmic has no validated
 * cloner hardware or protocol yet, so this screen explains that
 * and points at what does work: the onboard key guides, or a
 * locksmith with a real cloner.
 */
@Composable
fun ChipCloneScreen(
    navController: NavController,
    viewModel: ChipCloneViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
        CosmicBackdrop(motionOn = motionEnabled())
        Column(
            modifier = Modifier.fillMaxSize()
                .statusBarsPadding().navigationBarsPadding()
        ) {
            AISTopBar(
                title = "Copy a key with my Chip Kit",
                subtitle = "Not available yet — here's why",
                onBackClick = { navController.popBackStack() }
            )
            Column(
                modifier = Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Default.VpnKey,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    "Chip copying isn't available yet",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "We won't pretend a copy happened. When a real cloner " +
                        "is validated end-to-end — read, write, and verify " +
                        "on real keys — this is where it will live.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDim,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
                AISCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CosmicCheckbox(
                            checked = state.ownershipConfirmed,
                            onCheckedChange = viewModel::onOwnershipToggled
                        )
                        Text(
                            "I confirm I own this key, or have the owner's " +
                                "permission to copy it.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Kept for when copying is real — it doesn't start " +
                            "anything today.",
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.height(24.dp))
                CosmicButton(
                    onClick = { navController.navigate(Routes.ONBOARD_KEY) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AISBlue, contentColor = Color(0xFF080C10)
                    )
                ) {
                    Text("Add a key yourself instead", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                CosmicOutlinedButton(
                    onClick = { navController.navigate(Routes.SMART_KEY) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open the SmartKey guide", color = TextPrimary)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Need a copy today? A locksmith with a cloner can do " +
                        "fixed-code chips in minutes; crypto chips need " +
                        "their programming tool.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDim,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
