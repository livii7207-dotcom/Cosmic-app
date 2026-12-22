package com.orion.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import com.orion.desktop.ui.ORIONApp
import com.orion.desktop.ui.theme.ORIONDesktopTheme

// Form-factor boundary: Android phones stay portrait-locked (manifest);
// desktop is its own wide layout — never stretch the mobile Cover Flow
// across a monitor.
fun main() = application {
    val windowState = rememberWindowState(
        width = 1200.dp,
        height = 800.dp,
        placement = WindowPlacement.Floating
    )

    Window(
        onCloseRequest = ::exitApplication,
        title = "ORION — Vehicle Diagnostics",
        state = windowState,
        undecorated = false,
        resizable = true,
        alwaysOnTop = false
    ) {
        ORIONDesktopTheme {
            ORIONApp()
        }
    }
}
