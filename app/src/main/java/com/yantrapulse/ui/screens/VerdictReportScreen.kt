package com.yantrapulse.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yantrapulse.dsp.FaultClass
import com.yantrapulse.export.BilingualTtsSpeaker
import com.yantrapulse.export.MechanicReportExporter
import com.yantrapulse.ui.VerdictBundle
import com.yantrapulse.ui.components.MetallicCard
import com.yantrapulse.ui.components.OverlaidSpectrumCanvas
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
    val haptic = rememberHapticAction()
    var hindiMode by remember { mutableStateOf(false) }
    var showTechDetails by remember { mutableStateOf(false) }
    val diag = verdict.diagnosis
    val report = verdict.report
    val animatedScore by animateIntAsState(targetValue = diag.healthScore, label = "healthGauge")

    val statusColor = when {
        diag.healthScore >= 80 -> EmeraldHealthy
        diag.healthScore >= 60 -> AmberWarn
        else -> CrimsonAlert
    }

    val heroHeadline = when {
        diag.healthScore >= 80 -> if (hindiMode) "मशीन स्वस्थ है" else "Running Smoothly"
        diag.healthScore >= 60 -> if (hindiMode) "निगरानी रखें" else "Keep an Eye On It"
        diag.healthScore >= 35 -> if (hindiMode) "जल्द सर्विस कराएं" else "Service Recommended"
        else -> if (hindiMode) "तुरंत बंद करें" else "Switch Off & Check"
    }

    val heroSubtitle = when {
        diag.healthScore >= 80 -> if (hindiMode) "कोई खराबी नहीं मिली" else "Everything looks normal"
        else -> if (hindiMode) diag.primaryFault.titleHi else diag.primaryFault.titleEn
    }

    // Dynamic 3 at-a-glance human status pills
    val vibLabel = when {
        diag.healthScore >= 80 -> if (hindiMode) "सामान्य" else "Smooth"
        diag.healthScore >= 60 -> if (hindiMode) "हल्का" else "Moderate"
        else -> if (hindiMode) "तेज़" else "High"
    }
    val vibColor = if (diag.healthScore >= 80) EmeraldHealthy else if (diag.healthScore >= 60) AmberWarn else CrimsonAlert

    val soundLabel = when {
        diag.primaryFault == FaultClass.FRICTION_CAVITATION -> if (hindiMode) "तेज़ घर्षण" else "Loud Hiss"
        diag.healthScore >= 80 -> if (hindiMode) "शांत" else "Quiet"
        diag.healthScore >= 60 -> if (hindiMode) "सामान्य" else "Noticeable"
        else -> if (hindiMode) "शोर" else "Rough"
    }
    val soundColor = if (diag.healthScore >= 80) EmeraldHealthy else if (diag.healthScore >= 60) AmberWarn else CrimsonAlert

    val stabilityLabel = when {
        diag.evidence.kurtosis <= verdict.category.physicsProfile.kurtosisNormalMax -> if (hindiMode) "स्थिर" else "Steady"
        diag.healthScore >= 60 -> if (hindiMode) "हल्का झटका" else "Mild Jolt"
        else -> if (hindiMode) "अस्थिर" else "Unsteady"
    }
    val stabilityColor = if (diag.evidence.kurtosis <= verdict.category.physicsProfile.kurtosisNormalMax) {
        EmeraldHealthy
    } else if (diag.healthScore >= 60) {
        AmberWarn
    } else {
        CrimsonAlert
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                    onClick = {
                        haptic(false)
                        hindiMode = !hindiMode
                    },
                    label = { Text(if (hindiMode) "हिंदी" else "EN", fontSize = 11.sp) }
                )
                IconButton(onClick = {
                    haptic(false)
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

        // Dynamic Hero Health Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(statusColor.copy(alpha = 0.16f), PanelSurface)
                    )
                )
                .border(1.5.dp, statusColor.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(92.dp)) {
                CircularProgressIndicator(
                    progress = { animatedScore / 100f },
                    color = statusColor,
                    trackColor = BorderSubtle,
                    strokeWidth = 9.dp,
                    modifier = Modifier.fillMaxSize()
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$animatedScore", color = statusColor, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text("/100", color = TextSecondary, fontSize = 10.sp)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = heroHeadline,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = heroSubtitle,
                    color = statusColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // 3 At-a-Glance Status Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AtAGlancePill(
                label = if (hindiMode) "कंपन" else "Vibration",
                value = vibLabel,
                color = vibColor,
                modifier = Modifier.weight(1f)
            )
            AtAGlancePill(
                label = if (hindiMode) "आवाज़" else "Sound",
                value = soundLabel,
                color = soundColor,
                modifier = Modifier.weight(1f)
            )
            AtAGlancePill(
                label = if (hindiMode) "संतुलन" else "Stability",
                value = stabilityLabel,
                color = stabilityColor,
                modifier = Modifier.weight(1f)
            )
        }

        // Plain-Language Summary & Cause
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelSurface, RoundedCornerShape(16.dp))
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (hindiMode) "जांच का सारांश" else "WHAT WE FOUND",
                color = CyanTrace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (hindiMode) report.summaryHi else report.summaryEn,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = if (hindiMode) report.rootCauseHi else report.rootCauseEn,
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }

        // Adaptive Card: No Repair Needed (Healthy >= 80) OR Estimated Repair Cost (< 80)
        if (diag.healthScore >= 80) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EmeraldHealthy.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                    .border(1.dp, EmeraldHealthy.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EmeraldHealthy,
                    modifier = Modifier.size(28.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (hindiMode) "रिपेयर की जरूरत नहीं" else "No Repair Needed",
                        color = EmeraldHealthy,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hindiMode) {
                            "आपकी मशीन सामान्य रूप से काम कर रही है।"
                        } else {
                            "Your ${verdict.category.displayName.lowercase()} is in great shape."
                        },
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            val fc = report.fairCostInr
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelSurface, RoundedCornerShape(16.dp))
                    .border(1.dp, AmberWarn.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (hindiMode) "अनुमानित रिपेयर खर्च (₹)" else "ESTIMATED REPAIR COST (₹)",
                    color = AmberWarn,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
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
        }

        // Actionable Next Steps
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelSurface, RoundedCornerShape(16.dp))
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (hindiMode) "आगे क्या करें" else "RECOMMENDED NEXT STEPS",
                color = CyanTrace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            val steps = if (hindiMode) report.diyChecksHi else report.diyChecksEn
            steps.forEachIndexed { idx, step ->
                Text("${idx + 1}. $step", color = Color.White, fontSize = 13.sp, lineHeight = 18.sp)
            }
            if (diag.healthScore < 80) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (hindiMode) "मैकेनिक से कहें: ${report.technicianBriefHi}" else "What to tell the technician: ${report.technicianBriefEn}",
                    color = AmberWarn,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Collapsible Technical Details (For Engineers & Judges)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelSurface, RoundedCornerShape(14.dp))
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showTechDetails = !showTechDetails },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TECHNICAL DETAILS (SPECTRUM & PHYSICS)",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = if (showTechDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = "Toggle Technical Details",
                    tint = TextSecondary
                )
            }
            AnimatedVisibility(visible = showTechDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Estimated Speed: ${diag.evidence.measuredRpm.toInt()} RPM • Confidence: ${(diag.confidence * 100).toInt()}%",
                        color = CyanTrace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    OverlaidSpectrumCanvas(
                        currentSpectrumDb = diag.currentImuSpectrumDb,
                        baselineSpectrumDb = diag.baselineImuSpectrumDb
                    )
                    diag.evidence.evidenceBullets.forEach { bullet ->
                        Text("• $bullet", color = EmeraldHealthy, fontSize = 11.sp)
                    }
                }
            }
        }

        // Export PDF & Share Card
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    haptic(true)
                    val uri = MechanicReportExporter.exportPdfCertificate(
                        context, verdict.applianceName, verdict.category, diag, report
                    )
                    MechanicReportExporter.launchShareIntent(context, uri, "application/pdf", "Share PDF Certificate")
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = CyanTrace, contentColor = ObsidianBg),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export PDF", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    haptic(true)
                    val uri = MechanicReportExporter.exportShareCardPng(
                        context, verdict.applianceName, verdict.category, diag, report
                    )
                    MechanicReportExporter.launchShareIntent(context, uri, "image/png", "Share Diagnostic Card")
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = EmeraldHealthy, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share Card", color = EmeraldHealthy, fontWeight = FontWeight.SemiBold)
            }
        }

        OutlinedButton(
            onClick = {
                haptic(false)
                onScanAgain()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Scan Again", color = Color.White)
        }
    }
}

@Composable
private fun AtAGlancePill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(PanelSurface, RoundedCornerShape(14.dp))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        Text(value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
