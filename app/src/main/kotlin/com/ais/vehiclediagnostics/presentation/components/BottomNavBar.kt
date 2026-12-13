package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.*

private data class NavItem(val icon: ImageVector, val label: String, val route: String)

@Composable
fun BottomNavBar(
    navController: NavController,
    currentRoute: String?,
    modifier: Modifier = Modifier
) {
    // Four items max: Home, Diagnostics, Keys, AI Chat. Keys opens the
    // Security screen, where key programming lives.
    val items = listOf(
        NavItem(Icons.Default.Home,        "Home",        Routes.DASHBOARD),
        NavItem(Icons.Default.BugReport,   "Diagnostics", Routes.DIAGNOSTICS),
        NavItem(Icons.Default.VpnKey,      "Keys",        Routes.SECURITY),
        NavItem(Icons.Default.AutoAwesome, "AI Chat",     Routes.ASSISTANT),
    )

    // Frosted dark glass bar: semi-transparent dark surface, 1px
    // low-contrast border, pill shape. No gradients, no neon edge.
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(CosmicColors.surface.copy(alpha = 0.88f))
            .border(1.dp, CosmicColors.divider, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            BottomNavItem(
                item = item,
                selected = currentRoute == item.route,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo(Routes.ASSISTANT) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }
}

@Composable
private fun BottomNavItem(item: NavItem, selected: Boolean, onClick: () -> Unit) {
    val tint by animateColorAsState(
        targetValue = if (selected) AISBlue else CosmicColors.textDim,
        animationSpec = tween(200),
        label = "navTint"
    )

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) AISBlue.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = item.label,
            fontFamily = OrbitronFamily,
            fontSize = 8.sp,
            color = tint,
            letterSpacing = 0.5.sp
        )
    }
}
