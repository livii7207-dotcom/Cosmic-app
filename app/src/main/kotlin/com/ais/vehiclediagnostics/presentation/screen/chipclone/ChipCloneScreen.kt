package com.ais.vehiclediagnostics.presentation.screen.chipclone

import android.Manifest
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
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
import com.ais.vehiclediagnostics.presentation.components.ErrorBanner
import com.ais.vehiclediagnostics.presentation.components.LoadingSpinner
import com.ais.vehiclediagnostics.presentation.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState

/**
 * Copy a key with the Chip Kit — own-brand BLE accessory flow. No technical
 * jargon in any user-facing text here: no "BLE", "transponder", "T5577", etc.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ChipCloneScreen(
    navController: NavController,
    viewModel: ChipCloneViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Bluetooth runtime permissions (API 31+ — minSdk is 33, so always needed)
    // are requested up front, before start() ever tries to connect to the kit.
    val bluetoothPermissions = rememberMultiplePermissionsState(
        permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            emptyList()
        }
    )
    val bluetoothReady = bluetoothPermissions.permissions.isEmpty() ||
        bluetoothPermissions.allPermissionsGranted

    Box(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AISTopBar(
                title = "Copy a key with my Chip Kit",
                subtitle = "Standalone — no car or adapter needed",
                onBackClick = { navController.popBackStack() }
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (state.phase) {
                    ChipCloneViewModel.Phase.ENTER -> EnterScreen(
                        ownershipConfirmed = state.ownershipConfirmed,
                        error = state.error,
                        onOwnershipToggled = viewModel::onOwnershipToggled,
                        onStart = {
                            if (bluetoothReady) {
                                viewModel.start()
                            } else {
                                bluetoothPermissions.launchMultiplePermissionRequest()
                            }
                        }
                    )
                    ChipCloneViewModel.Phase.CONNECTING -> WorkingScreen(
                        title = "Connecting to your Chip Kit…",
                        subtitle = "Make sure it's turned on and nearby."
                    )
                    ChipCloneViewModel.Phase.PLACE_OLD_KEY -> WorkingScreen(
                        title = "Place your old key on the reader",
                        subtitle = "Lay it flat on the marked spot on the Chip Kit.",
                        actionLabel = "I've placed it",
                        onAction = viewModel::onOldKeyPlaced
                    )
                    ChipCloneViewModel.Phase.READING -> WorkingScreen(
                        title = "Reading your key…",
                        subtitle = "Keep it still for a few seconds."
                    )
                    ChipCloneViewModel.Phase.IDENTIFIED -> WorkingScreen(
                        title = state.message ?: "Key identified",
                        subtitle = "Now swap in a blank key to copy onto.",
                        actionLabel = "Continue",
                        onAction = viewModel::onBlankPlaced
                    )
                    ChipCloneViewModel.Phase.PLACE_BLANK -> WorkingScreen(
                        title = "Place a blank key on the reader",
                        subtitle = "Remove the old key and lay a fresh blank on the same spot.",
                        actionLabel = "I've placed the blank",
                        onAction = viewModel::onBlankPlaced
                    )
                    ChipCloneViewModel.Phase.WRITING -> WorkingScreen(
                        title = "Copying…",
                        subtitle = "Don't move the blank — this takes a few seconds."
                    )
                    ChipCloneViewModel.Phase.DONE -> DoneScreen(
                        onDone = { navController.popBackStack() },
                        onAnother = viewModel::retry
                    )
                }
            }
        }
    }
}

@Composable
private fun EnterScreen(
    ownershipConfirmed: Boolean,
    error: String?,
    onOwnershipToggled: (Boolean) -> Unit,
    onStart: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Key, null, tint = AISBlue, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(20.dp))
        Text(
            "Copy a key",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Place your old key and a blank key on your Chip Kit, and we'll copy it over. " +
                "No car, cables, or OBD adapter needed.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))

        AISCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = ownershipConfirmed,
                    onCheckedChange = onOwnershipToggled,
                    colors = CheckboxDefaults.colors(checkedColor = AISBlue)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "I confirm I own this key, or have the owner's permission to copy it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        if (error != null) {
            ErrorBanner(message = error, onRetry = onStart)
            Spacer(Modifier.height(16.dp))
        }

        Button(
            onClick = onStart,
            enabled = ownershipConfirmed,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AISBlue,
                contentColor = Color(0xFF080C10),
                disabledContainerColor = SurfaceVariant,
                disabledContentColor = TextDim
            )
        ) {
            Icon(Icons.Default.Bluetooth, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Start", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun WorkingScreen(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (onAction == null) {
            LoadingSpinner(size = 56.dp)
            Spacer(Modifier.height(24.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AISBlue, contentColor = Color(0xFF080C10))
            ) {
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DoneScreen(onDone: () -> Unit, onAnother: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.CheckCircle, null, tint = StatusGood, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(20.dp))
        Text(
            "Copy complete!",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "We checked the new key matches the old one. Try it in your car to confirm.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AISBlue, contentColor = Color(0xFF080C10))
        ) {
            Text("Done", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onAnother, modifier = Modifier.fillMaxWidth()) {
            Text("Copy another key")
        }
    }
}
