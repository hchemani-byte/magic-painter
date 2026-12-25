package com.example.ui.studio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ar.AppMode
import com.example.ar.HandGesture
import com.example.ar.ObjectRenderStyle
import com.example.core.AppConstants
import com.example.ui.theme.GlassOverlayDark
import com.example.ui.theme.GlassOverlaySoft
import com.example.ui.theme.IndigoBorder
import com.example.ui.theme.IndigoCard
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val surfaceState by viewModel.surfaceState.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var dismissedPermissionCard by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) dismissedPermissionCard = true
    }

    // حلقة حركة وفيزياء بسرعة 60 إطار/ثانية
    LaunchedEffect(uiState.livingObject != null, uiState.companions.isNotEmpty(), uiState.particles.isNotEmpty(), uiState.atmosphere) {
        if (uiState.livingObject != null || uiState.companions.isNotEmpty() || uiState.particles.isNotEmpty()) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = (frameNanos - lastNanos) / 1_000_000_000f
                        viewModel.stepAnimationFrame(dt)
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    LaunchedEffect(uiState.toastMessage) {
        if (uiState.toastMessage != null) {
            delay(2500L)
            viewModel.clearToast()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MidnightDeep)) {
        // 1. بث الكاميرا المباشر مع تبديل أمامي/خلفي + طبقة تعتيم النيون
        CameraPreviewView(
            hasCameraPermission = hasCameraPermission,
            useFrontCamera = uiState.useFrontCamera,
            handTrackingEnabled = settings.handTrackingEnabled,
            handTrackingSensitivity = settings.handTrackingSensitivity,
            cameraDimLevel = settings.cameraDimLevel,
            canvasWidth = uiState.canvasWidth,
            canvasHeight = uiState.canvasHeight,
            isPhoneMovingProvider = { viewModel.surfaceDetector.isRotatingFast },
            onEnvironmentUpdate = viewModel::onEnvironmentUpdate,
            onHandTrackingUpdate = viewModel::onHandTrackingUpdate,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. طبقة الواقع المعزز + التفاعل المباشر مع الكائن الحي
        ArCanvasOverlay(
            uiState = uiState,
            surfaceState = surfaceState,
            showArGrid = settings.showArGrid,
            glowIntensity = settings.glowIntensity,
            environmentHarmonyEnabled = settings.environmentBlendingEnabled,
            onCanvasSizeChanged = viewModel::updateCanvasSize,
            onStrokeStart = viewModel::startStroke,
            onStrokeDrag = viewModel::continueStroke,
            onStrokeEnd = viewModel::endStroke,
            onObjectTap = viewModel::onLivingObjectTap,
            onObjectDrag = viewModel::onLivingObjectDrag,
            onObjectScale = viewModel::onLivingObjectScale,
            modifier = Modifier.fillMaxSize(),
        )

        // 2.5 فقاعة ترحيب كرتونية عائمة تتحرك فوق الشكل أثناء قفزه عند التحويل
        val greetingObj = uiState.livingObject
        if (greetingObj != null && greetingObj.greetingTimer > 0f) {
            val bubbleX = (greetingObj.x - 135f).coerceIn(16f, (uiState.canvasWidth - 280f).coerceAtLeast(16f)).toInt()
            val bubbleY = (greetingObj.y - greetingObj.jumpHeight - 155f * greetingObj.scale).coerceIn(160f, (uiState.canvasHeight - 280f).coerceAtLeast(160f)).toInt()
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = NeonGold,
                border = BorderStroke(2.dp, Color.White),
                shadowElevation = 8.dp,
                modifier = Modifier.offset { IntOffset(bubbleX, bubbleY) },
            ) {
                Text(
                    text = greetingObj.aiGreeting?.takeIf { it.isNotBlank() } ?: stringResource(R.string.greeting_friend),
                    style = MaterialTheme.typography.titleSmall,
                    color = MidnightDeep,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        // 3. بطاقة إذن الكاميرا
        if (!hasCameraPermission && !dismissedPermissionCard) {
            CameraPermissionOverlay(
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onContinueWithoutCamera = { dismissedPermissionCard = true },
            )
        }

        // 4. الشريط العلوي
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = { viewModel.cycleMode() },
                    shape = RoundedCornerShape(24.dp),
                    color = GlassOverlayDark,
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("mode_switch_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.mode_switch),
                            tint = NeonGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(uiState.mode.labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                    }
                }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // عدّاد نجوم الأطفال المحفوظة
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = GlassOverlayDark,
                            border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("kids_stars_badge"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = NeonGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${settings.totalStars}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonGold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (hasCameraPermission) {
                            GlassCircleButton(
                                icon = Icons.Rounded.Cameraswitch,
                                contentDescription = stringResource(R.string.action_flip_camera),
                                tag = "flip_camera_button",
                                onClick = { viewModel.toggleCameraFacing() },
                            )
                        }
                        GlassCircleButton(
                            icon = Icons.Rounded.PhotoLibrary,
                            contentDescription = stringResource(R.string.action_gallery),
                            tag = "open_gallery_button",
                            onClick = onOpenGallery,
                        )
                        GlassCircleButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                            tag = "open_settings_button",
                            onClick = onOpenSettings,
                        )
                    }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = GlassOverlaySoft,
                    border = BorderStroke(
                        1.dp,
                        if (surfaceState.isDetected) NeonLime.copy(alpha = 0.45f) else NeonGold.copy(alpha = 0.45f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridOn,
                            contentDescription = null,
                            tint = if (surfaceState.isDetected) NeonLime else NeonGold,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(
                                if (settings.environmentBlendingEnabled && uiState.environmentState.isAnalyzed) {
                                    R.string.env_blending_active
                                } else if (surfaceState.isDetected) {
                                    R.string.surface_detected
                                } else {
                                    R.string.surface_scanning
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                        )
                        if (settings.environmentBlendingEnabled && uiState.environmentState.isAnalyzed) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(uiState.environmentState.ambientTint)
                                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                            )
                        }
                    }
                }

                if (uiState.mode == AppMode.CHALLENGE) {
                    Surface(
                        onClick = { viewModel.toggleChallengePicker(true) },
                        shape = RoundedCornerShape(20.dp),
                        color = GlassOverlayDark,
                        border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("pick_challenge_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.challenge_pick),
                                tint = NeonMagenta,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(uiState.currentChallenge.shape.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                            )
                        }
                    }
                } else if (uiState.livingObject != null) {
                    Surface(
                        onClick = { viewModel.cycleAtmosphere() },
                        shape = RoundedCornerShape(20.dp),
                        color = GlassOverlayDark,
                        border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("cycle_atmosphere_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = NeonGold,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(uiState.atmosphere.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                            )
                        }
                    }
                } else if (hasCameraPermission) {
                    Surface(
                        onClick = { viewModel.toggleHandTracking() },
                        shape = RoundedCornerShape(20.dp),
                        color = if (settings.handTrackingEnabled) NeonCyan.copy(alpha = 0.22f) else GlassOverlaySoft,
                        border = BorderStroke(
                            1.dp,
                            if (settings.handTrackingEnabled) NeonCyan else IndigoBorder,
                        ),
                        modifier = Modifier.testTag("toggle_hand_tracking_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (settings.handTrackingEnabled) Icons.Rounded.PanTool else Icons.Rounded.TouchApp,
                                contentDescription = stringResource(R.string.settings_hand_tracker),
                                tint = if (settings.handTrackingEnabled) NeonCyan else TextSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    if (settings.handTrackingEnabled) R.string.hand_tracking_on else R.string.hand_tracking_off,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.handTrackingEnabled) NeonCyan else TextPrimary,
                            )
                        }
                    }
                }
            }

            // مؤشر فوري لحالة تتبّع اليد والإصبع بالذكاء الاصطناعي
            if (hasCameraPermission && settings.handTrackingEnabled && uiState.livingObject == null) {
                val isAiHand = uiState.handState.usingMediaPipe && uiState.handState.landmarksNormalized.size >= 21
                val fallbackDetected = !uiState.handState.usingMediaPipe &&
                    uiState.handState.detectedGesture == HandGesture.DRAW &&
                    uiState.handState.confidence >= 0.45f
                val active = isAiHand || fallbackDetected
                val gestureText = stringResource(uiState.handState.detectedGesture.labelRes)
                val pillText = when {
                    isAiHand -> stringResource(R.string.ai_hand_status, gestureText)
                    uiState.handState.usingMediaPipe -> stringResource(R.string.ai_hand_searching)
                    fallbackDetected -> stringResource(R.string.finger_detected_ready)
                    else -> stringResource(R.string.finger_move_hint)
                }
                val accentColor = when {
                    isAiHand && uiState.handState.detectedGesture == HandGesture.DRAW -> NeonLime
                    isAiHand && uiState.handState.detectedGesture == HandGesture.ERASE -> Color(0xFFFF6B81)
                    isAiHand -> NeonGold
                    fallbackDetected -> NeonLime
                    else -> NeonCyan
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GlassOverlayDark,
                    border = BorderStroke(1.dp, if (active) accentColor.copy(alpha = 0.65f) else IndigoBorder),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            if (uiState.mode == AppMode.CHALLENGE && uiState.livingObject == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GlassOverlayDark,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = stringResource(R.string.challenge_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            if (uiState.isAnalyzingAi) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = GlassOverlayDark,
                    border = BorderStroke(1.2.dp, NeonMagenta.copy(alpha = 0.75f)),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = NeonGold,
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ai_analyzing_sketch),
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (uiState.aiSuggestedIdea != null && uiState.livingObject == null && !uiState.isAnalyzingAi) {
                Surface(
                    onClick = { viewModel.dismissAiIdea() },
                    shape = RoundedCornerShape(16.dp),
                    color = GlassOverlayDark,
                    border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.65f)),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = stringResource(R.string.ai_idea_prefix, uiState.aiSuggestedIdea ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonGold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }

            if (uiState.livingObject != null && uiState.lastChallengeScore == null) {
                val live = uiState.livingObject!!
                val displayName = live.displayNameArabic?.takeIf { it.isNotBlank() } ?: stringResource(live.shape.labelRes)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GlassOverlayDark,
                    border = BorderStroke(1.dp, if (live.isAiRecognized) NeonMagenta.copy(alpha = 0.6f) else IndigoBorder),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${live.shape.emoji} $displayName",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            if (live.isAiRecognized) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.ai_badge_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonGold,
                                )
                            }
                        }
                        if (!live.aiFunFact.isNullOrBlank()) {
                            Text(
                                text = live.aiFunFact,
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.msg_object_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                            )
                        }
                    }
                }
            }

            uiState.kidsCountdownSec?.let { sec ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NeonGold,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = stringResource(R.string.kids_auto_transform, sec),
                        style = MaterialTheme.typography.labelLarge,
                        color = MidnightDeep,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            uiState.lastChallengeScore?.let { score ->
                val stars = when {
                    score >= 85 -> 3
                    score >= 70 -> 2
                    else -> 1
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = NeonGold,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "★".repeat(stars) + "☆".repeat(3 - stars),
                            style = MaterialTheme.typography.titleMedium,
                            color = MidnightDeep,
                        )
                        Text(
                            text = stringResource(R.string.challenge_score, score),
                            style = MaterialTheme.typography.titleSmall,
                            color = MidnightDeep,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // العلامة المائية أثناء العرض
        Text(
            text = AppConstants.WATERMARK_TEXT,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.45f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 116.dp, end = 14.dp),
        )

        // 5. رسالة التنبيه العائمة
        AnimatedVisibility(
            visible = uiState.toastMessage != null,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
        ) {
            uiState.toastMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = GlassOverlayDark,
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
            }
        }

        // 6. منطقة التحكم السفلية
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // شريط أزرار الكائن الحي
            AnimatedVisibility(visible = uiState.livingObject != null) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = GlassOverlayDark,
                    border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.55f)),
                ) {
                    LazyRow(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item {
                            MiniActionChip(
                                label = stringResource(R.string.action_add_friend),
                                icon = Icons.Rounded.GroupAdd,
                                accent = NeonLime,
                                tag = "object_add_friend_button",
                                onClick = { viewModel.addCompanionFriend() },
                            )
                        }
                        item {
                            MiniActionChip(
                                label = stringResource(R.string.action_trick),
                                icon = Icons.Rounded.RotateRight,
                                accent = NeonMagenta,
                                tag = "object_trick_button",
                                onClick = { viewModel.doTrickSpin() },
                            )
                        }
                        item {
                            val is3D = uiState.livingObject?.renderStyle == ObjectRenderStyle.EXTRUDED_3D
                            MiniActionChip(
                                label = stringResource(
                                    if (is3D) R.string.render_style_3d else R.string.render_style_cartoon,
                                ),
                                icon = Icons.Rounded.ViewInAr,
                                accent = if (is3D) NeonCyan else NeonGold,
                                tag = "object_render_style_button",
                                onClick = { viewModel.toggleRenderStyle() },
                            )
                        }
                        item {
                            MiniActionChip(
                                label = stringResource(R.string.action_speak),
                                icon = Icons.Rounded.RecordVoiceOver,
                                accent = NeonLime,
                                tag = "object_speak_button",
                                onClick = { viewModel.speakCurrentShape() },
                            )
                        }
                        item {
                            MiniActionChip(
                                label = stringResource(R.string.action_honk),
                                icon = Icons.Rounded.NotificationsActive,
                                accent = NeonGold,
                                tag = "object_honk_button",
                                onClick = { viewModel.honkObject() },
                            )
                        }
                        item {
                            MiniActionChip(
                                label = stringResource(R.string.action_rev),
                                icon = Icons.Rounded.Speed,
                                accent = NeonCyan,
                                tag = "object_boost_button",
                                onClick = { viewModel.boostObject() },
                            )
                        }
                        item {
                            MiniActionChip(
                                label = stringResource(R.string.action_edit_drawing),
                                icon = Icons.Rounded.Edit,
                                accent = TextPrimary,
                                tag = "object_edit_button",
                                onClick = { viewModel.returnToEditDrawing() },
                            )
                        }
                        item {
                            MiniActionChip(
                                label = stringResource(R.string.action_save),
                                icon = Icons.Rounded.Save,
                                accent = NeonLime,
                                tag = "object_save_button",
                                onClick = { viewModel.saveCurrentArtwork() },
                            )
                        }
                        item {
                            MiniActionChip(
                                label = stringResource(R.string.action_share),
                                icon = Icons.Rounded.Share,
                                accent = NeonMagenta,
                                tag = "object_share_button",
                                onClick = {
                                    if (uiState.lastSavedFile != null) {
                                        viewModel.toggleShareSheet(true)
                                    } else {
                                        viewModel.saveCurrentArtwork(openShareAfter = true)
                                    }
                                },
                            )
                        }
                        item {
                            MiniActionChip(
                                label = stringResource(R.string.action_draw_more),
                                icon = Icons.Rounded.Brush,
                                accent = NeonCyan,
                                tag = "draw_more_button",
                                onClick = { viewModel.drawMore() },
                            )
                        }
                    }
                }
            }

            // زر "اجعله حياً ✨"
            AnimatedVisibility(visible = uiState.livingObject == null && uiState.hasDrawing) {
                MagicTransformButton(onClick = { viewModel.transformDrawingToAlive() })
            }

            // شريط الإيماءات السريع
            if (uiState.livingObject == null && uiState.mode != AppMode.KIDS) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(HandGesture.entries) { gesture ->
                        val active = uiState.activeGesture == gesture
                        val icon = when (gesture) {
                            HandGesture.DRAW -> Icons.Rounded.Brush
                            HandGesture.PAUSE -> Icons.Rounded.PanTool
                            HandGesture.PINCH -> Icons.Rounded.TouchApp
                            HandGesture.ERASE -> Icons.Rounded.CleaningServices
                            HandGesture.CLEAR -> Icons.Rounded.DeleteSweep
                        }
                        Surface(
                            onClick = { viewModel.setGesture(gesture) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (active) NeonCyan.copy(alpha = 0.25f) else GlassOverlaySoft,
                            border = BorderStroke(1.dp, if (active) NeonCyan else IndigoBorder),
                            modifier = Modifier.testTag("gesture_${gesture.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = stringResource(gesture.labelRes),
                                    tint = if (active) NeonCyan else TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(gesture.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) NeonCyan else TextPrimary,
                                )
                            }
                        }
                    }
                }
            }

            // شريط الأدوات السفلي الرئيسي
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = GlassOverlayDark,
                border = BorderStroke(1.dp, IndigoBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToolbarItem(
                        label = stringResource(R.string.action_colors),
                        icon = Icons.Rounded.Palette,
                        tint = uiState.selectedColor,
                        tag = "toolbar_colors",
                        onClick = { viewModel.toggleColorSheet(true) },
                    )
                    ToolbarItem(
                        label = stringResource(R.string.action_brush),
                        icon = Icons.Rounded.Brush,
                        tint = NeonCyan,
                        tag = "toolbar_brush",
                        onClick = { viewModel.toggleBrushSheet(true) },
                    )
                    ToolbarItem(
                        label = stringResource(R.string.action_undo),
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        tint = if (uiState.canUndo) TextPrimary else TextSecondary.copy(alpha = 0.4f),
                        tag = "toolbar_undo",
                        onClick = { viewModel.undo() },
                    )
                    ToolbarItem(
                        label = stringResource(R.string.action_redo),
                        icon = Icons.AutoMirrored.Rounded.Redo,
                        tint = if (uiState.canRedo) TextPrimary else TextSecondary.copy(alpha = 0.4f),
                        tag = "toolbar_redo",
                        onClick = { viewModel.redo() },
                    )
                    ToolbarItem(
                        label = stringResource(R.string.action_clear),
                        icon = Icons.Rounded.DeleteSweep,
                        tint = if (uiState.hasDrawing || uiState.livingObject != null) Color(0xFFFF6B81) else TextSecondary.copy(alpha = 0.4f),
                        tag = "toolbar_clear",
                        onClick = { viewModel.clearCanvas(fromFist = false) },
                    )
                    ToolbarItem(
                        label = stringResource(R.string.action_magic_short),
                        icon = Icons.Rounded.AutoFixHigh,
                        tint = NeonGold,
                        tag = "toolbar_magic",
                        onClick = { viewModel.transformDrawingToAlive() },
                    )
                    ToolbarItem(
                        label = stringResource(R.string.action_record),
                        icon = Icons.Rounded.PhotoCamera,
                        tint = NeonLime,
                        tag = "toolbar_snapshot",
                        onClick = { viewModel.saveCurrentArtwork(fromRecording = true) },
                    )
                }
            }
        }

        // النوافذ المنبثقة
        if (uiState.showColorSheet) {
            ColorPickerSheet(
                mode = uiState.mode,
                selectedColor = uiState.selectedColor,
                onSelectColor = viewModel::selectColor,
                onDismiss = { viewModel.toggleColorSheet(false) },
            )
        }
        if (uiState.showBrushSheet) {
            BrushStyleSheet(
                selectedStyle = uiState.brushStyle,
                thickness = uiState.penThickness,
                glowIntensity = settings.glowIntensity,
                onSelectStyle = viewModel::selectBrushStyle,
                onThicknessChange = viewModel::setPenThickness,
                onGlowChange = viewModel::setGlowIntensity,
                onDismiss = { viewModel.toggleBrushSheet(false) },
            )
        }
        if (uiState.showShareSheet && uiState.lastSavedFile != null) {
            ShareTargetSheet(
                onShareTarget = { pkg ->
                    uiState.lastSavedFile?.let { viewModel.shareFile(it, pkg) }
                },
                onDismiss = { viewModel.toggleShareSheet(false) },
            )
        }
        if (uiState.showChallengePicker) {
            ChallengePickerSheet(
                currentIndex = uiState.challengeIndex,
                bestScores = settings.bestChallengeScores,
                isLoadingAiIdea = uiState.isLoadingAiIdea,
                aiErrorMessage = uiState.aiErrorMessage,
                onSuggestAiIdea = viewModel::suggestAiChallengeIdea,
                onSelectChallenge = viewModel::selectChallenge,
                onDismiss = { viewModel.toggleChallengePicker(false) },
            )
        }
    }
}

