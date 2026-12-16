package com.owake.alarm.ui.mission

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.icons.CouiIcons
import com.itos.coui.input.CouiHapticFeedback
import com.itos.coui.input.performCouiHapticFeedback
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.shape.CouiShape
import com.owake.alarm.alarm.AlarmService
import com.owake.alarm.data.ActiveMissionPlan
import com.owake.alarm.data.AppSettings
import com.owake.alarm.data.MissionType
import com.owake.alarm.data.VisionVerdict
import com.owake.alarm.ui.components.OwakeIcons
import com.owake.alarm.vision.LocalVisionEngine
import com.owake.alarm.vision.QrAnalyzer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

/**
 * OSee-inspired full-bleed recognition camera HUD (no gallery button):
 * - Full-bleed live CameraX viewfinder framed by 4 minimal rounded corner brackets
 * - Symmetrical circular frosted top controls (Close on left, Flashlight/Torch on right)
 * - Freezes the captured photo immediately when tapping shutter while local AI verifies
 * - Signature OSee iridescent luminous halo ring around pearl-white shutter disc
 * - Bottom-focused frosted glass cards & white pill actions for effortless thumb reach
 */
@Composable
fun MissionCameraScreen(
    plan: ActiveMissionPlan,
    settings: AppSettings,
    isAudioPaused: Boolean,
    pauseSecondsLeft: Int,
    visionEngine: LocalVisionEngine,
    onBackToRing: () -> Unit,
    onMissionPassed: () -> Unit,
    onOpenFailsafe: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
    }
    LaunchedEffect(Unit) {
        if (!hasCameraPerm) permLauncher.launch(Manifest.permission.CAMERA)
    }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var torchOn by remember { mutableStateOf(false) }

    // Freeze-frame photo state
    var frozenBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var checking by remember { mutableStateOf(false) }
    var passedMessage by remember { mutableStateOf<String?>(null) }
    var failedReason by remember { mutableStateOf<String?>(null) }
    var showMissionCard by remember { mutableStateOf(false) }

    val missionType = plan.missionType ?: MissionType.MAKE_BED

    fun releaseFrozenFrame() {
        val prev = frozenBitmap
        frozenBitmap = null
        if (prev != null && !prev.isRecycled) {
            prev.recycle()
        }
    }

    val qrExecutor = remember { Executors.newSingleThreadExecutor() }
    val qrAnalyzer = remember(plan.alarmId, plan.targetQrValues) {
        QrAnalyzer { rawValue ->
            if (passedMessage != null) return@QrAnalyzer
            val matched = plan.targetQrValues.isEmpty() || rawValue in plan.targetQrValues
            if (matched) {
                scope.launch {
                    val snap = previewViewRef?.bitmap
                    if (snap != null) frozenBitmap = snap
                    passedMessage = "QR matched! Good morning."
                    failedReason = null
                    view.performCouiHapticFeedback(CouiHapticFeedback.Switch)
                    delay(750L)
                    onMissionPassed()
                }
            } else {
                failedReason = "Wrong QR code — scan ${plan.targetQrLabel ?: "your registered QR"}"
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { camera?.cameraControl?.enableTorch(false) }
            releaseFrozenFrame()
            qrAnalyzer.close()
            qrExecutor.shutdown()
        }
    }

    fun triggerVisionCapture() {
        if (checking || passedMessage != null) return
        val captured: Bitmap = previewViewRef?.bitmap ?: run {
            failedReason = "Camera warming up — tap shutter again"
            return
        }

        // Freeze the captured photo on screen immediately!
        releaseFrozenFrame()
        frozenBitmap = captured
        checking = true
        failedReason = null
        showMissionCard = false
        view.performCouiHapticFeedback(CouiHapticFeedback.Switch)

        // Immediately pause alarm siren while local AI checks the frozen photo
        AlarmService.pauseAudioForVerification(context, maxSeconds = 12)

        // Pass an immutable copy to the background VLM so UI keeps displaying the frozen frame safely
        val inferenceCopy = captured.copy(Bitmap.Config.ARGB_8888, false)
        scope.launch {
            val verdict: VisionVerdict = visionEngine.verifyMissionImage(
                bitmap = inferenceCopy,
                missionType = missionType,
                targetItemName = plan.targetItemName,
                modelId = settings.selectedVisionModelId,
                preferGpu = settings.preferGpuInference,
            )
            if (!inferenceCopy.isRecycled) inferenceCopy.recycle()
            checking = false

            if (verdict.passed) {
                passedMessage = verdict.reason.ifBlank { "Verified! Good morning." }
                view.performCouiHapticFeedback(CouiHapticFeedback.Switch)
                delay(850L)
                onMissionPassed()
            } else {
                failedReason = verdict.reason
                AlarmService.resumeAudioAfterVerification(context)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // 1. Full-Bleed Edge-to-Edge Live CameraX Preview
        if (hasCameraPerm) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val pv = PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    previewViewRef = pv
                    val future = ProcessCameraProvider.getInstance(ctx)
                    future.addListener(
                        {
                            runCatching {
                                val provider = future.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = pv.surfaceProvider
                                }
                                provider.unbindAll()
                                camera = if (missionType == MissionType.QR_CODE) {
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                        .also { it.setAnalyzer(qrExecutor, qrAnalyzer) }
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        analysis,
                                    )
                                } else {
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                    )
                                }
                            }
                        },
                        ContextCompat.getMainExecutor(ctx),
                    )
                    pv
                },
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Camera access is needed to verify your wake-up mission.",
                    color = Color(0xD9FFFFFF),
                    textAlign = TextAlign.Center,
                    fontSize = 15.sp,
                )
                Spacer(Modifier.height(16.dp))
                CouiButton(
                    onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                    style = CouiButtonStyle.Primary,
                ) { Text("Allow Camera") }
            }
        }

        // 2. Frozen Capture Frame Overlay (displays the exact photo taken while checking / reviewing!)
        val frozen = frozenBitmap
        if (frozen != null && !frozen.isRecycled) {
            Image(
                bitmap = frozen.asImageBitmap(),
                contentDescription = "Captured photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Subtle dim scrim so OSee scan glow & result card read effortlessly
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x38000000)),
            )
        }

        // Subtle top & bottom readability vignettes (keeps controls legible over bright rooms/sheets)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Color(0x88000000), Color.Transparent)),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xB8000000))),
                ),
        )

        // 3. OSee Minimal Rounded 4-Corner Brackets (+ subtle luminous scan sweep while checking)
        OSeeCornerBrackets(
            scanning = checking,
            passed = passedMessage != null,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 82.dp, bottom = 210.dp, start = 20.dp, end = 20.dp),
        )

        // 4. OSee Symmetrical Top Bar (Close left, Audio-Paused pill center, Flashlight right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            OSeeCircleButton(
                onClick = {
                    if (frozenBitmap != null && !checking && passedMessage == null) {
                        releaseFrozenFrame()
                        failedReason = null
                    } else {
                        onBackToRing()
                    }
                },
                active = false,
            ) {
                Icon(
                    imageVector = CouiIcons.Outlined.Close,
                    contentDescription = if (frozenBitmap != null) "Retake" else "Back",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }

            AnimatedVisibility(visible = isAudioPaused, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    modifier = Modifier
                        .clip(CouiCapsuleShape)
                        .background(Color(0xB818221B))
                        .border(1.dp, Color(0x4D4ADE80), CouiCapsuleShape)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.VolumeOff,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Paused · ${pauseSecondsLeft}s",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF4ADE80),
                    )
                }
            }

            OSeeCircleButton(
                onClick = {
                    torchOn = !torchOn
                    runCatching { camera?.cameraControl?.enableTorch(torchOn) }
                },
                active = torchOn,
                activeColor = Color(0xFFF5B742),
            ) {
                Icon(
                    imageVector = if (torchOn) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
                    contentDescription = if (torchOn) "Turn flashlight off" else "Turn flashlight on",
                    tint = if (torchOn) Color.Black else Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        // 5. Bottom-Focused OSee Recognition Dock / Frozen Result Overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // OSee-style frosted bottom card for Mission Tips (inspired by osee_more.png!)
            AnimatedVisibility(
                visible = showMissionCard && frozenBitmap == null,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut() + slideOutVertically { it / 3 },
            ) {
                OSeeFrostedPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when (missionType) {
                                MissionType.QR_CODE -> OwakeIcons.QrCode
                                MissionType.SCAN_ITEM -> OwakeIcons.RecogniseObject
                                MissionType.MAKE_BED -> Icons.Outlined.Bed
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (missionType) {
                                    MissionType.QR_CODE -> "Scan ${plan.targetQrLabel ?: "QR code"}"
                                    MissionType.SCAN_ITEM -> "Find & scan: ${plan.targetItemName ?: "Item"}"
                                    MissionType.MAKE_BED -> "Make your bed neatly"
                                },
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = when (missionType) {
                                    MissionType.QR_CODE -> "Hold steady — unlocks automatically as soon as the code is in frame."
                                    MissionType.SCAN_ITEM -> "Turn on the flashlight top-right in dark rooms. The alarm pauses while verifying."
                                    MissionType.MAKE_BED -> "Pull the duvet flat, place pillows neatly, step back so the whole bed fits in the corners."
                                },
                                color = Color(0xB8FFFFFF),
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }

            // State A: Verification Passed over Frozen Photo
            if (passedMessage != null) {
                OSeeFrostedPanel(
                    modifier = Modifier.fillMaxWidth(),
                    tint = Color(0xCC143322),
                    rimColor = Color(0x664ADE80),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(28.dp),
                        )
                        Column {
                            Text(
                                text = "Mission Complete",
                                color = Color(0xFF4ADE80),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = passedMessage.orEmpty(),
                                color = Color.White,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            // State B: Frozen Failed Photo -> OSee Frosted Verdict Card + Bright Pearl-White Retake Pill
            else if (frozenBitmap != null && !checking && failedReason != null) {
                OSeeFrostedPanel(
                    modifier = Modifier.fillMaxWidth(),
                    tint = Color(0xCC2A1A1A),
                    rimColor = Color(0x55FF8A80),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Not quite yet",
                            color = Color(0xFFFF9E96),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = failedReason.orEmpty(),
                            color = Color.White,
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                // Bright pearl-white OSee action pill (matching osee_more.png bottom white button!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .height(54.dp)
                            .clip(CouiCapsuleShape)
                            .background(Color.White)
                            .clickable {
                                releaseFrozenFrame()
                                failedReason = null
                            }
                            .padding(horizontal = 32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Retake photo",
                            color = Color.Black,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    if (settings.failsafeEnabled) {
                        OSeeFlankPill(onClick = onOpenFailsafe) {
                            Icon(
                                imageVector = Icons.Outlined.Calculate,
                                contentDescription = "Math failsafe",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
            // State C: Live Viewfinder or Active Frozen Checking State -> OSee Dock!
            else {
                // Wrong QR toast (non-frozen)
                if (failedReason != null && frozenBitmap == null) {
                    Text(
                        text = failedReason.orEmpty(),
                        color = Color(0xFFFFB4AC),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .clip(CouiCapsuleShape)
                            .background(Color(0xBB3A1616))
                            .border(1.dp, Color(0x44FF8A80), CouiCapsuleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                // OSee-style caption right above shutter
                val hintText = when {
                    checking && missionType == MissionType.MAKE_BED -> "Checking your bed offline..."
                    checking -> "Looking for ${plan.targetItemName ?: "item"}..."
                    missionType == MissionType.QR_CODE -> "Aim at ${plan.targetQrLabel ?: "your QR code"}"
                    missionType == MissionType.SCAN_ITEM -> "Tap shutter to verify: ${plan.targetItemName ?: "Item"}"
                    else -> "Tap shutter to verify your made bed"
                }

                Text(
                    text = hintText,
                    color = Color(0xE6FFFFFF),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 22.dp),
                )

                // OSee Bottom Row: Left Info Pill | Center Iridescent Pearl Shutter | Right Failsafe Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Left flanking pill (replaces Gallery with Mission Tips!)
                    OSeeFlankPill(
                        active = showMissionCard,
                        onClick = { showMissionCard = !showMissionCard },
                    ) {
                        Icon(
                            imageVector = if (showMissionCard) CouiIcons.Outlined.Close else CouiIcons.Outlined.WandSpark,
                            contentDescription = "Mission tips",
                            tint = if (showMissionCard) Color.Black else Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    // Center OSee 88dp Iridescent Halo + Pearl White Shutter Button
                    OSeeShutterButton(
                        isQrAutoMode = missionType == MissionType.QR_CODE,
                        checking = checking,
                        onClick = ::triggerVisionCapture,
                    )

                    // Right flanking pill (Optional Failsafe or balanced spacer)
                    if (settings.failsafeEnabled) {
                        OSeeFlankPill(onClick = onOpenFailsafe) {
                            Icon(
                                imageVector = Icons.Outlined.Calculate,
                                contentDescription = "Emergency math failsafe",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    } else {
                        Spacer(Modifier.size(width = 62.dp, height = 52.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun OSeeShutterButton(
    isQrAutoMode: Boolean,
    checking: Boolean,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 520f),
        label = "osee_shutter_squeeze",
    )

    // Rotate the subtle iridescent ring ONLY when actively checking or live QR scanning (zero idle cost!)
    val animateRing = checking || isQrAutoMode
    val rotation = if (animateRing) {
        val inf = rememberInfiniteTransition(label = "osee_ring")
        val angle by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(if (checking) 1400 else 3600, easing = LinearEasing)),
            label = "osee_ring_angle",
        )
        angle
    } else 0f

    val iridescentColors = remember {
        listOf(
            Color(0xFF56CCF2), // cool cyan
            Color(0xFF7BE495), // soft mint
            Color(0xFFF6C667), // warm amber-gold
            Color(0xFFEB8B9A), // soft rose
            Color(0xFFA78BFA), // violet
            Color(0xFF56CCF2),
        )
    }

    Box(
        modifier = Modifier
            .size(88.dp)
            .scale(scale)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = !checking && !isQrAutoMode,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Outer OSee iridescent halo ring
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .rotate(rotation),
        ) {
            // Soft outer aura
            drawCircle(
                brush = Brush.sweepGradient(iridescentColors),
                radius = size.minDimension / 2f - 2.dp.toPx(),
                style = Stroke(width = if (checking) 5.dp.toPx() else 3.5.dp.toPx()),
                alpha = if (checking) 0.95f else 0.72f,
            )
            // Subtle inner dark separator ring matching osee_main.png
            drawCircle(
                color = Color(0x88000000),
                radius = size.minDimension / 2f - 6.dp.toPx(),
                style = Stroke(width = 3.dp.toPx()),
            )
        }

        // Crisp bright pearl-white inner disc (exact OSee aesthetic!)
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFFFFF), Color(0xFFE6E6EA)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isQrAutoMode) {
                Icon(
                    imageVector = OwakeIcons.QrCode,
                    contentDescription = "Auto scanning QR",
                    tint = Color(0xFF18181B),
                    modifier = Modifier.size(30.dp),
                )
            } else if (checking) {
                Icon(
                    imageVector = CouiIcons.Outlined.WandSpark,
                    contentDescription = "Checking",
                    tint = Color(0xFF18181B),
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun OSeeCornerBrackets(
    scanning: Boolean,
    passed: Boolean,
    modifier: Modifier = Modifier,
) {
    val scanY = if (scanning) {
        val inf = rememberInfiniteTransition(label = "osee_scan")
        val t by inf.animateFloat(
            initialValue = 0.06f,
            targetValue = 0.94f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "osee_scan_y",
        )
        t
    } else -1f

    val bracketColor = when {
        passed -> Color(0xDD4ADE80)
        scanning -> Color(0xAAFFFFFF)
        else -> Color(0x58FFFFFF)
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val arm = 36.dp.toPx()
        val r = 26.dp.toPx()
        val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)

        // Top-left L bracket
        drawPath(
            Path().apply {
                moveTo(0f, arm)
                lineTo(0f, r)
                quadraticTo(0f, 0f, r, 0f)
                lineTo(arm, 0f)
            },
            color = bracketColor,
            style = stroke,
        )
        // Top-right
        drawPath(
            Path().apply {
                moveTo(w - arm, 0f)
                lineTo(w - r, 0f)
                quadraticTo(w, 0f, w, r)
                lineTo(w, arm)
            },
            color = bracketColor,
            style = stroke,
        )
        // Bottom-left
        drawPath(
            Path().apply {
                moveTo(0f, h - arm)
                lineTo(0f, h - r)
                quadraticTo(0f, h, r, h)
                lineTo(arm, h)
            },
            color = bracketColor,
            style = stroke,
        )
        // Bottom-right
        drawPath(
            Path().apply {
                moveTo(w - arm, h)
                lineTo(w - r, h)
                quadraticTo(w, h, w, h - r)
                lineTo(w, h - arm)
            },
            color = bracketColor,
            style = stroke,
        )

        // Gentle luminous scanning glow band over frozen photo while checking
        if (scanY in 0f..1f) {
            val y = h * scanY
            val bandH = 64.dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x36FFFFFF), Color.Transparent),
                    startY = y - bandH / 2f,
                    endY = y + bandH / 2f,
                ),
                topLeft = Offset(4.dp.toPx(), (y - bandH / 2f).coerceAtLeast(0f)),
                size = Size(w - 8.dp.toPx(), bandH),
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0xCCFFFFFF), Color.Transparent),
                ),
                start = Offset(12.dp.toPx(), y),
                end = Offset(w - 12.dp.toPx(), y),
                strokeWidth = 2.dp.toPx(),
            )
        }
    }
}

@Composable
private fun OSeeCircleButton(
    onClick: () -> Unit,
    active: Boolean,
    activeColor: Color = Color.White,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(if (active) activeColor else Color(0x88323236))
            .border(1.dp, Color(0x28FFFFFF), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun OSeeFlankPill(
    active: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 62.dp, height = 52.dp)
            .clip(CouiCapsuleShape)
            .background(if (active) Color.White else Color(0x88323236))
            .border(1.dp, Color(0x28FFFFFF), CouiCapsuleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun OSeeFrostedPanel(
    modifier: Modifier = Modifier,
    tint: Color = Color(0xCC2C2C30),
    rimColor: Color = Color(0x36FFFFFF),
    content: @Composable () -> Unit,
) {
    val shape = remember { CouiShape(24.dp, 3f) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(tint.copy(alpha = 0.92f), tint.copy(alpha = 0.80f)),
                ),
            )
            .border(1.dp, rimColor, shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        content()
    }
}
