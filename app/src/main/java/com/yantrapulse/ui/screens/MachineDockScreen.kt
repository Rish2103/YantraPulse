package com.yantrapulse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yantrapulse.data.ApplianceEntity
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.sensors.DemoSamplePreset
import com.yantrapulse.sensors.ScanMode
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.BorderSubtle
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.CyanTrace
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.ObsidianBg
import com.yantrapulse.ui.theme.PanelSurface
import com.yantrapulse.ui.theme.PanelSurfaceElevated
import com.yantrapulse.ui.theme.TextSecondary
import com.yantrapulse.ui.theme.VioletMl

@Composable
fun MachineDockScreen(
    selectedCategory: MachineCategory,
    appliances: List<ApplianceEntity>,
    activePreset: DemoSamplePreset,
    isOnlineHybrid: Boolean,
    isLiteRtLoaded: Boolean,
    apiKey: String,
    onSelectCategory: (MachineCategory) -> Unit,
    onSelectApplianceAndScan: (ApplianceEntity, ScanMode) -> Unit,
    onQuickScan: (ScanMode) -> Unit,
    onSelectPreset: (DemoSamplePreset) -> Unit,
    onOpenHistory: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onAddAppliance: (String, MachineCategory, Float?) -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = CyanTrace,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "YantraPulse",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "Physics-Guided Machine Stethoscope",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.Default.History, contentDescription = "History", tint = CyanTrace)
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "AI Settings", tint = TextSecondary)
                    }
                }
            }
        }

        // Status Pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusBadge(
                    text = if (isOnlineHybrid) "Hybrid Cloud AI" else "100% Edge Offline",
                    color = if (isOnlineHybrid) CyanTrace else EmeraldHealthy
                )
                StatusBadge(
                    text = if (isLiteRtLoaded) "LiteRT Active" else "Physics Fallback",
                    color = if (isLiteRtLoaded) VioletMl else AmberWarn
                )
            }
        }

        // Hero Quick Stethoscope Scan Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0E293B), Color(0xFF101D2C))
                        )
                    )
                    .border(1.dp, CyanTrace.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "SELECTED TARGET: ${selectedCategory.displayName.uppercase()}",
                        color = CyanTrace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = selectedCategory.placementHintEn,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onQuickScan(ScanMode.DIAGNOSE) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanTrace, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Quick Scan", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onQuickScan(ScanMode.SAVE_BASELINE) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Baseline", color = EmeraldHealthy, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 6 Rotating Machine Category Pills
        item {
            Text(
                text = "ROTATING MACHINE SCOPE",
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MachineCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanTrace.copy(alpha = 0.22f),
                            selectedLabelColor = CyanTrace
                        )
                    )
                }
            }
        }

        // Signal Input Mode (Live Hardware vs Recorded Sample Replay for Emulator/Demo)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelSurface, RoundedCornerShape(14.dp))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "SIGNAL INPUT SOURCE",
                    color = AmberWarn,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DemoSamplePreset.entries.forEach { preset ->
                        val selected = preset == activePreset
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectPreset(preset) },
                            label = { Text(preset.shortTag, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberWarn.copy(alpha = 0.22f),
                                selectedLabelColor = AmberWarn
                            )
                        )
                    }
                }
                Text(
                    text = if (activePreset == DemoSamplePreset.LIVE_HARDWARE) {
                        "Using real smartphone Accelerometer, Gyroscope & 48kHz Mic"
                    } else {
                        "Replaying physics-calibrated waveform (${activePreset.label}) through live DSP & LiteRT"
                    },
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        // Saved Appliances Dock
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MY APPLIANCES (MODE A BASELINES)",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = CyanTrace, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Machine", color = CyanTrace, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        items(appliances, key = { it.id }) { app ->
            ApplianceCard(
                appliance = app,
                onDiagnose = { onSelectApplianceAndScan(app, ScanMode.DIAGNOSE) },
                onBaseline = { onSelectApplianceAndScan(app, ScanMode.SAVE_BASELINE) }
            )
        }
    }

    if (showAddDialog) {
        var nameDraft by remember { mutableStateOf("") }
        var rpmDraft by remember { mutableStateOf("") }
        var catDraft by remember { mutableStateOf(selectedCategory) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = PanelSurfaceElevated,
            title = { Text("Add Rotating Machine", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Name (e.g. Bedroom Ceiling Fan)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = rpmDraft,
                        onValueChange = { rpmDraft = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Rated RPM (Optional, e.g. 1400)") },
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MachineCategory.entries.forEach { c ->
                            FilterChip(
                                selected = catDraft == c,
                                onClick = { catDraft = c },
                                label = { Text(c.displayName, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddAppliance(nameDraft, catDraft, rpmDraft.toFloatOrNull())
                    showAddDialog = false
                }) { Text("Save", color = EmeraldHealthy) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showSettings) {
        var keyDraft by remember { mutableStateOf(apiKey) }
        AlertDialog(
            onDismissRequest = { showSettings = false },
            containerColor = PanelSurfaceElevated,
            title = { Text("Hybrid AI Configuration", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Optional Gemini API Key for cloud diagnostic explanations (falls back automatically to 100% offline engine in <5ms).",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("Gemini API Key (Optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveApiKey(keyDraft)
                    showSettings = false
                }) { Text("Save", color = CyanTrace) }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun ApplianceCard(
    appliance: ApplianceEntity,
    onDiagnose: () -> Unit,
    onBaseline: () -> Unit
) {
    val score = appliance.lastHealthScore
    val scoreColor = when {
        score == null -> TextSecondary
        score >= 80 -> EmeraldHealthy
        score >= 60 -> AmberWarn
        else -> CrimsonAlert
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PanelSurface, RoundedCornerShape(14.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .clickable { onDiagnose() }
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(appliance.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (appliance.hasBaseline) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Default.Verified,
                        contentDescription = "Baseline Ready",
                        tint = EmeraldHealthy,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = buildString {
                    append(appliance.categoryName.replace("_", " "))
                    appliance.ratedRpm?.let { append(" • Rated ${it.toInt()} RPM") }
                    if (appliance.hasBaseline) append(" • Baseline Saved")
                },
                color = TextSecondary,
                fontSize = 11.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Scan Now",
                    color = CyanTrace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onDiagnose() }
                )
                Text("•", color = TextSecondary, fontSize = 12.sp)
                Text(
                    text = if (appliance.hasBaseline) "Re-Calibrate Baseline" else "Record 10s Baseline",
                    color = EmeraldHealthy,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable { onBaseline() }
                )
            }
        }

        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(scoreColor.copy(alpha = 0.14f))
                .border(1.5.dp, scoreColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = score?.toString() ?: "--",
                color = scoreColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun StatusBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(99.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text = text, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}
