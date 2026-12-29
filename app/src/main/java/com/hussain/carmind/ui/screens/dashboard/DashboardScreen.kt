package com.hussain.carmind.ui.screens.dashboard

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.hussain.carmind.data.obd.ObdPermissions
import com.hussain.carmind.ui.common.ConditionalAlertsManagerDialog
import com.hussain.carmind.ui.common.FloatingHudSettingsDialog
import com.hussain.carmind.ui.common.OverlayPermissionExplanationDialog
import com.hussain.carmind.ui.common.SmartWarmUpBanner
import com.hussain.carmind.ui.common.SportModeTopBarStrip
import com.hussain.carmind.ui.common.ThemeStudioDialog
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.CarThemePresets
import com.hussain.carmind.ui.theme.LocalCarColorPalette

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as lazyListItemsIndexed
import kotlin.math.roundToInt
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.data.dashboard.ThemeStylePackage
import com.hussain.carmind.domain.dashboard.CustomDashboardPreset
import com.hussain.carmind.domain.dashboard.DashboardLayoutStyle
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetStyle
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.SilentDtcBadgeState
import com.hussain.carmind.ui.theme.LocalAdapterStandby
import com.hussain.carmind.ui.theme.LocalGaugeSmoothness
import com.hussain.carmind.ui.theme.LocalGlobalDynamicColorMorphing
import androidx.compose.runtime.CompositionLocalProvider
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.CarOverflowMenuButton
import com.hussain.carmind.ui.common.CarOverflowMenuItem
import com.hussain.carmind.ui.common.ObdErrorArabicMapper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.DiagnosticsTab
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.state.TelemetrySeverity
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import androidx.compose.foundation.layout.fillMaxHeight
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Fully customizable multi-page Automotive Dashboard:
 * - Unlimited HorizontalPager pages with `1/2` indicator, `<<` `>>` navigation, & page management
 * - Adaptive Smart Grid (3 cols portrait phone / 4 cols landscape head unit) with Span 2 support
 * - HUD horizontal mirror mode (`scaleX = -1f`) + Quick Global Dashboard Settings
 * - 60fps Compose Canvas renderers for all 7 widget styles with Infocar alerts & Min/Max/Avg
 * - Long-press / Edit Mode clean Arabic action menu & Advanced Sticky-Preview Widget Editor
 */
