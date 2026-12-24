package com.ais.vehiclediagnostics.presentation.screen.seedcracker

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.security.AccessPath
import com.ais.vehiclediagnostics.data.security.BrandCatalog
import com.ais.vehiclediagnostics.data.security.CrackOutcome
import com.ais.vehiclediagnostics.data.security.SeedKeyLearningTool
import com.ais.vehiclediagnostics.data.security.SeedKeyPair
import com.ais.vehiclediagnostics.data.security.SeedKeyProfile
import com.ais.vehiclediagnostics.data.security.SeedKeyRegistry
import com.ais.vehiclediagnostics.data.security.SeedKeyTransform
import com.ais.vehiclediagnostics.data.security.seedBuiltInsIfAbsent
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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.ais.vehiclediagnostics.presentation.components.CosmicButton
import com.ais.vehiclediagnostics.presentation.components.CosmicOutlinedButton
import com.ais.vehiclediagnostics.presentation.components.CosmicDropdownMenuItem

@HiltViewModel
class SeedCrackerViewModel @Inject constructor(
    private val registry: SeedKeyRegistry,
    private val obdRepository: OBDRepository,
    private val activeOBDManager: ActiveOBDManager,
) : ViewModel() {

    data class UiState(
        val pairs: List<SeedKeyPair> = emptyList(),
        val result: SeedKeyTransform? = null,
        val resultError: Boolean = false,
        val saved: Boolean = false,
        val onCarLog: List<String> = emptyList(),
        val runningOnCar: Boolean = false,
        val adapterConnected: Boolean = false,
    )

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    var onCarSend: (suspend (String) -> String)? = null
    var startSession: (suspend () -> Unit)? = null
    var endSession: (suspend () -> Unit)? = null

    init {
        seedBuiltInsIfAbsent(registry)
        viewModelScope.launch {
            activeOBDManager.connectionState.collect { state ->
                val connected = state is ConnectionState.Connected
                _ui.update { it.copy(adapterConnected = connected) }
                if (connected) {
                    onCarSend = { cmd -> obdRepository.sendCommand(cmd) }
                    startSession = { obdRepository.sendCommand("10 03") }
                    endSession = { runCatching { obdRepository.sendCommand("10 01") } }
                } else {
                    onCarSend = null
                    startSession = null
                    endSession = null
                }
            }
        }
    }

    fun addPair(seedHex: String, keyHex: String) {
        val seed = seedHex.trim().uppercase().replace(" ", "")
        val key = keyHex.trim().uppercase().replace(" ", "")
        if (seed.isEmpty() || key.isEmpty()) return
        if (seed.any { it !in '0'..'9' && it !in 'A'..'F' }) return
        if (key.any { it !in '0'..'9' && it !in 'A'..'F' }) return
        if (seed.length % 2 != 0 || key.length % 2 != 0) return
        _ui.update {
            it.copy(
                pairs = it.pairs + SeedKeyPair(seed, key),
                result = null,
                resultError = false,
                saved = false,
            )
        }
    }

    fun loadCapturedPairs() {
        _ui.update {
            it.copy(
                pairs = (it.pairs + BrandCatalog.capturedCorpus).distinctBy { p -> "${p.seedHex}|${p.keyHex}" },
                result = null,
                resultError = false,
                saved = false,
            )
        }
    }

    fun removePair(index: Int) {
        _ui.update { state ->
            state.copy(
                pairs = state.pairs.filterIndexed { i, _ -> i != index },
                result = null,
                resultError = false,
                saved = false,
            )
        }
    }

    fun crack() {
        // Disabled: brute-force seed/key search removed.
        val found: com.ais.vehiclediagnostics.data.security.SeedKeyTransform? = null
        _ui.update {
            it.copy(
                result = found,
                resultError = found == null && _ui.value.pairs.size >= 2,
                saved = false,
            )
        }
    }

    fun saveProfile(oem: String, module: String, secLevel: Int) {
        val transform = _ui.value.result ?: return
        registry.save(
            SeedKeyProfile(
                oem = oem.uppercase(),
                module = module.uppercase(),
                secLevelHex = "%02X".format(secLevel),
                transform = transform,
                rawKeyHex = null,
                validatedPairCount = _ui.value.pairs.size,
                capturedAtEpochMs = System.currentTimeMillis(),
                source = "cracker",
            )
        )
        _ui.update { it.copy(saved = true) }
    }

    fun runOnCar(oem: String, module: String, secLevel: Int, backdoorKeyHex: String?) {
        _ui.update { it.copy(onCarLog = listOf("On-car brute force/backdoor attempts are disabled. Only documented transforms run.")) }
        return
        val send = onCarSend ?: return
        if (_ui.value.runningOnCar) return
        viewModelScope.launch {
            _ui.update { it.copy(runningOnCar = true, onCarLog = listOf("Asking the car...")) }
            val log = mutableListOf<String>()
            val tool = SeedKeyLearningTool(
                send = send,
                registry = registry,
                startSession = startSession,
                endSession = endSession,
            )
            val outcome = tool.discoverOnCar(
                oem = oem,
                module = module,
                secLevel = secLevel,
                backdoorKeyHex = backdoorKeyHex,
                onAttempt = { desc, ok ->
                    log.add(0, (if (ok) "ACCEPTED " else "Rejected ") + desc)
                    _ui.update { state -> state.copy(onCarLog = log.toList()) }
                },
                onEvent = { event ->
                    log.add(0, event)
                    _ui.update { state -> state.copy(onCarLog = log.toList()) }
                },
            )
            _ui.update { state ->
                state.copy(
                    result = (outcome as? CrackOutcome.Found)?.transform ?: state.result,
                    runningOnCar = false,
                    onCarLog = log + when (outcome) {
                        is CrackOutcome.Found -> listOf(
                            if (outcome.rawKeyHex != null) {
                                "Raw key accepted and saved for this module."
                            } else {
                                "Found and saved. This module can now use the learned math profile."
                            }
                        )
                        CrackOutcome.AlreadyUnlocked -> listOf(
                            "Module already unlocked. It can accept any key at this level."
                        )
                        CrackOutcome.NotFound -> listOf(
                            "No candidate was accepted. Enter known seed/key pairs below."
                        )
                    },
                )
            }
        }
    }
}

