package com.yantrapulse.ui.screens

import androidx.compose.animation.core.animateIntAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yantrapulse.export.BilingualTtsSpeaker
import com.yantrapulse.export.MechanicReportExporter
import com.yantrapulse.ui.VerdictBundle
import com.yantrapulse.ui.components.OverlaidSpectrumCanvas
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.BorderSubtle
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.CyanTrace
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.ObsidianBg
import com.yantrapulse.ui.theme.PanelSurface
import com.yantrapulse.ui.theme.TextSecondary

@Composable
fun VerdictReportScreen(
    verdict: VerdictBundle?,
    ttsSpeaker: BilingualTtsSpeaker,
    onBack: () -> Unit,
    onScanAgain: () -> Unit
) {
    if (verdict == null) {
        Box(modifier = Modifier.fillMaxSize().background(ObsidianBg), contentAlignment = Alignment.Center) {
            Text("No scan verdict yet.", color = TextSecondary)
        }
        return
    }

    val context = LocalContext.current
    var hindiMode by remember { mutableStateOf(false) }
    val diag = verdict.diagnosis
    val report = verdict.report
    val animatedScore by animateIntAsState(targetValue = diag.healthScore, label = "healthGauge")

    val statusColor = when {
        diag.healthScore >= 80 -> EmeraldHealthy
        diag.healthScore >= 60 -> AmberWarn
        else -> CrimsonAlert
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Language + TTS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    ttsSpeaker.stop()
                    onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column {
                    Text(verdict.applianceName, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(report.generatedBy, color = CyanTrace, fontSize = 11.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = hindiMode,
                    onClick = { hindiMode = !hindiMode },
                    label = { Text(if (hindiMode) "हिंदी" else "EN", fontSize = 11.sp) }
                )
                IconButton(onClick = {
                    val spoken = if (hindiMode) {
                        "${report.summaryHi} ${report.technicianBriefHi}"
                    } else {
                        "${report.summaryEn} ${report.technicianBriefEn}"
                    }
                    ttsSpeaker.speak(spoken, hindi = hindiMode)
                }) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak Diagnosis", tint = CyanTrace)
                }
            }
        }

        // Hero Health Gauge + Fault Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelSurface, RoundedCornerShape(16.dp))
                .border(1.5.dp, statusColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(86.dp)) {
                CircularProgressIndicator(
                    progress = { animatedScore / 100f },
                    color = statusColor,
                    trackColor = BorderSubtle,
                    strokeWidth = 8.dp,
                    modifier = Modifier.fillMaxSize()
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$animatedScore", color = statusColor, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Text("/100", color = TextSecondary, fontSize = 10.sp)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (hindiMode) diag.urgency.labelHi else diag.urgency.labelEn,
                    color = statusColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (hindiMode) diag.primaryFault.titleHi else diag.primaryFault.titleEn,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${diag.evidence.measuredRpm.toInt()} RPM • Confidence ${(diag.confidence * 100).toInt()}%",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Overlaid Healthy vs Fault Spectrum Card
        OverlaidSpectrumCanvas(
            currentSpectrumDb = diag.currentImuSpectrumDb,
            baselineSpectrumDb = diag.baselineImuSpectrumDb
        )

        // Why YantraPulse Flagged This (Transparent Physics Proof)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelSurface, RoundedCornerShape(14.dp))
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("WHY YANTRAPULSE FLAGGED THIS", color = CyanTrace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(
                text = if (hindiMode) report.summaryHi else report.summaryEn,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = if (hindiMode) report.rootCauseHi else report.rootCauseEn,
                color = TextSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(2.dp))
            diag.evidence.evidenceBullets.forEach { bullet ->
                Text("• $bullet", color = EmeraldHealthy, fontSize = 11.sp)
            }
        }

        // Fair Indian Repair Cost Estimate (INR)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelSurface, RoundedCornerShape(14.dp))
                .border(1.dp, AmberWarn.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val fc = report.fairCostInr
            Text("FAIR INDIAN REPAIR ESTIMATE (₹)", color = AmberWarn, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "₹${fc.partsMin + fc.laborMin} – ₹${fc.partsMax + fc.laborMax}",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Parts: ₹${fc.partsMin}–₹${fc.partsMax}  •  Labor: ₹${fc.laborMin}–₹${fc.laborMax}",
                color = TextSecondary,
                fontSize = 12.sp
            )
            Text(fc.fairTotalNote, color = Color.White, fontSize = 12.sp)
        }

        // DIY vs Technician Checklist
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelSurface, RoundedCornerShape(14.dp))
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (hindiMode) "सुरक्षित जांच और मैकेनिक निर्देश" else "SAFE DIY & MECHANIC-PROOF BRIEF",
                color = CyanTrace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            val steps = if (hindiMode) report.diyChecksHi else report.diyChecksEn
            steps.forEachIndexed { idx, step ->
                Text("${idx + 1}. $step", color = Color.White, fontSize = 12.sp)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (hindiMode) "मैकेनिक से कहें: ${report.technicianBriefHi}" else "Tell Technician: ${report.technicianBriefEn}",
                color = AmberWarn,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Export PDF & WhatsApp Share Card
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val uri = MechanicReportExporter.exportPdfCertificate(
                        context, verdict.applianceName, verdict.category, diag, report
                    )
                    MechanicReportExporter.launchShareIntent(context, uri, "application/pdf", "Share PDF Certificate")
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = CyanTrace, contentColor = ObsidianBg),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export PDF", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    val uri = MechanicReportExporter.exportShareCardPng(
                        context, verdict.applianceName, verdict.category, diag, report
                    )
                    MechanicReportExporter.launchShareIntent(context, uri, "image/png", "Share Diagnostic Card")
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = EmeraldHealthy, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share Card", color = EmeraldHealthy, fontWeight = FontWeight.SemiBold)
            }
        }

        OutlinedButton(
            onClick = onScanAgain,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Run Another Scan", color = Color.White)
        }
    }
}
