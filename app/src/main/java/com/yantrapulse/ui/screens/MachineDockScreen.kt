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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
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
import com.yantrapulse.ui.components.StripeCard
import com.yantrapulse.ui.components.StripePrimaryButton
import com.yantrapulse.ui.components.StripeSecondaryButton
import com.yantrapulse.ui.components.StripeStatusPill
import com.yantrapulse.ui.components.YantraLogoMark
import com.yantrapulse.ui.components.categoryAccent
import com.yantrapulse.ui.components.categoryIcon
import com.yantrapulse.ui.components.rememberHapticAction
import com.yantrapulse.ui.components.tactileClick
import com.yantrapulse.ui.theme.AmberSoft
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.StripeBlurple
import com.yantrapulse.ui.theme.StripeBlurpleBorder
import com.yantrapulse.ui.theme.StripeBlurpleSoft
import com.yantrapulse.ui.theme.StripeCanvas
import com.yantrapulse.ui.theme.StripeDisplayStyle
import com.yantrapulse.ui.theme.StripeHairline
import com.yantrapulse.ui.theme.StripeHairlineStrong
import com.yantrapulse.ui.theme.StripeInk
import com.yantrapulse.ui.theme.StripeInkMuted
import com.yantrapulse.ui.theme.StripeInkSecondary
import com.yantrapulse.ui.theme.StripeOnPrimary
import com.yantrapulse.ui.theme.StripeSurface
import com.yantrapulse.ui.theme.StripeSurfaceSubdued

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

    // Subtle single entrance settle
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val contentAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(260),
        label = "homeFade"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StripeCanvas)
            .graphicsLayer { alpha = contentAlpha },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Quiet Stripe-style Top Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                ) {
                    YantraLogoMark(modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = StripeInk, fontWeight = FontWeight(600))) {
                                append("Yantra")
                            }
                            withStyle(SpanStyle(color = StripeBlurple, fontWeight = FontWeight(600))) {
                                append("Pulse")
                            }
                        },
                        fontSize = 20.sp,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StripeSurface)
                            .border(1.dp, StripeHairline, RoundedCornerShape(8.dp))
                            .tactileClick { onOpenHistory() }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = "History",
                                tint = StripeInkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "History",
                                color = StripeInk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight(500)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StripeSurface)
                            .border(1.dp, StripeHairline, RoundedCornerShape(8.dp))
                            .tactileClick { showSettings = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = StripeInkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Hero Diagnostic Card (one clear focal point, crisp 1dp hairline border)
        item {
            val accent = categoryAccent(selectedCategory)
            val animatedAccent by animateColorAsState(
                targetValue = accent,
                animationSpec = tween(220),
                label = "heroAccent"
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Machine diagnostics",
                    style = StripeDisplayStyle
                )

                StripeCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp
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
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(StripeSurfaceSubdued)
                                        .border(1.dp, StripeHairline, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(selectedCategory),
                                        contentDescription = null,
                                        tint = animatedAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = selectedCategory.displayName,
                                        color = StripeInk,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight(600),
                                        letterSpacing = (-0.15).sp
                                    )
                                    Text(
                                        text = "8s acoustic + IMU capture",
                                        color = StripeInkMuted,
                                        fontSize = 12.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = StripeHairline)

                        Text(
                            text = selectedCategory.placementHintEn,
                            color = StripeInkSecondary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight(400)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StripeSecondaryButton(
                                onClick = { onQuickScan(ScanMode.SAVE_BASELINE) },
                                modifier = Modifier.weight(1f),
                                height = 44.dp
                            ) {
                                Text(
                                    text = "Save reference",
                                    color = StripeInk,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight(500),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            StripePrimaryButton(
                                onClick = { onQuickScan(ScanMode.DIAGNOSE) },
                                modifier = Modifier.weight(1f),
                                height = 44.dp
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = StripeOnPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Check health",
                                    color = StripeOnPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight(500),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Appliance Category Selector Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Select appliance type",
                    color = StripeInkSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight(500)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MachineCategory.entries.forEach { cat ->
                        val selected = cat == selectedCategory
                        val tileBg by animateColorAsState(
                            targetValue = if (selected) StripeBlurpleSoft else StripeSurface,
                            animationSpec = tween(160),
                            label = "tileBg"
                        )
                        val tileBorder by animateColorAsState(
                            targetValue = if (selected) StripeBlurpleBorder else StripeHairline,
                            animationSpec = tween(160),
                            label = "tileBorder"
                        )
                        val shape = RoundedCornerShape(10.dp)

                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .clip(shape)
                                .background(tileBg, shape)
                                .border(1.dp, tileBorder, shape)
                                .tactileClick { onSelectCategory(cat) }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) StripeSurface else StripeSurfaceSubdued),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(cat),
                                        contentDescription = cat.displayName,
                                        tint = if (selected) StripeBlurple else StripeInkMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = cat.displayName,
                                    color = if (selected) StripeInk else StripeInkSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight(600) else FontWeight(400),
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
                StripeCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 12.dp,
                    borderColor = AmberWarn.copy(alpha = 0.4f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StripeStatusPill(
                            text = "Demo replay samples",
                            textColor = AmberWarn,
                            backgroundColor = AmberSoft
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
                                    shape = RoundedCornerShape(6.dp)
                                )
                            }
                        }
                        Text(
                            text = if (activePreset == DemoSamplePreset.LIVE_HARDWARE) {
                                "Using live phone sensors"
                            } else {
                                "Demo replay: ${activePreset.label}"
                            },
                            color = StripeInkMuted,
                            fontSize = 12.sp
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
                    text = "Saved machines",
                    color = StripeInk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight(600),
                    letterSpacing = (-0.15).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .tactileClick { showAddDialog = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            tint = StripeBlurple,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Add machine",
                            color = StripeBlurple,
                            fontSize = 13.sp,
                            fontWeight = FontWeight(500),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Appliance Cards
        itemsIndexed(appliances, key = { _, item -> item.id }) { _, app ->
            ApplianceCard(
                appliance = app,
                onDiagnose = { onSelectApplianceAndScan(app, ScanMode.DIAGNOSE) },
                onBaseline = { onSelectApplianceAndScan(app, ScanMode.SAVE_BASELINE) }
            )
        }

        // Quiet product footer
        item {
            Text(
                text = "Offline DSP + LiteRT fault analysis  ·  On-device sensor telemetry",
                color = StripeInkMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )
        }
    }

    if (showAddDialog) {
        var nameDraft by remember { mutableStateOf("") }
        var rpmDraft by remember { mutableStateOf("") }
        var catDraft by remember { mutableStateOf(selectedCategory) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = StripeSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    "Add machine",
                    color = StripeInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight(600)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                label = { Text(c.displayName, fontSize = 11.sp) },
                                shape = RoundedCornerShape(6.dp)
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
                }) { Text("Save", color = StripeBlurple, fontWeight = FontWeight(600)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    haptic(false)
                    showAddDialog = false
                }) { Text("Cancel", color = StripeInkSecondary) }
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
            containerColor = StripeSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    "Settings",
                    color = StripeInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight(600)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "AI model (OpenRouter / Reskill)",
                        color = StripeInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight(600)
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
                                shape = RoundedCornerShape(6.dp)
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
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Test AI connection", color = StripeBlurple, fontSize = 12.sp, fontWeight = FontWeight(500))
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
                            Text("Demo mode (Replay samples)", color = StripeInk, fontSize = 14.sp, fontWeight = FontWeight(500))
                            Text("Show simulated fault presets on Home", color = StripeInkMuted, fontSize = 12.sp)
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
                }) { Text("Save", color = StripeBlurple, fontWeight = FontWeight(600)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    haptic(false)
                    onClearAiTestStatus()
                    showSettings = false
                }) { Text("Cancel", color = StripeInkSecondary) }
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
        score == null -> StripeInkMuted
        score >= 80 -> EmeraldHealthy
        score >= 60 -> AmberWarn
        else -> CrimsonAlert
    }
    val animatedScore by animateIntAsState(
        targetValue = score ?: 0,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "cardScore"
    )

    StripeCard(
        modifier = Modifier
            .fillMaxWidth()
            .tactileClick { onDiagnose() },
        cornerRadius = 12.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(StripeSurfaceSubdued),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIcon(cat),
                            contentDescription = null,
                            tint = StripeInkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        appliance.name,
                        color = StripeInk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight(500),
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
                        appliance.ratedRpm?.let { append("  ·  ${it.toInt()} RPM") }
                        if (appliance.hasBaseline) append("  ·  Reference ready")
                    },
                    color = StripeInkMuted,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(50))
                            .background(StripeBlurple)
                            .tactileClick(strongHaptic = true) { onDiagnose() }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Scan",
                            color = StripeOnPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight(500),
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(50))
                            .background(StripeSurface)
                            .border(1.dp, StripeHairlineStrong, RoundedCornerShape(50))
                            .tactileClick { onBaseline() }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (appliance.hasBaseline) "Re-calibrate" else "Save reference",
                            color = StripeInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight(500),
                            maxLines = 1
                        )
                    }
                }
            }

            // Tabular Health Score Ring
            Box(
                modifier = Modifier.size(54.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { if (score != null) animatedScore / 100f else 0f },
                    color = scoreColor,
                    trackColor = StripeSurfaceSubdued,
                    strokeWidth = 4.dp,
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    text = if (score != null) "$animatedScore" else "--",
                    color = scoreColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight(600),
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}
