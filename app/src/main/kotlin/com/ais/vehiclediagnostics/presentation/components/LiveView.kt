package com.ais.vehiclediagnostics.presentation.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Holds the capture function for the live camera so the chat screen
 * can grab the current frame when Liv asks a question. One frame
 * per question — no continuous streaming to the API, no spam.
 */
class LiveFrameCapture {
    @Volatile var capture: (suspend () -> ByteArray?)? = null
}

/**
 * ORION live view: real camera preview inside the chat. Liv points
 * the phone at the car, types or talks, and ORION answers about
 * the frame it captured. Back camera, preview + still capture only.
 */
@Composable
fun OrionLiveView(
    frameCapture: LiveFrameCapture,
    onClose: () -> Unit,
    onWhatAmILookingAt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val imageCapture = remember { ImageCapture.Builder().build() }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            runCatching {
                provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                provider?.unbindAll()
                camera = provider?.bindToLifecycle(
                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA,
                    preview, imageCapture
                )
                hasFlashUnit = camera?.cameraInfo?.hasFlashUnit() == true
                if (torchOn && hasFlashUnit) {
                    camera?.cameraControl?.enableTorch(true)
                }
            }.onFailure { cameraError = it.message }
        }, ContextCompat.getMainExecutor(context))

        frameCapture.capture = {
            suspendCancellableCoroutine { cont ->
                imageCapture.takePicture(
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            val jpeg = runCatching { imageProxyToJpeg(image) }.getOrNull()
                            image.close()
                            if (cont.isActive) cont.resume(jpeg)
                        }

                        override fun onError(exception: ImageCaptureException) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                )
            }
        }
        onDispose {
            frameCapture.capture = null
            runCatching { camera?.cameraControl?.enableTorch(false) }
            runCatching { provider?.unbindAll() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(270.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black)
            .border(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.55f), RoundedCornerShape(20.dp))
    ) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        Row(
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFE5484D)))
            Spacer(Modifier.width(6.dp))
            Text(
                "ORION LIVE VIEW", color = Color.White, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp
            )
        }
        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasFlashUnit) {
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape)
                        .background(
                            if (torchOn) Color(0xFF2DD4BF).copy(alpha = 0.92f)
                            else Color.Black.copy(alpha = 0.55f)
                        )
                        .clickable {
                            torchOn = !torchOn
                            camera?.cameraControl?.enableTorch(torchOn)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (torchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                        contentDescription = if (torchOn) "Turn flashlight off" else "Turn flashlight on",
                        tint = if (torchOn) Color(0xFF04211C) else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close live view", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        if (cameraError != null) {
            Text(
                "Camera couldn't start: $cameraError",
                color = Color.White, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.Center).padding(16.dp)
            )
        }
        Box(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF2DD4BF).copy(alpha = 0.92f))
                .clickable { onWhatAmILookingAt() }
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(
                "What am I looking at?", color = Color(0xFF04211C),
                fontSize = 14.sp, fontWeight = FontWeight.Bold
            )
        }
    }
}

/** ImageProxy (JPEG from ImageCapture) -> upright, downscaled JPEG bytes. */
private fun imageProxyToJpeg(image: ImageProxy): ByteArray? {
    val buffer = image.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
    val rotation = image.imageInfo.rotationDegrees
    if (rotation != 0) {
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
    val maxSide = 1024
    val scale = maxOf(bitmap.width, bitmap.height).toFloat() / maxSide
    if (scale > 1f) {
        bitmap = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width / scale).toInt().coerceAtLeast(1),
            (bitmap.height / scale).toInt().coerceAtLeast(1),
            true
        )
    }
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
    return out.toByteArray()
}
