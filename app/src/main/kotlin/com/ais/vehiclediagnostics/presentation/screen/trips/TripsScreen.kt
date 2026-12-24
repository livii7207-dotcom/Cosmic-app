package com.ais.vehiclediagnostics.presentation.screen.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.local.TripRecord
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.components.EmptyStateView
import com.ais.vehiclediagnostics.presentation.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.ais.vehiclediagnostics.presentation.components.CosmicTextButton

/**
 * Trips: a simple history list. Trips record themselves while the app
 * is open and connected — nothing to enter. MPG only shows when the
 * car reported fuel use; cost only shows when a gas price is set in
 * Settings. Otherwise the screen says so plainly.
 */
@Composable
fun TripsScreen(
    navController: NavController,
    viewModel: TripsViewModel = hiltViewModel()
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
            title = "My trips",
            subtitle = "Recorded automatically while driving",
            onBackClick = { navController.popBackStack() }
        )

        if (state.trips.isEmpty()) {
            Column(modifier = Modifier.weight(1f).padding(16.dp)) {
                EmptyStateView(
                    icon = androidx.compose.material.icons.Icons.Default.DirectionsCar,
                    title = "No trips yet",
                    subtitle = "Trips are recorded automatically while the app is open and connected to your car. Go for a drive and come back here."
                )
                Spacer(Modifier.height(80.dp))
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    Text(
                        if (state.gasPrice == null) {
                            "Add your gas price in Settings to see what each trip cost."
                        } else {
                            "Gas price: $${"%.2f".format(state.gasPrice)} per gallon."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary
                    )
                }
                items(state.trips, key = { it.id }) { trip ->
                    TripCard(trip = trip, gasPrice = state.gasPrice)
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }

        if (state.trips.isNotEmpty() && state.gasPrice == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                CosmicTextButton(onClick = { navController.navigate("settings") }) {
                    Text("Set gas price in Settings", color = AISBlue)
                }
            }
        }
    }
}

@Composable
private fun TripCard(trip: TripRecord, gasPrice: Double?) {
    val date = SimpleDateFormat("EEE, MMM d", Locale.US).format(Date(trip.startTime))
    val time = SimpleDateFormat("h:mm a", Locale.US).format(Date(trip.startTime))
    AISCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            date,
            style = MaterialTheme.typography.titleSmall,
            color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
        )
        Text(
            "$time · ${trip.durationMinutes} min",
            style = MaterialTheme.typography.bodySmall,
            color = CosmicColors.textSecondary
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            TripStat("Distance", "%.1f mi".format(trip.distanceMiles))
            TripStat(
                "MPG",
                trip.mpg?.let { "%.1f".format(it) } ?: "Not available"
            )
            TripStat(
                "Cost",
                when {
                    trip.fuelGallons == null -> "—"
                    gasPrice == null -> "Set gas price"
                    else -> "$${"%.2f".format(trip.fuelGallons * gasPrice)}"
                }
            )
        }
        if (trip.mpg == null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "MPG not available — this car doesn't report fuel use.",
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textDim
            )
        }
    }
}

@Composable
private fun TripStat(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = CosmicColors.textDim)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold)
    }
}
