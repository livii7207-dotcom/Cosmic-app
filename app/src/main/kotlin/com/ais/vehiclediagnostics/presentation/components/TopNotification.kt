package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.*
import kotlinx.coroutines.delay

data class NotificationData(
    val title: String,
    val message: String,
    val type: NotificationType = NotificationType.INFO,
    val duration: Long = 4000L
)

enum class NotificationType {
    INFO, SUCCESS, WARNING, ERROR
}

@Composable
fun TopNotificationSystem(
    notification: NotificationData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(notification) {
        if (notification != null) {
            isVisible = true
            delay(notification.duration)
            isVisible = false
            delay(300)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = isVisible && notification != null,
        enter = slideInVertically(initialOffsetY = { -it }),
        exit = slideOutVertically(targetOffsetY = { -it }),
        modifier = modifier.fillMaxWidth()
    ) {
        if (notification != null) {
            TopNotificationCard(
                notification = notification,
                onDismiss = {
                    isVisible = false
                    onDismiss()
                }
            )
        }
    }
}

@Composable
fun TopNotificationCard(
    notification: NotificationData,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = when (notification.type) {
        NotificationType.INFO -> AISBlue.copy(alpha = 0.9f)
        NotificationType.SUCCESS -> StatusGood.copy(alpha = 0.9f)
        NotificationType.WARNING -> StatusWarning.copy(alpha = 0.9f)
        NotificationType.ERROR -> StatusCritical.copy(alpha = 0.9f)
    }

    val textColor = when (notification.type) {
        NotificationType.INFO -> ChatUserText
        NotificationType.SUCCESS -> Color.Black
        NotificationType.WARNING -> Color.Black
        NotificationType.ERROR -> Color.White
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
            .background(backgroundColor)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = notification.title,
                    color = textColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 14.sp
                )
                if (notification.message.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = notification.message,
                        color = textColor.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.sp
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = textColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
