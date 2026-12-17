package com.yantrapulse.ui.screens

import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yantrapulse.camera.CameraDiagnosticsAnalyzer
import com.yantrapulse.camera.VisionTelemetry
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.sensors.DemoSamplePreset
import com.yantrapulse.sensors.LiveScanState
import com.yantrapulse.sensors.ScanMode
import com.yantrapulse.sensors.ScanPhase
import com.yantrapulse.ui.components.DualSpectrumCanvas
import com.yantrapulse.ui.components.StripeCard
import com.yantrapulse.ui.components.StripePrimaryButton
import com.yantrapulse.ui.components.StripeStatusPill
import com.yantrapulse.ui.components.rememberHapticAction
import com.yantrapulse.ui.components.tactileClick
import com.yantrapulse.ui.theme.AmberSignal
import com.yantrapulse.ui.theme.AmberSoft
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.EmeraldTrace
import com.yantrapulse.ui.theme.StripeBlurple
import com.yantrapulse.ui.theme.StripeBlurplePressed
import com.yantrapulse.ui.theme.StripeBlurpleSoft
import com.yantrapulse.ui.theme.StripeCanvas
import com.yantrapulse.ui.theme.StripeHairline
import com.yantrapulse.ui.theme.StripeHeadingStyle
import com.yantrapulse.ui.theme.StripeInk
import com.yantrapulse.ui.theme.StripeInkMuted
import com.yantrapulse.ui.theme.StripeInkSecondary
import com.yantrapulse.ui.theme.StripeOnMedia
import com.yantrapulse.ui.theme.StripeOnPrimary
import com.yantrapulse.ui.theme.StripeSurface
import com.yantrapulse.ui.theme.StripeSurfaceSubdued
import java.util.concurrent.Executors

private enum class PanelViewState { MINIMIZED, NORMAL, MAXIMIZED }