@Composable
fun DashboardScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val config = uiState.dashboardConfig
    val pages = config.pages
    val globalSettings = config.globalSettings
    val activePalette = LocalCarColorPalette.current
    val dashboardBg = remember(globalSettings.backgroundColorHex, activePalette) {
        resolveDashboardBackgroundColor(globalSettings.backgroundColorHex, activePalette)
    }
    val activeAppAccent = CarColors.Cyan
    val globalAccent = remember(
        globalSettings.globalAccentColorHex,
        uiState.sportMode.isActive,
        activePalette,
        activeAppAccent
    ) {
        when {
            uiState.sportMode.isActive -> CarColors.Crimson
            activePalette.isSunlightBoost -> activeAppAccent
            globalSettings.globalAccentColorHex.equals(CarThemePresets.DEFAULT_ACCENT_HEX, ignoreCase = true) ->
                activeAppAccent
            else -> resolveWidgetAccentColor(globalSettings.globalAccentColorHex, dashboardBg, activePalette)
        }
    }

    val rawValues = remember(uiState.telemetry, uiState.derived) {
        SensorCatalog.extractRawValues(uiState.telemetry, uiState.derived)
    }
    val rawValuesState = rememberUpdatedState(rawValues)
    val rawHistoryState = rememberUpdatedState(uiState.sensorRawHistory)
    val widgetStatsState = rememberUpdatedState(uiState.widgetStats)
    val responsePingMsState = rememberUpdatedState(uiState.telemetry.responsePingMs)
    val latestActivePageId by rememberUpdatedState(config.activePageId)

    val activePageIndexFromConfig = remember(pages, config.activePageId) {
        pages.indexOfFirst { it.id == config.activePageId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = activePageIndexFromConfig.coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
        pageCount = { pages.size.coerceAtLeast(1) }
    )
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    // Sync ViewModel activePageId -> HorizontalPager
    LaunchedEffect(activePageIndexFromConfig, pages.size) {
        if (pages.isNotEmpty() && activePageIndexFromConfig in pages.indices) {
            if (pagerState.currentPage != activePageIndexFromConfig && !pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage(activePageIndexFromConfig)
            }
        }
    }

    // Sync HorizontalPager 1-finger swipe -> ViewModel activePageId
    LaunchedEffect(pagerState, pages) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                if (settled in pages.indices) {
                    val settledId = pages[settled].id
                    if (settledId != latestActivePageId) {
                        onAction(CarMindAction.SelectDashboardPage(settledId))
                    }
                }
            }
    }

    // Interactive Dashboard Modal States
    var isEditMode by remember { mutableStateOf(false) }
    var swapSourcePageId by remember { mutableStateOf<String?>(null) }
    var swapSourceWidgetId by remember { mutableStateOf<String?>(null) }

    var quickEditTarget by remember { mutableStateOf<Pair<String, WidgetConfig>?>(null) }
    var pendingEditorTarget by remember { mutableStateOf<Pair<String, WidgetConfig>?>(null) }
    var actionMenuTarget by remember { mutableStateOf<Pair<String, WidgetConfig>?>(null) }
    var editorTarget by remember { mutableStateOf<Pair<String, WidgetConfig>?>(null) }

    LaunchedEffect(quickEditTarget, pendingEditorTarget) {
        if (quickEditTarget == null && pendingEditorTarget != null) {
            kotlinx.coroutines.yield()
            editorTarget = pendingEditorTarget
            pendingEditorTarget = null
        }
    }
    var sensorChangeTarget by remember { mutableStateOf<Pair<String, WidgetConfig>?>(null) }
    var displayStyleTarget by remember { mutableStateOf<Pair<String, WidgetConfig>?>(null) }
    var renameTarget by remember { mutableStateOf<Pair<String, WidgetConfig>?>(null) }
    var copyStyleTarget by remember { mutableStateOf<Pair<String, WidgetConfig>?>(null) }

    var pendingAddSensorPageId by remember { mutableStateOf<String?>(null) }
    var pendingAddStyleChoice by remember { mutableStateOf<Pair<String, String>?>(null) } // (pageId, sensorId)

    var showPageManager by remember { mutableStateOf(false) }
    var pageEditTarget by remember { mutableStateOf<Pair<Boolean, DashboardPage?>?>(null) } // (isNew, page)
    var showGlobalSettings by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showHealthAnomaliesDialog by remember { mutableStateOf(false) }
    var showFloatingHudSettings by remember { mutableStateOf(false) }
    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var showConditionalAlertsDialog by remember { mutableStateOf(false) }
    var showThemeStudioDialog by remember { mutableStateOf(false) }
    var formatPainterTarget by remember { mutableStateOf<Pair<String, WidgetConfig>?>(null) }
    var showGlobalStyleApply by remember { mutableStateOf(false) }
    var savePresetTargetPage by remember { mutableStateOf<DashboardPage?>(null) }
    var renamePresetTarget by remember { mutableStateOf<CustomDashboardPreset?>(null) }
    var showThemeShareDialog by remember { mutableStateOf(false) }

    val dashboardContext = androidx.compose.ui.platform.LocalContext.current
    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (ObdPermissions.hasOverlayPermission(dashboardContext)) {
            onAction(CarMindAction.SetFloatingHudEnabled(true))
        }
    }
    val toggleFloatingHudAction: () -> Unit = {
        if (uiState.preferences.floatingHudEnabled) {
            onAction(CarMindAction.SetFloatingHudEnabled(false))
        } else if (ObdPermissions.hasOverlayPermission(dashboardContext)) {
            onAction(CarMindAction.SetFloatingHudEnabled(true))
        } else {
            showOverlayPermissionDialog = true
        }
    }

    val isEditingOverlayOpen = editorTarget != null ||
        pendingEditorTarget != null ||
        quickEditTarget != null ||
        showGlobalSettings ||
        actionMenuTarget != null ||
        sensorChangeTarget != null ||
        displayStyleTarget != null ||
        renameTarget != null ||
        copyStyleTarget != null ||
        showPageManager ||
        pageEditTarget != null ||
        showFloatingHudSettings ||
        showOverlayPermissionDialog ||
        showConditionalAlertsDialog ||
        formatPainterTarget != null ||
        showGlobalStyleApply ||
        savePresetTargetPage != null ||
        renamePresetTarget != null ||
        showThemeShareDialog

    LaunchedEffect(isEditingOverlayOpen) {
        onAction(CarMindAction.SetEditingUiOpen(isEditingOverlayOpen))
    }
    DisposableEffect(Unit) {
        onDispose { onAction(CarMindAction.SetEditingUiOpen(false)) }
    }

    val currentPageIndex = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val currentPage = pages.getOrNull(currentPageIndex)

    // Keep swap mode clean if user swipes page
    LaunchedEffect(currentPage?.id) {
        if (swapSourcePageId != null && swapSourcePageId != currentPage?.id) {
            swapSourcePageId = null
            swapSourceWidgetId = null
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(dashboardBg)
    ) {
        val isShortLandscape = maxHeight < 500.dp
        val isFullscreen = uiState.isFullscreenMode

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (isShortLandscape) 4.dp else 6.dp)
        ) {
            if (!isFullscreen) {
                UnifiedDashboardTopBar(
                    uiState = uiState,
                    currentPageIndex = currentPageIndex,
                    totalPages = pages.size,
                    currentPage = currentPage,
                    hudModeEnabled = globalSettings.hudModeEnabled,
                    isEditMode = isEditMode,
                    isAlertsMuted = uiState.isAlertsMuted,
                    isFullscreen = isFullscreen,
                    accentColor = globalAccent,
                    sunlightBoostActive = uiState.preferences.sunlightBoostActive,
                    onPrevPage = {
                        if (currentPageIndex > 0) {
                            coroutineScope.launch { pagerState.animateScrollToPage(currentPageIndex - 1) }
                        }
                    },
                    onNextPage = {
                        if (currentPageIndex < pages.lastIndex) {
                            coroutineScope.launch { pagerState.animateScrollToPage(currentPageIndex + 1) }
                        }
                    },
                    onCycleColumns = { nextCols ->
                        onAction(CarMindAction.UpdateCurrentDashboardPageColumns(nextCols))
                    },
                    onSwapTwinDials = {
                        currentPage?.let { onAction(CarMindAction.SwapTwinDialPositions(it.id)) }
                    },
                    onEditCurrentPage = {
                        currentPage?.let { pageEditTarget = false to it }
                    },
                    onToggleSunlightBoost = { onAction(CarMindAction.ToggleSunlightBoost) },
                    onToggleHud = { onAction(CarMindAction.ToggleHudMode) },
                    onToggleFullscreen = { onAction(CarMindAction.ToggleFullscreenMode) },
                    onToggleEditMode = {
                        isEditMode = !isEditMode
                        if (!isEditMode) {
                            swapSourcePageId = null
                            swapSourceWidgetId = null
                        }
                    },
                    onAddWidget = { currentPage?.let { pendingAddSensorPageId = it.id } },
                    onOpenThemeStudio = { showThemeStudioDialog = true },
                    onToggleSportMode = { onAction(CarMindAction.ToggleSportMode) },
                    onToggleFloatingHud = toggleFloatingHudAction,
                    onOpenFloatingHudSettings = { showFloatingHudSettings = true },
                    onOpenConditionalAlerts = { showConditionalAlertsDialog = true },
                    onOpenPageManager = { showPageManager = true },
                    onOpenGlobalSettings = { showGlobalSettings = true },
                    onOpenGlobalStyleApply = { showGlobalStyleApply = true },
                    onUndoGlobalStyle = { onAction(CarMindAction.UndoGlobalStyleBatch) },
                    onDuplicateCurrentPage = {
                        currentPage?.let { onAction(CarMindAction.DuplicateDashboardPage(it.id)) }
                    },
                    onSaveCurrentPageAsPreset = {
                        currentPage?.let { savePresetTargetPage = it }
                    },
                    onOpenThemeShare = { showThemeShareDialog = true },
                    onResetStats = { onAction(CarMindAction.ResetWidgetStats(null)) },
                    onToggleMute = { onAction(CarMindAction.ToggleAlertsMuted) },
                    onOpenHelp = { showHelpDialog = true },
                    onHealthBadgeClick = { showHealthAnomaliesDialog = true },
                    onAction = onAction,
                    modifier = Modifier.padding(
                        start = if (isShortLandscape) 8.dp else 10.dp,
                        end = if (isShortLandscape) 8.dp else 10.dp,
                        top = if (isShortLandscape) 4.dp else 6.dp
                    )
                )
            }

            if (uiState.sportMode.isActive) {
                SportModeTopBarStrip(
                    sportMode = uiState.sportMode,
                    onResetPeaks = { onAction(CarMindAction.ResetSportModePeaks) },
                    onStopSportMode = { onAction(CarMindAction.ToggleSportMode) }
                )
            }

            if (!isFullscreen) {
                SmartWarmUpBanner(warmUp = uiState.warmUpBanner)
            }

            // Active Swap/Move Banner
            if (swapSourceWidgetId != null) {
                Surface(
                    color = CarColors.AmberContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Amber)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "وضع النقل: اضغط على الخانة المراد التبديل معها",
                            style = Typography.labelLarge,
                            color = CarColors.Amber,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            swapSourcePageId = null
                            swapSourceWidgetId = null
                        }) {
                            Text("إلغاء", color = CarColors.TextPrimary, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // HUD Banner (un-mirrored so user can always read/exit easily)
            if (globalSettings.hudModeEnabled && !isFullscreen) {
                Surface(
                    onClick = { onAction(CarMindAction.ToggleHudMode) },
                    color = globalAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, globalAccent.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "وضع HUD نشط — اللوحة معكوسة أفقياً للانعكاس على الزجاج",
                            style = Typography.labelMedium,
                            color = globalAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "إيقاف",
                            style = Typography.labelLarge,
                            color = CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // HorizontalPager Multi-Page Canvas (Mirrored horizontally when HUD Mode is ON)
            CompositionLocalProvider(
                LocalGaugeSmoothness provides globalSettings.gaugeSmoothness,
                LocalGlobalDynamicColorMorphing provides globalSettings.globalDynamicColorMorphing,
                LocalAdapterStandby provides uiState.isAdapterStandby
            ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .graphicsLayer {
                        scaleX = if (globalSettings.hudModeEnabled) -1f else 1f
                    }
            ) {
                if (pages.isNotEmpty()) {
                    HorizontalPager(
                        state = pagerState,
                        key = { index -> pages.getOrNull(index)?.id ?: "empty_$index" },
                        modifier = Modifier.fillMaxSize()
                    ) { pageIndex ->
                        val page = pages.getOrNull(pageIndex) ?: return@HorizontalPager
                        val outerPadH = if (page.layoutStyle == DashboardLayoutStyle.FULL_BLEED_WALL) {
                            0.dp
                        } else {
                            globalSettings.safeMarginHorizontalDp.coerceIn(0, 24).dp
                        }
                        val outerPadV = if (page.layoutStyle == DashboardLayoutStyle.FULL_BLEED_WALL) {
                            0.dp
                        } else {
                            globalSettings.safeMarginVerticalDp.coerceIn(0, 24).dp
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = outerPadH, vertical = outerPadV)
                        ) {
                            DashboardPageGrid(
                                page = page,
                                gridSpacingDp = globalSettings.gridSpacingDp,
                                autoFitScreenHeight = globalSettings.autoFitScreenHeight,
                                isShortLandscape = isShortLandscape,
                                accentColor = globalAccent,
                                surfaceTexture = uiState.preferences.surfaceTexture,
                                rawValuesState = rawValuesState,
                                rawHistoryState = rawHistoryState,
                                statsState = widgetStatsState,
                                responsePingMsState = responsePingMsState,
                                unsupportedSensorIds = uiState.unsupportedSensorIds,
                                isConnected = uiState.isConnected,
                                isEditMode = isEditMode,
                                swapSourceWidgetId = if (swapSourcePageId == page.id) swapSourceWidgetId else null,
                                onWidgetClick = { widgetIndex, widget ->
                                    when {
                                        swapSourcePageId == page.id && swapSourceWidgetId != null -> {
                                            val sourceIdx = page.widgets.indexOfFirst { it.id == swapSourceWidgetId }
                                            if (sourceIdx >= 0 && sourceIdx != widgetIndex) {
                                                onAction(
                                                    CarMindAction.SwapDashboardWidgets(
                                                        pageId = page.id,
                                                        firstIndex = sourceIdx,
                                                        secondIndex = widgetIndex
                                                    )
                                                )
                                            }
                                            swapSourcePageId = null
                                            swapSourceWidgetId = null
                                        }

                                        isEditMode -> {
                                            actionMenuTarget = page.id to widget
                                        }
                                    }
                                },
                                onWidgetLongClick = { widget ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    quickEditTarget = page.id to widget
                                },
                                onAddWidgetClick = {
                                    pendingAddSensorPageId = page.id
                                }
                            )
                        }
                    }
                }
            }
            }
        }

        // Floating semi-transparent exit button in Fullscreen Focus Mode
        if (isFullscreen) {
            Surface(
                onClick = { onAction(CarMindAction.ToggleFullscreenMode) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                shape = RoundedCornerShape(14.dp),
                color = CarColors.SurfaceElevated.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, globalAccent.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.FullscreenExit,
                        contentDescription = "خروج من ملء الشاشة",
                        tint = globalAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "خروج",
                        style = Typography.labelMedium,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    // =========================================================================
    // Dialogs & Sheets Wiring
    // =========================================================================

    // 0. Long-Press Quick Edit ModalBottomSheet (v1.1 Instant In-Place Customization)
    quickEditTarget?.let { (pageId, widget) ->
        val page = pages.firstOrNull { it.id == pageId }
        if (page != null) {
            WidgetQuickEditBottomSheet(
                widget = widget,
                page = page,
                rawValue = rawValues[widget.sensorId],
                stats = uiState.widgetStats[widget.id],
                rawHistory = uiState.sensorRawHistory[widget.sensorId].orEmpty(),
                isConnected = uiState.isConnected,
                pingMs = uiState.telemetry.responsePingMs,
                surfaceTexture = uiState.preferences.surfaceTexture,
                onDismiss = { quickEditTarget = null },
                onSaveWidget = { updated ->
                    onAction(CarMindAction.UpdateDashboardWidget(pageId, updated))
                },
                onApplyToWholePage = { updated ->
                    onAction(CarMindAction.ApplyWidgetQuickStyleToPage(pageId, updated))
                },
                onOpenAdvancedEditor = { updated ->
                    quickEditTarget = null
                    pendingEditorTarget = pageId to updated
                },
                onOpenFormatPainter = { updated ->
                    onAction(CarMindAction.UpdateDashboardWidget(pageId, updated))
                    quickEditTarget = null
                    formatPainterTarget = pageId to updated
                },
                onChangeSensor = {
                    quickEditTarget = null
                    sensorChangeTarget = pageId to widget
                },
                onStartMoveOrSwap = {
                    quickEditTarget = null
                    swapSourcePageId = pageId
                    swapSourceWidgetId = widget.id
                },
                onDeleteWidget = {
                    quickEditTarget = null
                    onAction(CarMindAction.DeleteDashboardWidget(pageId, widget.id))
                }
            )
        }
    }

    // 1. Long-Press / Edit Mode Action Menu (All 8 Requested Actions)
    actionMenuTarget?.let { (pageId, widget) ->
        val page = pages.firstOrNull { it.id == pageId }
        if (page != null) {
            WidgetActionMenuDialog(
                widget = widget,
                page = page,
                onDismiss = { actionMenuTarget = null },
                onCustomizeWidget = {
                    actionMenuTarget = null
                    editorTarget = pageId to widget
                },
                onChangeSensor = {
                    actionMenuTarget = null
                    sensorChangeTarget = pageId to widget
                },
                onChangeDisplayStyle = {
                    actionMenuTarget = null
                    displayStyleTarget = pageId to widget
                },
                onToggleColSpan = {
                    actionMenuTarget = null
                    val nextSpan = if (widget.normalizedColSpan == 2) 1 else 2
                    onAction(
                        CarMindAction.UpdateDashboardWidget(
                            pageId = pageId,
                            widget = widget.copy(colSpan = nextSpan)
                        )
                    )
                },
                onStartMoveOrSwap = {
                    actionMenuTarget = null
                    swapSourcePageId = pageId
                    swapSourceWidgetId = widget.id
                },
                onRenameWidget = {
                    actionMenuTarget = null
                    renameTarget = pageId to widget
                },
                onCopyStyle = {
                    actionMenuTarget = null
                    formatPainterTarget = pageId to widget
                },
                onOpenPageSettings = {
                    actionMenuTarget = null
                    pageEditTarget = false to page
                },
                onDeleteWidget = {
                    actionMenuTarget = null
                    onAction(CarMindAction.DeleteDashboardWidget(pageId, widget.id))
                }
            )
        }
    }

    // 2. Advanced Widget Editor (Sticky Live Preview)
    editorTarget?.let { (pageId, widget) ->
        AdvancedWidgetEditorDialog(
            initialWidget = widget,
            rawValues = rawValues,
            rawHistoryBySensor = uiState.sensorRawHistory,
            statsMap = uiState.widgetStats,
            isConnected = uiState.isConnected,
            onDismiss = { editorTarget = null },
            onSave = { updated ->
                onAction(CarMindAction.UpdateDashboardWidget(pageId, updated))
                editorTarget = null
            },
            onCopyStyle = { updated, scope, includeDisplay ->
                onAction(CarMindAction.UpdateDashboardWidget(pageId, updated))
                onAction(
                    CarMindAction.CopyWidgetStyleByScope(
                        sourcePageId = pageId,
                        sourceWidgetId = updated.id,
                        scope = scope,
                        includeDisplayStyle = includeDisplay
                    )
                )
                editorTarget = null
            },
            onOpenFormatPainter = { updated ->
                onAction(CarMindAction.UpdateDashboardWidget(pageId, updated))
                editorTarget = null
                formatPainterTarget = pageId to updated
            },
            onResetStats = { widgetId ->
                onAction(CarMindAction.ResetWidgetStats(widgetId))
            },
            onPreviewTone = { tone ->
                onAction(CarMindAction.PreviewAlertTone(tone))
            }
        )
    }

    // 3. Change Sensor Dialog
    sensorChangeTarget?.let { (pageId, widget) ->
        SensorPickerDialog(
            currentSensorId = widget.sensorId,
            rawValues = rawValues,
            isConnected = uiState.isConnected,
            showResetDefaultsOption = true,
            onDismiss = { sensorChangeTarget = null },
            onSelectSensor = { newSensorId, applyDefaults ->
                onAction(
                    CarMindAction.ChangeWidgetSensor(
                        pageId = pageId,
                        widgetId = widget.id,
                        newSensorId = newSensorId,
                        applySensorDefaults = applyDefaults
                    )
                )
                sensorChangeTarget = null
            }
        )
    }

    // 4. Change Display Style Visual Picker
    displayStyleTarget?.let { (pageId, widget) ->
        DisplayStylePickerDialog(
            currentStyle = widget.style.displayStyle,
            accentColorHex = widget.style.gaugeAccentColorHex,
            onDismiss = { displayStyleTarget = null },
            onSelectStyle = { newDisplayStyle ->
                onAction(
                    CarMindAction.ChangeWidgetDisplayStyle(
                        pageId = pageId,
                        widgetId = widget.id,
                        displayStyle = newDisplayStyle
                    )
                )
                displayStyleTarget = null
            }
        )
    }

    // 5. Rename Dialog
    renameTarget?.let { (pageId, widget) ->
        WidgetRenameDialog(
            widget = widget,
            onDismiss = { renameTarget = null },
            onSave = { customTitle, customUnit ->
                onAction(
                    CarMindAction.UpdateDashboardWidget(
                        pageId = pageId,
                        widget = widget.copy(
                            customTitle = customTitle,
                            customUnit = customUnit
                        )
                    )
                )
                renameTarget = null
            }
        )
    }

    // 6. Copy Style Scope Dialog
    copyStyleTarget?.let { (pageId, widget) ->
        CopyStyleScopeDialog(
            sourceWidget = widget,
            onDismiss = { copyStyleTarget = null },
            onConfirmCopy = { scope, includeDisplay ->
                onAction(
                    CarMindAction.CopyWidgetStyleByScope(
                        sourcePageId = pageId,
                        sourceWidgetId = widget.id,
                        scope = scope,
                        includeDisplayStyle = includeDisplay
                    )
                )
                copyStyleTarget = null
            }
        )
    }

    // 7. Add New Widget Flow (Step A: Sensor -> Step B: Display Style)
    pendingAddSensorPageId?.let { pageId ->
        SensorPickerDialog(
            currentSensorId = null,
            rawValues = rawValues,
            isConnected = uiState.isConnected,
            showResetDefaultsOption = false,
            onDismiss = { pendingAddSensorPageId = null },
            onSelectSensor = { sensorId, _ ->
                pendingAddSensorPageId = null
                pendingAddStyleChoice = pageId to sensorId
            }
        )
    }

    pendingAddStyleChoice?.let { (pageId, sensorId) ->
        DisplayStylePickerDialog(
            currentStyle = WidgetDisplayStyle.CLASSIC_DIAL,
            accentColorHex = globalSettings.globalAccentColorHex,
            onDismiss = { pendingAddStyleChoice = null },
            onSelectStyle = { displayStyle ->
                val newWidget = SensorCatalog.createDefaultWidgetConfig(
                    sensorId = sensorId,
                    displayStyle = displayStyle,
                    globalAccentColorHex = globalSettings.globalAccentColorHex,
                    titleSizeSp = globalSettings.globalTitleSizeSp,
                    valueSizeSp = globalSettings.globalValueSizeSp,
                    unitSizeSp = globalSettings.globalUnitSizeSp
                )
                onAction(CarMindAction.AddDashboardWidget(pageId, newWidget))
                pendingAddStyleChoice = null
            }
        )
    }

    // 8. Page Manager & Page Edit Dialogs
    if (showPageManager) {
        PageManagerDialog(
            config = config,
            onDismiss = { showPageManager = false },
            onSelectPage = { pageId ->
                onAction(CarMindAction.SelectDashboardPage(pageId))
            },
            onAddPage = {
                showPageManager = false
                pageEditTarget = true to null
            },
            onEditPage = { page ->
                showPageManager = false
                pageEditTarget = false to page
            },
            onDeletePage = { pageId ->
                onAction(CarMindAction.DeleteDashboardPage(pageId))
            },
            onDuplicatePage = { pageId ->
                onAction(CarMindAction.DuplicateDashboardPage(pageId))
            },
            onSavePageAsPreset = { page ->
                showPageManager = false
                savePresetTargetPage = page
            },
            onOpenThemeShare = {
                showPageManager = false
                showThemeShareDialog = true
            }
        )
    }

    pageEditTarget?.let { (isNew, existingPage) ->
        PageEditDialog(
            existingPage = if (isNew) null else existingPage,
            canDelete = pages.size > 1,
            onDismiss = { pageEditTarget = null },
            onSelectTemplate = if (isNew) {
                { templateId ->
                    onAction(CarMindAction.AddDashboardPageFromTemplate(templateId))
                    pageEditTarget = null
                }
            } else {
                null
            },
            customPresets = uiState.preferences.customDashboardPresets,
            onSelectCustomPreset = if (isNew) {
                { presetId ->
                    onAction(CarMindAction.ApplyCustomDashboardPreset(presetId))
                    pageEditTarget = null
                }
            } else null,
            onRenameCustomPreset = { preset ->
                renamePresetTarget = preset
            },
            onDeleteCustomPreset = { presetId ->
                onAction(CarMindAction.DeleteCustomDashboardPreset(presetId))
            },
            onSave = { title, rows, cols, autoCols, layoutStyle, twinDialSwapped ->
                if (isNew || existingPage == null) {
                    onAction(
                        CarMindAction.AddDashboardPage(
                            title = title,
                            rows = rows,
                            columns = cols,
                            autoColumns = autoCols,
                            layoutStyle = layoutStyle,
                            twinDialSwapped = twinDialSwapped
                        )
                    )
                } else {
                    onAction(
                        CarMindAction.UpdateDashboardPage(
                            pageId = existingPage.id,
                            title = title,
                            rows = rows,
                            columns = cols,
                            autoColumns = autoCols,
                            layoutStyle = layoutStyle,
                            twinDialSwapped = twinDialSwapped
                        )
                    )
                }
                pageEditTarget = null
            },
            onDelete = if (!isNew && existingPage != null && pages.size > 1) {
                {
                    onAction(CarMindAction.DeleteDashboardPage(existingPage.id))
                    pageEditTarget = null
                }
            } else null
        )
    }

    // 9. Quick Global Dashboard Settings Dialog
    if (showGlobalSettings) {
        GlobalDashboardSettingsDialog(
            settings = globalSettings,
            appThemeHex = uiState.preferences.themeAccentColorHex,
            onSelectAppThemeHex = { hex ->
                onAction(CarMindAction.UpdateThemeAccentColorHex(hex))
            },
            surfaceTexture = uiState.preferences.surfaceTexture,
            onSelectSurfaceTexture = { tex ->
                onAction(CarMindAction.UpdateSurfaceTexture(tex))
            },
            onDismiss = { showGlobalSettings = false },
            onUpdateSettings = { updated ->
                onAction(CarMindAction.UpdateDashboardGlobalSettings(updated))
            },
            onApplyAppearanceToWidgets = { accentHex, titleSp, valueSp, unitSp ->
                onAction(
                    CarMindAction.ApplyGlobalAppearance(
                        accentColorHex = accentHex,
                        titleSizeSp = titleSp,
                        valueSizeSp = valueSp,
                        unitSizeSp = unitSp
                    )
                )
            },
            onResetDefaults = {
                onAction(CarMindAction.ResetDashboardToDefaults)
            },
            onOpenGlobalStyleApply = {
                showGlobalStyleApply = true
            }
        )
    }

    formatPainterTarget?.let { (sourcePageId, sourceWidget) ->
        val targetPage = pages.firstOrNull { it.id == sourcePageId }
        if (targetPage != null) {
            WidgetFormatPainterDialog(
                sourceWidget = sourceWidget,
                currentPage = targetPage,
                onDismiss = { formatPainterTarget = null },
                onApply = { flags, targetIds, applyAllPages ->
                    onAction(
                        CarMindAction.ApplyWidgetFormatPainter(
                            sourcePageId = sourcePageId,
                            sourceWidget = sourceWidget,
                            flags = flags,
                            targetPageId = sourcePageId,
                            targetWidgetIds = targetIds,
                            applyToAllPages = applyAllPages
                        )
                    )
                    formatPainterTarget = null
                }
            )
        }
    }

    if (showGlobalStyleApply) {
        GlobalStyleApplyDialog(
            currentAppFontStyle = uiState.preferences.appFontStyle,
            canUndo = uiState.canUndoGlobalStyle,
            onDismiss = { showGlobalStyleApply = false },
            onApply = { req ->
                onAction(CarMindAction.ApplyGlobalStyleBatch(req))
            },
            onUndo = {
                onAction(CarMindAction.UndoGlobalStyleBatch)
            }
        )
    }

    savePresetTargetPage?.let { pageToSave ->
        SaveCustomPresetDialog(
            defaultName = pageToSave.title,
            onDismiss = { savePresetTargetPage = null },
            onConfirmSave = { name ->
                onAction(CarMindAction.SavePageAsCustomPreset(pageToSave.id, name))
                savePresetTargetPage = null
            }
        )
    }

    renamePresetTarget?.let { preset ->
        RenameCustomPresetDialog(
            currentName = preset.name,
            onDismiss = { renamePresetTarget = null },
            onConfirmRename = { newName ->
                onAction(CarMindAction.RenameCustomDashboardPreset(preset.id, newName))
                renamePresetTarget = null
            }
        )
    }

    if (showThemeShareDialog) {
        val themeOnlyPkg = ThemeStylePackage(
            packageName = currentPage?.title ?: "ثيم CarMind",
            selectedThemeId = uiState.preferences.selectedThemeId,
            customThemeConfig = uiState.preferences.customThemeConfig,
            appFontStyle = uiState.preferences.appFontStyle,
            surfaceTexture = uiState.preferences.surfaceTexture,
            gaugeSmoothness = globalSettings.gaugeSmoothness,
            gridSpacingDp = globalSettings.gridSpacingDp,
            safeMarginHorizontalDp = globalSettings.safeMarginHorizontalDp,
            safeMarginVerticalDp = globalSettings.safeMarginVerticalDp,
            page = null
        )
        val fullPkg = themeOnlyPkg.copy(page = currentPage)
        ThemeStyleShareDialog(
            themeAndGlobalPackage = themeOnlyPkg,
            fullPageAndThemePackage = fullPkg,
            onDismiss = { showThemeShareDialog = false },
            onImportPayload = { raw, importPage, importTheme ->
                onAction(CarMindAction.ImportThemeStylePackage(raw, importPage, importTheme))
            },
            onShowNotice = { msg -> onAction(CarMindAction.ShowNotice(msg)) }
        )
    }

    if (showOverlayPermissionDialog) {
        OverlayPermissionExplanationDialog(
            onConfirmOpenSettings = {
                showOverlayPermissionDialog = false
                overlayPermissionLauncher.launch(
                    ObdPermissions.createOverlayPermissionIntent(dashboardContext)
                )
            },
            onDismiss = { showOverlayPermissionDialog = false }
        )
    }

    if (showFloatingHudSettings) {
        FloatingHudSettingsDialog(
            prefs = uiState.preferences,
            isShowing = uiState.isFloatingHudShowing,
            hasOverlayPermission = ObdPermissions.hasOverlayPermission(dashboardContext),
            onRequestPermission = {
                showFloatingHudSettings = false
                showOverlayPermissionDialog = true
            },
            onAction = onAction,
            onDismiss = { showFloatingHudSettings = false }
        )
    }

    if (showConditionalAlertsDialog) {
        ConditionalAlertsManagerDialog(
            rules = uiState.preferences.conditionalAlertRules,
            onAction = onAction,
            onDismiss = { showConditionalAlertsDialog = false }
        )
    }

    if (showThemeStudioDialog) {
        val density = LocalDensity.current
        val windowInfo = LocalWindowInfo.current
        val isWideForDialog = with(density) { windowInfo.containerSize.width.toDp() >= 600.dp }
        ThemeStudioDialog(
            preferences = uiState.preferences,
            isSportModeActive = uiState.sportMode.isActive,
            isWideScreen = isWideForDialog,
            onAction = onAction,
            onDismiss = { showThemeStudioDialog = false }
        )
    }

    if (showHelpDialog) {
        RtlDialogShell(
            titleArabic = "لوحة القيادة القابلة للتخصيص",
            subtitleArabic = "دليل الاستخدام العملي",
            onDismiss = { showHelpDialog = false },
            maxWidthDp = 440,
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { showHelpDialog = false },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        )
                    ) {
                        Text("فهمت", maxLines = 1, softWrap = false)
                    }
                }
            }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "تعرض عدادات ومؤشرات السيارة الحية في صفحات متعددة. اضغط مطولاً على أي عداد (أو فعّل وضع التعديل) لتغيير الحساس أو الشكل أو الألوان والتنبيهات.",
                    style = Typography.bodyLarge,
                    color = CarColors.TextPrimary
                )
                Surface(
                    color = CarColors.CyanContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("نصيحة عملية:", style = Typography.labelLarge, color = CarColors.Cyan)
                        Text(
                            text = "من قائمة (⋮) يمكنك إدارة الصفحات، تعديل الإعدادات العامة، تصفير إحصائيات ▲/▼/Ø، أو كتم التنبيهات الصوتية.",
                            style = Typography.bodyMedium,
                            color = CarColors.TextPrimary
                        )
                    }
                }
            }
        }
    }

    if (showHealthAnomaliesDialog) {
        DashboardHealthAnomaliesDialog(
            uiState = uiState,
            rawValues = rawValues,
            onDismiss = { showHealthAnomaliesDialog = false },
            onNavigateToSensor = { sensorId ->
                showHealthAnomaliesDialog = false
                onAction(CarMindAction.OpenChartForSensor(sensorId))
            },
            onNavigateToDtc = {
                showHealthAnomaliesDialog = false
                onAction(CarMindAction.SelectDiagnosticsTab(DiagnosticsTab.DTC, navigateToHub = true))
            }
        )
    }
}

