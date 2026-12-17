package com.yantrapulse

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.yantrapulse.sensors.DemoSamplePreset
import com.yantrapulse.ui.YantraViewModel
import com.yantrapulse.ui.screens.HistoryDriftScreen
import com.yantrapulse.ui.screens.LiveScanScreen
import com.yantrapulse.ui.screens.MachineDockScreen
import com.yantrapulse.ui.screens.VerdictReportScreen
import com.yantrapulse.ui.theme.StripeCanvas
import com.yantrapulse.ui.theme.YantraPulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            YantraPulseTheme {
                val vm: YantraViewModel = viewModel()
                val navController = rememberNavController()

                val selectedCategory by vm.selectedCategory.collectAsState()
                val selectedAppliance by vm.selectedAppliance.collectAsState()
                val appliances by vm.appliances.collectAsState()
                val recentScans by vm.recentScans.collectAsState()
                val scanMode by vm.scanMode.collectAsState()
                val samplePreset by vm.samplePreset.collectAsState()
                val scanState by vm.liveScanState.collectAsState()
                val visionTelemetry by vm.visionTelemetry.collectAsState()
                val activeVerdict by vm.activeVerdict.collectAsState()
                val apiKey by vm.customApiKey.collectAsState()
                val selectedModel by vm.selectedModel.collectAsState()
                val demoModeEnabled by vm.demoModeEnabled.collectAsState()
                val aiTestStatus by vm.aiTestStatus.collectAsState()

                var hasAudioPerm by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                    )
                }
                var hasCameraPerm by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
                            PackageManager.PERMISSION_GRANTED
                    )
                }

                val permLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { grants ->
                    hasAudioPerm = grants[Manifest.permission.RECORD_AUDIO] == true || hasAudioPerm
                    hasCameraPerm = grants[Manifest.permission.CAMERA] == true || hasCameraPerm
                }

                LaunchedEffect(Unit) {
                    if (!hasAudioPerm || !hasCameraPerm) {
                        permLauncher.launch(
                            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                        )
                    }
                }

                val reduceMotion = remember {
                    runCatching {
                        Settings.Global.getFloat(
                            contentResolver,
                            Settings.Global.ANIMATOR_DURATION_SCALE,
                            1f
                        ) == 0f
                    }.getOrDefault(false)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(StripeCanvas)
                        .safeDrawingPadding()
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = "dock",
                        enterTransition = {
                            if (reduceMotion) {
                                fadeIn(tween(180))
                            } else {
                                fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 10 }
                            }
                        },
                        exitTransition = {
                            if (reduceMotion) {
                                fadeOut(tween(160))
                            } else {
                                fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 10 }
                            }
                        },
                        popEnterTransition = {
                            if (reduceMotion) {
                                fadeIn(tween(180))
                            } else {
                                fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { -it / 10 }
                            }
                        },
                        popExitTransition = {
                            if (reduceMotion) {
                                fadeOut(tween(160))
                            } else {
                                fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 10 }
                            }
                        }
                    ) {
                    composable("dock") {
                        LaunchedEffect(Unit) { vm.clearActiveVerdict() }
                        MachineDockScreen(
                            selectedCategory = selectedCategory,
                            appliances = appliances,
                            activePreset = samplePreset,
                            demoModeEnabled = demoModeEnabled,
                            apiKey = apiKey,
                            selectedModel = selectedModel,
                            aiTestStatus = aiTestStatus,
                            onSelectCategory = vm::selectCategory,
                            onSelectApplianceAndScan = { appEntity, mode ->
                                vm.selectAppliance(appEntity)
                                vm.setScanMode(mode)
                                if (samplePreset == DemoSamplePreset.LIVE_HARDWARE && !hasAudioPerm) {
                                    permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA))
                                }
                                navController.navigate("scan")
                            },
                            onQuickScan = { mode ->
                                vm.setScanMode(mode)
                                if (samplePreset == DemoSamplePreset.LIVE_HARDWARE && !hasAudioPerm) {
                                    permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA))
                                }
                                navController.navigate("scan")
                            },
                            onSelectPreset = vm::setSamplePreset,
                            onOpenHistory = { navController.navigate("history") },
                            onSaveSettings = { key, model, demo ->
                                vm.setCustomApiKey(key)
                                vm.setSelectedModel(model)
                                vm.setDemoModeEnabled(demo)
                            },
                            onTestAiConnection = vm::testAiConnection,
                            onClearAiTestStatus = vm::clearAiTestStatus,
                            onAddAppliance = vm::addCustomAppliance
                        )
                    }

                    composable("scan") {
                        LiveScanScreen(
                            category = selectedCategory,
                            applianceName = selectedAppliance?.name ?: "Quick ${selectedCategory.displayName}",
                            scanMode = scanMode,
                            scanState = scanState,
                            visionTelemetry = visionTelemetry,
                            hasCameraPermission = hasCameraPerm,
                            hasAudioPermission = hasAudioPerm,
                            hasActiveVerdict = activeVerdict != null,
                            onSelectMode = vm::setScanMode,
                            onVisionUpdate = vm::updateVisionTelemetry,
                            onRequestPermissions = {
                                permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA))
                            },
                            onStartScan = vm::startScan,
                            onStopScan = vm::stopScan,
                            onBack = { navController.popBackStack() },
                            onDiagnosisReady = {
                                navController.navigate("verdict") {
                                    popUpTo("scan") { inclusive = true }
                                }
                            }
                        )
                    }

                    composable("verdict") {
                        VerdictReportScreen(
                            verdict = activeVerdict,
                            ttsSpeaker = vm.ttsSpeaker,
                            onBack = {
                                vm.clearActiveVerdict()
                                navController.popBackStack("dock", inclusive = false)
                            },
                            onScanAgain = {
                                vm.clearActiveVerdict()
                                navController.navigate("scan") {
                                    popUpTo("verdict") { inclusive = true }
                                }
                            }
                        )
                    }

                    composable("history") {
                        HistoryDriftScreen(
                            scans = recentScans,
                            onOpenScan = { scanId ->
                                vm.openSavedScan(scanId) {
                                    navController.navigate("verdict")
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
}
