package com.yantrapulse.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yantrapulse.dsp.FaultClass
import com.yantrapulse.export.BilingualTtsSpeaker
import com.yantrapulse.export.MechanicReportExporter
import com.yantrapulse.ui.VerdictBundle
import com.yantrapulse.ui.components.OverlaidSpectrumCanvas
import com.yantrapulse.ui.components.StripeCard
import com.yantrapulse.ui.components.StripePrimaryButton
import com.yantrapulse.ui.components.StripeSecondaryButton
import com.yantrapulse.ui.components.StripeStatusPill
import com.yantrapulse.ui.components.rememberHapticAction
import com.yantrapulse.ui.theme.AmberSoft
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.CrimsonSoft
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.EmeraldSoft
import com.yantrapulse.ui.theme.StripeBlurple
import com.yantrapulse.ui.theme.StripeCanvas
import com.yantrapulse.ui.theme.StripeHairline
import com.yantrapulse.ui.theme.StripeHeadingStyle
import com.yantrapulse.ui.theme.StripeInk
import com.yantrapulse.ui.theme.StripeInkMuted
import com.yantrapulse.ui.theme.StripeInkSecondary
import com.yantrapulse.ui.theme.StripeOnPrimary
import com.yantrapulse.ui.theme.StripeSurface
import com.yantrapulse.ui.theme.StripeSurfaceSubdued