@Composable
fun LiveScanScreen(
    category: MachineCategory,
    applianceName: String,
    scanMode: ScanMode,
    scanState: LiveScanState,
    visionTelemetry: VisionTelemetry,
    hasCameraPermission: Boolean,
    hasAudioPermission: Boolean,
    hasActiveVerdict: Boolean,
    onSelectMode: (ScanMode) -> Unit,
    onVisionUpdate: (VisionTelemetry) -> Unit,
    onRequestPermissions: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onBack: () -> Unit,
    onDiagnosisReady: () -> Unit
) {
    val isScanning = scanState.phase != ScanPhase.IDLE && scanState.phase != ScanPhase.COMPLETE
    val haptic = rememberHapticAction()
    var cameraViewState by remember { mutableStateOf(PanelViewState.NORMAL) }
    var graphsViewState by remember { mutableStateOf(PanelViewState.NORMAL) }

    DisposableEffect(Unit) {
        onDispose {
            onStopScan()
        }
    }

    LaunchedEffect(hasActiveVerdict) {
        if (hasActiveVerdict) {
            onDiagnosisReady()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StripeCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    onStopScan()
                    onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StripeInk)
                }
                Column {
                    Text(applianceName, style = StripeHeadingStyle)
                    Text(
                        text = category.displayName,
                        color = StripeBlurple,
                        fontSize = 12.sp,
                        fontWeight = FontWeight(500)
                    )
                }
            }
        }

        // CameraX AR Placement + Nameplate OCR + LED Blink Strip
        CameraArStrip(
            category = category,
            hasCameraPermission = hasCameraPermission,
            visionTelemetry = visionTelemetry,
            viewState = cameraViewState,
            onChangeViewState = { cameraViewState = it },
            onVisionUpdate = onVisionUpdate
        )

        if (scanState.samplePreset == DemoSamplePreset.LIVE_HARDWARE && !hasAudioPermission) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AmberSoft)
                    .border(1.dp, AmberWarn.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mic permission required for Live mode",
                    color = AmberWarn,
                    fontSize = 12.sp,
                    fontWeight = FontWeight(500),
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                StripePrimaryButton(
                    onClick = onRequestPermissions,
                    height = 34.dp
                ) {
                    Text("Grant", color = StripeOnPrimary, fontSize = 12.sp, fontWeight = FontWeight(500))
                }
            }
        }

        // Stripe Segmented Mode Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(StripeSurfaceSubdued)
                .border(1.dp, StripeHairline, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ScanMode.entries.forEach { mode ->
                val selected = scanMode == mode
                val segBg by animateColorAsState(
                    targetValue = if (selected) StripeSurface else Color.Transparent,
                    animationSpec = tween(160),
                    label = "segBg"
                )
                val shape = RoundedCornerShape(7.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(shape)
                        .background(segBg, shape)
                        .then(if (selected) Modifier.border(1.dp, StripeHairline, shape) else Modifier)
                        .clickable(enabled = !isScanning) {
                            haptic(false)
                            onSelectMode(mode)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        color = if (selected) StripeInk else StripeInkMuted,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight(600) else FontWeight(500)
                    )
                }
            }
        }

        // Collapsible / Expandable 60fps Dual-Channel Spectrum + Waveform
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StripeSurface)
                    .border(1.dp, StripeHairline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live vibration & sound",
                    color = StripeInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight(600)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactCircleButton(
                        icon = if (graphsViewState == PanelViewState.MAXIMIZED) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                        contentDescription = if (graphsViewState == PanelViewState.MAXIMIZED) "Normal Graph Size" else "Maximize Graphs",
                        tint = StripeBlurple,
                        containerColor = StripeSurfaceSubdued,
                        onClick = {
                            graphsViewState = if (graphsViewState == PanelViewState.MAXIMIZED) {
                                PanelViewState.NORMAL
                            } else {
                                PanelViewState.MAXIMIZED
                            }
                        }
                    )
                    CompactCircleButton(
                        icon = if (graphsViewState == PanelViewState.MINIMIZED) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        contentDescription = if (graphsViewState == PanelViewState.MINIMIZED) "Show Graphs" else "Minimize Graphs",
                        tint = StripeInkSecondary,
                        containerColor = StripeSurfaceSubdued,
                        onClick = {
                            graphsViewState = if (graphsViewState == PanelViewState.MINIMIZED) {
                                PanelViewState.NORMAL
                            } else {
                                PanelViewState.MINIMIZED
                            }
                        }
                    )
                }
            }

            AnimatedVisibility(visible = graphsViewState != PanelViewState.MINIMIZED) {
                DualSpectrumCanvas(
                    frame = scanState.latestFrame,
                    expanded = graphsViewState == PanelViewState.MAXIMIZED
                )
            }
        }

        // Status & Deterministic Progress Card (zero gratuitous pulsing)
        StripeCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 12.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp)) {
                        CircularProgressIndicator(
                            progress = { scanState.progress },
                            color = if (scanState.phase == ScanPhase.HAND_SLIP_PAUSE) AmberWarn else StripeBlurple,
                            trackColor = StripeSurfaceSubdued,
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(46.dp)
                        )
                        Text(
                            text = "${(scanState.progress * 100).toInt()}%",
                            color = StripeInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight(600),
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        val phaseLabel = when (scanState.phase) {
                            ScanPhase.IDLE -> "Ready"
                            ScanPhase.AMBIENT_CALIBRATING -> "Calibrating"
                            ScanPhase.WAITING_FOR_CONTACT -> "Place Phone"
                            ScanPhase.SCANNING -> "Scanning"
                            ScanPhase.HAND_SLIP_PAUSE -> "Hold Steady"
                            ScanPhase.ANALYZING -> "Analyzing"
                            ScanPhase.COMPLETE -> "Done"
                        }
                        StripeStatusPill(
                            text = phaseLabel,
                            textColor = if (scanState.phase == ScanPhase.HAND_SLIP_PAUSE) AmberWarn else StripeBlurple,
                            backgroundColor = if (scanState.phase == ScanPhase.HAND_SLIP_PAUSE) AmberSoft else StripeBlurpleSoft
                        )
                        Text(
                            text = scanState.errorMessage ?: scanState.statusBanner,
                            color = if (scanState.errorMessage != null) AmberWarn else StripeInkSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }

                StripePrimaryButton(
                    onClick = { if (isScanning) onStopScan() else onStartScan() },
                    containerColor = if (isScanning) CrimsonAlert else StripeBlurple,
                    pressedColor = if (isScanning) CrimsonAlert.copy(alpha = 0.85f) else StripeBlurplePressed,
                    height = 42.dp
                ) {
                    Icon(
                        imageVector = if (isScanning) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isScanning) "Stop" else "Start",
                        tint = StripeOnPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isScanning) "Stop" else "Start",
                        color = StripeOnPrimary,
                        fontWeight = FontWeight(500),
                        fontSize = 14.sp
                    )
                }
            }
        }

        if (scanState.phase == ScanPhase.COMPLETE && scanState.completedBaseline != null) {
            StripeCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 12.dp,
                borderColor = EmeraldHealthy.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            "Healthy baseline saved",
                            color = EmeraldHealthy,
                            fontSize = 14.sp,
                            fontWeight = FontWeight(600)
                        )
                        Text(
                            "Baseline RPM: ${scanState.completedBaseline.fundamentalHz.let { (it * 60).toInt() }}. Run a fault scan to compare.",
                            color = StripeInkSecondary,
                            fontSize = 12.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    StripePrimaryButton(
                        onClick = {
                            onSelectMode(ScanMode.DIAGNOSE)
                            onStartScan()
                        },
                        height = 38.dp
                    ) {
                        Text("Diagnose", color = StripeOnPrimary, fontSize = 13.sp, fontWeight = FontWeight(500))
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraArStrip(
    category: MachineCategory,
    hasCameraPermission: Boolean,
    visionTelemetry: VisionTelemetry,
    viewState: PanelViewState,
    onChangeViewState: (PanelViewState) -> Unit,
    onVisionUpdate: (VisionTelemetry) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    val analyzer = remember { CameraDiagnosticsAnalyzer(onVisionUpdate) }
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            analyzer.release()
            executor.shutdown()
        }
    }

    if (viewState == PanelViewState.MINIMIZED) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StripeSurface)
                .border(1.dp, StripeHairline, RoundedCornerShape(12.dp))
                .clickable { onChangeViewState(PanelViewState.NORMAL) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Videocam, contentDescription = null, tint = StripeBlurple, modifier = Modifier.size(18.dp))
                Text(
                    text = visionTelemetry.detectedModelText ?: "AR Camera & OCR (Minimized)",
                    color = StripeInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight(500)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                CompactCircleButton(
                    icon = Icons.Default.OpenInFull,
                    contentDescription = "Maximize Camera",
                    tint = StripeBlurple,
                    containerColor = StripeSurfaceSubdued,
                    onClick = { onChangeViewState(PanelViewState.MAXIMIZED) }
                )
                CompactCircleButton(
                    icon = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Expand Camera",
                    tint = StripeInkSecondary,
                    containerColor = StripeSurfaceSubdued,
                    onClick = { onChangeViewState(PanelViewState.NORMAL) }
                )
            }
        }
        return
    }

    val targetHeight by animateDpAsState(
        targetValue = if (viewState == PanelViewState.MAXIMIZED) 280.dp else 148.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "cameraHeight"
    )

    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(targetHeight)
            .clip(shape)
            .background(StripeInk)
            .border(1.dp, StripeHairline, shape)
    ) {
        if (hasCameraPermission) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener({
                        runCatching {
                            val provider = providerFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { it.setAnalyzer(executor, analyzer) }

                            provider.unbindAll()
                            boundCamera = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "AR Camera Reticle (${category.placementHintEn})",
                    color = StripeOnMedia.copy(alpha = 0.72f),
                    fontSize = 12.sp
                )
            }
        }

        // AR Placement Crosshair Overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(EmeraldTrace.copy(alpha = 0.85f), radius = 26.dp.toPx(), center = c, style = Stroke(1.8.dp.toPx()))
            drawLine(EmeraldTrace, Offset(c.x - 32f, c.y), Offset(c.x + 32f, c.y), strokeWidth = 1.8f)
            drawLine(EmeraldTrace, Offset(c.x, c.y - 32f), Offset(c.x, c.y + 32f), strokeWidth = 1.8f)
        }

        // Top-right Torch, OCR & Resize controls
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactCircleButton(
                icon = Icons.Default.QrCodeScanner,
                contentDescription = "Scan Nameplate",
                tint = EmeraldTrace,
                onClick = { analyzer.forceOcrNextFrame = true }
            )
            CompactCircleButton(
                icon = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                contentDescription = "Flash",
                tint = if (torchEnabled) AmberSignal else Color.White,
                onClick = {
                    torchEnabled = !torchEnabled
                    boundCamera?.cameraControl?.enableTorch(torchEnabled)
                }
            )
            CompactCircleButton(
                icon = if (viewState == PanelViewState.MAXIMIZED) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                contentDescription = if (viewState == PanelViewState.MAXIMIZED) "Restore Camera" else "Maximize Camera",
                tint = Color.White,
                onClick = {
                    onChangeViewState(
                        if (viewState == PanelViewState.MAXIMIZED) PanelViewState.NORMAL else PanelViewState.MAXIMIZED
                    )
                }
            )
            CompactCircleButton(
                icon = Icons.Default.KeyboardArrowUp,
                contentDescription = "Minimize Camera",
                tint = Color.White.copy(alpha = 0.85f),
                onClick = { onChangeViewState(PanelViewState.MINIMIZED) }
            )
        }

        // Bottom vision telemetry strip
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(StripeInk.copy(alpha = 0.78f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val ocrStr = buildString {
                append(visionTelemetry.detectedModelText ?: "Aim crosshair at Nameplate / Error LED")
                visionTelemetry.detectedRatedRpm?.let { append("  ·  Rated ${it.toInt()} RPM") }
            }
            Text(
                text = ocrStr,
                color = StripeOnMedia,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            if (visionTelemetry.ledBlinkCount > 0) {
                Text(
                    text = "LED: ${visionTelemetry.ledBlinkCount} blinks",
                    color = AmberSignal,
                    fontSize = 11.sp,
                    fontWeight = FontWeight(600),
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

@Composable
private fun CompactCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    containerColor: Color = StripeInk.copy(alpha = 0.6f),
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(containerColor)
            .tactileClick { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(17.dp)
        )
    }
}