@Composable
private fun DashboardPageGrid(
    page: DashboardPage,
    gridSpacingDp: Int,
    autoFitScreenHeight: Boolean,
    isShortLandscape: Boolean,
    accentColor: Color,
    surfaceTexture: SurfaceTexture,
    rawValuesState: State<Map<String, Float>>,
    rawHistoryState: State<Map<String, List<Float>>>,
    statsState: State<Map<String, com.hussain.carmind.domain.dashboard.WidgetRuntimeStats>>,
    responsePingMsState: State<Int>,
    unsupportedSensorIds: Set<String>,
    isConnected: Boolean,
    isEditMode: Boolean,
    swapSourceWidgetId: String?,
    onWidgetClick: (Int, WidgetConfig) -> Unit,
    onWidgetLongClick: (WidgetConfig) -> Unit,
    onAddWidgetClick: () -> Unit
) {
    if (page.widgets.isEmpty() && !isEditMode) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                onClick = onAddWidgetClick,
                shape = RoundedCornerShape(20.dp),
                color = CarColors.Surface,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.Add,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "هذه الصفحة فارغة",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "اضغط لإضافة أول عداد أو قراءة حساس",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
            }
        }
        return
    }

    when (page.layoutStyle) {
        DashboardLayoutStyle.CARPLAY_CARDS,
        DashboardLayoutStyle.FULL_BLEED_WALL -> {
            val isFullBleed = page.layoutStyle == DashboardLayoutStyle.FULL_BLEED_WALL
            GridDashboardLayout(
                page = page,
                gridSpacingDp = if (isFullBleed) 1 else gridSpacingDp,
                fullBleed = isFullBleed,
                autoFitScreenHeight = autoFitScreenHeight || isFullBleed,
                isShortLandscape = isShortLandscape,
                accentColor = accentColor,
                surfaceTexture = surfaceTexture,
                rawValuesState = rawValuesState,
                rawHistoryState = rawHistoryState,
                statsState = statsState,
                responsePingMsState = responsePingMsState,
                unsupportedSensorIds = unsupportedSensorIds,
                isConnected = isConnected,
                isEditMode = isEditMode,
                swapSourceWidgetId = swapSourceWidgetId,
                onWidgetClick = onWidgetClick,
                onWidgetLongClick = onWidgetLongClick,
                onAddWidgetClick = onAddWidgetClick
            )
        }

        DashboardLayoutStyle.TWIN_DIAL_COCKPIT -> {
            TwinDialCockpitLayout(
                page = page,
                gridSpacingDp = gridSpacingDp,
                accentColor = accentColor,
                surfaceTexture = surfaceTexture,
                rawValuesState = rawValuesState,
                rawHistoryState = rawHistoryState,
                statsState = statsState,
                responsePingMsState = responsePingMsState,
                unsupportedSensorIds = unsupportedSensorIds,
                isConnected = isConnected,
                isEditMode = isEditMode,
                swapSourceWidgetId = swapSourceWidgetId,
                onWidgetClick = onWidgetClick,
                onWidgetLongClick = onWidgetLongClick,
                onAddWidgetClick = onAddWidgetClick
            )
        }

        DashboardLayoutStyle.SUPERCAR_LINEAR -> {
            SupercarLinearCockpitLayout(
                page = page,
                gridSpacingDp = gridSpacingDp,
                accentColor = accentColor,
                surfaceTexture = surfaceTexture,
                rawValuesState = rawValuesState,
                rawHistoryState = rawHistoryState,
                statsState = statsState,
                responsePingMsState = responsePingMsState,
                unsupportedSensorIds = unsupportedSensorIds,
                isConnected = isConnected,
                isEditMode = isEditMode,
                swapSourceWidgetId = swapSourceWidgetId,
                onWidgetClick = onWidgetClick,
                onWidgetLongClick = onWidgetLongClick,
                onAddWidgetClick = onAddWidgetClick
            )
        }

        DashboardLayoutStyle.CENTER_HERO_COCKPIT -> {
            CenterHeroCockpitLayout(
                page = page,
                gridSpacingDp = gridSpacingDp,
                accentColor = accentColor,
                surfaceTexture = surfaceTexture,
                rawValuesState = rawValuesState,
                rawHistoryState = rawHistoryState,
                statsState = statsState,
                responsePingMsState = responsePingMsState,
                unsupportedSensorIds = unsupportedSensorIds,
                isConnected = isConnected,
                isEditMode = isEditMode,
                swapSourceWidgetId = swapSourceWidgetId,
                onWidgetClick = onWidgetClick,
                onWidgetLongClick = onWidgetLongClick,
                onAddWidgetClick = onAddWidgetClick
            )
        }

        DashboardLayoutStyle.SPLIT_COMMAND_DECK -> {
            SplitCommandDeckLayout(
                page = page,
                gridSpacingDp = gridSpacingDp,
                accentColor = accentColor,
                surfaceTexture = surfaceTexture,
                rawValuesState = rawValuesState,
                rawHistoryState = rawHistoryState,
                statsState = statsState,
                responsePingMsState = responsePingMsState,
                unsupportedSensorIds = unsupportedSensorIds,
                isConnected = isConnected,
                isEditMode = isEditMode,
                swapSourceWidgetId = swapSourceWidgetId,
                onWidgetClick = onWidgetClick,
                onWidgetLongClick = onWidgetLongClick,
                onAddWidgetClick = onAddWidgetClick
            )
        }

        DashboardLayoutStyle.HUD_MINIMAL_STRIP -> {
            HudMinimalStripLayout(
                page = page,
                gridSpacingDp = gridSpacingDp,
                accentColor = accentColor,
                surfaceTexture = surfaceTexture,
                rawValuesState = rawValuesState,
                rawHistoryState = rawHistoryState,
                statsState = statsState,
                responsePingMsState = responsePingMsState,
                unsupportedSensorIds = unsupportedSensorIds,
                isConnected = isConnected,
                isEditMode = isEditMode,
                swapSourceWidgetId = swapSourceWidgetId,
                onWidgetClick = onWidgetClick,
                onWidgetLongClick = onWidgetLongClick,
                onAddWidgetClick = onAddWidgetClick
            )
        }
    }
}