@Composable
fun VerdictReportScreen(
    verdict: VerdictBundle?,
    ttsSpeaker: BilingualTtsSpeaker,
    onBack: () -> Unit,
    onScanAgain: () -> Unit
) {
    if (verdict == null) {
        Box(modifier = Modifier.fillMaxSize().background(StripeCanvas), contentAlignment = Alignment.Center) {
            Text("No scan verdict yet.", color = StripeInkMuted)
        }
        return
    }

    val context = LocalContext.current
    val haptic = rememberHapticAction()
    var hindiMode by remember { mutableStateOf(false) }
    var showTechDetails by remember { mutableStateOf(false) }
    val diag = verdict.diagnosis
    val report = verdict.report
    val animatedScore by animateIntAsState(
        targetValue = diag.healthScore,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "healthGauge"
    )

    val (statusColor, statusBg) = when {
        diag.healthScore >= 80 -> EmeraldHealthy to EmeraldSoft
        diag.healthScore >= 60 -> AmberWarn to AmberSoft
        else -> CrimsonAlert to CrimsonSoft
    }

    val heroHeadline = when {
        diag.healthScore >= 80 -> if (hindiMode) "मशीन स्वस्थ है" else "Running smoothly"
        diag.healthScore >= 60 -> if (hindiMode) "निगरानी रखें" else "Keep an eye on it"
        diag.healthScore >= 35 -> if (hindiMode) "जल्द सर्विस कराएं" else "Service recommended"
        else -> if (hindiMode) "तुरंत बंद करें" else "Switch off & check"
    }

    val heroSubtitle = when {
        diag.healthScore >= 80 -> if (hindiMode) "कोई खराबी नहीं मिली" else "Everything looks normal"
        else -> if (hindiMode) diag.primaryFault.titleHi else diag.primaryFault.titleEn
    }

    // Dynamic 3 at-a-glance status values
    val vibLabel = when {
        diag.healthScore >= 80 -> if (hindiMode) "सामान्य" else "Smooth"
        diag.healthScore >= 60 -> if (hindiMode) "हल्का" else "Moderate"
        else -> if (hindiMode) "तेज़" else "High"
    }
    val vibColor = if (diag.healthScore >= 80) EmeraldHealthy else if (diag.healthScore >= 60) AmberWarn else CrimsonAlert

    val soundLabel = when {
        diag.primaryFault == FaultClass.FRICTION_CAVITATION -> if (hindiMode) "तेज़ घर्षण" else "Loud hiss"
        diag.healthScore >= 80 -> if (hindiMode) "शांत" else "Quiet"
        diag.healthScore >= 60 -> if (hindiMode) "सामान्य" else "Noticeable"
        else -> if (hindiMode) "शोर" else "Rough"
    }
    val soundColor = if (diag.healthScore >= 80) EmeraldHealthy else if (diag.healthScore >= 60) AmberWarn else CrimsonAlert

    val stabilityLabel = when {
        diag.evidence.kurtosis <= verdict.category.physicsProfile.kurtosisNormalMax -> if (hindiMode) "स्थिर" else "Steady"
        diag.healthScore >= 60 -> if (hindiMode) "हल्का झटका" else "Mild jolt"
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
            .background(StripeCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Language Segmented Toggle + TTS
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                IconButton(onClick = {
                    ttsSpeaker.stop()
                    onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StripeInk)
                }
                Column {
                    Text(verdict.applianceName, style = StripeHeadingStyle)
                    Text(report.generatedBy, color = StripeInkMuted, fontSize = 12.sp, fontWeight = FontWeight(500))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Language segmented pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(StripeSurfaceSubdued)
                        .border(1.dp, StripeHairline, RoundedCornerShape(8.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(false to "EN", true to "हिंदी").forEach { (isHindi, label) ->
                        val active = hindiMode == isHindi
                        val bg by animateColorAsState(
                            targetValue = if (active) StripeSurface else Color.Transparent,
                            animationSpec = tween(140),
                            label = "langBg"
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(bg)
                                .clickable {
                                    haptic(false)
                                    hindiMode = isHindi
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) StripeInk else StripeInkMuted,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight(600) else FontWeight(500)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StripeSurface)
                        .border(1.dp, StripeHairline, RoundedCornerShape(8.dp))
                        .clickable {
                            haptic(false)
                            val spoken = if (hindiMode) {
                                "${report.summaryHi} ${report.technicianBriefHi}"
                            } else {
                                "${report.summaryEn} ${report.technicianBriefEn}"
                            }
                            ttsSpeaker.speak(spoken, hindi = hindiMode)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Speak Diagnosis",
                        tint = StripeBlurple,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Hero Health Card
        StripeCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(88.dp)) {
                    CircularProgressIndicator(
                        progress = { animatedScore / 100f },
                        color = statusColor,
                        trackColor = StripeSurfaceSubdued,
                        strokeWidth = 7.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "$animatedScore",
                            color = StripeInk,
                            fontSize = 24.sp,
                            fontWeight = FontWeight(600),
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Text("/100", color = StripeInkMuted, fontSize = 11.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = heroHeadline,
                        color = StripeInk,
                        fontSize = 20.sp,
                        fontWeight = FontWeight(600),
                        letterSpacing = (-0.3).sp
                    )
                    StripeStatusPill(
                        text = heroSubtitle,
                        textColor = statusColor,
                        backgroundColor = statusBg
                    )
                }
            }
        }

        // 3 At-a-Glance Metric Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AtAGlanceMetric(
                label = if (hindiMode) "कंपन" else "Vibration",
                value = vibLabel,
                color = vibColor,
                modifier = Modifier.weight(1f)
            )
            AtAGlanceMetric(
                label = if (hindiMode) "आवाज़" else "Sound",
                value = soundLabel,
                color = soundColor,
                modifier = Modifier.weight(1f)
            )
            AtAGlanceMetric(
                label = if (hindiMode) "संतुलन" else "Stability",
                value = stabilityLabel,
                color = stabilityColor,
                modifier = Modifier.weight(1f)
            )
        }

        // Plain-Language Summary & Cause
        StripeCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (hindiMode) "जांच का सारांश" else "What we found",
                    color = StripeInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight(600)
                )
                HorizontalDivider(thickness = 1.dp, color = StripeHairline)
                Text(
                    text = if (hindiMode) report.summaryHi else report.summaryEn,
                    color = StripeInk,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight(400)
                )
                Text(
                    text = if (hindiMode) report.rootCauseHi else report.rootCauseEn,
                    color = StripeInkSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }

        // Adaptive Card: No Repair Needed (Healthy >= 80) OR Estimated Repair Cost (< 80)
        if (diag.healthScore >= 80) {
            StripeCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 12.dp,
                borderColor = EmeraldHealthy.copy(alpha = 0.35f)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldHealthy,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (hindiMode) "रिपेयर की जरूरत नहीं" else "No repair needed",
                            color = EmeraldHealthy,
                            fontSize = 15.sp,
                            fontWeight = FontWeight(600)
                        )
                        Text(
                            text = if (hindiMode) {
                                "आपकी मशीन सामान्य रूप से काम कर रही है।"
                            } else {
                                "Your ${verdict.category.displayName.lowercase()} is in great shape."
                            },
                            color = StripeInkSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            val fc = report.fairCostInr
            StripeCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 12.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (hindiMode) "अनुमानित रिपेयर खर्च (₹)" else "Estimated repair cost (₹)",
                        color = AmberWarn,
                        fontSize = 13.sp,
                        fontWeight = FontWeight(600)
                    )
                    Text(
                        text = "₹${fc.partsMin + fc.laborMin} – ₹${fc.partsMax + fc.laborMax}",
                        color = StripeInk,
                        fontSize = 24.sp,
                        fontWeight = FontWeight(600),
                        letterSpacing = (-0.4).sp,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = "Parts: ₹${fc.partsMin}–₹${fc.partsMax}  ·  Labor: ₹${fc.laborMin}–₹${fc.laborMax}",
                        color = StripeInkMuted,
                        fontSize = 13.sp,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(fc.fairTotalNote, color = StripeInkSecondary, fontSize = 13.sp)
                }
            }
        }

        // Actionable Next Steps
        StripeCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (hindiMode) "आगे क्या करें" else "Recommended next steps",
                    color = StripeInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight(600)
                )
                HorizontalDivider(thickness = 1.dp, color = StripeHairline)
                val steps = if (hindiMode) report.diyChecksHi else report.diyChecksEn
                steps.forEachIndexed { idx, step ->
                    Text(
                        "${idx + 1}. $step",
                        color = StripeInkSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
                if (diag.healthScore < 80) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (hindiMode) "मैकेनिक से कहें: ${report.technicianBriefHi}" else "What to tell the technician: ${report.technicianBriefEn}",
                        color = AmberWarn,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight(500)
                    )
                }
            }
        }

        // Collapsible Technical Details (For Engineers & Judges)
        StripeCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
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
                        text = "Technical details (spectrum & physics)",
                        color = StripeInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight(600)
                    )
                    Icon(
                        imageVector = if (showTechDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = "Toggle Technical Details",
                        tint = StripeInkMuted
                    )
                }
                AnimatedVisibility(visible = showTechDetails) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HorizontalDivider(thickness = 1.dp, color = StripeHairline)
                        Text(
                            text = "Estimated speed: ${diag.evidence.measuredRpm.toInt()} RPM  ·  Confidence: ${(diag.confidence * 100).toInt()}%",
                            color = StripeBlurple,
                            fontSize = 13.sp,
                            fontWeight = FontWeight(500),
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        OverlaidSpectrumCanvas(
                            currentSpectrumDb = diag.currentImuSpectrumDb,
                            baselineSpectrumDb = diag.baselineImuSpectrumDb
                        )
                        diag.evidence.evidenceBullets.forEach { bullet ->
                            Text("· $bullet", color = StripeInkSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Export PDF & Share Card
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StripePrimaryButton(
                onClick = {
                    val uri = MechanicReportExporter.exportPdfCertificate(
                        context, verdict.applianceName, verdict.category, diag, report
                    )
                    MechanicReportExporter.launchShareIntent(context, uri, "application/pdf", "Share PDF Certificate")
                },
                modifier = Modifier.weight(1f),
                height = 46.dp
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = StripeOnPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export PDF", color = StripeOnPrimary, fontWeight = FontWeight(500), fontSize = 14.sp)
            }
            StripeSecondaryButton(
                onClick = {
                    val uri = MechanicReportExporter.exportShareCardPng(
                        context, verdict.applianceName, verdict.category, diag, report
                    )
                    MechanicReportExporter.launchShareIntent(context, uri, "image/png", "Share Diagnostic Card")
                },
                modifier = Modifier.weight(1f),
                height = 46.dp
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = StripeInk, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share Card", color = StripeInk, fontWeight = FontWeight(500), fontSize = 14.sp)
            }
        }

        TextButton(
            onClick = {
                haptic(false)
                onScanAgain()
            },
            modifier = Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(50)
        ) {
            Text("Scan again", color = StripeBlurple, fontWeight = FontWeight(500), fontSize = 14.sp)
        }
    }
}

@Composable
private fun AtAGlanceMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(StripeSurface, shape)
            .border(1.dp, StripeHairline, shape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, color = StripeInkMuted, fontSize = 11.sp, fontWeight = FontWeight(500))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(value, color = StripeInk, fontSize = 13.sp, fontWeight = FontWeight(600))
        }
    }
}
