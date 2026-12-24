package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.presentation.theme.*

// ── Clean top bar ───────────────────────────────────────────────────────────
// Minimal, Apple-like: plain background, one hairline divider, no glow,
// no gradients, no pulsing dots. Same API as before so callers don't change.
@Composable
fun TopBar(
    isConnected: Boolean = false,
    onMenuClick: () -> Unit = {},
    onConnectClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Hoisted: CosmicColors cannot be read inside drawBehind (DrawScope).
    val divider = CosmicColors.divider
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(CosmicColors.background)
            .drawBehind {
                drawLine(
                    color = divider,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CosmicIconButton(
                onClick = onMenuClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = CosmicColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column {
                    Text(
                        text = "",
                        fontWeight = FontWeight.Bold,
                        color = CosmicColors.textPrimary,
                        fontSize = 16.sp,
                        letterSpacing = 4.sp
                    )
                    Text(
                        text = "Cosmic · Automotive Intelligence",
                        color = CosmicColors.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    )
                }
                // Small quiet status dot — solid, never pulsing.
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (isConnected) StatusGood else CosmicColors.textDim)
                )
            }

            // OBD Connect button — quiet outlined pill, no gradient.
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isConnected) StatusGood.copy(alpha = 0.12f)
                        else AISBlue.copy(alpha = 0.10f)
                    )
                    .pressClickable(onClick = onConnectClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.wrapContentWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Bluetooth,
                        contentDescription = "Bluetooth",
                        tint = if (isConnected) StatusGood else AISBlue,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isConnected) "Connected" else "Connect",
                        color = if (isConnected) StatusGood else AISBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }
    }
}

@Composable
fun SideMenu(
    isOpen: Boolean = false,
    onClose: () -> Unit = {},
    navController: NavController? = null,
    onItemClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val slideProgress by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "slide"
    )

    // Hoisted: CosmicColors cannot be read inside drawBehind (DrawScope).
    val divider = CosmicColors.divider
    if (slideProgress > 0f) {
        Box(modifier = modifier.fillMaxSize()) {
            // Scrim
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = slideProgress * 0.65f))
                    .pressClickable(
                        onClick = onClose,
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    )
            )

            // Slide panel — plain surface, hairline edge, no neon.
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.78f)
                    .graphicsLayer { translationX = -(1f - slideProgress) * size.width }
                    .background(CosmicColors.surface)
                    .drawBehind {
                        drawLine(
                            color = divider,
                            start = Offset(size.width, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    .statusBarsPadding()
                    .padding(vertical = 28.dp, horizontal = 22.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // ORION header
                    Text(
                        text = "",
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        color = CosmicColors.textPrimary,
                        letterSpacing = 5.sp
                    )
                    Text(
                        text = "VEHICLE INTELLIGENCE",
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = CosmicColors.textDim,
                        letterSpacing = 2.sp
                    )

                    Spacer(Modifier.height(20.dp))

                    // Hairline divider
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(CosmicColors.divider)
                    )

                    Spacer(Modifier.height(24.dp))

                    // Nav items
                    SideNavItem(Icons.Default.Dashboard, "DASHBOARD", AISBlue) {
                        navController?.navigate("dashboard"); onClose()
                    }
                    SideNavItem(Icons.Default.BugReport, "DIAGNOSTICS", AISBlue) {
                        navController?.navigate("diagnostics"); onClose()
                    }
                    SideNavItem(Icons.Default.Speed, "LIVE DATA", AISBlue) {
                        navController?.navigate("livedata"); onClose()
                    }
                    SideNavItem(Icons.Default.Security, "SECURITY", AISBlue) {
                        navController?.navigate("security"); onClose()
                    }
                    SideNavItem(Icons.Default.Air, "EMISSIONS", AISBlue) {
                        navController?.navigate("emissions"); onClose()
                    }
                    SideNavItem(Icons.Default.VpnKey, "PROGRAM A KEY · FREE TEST", AISBlue) {
                        navController?.navigate("payperkey"); onClose()
                    }
                    SideNavItem(Icons.Default.VpnKey, "ADD A KEY YOURSELF", AISViolet) {
                        navController?.navigate("smart_key"); onClose()
                    }
                    SideNavItem(Icons.Default.VpnKey, "COPY A KEY · CHIP KIT", AISViolet) {
                        navController?.navigate("chip_clone"); onClose()
                    }

                    Spacer(Modifier.weight(1f))

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(CosmicColors.divider)
                    )
                    Spacer(Modifier.height(16.dp))

                    SideNavItem(Icons.Default.Settings, "SETTINGS", CosmicColors.textDim) {
                        navController?.navigate("settings"); onClose()
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "v1.0.0  ·  ORION AI",
                        fontSize = 11.sp,
                        color = CosmicColors.textDim,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SideNavItem(
    icon: ImageVector,
    label: String,
    color: Color,
    isHighlighted: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isHighlighted) color.copy(alpha = 0.08f) else Color.Transparent)
            .pressClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = color,
            letterSpacing = 1.sp,
            modifier = Modifier.weight(1f)
        )
        if (isHighlighted) {
            Icon(
                Icons.Default.ChevronRight,
                null,
                tint = color.copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
