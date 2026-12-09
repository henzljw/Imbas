package com.example.qrscanner.ui.scanner

import androidx.compose.ui.res.stringResource
import com.example.qrscanner.R
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.qrscanner.scan.ImageQrReader
import com.example.qrscanner.scan.QrAnalyzer
import com.example.qrscanner.scan.QrBox
import com.example.qrscanner.scan.ScanContent
import com.example.qrscanner.ui.permission.PermissionScreen
import com.example.qrscanner.ui.result.ResultSheet
import com.example.qrscanner.ui.result.style
import com.example.qrscanner.ui.theme.CameraBackground
import com.example.qrscanner.ui.theme.Teal400
import com.example.qrscanner.ui.theme.Teal950
import com.example.qrscanner.util.Actions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import kotlin.math.max

/** How long the "code detected" animation plays before the result sheet slides up. */
private const val DETECT_ANIMATION_MS = 1050L

/** Scanner entry point: asks for the camera, shows the live scanner, the animation and the result sheet. */
@Composable
fun ScannerRoute(
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ScannerViewModel = viewModel(),
) {
    val context = LocalContext.current
    val result by viewModel.result.collectAsState()

    var hasCamera by remember { mutableStateOf(context.hasCameraPermission()) }
    var permanentlyDenied by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    /** Where the last code was found in the camera image, for the frame to jump onto. */
    var foundBox by remember { mutableStateOf<QrBox?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCamera = granted
        // If the system won't explain again, the next prompt would be silently skipped.
        permanentlyDenied = !granted && context.findActivity()
            ?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false
    }

    // Coming back from app settings: re-check
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasCamera = context.hasCameraPermission()
    }

    // The analyzer lives as long as this screen; it pauses itself after each hit.
    val analyzer = remember {
        lateinit var created: QrAnalyzer
        created = QrAnalyzer { raw, box ->
            foundBox = box
            // Auto-opened links show no sheet, so resume scanning straight away.
            viewModel.onScanned(raw, fromCamera = true, onAutoOpened = { foundBox = null; created.resume() })
        }
        created
    }
    DisposableEffect(analyzer) { onDispose { analyzer.close() } }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ImageQrReader.read(context, uri) { raw ->
                if (raw == null) {
                    Toast.makeText(context, context.getString(R.string.scan_no_code_in_photo), Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.onScanned(raw, fromCamera = false)
                }
            }
        }
    }
    val pickPhoto = {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val current = result
    if (hasCamera) {
        CameraScanner(
            analyzer = analyzer,
            detected = current?.takeIf { it.animate }?.content,
            detectedBox = foundBox,
            onPickPhoto = pickPhoto,
            onOpenHistory = onOpenHistory,
            onOpenSettings = onOpenSettings,
        )
    } else {
        PermissionScreen(
            permanentlyDenied = permanentlyDenied,
            onAllow = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = { Actions.openAppSettings(context) },
            onPickPhoto = pickPhoto,
        )
    }

    // Say what was found, for TalkBack users (they'd otherwise only feel the vibration)
    val view = LocalView.current
    val announceLabel = current?.content?.type?.style()?.label
    val announceText = if (current != null && announceLabel != null) {
        stringResource(R.string.scan_found_announce, announceLabel, current.content.title)
    } else null
    LaunchedEffect(current) {
        if (announceText != null) {
            @Suppress("DEPRECATION")
            view.announceForAccessibility(announceText)
        }
    }

    // New code: let the animation play, then show the sheet. Sheet closed: scan again.
    LaunchedEffect(result) {
        val r = result
        if (r == null) {
            showSheet = false
            foundBox = null
            analyzer.resume()
        } else {
            if (r.animate && hasCamera) delay(DETECT_ANIMATION_MS)
            showSheet = true
        }
    }

    if (current != null && showSheet) {
        ResultSheet(
            content = current.content,
            savedToHistory = current.savedToHistory,
            // The star only shows when the scan was saved to history
            favourite = current.favourite.takeIf { current.scanId != null },
            onToggleFavourite = viewModel::toggleFavourite,
            onDismiss = { viewModel.dismissResult() },
        )
    }
}