@Composable
private fun GridDashboardLayout(
    page: DashboardPage,
    gridSpacingDp: Int,
    fullBleed: Boolean,
    autoFitScreenHeight: Boolean,
    isShortLandscape: Boolean,
    accentColor: Color,
    surfaceTexture: SurfaceTexture,
    rawValuesState: State<Map<String, Float>>,
    rawHistoryState: State<Map<String, List<Float>>>,
    statsState: State<Map<String, com.hussain.carmind.domain.dashboard.WidgetRuntimeStats>>,
    responsePingMsState: State<Int>,
    unsupportedSensorIds: Set<String>,
    isConnected: Boolean,
    isEditMode: Boolean,
    swapSourceWidgetId: String?,
    onWidgetClick: (Int, WidgetConfig) -> Unit,
    onWidgetLongClick: (WidgetConfig) -> Unit,
    onAddWidgetClick: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isSplitScreenNarrow = maxWidth < 460.dp
        val effectiveColumns = when {
            maxWidth < 320.dp -> 1
            isSplitScreenNarrow -> 2
            page.autoColumns -> if (maxWidth >= 680.dp) 4 else 3
            else -> page.columns.coerceIn(1, 6)
        }
        val allowScroll = !autoFitScreenHeight || isSplitScreenNarrow
        val spacing = if (fullBleed) 1.dp else gridSpacingDp.coerceIn(2, 16).dp
        val configuredRows = page.rows.coerceIn(1, 10)
        val totalSlots = page.widgets.sumOf { it.normalizedColSpan.coerceAtMost(effectiveColumns) } +
            if (isEditMode) 1 else 0
        val neededRows = ((totalSlots + effectiveColumns - 1) / effectiveColumns).coerceAtLeast(1)
        val targetRows = if (autoFitScreenHeight && !isSplitScreenNarrow) maxOf(configuredRows, neededRows) else configuredRows
        val rawCellHeight = (maxHeight - spacing * (targetRows - 1)) / targetRows
        val minLegibleHeight = when {
            fullBleed -> 88.dp
            isSplitScreenNarrow -> 130.dp
            autoFitScreenHeight -> 80.dp
            isShortLandscape -> 124.dp
            effectiveColumns >= 4 -> 150.dp
            else -> 146.dp
        }
        val cellHeight = rawCellHeight.coerceAtLeast(minLegibleHeight)

        LazyVerticalGrid(
            columns = GridCells.Fixed(effectiveColumns),
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = allowScroll,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
            contentPadding = PaddingValues(bottom = if (allowScroll && !fullBleed) 8.dp else 0.dp)
        ) {
            itemsIndexed(
                items = page.widgets,
                key = { _, w -> w.id },
                span = { _, w -> GridItemSpan(w.normalizedColSpan.coerceAtMost(effectiveColumns)) }
            ) { index, widget ->
                val isSwapSelected = swapSourceWidgetId == widget.id
                val isSwapCandidate = swapSourceWidgetId != null && !isSwapSelected
                val heightScale = if (allowScroll) widget.style.cardHeightScale.coerceIn(0.75f, 1.60f) else 1f
                val itemHeight = (cellHeight * heightScale).coerceAtLeast(minLegibleHeight)
                ScopedDashboardWidgetCard(
                    widget = widget,
                    rawValuesState = rawValuesState,
                    statsState = statsState,
                    rawHistoryState = rawHistoryState,
                    responsePingMsState = responsePingMsState,
                    surfaceTexture = surfaceTexture,
                    fullBleedTile = fullBleed,
                    isConnected = isConnected,
                    isSupported = widget.sensorId !in unsupportedSensorIds,
                    isEditMode = isEditMode,
                    isSwapSelected = isSwapSelected,
                    isSwapCandidate = isSwapCandidate,
                    onClick = { onWidgetClick(index, widget) },
                    onLongClick = { onWidgetLongClick(widget) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                )
            }

            if (isEditMode) {
                item(span = { GridItemSpan(1) }) {
                    AddWidgetGridTile(
                        accentColor = accentColor,
                        fullBleed = fullBleed,
                        height = cellHeight,
                        onClick = onAddWidgetClick
                    )
                }
            }
        }
    }
}

