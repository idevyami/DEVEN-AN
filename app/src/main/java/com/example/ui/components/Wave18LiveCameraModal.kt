package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.models.BitmapMemoryOptimizer
import com.example.ui.theme.AppFontFamily
import com.example.ui.theme.VoidemBorderSubtle
import com.example.ui.theme.VoidemDanger
import com.example.ui.theme.VoidemNeonCyan
import com.example.ui.theme.VoidemPrimaryAccent
import com.example.ui.theme.VoidemPrimaryText
import com.example.ui.theme.VoidemSecondaryText
import com.example.ui.theme.VoidemSuccess
import com.example.ui.theme.VoidemSurface
import com.example.ui.theme.VoidemSurfaceElevated

/**
 * Wave 18 Live CameraX Multimodal Viewfinder Modal.
 * Requests `CAMERA` permission at runtime only when opened, captures a memory-bounded frame,
 * optionally links directly with the Continuous Voice Loop, and sends straight to Gemini 4.
 * Gracefully falls back to the zero-permission Photo Picker when denied or on headless devices.
 */
@Composable
fun Wave18LiveCameraModal(
    isPersian: Boolean,
    isDarkTheme: Boolean,
    isAnalyzing: Boolean,
    isVoiceLoopActive: Boolean,
    onDismiss: () -> Unit,
    onCaptureFrame: (bitmap: Bitmap, prompt: String, analyzeImmediately: Boolean) -> Unit,
    onFallbackPickPhoto: () -> Unit,
    onToggleVoiceLoop: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var flashEnabled by remember { mutableStateOf(false) }
    var autoAnalyzeWithGemini by remember { mutableStateOf(true) }
    var promptDraft by remember { mutableStateOf("") }
    var isCapturing by remember { mutableStateOf(false) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    val previewView = remember { PreviewView(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            cameraError = if (isPersian) {
                "مجوز دوربین رد شد. می‌توانید از گالری تصویر انتخاب کنید."
            } else {
                "Camera permission denied. You can still pick an image from your gallery."
            }
        } else {
            cameraError = null
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(hasCameraPermission, useFrontCamera, lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val cameraProviderFuture = if (hasCameraPermission) {
            runCatching { ProcessCameraProvider.getInstance(context) }
                .onFailure { Log.w("Wave18Camera", "Failed to obtain ProcessCameraProvider instance", it) }
                .getOrNull()
        } else null

        if (cameraProviderFuture != null) {
            cameraProviderFuture.addListener({
                runCatching {
                    val provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                    cameraError = null
                }.onFailure { err ->
                    cameraError = if (isPersian) {
                        "دوربین زنده در این دستگاه در دسترس نیست (${err.localizedMessage ?: "no camera"})."
                    } else {
                        "Live camera unavailable on this device (${err.localizedMessage ?: "no camera"})."
                    }
                }
            }, mainExecutor)
        }

        onDispose {
            runCatching { cameraProviderFuture?.get()?.unbindAll() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 580.dp)
                .clip(RoundedCornerShape(24.dp))
                .testTag("wave18_live_camera_modal"),
            shape = RoundedCornerShape(24.dp),
            color = VoidemSurface,
            border = if (isDarkTheme) null else BorderStroke(0.5.dp, VoidemBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPersian) "دوربین زنده و دید مهندسی" else "Live Vision & Camera",
                            color = VoidemPrimaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFontFamily
                        )
                        Text(
                            text = if (isPersian) {
                                "تحلیل فوری خطا، کد، مدار یا وایت‌برد با Gemini 4"
                            } else {
                                "Instant code, error, diagram or board analysis via Gemini 4"
                            },
                            color = VoidemSecondaryText,
                            fontSize = 11.sp,
                            fontFamily = AppFontFamily
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_live_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = if (isPersian) "بستن دوربین" else "Close camera",
                            tint = VoidemSecondaryText
                        )
                    }
                }

                // Viewfinder container
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCameraPermission && cameraError == null) {
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxSize()
                        )
                        // Overlay camera controls
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    flashEnabled = !flashEnabled
                                    imageCapture.flashMode = if (flashEnabled) {
                                        ImageCapture.FLASH_MODE_ON
                                    } else {
                                        ImageCapture.FLASH_MODE_OFF
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .testTag("camera_toggle_flash_button")
                            ) {
                                Icon(
                                    imageVector = if (flashEnabled) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                                    contentDescription = if (isPersian) "فلش" else "Flash",
                                    tint = if (flashEnabled) VoidemNeonCyan else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { useFrontCamera = !useFrontCamera },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .testTag("camera_switch_lens_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Cameraswitch,
                                    contentDescription = if (isPersian) "تعویض دوربین" else "Switch camera",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = VoidemSecondaryText,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = cameraError ?: if (isPersian) {
                                    "برای پیش‌نمایش زنده، مجوز دوربین را تایید کنید."
                                } else {
                                    "Grant camera permission to start live preview."
                                },
                                color = if (cameraError != null) VoidemDanger else Color.White,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                fontFamily = AppFontFamily
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!hasCameraPermission) {
                                    Button(
                                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(if (isPersian) "درخواست مجوز" else "Grant Access")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onFallbackPickPhoto()
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("camera_fallback_gallery_button")
                                ) {
                                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isPersian) "انتخاب از گالری" else "Pick from Gallery")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = promptDraft,
                    onValueChange = { promptDraft = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("camera_prompt_input"),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = if (isPersian) "سوال خود درباره تصویر را بنویسید (اختیاری)..." else "Ask about this frame (optional)...",
                            fontSize = 12.sp,
                            fontFamily = AppFontFamily
                        )
                    },
                    shape = RoundedCornerShape(12.dp)
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VoidemSurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPersian) "تحلیل فوری با Gemini 4 پس از شکار" else "Auto-analyze with Gemini 4 on capture",
                            color = VoidemPrimaryText,
                            fontSize = 11.5.sp,
                            fontFamily = AppFontFamily,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = autoAnalyzeWithGemini,
                            onCheckedChange = { autoAnalyzeWithGemini = it },
                            modifier = Modifier.testTag("camera_auto_analyze_switch")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleVoiceLoop,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("camera_link_voice_loop_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isVoiceLoopActive) VoidemSuccess else VoidemNeonCyan)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = null,
                            tint = if (isVoiceLoopActive) VoidemSuccess else VoidemNeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isVoiceLoopActive) {
                                if (isPersian) "صدا فعال است" else "Voice Live"
                            } else {
                                if (isPersian) "مکالمه صوتی" else "Voice Loop"
                            },
                            fontSize = 11.5.sp,
                            color = if (isVoiceLoopActive) VoidemSuccess else VoidemNeonCyan
                        )
                    }

                    Button(
                        onClick = {
                            if (!hasCameraPermission || cameraError != null) {
                                onDismiss()
                                onFallbackPickPhoto()
                                return@Button
                            }
                            isCapturing = true
                            val executor = ContextCompat.getMainExecutor(context)
                            imageCapture.takePicture(
                                executor,
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val bmp = runCatching { imageProxyToBitmap(image) }
                                            .onFailure { Log.w("Wave18Camera", "Failed to decode ImageProxy frame to Bitmap", it) }
                                            .getOrNull()
                                        image.close()
                                        isCapturing = false
                                        if (bmp != null) {
                                            val bounded = BitmapMemoryOptimizer.downsampleIfNeeded(bmp)
                                            onCaptureFrame(bounded, promptDraft, autoAnalyzeWithGemini)
                                            onDismiss()
                                        } else {
                                            cameraError = if (isPersian) "خواندن فریم تصویر ناموفق بود." else "Failed to decode captured frame."
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isCapturing = false
                                        cameraError = exception.localizedMessage
                                            ?: if (isPersian) "ثبت تصویر ناموفق بود." else "Image capture failed."
                                    }
                                }
                            )
                        },
                        enabled = !isCapturing && !isAnalyzing,
                        colors = ButtonDefaults.buttonColors(containerColor = VoidemPrimaryAccent),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("camera_capture_send_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isCapturing || isAnalyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isPersian) "ثبت و تحلیل" else "Capture & Analyze",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    val buffer = image.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rotation = image.imageInfo.rotationDegrees
    if (rotation == 0) return decoded
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
}