@Composable
private fun CameraScanner(
    analyzer: QrAnalyzer,
    detected: ScanContent?,
    detectedBox: QrBox?,
    onPickPhoto: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }

    DisposableEffect(lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        providerFuture.addListener({
            if (disposed) return@addListener
            val p = providerFuture.get().also { provider = it }
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { it.setAnalyzer(executor, analyzer) }
            runCatching {
                p.unbindAll()
                camera = p.bindToLifecycle(
                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
                )
            }.onFailure {
                Toast.makeText(context, context.getString(R.string.scan_camera_failed), Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            provider?.unbindAll()
            executor.shutdown()
            camera = null
        }
    }

    val hasFlash = camera?.cameraInfo?.hasFlashUnit() == true
    val maxZoom = camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 1f

    // Positions (in this screen's coordinates) used by the overlay
    var screenOrigin by remember { mutableStateOf(Offset.Zero) }
    var screenSize by remember { mutableStateOf(Size.Zero) }
    var idleFrame by remember { mutableStateOf(Rect.Zero) }

    Box(
        Modifier
            .fillMaxSize()
            .background(CameraBackground)
            .onGloballyPositioned {
                screenOrigin = it.positionInRoot()
                screenSize = Size(it.size.width.toFloat(), it.size.height.toFloat())
            }
    ) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        // Dimmed surround, viewfinder, scan sweep and detection effects
        ScanOverlay(
            idleFrame = idleFrame,
            codeFrame = detectedBox?.let { mapToScreen(it, screenSize) },
            found = detected != null,
            modifier = Modifier.fillMaxSize()
        )

        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Top bar
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.scan_title), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f))
                RoundIcon(Icons.Outlined.Settings, stringResource(R.string.scan_settings), onOpenSettings)
            }

            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Invisible placeholder: tells the overlay where the resting viewfinder sits
                Box(
                    Modifier
                        .size(250.dp)
                        .onGloballyPositioned {
                            val p = it.positionInRoot() - screenOrigin
                            idleFrame = Rect(p, Size(it.size.width.toFloat(), it.size.height.toFloat()))
                        }
                )
                Spacer(Modifier.height(28.dp))
                HintOrFoundChip(detected)
            }

            // Zoom
            if (maxZoom >= 2f) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    listOf(1f, 2f).forEach { level ->
                        ZoomChip(
                            stringResource(R.string.scan_zoom, level.toInt()),
                            stringResource(R.string.scan_zoom_desc, level.toInt()),
                            selected = zoom == level
                        ) {
                            zoom = level
                            camera?.cameraControl?.setZoomRatio(level)
                        }
                    }
                }
            }

            // Bottom controls
            Row(
                Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 20.dp, top = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIcon(Icons.Outlined.Image, stringResource(R.string.scan_from_photo), onPickPhoto, size = 56)
                // Stays tappable without a flash, so it can say why it doesn't work
                val torchUnavailable = camera != null && !hasFlash
                val unavailableMsg = stringResource(R.string.scan_torch_unavailable_msg)
                FilledIconButton(
                    onClick = {
                        if (torchUnavailable) {
                            Toast.makeText(context, unavailableMsg, Toast.LENGTH_SHORT).show()
                        } else {
                            torchOn = !torchOn
                            camera?.cameraControl?.enableTorch(torchOn)
                        }
                    },
                    modifier = Modifier.size(76.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (torchUnavailable) Color.White.copy(alpha = 0.14f) else Teal400,
                        contentColor = if (torchUnavailable) Color.White.copy(alpha = 0.6f) else Teal950
                    )
                ) {
                    Icon(
                        if (torchOn || torchUnavailable) Icons.Outlined.FlashlightOff else Icons.Outlined.FlashlightOn,
                        contentDescription = stringResource(
                            when {
                                torchUnavailable -> R.string.scan_torch_unavailable
                                torchOn -> R.string.scan_torch_off
                                else -> R.string.scan_torch_on
                            }
                        ),
                        modifier = Modifier.size(30.dp)
                    )
                }
                RoundIcon(Icons.AutoMirrored.Outlined.List, stringResource(R.string.scan_open_history), onOpenHistory, size = 56)
            }
        }
    }
}

/**
 * Maps a code's box from the camera image onto the screen. The preview uses FILL_CENTER
 * (scaled up to fill, then centred), so the same scale and offset apply here.
 */
