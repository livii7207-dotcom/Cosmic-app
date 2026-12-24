package com.ais.vehiclediagnostics.presentation.screen.keyvault

import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.local.SavedKey
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.components.EmptyStateView
import com.ais.vehiclediagnostics.presentation.theme.*
import com.ais.vehiclediagnostics.presentation.components.pressClickable
import com.ais.vehiclediagnostics.presentation.components.CosmicButton
import com.ais.vehiclediagnostics.presentation.components.CosmicTextButton
import com.ais.vehiclediagnostics.presentation.components.CosmicOutlinedButton
import com.ais.vehiclediagnostics.presentation.components.CosmicIconButton
import com.ais.vehiclediagnostics.presentation.components.CosmicRadioButton

/**
 * Key vault — one simple idea: a photo of each key, what car it's for,
 * and the cut code only if you know it. Each key shows what a locksmith
 * would need. Photos and notes stay on this phone.
 */
@Composable
fun KeyVaultScreen(
    navController: NavController,
    viewModel: KeyVaultViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) viewModel.confirmPhoto()
        pendingPhotoUri = null
    }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> viewModel.onGalleryPhotoPicked(uri) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AISTopBar(
            title = "My keys",
            subtitle = "Photos and notes, on this phone only",
            onBackClick = { navController.cardBack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (state.keys.isEmpty() && !state.showAddForm) {
                item {
                    EmptyStateView(
                        icon = Icons.Default.VpnKey,
                        title = "No keys saved yet",
                        subtitle = "Save a photo of a key so you always know which car it's for — and what a locksmith would need to copy it."
                    )
                }
            }

            items(state.keys, key = { it.id }) { key ->
                SavedKeyCard(
                    key = key,
                    viewModel = viewModel,
                    onDelete = { viewModel.deleteKey(key) },
                    onTakePhoto = {
                        viewModel.setPhotoTarget(key.id)
                        val (_, uri) = viewModel.newPhotoFile()
                        pendingPhotoUri = uri
                        cameraLauncher.launch(uri)
                    },
                    onPickPhoto = {
                        viewModel.setPhotoTarget(key.id)
                        galleryLauncher.launch("image/*")
                    }
                )
            }

            if (state.showAddForm) {
                item {
                    AddKeyForm(
                        state = state,
                        viewModel = viewModel,
                        onTakePhoto = {
                            viewModel.setPhotoTarget(null)
                            val (_, uri) = viewModel.newPhotoFile()
                            pendingPhotoUri = uri
                            cameraLauncher.launch(uri)
                        },
                        onPickPhoto = {
                            viewModel.setPhotoTarget(null)
                            galleryLauncher.launch("image/*")
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }

        if (!state.showAddForm) {
            CosmicButton(
                onClick = { viewModel.showAddForm() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AISBlue,
                    contentColor = Color(0xFF0B0E14)
                )
            ) {
                Text("Add a key", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SavedKeyCard(
    key: SavedKey,
    viewModel: KeyVaultViewModel,
    onDelete: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit
) {
    var showLocksmithInfo by remember { mutableStateOf(false) }
    var editingNotes by remember(key.id) { mutableStateOf(false) }
    var notesDraft by remember(key.id, key.notes) { mutableStateOf(key.notes) }
    val bitmap = remember(key.photoFileName) {
        viewModel.photoBytes(key.photoFileName)?.let { bytes ->
            val options = BitmapFactory.Options().apply { inSampleSize = 4 }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        }
    }

    AISCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Photo of ${key.nickname}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CosmicColors.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.VpnKey, null, tint = CosmicColors.textDim, modifier = Modifier.size(28.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(key.nickname, style = MaterialTheme.typography.titleSmall, color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold)
                if (key.carDescription.isNotBlank()) {
                    Text(key.carDescription, style = MaterialTheme.typography.bodySmall, color = CosmicColors.textSecondary)
                }
                Text(key.keyType, style = MaterialTheme.typography.bodySmall, color = CosmicColors.textDim)
            }
            CosmicIconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, "Delete key", tint = CosmicColors.textDim)
            }
        }

        Spacer(Modifier.height(10.dp))
        CosmicTextButton(
            onClick = { showLocksmithInfo = !showLocksmithInfo },
            contentPadding = PaddingValues(0.dp)
        ) {
            Text(
                if (showLocksmithInfo) "Hide what a locksmith needs" else "What a locksmith needs",
                color = AISBlue
            )
        }
        if (showLocksmithInfo) {
            Spacer(Modifier.height(4.dp))
            LocksmithLine("Car", key.carDescription.ifBlank { "Not noted" })
            LocksmithLine("VIN", key.vin.ifBlank { "Not noted" })
            LocksmithLine("Key type", key.keyType)
            LocksmithLine(
                "Cut code",
                key.cutCode.ifBlank { "Not saved — a locksmith can cut by VIN or from the original key" }
            )
        }

        // Fob photo + notes for this saved key/vehicle. Both stay on
        // this phone (photo encrypted at rest, notes with the key).
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CosmicOutlinedButton(
                onClick = onPickPhoto,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.PhotoLibrary, null, tint = AISBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (key.photoFileName == null) "Pick fob photo" else "Change photo",
                    color = AISBlue
                )
            }
            CosmicOutlinedButton(
                onClick = onTakePhoto,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CameraAlt, null, tint = AISBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Take photo", color = AISBlue)
            }
        }

        Spacer(Modifier.height(10.dp))
        if (editingNotes) {
            KeyField(
                "Notes", notesDraft,
                "e.g. Fob battery CR2032 · spare in kitchen drawer",
                { notesDraft = it },
                singleLine = false
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CosmicButton(
                    onClick = {
                        viewModel.updateKeyNotes(key.id, notesDraft)
                        editingNotes = false
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AISBlue,
                        contentColor = Color(0xFF0B0E14)
                    )
                ) {
                    Text("Save notes", fontWeight = FontWeight.Bold)
                }
                CosmicTextButton(onClick = {
                    notesDraft = key.notes
                    editingNotes = false
                }) {
                    Text("Cancel", color = CosmicColors.textSecondary)
                }
            }
        } else {
            if (key.notes.isNotBlank()) {
                Text(
                    key.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textPrimary
                )
                Spacer(Modifier.height(2.dp))
            }
            CosmicTextButton(
                onClick = { editingNotes = true },
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    if (key.notes.isBlank()) "Add notes" else "Edit notes",
                    color = AISBlue
                )
            }
        }
    }
}

@Composable
private fun LocksmithLine(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            "$label: ",
            style = MaterialTheme.typography.bodySmall,
            color = CosmicColors.textSecondary,
            fontWeight = FontWeight.SemiBold
        )
        Text(value, style = MaterialTheme.typography.bodySmall, color = CosmicColors.textPrimary)
    }
}

