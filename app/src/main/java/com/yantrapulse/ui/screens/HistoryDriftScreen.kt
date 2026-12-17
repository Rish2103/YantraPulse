package com.yantrapulse.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yantrapulse.data.ScanRecordEntity
import com.yantrapulse.ui.components.MetallicCard
import com.yantrapulse.ui.components.tactileClick
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.BorderSubtle
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.CyanTrace
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.ObsidianBg
import com.yantrapulse.ui.theme.PanelSurface
import com.yantrapulse.ui.theme.TextSecondary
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
            .background(ObsidianBg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column {
                Text("Health Drift Timeline", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Longitudinal predictive maintenance log", color = TextSecondary, fontSize = 12.sp)
            }
        }

        // Trend Graph
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelSurface, RoundedCornerShape(14.dp))
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .padding(14.dp)
        ) {
            Text("HEALTH SCORE TREND (0–100)", color = CyanTrace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            if (scans.size < 2) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(90.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Run 2+ scans to plot degradation trend",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            } else {
                val chronological = scans.reversed()
                Canvas(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                    val path = Path()
                    val fillPath = Path()
                    fillPath.moveTo(0f, size.height)
                    chronological.forEachIndexed { idx, rec ->
                        val x = (idx.toFloat() / (chronological.size - 1)) * size.width
                        val y = size.height - (rec.healthScore / 100f) * (size.height * 0.88f) - size.height * 0.06f
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        fillPath.lineTo(x, y)
                        val ptColor = when {
                            rec.healthScore >= 80 -> EmeraldHealthy
                            rec.healthScore >= 60 -> AmberWarn
                            else -> CrimsonAlert
                        }
                        drawCircle(ptColor, radius = 6f, center = Offset(x, y))
                    }
                    fillPath.lineTo(size.width, size.height)
                    fillPath.close()
                    drawPath(
                        fillPath,
                        Brush.verticalGradient(listOf(CyanTrace.copy(alpha = 0.25f), Color.Transparent))
                    )
                    drawPath(path, CyanTrace, style = Stroke(width = 3f, cap = StrokeCap.Round))
                }
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(scans, key = { it.id }) { rec ->
                val color = when {
                    rec.healthScore >= 80 -> EmeraldHealthy
                    rec.healthScore >= 60 -> AmberWarn
                    else -> CrimsonAlert
                }
                val ts = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(rec.scannedAtMs))
                MetallicCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactileClick { onOpenScan(rec.id) },
                    cornerRadius = 16.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(rec.applianceName, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${rec.primaryFaultName.replace("_", " ")} • ${rec.measuredRpm.toInt()} RPM",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Text(ts, color = TextSecondary, fontSize = 10.sp)
                        }
                        Text(
                            text = "${rec.healthScore}/100",
                            color = color,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
