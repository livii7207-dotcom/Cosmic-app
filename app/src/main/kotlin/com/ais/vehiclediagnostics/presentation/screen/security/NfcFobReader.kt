package com.ais.vehiclediagnostics.presentation.screen.security

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import com.ais.vehiclediagnostics.presentation.components.pressClickable

/**
 * NFC fob tap, inside the Key Programmer card. Reader mode only
 * while this panel is open and listening is on; stops the moment
 * the panel closes. Shows only what the tag actually answers with:
 * UID, radio technologies, and NDEF records if present. Most car
 * fobs are not NFC tags and expose no key data this way — the
 * panel says so plainly instead of pretending a read happened.
 */
@Composable
fun NfcFobPanel() {
    val context = LocalContext.current
    val activity = context as? Activity
    val adapter = remember { NfcAdapter.getDefaultAdapter(context) }
    var listening by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }

    DisposableEffect(listening, activity) {
        val act = activity
        if (listening && adapter != null && act != null && adapter.isEnabled) {
            adapter.enableReaderMode(
                act,
                { tag -> result = describeTag(tag); listening = false },
                NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V or
                    NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,
                Bundle()
            )
        }
        onDispose {
            if (adapter != null && act != null) {
                runCatching { adapter.disableReaderMode(act) }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            "NFC fob tap",
            color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            when {
                adapter == null ->
                    "This phone has no NFC hardware, so a fob tap can't be read here."
                !adapter.isEnabled ->
                    "NFC is off on this phone. Turn NFC on in Android settings, then tap Read."
                listening ->
                    "Hold the fob flat against the back of the phone…"
                else ->
                    "Reads only what a tag answers with (UID, type, NDEF). Most car fobs aren't NFC tags and share no key data this way — if yours doesn't answer, nothing is wrong with the fob."
            },
            color = CosmicTokens.TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
        )
        val shown = result
        if (shown != null) {
            Spacer(Modifier.height(8.dp))
            Text(shown, color = Color(0xFF22D3EE), fontSize = 13.sp, lineHeight = 19.sp)
        }
        if (adapter != null && adapter.isEnabled) {
            Spacer(Modifier.height(10.dp))
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.7f), CircleShape)
                    .pressClickable {
                        if (listening) listening = false
                        else { result = null; listening = true }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (listening) "Stop listening" else "Read fob with NFC",
                    color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun describeTag(tag: Tag): String {
    val uid = tag.id?.joinToString(":") { "%02X".format(it) } ?: "—"
    val techs = tag.techList.orEmpty()
        .map { it.substringAfterLast('.') }
        .joinToString(", ")
        .ifBlank { "unknown" }
    val lines = mutableListOf("Tag UID: $uid", "Type: $techs")
    runCatching {
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.connect()
            val message = ndef.ndefMessage
            if (message != null) {
                message.records.forEach { record ->
                    val payload = record.payload ?: return@forEach
                    val text = runCatching {
                        String(payload, Charsets.UTF_8).filter { it.code >= 32 }
                    }.getOrDefault("")
                    if (text.isNotBlank()) lines += "NDEF: ${text.take(120)}"
                }
            }
            lines += "NDEF size: ${ndef.maxSize} bytes · writable: ${ndef.isWritable}"
            ndef.close()
        }
    }
    return lines.joinToString("\n")
}
