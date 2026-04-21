package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        targetValue = 0.7f,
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
                        SurfaceDark.copy(alpha = 0.8f),
                        SurfaceDark.copy(alpha = 0.5f)
                    )
                )
            )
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
            // Menu button (3-bar)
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

            // Title
            Text(
                text = "ORION",
                style = MaterialTheme.typography.headlineSmall,
                color = AISBlue,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f)
            )

            // OBD Connect button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isConnected) {
                            Brush.linearGradient(
                                listOf(
                                    StatusGood.copy(alpha = 0.8f),
                                    StatusGood.copy(alpha = 0.6f)
                                )
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(
                                    AISBlue.copy(alpha = 0.6f),
                                    AISBlue.copy(alpha = glowAlpha)
                                )
                            )
                        }
                    )
                    .clickable(onClick = onConnectClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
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
                        color = if (isConnected) Color.Black else Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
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
    onItemClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (isOpen) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(onClick = onClose)
        )

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.7f)
                .background(SurfaceDark)
                .padding(16.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Menu",
                    style = MaterialTheme.typography.headlineSmall,
                    color = AISBlue,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(16.dp))

                MenuItem(
                    label = "Vehicle Info",
                    onClick = { onItemClick("vehicle_info"); onClose() }
                )
                MenuItem(
                    label = "Diagnostics",
                    onClick = { onItemClick("diagnostics"); onClose() }
                )
                MenuItem(
                    label = "Settings",
                    onClick = { onItemClick("settings"); onClose() }
                )
                MenuItem(
                    label = "Help",
                    onClick = { onItemClick("help"); onClose() }
                )
            }
        }
    }
}

@Composable
fun MenuItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CardBackground)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Text(
            text = label,
            color = AISBlue,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
