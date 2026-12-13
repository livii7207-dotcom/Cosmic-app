package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Menu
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.presentation.theme.*

@Composable
fun TopBar(
    isConnected: Boolean = false,
    onMenuClick: () -> Unit = {},
    onConnectClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val t = rememberInfiniteTransition(label = "top_bar_glow")

    val glowAlpha by t.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(
                Brush.verticalGradient(
                    listOf(
                        SurfaceDark.copy(alpha = 0.95f),
                        SurfaceDark.copy(alpha = 0.6f)
                    )
                )
            )
            .drawBehind {
                // Neon bottom border line
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            AISBlue.copy(alpha = 0.9f),
                            AISViolet.copy(alpha = 0.5f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.5f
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
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Menu",
                    tint = AISBlue,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "ORION",
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Bold,
                    color = AISBlue,
                    fontSize = 18.sp,
                    letterSpacing = 4.sp
                )
                // Pulsing AI-active dot
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(AISBlue.copy(alpha = glowAlpha))
                )
            }

            // OBD Connect button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isConnected) {
                            Brush.linearGradient(
                                listOf(
                                    StatusGood.copy(alpha = 0.85f),
                                    StatusGood.copy(alpha = 0.65f)
                                )
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(
                                    AISBlue.copy(alpha = 0.55f),
                                    AISBlue.copy(alpha = glowAlpha * 0.7f)
                                )
                            )
                        }
                    )
                    .clickable(onClick = onConnectClick)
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
                        tint = if (isConnected) Color.Black else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isConnected) "Connected" else "Connect",
                        fontFamily = RajdhaniFamily,
                        color = if (isConnected) Color.Black else Color.White,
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

    if (slideProgress > 0f) {
        Box(modifier = modifier.fillMaxSize()) {
            // Scrim
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = slideProgress * 0.65f))
                    .clickable(
                        onClick = onClose,
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    )
            )

            // Slide panel
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.78f)
                    .graphicsLayer { translationX = -(1f - slideProgress) * size.width }
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0D1433), Color(0xFF060B1A))
                        )
                    )
                    .drawBehind {
                        // Neon right-edge line
                        drawLine(
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    AISBlue.copy(alpha = 0.8f),
                                    AISViolet.copy(alpha = 0.4f),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(size.width, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.5f
                        )
                    }
                    .statusBarsPadding()
                    .padding(vertical = 28.dp, horizontal = 22.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // ORION header
                    Text(
                        text = "ORION",
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        color = AISBlue,
                        letterSpacing = 5.sp
                    )
                    Text(
                        text = "VEHICLE INTELLIGENCE",
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = TextDim,
                        letterSpacing = 2.sp
                    )

                    Spacer(Modifier.height(20.dp))

                    // Neon divider
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(AISBlue.copy(0.9f), AISViolet.copy(0.3f), Color.Transparent)
                                )
                            )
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
                    SideNavItem(Icons.Default.Security, "SECURITY", AISViolet) {
                        navController?.navigate("security"); onClose()
                    }
                    SideNavItem(Icons.Default.Air, "EMISSIONS", AISBlue) {
                        navController?.navigate("emissions"); onClose()
                    }
                    SideNavItem(Icons.Default.VpnKey, "PROGRAM A KEY · \$19.99", AISBlue) {
                        navController?.navigate("payperkey"); onClose()
                    }
                    SideNavItem(Icons.Default.VpnKey, "🔑 PROGRAM A CAR KEY", AISViolet) {
                        navController?.navigate("smart_key"); onClose()
                    }
                    SideNavItem(Icons.Default.VpnKey, "🧬 COPY A KEY WITH MY CHIP KIT", AISViolet) {
                        navController?.navigate("chip_clone"); onClose()
                    }

                    Spacer(Modifier.weight(1f))

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(DividerColor)
                    )
                    Spacer(Modifier.height(16.dp))

                    SideNavItem(Icons.Default.Settings, "SETTINGS", TextDim) {
                        navController?.navigate("settings"); onClose()
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "v1.0.0  ·  ORION AI",
                        fontFamily = RajdhaniFamily,
                        fontSize = 11.sp,
                        color = TextDim,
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
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            fontFamily = OrbitronFamily,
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
