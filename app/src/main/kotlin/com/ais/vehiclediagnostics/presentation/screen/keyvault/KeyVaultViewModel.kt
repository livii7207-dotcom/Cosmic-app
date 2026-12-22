package com.ais.vehiclediagnostics.presentation.screen.keyvault

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.local.SavedKey
import com.ais.vehiclediagnostics.data.vin.VehicleIdentityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class KeyVaultUiState(
    val keys: List<SavedKey> = emptyList(),
    val showAddForm: Boolean = false,
    val nickname: String = "",
    val carDescription: String = "",
    val vin: String = "",
    val keyType: String = "Regular key",
    val cutCode: String = "",
    /** File name of the photo picked for the key being added, if any. */
    val photoFileName: String? = null,
    /** Notes typed for the key being added. */
    val notes: String = ""
)

private val KEY_TYPES = listOf("Regular key", "Key fob", "Push-to-start / smart key", "Not sure")

/**
 * Key vault: a photo of each key, what car it's for, and — only if the
 * user types it — the cut code. Nothing is ever invented here: no cut
 * code is guessed, and a key with no photo or cut code is fine.
 * Everything is stored on this phone only.
 */
@HiltViewModel
class KeyVaultViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localStore: LocalStore,
    private val vehicleIdentity: VehicleIdentityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        KeyVaultUiState(
            keys = localStore.getSavedKeys(),
            vin = vehicleIdentity.scannedVin.value
        )
    )
    val uiState: StateFlow<KeyVaultUiState> = _uiState.asStateFlow()

    fun keyTypes(): List<String> = KEY_TYPES

    fun showAddForm() {
        _uiState.update {
            it.copy(
                showAddForm = true,
                nickname = "",
                carDescription = localStore.getActiveProfile()?.let { p ->
                    listOf(p.year, p.carDescription).filter { s -> s.isNotBlank() }.joinToString(" ")
                } ?: "",
                vin = vehicleIdentity.scannedVin.value,
                keyType = KEY_TYPES[0],
                cutCode = "",
                photoFileName = null,
                notes = ""
            )
        }
    }

    fun hideAddForm() {
        // Don't leave an orphaned encrypted photo for a cancelled key.
        _uiState.value.photoFileName?.let { deletePhotoFile(it) }
        _uiState.update { it.copy(showAddForm = false, photoFileName = null) }
    }

    fun updateNickname(text: String) = _uiState.update { it.copy(nickname = text) }
    fun updateCarDescription(text: String) = _uiState.update { it.copy(carDescription = text) }
    fun updateVin(text: String) = _uiState.update {
        it.copy(vin = text.uppercase().filter { ch -> ch.isLetterOrDigit() })
    }
    fun updateKeyType(type: String) = _uiState.update { it.copy(keyType = type) }
    fun updateCutCode(text: String) = _uiState.update { it.copy(cutCode = text.trim()) }
    fun updateNotes(text: String) = _uiState.update { it.copy(notes = text) }

    /** Edit the notes on an already-saved key; stored locally with the key. */
    fun updateKeyNotes(keyId: String, notes: String) {
        val key = localStore.getSavedKeys().firstOrNull { it.id == keyId } ?: return
        localStore.saveKey(key.copy(notes = notes.trim()))
        _uiState.update { it.copy(keys = localStore.getSavedKeys()) }
    }

    private var pendingPhotoFileName: String? = null
    // Which saved key the next camera/gallery photo belongs to;
    // null = the add-key form. Set by the screen before launching.
    private var photoTargetKeyId: String? = null

    fun setPhotoTarget(keyId: String?) {
        photoTargetKeyId = keyId
    }

    /** A fresh app-private file for a camera photo; the screen passes its Uri to TakePicture. */
    fun newPhotoFile(): Pair<File, Uri> {
        val dir = File(context.filesDir, "keyvault").apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingPhotoFileName = file.name
        return file to uri
    }

    /** The camera photo was actually taken — encrypt it at rest, then keep it. */
    fun confirmPhoto() {
        val name = pendingPhotoFileName ?: return
        pendingPhotoFileName = null
        runCatching {
            com.ais.vehiclediagnostics.data.local.VaultCrypto
                .encryptFileInPlace(File(File(context.filesDir, "keyvault"), name))
        }
        val targetKeyId = photoTargetKeyId
        photoTargetKeyId = null
        if (targetKeyId != null) {
            attachPhotoToKey(targetKeyId, name)
        } else {
            // Replacing the add-form photo: drop the previous pick.
            _uiState.value.photoFileName
                ?.takeIf { it != name }?.let { deletePhotoFile(it) }
            _uiState.update { it.copy(photoFileName = name) }
        }
    }

    /** Point a saved key at its new photo file; the old photo is deleted. */
    private fun attachPhotoToKey(keyId: String, photoFileName: String) {
        val key = localStore.getSavedKeys().firstOrNull { it.id == keyId }
        if (key == null) {
            deletePhotoFile(photoFileName)
            return
        }
        key.photoFileName?.takeIf { it != photoFileName }
            ?.let { deletePhotoFile(it) }
        localStore.saveKey(key.copy(photoFileName = photoFileName))
        _uiState.update { it.copy(keys = localStore.getSavedKeys()) }
    }

    private fun deletePhotoFile(fileName: String) {
        try {
            File(File(context.filesDir, "keyvault"), fileName).delete()
        } catch (_: Exception) {
        }
    }

    /**
     * A picked photo (system photo picker / gallery) is copied into
     * app-private storage and encrypted at rest; the shared Uri is
     * never kept, so the photo survives the original being deleted.
     */
    fun onGalleryPhotoPicked(uri: Uri?) {
        val targetKeyId = photoTargetKeyId
        photoTargetKeyId = null
        if (uri == null) return
        try {
            val dir = File(context.filesDir, "keyvault").apply { mkdirs() }
            val file = File(dir, "${UUID.randomUUID()}.jpg")
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
                true
            } ?: false
            if (!copied) {
                file.delete()
                return
            }
            com.ais.vehiclediagnostics.data.local.VaultCrypto
                .encryptFileInPlace(file)
            if (targetKeyId != null) {
                attachPhotoToKey(targetKeyId, file.name)
            } else {
                _uiState.value.photoFileName
                    ?.takeIf { it != file.name }?.let { deletePhotoFile(it) }
                _uiState.update { it.copy(photoFileName = file.name) }
            }
        } catch (_: Exception) {
            // Photo could not be read — the key can still be saved without one.
        }
    }

    /** Decrypted photo bytes for display; the file on disk stays encrypted. */
    fun photoBytes(fileName: String?): ByteArray? =
        fileName?.let { File(File(context.filesDir, "keyvault"), it) }
            ?.takeIf { it.exists() }
            ?.let {
                com.ais.vehiclediagnostics.data.local.VaultCrypto
                    .readFileDecrypted(it)
            }

    fun saveKey() {
        val state = _uiState.value
        val nickname = state.nickname.trim().ifBlank { "My key" }
        localStore.saveKey(
            SavedKey(
                id = UUID.randomUUID().toString(),
                nickname = nickname,
                carDescription = state.carDescription.trim(),
                vin = state.vin.trim(),
                keyType = state.keyType,
                cutCode = state.cutCode.trim(),
                photoFileName = state.photoFileName,
                notes = state.notes.trim()
            )
        )
        _uiState.update {
            it.copy(keys = localStore.getSavedKeys(), showAddForm = false)
        }
    }

    fun deleteKey(key: SavedKey) {
        key.photoFileName?.let { deletePhotoFile(it) }
        localStore.deleteKey(key.id)
        _uiState.update { it.copy(keys = localStore.getSavedKeys()) }
    }
}