@Composable
private fun AddKeyForm(
    state: KeyVaultUiState,
    viewModel: KeyVaultViewModel,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit
) {
    AISCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Add a key",
            style = MaterialTheme.typography.titleSmall,
            color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CosmicOutlinedButton(
                onClick = onTakePhoto,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CameraAlt, null, tint = AISBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Take photo", color = AISBlue)
            }
            CosmicOutlinedButton(
                onClick = onPickPhoto,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.PhotoLibrary, null, tint = AISBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("From gallery", color = AISBlue)
            }
        }
        if (state.photoFileName != null) {
            Spacer(Modifier.height(8.dp))
            Text("Photo added.", style = MaterialTheme.typography.bodySmall, color = StatusGood)
        }

        Spacer(Modifier.height(12.dp))
        KeyField("Key name", state.nickname, "e.g. Main key", viewModel::updateNickname)
        KeyField("Car", state.carDescription, "e.g. 2019 Honda Civic", viewModel::updateCarDescription)
        KeyField("VIN", state.vin, "17 characters", viewModel::updateVin)

        Spacer(Modifier.height(10.dp))
        Text("Key type", style = MaterialTheme.typography.labelMedium, color = CosmicColors.textSecondary, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            viewModel.keyTypes().forEach { type ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .pressClickable { viewModel.updateKeyType(type) }
                        .border(
                            1.dp,
                            if (state.keyType == type) AISBlue else CosmicColors.divider,
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    CosmicRadioButton(
                        selected = state.keyType == type,
                        onClick = { viewModel.updateKeyType(type) },
                        colors = RadioButtonDefaults.colors(selectedColor = AISBlue)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(type, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.textPrimary)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        KeyField("Cut code (optional)", state.cutCode, "Only if you know it — leave blank if not", viewModel::updateCutCode)
        KeyField(
            "Notes (optional)", state.notes,
            "e.g. Fob battery CR2032 · spare in kitchen drawer",
            viewModel::updateNotes,
            singleLine = false
        )

        Spacer(Modifier.height(16.dp))
        CosmicButton(
            onClick = { viewModel.saveKey() },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = AISBlue,
                contentColor = Color(0xFF0B0E14)
            )
        ) {
            Text("Save key", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        CosmicTextButton(
            onClick = { viewModel.hideAddForm() },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Cancel", color = CosmicColors.textSecondary)
        }
    }
}

@Composable
private fun KeyField(
    label: String,
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = CosmicColors.textPrimary,
            unfocusedTextColor = CosmicColors.textPrimary,
            focusedLabelColor = CosmicColors.textSecondary,
            unfocusedLabelColor = CosmicColors.textDim
        )
    )
    Spacer(Modifier.height(10.dp))
}
