package com.hussain.carmind.ui.screens.settings

import com.hussain.carmind.data.preferences.AutoLaunchTarget
import com.hussain.carmind.data.preferences.CarDisplayScale
import com.hussain.carmind.data.preferences.HomeCardsStyle
import com.hussain.carmind.data.preferences.NavigationLayoutMode
import com.hussain.carmind.data.preferences.ShiftLightActivationMode
import com.hussain.carmind.data.preferences.ShiftLightDisplayStyle
import com.hussain.carmind.data.preferences.ShiftLightFlashColor
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.ui.common.ConditionalAlertRulesPanel
import com.hussain.carmind.ui.common.FloatingHudSettingsDialog
import com.hussain.carmind.ui.common.OverlayPermissionExplanationDialog
import com.hussain.carmind.data.dashboard.ThemeStylePackage
import com.hussain.carmind.ui.screens.dashboard.GlobalStyleApplyDialog
import com.hussain.carmind.ui.screens.dashboard.ThemeStyleShareDialog
import com.hussain.carmind.ui.common.ThemeStudioDialog
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.CarThemeCategory
import com.hussain.carmind.ui.theme.CarThemePresets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hussain.carmind.data.obd.ObdPermissions
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.MafCalculationMode
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.data.update.ApkInstallLaunchResult
import com.hussain.carmind.data.update.InAppUpdateInstaller
import com.hussain.carmind.data.update.OtaUpdateState
import com.hussain.carmind.domain.ai.GeminiModelOption
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarHealthPassportExporter
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.common.WiFiTransferDialog
import com.hussain.carmind.ui.screens.dashboard.HelpInfoButton
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.round

/**
 * Settings screen organized into 10 logical collapsible sections (all collapsed by default)
 * inside a single unified LazyColumn below a fixed SubScreenTopBar:
 * 1. الاتصال والأداء (Auto-reconnect & polling interval incl. 50ms / 100ms Turbo)
 * 2. التشغيل التلقائي والرحلات والتنبيه الصوتي
 * 3. السيارة والوقود
 * 4. المعايرة المتقدمة (MAF methods, VE%, Calibration Factor)
 * 5. الذكاء الاصطناعي (Gemini API Key, model filtering & dual connection test)
 * 6. النافذة العائمة وفلاش تبديل النمرة
 * 7. التنبيهات الذكية المركّبة
 * 8. المظهر والعوالم اللونية
 * 9. النسخ الاحتياطي والتحديثات (Wi-Fi, JSON, PDF, In-App OTA Updater)
 * 10. أدوات التطوير والمحاكاة (Mock mode toggle, seed/clear simulated trips)
 */
@Composable
fun SettingsScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    onBuildBackupJson: () -> String = { "{}" },
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val activeVehicleName = uiState.activeVehicle.name.ifBlank { prefs.vehicleName }
    val settingsContext = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasOverlayPermission = ObdPermissions.hasOverlayPermission(settingsContext)
    var showFloatingHudSettings by rememberSaveable { mutableStateOf(false) }
    var showOverlayPermissionDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDangerOnlyEnableAfterPerm by rememberSaveable { mutableStateOf(false) }
    var showWifiTransferDialog by rememberSaveable { mutableStateOf(false) }
    var showThemeStudioDialog by rememberSaveable { mutableStateOf(false) }
    var showGlobalStyleApplyDialog by rememberSaveable { mutableStateOf(false) }
    var showThemeShareDialog by rememberSaveable { mutableStateOf(false) }
    var pendingInstallApkPath by rememberSaveable { mutableStateOf<String?>(null) }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val apkPath = pendingInstallApkPath
        pendingInstallApkPath = null
        if (!apkPath.isNullOrBlank()) {
            if (InAppUpdateInstaller.canRequestPackageInstalls(settingsContext)) {
                when (val result = InAppUpdateInstaller.launchApkInstall(settingsContext, apkPath)) {
                    ApkInstallLaunchResult.LaunchedInstaller -> {
                        onAction(CarMindAction.ShowNotice("تم فتح مثبّت التحديث."))
                    }
                    is ApkInstallLaunchResult.NeedsInstallPermission -> {
                        onAction(CarMindAction.ShowNotice("فعّل إذن تثبيت التطبيقات غير المعروفة ثم اضغط تثبيت مجدداً."))
                    }
                    is ApkInstallLaunchResult.Failed -> {
                        onAction(CarMindAction.ShowNotice(result.messageArabic))
                    }
                }
            } else {
                onAction(CarMindAction.ShowNotice("لم يتم منح إذن تثبيت التطبيقات غير المعروفة."))
            }
        }
    }

    val handleInstallApk: (String) -> Unit = { apkPath ->
        when (val result = InAppUpdateInstaller.launchApkInstall(settingsContext, apkPath)) {
            ApkInstallLaunchResult.LaunchedInstaller -> Unit
            is ApkInstallLaunchResult.NeedsInstallPermission -> {
                pendingInstallApkPath = apkPath
                onAction(CarMindAction.ShowNotice("يرجى السماح لـ CarMind بتثبيت التحديثات من الإعدادات."))
                runCatching { unknownSourcesLauncher.launch(result.settingsIntent) }
                    .onFailure {
                        pendingInstallApkPath = null
                        onAction(CarMindAction.ShowNotice("تعذّر فتح شاشة إذن تثبيت التطبيقات على هذا الجهاز."))
                    }
            }
            is ApkInstallLaunchResult.Failed -> {
                onAction(CarMindAction.ShowNotice(result.messageArabic))
            }
        }
    }

    val handleExportPassportPdf: () -> Unit = {
        val activeVehicle = uiState.activeVehicle
        val dtcs = uiState.dtcState.lastScanResult?.let { it.confirmed + it.pending }.orEmpty()
        val vehicleTrips = uiState.tripsState.trips.filter { it.vehicleId == activeVehicle.id }
        val latestReport = uiState.aiState.reports.firstOrNull { it.vehicleId == activeVehicle.id }
            ?: uiState.aiState.reports.firstOrNull()
        val res = CarHealthPassportExporter.exportPdf(
            context = settingsContext,
            vehicle = activeVehicle,
            trips = vehicleTrips,
            dtcs = dtcs,
            guidedResults = uiState.batch3.guidedLab.resultsHistory,
            maintenanceLogs = uiState.maintenanceState.logs,
            maintenanceReminders = uiState.maintenanceState.reminders,
            smartDrift = uiState.batch3.smartDriftReport,
            monthlyCost = uiState.batch3.monthlyCostSummary,
            latestAiReport = latestReport
        )
        res.onFailure { err ->
            onAction(CarMindAction.ShowNotice(err.message ?: "تعذّر إنشاء جواز صحة السيارة"))
        }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (ObdPermissions.hasOverlayPermission(settingsContext)) {
            if (pendingDangerOnlyEnableAfterPerm) {
                onAction(CarMindAction.UpdateFloatingHudAutoOnDangerOnly(true))
            } else {
                onAction(CarMindAction.SetFloatingHudEnabled(true))
            }
        }
        pendingDangerOnlyEnableAfterPerm = false
    }
    val onToggleFloatingHudSwitch: (Boolean) -> Unit = { wantEnable ->
        if (!wantEnable) {
            onAction(CarMindAction.SetFloatingHudEnabled(false))
        } else if (ObdPermissions.hasOverlayPermission(settingsContext)) {
            onAction(CarMindAction.SetFloatingHudEnabled(true))
        } else {
            pendingDangerOnlyEnableAfterPerm = false
            showOverlayPermissionDialog = true
        }
    }
    val onToggleDangerOnlyHudSwitch: (Boolean) -> Unit = { wantEnable ->
        if (!wantEnable) {
            onAction(CarMindAction.UpdateFloatingHudAutoOnDangerOnly(false))
        } else if (ObdPermissions.hasOverlayPermission(settingsContext)) {
            onAction(CarMindAction.UpdateFloatingHudAutoOnDangerOnly(true))
        } else {
            pendingDangerOnlyEnableAfterPerm = true
            showOverlayPermissionDialog = true
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val jsonText = withContext(Dispatchers.Default) { onBuildBackupJson() }
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        settingsContext.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(jsonText.toByteArray(Charsets.UTF_8))
                            out.flush()
                        } ?: error("تعذّر فتح مسار الحفظ")
                        true
                    }.getOrDefault(false)
                }
                onAction(
                    CarMindAction.ShowNotice(
                        if (ok) "تم تصدير النسخة الاحتياطية JSON بنجاح." else "تعذّر حفظ ملف النسخة الاحتياطية."
                    )
                )
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val rawJson = withContext(Dispatchers.IO) {
                    runCatching {
                        settingsContext.contentResolver.openInputStream(uri)?.use { input ->
                            readBoundedUtf8Text(input, MAX_BACKUP_IMPORT_BYTES)
                        }
                    }.getOrNull()
                }
                if (!rawJson.isNullOrBlank()) {
                    onAction(CarMindAction.ImportBackupJson(rawJson))
                } else {
                    onAction(CarMindAction.ShowNotice("تعذّرت قراءة ملف النسخة الاحتياطية المحدد (أو تجاوز الحد المسموح 2 MB)."))
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CarColors.Background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SubScreenTopBar(
            titleArabic = "الإعدادات",
            subtitleArabic = activeVehicleName,
            onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
            helpTitleArabic = "إعدادات CarMind",
            helpExplanationArabic = "إعدادات المظهر والثيمات، المركبة والوقود، التشغيل التلقائي، النافذة العائمة، فلاش تبديل النمرة، التنبيهات الذكية، ومفاتيح Gemini AI.",
            helpTipArabic = "جميع الأقسام مطوية افتراضياً لسهولة التصفح؛ اضغط على أي قسم لفتحه أو إغلاقه، وتُحفظ التغييرات فوراً."
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isWide = maxWidth >= 820.dp
            val isWideScreen = maxWidth >= 600.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "settings_banner") {
                    SettingsPageBanner()
                }

                if (isWide) {
                    item(key = "settings_wide_grid") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ConnectionAndPerformanceSection(
                                    isMockMode = uiState.isMockMode,
                                    autoReconnect = prefs.autoReconnect,
                                    pollingIntervalMs = prefs.pollingIntervalMs,
                                    onAction = onAction
                                )
                                AutoStartTripsAndVoiceAlertSection(
                                    prefs = prefs,
                                    onAction = onAction
                                )
                                VehicleAndFuelSection(
                                    vehicleName = activeVehicleName,
                                    displacementLiters = prefs.engineDisplacementLiters,
                                    fuelPricePerLiter = prefs.fuelPricePerLiter,
                                    onAction = onAction
                                )
                                AdvancedCalibrationSection(
                                    uiState = uiState,
                                    onAction = onAction
                                )
                                GeminiAiSection(
                                    uiState = uiState,
                                    onAction = onAction
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FloatingHudAndShiftLightSection(
                                    prefs = prefs,
                                    isFloatingHudShowing = uiState.isFloatingHudShowing,
                                    hasOverlayPermission = hasOverlayPermission,
                                    onToggleFloatingHud = onToggleFloatingHudSwitch,
                                    onToggleDangerOnlyHud = onToggleDangerOnlyHudSwitch,
                                    onOpenHudCustomizer = { showFloatingHudSettings = true },
                                    onAction = onAction
                                )
                                ConditionalAlertsSection(
                                    prefs = prefs,
                                    onAction = onAction
                                )
                                ThemeAppearanceSection(
                                    prefs = prefs,
                                    isSportModeActive = uiState.sportMode.isActive,
                                    isWideScreen = isWideScreen,
                                    onOpenThemeStudio = { showThemeStudioDialog = true },
                                    onOpenGlobalStyleApply = { showGlobalStyleApplyDialog = true },
                                    onOpenThemeShare = { showThemeShareDialog = true },
                                    onAction = onAction
                                )
                                BackupAndTransferSection(
                                    updateManifestUrl = prefs.updateManifestUrl,
                                    otaUpdateState = uiState.otaUpdateState,
                                    onInstallApk = handleInstallApk,
                                    onOpenWifiTransfer = { showWifiTransferDialog = true },
                                    onExportJson = {
                                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                        exportBackupLauncher.launch("carmind_backup_$stamp.json")
                                    },
                                    onImportJson = {
                                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    onExportPassportPdf = handleExportPassportPdf,
                                    onAction = onAction
                                )
                                DeveloperAndSimulationSection(
                                    uiState = uiState,
                                    onAction = onAction
                                )
                            }
                        }
                    }
                } else {
                    item(key = "settings_sec_1") {
                        ConnectionAndPerformanceSection(
                            isMockMode = uiState.isMockMode,
                            autoReconnect = prefs.autoReconnect,
                            pollingIntervalMs = prefs.pollingIntervalMs,
                            onAction = onAction
                        )
                    }
                    item(key = "settings_sec_2") {
                        AutoStartTripsAndVoiceAlertSection(
                            prefs = prefs,
                            onAction = onAction
                        )
                    }
                    item(key = "settings_sec_3") {
                        VehicleAndFuelSection(
                            vehicleName = activeVehicleName,
                            displacementLiters = prefs.engineDisplacementLiters,
                            fuelPricePerLiter = prefs.fuelPricePerLiter,
                            onAction = onAction
                        )
                    }
                    item(key = "settings_sec_4") {
                        AdvancedCalibrationSection(
                            uiState = uiState,
                            onAction = onAction
                        )
                    }
                    item(key = "settings_sec_5") {
                        GeminiAiSection(
                            uiState = uiState,
                            onAction = onAction
                        )
                    }
                    item(key = "settings_sec_6") {
                        FloatingHudAndShiftLightSection(
                            prefs = prefs,
                            isFloatingHudShowing = uiState.isFloatingHudShowing,
                            hasOverlayPermission = hasOverlayPermission,
                            onToggleFloatingHud = onToggleFloatingHudSwitch,
                            onToggleDangerOnlyHud = onToggleDangerOnlyHudSwitch,
                            onOpenHudCustomizer = { showFloatingHudSettings = true },
                            onAction = onAction
                        )
                    }
                    item(key = "settings_sec_7") {
                        ConditionalAlertsSection(
                            prefs = prefs,
                            onAction = onAction
                        )
                    }
                    item(key = "settings_sec_8") {
                        ThemeAppearanceSection(
                            prefs = prefs,
                            isSportModeActive = uiState.sportMode.isActive,
                            isWideScreen = isWideScreen,
                            onOpenThemeStudio = { showThemeStudioDialog = true },
                            onOpenGlobalStyleApply = { showGlobalStyleApplyDialog = true },
                            onOpenThemeShare = { showThemeShareDialog = true },
                            onAction = onAction
                        )
                    }
                    item(key = "settings_sec_9") {
                        BackupAndTransferSection(
                            updateManifestUrl = prefs.updateManifestUrl,
                            otaUpdateState = uiState.otaUpdateState,
                            onInstallApk = handleInstallApk,
                            onOpenWifiTransfer = { showWifiTransferDialog = true },
                            onExportJson = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                exportBackupLauncher.launch("carmind_backup_$stamp.json")
                            },
                            onImportJson = {
                                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            onExportPassportPdf = handleExportPassportPdf,
                            onAction = onAction
                        )
                    }
                    item(key = "settings_sec_10") {
                        DeveloperAndSimulationSection(
                            uiState = uiState,
                            onAction = onAction
                        )
                    }
                }
            }
        }
    }

    if (showOverlayPermissionDialog) {
        OverlayPermissionExplanationDialog(
            onConfirmOpenSettings = {
                showOverlayPermissionDialog = false
                overlayPermissionLauncher.launch(
                    ObdPermissions.createOverlayPermissionIntent(settingsContext)
                )
            },
            onDismiss = { showOverlayPermissionDialog = false }
        )
    }

    if (showFloatingHudSettings) {
        FloatingHudSettingsDialog(
            prefs = prefs,
            isShowing = uiState.isFloatingHudShowing,
            hasOverlayPermission = hasOverlayPermission,
            onRequestPermission = {
                showFloatingHudSettings = false
                pendingDangerOnlyEnableAfterPerm = false
                showOverlayPermissionDialog = true
            },
            onAction = onAction,
            onDismiss = { showFloatingHudSettings = false }
        )
    }

    if (showWifiTransferDialog) {
        WiFiTransferDialog(
            uiState = uiState,
            onBuildBackupJson = onBuildBackupJson,
            onAction = onAction,
            onDismiss = { showWifiTransferDialog = false }
        )
    }

    if (showThemeStudioDialog) {
        val density = LocalDensity.current
        val windowInfo = LocalWindowInfo.current
        val isWideForDialog = with(density) { windowInfo.containerSize.width.toDp() >= 600.dp }
        ThemeStudioDialog(
            preferences = prefs,
            isSportModeActive = uiState.sportMode.isActive,
            isWideScreen = isWideForDialog,
            onAction = onAction,
            onDismiss = { showThemeStudioDialog = false }
        )
    }

    if (showGlobalStyleApplyDialog) {
        GlobalStyleApplyDialog(
            currentAppFontStyle = prefs.appFontStyle,
            canUndo = uiState.canUndoGlobalStyle,
            onDismiss = { showGlobalStyleApplyDialog = false },
            onApply = { req -> onAction(CarMindAction.ApplyGlobalStyleBatch(req)) },
            onUndo = { onAction(CarMindAction.UndoGlobalStyleBatch) }
        )
    }

    if (showThemeShareDialog) {
        val activePage = uiState.dashboardConfig.pages.firstOrNull {
            it.id == uiState.dashboardConfig.activePageId
        }
        val gs = uiState.dashboardConfig.globalSettings
        val themeOnlyPkg = ThemeStylePackage(
            packageName = activePage?.title ?: "ثيم CarMind",
            selectedThemeId = prefs.selectedThemeId,
            customThemeConfig = prefs.customThemeConfig,
            appFontStyle = prefs.appFontStyle,
            surfaceTexture = prefs.surfaceTexture,
            gaugeSmoothness = gs.gaugeSmoothness,
            gridSpacingDp = gs.gridSpacingDp,
            safeMarginHorizontalDp = gs.safeMarginHorizontalDp,
            safeMarginVerticalDp = gs.safeMarginVerticalDp,
            page = null
        )
        ThemeStyleShareDialog(
            themeAndGlobalPackage = themeOnlyPkg,
            fullPageAndThemePackage = themeOnlyPkg.copy(page = activePage),
            onDismiss = { showThemeShareDialog = false },
            onImportPayload = { raw, importPage, importTheme ->
                onAction(CarMindAction.ImportThemeStylePackage(raw, importPage, importTheme))
            },
            onShowNotice = { msg -> onAction(CarMindAction.ShowNotice(msg)) }
        )
    }
}