private fun mapToScreen(box: QrBox, screen: Size): Rect? {
    if (screen.width <= 0f || box.imageWidth <= 0f) return null
    val scale = max(screen.width / box.imageWidth, screen.height / box.imageHeight)
    val dx = (screen.width - box.imageWidth * scale) / 2f
    val dy = (screen.height - box.imageHeight * scale) / 2f
    return Rect(box.left * scale + dx, box.top * scale + dy, box.right * scale + dx, box.bottom * scale + dy)
}

/**
 * Everything drawn over the camera:
 * - Scanning: the area outside the frame is dimmed, corners gently "breathe", and a glowing line
 *   with a fading trail sweeps down.
 * - Detected: the frame springs onto the real code, the code flashes, a ring ripples outwards
 *   and a tick draws itself in the middle.
 */
@Composable
private fun ScanOverlay(idleFrame: Rect, codeFrame: Rect?, found: Boolean, modifier: Modifier) {
    val density = LocalDensity.current
    val pad = with(density) { 16.dp.toPx() }
    val minSide = with(density) { 140.dp.toPx() }

    // Where the frame should be right now
    val target = when {
        idleFrame == Rect.Zero -> null
        !found -> idleFrame
        codeFrame != null -> codeFrame.inflate(pad).atLeast(minSide)
        else -> idleFrame.deflate(idleFrame.width * 0.17f)
    }
    val frame = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    LaunchedEffect(target) {
        val t = target ?: return@LaunchedEffect
        if (frame.value == Rect.Zero) frame.snapTo(t)
        else frame.animateTo(t, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow))
    }

    // Idle motion
    val idle = rememberInfiniteTransition(label = "scanIdle")
    val sweep by idle.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "sweep"
    )
    val breath by idle.animateFloat(
        initialValue = 0.9f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath"
    )

    // Detection effects
    val flash = remember { Animatable(0f) }
    val ripple = remember { Animatable(1f) }   // 1 = finished / hidden
    val badge = remember { Animatable(0f) }
    val tick = remember { Animatable(0f) }
    LaunchedEffect(found) {
        if (found) {
            launch { delay(140); flash.animateTo(0.42f, tween(110)); flash.animateTo(0f, tween(360)) }
            launch { delay(180); ripple.snapTo(0f); ripple.animateTo(1f, tween(700, easing = LinearOutSlowInEasing)) }
            launch { delay(220); badge.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) }
            launch { delay(330); tick.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) }
        } else {
            flash.snapTo(0f); ripple.snapTo(1f); badge.snapTo(0f); tick.snapTo(0f)
        }
    }
    val scrimAlpha by animateFloatAsState(if (found) 0.62f else 0.42f, tween(300), label = "scrim")
    val cornerColor by animateColorAsState(if (found) Color.White else Teal400, tween(250), label = "corners")

    Canvas(modifier) {
        val r = frame.value
        if (r.width <= 0f) return@Canvas
        val radius = 18.dp.toPx()

        // 1. Dim everything outside the frame
        val hole = Path().apply { addRoundRect(RoundRect(r, CornerRadius(radius))) }
        val scrim = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addPath(hole)
        }
        drawPath(scrim, Color.Black.copy(alpha = scrimAlpha))

        // 2. Flash over the code
        if (flash.value > 0f) {
            drawRoundRect(Teal400.copy(alpha = flash.value), r.topLeft, r.size, CornerRadius(radius))
        }

        // 3. Sweep line with a glowing trail (scanning only)
        if (!found) {
            val inset = 18.dp.toPx()
            val y = r.top + r.height * sweep
            val trailTop = maxOf(r.top, y - 64.dp.toPx())
            if (y - trailTop > 1f) {
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Teal400.copy(alpha = 0.32f)),
                        startY = trailTop, endY = y
                    ),
                    topLeft = Offset(r.left + inset, trailTop),
                    size = Size(r.width - inset * 2, y - trailTop)
                )
            }
            drawRoundRect(
                Teal400, topLeft = Offset(r.left + inset, y - 1.5.dp.toPx()),
                size = Size(r.width - inset * 2, 3.dp.toPx()), cornerRadius = CornerRadius(1.5.dp.toPx())
            )
        }

        // 4. Corner brackets
        val arm = minOf(44.dp.toPx() * (if (found) 1f else breath), r.width / 3f)
        drawCorners(r, cornerColor, stroke = (if (found) 6 else 5).dp.toPx(), arm = arm, radius = radius)

        // 5. Ripple ring from the code
        if (ripple.value < 1f) {
            val base = maxOf(r.width, r.height) / 2f
            drawCircle(
                Teal400.copy(alpha = (1f - ripple.value) * 0.8f),
                radius = base + ripple.value * 110.dp.toPx(),
                center = r.center,
                style = Stroke((3f * (1f - ripple.value) + 1f).dp.toPx())
            )
        }

        // 6. Tick badge that draws itself
        if (badge.value > 0f) {
            val badgeR = 30.dp.toPx() * badge.value
            drawCircle(Teal400, badgeR, r.center)
            if (tick.value > 0f) {
                val c = r.center
                val s = 30.dp.toPx()
                val full = Path().apply {
                    moveTo(c.x - s * 0.42f, c.y + s * 0.02f)
                    lineTo(c.x - s * 0.12f, c.y + s * 0.32f)
                    lineTo(c.x + s * 0.44f, c.y - s * 0.30f)
                }
                val measure = PathMeasure().apply { setPath(full, false) }
                val part = Path()
                measure.getSegment(0f, measure.length * tick.value, part, true)
                drawPath(part, Teal950, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

private fun Rect.atLeast(side: Float): Rect {
    val w = maxOf(width, side)
    val h = maxOf(height, side)
    return Rect(center.x - w / 2f, center.y - h / 2f, center.x + w / 2f, center.y + h / 2f)
}

private fun DrawScope.drawCorners(r: Rect, color: Color, stroke: Float, arm: Float, radius: Float) {
    val half = stroke / 2
    val l = r.left + half
    val t = r.top + half
    val rt = r.right - half
    val b = r.bottom - half
    val rad = minOf(radius, arm)
    fun corner(path: Path) = drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
    corner(Path().apply { moveTo(l, t + arm); lineTo(l, t + rad); quadraticTo(l, t, l + rad, t); lineTo(l + arm, t) })
    corner(Path().apply { moveTo(rt - arm, t); lineTo(rt - rad, t); quadraticTo(rt, t, rt, t + rad); lineTo(rt, t + arm) })
    corner(Path().apply { moveTo(l, b - arm); lineTo(l, b - rad); quadraticTo(l, b, l + rad, b); lineTo(l + arm, b) })
    corner(Path().apply { moveTo(rt - arm, b); lineTo(rt - rad, b); quadraticTo(rt, b, rt, b - rad); lineTo(rt, b - arm) })
}

/**
 * "Point the camera…" hint while scanning; the "Link found · …" chip pops in once detected.
 * Kept as its own function so AnimatedVisibility isn't resolved against the parent Column's scope.
 */
@Composable
private fun HintOrFoundChip(detected: ScanContent?) {
    Box(Modifier.heightIn(min = 44.dp).padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
        if (detected == null) {
            Text(
                stringResource(R.string.scan_hint), textAlign = TextAlign.Center,
                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }
        AnimatedVisibility(
            visible = detected != null,
            enter = fadeIn(tween(220, delayMillis = 380)) +
                scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.85f) +
                slideInVertically(tween(280, delayMillis = 380)) { it / 2 },
            exit = fadeOut(tween(120)),
        ) {
            detected?.let { FoundChip(it) }
        }
    }
}

@Composable
private fun FoundChip(content: ScanContent) {
    val style = content.type.style()
    Row(
        Modifier
            .background(Color.White, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(style.icon, contentDescription = null, tint = Color(0xFF0F766E), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.scan_found_chip, style.label, content.title),
            color = Color(0xFF111827), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 280.dp)
        )
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, description: String, onClick: () -> Unit, size: Int = 48) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(size.dp),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = Color.White.copy(alpha = 0.14f), contentColor = Color.White
        )
    ) { Icon(icon, contentDescription = description) }
}

@Composable
private fun ZoomChip(label: String, description: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        // 48dp tall to meet the minimum touch-target size
        modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 56.dp).semantics {
            contentDescription = description
            this.selected = selected
        },
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (selected) Color(0xFFF3F4F6) else Color.White.copy(alpha = 0.14f),
            contentColor = if (selected) Color(0xFF111827) else Color.White
        )
    ) { Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium) }
}

private fun Context.hasCameraPermission() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