@Composable
fun SeedCrackerScreen(
    navController: NavController,
    vm: SeedCrackerViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsStateWithLifecycle()
    var seedIn by rememberSaveable { mutableStateOf("") }
    var keyIn by rememberSaveable { mutableStateOf("") }

    val brands = rememberSaveable { BrandCatalog.entries.map { it.oem }.toSet().sorted() }
    var selectedBrand by rememberSaveable { mutableStateOf("GM") }
    var customAdvanced by rememberSaveable { mutableStateOf(false) }
    var oemIn by rememberSaveable { mutableStateOf("GM") }
    var moduleIn by rememberSaveable { mutableStateOf("24B") }
    var secLevelIn by rememberSaveable { mutableStateOf("03") }
    var brandExpanded by rememberSaveable { mutableStateOf(false) }

    val brand = BrandCatalog.byOem(selectedBrand)
    LaunchedEffect(selectedBrand, customAdvanced) {
        if (!customAdvanced && brand != null) {
            oemIn = brand.oem
            moduleIn = brand.defaultModule
            secLevelIn = brand.defaultSecLevelHex
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        CosmicBackdrop(motionOn = motionEnabled())
        AISTopBar(
            title = "Seed Cracker",
            subtitle = "Brand-aware seed/key pack (v4)",
            onBackClick = { navController.popBackStack() },
        )

        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "No fake success. We either unlock with known math, learned math, PIN/timed path, or we stop.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                CosmicOutlinedButton(
                    onClick = { brandExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Brand: $selectedBrand")
                }
                DropdownMenu(
                    expanded = brandExpanded,
                    onDismissRequest = { brandExpanded = false },
                ) {
                    brands.forEach { oem ->
                        CosmicDropdownMenuItem(
                            text = { Text(oem) },
                            onClick = {
                                selectedBrand = oem
                                brandExpanded = false
                            },
                        )
                    }
                }
            }

            brand?.let { b ->
                AISCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "${b.family} · ${b.path.name.replace("_", " ")}",
                        color = AISBlue,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        b.note,
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            CosmicOutlinedButton(
                onClick = { customAdvanced = !customAdvanced },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (customAdvanced) "Hide advanced custom fields" else "Show advanced custom fields")
            }

            if (customAdvanced) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = oemIn,
                        onValueChange = { oemIn = it.uppercase() },
                        label = { Text("OEM") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = moduleIn,
                        onValueChange = { moduleIn = it.uppercase() },
                        label = { Text("Module") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = secLevelIn,
                        onValueChange = { secLevelIn = it.uppercase().take(2) },
                        label = { Text("27 level") },
                        modifier = Modifier.weight(0.7f),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = seedIn,
                    onValueChange = { seedIn = it.uppercase() },
                    label = { Text("Seed hex") },
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = keyIn,
                    onValueChange = { keyIn = it.uppercase() },
                    label = { Text("Key hex") },
                    modifier = Modifier.weight(1f),
                )
            }

            CosmicButton(
                onClick = {
                    vm.addPair(seedIn, keyIn)
                    seedIn = ""
                    keyIn = ""
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                val needed = (2 - state.pairs.size).coerceAtLeast(0)
                Text(if (needed > 0) "Add Pair ($needed more to crack)" else "Add Pair")
            }

            CosmicOutlinedButton(
                onClick = vm::loadCapturedPairs,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Load captured pairs") }

            AISCard(modifier = Modifier.fillMaxWidth()) {
                if (state.pairs.isEmpty()) {
                    Text("No pairs yet.", color = TextDim)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((state.pairs.size * 34).coerceAtMost(220).dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(state.pairs) { index, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "${pair.seedHex} -> ${pair.keyHex}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                )
                                CosmicOutlinedButton(onClick = { vm.removePair(index) }) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }

            CosmicButton(
                onClick = vm::crack,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.pairs.size >= 2,
            ) {
                Text("Crack from pairs")
            }

            state.result?.let { result ->
                Text(
                    "${result.describe()} - reproduces all ${state.pairs.size} pairs",
                    color = AISBlue,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (state.resultError) {
                Text(
                    "No simple formula fits these pairs. Capture more true pairs from a working tool.",
                    color = Color(0xFFFF7B7B),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (state.result != null) {
                CosmicButton(
                    onClick = { vm.saveProfile(oemIn, moduleIn, secLevelIn.toIntOrNull(16) ?: 3) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.saved) "Saved profile" else "Save validated profile")
                }
            }

            Divider(color = Color.White.copy(alpha = 0.18f))

            when (brand?.path) {
                AccessPath.TIMED -> {
                    CosmicButton(
                        onClick = { navController.navigate(Routes.ONBOARD_KEY) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Open timed onboard procedure") }
                }

                AccessPath.PIN -> {
                    CosmicButton(
                        onClick = { navController.navigate(Routes.SECURITY) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Open PIN / NATS flow") }
                }

                AccessPath.VENDOR -> {
                    AISCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Vendor-managed flow. Pair using the car manufacturer's official procedure.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                else -> Unit
            }

            CosmicButton(
                onClick = {
                    vm.runOnCar(
                        oem = oemIn,
                        module = moduleIn,
                        secLevel = secLevelIn.toIntOrNull(16) ?: 3,
                        backdoorKeyHex = brand?.backdoorKeyHex,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = state.adapterConnected && !state.runningOnCar,
            ) {
                Text(if (state.runningOnCar) "Testing on the car..." else "Try on the car")
            }
            if (!state.adapterConnected) {
                Text("Connect an OBD adapter to enable on-car mode.", color = TextDim)
            }
            state.onCarLog.forEach {
                Text(it, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