@Composable
private fun SettingsPageBanner() {
    Surface(
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = CarColors.CyanContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = CarMindIcons.Settings,
                        contentDescription = null,
                        tint = CarColors.Cyan,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column {
                Text(
                    text = "إعدادات المركبة والنظام",
                    style = Typography.titleLarge,
                    color = CarColors.TextPrimary
                )
                Text(
                    text = "مرتبة في 10 أقسام مطوية افتراضياً • تُحفظ جميع الإعدادات محلياً وفورياً.",
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary
                )
            }
        }
    }
}

// ============================================================================
// Section 1: الاتصال والأداء
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectionAndPerformanceSection(
    isMockMode: Boolean,
    autoReconnect: Boolean,
    pollingIntervalMs: Long,
    onAction: (CarMindAction) -> Unit
) {
    CollapsibleSettingsSection(
        sectionNumber = 1,
        titleArabic = "الاتصال والأداء",
        badgeLtr = if (isMockMode) "MOCK" else "OBD2",
        icon = CarMindIcons.BluetoothConnect,
        initiallyExpanded = false
    ) {
        // Auto-reconnect toggle
        Surface(
            onClick = { onAction(CarMindAction.UpdateAutoReconnect(!autoReconnect)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp),
            shape = RoundedCornerShape(14.dp),
            color = CarColors.Background,
            border = BorderStroke(1.dp, CarColors.BorderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "التشغيل التلقائي عند الفتح",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "بدء جلسة القراءة تلقائياً عند تشغيل التطبيق",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
                Switch(
                    checked = autoReconnect,
                    onCheckedChange = { onAction(CarMindAction.UpdateAutoReconnect(it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnEmerald,
                        checkedTrackColor = CarColors.Emerald,
                        uncheckedThumbColor = CarColors.TextSecondary,
                        uncheckedTrackColor = CarColors.SurfaceElevated
                    )
                )
            }
        }

        // Polling interval presets + ? Help icon
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "فاصل تحديث الحساسات (${CarBidi.formatInt(pollingIntervalMs.toInt())} ${CarBidi.isolateLtr("ms")})",
                    style = Typography.labelLarge,
                    color = CarColors.TextSecondary
                )
                HelpInfoButton(
                    titleArabic = "فاصل تحديث الحساسات",
                    explanationArabic = "يحدد الزمن بين كل دورة قراءة من كمبيوتر السيارة عبر OBD2. كلما قل الرقم أصبحت حركة العدادات وRPM ومؤشر التعشيق أسرع وأكثر سلاسة.",
                    tipArabic = "اختر 50ms (فائق السرعة / Turbo) أو 100ms (سريع جداً) لقطعة Vgate vLinker FS الاحترافية، واختر 500ms للقطع التجارية (ELM327) لتجنب تقطّع الاتصال."
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val intervalOptions = listOf(
                    50L to "50ms • Turbo",
                    100L to "100ms • سريع جداً",
                    150L to "150ms",
                    250L to "250ms",
                    500L to "500ms",
                    1000L to "1000ms"
                )
                intervalOptions.forEach { (interval, label) ->
                    val selected = pollingIntervalMs == interval
                    PresetButton(
                        label = if (interval <= 100L) label else CarBidi.isolateLtr(label),
                        selected = selected,
                        onClick = { onAction(CarMindAction.UpdatePollingInterval(interval)) }
                    )
                }
            }
        }
    }
}

// ============================================================================
// Section 2: التشغيل التلقائي والرحلات والتنبيه الصوتي
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoStartTripsAndVoiceAlertSection(
    prefs: CarMindPreferences,
    onAction: (CarMindAction) -> Unit
) {
    val context = LocalContext.current
    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.any { it } || ObdPermissions.hasLocationPermission(context)
        onAction(CarMindAction.UpdateGpsRouteRecording(true))
        if (!granted) {
            onAction(
                CarMindAction.ShowNotice(
                    "تم التفعيل؛ سيبدأ تسجيل GPS الحقيقي عند منح صلاحية الموقع (بينما يعمل مسار المحاكاة دائماً)."
                )
            )
        } else {
            onAction(CarMindAction.ShowNotice("تم منح صلاحية الموقع وتفعيل تسجيل مسار GPS للرحلات."))
        }
    }

    fun handleToggleGpsRoute(nextEnabled: Boolean) {
        if (!nextEnabled) {
            onAction(CarMindAction.UpdateGpsRouteRecording(false))
        } else if (ObdPermissions.hasLocationPermission(context)) {
            onAction(CarMindAction.UpdateGpsRouteRecording(true))
        } else {
            locationLauncher.launch(ObdPermissions.requiredLocationPermissions())
        }
    }

    CollapsibleSettingsSection(
        sectionNumber = 2,
        titleArabic = "التشغيل التلقائي والرحلات والتنبيه الصوتي",
        badgeLtr = if (prefs.voiceAlertsEnabled) "TTS ON" else "TTS OFF",
        icon = CarMindIcons.RouteTrip,
        initiallyExpanded = false
    ) {
        // Boot auto-start toggle
        Surface(
            onClick = { onAction(CarMindAction.UpdateAutoStartOnBoot(!prefs.autoStartOnBoot)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp),
            shape = RoundedCornerShape(14.dp),
            color = CarColors.Background,
            border = BorderStroke(1.dp, if (prefs.autoStartOnBoot) CarColors.Emerald.copy(alpha = 0.55f) else CarColors.BorderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "التشغيل الصامت تلقائياً عند تشغيل شاشة السيارة",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "تشغيل الخدمة والربط بمحول OBD وتسجيل الرحلات وتحديث الصيانة بالخلفية بصمت دون فتح الواجهة فوق الخرائط أو يوتيوب.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = prefs.autoStartOnBoot,
                    onCheckedChange = { onAction(CarMindAction.UpdateAutoStartOnBoot(it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnEmerald,
                        checkedTrackColor = CarColors.Emerald
                    )
                )
            }
        }

        // GPS Route Recording toggle (works without Google Play Services)
        Surface(
            onClick = { handleToggleGpsRoute(!prefs.gpsRouteRecordingEnabled) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp),
            shape = RoundedCornerShape(14.dp),
            color = CarColors.Background,
            border = BorderStroke(
                1.dp,
                if (prefs.gpsRouteRecordingEnabled) CarColors.Cyan.copy(alpha = 0.55f) else CarColors.BorderSubtle
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تسجيل مسار ${CarBidi.isolateLtr("GPS")} للرحلات",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "يحفظ خط السير ونقاط الكبح والتسارع لإعادة عرضها على خريطة تفاعلية دون استنزاف البطارية.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = prefs.gpsRouteRecordingEnabled,
                    onCheckedChange = { handleToggleGpsRoute(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnAccent,
                        checkedTrackColor = CarColors.Cyan
                    )
                )
            }
        }

        // Trip resume grace period (merge nearby trips)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "مهلة استئناف الرحلة بعد التوقف (${CarBidi.formatInt(prefs.tripResumeGraceMinutes)} دقيقة)",
                    style = Typography.labelLarge,
                    color = CarColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                HelpInfoButton(
                    titleArabic = "مهلة استئناف الرحلة",
                    explanationArabic = "عند التوقف القصير (محطة بنزين أو بقالة) وإطفاء المحرك، ينتظر التطبيق هذه المدة قبل إغلاق الرحلة. إذا شغّلت السيارة خلال المهلة تُدمج تلقائياً كرحلة واحدة.",
                    tipArabic = "الافتراضي 10 دقائق مناسب لمعظم التوقفات اليومية."
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1, 5, 10, 15, 20).forEach { mins ->
                    PresetButton(
                        label = "${CarBidi.formatInt(mins)} د",
                        selected = prefs.tripResumeGraceMinutes == mins,
                        onClick = { onAction(CarMindAction.UpdateTripResumeGraceMinutes(mins)) }
                    )
                }
            }
        }

        // Overspeed threshold for Driving Style (-5 / +5 Steppers, 60..220 km/h)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "حد السرعة الزائدة لأسلوب القيادة",
                style = Typography.labelLarge,
                color = CarColors.TextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StepperButton(
                    label = CarBidi.isolateLtr("-5"),
                    onClick = {
                        onAction(
                            CarMindAction.UpdateOverspeedThreshold(
                                (prefs.overspeedThresholdKmh - 5).coerceIn(
                                    CarMindPreferences.MIN_OVERSPEED_THRESHOLD_KMH,
                                    CarMindPreferences.MAX_OVERSPEED_THRESHOLD_KMH
                                )
                            )
                        )
                    }
                )
                Text(
                    text = "${CarBidi.formatInt(prefs.overspeedThresholdKmh)} ${CarBidi.isolateLtr("km/h")}",
                    style = CarTypography.NumericMedium,
                    color = CarColors.Cyan
                )
                StepperButton(
                    label = CarBidi.isolateLtr("+5"),
                    onClick = {
                        onAction(
                            CarMindAction.UpdateOverspeedThreshold(
                                (prefs.overspeedThresholdKmh + 5).coerceIn(
                                    CarMindPreferences.MIN_OVERSPEED_THRESHOLD_KMH,
                                    CarMindPreferences.MAX_OVERSPEED_THRESHOLD_KMH
                                )
                            )
                        )
                    }
                )
            }
        }

        // Critical Red Voice Alert ONLY (TTS)
        Surface(
            onClick = { onAction(CarMindAction.UpdateVoiceAlertsEnabled(!prefs.voiceAlertsEnabled)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (prefs.voiceAlertsEnabled) CarColors.CrimsonContainer.copy(alpha = 0.4f) else CarColors.Background,
            border = BorderStroke(
                1.dp,
                if (prefs.voiceAlertsEnabled) CarColors.Crimson.copy(alpha = 0.65f) else CarColors.BorderSubtle
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "التنبيه الصوتي للخطر الأحمر فقط (${CarBidi.isolateLtr("TTS")})",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "ينطق بالعربية فقط عند خطر الحرارة أو هبوط البطارية دون إزعاج عند بدء/إنهاء الرحلة.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = prefs.voiceAlertsEnabled,
                    onCheckedChange = { onAction(CarMindAction.UpdateVoiceAlertsEnabled(it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnDanger,
                        checkedTrackColor = CarColors.Crimson
                    )
                )
            }
        }

        if (prefs.voiceAlertsEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "حد خطر حرارة التبريد",
                        style = Typography.labelLarge,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "الافتراضي 103°C",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepperButton(
                        label = CarBidi.isolateLtr("-1°"),
                        onClick = { onAction(CarMindAction.UpdateCoolantAlertThreshold(prefs.coolantAlertThresholdC - 1)) }
                    )
                    Text(
                        text = "${CarBidi.formatInt(prefs.coolantAlertThresholdC)} ${CarBidi.isolateLtr("°C")}",
                        style = CarTypography.NumericMedium,
                        color = CarColors.Crimson
                    )
                    StepperButton(
                        label = CarBidi.isolateLtr("+1°"),
                        onClick = { onAction(CarMindAction.UpdateCoolantAlertThreshold(prefs.coolantAlertThresholdC + 1)) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "حد خطر البطارية (والمحرك يعمل)",
                        style = Typography.labelLarge,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "الافتراضي 12.2V",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepperButton(
                        label = CarBidi.isolateLtr("-0.1V"),
                        onClick = {
                            val next = round((prefs.batteryLowAlertThresholdV - 0.1f) * 10f) / 10f
                            onAction(CarMindAction.UpdateBatteryLowAlertThreshold(next))
                        }
                    )
                    Text(
                        text = "${CarBidi.formatDecimal(prefs.batteryLowAlertThresholdV, 1)} ${CarBidi.isolateLtr("V")}",
                        style = CarTypography.NumericMedium,
                        color = CarColors.Amber
                    )
                    StepperButton(
                        label = CarBidi.isolateLtr("+0.1V"),
                        onClick = {
                            val next = round((prefs.batteryLowAlertThresholdV + 0.1f) * 10f) / 10f
                            onAction(CarMindAction.UpdateBatteryLowAlertThreshold(next))
                        }
                    )
                }
            }

            OutlinedButton(
                onClick = { onAction(CarMindAction.PreviewCriticalVoiceAlert) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
            ) {
                Icon(imageVector = CarMindIcons.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("تجربة النطق العربي لتحذير الخطر", style = Typography.labelLarge, maxLines = 1, softWrap = false)
            }
        }

        HorizontalDivider(color = CarColors.BorderSubtle)

        // Auto-Launch opt-in (OFF by default — never steals focus unless user enables it)
            Surface(
                onClick = { onAction(CarMindAction.UpdateAutoLaunchOnEngineStart(!prefs.autoLaunchOnEngineStart)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (prefs.autoLaunchOnEngineStart) CarColors.CyanContainer.copy(alpha = 0.45f) else CarColors.Background,
                border = BorderStroke(
                    1.dp,
                    if (prefs.autoLaunchOnEngineStart) CarColors.Cyan.copy(alpha = 0.55f) else CarColors.BorderSubtle
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "فتح التطبيق تلقائياً عند تشغيل المحرك",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "مغلق افتراضياً لمنع سرقة الشاشة. عند التفعيل يفتح مرة واحدة فقط عند دخول المحرك للحالة النشطة.",
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = prefs.autoLaunchOnEngineStart,
                        onCheckedChange = { onAction(CarMindAction.UpdateAutoLaunchOnEngineStart(it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CarColors.OnAccent,
                            checkedTrackColor = CarColors.Cyan
                        )
                    )
                }
            }

            if (prefs.autoLaunchOnEngineStart) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "الوجهة عند تشغيل المحرك:",
                        style = Typography.labelLarge,
                        color = CarColors.TextPrimary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AutoLaunchTarget.entries.forEach { target ->
                            SettingsChoiceChip(
                                label = target.titleArabic,
                                selected = prefs.autoLaunchTarget == target,
                                onClick = { onAction(CarMindAction.UpdateAutoLaunchTarget(target)) }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = CarColors.BorderSubtle)

            // Smart Morning Warm-Up Banner Toggle + Target Temperature
            Surface(
                onClick = { onAction(CarMindAction.UpdateWarmUpBannerEnabled(!prefs.warmUpBannerEnabled)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (prefs.warmUpBannerEnabled) CarColors.CyanContainer.copy(alpha = 0.45f) else CarColors.Background,
                border = BorderStroke(
                    1.dp,
                    if (prefs.warmUpBannerEnabled) CarColors.Cyan.copy(alpha = 0.6f) else CarColors.BorderSubtle
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "شريط الإحماء الصباحي الذكي",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "شريط ثلجي لطيف عند تشغيل السيارة باردة ويتحوّل لأخضر عند بلوغ الحرارة المستهدفة.",
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = prefs.warmUpBannerEnabled,
                        onCheckedChange = { onAction(CarMindAction.UpdateWarmUpBannerEnabled(it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CarColors.OnAccent,
                            checkedTrackColor = CarColors.Cyan
                        )
                    )
                }
            }

            if (prefs.warmUpBannerEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "حرارة جاهزية المحرك المستهدفة",
                            style = Typography.labelLarge,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "الافتراضي 78°C",
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StepperButton(
                            label = CarBidi.isolateLtr("-2°"),
                            onClick = {
                                onAction(
                                    CarMindAction.UpdateWarmUpTargetTempC(
                                        (prefs.warmUpTargetTempC - 2).coerceIn(
                                            CarMindPreferences.MIN_WARM_UP_TARGET_TEMP_C,
                                            CarMindPreferences.MAX_WARM_UP_TARGET_TEMP_C
                                        )
                                    )
                                )
                            }
                        )
                        Text(
                            text = "${CarBidi.formatInt(prefs.warmUpTargetTempC)} ${CarBidi.isolateLtr("°C")}",
                            style = CarTypography.NumericMedium,
                            color = CarColors.Cyan
                        )
                        StepperButton(
                            label = CarBidi.isolateLtr("+2°"),
                            onClick = {
                                onAction(
                                    CarMindAction.UpdateWarmUpTargetTempC(
                                        (prefs.warmUpTargetTempC + 2).coerceIn(
                                            CarMindPreferences.MIN_WARM_UP_TARGET_TEMP_C,
                                            CarMindPreferences.MAX_WARM_UP_TARGET_TEMP_C
                                        )
                                    )
                                )
                            }
                        )
                    }
                }
            }

            // End-of-Trip Quick Summary Popup (15s on pause, without ending trip)
            Surface(
                onClick = { onAction(CarMindAction.UpdateEndOfTripPopupEnabled(!prefs.endOfTripPopupEnabled)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (prefs.endOfTripPopupEnabled) CarColors.CyanContainer.copy(alpha = 0.45f) else CarColors.Background,
                border = BorderStroke(
                    1.dp,
                    if (prefs.endOfTripPopupEnabled) CarColors.Cyan.copy(alpha = 0.6f) else CarColors.BorderSubtle
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "بطاقة ملخص المشوار عند إطفاء السيارة",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "تظهر 15 ثانية لعرض ملخص المسافة والتكلفة والصحة فوراً دون إنهاء أو تقسيم رحلة البقالة.",
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = prefs.endOfTripPopupEnabled,
                        onCheckedChange = { onAction(CarMindAction.UpdateEndOfTripPopupEnabled(it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CarColors.OnAccent,
                            checkedTrackColor = CarColors.Cyan
                        )
                    )
                }
            }
    }
}

// ============================================================================
// Section 3: الذكاء الاصطناعي
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeminiAiSection(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit
) {
    val context = LocalContext.current
    val prefs = uiState.preferences
    val aiState = uiState.aiState
    val savedApiKey = prefs.geminiApiKey

    var apiKeyDraft by rememberSaveable { mutableStateOf(savedApiKey) }
    var revealKey by rememberSaveable { mutableStateOf(false) }
    var copiedFeedback by rememberSaveable { mutableStateOf(false) }
    var fastModelDraft by rememberSaveable { mutableStateOf(prefs.geminiFastModel) }
    var deepModelDraft by rememberSaveable { mutableStateOf(prefs.geminiDeepModel) }

    LaunchedEffect(savedApiKey) {
        if (apiKeyDraft != savedApiKey) {
            apiKeyDraft = savedApiKey
        }
    }
    LaunchedEffect(prefs.geminiFastModel) {
        if (fastModelDraft != prefs.geminiFastModel) {
            fastModelDraft = prefs.geminiFastModel
        }
    }
    LaunchedEffect(prefs.geminiDeepModel) {
        if (deepModelDraft != prefs.geminiDeepModel) {
            deepModelDraft = prefs.geminiDeepModel
        }
    }

    val isSaved = savedApiKey.isNotBlank()
    val hasPendingChanges = apiKeyDraft.trim() != savedApiKey.trim()

    val modelChoices = remember(aiState.availableModels) {
        if (aiState.availableModels.isNotEmpty()) {
            aiState.availableModels
        } else {
            listOf(
                GeminiModelOption("gemini-2.5-flash", "Gemini 2.5 Flash (افتراضي سريع)"),
                GeminiModelOption("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite"),
                GeminiModelOption("gemini-2.5-pro", "Gemini 2.5 Pro (افتراضي عميق)"),
                GeminiModelOption("gemini-2.0-flash", "Gemini 2.0 Flash")
            )
        }
    }

    CollapsibleSettingsSection(
        sectionNumber = 5,
        titleArabic = "الذكاء الاصطناعي",
        badgeLtr = "GEMINI AI",
        icon = CarMindIcons.SparkAi,
        initiallyExpanded = false
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "مفتاح Gemini API لتشخيص الأعطال وتحليل الرحلات والطوارئ الصوتية.",
                style = Typography.bodyMedium,
                color = CarColors.TextSecondary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = if (isSaved) CarColors.EmeraldContainer else CarColors.SurfaceElevated,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (isSaved) "محفوظ محلياً" else "غير مضبوط",
                    style = Typography.labelSmall,
                    color = if (isSaved) CarColors.Emerald else CarColors.TextMuted,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // LTR input box for API key with password mask, eye toggle, quick copy & clear
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = apiKeyDraft,
                onValueChange = {
                    apiKeyDraft = it
                    copiedFeedback = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                singleLine = true,
                label = { Text("Gemini API Key") },
                placeholder = { Text("AIzaSy...") },
                visualTransformation = if (revealKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { revealKey = !revealKey },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = if (revealKey) CarMindIcons.VisibilityOff else CarMindIcons.Visibility,
                                contentDescription = if (revealKey) "إخفاء المفتاح" else "إظهار المفتاح",
                                tint = CarColors.Cyan
                            )
                        }
                        if (apiKeyDraft.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Gemini API Key", apiKeyDraft.trim()))
                                    copiedFeedback = true
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = if (copiedFeedback) CarMindIcons.Check else CarMindIcons.Copy,
                                    contentDescription = "نسخ المفتاح",
                                    tint = if (copiedFeedback) CarColors.Emerald else CarColors.TextSecondary
                                )
                            }
                            IconButton(
                                onClick = {
                                    apiKeyDraft = ""
                                    copiedFeedback = false
                                    onAction(CarMindAction.UpdateGeminiApiKey(""))
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = CarMindIcons.Close,
                                    contentDescription = "مسح المفتاح",
                                    tint = CarColors.TextSecondary
                                )
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CarColors.Background,
                    unfocusedContainerColor = CarColors.Background,
                    focusedBorderColor = CarColors.Cyan,
                    unfocusedBorderColor = CarColors.Border,
                    focusedTextColor = CarColors.TextPrimary,
                    unfocusedTextColor = CarColors.TextPrimary,
                    focusedLabelColor = CarColors.Cyan,
                    unfocusedLabelColor = CarColors.TextSecondary,
                    cursorColor = CarColors.Cyan
                )
            )
        }

        if (copiedFeedback) {
            Text(
                text = "تم نسخ مفتاح API إلى الحافظة.",
                style = Typography.labelMedium,
                color = CarColors.Emerald
            )
        }

        Button(
            onClick = { onAction(CarMindAction.UpdateGeminiApiKey(apiKeyDraft.trim())) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (hasPendingChanges) CarColors.Cyan else CarColors.SurfaceElevated,
                contentColor = if (hasPendingChanges) CarColors.Background else CarColors.Cyan
            ),
            border = if (hasPendingChanges) null else BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.5f))
        ) {
            Icon(
                imageVector = CarMindIcons.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (hasPendingChanges) "حفظ مفتاح Gemini API" else "المفتاح محفوظ في الجهاز",
                style = Typography.titleSmall,
                maxLines = 1,
                softWrap = false
            )
        }

        // Dynamic Fetch Models + Test Connection buttons
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (hasPendingChanges) {
                        onAction(CarMindAction.UpdateGeminiApiKey(apiKeyDraft.trim()))
                    }
                    onAction(CarMindAction.FetchGeminiModels)
                },
                enabled = !aiState.isFetchingModels && apiKeyDraft.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
            ) {
                if (aiState.isFetchingModels) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CarColors.Cyan
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("جاري الجلب...", style = Typography.labelLarge)
                } else {
                    Icon(imageVector = CarMindIcons.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("جلب الموديلات المتاحة من مفتاحك", style = Typography.labelLarge)
                }
            }

            OutlinedButton(
                onClick = {
                    if (hasPendingChanges) {
                        onAction(CarMindAction.UpdateGeminiApiKey(apiKeyDraft.trim()))
                    }
                    onAction(CarMindAction.TestGeminiConnection)
                },
                enabled = !aiState.isTestingConnection && apiKeyDraft.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CarColors.Emerald.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Emerald)
            ) {
                if (aiState.isTestingConnection) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CarColors.Emerald
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("جاري الاختبار...", style = Typography.labelLarge)
                } else {
                    Icon(imageVector = CarMindIcons.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اختبار الاتصال بـ Gemini", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }

        aiState.modelsFetchMessage?.let { msg ->
            Text(
                text = msg,
                style = Typography.labelMedium,
                color = if (aiState.availableModels.isNotEmpty()) CarColors.Emerald else CarColors.Amber
            )
        }

        val dualResult = aiState.dualConnectionTestResult
        if (dualResult != null) {
            val allOk = dualResult.allSuccess
            Surface(
                color = if (allOk) CarColors.EmeraldContainer.copy(alpha = 0.55f) else CarColors.SurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        dualResult.allSuccess -> CarColors.Emerald
                        dualResult.anySuccess -> CarColors.Amber
                        else -> CarColors.Crimson
                    }
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${if (dualResult.fastSuccess) "✅" else "❌"} الموديل السريع (${CarBidi.isolateLtr(dualResult.fastModelId)}): ${dualResult.fastMessage}",
                        style = Typography.labelMedium,
                        color = if (dualResult.fastSuccess) CarColors.Emerald else CarColors.Crimson
                    )
                    Text(
                        text = "${if (dualResult.deepSuccess) "✅" else "❌"} الموديل العميق (${CarBidi.isolateLtr(dualResult.deepModelId)}): ${dualResult.deepMessage}",
                        style = Typography.labelMedium,
                        color = if (dualResult.deepSuccess) CarColors.Emerald else CarColors.Crimson
                    )
                }
            }
        } else {
            aiState.connectionTestMessage?.let { msg ->
                val ok = aiState.connectionTestSuccess == true
                Surface(
                    color = if (ok) CarColors.EmeraldContainer else CarColors.CrimsonContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (ok) CarColors.Emerald else CarColors.Crimson)
                ) {
                    Text(
                        text = msg,
                        style = Typography.labelMedium,
                        color = if (ok) CarColors.Emerald else CarColors.Crimson,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = CarColors.BorderSubtle)

        // Fast Model Selector + Manual Input
        GeminiModelSelectorRow(
            titleArabic = "موديل التحليل السريع (للرحلات اليومية)",
            subtitleArabic = "يفضّل فئة Flash للسرعة وتوفير الحصة",
            currentModel = fastModelDraft,
            options = modelChoices,
            onModelChanged = { next ->
                fastModelDraft = next
                if (next.isNotBlank()) {
                    onAction(CarMindAction.UpdateGeminiFastModel(next))
                }
            }
        )

        // Deep Model Selector + Manual Input
        GeminiModelSelectorRow(
            titleArabic = "موديل التحليل العميق (للتقرير الشامل والطوارئ الصوتية)",
            subtitleArabic = "يفضّل فئة Pro أو الموديل الأقوى لتحليل الصوت والاتجاهات",
            currentModel = deepModelDraft,
            options = modelChoices,
            onModelChanged = { next ->
                deepModelDraft = next
                if (next.isNotBlank()) {
                    onAction(CarMindAction.UpdateGeminiDeepModel(next))
                }
            }
        )

        HorizontalDivider(color = CarColors.BorderSubtle)

        // Auto-Sync toggle
        Surface(
            onClick = { onAction(CarMindAction.UpdateAiAutoSyncEnabled(!prefs.aiAutoSyncEnabled)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp),
            shape = RoundedCornerShape(14.dp),
            color = CarColors.Background,
            border = BorderStroke(1.dp, if (prefs.aiAutoSyncEnabled) CarColors.Emerald.copy(alpha = 0.55f) else CarColors.BorderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المزامنة التلقائية عند توفر الإنترنت",
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "ترسل لقطات الطوارئ المعلّقة ورحلات «متابعة / تنبيه» تلقائياً عند عودة الشبكة.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = prefs.aiAutoSyncEnabled,
                    onCheckedChange = { onAction(CarMindAction.UpdateAiAutoSyncEnabled(it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnEmerald,
                        checkedTrackColor = CarColors.Emerald
                    )
                )
            }
        }
    }
}

@Composable
private fun GeminiModelSelectorRow(
    titleArabic: String,
    subtitleArabic: String,
    currentModel: String,
    options: List<GeminiModelOption>,
    onModelChanged: (String) -> Unit
) {
    var menuExpanded by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = titleArabic,
            style = Typography.titleSmall,
            color = CarColors.TextPrimary
        )
        Text(
            text = subtitleArabic,
            style = Typography.labelSmall,
            color = CarColors.TextSecondary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = currentModel,
                    onValueChange = onModelChanged,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp),
                    singleLine = true,
                    textStyle = CarTypography.NumericSmall.copy(color = CarColors.TextPrimary),
                    placeholder = { Text("gemini-2.5-flash") },
                    shape = RoundedCornerShape(12.dp),
                    colors = carTextFieldColors()
                )
            }

            Box {
                OutlinedButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.heightIn(min = 54.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                ) {
                    Text("القائمة", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(imageVector = CarMindIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(16.dp))
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, CarColors.Border)
                ) {
                    options.forEach { opt ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = CarBidi.isolateLtr(opt.id),
                                        style = CarTypography.NumericSmall,
                                        color = if (opt.id == currentModel) CarColors.Cyan else CarColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (opt.displayName.isNotBlank() && opt.displayName != opt.id) {
                                        Text(
                                            text = opt.displayName,
                                            style = Typography.labelSmall,
                                            color = CarColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                onModelChanged(opt.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// Section 3: السيارة والوقود
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleAndFuelSection(
    vehicleName: String,
    displacementLiters: Float,
    fuelPricePerLiter: Float,
    onAction: (CarMindAction) -> Unit
) {
    var vehicleNameInput by rememberSaveable { mutableStateOf(vehicleName) }
    var displacementInput by rememberSaveable {
        mutableStateOf(String.format(Locale.US, "%.1f", displacementLiters))
    }
    var fuelPriceInput by rememberSaveable {
        mutableStateOf(String.format(Locale.US, "%.2f", fuelPricePerLiter))
    }

    LaunchedEffect(vehicleName) {
        if (vehicleNameInput != vehicleName) {
            vehicleNameInput = vehicleName
        }
    }

    LaunchedEffect(displacementLiters) {
        val currentParsed = displacementInput.toFloatOrNull()
        if (currentParsed == null || kotlin.math.abs(currentParsed - displacementLiters) >= 0.04f) {
            displacementInput = String.format(Locale.US, "%.1f", displacementLiters)
        }
    }

    LaunchedEffect(fuelPricePerLiter) {
        val currentParsed = fuelPriceInput.toFloatOrNull()
        if (currentParsed == null || kotlin.math.abs(currentParsed - fuelPricePerLiter) >= 0.005f) {
            fuelPriceInput = String.format(Locale.US, "%.2f", fuelPricePerLiter)
        }
    }

    CollapsibleSettingsSection(
        sectionNumber = 3,
        titleArabic = "السيارة والوقود",
        badgeLtr = "${String.format(Locale.US, "%.1f", displacementLiters)}L",
        icon = CarMindIcons.Fuel,
        initiallyExpanded = false
    ) {
        // Vehicle display name (shown on Home Screen)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "اسم السيارة (يظهر في الرئيسية)",
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary
                )
                if (vehicleNameInput != CarMindPreferences.DEFAULT_VEHICLE_NAME) {
                    OutlinedButton(
                        onClick = {
                            vehicleNameInput = CarMindPreferences.DEFAULT_VEHICLE_NAME
                            onAction(CarMindAction.UpdateVehicleName(CarMindPreferences.DEFAULT_VEHICLE_NAME))
                        },
                        modifier = Modifier.heightIn(min = 38.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "افتراضي",
                            style = Typography.labelSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            OutlinedTextField(
                value = vehicleNameInput,
                onValueChange = { text ->
                    vehicleNameInput = text
                    onAction(CarMindAction.UpdateVehicleName(text))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                singleLine = true,
                placeholder = {
                    Text(
                        text = CarMindPreferences.DEFAULT_VEHICLE_NAME,
                        style = Typography.bodyMedium,
                        color = CarColors.TextMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = CarMindIcons.Car,
                        contentDescription = null,
                        tint = CarColors.Cyan
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = carTextFieldColors()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .background(CarColors.BorderSubtle)
                .heightIn(min = 1.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سعة المحرك (لتر)",
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary
                )
                Text(
                    text = CarBidi.isolateLtr("${String.format(Locale.US, "%.1f", displacementLiters)} L"),
                    style = CarTypography.NumericLarge,
                    color = CarColors.Cyan,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepperButton(
                    label = CarBidi.isolateLtr("-0.1L"),
                    onClick = {
                        val next = round((displacementLiters - 0.1f) * 10f) / 10f
                        onAction(CarMindAction.UpdateEngineDisplacement(next))
                    }
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = displacementInput,
                        onValueChange = { text ->
                            displacementInput = text
                            text.toFloatOrNull()?.let { parsed ->
                                if (parsed in CarMindPreferences.MIN_ENGINE_DISPLACEMENT_LITERS..CarMindPreferences.MAX_ENGINE_DISPLACEMENT_LITERS) {
                                    onAction(CarMindAction.UpdateEngineDisplacement(parsed))
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        singleLine = true,
                        textStyle = CarTypography.NumericMedium.copy(color = CarColors.TextPrimary),
                        suffix = { Text("L", color = CarColors.TextSecondary) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        colors = carTextFieldColors()
                    )
                }
                StepperButton(
                    label = CarBidi.isolateLtr("+0.1L"),
                    onClick = {
                        val next = round((displacementLiters + 0.1f) * 10f) / 10f
                        onAction(CarMindAction.UpdateEngineDisplacement(next))
                    }
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1.2f, 1.4f, 1.6f, 2.0f, 2.4f, 3.5f).forEach { preset ->
                    PresetButton(
                        label = CarBidi.isolateLtr("${String.format(Locale.US, "%.1f", preset)}L"),
                        selected = kotlin.math.abs(displacementLiters - preset) < 0.05f,
                        onClick = { onAction(CarMindAction.UpdateEngineDisplacement(preset)) }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .background(CarColors.BorderSubtle)
                .heightIn(min = 1.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سعر لتر البنزين",
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary
                )
                Text(
                    text = "${CarBidi.formatDecimal(fuelPricePerLiter, 2)} ر.س/لتر",
                    style = CarTypography.NumericMedium,
                    color = CarColors.Emerald,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepperButton(
                    label = CarBidi.isolateLtr("-0.05"),
                    onClick = {
                        val next = round((fuelPricePerLiter - 0.05f) * 100f) / 100f
                        onAction(CarMindAction.UpdateFuelPrice(next))
                    }
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = fuelPriceInput,
                        onValueChange = { text ->
                            fuelPriceInput = text
                            text.toFloatOrNull()?.let { parsed ->
                                if (parsed in CarMindPreferences.MIN_FUEL_PRICE_PER_LITER..CarMindPreferences.MAX_FUEL_PRICE_PER_LITER) {
                                    onAction(CarMindAction.UpdateFuelPrice(parsed))
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        singleLine = true,
                        textStyle = CarTypography.NumericMedium.copy(color = CarColors.TextPrimary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        colors = carTextFieldColors()
                    )
                }
                StepperButton(
                    label = CarBidi.isolateLtr("+0.05"),
                    onClick = {
                        val next = round((fuelPricePerLiter + 0.05f) * 100f) / 100f
                        onAction(CarMindAction.UpdateFuelPrice(next))
                    }
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1.95f, 2.18f, 2.33f, 2.55f).forEach { price ->
                    PresetButton(
                        label = "${CarBidi.formatDecimal(price, 2)} ر.س",
                        selected = kotlin.math.abs(fuelPricePerLiter - price) < 0.01f,
                        onClick = { onAction(CarMindAction.UpdateFuelPrice(price)) }
                    )
                }
            }
        }
    }
}

// ============================================================================
// Section 4: المعايرة المتقدمة
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdvancedCalibrationSection(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit
) {
    val prefs = uiState.preferences
    val derived = uiState.derived

    CollapsibleSettingsSection(
        sectionNumber = 4,
        titleArabic = "المعايرة المتقدمة",
        badgeLtr = "MAF / VE",
        icon = CarMindIcons.Engine,
        initiallyExpanded = false
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "طرق حساب تدفق الهواء (${CarBidi.isolateLtr("MAF")})",
                style = Typography.titleMedium,
                color = CarColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            HelpInfoButton(
                titleArabic = "طرق حساب تدفق الهواء (MAF)",
                explanationArabic = "يعتمد حساب استهلاك الوقود على كمية الهواء الداخلة للمحرك (g/s). إذا كانت سيارتك مزودة بحساس MAF فاختر المباشر، وإذا كانت تعتمد على حساس MAP فقط فاختر التقدير عبر السعة أو الوضع الهجين.",
                tipArabic = "الوضع الهجين التلقائي هو الخيار الآمن والأدق لمعظم السيارات لأنه يقرأ الحساس الحقيقي تلقائياً ويعوّضه بسعة المحرك عند غيابه."
            )
        }

        val options = listOf(
            Triple(
                MafCalculationMode.DIRECT_SENSOR,
                "حساس MAF المباشر (${CarBidi.isolateLtr("PID 0110")})",
                "يعتمد على قراءة الحساس الفعلية من كمبيوتر السيارة."
            ),
            Triple(
                MafCalculationMode.HYBRID_AUTO,
                "تلقائي هجين (مباشر + بديل السعة)",
                "يقرأ الحساس المباشر، وإن لم يتوفر يحسبه تلقائياً من سعة المحرك."
            ),
            Triple(
                MafCalculationMode.ESTIMATED_SPEED_DENSITY,
                "تقدير عبر سعة المحرك (${CarBidi.isolateLtr("${String.format(Locale.US, "%.1f", prefs.engineDisplacementLiters)}L")})",
                "مفيد للسيارات التي تعتمد على حساس MAP بدون حساس MAF."
            )
        )

        options.forEach { (mode, title, subtitle) ->
            val selected = prefs.mafCalculationMode == mode
            Surface(
                onClick = { onAction(CarMindAction.UpdateMafCalculationMode(mode)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (selected) CarColors.CyanContainer else CarColors.Background,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) CarColors.Cyan else CarColors.BorderSubtle
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = Typography.titleMedium,
                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                        )
                        Text(
                            text = subtitle,
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary
                        )
                    }
                    if (selected) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = CarMindIcons.CheckCircle,
                            contentDescription = null,
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Volumetric Efficiency (VE %)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "الكفاءة الحجمية للمحرك (${CarBidi.isolateLtr("VE")})",
                    style = Typography.labelLarge,
                    color = CarColors.TextPrimary
                )
                Text(
                    text = "الافتراضي 85% لمحركات التنفس الطبيعي، ويُرفع للتوربو.",
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepperButton(
                    label = CarBidi.isolateLtr("-5%"),
                    onClick = {
                        onAction(
                            CarMindAction.UpdateVolumetricEfficiency(
                                prefs.mafVolumetricEfficiencyPercent - 5
                            )
                        )
                    }
                )
                Text(
                    text = CarBidi.isolateLtr("${prefs.mafVolumetricEfficiencyPercent}%"),
                    style = CarTypography.NumericMedium,
                    color = CarColors.Cyan,
                    maxLines = 1,
                    softWrap = false
                )
                StepperButton(
                    label = CarBidi.isolateLtr("+5%"),
                    onClick = {
                        onAction(
                            CarMindAction.UpdateVolumetricEfficiency(
                                prefs.mafVolumetricEfficiencyPercent + 5
                            )
                        )
                    }
                )
            }
        }

        // Calibration factor
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "معامل معايرة تدفق الوقود (${CarBidi.isolateLtr("MAF Factor")})",
                    style = Typography.labelLarge,
                    color = CarColors.TextPrimary
                )
                Text(
                    text = "عامل ضبط الصرفية (0.50 إلى 1.50) لمطابقة الفعلي.",
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepperButton(
                    label = CarBidi.isolateLtr("-0.05"),
                    onClick = {
                        val next = round((prefs.mafCalibrationFactor - 0.05f) * 100f) / 100f
                        onAction(CarMindAction.UpdateMafCalibrationFactor(next))
                    }
                )
                Text(
                    text = CarBidi.formatDecimal(prefs.mafCalibrationFactor, 2),
                    style = CarTypography.NumericMedium,
                    color = CarColors.Emerald,
                    maxLines = 1,
                    softWrap = false
                )
                StepperButton(
                    label = CarBidi.isolateLtr("+0.05"),
                    onClick = {
                        val next = round((prefs.mafCalibrationFactor + 0.05f) * 100f) / 100f
                        onAction(CarMindAction.UpdateMafCalibrationFactor(next))
                    }
                )
            }
        }

        // Live MAF calculation preview box
        Surface(
            color = CarColors.Background,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CarColors.BorderSubtle)
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PreviewMetric(
                    label = "MAF الفعلي",
                    value = CarBidi.formatValueWithUnit(
                        CarBidi.formatDecimal(derived.effectiveMafGramsPerSec, 2),
                        "g/s"
                    )
                )
                PreviewMetric(
                    label = "تقدير ${CarBidi.isolateLtr("${String.format(Locale.US, "%.1f", prefs.engineDisplacementLiters)}L")}",
                    value = CarBidi.formatValueWithUnit(
                        CarBidi.formatDecimal(derived.estimatedMafFromDisplacement, 2),
                        "g/s"
                    )
                )
                PreviewMetric(
                    label = "تدفق الوقود",
                    value = CarBidi.formatValueWithUnit(
                        CarBidi.formatDecimal(derived.fuelFlowLitersPerHour, 2),
                        "L/h"
                    )
                )
                PreviewMetric(
                    label = "التكلفة/ساعة",
                    value = "${CarBidi.formatDecimal(derived.fuelCostPerHour, 2)} ر.س"
                )
            }
        }
    }
}

// ============================================================================
// Section 6: أدوات التطوير والمحاكاة (Production Polish)
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeveloperAndSimulationSection(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit
) {
    val isMockMode = uiState.isMockMode
    val simulatedTripsCount = remember(uiState.tripsState.trips) {
        uiState.tripsState.trips.count { it.isSimulated }
    }

    CollapsibleSettingsSection(
        sectionNumber = 10,
        titleArabic = "أدوات التطوير والمحاكاة",
        badgeLtr = if (isMockMode) "MOCK ON" else "DEV",
        icon = CarMindIcons.PlaySimulator,
        initiallyExpanded = false
    ) {
        Surface(
            onClick = {
                val nextMode = if (isMockMode) ObdEngineMode.BLUETOOTH else ObdEngineMode.MOCK
                onAction(CarMindAction.SetEngineMode(nextMode))
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp),
            shape = RoundedCornerShape(16.dp),
            color = if (isMockMode) CarColors.CyanContainer else CarColors.Background,
            border = BorderStroke(
                width = 1.dp,
                color = if (isMockMode) CarColors.Cyan.copy(alpha = 0.7f) else CarColors.Border
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "وضع المحاكاة المنزلي (${CarBidi.isolateLtr("Mock Mode")})",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = if (isMockMode) {
                            "نشط الآن: يولد قراءات وأعطالاً تجريبية للاختبار."
                        } else {
                            "مغلق (وضع العمل الحقيقي): يستخدم بلوتوث OBD2 وتختفي أزرار الاختبار."
                        },
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = isMockMode,
                    onCheckedChange = { enabled ->
                        onAction(
                            CarMindAction.SetEngineMode(
                                if (enabled) ObdEngineMode.MOCK else ObdEngineMode.BLUETOOTH
                            )
                        )
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnAccent,
                        checkedTrackColor = CarColors.Cyan,
                        uncheckedThumbColor = CarColors.TextSecondary,
                        uncheckedTrackColor = CarColors.SurfaceElevated
                    )
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onAction(CarMindAction.GenerateMockTrips) },
                enabled = !uiState.tripsState.isSeedingMockTrips,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CarColors.Cyan,
                    contentColor = CarColors.OnAccent
                )
            ) {
                if (uiState.tripsState.isSeedingMockTrips) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CarColors.OnAccent
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = "توليد 10 رحلات تجريبية",
                    style = Typography.labelLarge,
                    maxLines = 1,
                    softWrap = false
                )
            }

            OutlinedButton(
                onClick = { onAction(CarMindAction.DeleteSimulatedTrips) },
                enabled = simulatedTripsCount > 0,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
            ) {
                Icon(
                    imageVector = CarMindIcons.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "مسح رحلات المحاكاة (${CarBidi.formatInt(simulatedTripsCount)})",
                    style = Typography.labelLarge,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun CollapsibleSettingsSection(
    sectionNumber: Int,
    titleArabic: String,
    badgeLtr: String,
    icon: ImageVector,
    initiallyExpanded: Boolean,
    content: @Composable () -> Unit
) {
    var expanded by rememberSaveable(sectionNumber) { mutableStateOf(initiallyExpanded) }

    Surface(
        color = CarColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, if (expanded) CarColors.Cyan.copy(alpha = 0.45f) else CarColors.Border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = { expanded = !expanded },
                color = CarColors.Surface,
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = CarColors.CyanContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = CarBidi.formatInt(sectionNumber),
                                style = CarTypography.NumericSmall,
                                color = CarColors.Cyan,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = titleArabic,
                            style = Typography.titleLarge,
                            color = CarColors.TextPrimary,
                            maxLines = 1
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = CarColors.SurfaceElevated,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = CarBidi.isolateLtr(badgeLtr),
                                style = Typography.labelSmall,
                                color = CarColors.Cyan,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = if (expanded) "▲" else "▼",
                            style = Typography.titleMedium,
                            color = CarColors.Cyan,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun StepperButton(
    label: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CarColors.Border),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = CarColors.SurfaceElevated,
            contentColor = CarColors.Cyan
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = CarTypography.NumericSmall,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PresetButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 46.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) CarColors.CyanContainer else CarColors.Background,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) CarColors.Cyan else CarColors.Border
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = CarTypography.NumericSmall,
                color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun PreviewMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = Typography.labelSmall,
            color = CarColors.TextSecondary,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = value,
            style = CarTypography.NumericSmall,
            color = CarColors.Cyan,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SettingsChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentDot: Color? = null
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) CarColors.CyanContainer else CarColors.Background,
        border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (accentDot != null) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(accentDot, RoundedCornerShape(999.dp))
                )
            }
            Text(
                text = label,
                style = Typography.labelMedium,
                color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

// ============================================================================
// Batch 2 Sections: Themes (12 + HEX), Floating Mini-HUD & Shift Light, Conditional Alerts
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeAppearanceSection(
    prefs: CarMindPreferences,
    isSportModeActive: Boolean,
    isWideScreen: Boolean,
    onOpenThemeStudio: () -> Unit,
    onOpenGlobalStyleApply: () -> Unit = {},
    onOpenThemeShare: () -> Unit = {},
    onAction: (CarMindAction) -> Unit
) {
    val activePalette = remember(prefs, isSportModeActive) {
        prefs.resolvePalette(isSportMode = isSportModeActive)
    }

    CollapsibleSettingsSection(
        sectionNumber = 8,
        titleArabic = "المظهر والعوالم اللونية",
        badgeLtr = activePalette.nameArabic,
        icon = CarMindIcons.Palette,
        initiallyExpanded = false
    ) {
        // Active Theme Banner + Studio Button
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CarColors.CardBackground,
            border = BorderStroke(1.2.dp, CarColors.Cyan)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(activePalette.cardBackground)
                                .border(2.5.dp, activePalette.primaryAccent, CircleShape)
                        )
                        Column {
                            Text(
                                text = "العالم النشط: ${activePalette.nameArabic}",
                                style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = CarColors.TextPrimary
                            )
                            Text(
                                text = activePalette.subtitleArabic,
                                style = Typography.bodyMedium,
                                color = CarColors.TextSecondary
                            )
                        }
                    }
                }

                if (isSportModeActive) {
                    Text(
                        text = "مود السبورت نشط حالياً بطابع السباق الأحمر؛ سيعود ثيمك تلقائياً عند إيقافه.",
                        style = Typography.bodyMedium,
                        color = CarColors.Amber
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenGlobalStyleApply,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f))
                    ) {
                        Icon(CarMindIcons.Tune, contentDescription = null, tint = CarColors.Cyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "التنسيق الشامل",
                            style = Typography.labelLarge,
                            color = CarColors.Cyan,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenThemeShare,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Border)
                    ) {
                        Icon(CarMindIcons.Copy, contentDescription = null, tint = CarColors.TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "مشاركة الثيم / QR",
                            style = Typography.labelLarge,
                            color = CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenThemeStudio,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        )
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "فتح استوديو الثيمات والمعاينة الحية",
                            style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { onAction(CarMindAction.ToggleSunlightBoost) },
                        modifier = Modifier.heightIn(min = 50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.4.dp,
                            if (prefs.sunlightBoostActive) CarColors.Amber else CarColors.Border
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (prefs.sunlightBoostActive) CarColors.AmberContainer else Color.Transparent,
                            contentColor = CarColors.TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Sun,
                            contentDescription = null,
                            tint = CarColors.Amber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (prefs.sunlightBoostActive) "الشمس: نشط" else "الشمس ☀️",
                            style = Typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Quick Full Visual Worlds Chips with category filter
        var quickThemeCategory by rememberSaveable { mutableStateOf(CarThemeCategory.ALL) }
        val filteredQuickThemes = remember(quickThemeCategory) {
            if (quickThemeCategory == CarThemeCategory.ALL) {
                CarThemeCatalog.FULL_THEMES
            } else {
                CarThemeCatalog.FULL_THEMES.filter { it.category == quickThemeCategory }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "اختيار سريع من العوالم (${CarThemeCatalog.FULL_THEMES.size}):",
                style = Typography.labelLarge,
                color = CarColors.TextPrimary
            )
            val hasColorOverrides = prefs.customAccentOverrideHex != null ||
                prefs.customNeedleOverrideHex != null ||
                prefs.customWarningOverrideHex != null ||
                prefs.customDangerOverrideHex != null
            if (hasColorOverrides) {
                Text(
                    text = "استعادة الألوان الافتراضية",
                    style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = CarColors.Crimson,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onAction(CarMindAction.ResetThemeColorOverrides) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(CarThemeCategory.entries, key = { it.name }) { category ->
                val catSelected = quickThemeCategory == category
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { quickThemeCategory = category },
                    shape = RoundedCornerShape(10.dp),
                    color = if (catSelected) CarColors.Cyan else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (catSelected) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Text(
                        text = category.titleArabic,
                        style = Typography.labelSmall.copy(
                            fontWeight = if (catSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (catSelected) CarColors.OnAccent else CarColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredQuickThemes, key = { it.id }) { world ->
                val selected = prefs.selectedThemeId == world.id &&
                    !prefs.sunlightBoostActive &&
                    !prefs.autoDayNightEnabled &&
                    !isSportModeActive
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAction(CarMindAction.SelectFullTheme(world.id)) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        if (selected) 1.6.dp else 1.dp,
                        if (selected) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(world.cardBackground)
                                .border(2.dp, world.primaryAccent, CircleShape)
                        )
                        Text(
                            text = world.nameArabic,
                            style = Typography.labelLarge,
                            color = CarColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = CarColors.BorderSubtle)

        // Auto Day/Night Toggle
        Surface(
            onClick = {
                onAction(
                    CarMindAction.UpdateAutoDayNight(
                        enabled = !prefs.autoDayNightEnabled,
                        dayThemeId = prefs.autoDayThemeId,
                        nightThemeId = prefs.autoNightThemeId
                    )
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (prefs.autoDayNightEnabled) CarColors.CyanContainer.copy(alpha = 0.45f) else CarColors.CardBackground,
            border = BorderStroke(
                1.dp,
                if (prefs.autoDayNightEnabled) CarColors.Cyan else CarColors.BorderSubtle
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "التبديل التلقائي بين النهار والليل",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "نهاراً (6 ص–6 م) وليلاً تلقائياً — اضبط ثيم النهار والليل داخل الاستوديو.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = prefs.autoDayNightEnabled,
                    onCheckedChange = {
                        onAction(
                            CarMindAction.UpdateAutoDayNight(
                                enabled = it,
                                dayThemeId = prefs.autoDayThemeId,
                                nightThemeId = prefs.autoNightThemeId
                            )
                        )
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnAccent,
                        checkedTrackColor = CarColors.Cyan
                    )
                )
            }
        }

        // Car Display Scale (3 levels)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "مقياس حجم الخط لشاشات السيارات:",
                    style = Typography.labelLarge,
                    color = CarColors.TextPrimary
                )
                if (isWideScreen && prefs.carDisplayScale == CarDisplayScale.NORMAL) {
                    Text(
                        text = "مقترح لشاشة السيارة: 1.18x",
                        style = Typography.labelSmall,
                        color = CarColors.Cyan
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CarDisplayScale.entries.forEach { scale ->
                    val selected = prefs.carDisplayScale == scale
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAction(CarMindAction.UpdateCarDisplayScale(scale)) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CarColors.Cyan else CarColors.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) CarColors.Cyan else CarColors.BorderSubtle
                        )
                    ) {
                        Text(
                            text = scale.titleArabic,
                            style = Typography.labelLarge,
                            color = if (selected) CarColors.OnAccent else CarColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Navigation Rail Layout Mode (Auto / Side Always / Bottom Always)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "تخطيط شريط التنقل (CarPlay Side Rail):",
                style = Typography.labelLarge,
                color = CarColors.TextPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NavigationLayoutMode.entries.forEach { mode ->
                    val selected = prefs.navigationLayoutMode == mode
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAction(CarMindAction.UpdateNavigationLayoutMode(mode)) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CarColors.Cyan else CarColors.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) CarColors.Cyan else CarColors.BorderSubtle
                        )
                    ) {
                        Text(
                            text = mode.titleArabic,
                            style = Typography.labelLarge,
                            color = if (selected) CarColors.OnAccent else CarColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Home Hub Cards Style (Vibrant / Theme Matched / Bold Outlined)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "ستايل بطاقات الصفحة الرئيسية:",
                style = Typography.labelLarge,
                color = CarColors.TextPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeCardsStyle.entries.forEach { style ->
                    val selected = prefs.homeCardsStyle == style
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAction(CarMindAction.UpdateHomeCardsStyle(style)) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CarColors.Cyan else CarColors.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) CarColors.Cyan else CarColors.BorderSubtle
                        )
                    ) {
                        Text(
                            text = style.titleArabic,
                            style = Typography.labelLarge,
                            color = if (selected) CarColors.OnAccent else CarColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = CarColors.BorderSubtle)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "خامة سطح العدادات والبطاقات:",
                style = Typography.labelLarge,
                color = CarColors.TextPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SurfaceTexture.entries.forEach { tex ->
                    val selected = prefs.surfaceTexture == tex
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAction(CarMindAction.UpdateSurfaceTexture(tex)) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CarColors.Cyan else CarColors.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) CarColors.Cyan else CarColors.BorderSubtle
                        )
                    ) {
                        Text(
                            text = tex.titleArabic,
                            style = Typography.labelLarge,
                            color = if (selected) CarColors.OnAccent else CarColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = CarColors.BorderSubtle)
        Surface(
            onClick = { onAction(CarMindAction.UpdateLiteGraphicsMode(!prefs.liteGraphicsMode)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (prefs.liteGraphicsMode) CarColors.EmeraldContainer.copy(alpha = 0.45f) else CarColors.CardBackground,
            border = BorderStroke(
                1.dp,
                if (prefs.liteGraphicsMode) CarColors.Emerald else CarColors.BorderSubtle
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "وضع الأداء الخفيف للشاشات (تقليل الحرارة والتعليق)",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "يُوقف الظلال الثقيلة والتوهجات والحركات الخلفية بالعدادات للحفاظ على سلاسة شاشات 4GB RAM مع بقاء تباين الألوان واضحاً.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = prefs.liteGraphicsMode,
                    onCheckedChange = { onAction(CarMindAction.UpdateLiteGraphicsMode(it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnEmerald,
                        checkedTrackColor = CarColors.Emerald
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FloatingHudAndShiftLightSection(
    prefs: CarMindPreferences,
    isFloatingHudShowing: Boolean,
    hasOverlayPermission: Boolean,
    onToggleFloatingHud: (Boolean) -> Unit,
    onToggleDangerOnlyHud: (Boolean) -> Unit,
    onOpenHudCustomizer: () -> Unit,
    onAction: (CarMindAction) -> Unit
) {
    CollapsibleSettingsSection(
        sectionNumber = 6,
        titleArabic = "النافذة العائمة وفلاش تبديل النمرة",
        badgeLtr = if (prefs.floatingHudEnabled && hasOverlayPermission) "HUD ON" else "HUD & SHIFT",
        icon = CarMindIcons.Monitor,
        initiallyExpanded = false
    ) {
        // Floating Mini-HUD Toggle
        Surface(
            onClick = { onToggleFloatingHud(!(prefs.floatingHudEnabled && hasOverlayPermission)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (prefs.floatingHudEnabled && hasOverlayPermission) {
                CarColors.EmeraldContainer.copy(alpha = 0.45f)
            } else {
                CarColors.Background
            },
            border = BorderStroke(
                1.dp,
                if (prefs.floatingHudEnabled && hasOverlayPermission) CarColors.Emerald else CarColors.BorderSubtle
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "النافذة العائمة (Mini-HUD)",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = when {
                            !hasOverlayPermission -> "يتطلب إذن «الظهور فوق التطبيقات الأخرى» للعمل فوق خرائط جوجل ويوتيوب"
                            isFloatingHudShowing -> "تظهر الآن فوق التطبيقات (${CarBidi.formatInt(prefs.floatingHudSensorIds.size)} حساسات)"
                            prefs.floatingHudEnabled -> "مفعّلة — تطفو فور وجود قراءات أو تصغير التطبيق"
                            else -> "متوقفة — تطفو فوق خرائط جوجل ويوتيوب مع وميض خطر أحمر"
                        },
                        style = Typography.bodyMedium,
                        color = if (!hasOverlayPermission) CarColors.Amber else CarColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = prefs.floatingHudEnabled && hasOverlayPermission,
                    onCheckedChange = onToggleFloatingHud,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnAccent,
                        checkedTrackColor = CarColors.Emerald
                    )
                )
            }
        }

        // Danger-only silent guard toggle
        Surface(
            onClick = { onToggleDangerOnlyHud(!(prefs.floatingHudAutoOnDangerOnly && hasOverlayPermission)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (prefs.floatingHudAutoOnDangerOnly && hasOverlayPermission) {
                CarColors.CrimsonContainer.copy(alpha = 0.4f)
            } else {
                CarColors.Background
            },
            border = BorderStroke(
                1.dp,
                if (prefs.floatingHudAutoOnDangerOnly && hasOverlayPermission) CarColors.Crimson else CarColors.BorderSubtle
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "إظهار النافذة العائمة تلقائياً عند الخطر فقط",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "يبقى الحارس صامتاً ومخفياً ولا يظهر أو ينبّه إلا عند ارتفاع الحرارة أو ضعف الدينمو أو كود عطل جديد أو قاعدة تنبيه ذكية.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = prefs.floatingHudAutoOnDangerOnly && hasOverlayPermission,
                    onCheckedChange = onToggleDangerOnlyHud,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.TextPrimary,
                        checkedTrackColor = CarColors.Crimson
                    )
                )
            }
        }

        OutlinedButton(
            onClick = onOpenHudCustomizer,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.65f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
        ) {
            Icon(imageVector = CarMindIcons.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("تخصيص النافذة العائمة (الحساسات، الحجم، الشفافية، الموقع)", style = Typography.labelLarge)
        }

        HorizontalDivider(color = CarColors.BorderSubtle)

        // RPM Shift Light
        Text(
            text = "فلاش تبديل النمرة (${CarBidi.isolateLtr("RPM Shift Light")})",
            style = Typography.titleMedium,
            color = CarColors.TextPrimary
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "متى يعمل شريط التبديل",
                style = Typography.labelLarge,
                color = CarColors.TextSecondary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShiftLightActivationMode.entries.forEach { mode ->
                    SettingsChoiceChip(
                        label = mode.titleArabic,
                        selected = prefs.shiftLightActivationMode == mode,
                        onClick = { onAction(CarMindAction.UpdateShiftLightActivationMode(mode)) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RPM التحذير التمهيدي",
                    style = Typography.labelLarge,
                    color = CarColors.TextPrimary
                )
                Text(
                    text = "الافتراضي 4800 RPM",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepperButton(
                    label = CarBidi.isolateLtr("-200"),
                    onClick = {
                        val next = (prefs.shiftLightWarningRpm - 200).coerceIn(
                            CarMindPreferences.MIN_SHIFT_WARNING_RPM,
                            (prefs.shiftLightRedlineRpm - 200).coerceAtLeast(CarMindPreferences.MIN_SHIFT_WARNING_RPM)
                        )
                        onAction(CarMindAction.UpdateShiftLightWarningRpm(next))
                    }
                )
                Text(
                    text = CarBidi.formatInt(prefs.shiftLightWarningRpm),
                    style = CarTypography.NumericMedium,
                    color = CarColors.Amber
                )
                StepperButton(
                    label = CarBidi.isolateLtr("+200"),
                    onClick = {
                        val next = (prefs.shiftLightWarningRpm + 200).coerceIn(
                            CarMindPreferences.MIN_SHIFT_WARNING_RPM,
                            (prefs.shiftLightRedlineRpm - 200).coerceAtLeast(CarMindPreferences.MIN_SHIFT_WARNING_RPM)
                        )
                        onAction(CarMindAction.UpdateShiftLightWarningRpm(next))
                    }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RPM التبديل / الردلاين",
                    style = Typography.labelLarge,
                    color = CarColors.TextPrimary
                )
                Text(
                    text = "الافتراضي 5800 RPM",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepperButton(
                    label = CarBidi.isolateLtr("-200"),
                    onClick = {
                        val next = (prefs.shiftLightRedlineRpm - 200).coerceIn(
                            (prefs.shiftLightWarningRpm + 200).coerceAtMost(CarMindPreferences.MAX_SHIFT_REDLINE_RPM),
                            CarMindPreferences.MAX_SHIFT_REDLINE_RPM
                        )
                        onAction(CarMindAction.UpdateShiftLightRedlineRpm(next))
                    }
                )
                Text(
                    text = CarBidi.formatInt(prefs.shiftLightRedlineRpm),
                    style = CarTypography.NumericMedium,
                    color = CarColors.Crimson
                )
                StepperButton(
                    label = CarBidi.isolateLtr("+200"),
                    onClick = {
                        val next = (prefs.shiftLightRedlineRpm + 200).coerceIn(
                            (prefs.shiftLightWarningRpm + 200).coerceAtMost(CarMindPreferences.MAX_SHIFT_REDLINE_RPM),
                            CarMindPreferences.MAX_SHIFT_REDLINE_RPM
                        )
                        onAction(CarMindAction.UpdateShiftLightRedlineRpm(next))
                    }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "نمط عرض الفلاش",
                style = Typography.labelLarge,
                color = CarColors.TextSecondary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShiftLightDisplayStyle.entries.forEach { style ->
                    SettingsChoiceChip(
                        label = style.titleArabic,
                        selected = prefs.shiftLightDisplayStyle == style,
                        onClick = { onAction(CarMindAction.UpdateShiftLightDisplayStyle(style)) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "لون الوميض عند الردلاين",
                style = Typography.labelLarge,
                color = CarColors.TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShiftLightFlashColor.entries.forEach { fc ->
                    SettingsChoiceChip(
                        label = fc.titleArabic,
                        selected = prefs.shiftLightFlashColor == fc,
                        accentDot = CarThemePresets.parseColorOrDefault(fc.hex, CarColors.Crimson),
                        onClick = { onAction(CarMindAction.UpdateShiftLightFlashColor(fc)) }
                    )
                }
            }
        }

        Surface(
            onClick = { onAction(CarMindAction.UpdateShiftLightAudioEnabled(!prefs.shiftLightAudioEnabled)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (prefs.shiftLightAudioEnabled) CarColors.CyanContainer.copy(alpha = 0.45f) else CarColors.Background,
            border = BorderStroke(
                1.dp,
                if (prefs.shiftLightAudioEnabled) CarColors.Cyan.copy(alpha = 0.6f) else CarColors.BorderSubtle
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "نغمة تنبيه قصيرة عند الوصول للردلاين",
                    style = Typography.bodyMedium,
                    color = CarColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = prefs.shiftLightAudioEnabled,
                    onCheckedChange = { onAction(CarMindAction.UpdateShiftLightAudioEnabled(it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnAccent,
                        checkedTrackColor = CarColors.Cyan
                    )
                )
            }
        }
    }
}

@Composable
private fun ConditionalAlertsSection(
    prefs: CarMindPreferences,
    onAction: (CarMindAction) -> Unit
) {
    val activeCount = remember(prefs.conditionalAlertRules) {
        prefs.conditionalAlertRules.count { it.enabled }
    }
    CollapsibleSettingsSection(
        sectionNumber = 7,
        titleArabic = "التنبيهات الذكية المركّبة",
        badgeLtr = CarBidi.isolateLtr("$activeCount/${prefs.conditionalAlertRules.size}"),
        icon = CarMindIcons.ShieldCheck,
        initiallyExpanded = false
    ) {
        ConditionalAlertRulesPanel(
            rules = prefs.conditionalAlertRules,
            onAction = onAction
        )
    }
}

@Composable
private fun BackupAndTransferSection(
    updateManifestUrl: String,
    otaUpdateState: OtaUpdateState,
    onInstallApk: (String) -> Unit,
    onOpenWifiTransfer: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportPassportPdf: () -> Unit,
    onAction: (CarMindAction) -> Unit
) {
    var manifestUrlInput by rememberSaveable { mutableStateOf(updateManifestUrl) }
    LaunchedEffect(updateManifestUrl) {
        if (manifestUrlInput != updateManifestUrl && manifestUrlInput.isBlank()) {
            manifestUrlInput = updateManifestUrl
        }
    }

    val currentInstalledVersionLabel = remember {
        "الإصدار الحالي: v1.2 (3)"
    }

    CollapsibleSettingsSection(
        sectionNumber = 9,
        titleArabic = "النسخ الاحتياطي والتحديثات",
        badgeLtr = "OTA & JSON",
        icon = CarMindIcons.Share,
        initiallyExpanded = false
    ) {
        // In-App OTA Updater Card
        Surface(
            color = CarColors.Background,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "التحديث التلقائي داخل التطبيق (OTA)",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = CarBidi.isolateLtr(currentInstalledVersionLabel),
                        style = Typography.labelSmall,
                        color = CarColors.Cyan
                    )
                }

                Text(
                    text = "أدخل رابط ملف version.json أو رابط مستودع GitHub Releases للتحقق من وجود إصدار جديد وتحميله وتثبيته مباشرة.",
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary
                )

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = manifestUrlInput,
                        onValueChange = { manifestUrlInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("https://.../version.json") },
                        colors = carTextFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onAction(CarMindAction.UpdateOtaManifestUrl(manifestUrlInput.trim()))
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.TextPrimary)
                    ) {
                        Text("حفظ الرابط", style = Typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            val trimmed = manifestUrlInput.trim()
                            if (trimmed != updateManifestUrl) {
                                onAction(CarMindAction.UpdateOtaManifestUrl(trimmed))
                            }
                            onAction(CarMindAction.CheckForAppUpdate)
                        },
                        enabled = otaUpdateState !is OtaUpdateState.Checking &&
                            otaUpdateState !is OtaUpdateState.Downloading,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        )
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("فحص التحديثات الآن", style = Typography.labelLarge)
                    }
                }

                when (otaUpdateState) {
                    OtaUpdateState.Idle -> Unit
                    OtaUpdateState.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = CarColors.Cyan
                            )
                            Text(
                                text = "جارٍ التحقق من وجود تحديث جديد...",
                                style = Typography.bodyMedium,
                                color = CarColors.Cyan
                            )
                        }
                    }
                    is OtaUpdateState.UpToDate -> {
                        Text(
                            text = "لديك أحدث إصدار حالياً (${CarBidi.isolateLtr("v${otaUpdateState.currentVersionName} • #${otaUpdateState.currentVersionCode}")}).",
                            style = Typography.bodyMedium,
                            color = CarColors.Emerald
                        )
                    }
                    is OtaUpdateState.Available -> {
                        val rel = otaUpdateState.release
                        Surface(
                            color = CarColors.EmeraldContainer.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CarColors.Emerald.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "تحديث جديد متوفر: ${CarBidi.isolateLtr("v${rel.versionName} (${rel.versionCode})")}",
                                    style = Typography.titleMedium,
                                    color = CarColors.Emerald
                                )
                                if (rel.releaseNotes.isNotBlank()) {
                                    Text(
                                        text = rel.releaseNotes,
                                        style = Typography.bodyMedium,
                                        color = CarColors.TextPrimary
                                    )
                                }
                                Button(
                                    onClick = { onAction(CarMindAction.StartOtaDownload(rel)) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CarColors.Emerald,
                                        contentColor = CarColors.OnEmerald
                                    )
                                ) {
                                    Text("تحميل التحديث الآن", style = Typography.titleMedium)
                                }
                            }
                        }
                    }
                    is OtaUpdateState.Downloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "جارٍ تحميل ${CarBidi.isolateLtr("v${otaUpdateState.release.versionName}")}...",
                                    style = Typography.labelLarge,
                                    color = CarColors.Cyan
                                )
                                Text(
                                    text = CarBidi.isolateLtr("${otaUpdateState.progressPercent}%"),
                                    style = CarTypography.NumericSmall,
                                    color = CarColors.Cyan
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (otaUpdateState.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = CarColors.Cyan,
                                trackColor = CarColors.SurfaceElevated
                            )
                            OutlinedButton(
                                onClick = { onAction(CarMindAction.CancelOtaOperation) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 46.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
                            ) {
                                Text("إلغاء التحميل", style = Typography.labelLarge)
                            }
                        }
                    }
                    is OtaUpdateState.ReadyToInstall -> {
                        Button(
                            onClick = { onInstallApk(otaUpdateState.apkFilePath) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarColors.Emerald,
                                contentColor = CarColors.OnEmerald
                            )
                        ) {
                            Icon(
                                imageVector = CarMindIcons.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تثبيت التحديث ${CarBidi.isolateLtr("v${otaUpdateState.release.versionName}")}",
                                style = Typography.titleMedium
                            )
                        }
                    }
                    is OtaUpdateState.Error -> {
                        Surface(
                            color = CarColors.Crimson.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = otaUpdateState.messageArabic,
                                    style = Typography.bodyMedium,
                                    color = Color(0xFFFF6B81)
                                )
                                OutlinedButton(
                                    onClick = { onAction(CarMindAction.DismissOtaError) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CarColors.Border)
                                ) {
                                    Text("إغلاق الرسالة", style = Typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = CarColors.BorderSubtle)

        Text(
            text = "انقل النسخة الاحتياطية الكاملة وجواز صحة السيارة بسرعة إلى جوالك بدون كابل عبر نقطة اتصال الجوال، أو احفظها محلياً بملف JSON.",
            style = Typography.bodyMedium,
            color = CarColors.TextSecondary
        )

        Button(
            onClick = onOpenWifiTransfer,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CarColors.Emerald,
                contentColor = CarColors.OnEmerald
            )
        ) {
            Icon(imageVector = CarMindIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("نقل سريع للجوال عبر Wi-Fi 📡", style = Typography.titleMedium)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onExportJson,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
            ) {
                Text("تصدير JSON", style = Typography.labelLarge)
            }

            OutlinedButton(
                onClick = onImportJson,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Amber)
            ) {
                Text("استيراد JSON", style = Typography.labelLarge)
            }
        }

        OutlinedButton(
            onClick = onExportPassportPdf,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CarColors.Border),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.TextPrimary)
        ) {
            Icon(imageVector = CarMindIcons.PdfDocument, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("تصدير جواز صحة السيارة (PDF) 📄", style = Typography.labelLarge)
        }
    }
}

@Composable
private fun carTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = CarColors.Background,
    unfocusedContainerColor = CarColors.Background,
    focusedBorderColor = CarColors.Cyan,
    unfocusedBorderColor = CarColors.Border,
    focusedTextColor = CarColors.TextPrimary,
    unfocusedTextColor = CarColors.TextPrimary,
    focusedLabelColor = CarColors.Cyan,
    unfocusedLabelColor = CarColors.TextSecondary,
    cursorColor = CarColors.Cyan
)

private const val MAX_BACKUP_IMPORT_BYTES = 2 * 1024 * 1024

private fun readBoundedUtf8Text(input: java.io.InputStream, maxBytes: Int): String? {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        total += read
        if (total > maxBytes) return null
        out.write(buffer, 0, read)
    }
    return out.toString(Charsets.UTF_8.name())
}
