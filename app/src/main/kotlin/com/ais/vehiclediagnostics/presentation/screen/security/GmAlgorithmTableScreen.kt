package com.ais.vehiclediagnostics.presentation.screen.security

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.security.GmAlgorithmTable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GmAlgorithmTableScreen(navController: NavController) {
    val context = LocalContext.current
    var records by remember {
        mutableStateOf<List<GmAlgorithmTable.Record>>(emptyList())
    }
    var status by remember {
        mutableStateOf("No table imported.")
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)
                    ?.use { it.readBytes() }

                if (bytes == null) {
                    status = "Could not read the selected file."
                    records = emptyList()
                } else {
                    when (val result = GmAlgorithmTable.parse(bytes)) {
                        is GmAlgorithmTable.ParseResult.Success -> {
                            records = result.records
                            status = "Valid table: ${result.records.size} records loaded."
                        }
                        is GmAlgorithmTable.ParseResult.InvalidSize -> {
                            records = emptyList()
                            status = "Invalid file: ${result.actualBytes} bytes. Expected ${result.expectedBytes} bytes."
                        }
                    }
                }
            } catch (e: Exception) {
                records = emptyList()
                status = "Import failed: ${e.message ?: "Unknown error"}"
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("GM Algorithm Table") },
                navigationIcon = {
                    TextButton(onClick = { navController.popBackStack() }) {
                        Text("Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                "Read-only table inspector",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "Import a legacy GM table to inspect its raw records. " +
                    "This screen does not calculate keys, select algorithms, " +
                    "or communicate with a vehicle.",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { picker.launch(arrayOf("*/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Import GM Table")
            }

            Spacer(Modifier.height(12.dp))

            Text(
                status,
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(Modifier.height(12.dp))

            if (records.isNotEmpty()) {
                Text(
                    "Loaded ${records.size} records",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(records, key = { it.index }) { record ->
                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    "Record 0x%02X".format(record.index),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    record.toHex(),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