@Composable
private fun TwinDialCockpitLayout(
    page: DashboardPage,
    gridSpacingDp: Int,
    accentColor: Color,
    surfaceTexture: SurfaceTexture,
    rawValuesState: State<Map<String, Float>>,
    rawHistoryState: State<Map<String, List<Float>>>,
    statsState: State<Map<String, com.hussain.carmind.domain.dashboard.WidgetRuntimeStats>>,
    responsePingMsState: State<Int>,
    unsupportedSensorIds: Set<String>,
    isConnected: Boolean,
    isEditMode: Boolean,
    swapSourceWidgetId: String?,
    onWidgetClick: (Int, WidgetConfig) -> Unit,
    onWidgetLongClick: (WidgetConfig) -> Unit,
    onAddWidgetClick: () -> Unit
) {
    val speedIdx = page.widgets.indexOfFirst { it.sensorId == SensorCatalog.ID_SPEED }
        .takeIf { it >= 0 } ?: 0
    val rpmIdx = page.widgets.indexOfFirst { it.sensorId == SensorCatalog.ID_RPM && page.widgets.indexOf(it) != speedIdx }
        .takeIf { it >= 0 }
        ?: page.widgets.indices.firstOrNull { it != speedIdx }
    val firstDialIdx = if (page.twinDialSwapped && rpmIdx != null) rpmIdx else speedIdx
    val secondDialIdx = if (page.twinDialSwapped) speedIdx else rpmIdx

    val dialA = page.widgets.getOrNull(firstDialIdx)
    val dialB = secondDialIdx?.let { page.widgets.getOrNull(it) }
    val centerEntries = page.widgets.mapIndexedNotNull { idx, w ->
        if (idx == firstDialIdx || idx == secondDialIdx) null else idx to w
    }
    val spacing = gridSpacingDp.coerceIn(2, 16).dp

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideLandscape = maxWidth >= 560.dp
        val outerMaxHeight = maxHeight
        if (isWideLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dialA != null) {
                    ScopedDashboardWidgetCard(
                        widget = dialA,
                        rawValuesState = rawValuesState,
                        statsState = statsState,
                        rawHistoryState = rawHistoryState,
                        responsePingMsState = responsePingMsState,
                        surfaceTexture = surfaceTexture,
                        isConnected = isConnected,
                        isSupported = dialA.sensorId !in unsupportedSensorIds,
                        isEditMode = isEditMode,
                        isSwapSelected = swapSourceWidgetId == dialA.id,
                        isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != dialA.id,
                        onClick = { onWidgetClick(firstDialIdx, dialA) },
                        onLongClick = { onWidgetLongClick(dialA) },
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                    )
                }

                // Clean center telemetry column
                Box(
                    modifier = Modifier
                        .weight(0.30f)
                        .fillMaxHeight()
                ) {
                    val centerCols = if (centerEntries.size >= 5) 2 else 1
                    val rows = maxOf(1, (centerEntries.size + centerCols - 1) / centerCols)
                    val tileH = ((outerMaxHeight - spacing * (rows - 1)) / rows).coerceAtLeast(92.dp)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(centerCols),
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                        verticalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        itemsIndexed(centerEntries, key = { _, pair -> pair.second.id }) { _, (origIdx, w) ->
                            val scaledTileH = (tileH * w.style.cardHeightScale.coerceIn(0.75f, 1.60f)).coerceAtLeast(92.dp)
                            ScopedDashboardWidgetCard(
                                widget = w,
                                rawValuesState = rawValuesState,
                                statsState = statsState,
                                rawHistoryState = rawHistoryState,
                                responsePingMsState = responsePingMsState,
                                surfaceTexture = surfaceTexture,
                                isConnected = isConnected,
                                isSupported = w.sensorId !in unsupportedSensorIds,
                                isEditMode = isEditMode,
                                isSwapSelected = swapSourceWidgetId == w.id,
                                isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                                onClick = { onWidgetClick(origIdx, w) },
                                onLongClick = { onWidgetLongClick(w) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(scaledTileH)
                            )
                        }
                        if (isEditMode) {
                            item {
                                AddWidgetGridTile(
                                    accentColor = accentColor,
                                    fullBleed = false,
                                    height = tileH,
                                    onClick = onAddWidgetClick
                                )
                            }
                        }
                    }
                }

                if (dialB != null) {
                    val idxB = secondDialIdx ?: 1
                    ScopedDashboardWidgetCard(
                        widget = dialB,
                        rawValuesState = rawValuesState,
                        statsState = statsState,
                        rawHistoryState = rawHistoryState,
                        responsePingMsState = responsePingMsState,
                        surfaceTexture = surfaceTexture,
                        isConnected = isConnected,
                        isSupported = dialB.sensorId !in unsupportedSensorIds,
                        isEditMode = isEditMode,
                        isSwapSelected = swapSourceWidgetId == dialB.id,
                        isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != dialB.id,
                        onClick = { onWidgetClick(idxB, dialB) },
                        onLongClick = { onWidgetLongClick(dialB) },
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            // Adaptive portrait / split-screen stack
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.50f),
                    horizontalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    if (dialA != null) {
                        ScopedDashboardWidgetCard(
                            widget = dialA,
                            rawValuesState = rawValuesState,
                            statsState = statsState,
                            rawHistoryState = rawHistoryState,
                            responsePingMsState = responsePingMsState,
                            surfaceTexture = surfaceTexture,
                            isConnected = isConnected,
                            isSupported = dialA.sensorId !in unsupportedSensorIds,
                            isEditMode = isEditMode,
                            isSwapSelected = swapSourceWidgetId == dialA.id,
                            isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != dialA.id,
                            onClick = { onWidgetClick(firstDialIdx, dialA) },
                            onLongClick = { onWidgetLongClick(dialA) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    if (dialB != null) {
                        val idxB = secondDialIdx ?: 1
                        ScopedDashboardWidgetCard(
                            widget = dialB,
                            rawValuesState = rawValuesState,
                            statsState = statsState,
                            rawHistoryState = rawHistoryState,
                            responsePingMsState = responsePingMsState,
                            surfaceTexture = surfaceTexture,
                            isConnected = isConnected,
                            isSupported = dialB.sensorId !in unsupportedSensorIds,
                            isEditMode = isEditMode,
                            isSwapSelected = swapSourceWidgetId == dialB.id,
                            isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != dialB.id,
                            onClick = { onWidgetClick(idxB, dialB) },
                            onLongClick = { onWidgetLongClick(dialB) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.50f),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    itemsIndexed(centerEntries, key = { _, pair -> pair.second.id }) { _, (origIdx, w) ->
                        val scaledH = (118.dp * w.style.cardHeightScale.coerceIn(0.75f, 1.60f)).coerceAtLeast(96.dp)
                        ScopedDashboardWidgetCard(
                            widget = w,
                            rawValuesState = rawValuesState,
                            statsState = statsState,
                            rawHistoryState = rawHistoryState,
                            responsePingMsState = responsePingMsState,
                            surfaceTexture = surfaceTexture,
                            isConnected = isConnected,
                            isSupported = w.sensorId !in unsupportedSensorIds,
                            isEditMode = isEditMode,
                            isSwapSelected = swapSourceWidgetId == w.id,
                            isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                            onClick = { onWidgetClick(origIdx, w) },
                            onLongClick = { onWidgetLongClick(w) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(scaledH)
                        )
                    }
                    if (isEditMode) {
                        item {
                            AddWidgetGridTile(
                                accentColor = accentColor,
                                fullBleed = false,
                                height = 114.dp,
                                onClick = onAddWidgetClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SupercarLinearCockpitLayout(
    page: DashboardPage,
    gridSpacingDp: Int,
    accentColor: Color,
    surfaceTexture: SurfaceTexture,
    rawValuesState: State<Map<String, Float>>,
    rawHistoryState: State<Map<String, List<Float>>>,
    statsState: State<Map<String, com.hussain.carmind.domain.dashboard.WidgetRuntimeStats>>,
    responsePingMsState: State<Int>,
    unsupportedSensorIds: Set<String>,
    isConnected: Boolean,
    isEditMode: Boolean,
    swapSourceWidgetId: String?,
    onWidgetClick: (Int, WidgetConfig) -> Unit,
    onWidgetLongClick: (WidgetConfig) -> Unit,
    onAddWidgetClick: () -> Unit
) {
    val palette = LocalCarColorPalette.current
    val spacing = gridSpacingDp.coerceIn(2, 16).dp
    val rpmIdx = page.widgets.indexOfFirst { it.sensorId == SensorCatalog.ID_RPM }
    val rpmWidget = rpmIdx.takeIf { it >= 0 }?.let { page.widgets[it] }
    val speedIdx = page.widgets.indexOfFirst { it.sensorId == SensorCatalog.ID_SPEED && page.widgets.indexOf(it) != rpmIdx }
        .takeIf { it >= 0 } ?: page.widgets.indices.firstOrNull { it != rpmIdx }
    val speedWidget = speedIdx?.let { page.widgets[it] }
    val bottomWidgets = page.widgets.mapIndexedNotNull { idx, w ->
        if (idx == rpmIdx || idx == speedIdx) null else idx to w
    }

    val rpmValue by remember(rawValuesState) {
        derivedStateOf { rawValuesState.value[SensorCatalog.ID_RPM] ?: 0f }
    }
    val rpmFormatted = if (isConnected) CarBidi.formatInt(rpmValue.toInt()) else "--"

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        // 1. Full-width Curved Supercar RPM Redline Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = palette.cardBackground,
            border = BorderStroke(1.dp, palette.cardBorder)
        ) {
            SupercarLinearRpmBar(
                rpmValue = if (isConnected) rpmValue else 0f,
                maxRpm = rpmWidget?.style?.maxValue ?: 7500f,
                redlineStartRpm = rpmWidget?.alert?.upperThreshold ?: ((rpmWidget?.style?.maxValue ?: 7500f) * 0.80f),
                valueText = rpmFormatted,
                numberFontStyle = rpmWidget?.style?.numberFontStyle ?: com.hussain.carmind.domain.dashboard.NumberFontStyle.RACING_ITALIC
            )
        }

        // 2. Giant Centered Speed Readout
        if (speedWidget != null && speedIdx != null) {
            ScopedDashboardWidgetCard(
                widget = speedWidget,
                rawValuesState = rawValuesState,
                statsState = statsState,
                rawHistoryState = rawHistoryState,
                responsePingMsState = responsePingMsState,
                surfaceTexture = surfaceTexture,
                isConnected = isConnected,
                isSupported = speedWidget.sensorId !in unsupportedSensorIds,
                isEditMode = isEditMode,
                isSwapSelected = swapSourceWidgetId == speedWidget.id,
                isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != speedWidget.id,
                onClick = { onWidgetClick(speedIdx, speedWidget) },
                onLongClick = { onWidgetLongClick(speedWidget) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.42f)
            )
        }

        // 3. Bottom Colored Sensor Cards
        if (bottomWidgets.isNotEmpty() || isEditMode) {
            val cols = when {
                bottomWidgets.size <= 2 -> 2
                bottomWidgets.size == 3 -> 3
                else -> 4
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.58f),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                itemsIndexed(bottomWidgets, key = { _, pair -> pair.second.id }) { _, (origIdx, w) ->
                    val scaledH = (126.dp * w.style.cardHeightScale.coerceIn(0.75f, 1.60f)).coerceAtLeast(96.dp)
                    ScopedDashboardWidgetCard(
                        widget = w,
                        rawValuesState = rawValuesState,
                        statsState = statsState,
                        rawHistoryState = rawHistoryState,
                        responsePingMsState = responsePingMsState,
                        surfaceTexture = surfaceTexture,
                        isConnected = isConnected,
                        isSupported = w.sensorId !in unsupportedSensorIds,
                        isEditMode = isEditMode,
                        isSwapSelected = swapSourceWidgetId == w.id,
                        isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                        onClick = { onWidgetClick(origIdx, w) },
                        onLongClick = { onWidgetLongClick(w) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(scaledH)
                    )
                }
                if (isEditMode) {
                    item {
                        AddWidgetGridTile(
                            accentColor = accentColor,
                            fullBleed = false,
                            height = 126.dp,
                            onClick = onAddWidgetClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterHeroCockpitLayout(
    page: DashboardPage,
    gridSpacingDp: Int,
    accentColor: Color,
    surfaceTexture: SurfaceTexture,
    rawValuesState: State<Map<String, Float>>,
    rawHistoryState: State<Map<String, List<Float>>>,
    statsState: State<Map<String, com.hussain.carmind.domain.dashboard.WidgetRuntimeStats>>,
    responsePingMsState: State<Int>,
    unsupportedSensorIds: Set<String>,
    isConnected: Boolean,
    isEditMode: Boolean,
    swapSourceWidgetId: String?,
    onWidgetClick: (Int, WidgetConfig) -> Unit,
    onWidgetLongClick: (WidgetConfig) -> Unit,
    onAddWidgetClick: () -> Unit
) {
    val spacing = gridSpacingDp.coerceIn(2, 16).dp
    val heroWidget = page.widgets.firstOrNull()
    val sideEntries = page.widgets.drop(1).mapIndexed { i, w -> (i + 1) to w }
    val splitIdx = (sideEntries.size + 1) / 2
    val startSide = sideEntries.take(splitIdx)
    val endSide = sideEntries.drop(splitIdx)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 560.dp
        val outerH = maxHeight
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (startSide.isNotEmpty()) {
                    val startH = ((outerH - spacing * (startSide.size - 1)) / startSide.size).coerceAtLeast(94.dp)
                    LazyColumn(
                        modifier = Modifier.weight(0.27f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        lazyListItemsIndexed(startSide, key = { _, p -> p.second.id }) { _, (origIdx, w) ->
                            val scaledH = (startH * w.style.cardHeightScale.coerceIn(0.75f, 1.60f)).coerceAtLeast(94.dp)
                            ScopedDashboardWidgetCard(
                                widget = w,
                                rawValuesState = rawValuesState,
                                statsState = statsState,
                                rawHistoryState = rawHistoryState,
                                responsePingMsState = responsePingMsState,
                                surfaceTexture = surfaceTexture,
                                isConnected = isConnected,
                                isSupported = w.sensorId !in unsupportedSensorIds,
                                isEditMode = isEditMode,
                                isSwapSelected = swapSourceWidgetId == w.id,
                                isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                                onClick = { onWidgetClick(origIdx, w) },
                                onLongClick = { onWidgetLongClick(w) },
                                modifier = Modifier.fillMaxWidth().height(scaledH)
                            )
                        }
                    }
                }
                if (heroWidget != null) {
                    ScopedDashboardWidgetCard(
                        widget = heroWidget,
                        rawValuesState = rawValuesState,
                        statsState = statsState,
                        rawHistoryState = rawHistoryState,
                        responsePingMsState = responsePingMsState,
                        surfaceTexture = surfaceTexture,
                        isConnected = isConnected,
                        isSupported = heroWidget.sensorId !in unsupportedSensorIds,
                        isEditMode = isEditMode,
                        isSwapSelected = swapSourceWidgetId == heroWidget.id,
                        isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != heroWidget.id,
                        onClick = { onWidgetClick(0, heroWidget) },
                        onLongClick = { onWidgetLongClick(heroWidget) },
                        modifier = Modifier.weight(0.46f).fillMaxHeight()
                    )
                }
                if (endSide.isNotEmpty() || isEditMode) {
                    val endCount = maxOf(1, endSide.size + if (isEditMode) 1 else 0)
                    val endH = ((outerH - spacing * (endCount - 1)) / endCount).coerceAtLeast(94.dp)
                    LazyColumn(
                        modifier = Modifier.weight(0.27f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        lazyListItemsIndexed(endSide, key = { _, p -> p.second.id }) { _, (origIdx, w) ->
                            val scaledH = (endH * w.style.cardHeightScale.coerceIn(0.75f, 1.60f)).coerceAtLeast(94.dp)
                            ScopedDashboardWidgetCard(
                                widget = w,
                                rawValuesState = rawValuesState,
                                statsState = statsState,
                                rawHistoryState = rawHistoryState,
                                responsePingMsState = responsePingMsState,
                                surfaceTexture = surfaceTexture,
                                isConnected = isConnected,
                                isSupported = w.sensorId !in unsupportedSensorIds,
                                isEditMode = isEditMode,
                                isSwapSelected = swapSourceWidgetId == w.id,
                                isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                                onClick = { onWidgetClick(origIdx, w) },
                                onLongClick = { onWidgetLongClick(w) },
                                modifier = Modifier.fillMaxWidth().height(scaledH)
                            )
                        }
                        if (isEditMode) {
                            item {
                                AddWidgetGridTile(accentColor = accentColor, fullBleed = false, height = endH, onClick = onAddWidgetClick)
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                if (heroWidget != null) {
                    ScopedDashboardWidgetCard(
                        widget = heroWidget,
                        rawValuesState = rawValuesState,
                        statsState = statsState,
                        rawHistoryState = rawHistoryState,
                        responsePingMsState = responsePingMsState,
                        surfaceTexture = surfaceTexture,
                        isConnected = isConnected,
                        isSupported = heroWidget.sensorId !in unsupportedSensorIds,
                        isEditMode = isEditMode,
                        isSwapSelected = swapSourceWidgetId == heroWidget.id,
                        isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != heroWidget.id,
                        onClick = { onWidgetClick(0, heroWidget) },
                        onLongClick = { onWidgetLongClick(heroWidget) },
                        modifier = Modifier.fillMaxWidth().weight(0.46f)
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxWidth().weight(0.54f),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    itemsIndexed(sideEntries, key = { _, p -> p.second.id }) { _, (origIdx, w) ->
                        val scaledH = (118.dp * w.style.cardHeightScale.coerceIn(0.75f, 1.60f)).coerceAtLeast(96.dp)
                        ScopedDashboardWidgetCard(
                            widget = w,
                            rawValuesState = rawValuesState,
                            statsState = statsState,
                            rawHistoryState = rawHistoryState,
                            responsePingMsState = responsePingMsState,
                            surfaceTexture = surfaceTexture,
                            isConnected = isConnected,
                            isSupported = w.sensorId !in unsupportedSensorIds,
                            isEditMode = isEditMode,
                            isSwapSelected = swapSourceWidgetId == w.id,
                            isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                            onClick = { onWidgetClick(origIdx, w) },
                            onLongClick = { onWidgetLongClick(w) },
                            modifier = Modifier.fillMaxWidth().height(scaledH)
                        )
                    }
                    if (isEditMode) {
                        item {
                            AddWidgetGridTile(accentColor = accentColor, fullBleed = false, height = 118.dp, onClick = onAddWidgetClick)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitCommandDeckLayout(
    page: DashboardPage,
    gridSpacingDp: Int,
    accentColor: Color,
    surfaceTexture: SurfaceTexture,
    rawValuesState: State<Map<String, Float>>,
    rawHistoryState: State<Map<String, List<Float>>>,
    statsState: State<Map<String, com.hussain.carmind.domain.dashboard.WidgetRuntimeStats>>,
    responsePingMsState: State<Int>,
    unsupportedSensorIds: Set<String>,
    isConnected: Boolean,
    isEditMode: Boolean,
    swapSourceWidgetId: String?,
    onWidgetClick: (Int, WidgetConfig) -> Unit,
    onWidgetLongClick: (WidgetConfig) -> Unit,
    onAddWidgetClick: () -> Unit
) {
    val spacing = gridSpacingDp.coerceIn(2, 16).dp
    val heroEntries = page.widgets.take(2).mapIndexed { i, w -> i to w }
    val deckEntries = page.widgets.drop(2).mapIndexed { i, w -> (i + 2) to w }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 560.dp
        val outerH = maxHeight
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                Column(
                    modifier = Modifier.weight(0.40f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    heroEntries.forEach { (origIdx, w) ->
                        ScopedDashboardWidgetCard(
                            widget = w,
                            rawValuesState = rawValuesState,
                            statsState = statsState,
                            rawHistoryState = rawHistoryState,
                            responsePingMsState = responsePingMsState,
                            surfaceTexture = surfaceTexture,
                            isConnected = isConnected,
                            isSupported = w.sensorId !in unsupportedSensorIds,
                            isEditMode = isEditMode,
                            isSwapSelected = swapSourceWidgetId == w.id,
                            isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                            onClick = { onWidgetClick(origIdx, w) },
                            onLongClick = { onWidgetLongClick(w) },
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        )
                    }
                }
                val deckCount = maxOf(1, deckEntries.size + if (isEditMode) 1 else 0)
                val deckRows = maxOf(1, (deckCount + 1) / 2)
                val deckH = ((outerH - spacing * (deckRows - 1)) / deckRows).coerceAtLeast(100.dp)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(0.60f).fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    itemsIndexed(deckEntries, key = { _, p -> p.second.id }) { _, (origIdx, w) ->
                        val scaledH = (deckH * w.style.cardHeightScale.coerceIn(0.75f, 1.60f)).coerceAtLeast(100.dp)
                        ScopedDashboardWidgetCard(
                            widget = w,
                            rawValuesState = rawValuesState,
                            statsState = statsState,
                            rawHistoryState = rawHistoryState,
                            responsePingMsState = responsePingMsState,
                            surfaceTexture = surfaceTexture,
                            isConnected = isConnected,
                            isSupported = w.sensorId !in unsupportedSensorIds,
                            isEditMode = isEditMode,
                            isSwapSelected = swapSourceWidgetId == w.id,
                            isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                            onClick = { onWidgetClick(origIdx, w) },
                            onLongClick = { onWidgetLongClick(w) },
                            modifier = Modifier.fillMaxWidth().height(scaledH)
                        )
                    }
                    if (isEditMode) {
                        item {
                            AddWidgetGridTile(accentColor = accentColor, fullBleed = false, height = deckH, onClick = onAddWidgetClick)
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(0.42f),
                    horizontalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    heroEntries.forEach { (origIdx, w) ->
                        ScopedDashboardWidgetCard(
                            widget = w,
                            rawValuesState = rawValuesState,
                            statsState = statsState,
                            rawHistoryState = rawHistoryState,
                            responsePingMsState = responsePingMsState,
                            surfaceTexture = surfaceTexture,
                            isConnected = isConnected,
                            isSupported = w.sensorId !in unsupportedSensorIds,
                            isEditMode = isEditMode,
                            isSwapSelected = swapSourceWidgetId == w.id,
                            isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                            onClick = { onWidgetClick(origIdx, w) },
                            onLongClick = { onWidgetLongClick(w) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxWidth().weight(0.58f),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    itemsIndexed(deckEntries, key = { _, p -> p.second.id }) { _, (origIdx, w) ->
                        val scaledH = (118.dp * w.style.cardHeightScale.coerceIn(0.75f, 1.60f)).coerceAtLeast(96.dp)
                        ScopedDashboardWidgetCard(
                            widget = w,
                            rawValuesState = rawValuesState,
                            statsState = statsState,
                            rawHistoryState = rawHistoryState,
                            responsePingMsState = responsePingMsState,
                            surfaceTexture = surfaceTexture,
                            isConnected = isConnected,
                            isSupported = w.sensorId !in unsupportedSensorIds,
                            isEditMode = isEditMode,
                            isSwapSelected = swapSourceWidgetId == w.id,
                            isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                            onClick = { onWidgetClick(origIdx, w) },
                            onLongClick = { onWidgetLongClick(w) },
                            modifier = Modifier.fillMaxWidth().height(scaledH)
                        )
                    }
                    if (isEditMode) {
                        item {
                            AddWidgetGridTile(accentColor = accentColor, fullBleed = false, height = 118.dp, onClick = onAddWidgetClick)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudMinimalStripLayout(
    page: DashboardPage,
    gridSpacingDp: Int,
    accentColor: Color,
    surfaceTexture: SurfaceTexture,
    rawValuesState: State<Map<String, Float>>,
    rawHistoryState: State<Map<String, List<Float>>>,
    statsState: State<Map<String, com.hussain.carmind.domain.dashboard.WidgetRuntimeStats>>,
    responsePingMsState: State<Int>,
    unsupportedSensorIds: Set<String>,
    isConnected: Boolean,
    isEditMode: Boolean,
    swapSourceWidgetId: String?,
    onWidgetClick: (Int, WidgetConfig) -> Unit,
    onWidgetLongClick: (WidgetConfig) -> Unit,
    onAddWidgetClick: () -> Unit
) {
    val spacing = gridSpacingDp.coerceIn(2, 16).dp
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 560.dp
        val outerH = maxHeight
        if (page.widgets.size <= 3) {
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    page.widgets.forEachIndexed { idx, w ->
                        val weight = if (idx == 0 && page.widgets.size > 1) 1.35f else 1f
                        ScopedDashboardWidgetCard(
                            widget = w,
                            rawValuesState = rawValuesState,
                            statsState = statsState,
                            rawHistoryState = rawHistoryState,
                            responsePingMsState = responsePingMsState,
                            surfaceTexture = surfaceTexture,
                            isConnected = isConnected,
                            isSupported = w.sensorId !in unsupportedSensorIds,
                            isEditMode = isEditMode,
                            isSwapSelected = swapSourceWidgetId == w.id,
                            isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                            onClick = { onWidgetClick(idx, w) },
                            onLongClick = { onWidgetLongClick(w) },
                            modifier = Modifier.weight(weight).fillMaxHeight()
                        )
                    }
                    if (isEditMode) {
                        AddWidgetGridTile(accentColor = accentColor, fullBleed = false, height = outerH.coerceAtLeast(110.dp), onClick = onAddWidgetClick)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    page.widgets.forEachIndexed { idx, w ->
                        ScopedDashboardWidgetCard(
                            widget = w,
                            rawValuesState = rawValuesState,
                            statsState = statsState,
                            rawHistoryState = rawHistoryState,
                            responsePingMsState = responsePingMsState,
                            surfaceTexture = surfaceTexture,
                            isConnected = isConnected,
                            isSupported = w.sensorId !in unsupportedSensorIds,
                            isEditMode = isEditMode,
                            isSwapSelected = swapSourceWidgetId == w.id,
                            isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                            onClick = { onWidgetClick(idx, w) },
                            onLongClick = { onWidgetLongClick(w) },
                            modifier = Modifier.fillMaxWidth().weight(1f).heightIn(min = 110.dp)
                        )
                    }
                }
            }
        } else {
            val cols = 2
            val rows = maxOf(1, (page.widgets.size + cols - 1 + if (isEditMode) 1 else 0) / cols)
            val tileH = ((outerH - spacing * (rows - 1)) / rows).coerceAtLeast(110.dp)
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                itemsIndexed(page.widgets, key = { _, w -> w.id }) { idx, w ->
                    val scaledH = (tileH * w.style.cardHeightScale.coerceIn(0.75f, 1.60f)).coerceAtLeast(110.dp)
                    ScopedDashboardWidgetCard(
                        widget = w,
                        rawValuesState = rawValuesState,
                        statsState = statsState,
                        rawHistoryState = rawHistoryState,
                        responsePingMsState = responsePingMsState,
                        surfaceTexture = surfaceTexture,
                        isConnected = isConnected,
                        isSupported = w.sensorId !in unsupportedSensorIds,
                        isEditMode = isEditMode,
                        isSwapSelected = swapSourceWidgetId == w.id,
                        isSwapCandidate = swapSourceWidgetId != null && swapSourceWidgetId != w.id,
                        onClick = { onWidgetClick(idx, w) },
                        onLongClick = { onWidgetLongClick(w) },
                        modifier = Modifier.fillMaxWidth().height(scaledH)
                    )
                }
                if (isEditMode) {
                    item {
                        AddWidgetGridTile(accentColor = accentColor, fullBleed = false, height = tileH, onClick = onAddWidgetClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddWidgetGridTile(
    accentColor: Color,
    fullBleed: Boolean,
    height: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        shape = RoundedCornerShape(if (fullBleed) 0.dp else 18.dp),
        color = CarColors.SurfaceElevated.copy(alpha = 0.7f),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.6f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(8.dp)
        ) {
            Icon(
                imageVector = CarMindIcons.Add,
                contentDescription = "إضافة عنصر",
                tint = accentColor,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "إضافة عنصر",
                style = Typography.labelMedium,
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ScopedDashboardWidgetCard(
    widget: WidgetConfig,
    rawValuesState: State<Map<String, Float>>,
    statsState: State<Map<String, com.hussain.carmind.domain.dashboard.WidgetRuntimeStats>>,
    rawHistoryState: State<Map<String, List<Float>>>,
    responsePingMsState: State<Int>,
    surfaceTexture: SurfaceTexture,
    isConnected: Boolean,
    isSupported: Boolean,
    isEditMode: Boolean,
    isSwapSelected: Boolean,
    isSwapCandidate: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    fullBleedTile: Boolean = false
) {
    val sensorId = widget.sensorId
    val widgetId = widget.id
    val rawValue by remember(sensorId, rawValuesState) {
        derivedStateOf { rawValuesState.value[sensorId] }
    }
    val stats by remember(widgetId, statsState) {
        derivedStateOf { statsState.value[widgetId] }
    }
    val needHistory = widget.style.displayStyle == WidgetDisplayStyle.LIVE_SPARKLINE
    val rawHistory by remember(sensorId, needHistory, rawHistoryState) {
        derivedStateOf {
            if (needHistory) rawHistoryState.value[sensorId].orEmpty() else emptyList()
        }
    }
    val showPing = widget.style.showPingMs
    val pingMs by remember(showPing, responsePingMsState) {
        derivedStateOf { if (showPing) responsePingMsState.value else 0 }
    }
    val needSpeedForFuelEco = isFuelEconomySensorId(sensorId)
    val vehicleSpeedKmh by remember(needSpeedForFuelEco, rawValuesState) {
        derivedStateOf {
            if (needSpeedForFuelEco) rawValuesState.value[SensorCatalog.ID_SPEED]?.roundToInt() else null
        }
    }
    DashboardWidgetCard(
        widget = widget,
        rawValue = rawValue,
        stats = stats,
        rawHistory = rawHistory,
        isConnected = isConnected,
        modifier = modifier,
        isSupported = isSupported,
        isEditMode = isEditMode,
        isSwapSelected = isSwapSelected,
        isSwapCandidate = isSwapCandidate,
        responsePingMs = pingMs,
        surfaceTexture = surfaceTexture,
        fullBleedTile = fullBleedTile,
        vehicleSpeedKmh = vehicleSpeedKmh,
        onClick = onClick,
        onLongClick = onLongClick
    )
}

@Composable
private fun UnifiedDashboardTopBar(
    uiState: CarMindUiState,
    currentPageIndex: Int,
    totalPages: Int,
    currentPage: DashboardPage?,
    hudModeEnabled: Boolean,
    isEditMode: Boolean,
    isAlertsMuted: Boolean,
    isFullscreen: Boolean,
    accentColor: Color,
    sunlightBoostActive: Boolean,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onCycleColumns: (Int) -> Unit,
    onSwapTwinDials: () -> Unit,
    onEditCurrentPage: () -> Unit,
    onToggleSunlightBoost: () -> Unit,
    onToggleHud: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleEditMode: () -> Unit,
    onAddWidget: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onToggleSportMode: () -> Unit,
    onToggleFloatingHud: () -> Unit,
    onOpenFloatingHudSettings: () -> Unit,
    onOpenConditionalAlerts: () -> Unit,
    onOpenPageManager: () -> Unit,
    onOpenGlobalSettings: () -> Unit,
    onOpenGlobalStyleApply: () -> Unit,
    onUndoGlobalStyle: () -> Unit,
    onDuplicateCurrentPage: () -> Unit,
    onSaveCurrentPageAsPreset: () -> Unit,
    onOpenThemeShare: () -> Unit,
    onResetStats: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenHelp: () -> Unit,
    onHealthBadgeClick: () -> Unit,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Page pager arrows + counter + conditional active-only status pills
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (uiState.isAdapterStandby) {
                    Surface(
                        onClick = { onAction(CarMindAction.SelectDestination(CarMindDestination.OBD_CONNECT)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = CarColors.AmberContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(CarColors.Amber)
                            )
                            Text(
                                text = "السلف مطفأ • سكون",
                                style = Typography.labelMedium,
                                color = CarColors.Amber,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (uiState.isMockMode && uiState.isConnected) {
                    Surface(
                        onClick = { onAction(CarMindAction.Disconnect) },
                        modifier = Modifier.heightIn(min = 44.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = accentColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                            Text(
                                text = "محاكاة نشطة",
                                style = Typography.labelMedium,
                                color = accentColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                SilentDtcBadgeChip(
                    badgeState = uiState.dtcState.silentBadgeState,
                    isDismissed = uiState.dtcState.isAlertBannerDismissed,
                    compact = true,
                    onClick = {
                        onAction(CarMindAction.SelectDiagnosticsTab(DiagnosticsTab.DTC, navigateToHub = true))
                    },
                    onDismiss = { onAction(CarMindAction.DismissDtcAlertBanner) }
                )

                if (uiState.isConnected && uiState.derived.overallHealth == TelemetrySeverity.DANGER) {
                    Surface(
                        onClick = onHealthBadgeClick,
                        modifier = Modifier.heightIn(min = 44.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = CarColors.CrimsonContainer,
                        border = BorderStroke(1.dp, CarColors.Crimson)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "تنبيه!",
                                style = Typography.labelMedium,
                                color = CarColors.Crimson,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Surface(
                    onClick = onPrevPage,
                    enabled = currentPageIndex > 0,
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (currentPageIndex > 0) CarColors.SurfaceElevated else Color.Transparent,
                    border = BorderStroke(1.dp, CarColors.BorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = CarBidi.isolateLtr("<<"),
                            style = CarTypography.NumericSmall,
                            color = if (currentPageIndex > 0) accentColor else CarColors.TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    onClick = onOpenPageManager,
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, CarColors.Border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = CarBidi.isolateLtr("${currentPageIndex + 1}/$totalPages"),
                            style = CarTypography.NumericSmall,
                            color = accentColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = currentPage?.title.orEmpty(),
                            style = Typography.labelLarge,
                            color = CarColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onNextPage,
                    enabled = currentPageIndex < totalPages - 1,
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (currentPageIndex < totalPages - 1) CarColors.SurfaceElevated else Color.Transparent,
                    border = BorderStroke(1.dp, CarColors.BorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = CarBidi.isolateLtr(">>"),
                            style = CarTypography.NumericSmall,
                            color = if (currentPageIndex < totalPages - 1) accentColor else CarColors.TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Slim Fast-Action Cluster: ☀️ + HUD + Fullscreen + Overflow Menu (>= 44dp touch targets)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isEditMode) {
                    ToolbarActionPill(
                        label = "تم",
                        icon = CarMindIcons.Check,
                        isActive = true,
                        activeColor = CarColors.Amber,
                        compactHeight = false,
                        onClick = onToggleEditMode
                    )
                }

                Surface(
                    onClick = onToggleSunlightBoost,
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (sunlightBoostActive) CarColors.AmberContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (sunlightBoostActive) CarColors.Amber else CarColors.BorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = CarMindIcons.Sun,
                            contentDescription = "سطوع الشمس",
                            tint = if (sunlightBoostActive) CarColors.Amber else CarColors.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    onClick = onToggleHud,
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (hudModeEnabled) accentColor.copy(alpha = 0.2f) else CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (hudModeEnabled) accentColor else CarColors.BorderSubtle)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = CarBidi.isolateLtr("HUD"),
                            style = CarTypography.NumericSmall,
                            color = if (hudModeEnabled) accentColor else CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isFullscreen) accentColor.copy(alpha = 0.2f) else CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (isFullscreen) accentColor else CarColors.BorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = CarMindIcons.Fullscreen,
                            contentDescription = "شاشة كاملة",
                            tint = if (isFullscreen) accentColor else CarColors.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                DashboardOverflowMenu(
                    buttonSize = 44.dp,
                    isEditMode = isEditMode,
                    isAlertsMuted = isAlertsMuted,
                    accentColor = accentColor,
                    isSportModeActive = uiState.sportMode.isActive,
                    isFloatingHudEnabled = uiState.preferences.floatingHudEnabled,
                    isConnected = uiState.isConnected,
                    isMockMode = uiState.isMockMode,
                    currentPage = currentPage,
                    onToggleEditMode = onToggleEditMode,
                    onCycleColumns = onCycleColumns,
                    onSwapTwinDials = onSwapTwinDials,
                    onEditCurrentPage = onEditCurrentPage,
                    onOpenThemeStudio = onOpenThemeStudio,
                    onToggleSportMode = onToggleSportMode,
                    onToggleFloatingHud = onToggleFloatingHud,
                    onOpenFloatingHudSettings = onOpenFloatingHudSettings,
                    onOpenConditionalAlerts = onOpenConditionalAlerts,
                    onOpenPageManager = onOpenPageManager,
                    onOpenGlobalSettings = onOpenGlobalSettings,
                    onOpenGlobalStyleApply = onOpenGlobalStyleApply,
                    onUndoGlobalStyle = onUndoGlobalStyle,
                    canUndoGlobalStyle = uiState.canUndoGlobalStyle,
                    onDuplicateCurrentPage = onDuplicateCurrentPage,
                    onSaveCurrentPageAsPreset = onSaveCurrentPageAsPreset,
                    onOpenThemeShare = onOpenThemeShare,
                    onResetStats = onResetStats,
                    onToggleMute = onToggleMute,
                    onAddWidget = onAddWidget,
                    onOpenHelp = onOpenHelp,
                    onConnectionShortcut = {
                        if (uiState.isConnected) {
                            onAction(CarMindAction.Disconnect)
                        } else if (uiState.isMockMode) {
                            onAction(CarMindAction.ActivateMockModeAndConnect)
                        } else {
                            onAction(CarMindAction.SelectDestination(CarMindDestination.OBD_CONNECT))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DashboardOverflowMenu(
    buttonSize: androidx.compose.ui.unit.Dp,
    isEditMode: Boolean,
    isAlertsMuted: Boolean,
    accentColor: Color,
    isSportModeActive: Boolean,
    isFloatingHudEnabled: Boolean,
    isConnected: Boolean,
    isMockMode: Boolean,
    currentPage: DashboardPage?,
    onToggleEditMode: () -> Unit,
    onCycleColumns: (Int) -> Unit,
    onSwapTwinDials: () -> Unit,
    onEditCurrentPage: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onToggleSportMode: () -> Unit,
    onToggleFloatingHud: () -> Unit,
    onOpenFloatingHudSettings: () -> Unit,
    onOpenConditionalAlerts: () -> Unit,
    onOpenPageManager: () -> Unit,
    onOpenGlobalSettings: () -> Unit,
    onOpenGlobalStyleApply: () -> Unit,
    onUndoGlobalStyle: () -> Unit,
    canUndoGlobalStyle: Boolean,
    onDuplicateCurrentPage: () -> Unit,
    onSaveCurrentPageAsPreset: () -> Unit,
    onOpenThemeShare: () -> Unit,
    onResetStats: () -> Unit,
    onToggleMute: () -> Unit,
    onAddWidget: () -> Unit,
    onOpenHelp: () -> Unit,
    onConnectionShortcut: () -> Unit
) {
    CarOverflowMenuButton(
        buttonSize = buttonSize,
        accentColor = accentColor
    ) { dismiss ->
        CarOverflowMenuItem(
            title = if (isEditMode) "إنهاء وضع التعديل ✓" else "تفعيل وضع التعديل",
            icon = if (isEditMode) CarMindIcons.Check else CarMindIcons.Edit,
            tint = if (isEditMode) CarColors.Amber else accentColor,
            onClick = {
                dismiss()
                onToggleEditMode()
            }
        )
        CarOverflowMenuItem(
            title = "إضافة عداد جديد",
            icon = CarMindIcons.Add,
            tint = accentColor,
            onClick = {
                dismiss()
                onAddWidget()
            }
        )
        if (currentPage != null) {
            CarOverflowMenuItem(
                title = "تعديل هذه الصفحة والكوكبيت",
                icon = CarMindIcons.Settings,
                onClick = {
                    dismiss()
                    onEditCurrentPage()
                }
            )
            if (currentPage.layoutStyle == DashboardLayoutStyle.TWIN_DIAL_COCKPIT) {
                CarOverflowMenuItem(
                    title = "تبديل موقع السرعة ⇄ RPM",
                    icon = CarMindIcons.Swap,
                    tint = accentColor,
                    onClick = {
                        dismiss()
                        onSwapTwinDials()
                    }
                )
            }
            if (currentPage.layoutStyle == DashboardLayoutStyle.CARPLAY_CARDS ||
                currentPage.layoutStyle == DashboardLayoutStyle.FULL_BLEED_WALL
            ) {
                val nextCols = when {
                    currentPage.autoColumns -> 2
                    currentPage.columns < 4 -> currentPage.columns + 1
                    else -> 2
                }
                CarOverflowMenuItem(
                    title = if (currentPage.autoColumns) {
                        "تغيير الأعمدة (حالياً: تلقائي -> $nextCols)"
                    } else {
                        "تغيير الأعمدة (حالياً: ${currentPage.columns} -> $nextCols)"
                    },
                    icon = CarMindIcons.Layers,
                    onClick = {
                        dismiss()
                        onCycleColumns(nextCols)
                    }
                )
            }
        }
        CarOverflowMenuItem(
            title = when {
                isConnected -> "قطع الاتصال الحالي"
                isMockMode -> "تشغيل المحاكاة الحية"
                else -> "ربط محول OBD2"
            },
            icon = if (isConnected) CarMindIcons.Stop else if (isMockMode) CarMindIcons.PlaySimulator else CarMindIcons.BluetoothConnect,
            tint = if (isConnected) CarColors.Crimson else CarColors.Emerald,
            onClick = {
                dismiss()
                onConnectionShortcut()
            }
        )
        HorizontalDivider(color = CarColors.BorderSubtle)
        CarOverflowMenuItem(
            title = "استوديو الثيمات والخامات",
            icon = CarMindIcons.Palette,
            tint = accentColor,
            onClick = {
                dismiss()
                onOpenThemeStudio()
            }
        )
        CarOverflowMenuItem(
            title = if (isSportModeActive) "إيقاف مود السبورت 🏎️" else "مود السبورت 🏎️",
            icon = CarMindIcons.Flag,
            tint = if (isSportModeActive) CarColors.Crimson else accentColor,
            onClick = {
                dismiss()
                onToggleSportMode()
            }
        )
        CarOverflowMenuItem(
            title = if (isFloatingHudEnabled) "إيقاف النافذة العائمة (Mini-HUD)" else "تشغيل النافذة العائمة (Mini-HUD)",
            icon = CarMindIcons.Monitor,
            tint = if (isFloatingHudEnabled) CarColors.Emerald else accentColor,
            onClick = {
                dismiss()
                onToggleFloatingHud()
            }
        )
        CarOverflowMenuItem(
            title = "تخصيص النافذة العائمة",
            icon = CarMindIcons.Tune,
            onClick = {
                dismiss()
                onOpenFloatingHudSettings()
            }
        )
        CarOverflowMenuItem(
            title = "التنبيهات الذكية المركّبة",
            icon = CarMindIcons.ShieldCheck,
            onClick = {
                dismiss()
                onOpenConditionalAlerts()
            }
        )
        HorizontalDivider(color = CarColors.BorderSubtle)
        CarOverflowMenuItem(
            title = "التنسيق الشامل (تطبيق على الجميع)",
            icon = CarMindIcons.Tune,
            tint = accentColor,
            onClick = {
                dismiss()
                onOpenGlobalStyleApply()
            }
        )
        if (canUndoGlobalStyle) {
            CarOverflowMenuItem(
                title = "تراجع عن آخر تنسيق شامل",
                icon = CarMindIcons.Refresh,
                tint = CarColors.Amber,
                onClick = {
                    dismiss()
                    onUndoGlobalStyle()
                }
            )
        }
        if (currentPage != null) {
            CarOverflowMenuItem(
                title = "استنساخ صفحة الطبلون",
                icon = CarMindIcons.Copy,
                tint = CarColors.Emerald,
                onClick = {
                    dismiss()
                    onDuplicateCurrentPage()
                }
            )
            CarOverflowMenuItem(
                title = "حفظ كقالب شخصي",
                icon = CarMindIcons.Layers,
                tint = CarColors.Amber,
                onClick = {
                    dismiss()
                    onSaveCurrentPageAsPreset()
                }
            )
        }
        CarOverflowMenuItem(
            title = "تصدير ومشاركة الثيم / QR",
            icon = CarMindIcons.Copy,
            onClick = {
                dismiss()
                onOpenThemeShare()
            }
        )
        HorizontalDivider(color = CarColors.BorderSubtle)
        CarOverflowMenuItem(
            title = "إدارة الصفحات والقوالب",
            icon = CarMindIcons.Layers,
            onClick = {
                dismiss()
                onOpenPageManager()
            }
        )
        CarOverflowMenuItem(
            title = "إعدادات اللوحة العامة",
            icon = CarMindIcons.Palette,
            onClick = {
                dismiss()
                onOpenGlobalSettings()
            }
        )
        CarOverflowMenuItem(
            title = "تصفير الإحصائيات ▲/▼/Ø",
            icon = CarMindIcons.Refresh,
            onClick = {
                dismiss()
                onResetStats()
            }
        )
        CarOverflowMenuItem(
            title = if (isAlertsMuted) "تفعيل التنبيهات" else "كتم التنبيهات",
            icon = if (isAlertsMuted) CarMindIcons.VolumeUp else CarMindIcons.VolumeOff,
            tint = if (isAlertsMuted) CarColors.Emerald else CarColors.Amber,
            onClick = {
                dismiss()
                onToggleMute()
            }
        )
        HorizontalDivider(color = CarColors.BorderSubtle)
        CarOverflowMenuItem(
            title = "شرح الشاشة ?",
            icon = CarMindIcons.HelpQuestion,
            tint = CarColors.Cyan,
            onClick = {
                dismiss()
                onOpenHelp()
            }
        )
    }
}

@Composable
private fun ToolbarActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isActive: Boolean,
    activeColor: Color,
    compactHeight: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = if (compactHeight) 40.dp else 48.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (isActive) activeColor.copy(alpha = 0.18f) else CarColors.SurfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) activeColor else CarColors.BorderSubtle
        )
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compactHeight) 8.dp else 10.dp,
                vertical = if (compactHeight) 6.dp else 8.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) activeColor else CarColors.TextPrimary,
                modifier = Modifier.size(if (compactHeight) 16.dp else 18.dp)
            )
            Text(
                text = label,
                style = Typography.labelMedium,
                color = if (isActive) activeColor else CarColors.TextPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SilentDtcBadgeChip(
    badgeState: SilentDtcBadgeState,
    isDismissed: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    if (isDismissed) return
    val faults = badgeState as? SilentDtcBadgeState.FaultsFound ?: return
    if (faults.totalActive <= 0) return

    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = if (compact) 40.dp else 44.dp),
        shape = RoundedCornerShape(10.dp),
        color = CarColors.CrimsonContainer,
        border = BorderStroke(1.5.dp, CarColors.Crimson)
    ) {
        Row(
            modifier = Modifier.padding(start = if (compact) 8.dp else 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = CarMindIcons.Warning,
                contentDescription = "تنبيه أعطال",
                tint = CarColors.Crimson,
                modifier = Modifier.size(if (compact) 15.dp else 17.dp)
            )
            Text(
                text = "يوجد ${CarBidi.formatInt(faults.totalActive)} عطل",
                style = Typography.labelLarge,
                color = CarColors.Crimson,
                maxLines = 1,
                softWrap = false
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = CarMindIcons.Close,
                    contentDescription = "إخفاء التنبيه",
                    tint = CarColors.Crimson,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

private data class HealthAnomalyEntry(
    val sensorId: String,
    val titleArabic: String,
    val readingText: String,
    val reasonArabic: String,
    val severity: TelemetrySeverity
)

@Composable
private fun DashboardHealthAnomaliesDialog(
    uiState: CarMindUiState,
    rawValues: Map<String, Float>,
    onDismiss: () -> Unit,
    onNavigateToSensor: (String) -> Unit,
    onNavigateToDtc: () -> Unit
) {
    val d = uiState.derived
    val t = uiState.telemetry
    val unsupported = uiState.unsupportedSensorIds
    val faultCount = uiState.dtcState.lastScanResult?.activeFaultCount ?: 0

    val entries = remember(t, d, uiState.dashboardConfig, unsupported, uiState.isConnected) {
        val list = ArrayList<HealthAnomalyEntry>()
        if (uiState.isConnected) {
            if ((d.coolantSeverity == TelemetrySeverity.DANGER || d.coolantSeverity == TelemetrySeverity.WARNING) &&
                SensorCatalog.ID_COOLANT !in unsupported
            ) {
                list.add(
                    HealthAnomalyEntry(
                        sensorId = SensorCatalog.ID_COOLANT,
                        titleArabic = "حرارة سائل التبريد",
                        readingText = CarBidi.isolateLtr("${t.coolantTemp} °C"),
                        reasonArabic = if (d.coolantSeverity == TelemetrySeverity.DANGER) "حرارة مرتفعة حرجة" else "حرارة أعلى من المعتاد",
                        severity = d.coolantSeverity
                    )
                )
            }
            if ((d.batterySeverity == TelemetrySeverity.DANGER || d.batterySeverity == TelemetrySeverity.WARNING) &&
                SensorCatalog.ID_BATTERY !in unsupported
            ) {
                list.add(
                    HealthAnomalyEntry(
                        sensorId = SensorCatalog.ID_BATTERY,
                        titleArabic = "جهد البطارية",
                        readingText = CarBidi.isolateLtr("${CarBidi.formatDecimal(t.batteryVoltage, 1)} V"),
                        reasonArabic = if (d.batterySeverity == TelemetrySeverity.DANGER) "جهد خارج النطاق الآمن" else "تنبيه جهد البطارية",
                        severity = d.batterySeverity
                    )
                )
            }
            if ((d.ltftSeverity == TelemetrySeverity.DANGER || d.ltftSeverity == TelemetrySeverity.WARNING) &&
                SensorCatalog.ID_LTFT !in unsupported
            ) {
                list.add(
                    HealthAnomalyEntry(
                        sensorId = SensorCatalog.ID_LTFT,
                        titleArabic = "تصحيح الوقود طويل المدى (LTFT)",
                        readingText = CarBidi.isolateLtr("${CarBidi.formatSignedDecimal(t.ltft, 1)}%"),
                        reasonArabic = if (d.ltftSeverity == TelemetrySeverity.DANGER) "انحراف حاد في الخليط (±10%+)" else "انحراف طفيف في الخليط",
                        severity = d.ltftSeverity
                    )
                )
            }
            if ((d.stftSeverity == TelemetrySeverity.DANGER || d.stftSeverity == TelemetrySeverity.WARNING) &&
                SensorCatalog.ID_STFT !in unsupported
            ) {
                list.add(
                    HealthAnomalyEntry(
                        sensorId = SensorCatalog.ID_STFT,
                        titleArabic = "تصحيح الوقود قصير المدى (STFT)",
                        readingText = CarBidi.isolateLtr("${CarBidi.formatSignedDecimal(t.stft, 1)}%"),
                        reasonArabic = if (d.stftSeverity == TelemetrySeverity.DANGER) "انحراف فوري حاد في الخليط" else "تصحيح وقود ملحوظ",
                        severity = d.stftSeverity
                    )
                )
            }
            if ((d.rpmSeverity == TelemetrySeverity.DANGER || d.rpmSeverity == TelemetrySeverity.WARNING) &&
                SensorCatalog.ID_RPM !in unsupported
            ) {
                list.add(
                    HealthAnomalyEntry(
                        sensorId = SensorCatalog.ID_RPM,
                        titleArabic = "دورات المحرك (RPM)",
                        readingText = CarBidi.isolateLtr("${t.rpm} RPM"),
                        reasonArabic = if (d.rpmSeverity == TelemetrySeverity.DANGER) "دوران بالمنطقة الحمراء" else "دوران مرتفع",
                        severity = d.rpmSeverity
                    )
                )
            }
            // Also include any custom widget threshold alert currently breached
            uiState.dashboardConfig.pages.flatMap { it.widgets }.forEach { w ->
                val rawVal = rawValues[w.sensorId]
                val calVal = rawVal?.let { it + w.style.calibrationOffset }
                val supp = w.sensorId !in unsupported
                if (list.none { it.sensorId == w.sensorId } &&
                    isWidgetAlertBreached(w, calVal, uiState.isConnected, supp, vehicleSpeedKmh = t.speed) &&
                    calVal != null
                ) {
                    val meta = SensorCatalog.findMetadata(w.sensorId)
                    list.add(
                        HealthAnomalyEntry(
                            sensorId = w.sensorId,
                            titleArabic = w.customTitle?.takeIf { it.isNotBlank() } ?: meta?.titleArabic ?: w.sensorId,
                            readingText = CarBidi.isolateLtr(
                                "${SensorCatalog.formatCalibratedValue(calVal, w.style.decimalPlaces, meta?.supportsSignedDisplay == true)} ${w.customUnit ?: meta?.defaultUnit ?: ""}".trim()
                            ),
                            reasonArabic = "تجاوز حد التنبيه المخصّص",
                            severity = TelemetrySeverity.DANGER
                        )
                    )
                }
            }
        }
        list
    }

    RtlDialogShell(
        titleArabic = "الحساسات المتجاوزة للحدود",
        subtitleArabic = "اضغط على أي حساس لفتح مؤشره وتفاصيله مباشرة",
        onDismiss = onDismiss,
        maxWidthDp = 460,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("إغلاق", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (faultCount > 0) {
                Surface(
                    onClick = onNavigateToDtc,
                    shape = RoundedCornerShape(12.dp),
                    color = CarColors.CrimsonContainer,
                    border = BorderStroke(1.dp, CarColors.Crimson)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "أكواد أعطال DTC مسجّلة (${CarBidi.formatInt(faultCount)})",
                            style = Typography.labelLarge,
                            color = CarColors.Crimson,
                            modifier = Modifier.weight(1f)
                        )
                        Text("عرض الأعطال ◀", style = Typography.labelMedium, color = CarColors.Crimson)
                    }
                }
            }

            if (entries.isEmpty()) {
                Surface(
                    color = CarColors.EmeraldContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Emerald.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = if (uiState.isConnected) {
                            "جميع الحساسات حالياً ضمن النطاق الطبيعي ✓"
                        } else {
                            "يرجى الاتصال بالسيارة أو المحاكاة لفحص القراءات المباشرة."
                        },
                        style = Typography.bodyMedium,
                        color = CarColors.TextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    )
                }
            } else {
                entries.forEach { item ->
                    val accent = item.severity.toCarColor()
                    Surface(
                        onClick = { onNavigateToSensor(item.sensorId) },
                        shape = RoundedCornerShape(12.dp),
                        color = CarColors.Background,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.titleArabic,
                                    style = Typography.labelLarge,
                                    color = CarColors.TextPrimary
                                )
                                Text(
                                    text = item.reasonArabic,
                                    style = Typography.labelSmall,
                                    color = accent
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = item.readingText,
                                    style = CarTypography.NumericSmall,
                                    color = accent
                                )
                                Icon(
                                    imageVector = CarMindIcons.Charts,
                                    contentDescription = "فتح الرسم",
                                    tint = CarColors.Cyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
