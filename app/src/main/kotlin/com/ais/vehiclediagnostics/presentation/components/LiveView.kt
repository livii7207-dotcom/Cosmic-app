package com.ais.vehiclediagnostics.presentation.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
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
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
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
    var torchOn by remember { mutableStateOf(false) }
    var frontCamera by remember { mutableStateOf(false) }
    var cameraControl by remember { mutableStateOf<androidx.camera.core.CameraControl?>(null) }

    DisposableEffect(lifecycleOwner, frontCamera) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            runCatching {
                provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                provider?.unbindAll()
                cameraControl = provider?.bindToLifecycle(
                    lifecycleOwner, if (frontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA,
                    preview, imageCapture
                )?.cameraControl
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
        Canvas(Modifier.fillMaxSize()) {
            val w=size.width*0.78f; val h=size.height*0.42f; val x=(size.width-w)/2f; val y=(size.height-h)/2f; val arm=28.dp.toPx(); val c=Color(0xFF2DD4BF)
            listOf(Offset(x,y) to Offset(x+arm,y), Offset(x,y) to Offset(x,y+arm), Offset(x+w,y) to Offset(x+w-arm,y), Offset(x+w,y) to Offset(x+w,y+arm), Offset(x,y+h) to Offset(x+arm,y+h), Offset(x,y+h) to Offset(x,y+h-arm), Offset(x+w,y+h) to Offset(x+w-arm,y+h), Offset(x+w,y+h) to Offset(x+w,y+h-arm)).forEach { drawLine(c,it.first,it.second,3.dp.toPx()) }
            drawCircle(c, 4.dp.toPx(), Offset(size.width/2f,size.height/2f))
        }
        Row(Modifier.align(Alignment.TopEnd).padding(end=52.dp, top=8.dp), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha=0.55f)).clickable{ torchOn=!torchOn; cameraControl?.enableTorch(torchOn) },contentAlignment=Alignment.Center){ Icon(Icons.Filled.FlashOn,"Torch",tint=if(torchOn) Color(0xFFF59E0B) else Color.White,modifier=Modifier.size(20.dp)) }
            Box(Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha=0.55f)).clickable{ frontCamera=!frontCamera },contentAlignment=Alignment.Center){ Icon(Icons.Filled.FlipCameraAndroid,"Flip camera",tint=Color.White,modifier=Modifier.size(20.dp)) }
        }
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
        Box(
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                .size(34.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Close, contentDescription = "Close live view", tint = Color.White, modifier = Modifier.size(18.dp))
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
