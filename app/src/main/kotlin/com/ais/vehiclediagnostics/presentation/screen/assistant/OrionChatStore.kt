package com.ais.vehiclediagnostics.presentation.screen.assistant

import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The ONE ORION conversation for the whole app. Every entry point —
 * home sheet, VIN search, diagnostics, live data, settings, keys —
 * opens the same AssistantScreen backed by this shared state, so Liv
 * never sees a different ORION or loses her place moving screens.
 */
@Singleton
class OrionChatStore @Inject constructor() {
    val uiState = MutableStateFlow(AssistantUiState())
    var initialized: Boolean = false
}