@Composable
private fun MagicTransformButton(onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "magicPulse")
    val scale by transition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseScale",
    )

    Box(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(30.dp))
            .background(Brush.horizontalGradient(listOf(NeonMagenta, NeonGold, NeonCyan)))
            .clickable(onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 14.dp)
            .testTag("magic_transform_button"),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = stringResource(R.string.action_magic),
                tint = MidnightDeep,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_magic),
                style = MaterialTheme.typography.titleMedium,
                color = MidnightDeep,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ToolbarItem(
    label: String,
    icon: ImageVector,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 6.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun MiniActionChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(19.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = TextPrimary, maxLines = 1)
    }
}

@Composable
private fun GlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = GlassOverlayDark,
        border = BorderStroke(1.dp, IndigoBorder),
        modifier = Modifier.testTag(tag),
    ) {
        IconButton(onClick = onClick) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = TextPrimary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun CameraPermissionOverlay(
    onRequestPermission: () -> Unit,
    onContinueWithoutCamera: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightDeep.copy(alpha = 0.72f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = IndigoCard,
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(NeonCyan.copy(alpha = 0.16f))
                        .border(1.5.dp, NeonCyan, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = stringResource(R.string.camera_permission_title),
                        tint = NeonCyan,
                        modifier = Modifier.size(34.dp),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.camera_permission_message),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = MidnightDeep),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("grant_camera_permission_button"),
                ) {
                    Text(stringResource(R.string.camera_permission_grant), fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onContinueWithoutCamera,
                    border = BorderStroke(1.dp, IndigoBorder),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("studio_fallback_button"),
                ) {
                    Text(stringResource(R.string.camera_permission_studio_mode), color = TextPrimary)
                }
            }
        }
    }
}
