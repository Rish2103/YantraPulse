package com.yantrapulse.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yantrapulse.data.ApplianceEntity
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.reasoning.HybridReasoningEngine
import com.yantrapulse.sensors.DemoSamplePreset
import com.yantrapulse.sensors.ScanMode
import com.yantrapulse.ui.components.BreathingPulseDot
import com.yantrapulse.ui.components.MetallicCard
import com.yantrapulse.ui.components.YantraLogoMark
import com.yantrapulse.ui.components.categoryAccent
import com.yantrapulse.ui.components.categoryIcon
import com.yantrapulse.ui.components.rememberHapticAction
import com.yantrapulse.ui.components.tactileClick
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.BorderSubtle
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.CyanTrace
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.IndigoAccent
import com.yantrapulse.ui.theme.MetallicBorderBrush
import com.yantrapulse.ui.theme.ObsidianBg
import com.yantrapulse.ui.theme.PanelSurface
import com.yantrapulse.ui.theme.PanelSurfaceElevated
import com.yantrapulse.ui.theme.PrimaryActionGradient
import com.yantrapulse.ui.theme.TextSecondary

@Composable
fun MachineDockScreen(
    selectedCategory: MachineCategory,
    appliances: List<ApplianceEntity>,
    activePreset: DemoSamplePreset,
    demoModeEnabled: Boolean,
    apiKey: String,
    selectedModel: String,
    aiTestStatus: String?,
    onSelectCategory: (MachineCategory) -> Unit,
    onSelectApplianceAndScan: (ApplianceEntity, ScanMode) -> Unit,
    onQuickScan: (ScanMode) -> Unit,
    onSelectPreset: (DemoSamplePreset) -> Unit,
    onOpenHistory: () -> Unit,
    onSaveSettings: (String, String, Boolean) -> Unit,
    onTestAiConnection: () -> Unit,
    onClearAiTestStatus: () -> Unit,
    onAddAppliance: (String, MachineCategory, Float?) -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    val haptic = rememberHapticAction()
    val accent = categoryAccent(selectedCategory)

    // Subtle entrance fade-up
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val contentAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(420),
        label = "homeFade"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Subtle CRED-style ambient spotlight glow at top
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.14f),
                            IndigoAccent.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(320f, 80f),
                        radius = 780f
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = contentAlpha },
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Editorial Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    ) {
                        YantraLogoMark(modifier = Modifier.size(44.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                                        append("Yantra")
                                    }
                                    withStyle(SpanStyle(color = CyanTrace, fontWeight = FontWeight.SemiBold)) {
                                        append("Pulse")
                                    }
                                },
                                fontSize = 23.sp,
                                letterSpacing = (-0.5).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                BreathingPulseDot(color = EmeraldHealthy, size = 6.dp)
                                Text(
                                    text = "MACHINE HEALTH STUDIO",
                                    color = TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.4.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(PanelSurfaceElevated)
                                .border(1.dp, MetallicBorderBrush, CircleShape)
                                .tactileClick { onOpenHistory() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = "History",
                                tint = CyanTrace,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(PanelSurfaceElevated)
                                .border(1.dp, MetallicBorderBrush, CircleShape)
                                .tactileClick { showSettings = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Hero Command Deck Card (CRED-style dark metallic card with dynamic category aurora)
            item {
                val animatedAccent by animateColorAsState(
                    targetValue = accent,
                    animationSpec = tween(350),
                    label = "heroAccent"
                )
                MetallicCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 26.dp,
                    backgroundBrush = Brush.linearGradient(
                        colors = listOf(
                            animatedAccent.copy(alpha = 0.16f),
                            IndigoAccent.copy(alpha = 0.12f),
                            Color(0xFF0E1119)
                        )
                    ),
                    borderBrush = Brush.linearGradient(
                        colors = listOf(
                            animatedAccent.copy(alpha = 0.55f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(animatedAccent.copy(alpha = 0.18f))
                                        .border(1.dp, animatedAccent.copy(alpha = 0.45f), RoundedCornerShape(11.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(selectedCategory),
                                        contentDescription = null,
                                        tint = animatedAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "QUICK SCAN",
                                        color = animatedAccent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.4.sp
                                    )
                                    Text(
                                        text = selectedCategory.displayName,
                                        color = Color.White,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "8s CHECK",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }

                        Text(
                            text = selectedCategory.placementHintEn,
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Primary Gradient Neo-Pop CTA
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(PrimaryActionGradient)
                                    .tactileClick(strongHaptic = true) { onQuickScan(ScanMode.DIAGNOSE) },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = ObsidianBg,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Check Health",
                                        color = ObsidianBg,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            // Secondary Glass CTA
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(EmeraldHealthy.copy(alpha = 0.10f))
                                    .border(1.dp, EmeraldHealthy.copy(alpha = 0.55f), RoundedCornerShape(50))
                                    .tactileClick { onQuickScan(ScanMode.SAVE_BASELINE) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Save Reference",
                                    color = EmeraldHealthy,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Visual Machine Selector Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "CHOOSE APPLIANCE",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MachineCategory.entries.forEach { cat ->
                            val selected = cat == selectedCategory
                            val catColor = categoryAccent(cat)
                            val tileScale by animateFloatAsState(
                                targetValue = if (selected) 1.02f else 1f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "tileScale"
                            )
                            val borderCol by animateColorAsState(
                                targetValue = if (selected) catColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f),
                                animationSpec = tween(250),
                                label = "tileBorder"
                            )

                            Box(
                                modifier = Modifier
                                    .width(102.dp)
                                    .graphicsLayer {
                                        scaleX = tileScale
                                        scaleY = tileScale
                                    }
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (selected) {
                                            Brush.verticalGradient(
                                                listOf(catColor.copy(alpha = 0.22f), PanelSurface)
                                            )
                                        } else {
                                            Brush.verticalGradient(
                                                listOf(PanelSurfaceElevated, PanelSurface)
                                            )
                                        }
                                    )
                                    .border(1.dp, borderCol, RoundedCornerShape(18.dp))
                                    .tactileClick { onSelectCategory(cat) }
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(catColor.copy(alpha = if (selected) 0.24f else 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = categoryIcon(cat),
                                            contentDescription = cat.displayName,
                                            tint = if (selected) catColor else Color.White.copy(alpha = 0.78f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = cat.displayName,
                                        color = if (selected) Color.White else TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional Demo Mode Replay Presets (only visible when enabled in Settings)
            if (demoModeEnabled) {
                item {
                    MetallicCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        borderBrush = Brush.linearGradient(
                            listOf(AmberWarn.copy(alpha = 0.5f), Color.White.copy(alpha = 0.05f))
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "DEMO MODE (REPLAY SAMPLES)",
                                color = AmberWarn,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.3.sp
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
                                        onClick = {
                                            haptic(false)
                                            onSelectPreset(preset)
                                        },
                                        label = { Text(preset.shortTag, fontSize = 11.sp, maxLines = 1) },
                                        shape = RoundedCornerShape(50)
                                    )
                                }
                            }
                            Text(
                                text = if (activePreset == DemoSamplePreset.LIVE_HARDWARE) {
                                    "Using live phone sensors"
                                } else {
                                    "Demo replay: ${activePreset.label}"
                                },
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // Saved Appliances Section Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MY APPLIANCES",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CyanTrace.copy(alpha = 0.14f))
                            .border(1.dp, CyanTrace.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .tactileClick { showAddDialog = true }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = CyanTrace, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Add Machine",
                                color = CyanTrace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // CRED-Style Appliance Asset Stack
            itemsIndexed(appliances, key = { _, item -> item.id }) { _, app ->
                ApplianceCard(
                    appliance = app,
                    onDiagnose = { onSelectApplianceAndScan(app, ScanMode.DIAGNOSE) },
                    onBaseline = { onSelectApplianceAndScan(app, ScanMode.SAVE_BASELINE) }
                )
            }
        }
    }

    if (showAddDialog) {
        var nameDraft by remember { mutableStateOf("") }
        var rpmDraft by remember { mutableStateOf("") }
        var catDraft by remember { mutableStateOf(selectedCategory) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = PanelSurfaceElevated,
            title = { Text("Add Appliance", color = Color.White, fontWeight = FontWeight.Bold) },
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
                                onClick = {
                                    haptic(false)
                                    catDraft = c
                                },
                                label = { Text(c.displayName, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    haptic(true)
                    onAddAppliance(nameDraft, catDraft, rpmDraft.toFloatOrNull())
                    showAddDialog = false
                }) { Text("Save", color = EmeraldHealthy, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    haptic(false)
                    showAddDialog = false
                }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showSettings) {
        var keyDraft by remember { mutableStateOf(apiKey) }
        var modelDraft by remember { mutableStateOf(selectedModel) }
        var demoDraft by remember { mutableStateOf(demoModeEnabled) }
        AlertDialog(
            onDismissRequest = {
                onClearAiTestStatus()
                showSettings = false
            },
            containerColor = PanelSurfaceElevated,
            title = { Text("Settings", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "AI Model (OpenRouter / Reskill)",
                        color = CyanTrace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        HybridReasoningEngine.AVAILABLE_MODELS.forEach { (id, label) ->
                            FilterChip(
                                selected = modelDraft == id,
                                onClick = {
                                    haptic(false)
                                    modelDraft = id
                                },
                                label = { Text(label, fontSize = 11.sp) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("OpenRouter / Gemini Key") },
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptic(false)
                                onSaveSettings(keyDraft, modelDraft, demoDraft)
                                onTestAiConnection()
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("Test AI Connection", color = CyanTrace, fontSize = 11.sp)
                        }
                        aiTestStatus?.let { st ->
                            Text(
                                text = st,
                                color = if (st.startsWith("Connected")) EmeraldHealthy else AmberWarn,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Demo Mode (Replay Samples)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("Show simulated fault presets on Home", color = TextSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = demoDraft,
                            onCheckedChange = {
                                haptic(false)
                                demoDraft = it
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    haptic(true)
                    onSaveSettings(keyDraft, modelDraft, demoDraft)
                    onClearAiTestStatus()
                    showSettings = false
                }) { Text("Save", color = CyanTrace, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    haptic(false)
                    onClearAiTestStatus()
                    showSettings = false
                }) { Text("Cancel", color = TextSecondary) }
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
    val cat = runCatching { MachineCategory.valueOf(appliance.categoryName) }
        .getOrDefault(MachineCategory.FAN)
    val scoreColor = when {
        score == null -> TextSecondary
        score >= 80 -> EmeraldHealthy
        score >= 60 -> AmberWarn
        else -> CrimsonAlert
    }
    val accentBarColor = if (score != null) scoreColor else categoryAccent(cat)
    val animatedScore by animateIntAsState(
        targetValue = score ?: 0,
        animationSpec = tween(700),
        label = "cardScore"
    )

    MetallicCard(
        modifier = Modifier
            .fillMaxWidth()
            .tactileClick { onDiagnose() },
        cornerRadius = 22.dp,
        backgroundBrush = Brush.linearGradient(
            listOf(
                accentBarColor.copy(alpha = 0.08f),
                Color(0xFF141824),
                Color(0xFF0E1119)
            )
        ),
        borderBrush = Brush.linearGradient(
            listOf(
                accentBarColor.copy(alpha = if (score != null) 0.40f else 0.22f),
                Color.White.copy(alpha = 0.05f)
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left vertical accent pill
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accentBarColor.copy(alpha = 0.85f))
            )
            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = categoryIcon(cat),
                        contentDescription = null,
                        tint = categoryAccent(cat),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        appliance.name,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (appliance.hasBaseline) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Default.Verified,
                            contentDescription = "Reference Saved",
                            tint = EmeraldHealthy,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = buildString {
                        append(cat.displayName)
                        appliance.ratedRpm?.let { append(" • ${it.toInt()} RPM") }
                        if (appliance.hasBaseline) append(" • Reference Ready")
                    },
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CyanTrace.copy(alpha = 0.16f))
                            .border(1.dp, CyanTrace.copy(alpha = 0.35f), RoundedCornerShape(50))
                            .tactileClick(strongHaptic = true) { onDiagnose() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Scan Now",
                            color = CyanTrace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(EmeraldHealthy.copy(alpha = 0.12f))
                            .border(1.dp, EmeraldHealthy.copy(alpha = 0.30f), RoundedCornerShape(50))
                            .tactileClick { onBaseline() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (appliance.hasBaseline) "Re-Calibrate" else "Save Reference",
                            color = EmeraldHealthy,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            // Animated Radial Score Ring
            Box(
                modifier = Modifier.size(58.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { if (score != null) animatedScore / 100f else 0f },
                    color = scoreColor,
                    trackColor = BorderSubtle,
                    strokeWidth = 4.dp,
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    text = if (score != null) "$animatedScore" else "--",
                    color = scoreColor,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
