package com.yantrapulse.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yantrapulse.data.ScanRecordEntity
import com.yantrapulse.ui.components.StripeCard
import com.yantrapulse.ui.components.StripeStatusPill
import com.yantrapulse.ui.components.tactileClick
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryDriftScreen(
    scans: List<ScanRecordEntity>,
    onOpenScan: (Long) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StripeCanvas)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StripeInk)
            }
            Column {
                Text("Health drift timeline", style = StripeHeadingStyle)
                Text("Longitudinal predictive maintenance log", color = StripeInkMuted, fontSize = 13.sp)
            }
        }

        // Trend Graph
        StripeCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 12.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Health score trend (0–100)", color = StripeInk, fontSize = 13.sp, fontWeight = FontWeight(600))
                    if (scans.isNotEmpty()) {
                        Text(
                            text = "${scans.size} scans",
                            color = StripeInkMuted,
                            fontSize = 12.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (scans.size < 2) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(96.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Run 2+ scans to plot degradation trend",
                            color = StripeInkMuted,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    val chronological = scans.reversed()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.height(104.dp).padding(end = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("100", color = StripeInkMuted, fontSize = 10.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                            Text("50", color = StripeInkMuted, fontSize = 10.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                            Text("0", color = StripeInkMuted, fontSize = 10.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                        }
                        Canvas(modifier = Modifier.weight(1f).height(104.dp)) {
                            for (g in 0..2) {
                                val gy = size.height * g / 2f
                                drawLine(StripeHairline, Offset(0f, gy), Offset(size.width, gy), 1f)
                            }
                            val path = Path()
                            val fillPath = Path()
                            fillPath.moveTo(0f, size.height)
                            chronological.forEachIndexed { idx, rec ->
                                val x = (idx.toFloat() / (chronological.size - 1)) * size.width
                                val y = size.height - (rec.healthScore / 100f) * (size.height * 0.88f) - size.height * 0.06f
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                            fillPath.lineTo(size.width, size.height)
                            fillPath.close()
                            drawPath(
                                fillPath,
                                Brush.verticalGradient(listOf(StripeBlurple.copy(alpha = 0.12f), Color.Transparent))
                            )
                            drawPath(path, StripeBlurple, style = Stroke(width = 2.4f, cap = StrokeCap.Round))

                            chronological.forEachIndexed { idx, rec ->
                                val x = (idx.toFloat() / (chronological.size - 1)) * size.width
                                val y = size.height - (rec.healthScore / 100f) * (size.height * 0.88f) - size.height * 0.06f
                                val ptColor = when {
                                    rec.healthScore >= 80 -> EmeraldHealthy
                                    rec.healthScore >= 60 -> AmberWarn
                                    else -> CrimsonAlert
                                }
                                drawCircle(Color.White, radius = 5f, center = Offset(x, y))
                                drawCircle(ptColor, radius = 3.5f, center = Offset(x, y))
                            }
                        }
                    }
                }
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(scans, key = { it.id }) { rec ->
                val (color, bgColor) = when {
                    rec.healthScore >= 80 -> EmeraldHealthy to EmeraldSoft
                    rec.healthScore >= 60 -> AmberWarn to AmberSoft
                    else -> CrimsonAlert to CrimsonSoft
                }
                val ts = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(rec.scannedAtMs))
                StripeCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactileClick { onOpenScan(rec.id) },
                    cornerRadius = 12.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(rec.applianceName, color = StripeInk, fontSize = 15.sp, fontWeight = FontWeight(500))
                            Text(
                                "${rec.primaryFaultName.replace("_", " ")}  ·  ${rec.measuredRpm.toInt()} RPM",
                                color = StripeInkSecondary,
                                fontSize = 12.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            Text(ts, color = StripeInkMuted, fontSize = 11.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                        }
                        StripeStatusPill(
                            text = "${rec.healthScore}/100",
                            textColor = color,
                            backgroundColor = bgColor
                        )
                    }
                }
            }
        }
    }
}
