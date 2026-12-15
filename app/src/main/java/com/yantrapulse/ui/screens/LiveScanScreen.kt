package com.yantrapulse.ui.screens

import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Stop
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
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.BorderSubtle
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.CyanTrace
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.ObsidianBg
import com.yantrapulse.ui.theme.PanelSurface
import com.yantrapulse.ui.theme.TextSecondary
import java.util.concurrent.Executors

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
                        text = "${category.displayName} • Source: ${scanState.activeAudioSource}",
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
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.label, fontSize = 12.sp) }
                )
            }
        }

        // Hero 60fps Dual-Channel Spectrum + Waveform
        DualSpectrumCanvas(frame = scanState.latestFrame)

        // Status & Progress Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelSurface, RoundedCornerShape(14.dp))
                .border(
                    1.dp,
                    when (scanState.phase) {
                        ScanPhase.HAND_SLIP_PAUSE -> AmberWarn
                        ScanPhase.SCANNING -> EmeraldHealthy
                        ScanPhase.COMPLETE -> CyanTrace
                        else -> BorderSubtle
                    },
                    RoundedCornerShape(14.dp)
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp)) {
                    CircularProgressIndicator(
                        progress = { scanState.progress },
                        color = if (scanState.phase == ScanPhase.HAND_SLIP_PAUSE) AmberWarn else CyanTrace,
                        trackColor = BorderSubtle,
                        strokeWidth = 4.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        text = "${(scanState.progress * 100).toInt()}%",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column {
                    Text(
                        text = scanState.phase.name.replace("_", " "),
                        color = CyanTrace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = scanState.statusBanner,
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
            }

            Button(
                onClick = { if (isScanning) onStopScan() else onStartScan() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isScanning) CrimsonAlert else EmeraldHealthy,
                    contentColor = ObsidianBg
                ),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = if (isScanning) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = if (isScanning) "Stop" else "Start"
                )
                Spacer(Modifier.width(4.dp))
                Text(if (isScanning) "Stop" else "Start", fontWeight = FontWeight.Bold)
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(PanelSurface)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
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

        // Top-right Torch & OCR controls
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { analyzer.forceOcrNextFrame = true },
                modifier = Modifier
                    .size(32.dp)
                    .background(ObsidianBg.copy(alpha = 0.7f), CircleShape)
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Nameplate", tint = CyanTrace, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    torchEnabled = !torchEnabled
                    boundCamera?.cameraControl?.enableTorch(torchEnabled)
                },
                modifier = Modifier
                    .size(32.dp)
                    .background(ObsidianBg.copy(alpha = 0.7f), CircleShape)
            ) {
                Icon(
                    if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    contentDescription = "Flash",
                    tint = if (torchEnabled) AmberWarn else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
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
