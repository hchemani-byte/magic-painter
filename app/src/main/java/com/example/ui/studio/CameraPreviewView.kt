package com.example.ui.studio

import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ar.CameraManager
import com.example.ar.EnvironmentState
import com.example.ar.HandTracker
import com.example.ar.HandTrackingState
import com.example.ui.theme.IndigoSurface
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta

/**
 * معاينة CameraX المباشرة مع دعم تبديل الكاميرا (أمامية/خلفية) وتحليل البيئة والإضاءة
 * وفلترة حركة الجيروسكوب وطبقة تعتيم قابلة للضبط لإبراز خطوط النيون في الإضاءة القوية.
 */
@Composable
fun CameraPreviewView(
    hasCameraPermission: Boolean,
    useFrontCamera: Boolean,
    handTrackingEnabled: Boolean,
    handTrackingSensitivity: Float,
    cameraDimLevel: Float,
    canvasWidth: Float = 0f,
    canvasHeight: Float = 0f,
    isPhoneMovingProvider: () -> Boolean,
    onEnvironmentUpdate: (EnvironmentState) -> Unit,
    onHandTrackingUpdate: (HandTrackingState) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (!hasCameraPermission) {
            StudioFallbackBackdrop(modifier = Modifier.fillMaxSize())
        } else {
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val cameraManager = remember { CameraManager(context) }
            val handTracker = remember {
                HandTracker(
                    context = context,
                    isFrontCamera = useFrontCamera,
                    isPhoneMovingProvider = isPhoneMovingProvider,
                    onEnvironmentUpdate = onEnvironmentUpdate,
                    onTrackingUpdate = onHandTrackingUpdate,
                )
            }
            val previewView = remember {
                PreviewView(context).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
            }

            LaunchedEffect(handTrackingEnabled) {
                handTracker.enabled = handTrackingEnabled
            }

            LaunchedEffect(handTrackingSensitivity) {
                handTracker.sensitivity = handTrackingSensitivity
            }

            LaunchedEffect(useFrontCamera) {
                handTracker.isFrontCamera = useFrontCamera
            }

            LaunchedEffect(canvasWidth, canvasHeight) {
                if (canvasWidth > 10f && canvasHeight > 10f) {
                    handTracker.viewAspectRatio = canvasWidth / canvasHeight
                }
            }

            DisposableEffect(lifecycleOwner, useFrontCamera) {
                cameraManager.bindCamera(
                    lifecycleOwner = lifecycleOwner,
                    previewView = previewView,
                    analyzer = handTracker,
                    useFrontCamera = useFrontCamera,
                )
                onDispose {
                    cameraManager.unbind()
                }
            }

            DisposableEffect(Unit) {
                onDispose {
                    handTracker.close()
                    cameraManager.release()
                }
            }

            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // طبقة تعتيم شفافة لإبراز توهج خطوط النيون في الغرف المضيئة
        if (hasCameraPermission && cameraDimLevel > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightDeep.copy(alpha = cameraDimLevel.coerceIn(0f, 0.72f))),
            )
        }
    }
}

@Composable
fun StudioFallbackBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(MidnightDeep, IndigoSurface, Color(0xFF14183A), MidnightDeep),
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeonCyan.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.28f),
                    radius = size.width * 0.65f,
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.2f, size.height * 0.28f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeonMagenta.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.42f),
                    radius = size.width * 0.58f,
                ),
                radius = size.width * 0.58f,
                center = Offset(size.width * 0.85f, size.height * 0.42f),
            )
        }
    }
}
