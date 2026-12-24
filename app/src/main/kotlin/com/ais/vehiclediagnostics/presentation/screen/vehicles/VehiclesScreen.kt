package com.ais.vehiclediagnostics.presentation.screen.vehicles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.components.EmptyStateView
import com.ais.vehiclediagnostics.presentation.theme.*
import com.ais.vehiclediagnostics.presentation.components.pressClickable
import com.ais.vehiclediagnostics.presentation.components.CosmicButton
import com.ais.vehiclediagnostics.presentation.components.CosmicTextButton
import com.ais.vehiclediagnostics.presentation.components.CosmicIconButton

/**
 * My cars: tap a car to switch to it. Each car shows one plain line
 * about its last scan. Adding a car is just a nickname and a VIN.
 */
@Composable
fun VehiclesScreen(
    navController: NavController,
    viewModel: VehiclesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AISTopBar(
            title = "My cars",
            subtitle = "Family & fleet — tap a car to switch",
            onBackClick = { navController.popBackStack() }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (state.profiles.isEmpty() && !state.showAddForm) {
                item {
                    EmptyStateView(
                        icon = Icons.Default.DirectionsCar,
                        title = "No cars added yet",
                        subtitle = "Add each car in your family or fleet with its VIN. The home screen will show the car you picked, and warn you here when one needs attention."
                    )
                }
            }

            items(state.profiles, key = { it.id }) { profile ->
                val isActive = profile.id == state.activeProfileId
                AISCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .pressClickable { viewModel.switchTo(profile) }
                        .border(
                            1.dp,
                            if (isActive) AISBlue else CosmicColors.divider,
                            RoundedCornerShape(24.dp)
                        )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    profile.nickname,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                                )
                                if (isActive) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Default.CheckCircle, "Active car", tint = StatusGood, modifier = Modifier.size(18.dp))
                                }
                            }
                            val description = listOf(profile.year, profile.carDescription)
                                .filter { it.isNotBlank() }.joinToString(" ")
                            if (description.isNotBlank()) {
                                Text(description, style = MaterialTheme.typography.bodySmall, color = CosmicColors.textSecondary)
                            }
                            Text(
                                "VIN ${profile.vin}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CosmicColors.textDim
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                profile.alertText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (profile.hasAlert) StatusWarning else StatusGood,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        CosmicIconButton(onClick = { viewModel.deleteProfile(profile) }) {
                            Icon(Icons.Default.Delete, "Remove car", tint = CosmicColors.textDim)
                        }
                    }
                }
            }

            if (state.showAddForm) {
                item {
                    AISCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Add a car",
                            style = MaterialTheme.typography.titleSmall,
                            color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(12.dp))
                        VehicleField("Nickname", state.nickname, "e.g. Mom's SUV", viewModel::updateNickname)
                        VehicleField("VIN", state.vin, "17 characters", viewModel::updateVin)
                        VehicleField("Year (optional)", state.year, "e.g. 2019", viewModel::updateYear)
                        VehicleField("Car (optional)", state.carDescription, "e.g. Honda Civic", viewModel::updateCarDescription)
                        Spacer(Modifier.height(6.dp))
                        CosmicButton(
                            onClick = { viewModel.saveProfile() },
                            enabled = state.vin.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AISBlue,
                                contentColor = Color(0xFF0B0E14)
                            )
                        ) {
                            Text("Save car", fontWeight = FontWeight.Bold)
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
                Text("Add a car", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun VehicleField(
    label: String,
    value: String,
    placeholder: String,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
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
