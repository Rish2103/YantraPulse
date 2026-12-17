package com.yantrapulse.ui.screens

import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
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
import com.yantrapulse.ui.components.MetallicCard
import com.yantrapulse.ui.components.rememberHapticAction
import com.yantrapulse.ui.components.tactileClick
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.BorderSubtle
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.CyanTrace
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.ObsidianBg
import com.yantrapulse.ui.theme.PanelSurface
import com.yantrapulse.ui.theme.TextSecondary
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
    val pulseTransition = rememberInfiniteTransition(label = "scanSonar")
    val sonarScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sonarScale"
    )
    val sonarAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sonarAlpha"
    )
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
            .background(ObsidianBg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column {
                    Text(applianceName, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = category.displayName,
                        color = CyanTrace,
                        fontSize = 11.sp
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
                    .background(AmberWarn.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                    .border(1.dp, AmberWarn, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mic permission required for Live mode",
                    color = AmberWarn,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onRequestPermissions,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberWarn, contentColor = ObsidianBg)
                ) {
                    Text("Grant", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Mode Switcher
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ScanMode.entries.forEach { mode ->
                FilterChip(
                    selected = scanMode == mode,
                    enabled = !isScanning,
                    onClick = {
                        haptic(false)
                        onSelectMode(mode)
                    },
                    shape = RoundedCornerShape(50),
                    label = { Text(mode.label, fontSize = 12.sp) }
                )
            }
        }

        // Collapsible / Expandable 60fps Dual-Channel Spectrum + Waveform
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PanelSurface)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE VIBRATION & SOUND",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CompactCircleButton(
                        icon = if (graphsViewState == PanelViewState.MAXIMIZED) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                        contentDescription = if (graphsViewState == PanelViewState.MAXIMIZED) "Normal Graph Size" else "Maximize Graphs",
                        tint = CyanTrace,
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
                        tint = Color.White,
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

        // Status & Progress Bar (with pulsing sonar ring during active scan)
        MetallicCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp,
            borderBrush = androidx.compose.ui.graphics.Brush.linearGradient(
                listOf(
                    when (scanState.phase) {
                        ScanPhase.HAND_SLIP_PAUSE -> AmberWarn
                        ScanPhase.SCANNING -> EmeraldHealthy
                        ScanPhase.COMPLETE -> CyanTrace
                        else -> BorderSubtle
                    }.copy(alpha = 0.6f),
                    Color.White.copy(alpha = 0.05f)
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(52.dp)) {
                        if (isScanning) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .graphicsLayer {
                                        scaleX = sonarScale
                                        scaleY = sonarScale
                                    }
                                    .border(
                                        2.dp,
                                        (if (scanState.phase == ScanPhase.HAND_SLIP_PAUSE) AmberWarn else CyanTrace)
                                            .copy(alpha = sonarAlpha),
                                        CircleShape
                                    )
                            )
                        }
                        CircularProgressIndicator(
                            progress = { scanState.progress },
                            color = if (scanState.phase == ScanPhase.HAND_SLIP_PAUSE) AmberWarn else CyanTrace,
                            trackColor = BorderSubtle,
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(46.dp)
                        )
                        Text(
                            text = "${(scanState.progress * 100).toInt()}%",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        val phaseLabel = when (scanState.phase) {
                            ScanPhase.IDLE -> "Ready"
                            ScanPhase.AMBIENT_CALIBRATING -> "Calibrating"
                            ScanPhase.WAITING_FOR_CONTACT -> "Place Phone"
                            ScanPhase.SCANNING -> "Scanning"
                            ScanPhase.HAND_SLIP_PAUSE -> "Hold Steady"
                            ScanPhase.ANALYZING -> "Analyzing"
                            ScanPhase.COMPLETE -> "Done"
                        }
                        Text(
                            text = phaseLabel,
                            color = CyanTrace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = scanState.errorMessage ?: scanState.statusBanner,
                            color = if (scanState.errorMessage != null) AmberWarn else Color.White,
                            fontSize = 12.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isScanning) CrimsonAlert else EmeraldHealthy)
                        .tactileClick(strongHaptic = true) {
                            if (isScanning) onStopScan() else onStartScan()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isScanning) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = if (isScanning) "Stop" else "Start",
                            tint = ObsidianBg,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isScanning) "Stop" else "Start",
                            color = ObsidianBg,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        if (scanState.phase == ScanPhase.COMPLETE && scanState.completedBaseline != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EmeraldHealthy.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                    .border(1.dp, EmeraldHealthy, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Healthy Baseline Locked!", color = EmeraldHealthy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Baseline RPM: ${scanState.completedBaseline.fundamentalHz.let { (it * 60).toInt() }}. Now run a fault scan to compare.",
                        color = Color.White,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = {
                        onSelectMode(ScanMode.DIAGNOSE)
                        onStartScan()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanTrace, contentColor = ObsidianBg)
                ) {
                    Text("Diagnose", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                .clip(RoundedCornerShape(14.dp))
                .background(PanelSurface)
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .clickable { onChangeViewState(PanelViewState.NORMAL) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Videocam, contentDescription = null, tint = CyanTrace, modifier = Modifier.size(18.dp))
                Text(
                    text = visionTelemetry.detectedModelText ?: "AR Camera & OCR (Minimized)",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                CompactCircleButton(
                    icon = Icons.Default.OpenInFull,
                    contentDescription = "Maximize Camera",
                    tint = CyanTrace,
                    onClick = { onChangeViewState(PanelViewState.MAXIMIZED) }
                )
                CompactCircleButton(
                    icon = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Expand Camera",
                    tint = Color.White,
                    onClick = { onChangeViewState(PanelViewState.NORMAL) }
                )
            }
        }
        return
    }

    val targetHeight by animateDpAsState(
        targetValue = if (viewState == PanelViewState.MAXIMIZED) 280.dp else 148.dp,
        label = "cameraHeight"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(targetHeight)
            .clip(RoundedCornerShape(16.dp))
            .background(PanelSurface)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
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
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // AR Placement Crosshair Overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(CyanTrace.copy(alpha = 0.85f), radius = 28.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
            drawLine(CyanTrace, Offset(c.x - 36f, c.y), Offset(c.x + 36f, c.y), strokeWidth = 2f)
            drawLine(CyanTrace, Offset(c.x, c.y - 36f), Offset(c.x, c.y + 36f), strokeWidth = 2f)
        }

        // Top-right Torch, OCR & Resize controls (properly spaced, no overlap)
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
                tint = CyanTrace,
                onClick = { analyzer.forceOcrNextFrame = true }
            )
            CompactCircleButton(
                icon = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                contentDescription = "Flash",
                tint = if (torchEnabled) AmberWarn else Color.White,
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
                tint = TextSecondary,
                onClick = { onChangeViewState(PanelViewState.MINIMIZED) }
            )
        }

        // Bottom vision telemetry strip
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(ObsidianBg.copy(alpha = 0.72f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val ocrStr = buildString {
                append(visionTelemetry.detectedModelText ?: "Aim crosshair at Nameplate / Error LED")
                visionTelemetry.detectedRatedRpm?.let { append(" • Rated ${it.toInt()} RPM") }
            }
            Text(ocrStr, color = Color.White, fontSize = 10.sp)
            if (visionTelemetry.ledBlinkCount > 0) {
                Text(
                    text = "LED: ${visionTelemetry.ledBlinkCount} blinks",
                    color = AmberWarn,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CompactCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.78f))
            .border(1.dp, BorderSubtle.copy(alpha = 0.8f), CircleShape)
            .clickable(onClick = onClick),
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
