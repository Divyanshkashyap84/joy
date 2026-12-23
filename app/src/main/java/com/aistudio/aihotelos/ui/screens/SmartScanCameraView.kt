package com.aistudio.aihotelos.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aistudio.aihotelos.data.FrameQualityMetrics
import com.aistudio.aihotelos.data.SmartScanIdParser
import java.util.concurrent.Executors

private const val CAM_TAG = "SmartScanCamera"

@Composable
fun SmartScanCameraView(
    sideLabel: String,
    cameraGranted: Boolean,
    onRequestPermission: () -> Unit,
    onImageCaptured: (Bitmap, Int) -> Unit,
    onGalleryPicked: (android.net.Uri) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    var autoCaptureEnabled by remember { mutableStateOf(true) }
    var torchOn by remember { mutableStateOf(false) }
    var captureBusy by remember { mutableStateOf(false) }
    var stableFrameCount by remember { mutableIntStateOf(0) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var quality by remember {
        mutableStateOf(
            FrameQualityMetrics(120.0, 0.0, 200.0, false, false, false, false, "Position ID inside frame")
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onGalleryPicked(uri)
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
        }
    }

    LaunchedEffect(torchOn, cameraRef) {
        runCatching { cameraRef?.cameraControl?.enableTorch(torchOn) }
    }

    fun triggerShutter() {
        if (captureBusy) return
        captureBusy = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        imageCapture.takePicture(
            analysisExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    try {
                        val rotation = image.imageInfo.rotationDegrees
                        val bmp = imageProxyToBitmap(image)
                        if (bmp != null) {
                            onImageCaptured(bmp, rotation)
                        } else {
                            captureBusy = false
                        }
                    } finally {
                        image.close()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.w(CAM_TAG, "Capture failed: ${exception.imageCaptureError}")
                    captureBusy = false
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        if (cameraGranted) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener({
                        runCatching {
                            val provider = providerFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                            analysis.setAnalyzer(analysisExecutor) { proxy ->
                                try {
                                    val plane = proxy.planes.firstOrNull()
                                    if (plane != null) {
                                        val buf = plane.buffer
                                        val bytes = ByteArray(buf.remaining())
                                        buf.get(bytes)
                                        val q = SmartScanIdParser.evaluateLuminanceGrid(bytes, proxy.width, proxy.height)
                                        quality = q
                                        if (autoCaptureEnabled && !captureBusy && q.isAcceptable) {
                                            stableFrameCount++
                                            if (stableFrameCount >= 4) {
                                                stableFrameCount = 0
                                                ContextCompat.getMainExecutor(ctx).execute {
                                                    triggerShutter()
                                                }
                                            }
                                        } else if (!q.isAcceptable) {
                                            stableFrameCount = 0
                                        }
                                    }
                                } finally {
                                    proxy.close()
                                }
                            }
                            provider.unbindAll()
                            cameraRef = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                imageCapture,
                                analysis
                            )
                        }.onFailure { err ->
                            Log.w(CAM_TAG, "CameraX bind failed: ${err.javaClass.simpleName}")
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )

            // Cutout ID framing overlay
            val frameBorderColor = if (quality.isAcceptable) Color(0xFF4ADE80) else Color(0xFFFBBF24)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                drawRect(color = Color.Black.copy(alpha = 0.56f))
                val frameW = size.width * 0.88f
                val frameH = (frameW * 0.63f).coerceAtMost(size.height * 0.42f) // ISO ID-1 card ratio
                val left = (size.width - frameW) / 2f
                val top = (size.height - frameH) / 2.2f
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(left, top),
                    size = Size(frameW, frameH),
                    cornerRadius = CornerRadius(24f, 24f),
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = frameBorderColor,
                    topLeft = Offset(left, top),
                    size = Size(frameW, frameH),
                    cornerRadius = CornerRadius(24f, 24f),
                    style = Stroke(width = 6f)
                )
            }
        } else {
            // Permission prompt / zero-permission photo picker fallback
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(56.dp))
                Spacer(modifier = Modifier.height(14.dp))
                Text("Camera Access Needed", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Grant camera permission to auto-scan guest IDs offline on this device. No ID images leave your phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("grant_camera_permission_button")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow Camera", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choose ID Photo Instead", color = Color.White)
                    }
                }
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("smartscan_close_button")) {
                Icon(Icons.Rounded.Close, contentDescription = "Close scanner", tint = Color.White)
            }
            Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.6f)) {
                Text(
                    text = "Scan $sideLabel Side · OCR + QR",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            IconButton(
                onClick = { torchOn = !torchOn },
                enabled = cameraGranted,
                modifier = Modifier.testTag("smartscan_torch_button")
            ) {
                Icon(
                    imageVector = if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = "Toggle flashlight",
                    tint = if (torchOn) Color(0xFFFBBF24) else Color.White
                )
            }
        }

        // Bottom Controls
        if (cameraGranted) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (quality.isAcceptable) Color(0xFF14532D) else Color(0xFF78350F)
                ) {
                    Text(
                        text = if (captureBusy) "Cropping frame & running dual-pass OCR + QR…" else "${quality.guidanceHint} · Align card inside box",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Switch(
                            checked = autoCaptureEnabled,
                            onCheckedChange = { autoCaptureEnabled = it }
                        )
                        Text("Auto", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }

                    FilledIconButton(
                        onClick = { triggerShutter() },
                        enabled = !captureBusy,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier.size(64.dp).testTag("smartscan_shutter_button")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Capture ID now", modifier = Modifier.size(28.dp))
                    }

                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.size(48.dp).testTag("smartscan_gallery_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick ID photo", tint = Color.White)
                    }
                }
            }
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? = runCatching {
    if (image.format == ImageFormat.JPEG) {
        val buf = image.planes[0].buffer
        val bytes = ByteArray(buf.remaining())
        buf.get(bytes)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } else {
        image.toBitmap()
    }
}.getOrNull()
