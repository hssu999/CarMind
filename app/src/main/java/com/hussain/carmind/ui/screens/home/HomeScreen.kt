package com.hussain.carmind.ui.screens.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.hussain.carmind.data.obd.ObdPermissions
import com.hussain.carmind.ui.common.FloatingHudSettingsDialog
import com.hussain.carmind.ui.common.OverlayPermissionExplanationDialog
import com.hussain.carmind.ui.common.SmartWarmUpBanner
import com.hussain.carmind.ui.common.ThemeStudioDialog
import com.hussain.carmind.ui.state.WarmUpBannerPhase

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.data.preferences.HomeCardIds
import com.hussain.carmind.data.preferences.HomeCardPreference
import com.hussain.carmind.data.preferences.HomeCardsStyle
import com.hussain.carmind.data.preferences.HomeSummaryMetricIds
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.ui.theme.CarScaledTypography
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.SilentDtcBadgeState
import com.hussain.carmind.domain.trip.TripHealthStatus
import com.hussain.carmind.domain.trip.TripRecorderPhase
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.CarOverflowMenuButton
import com.hussain.carmind.ui.common.CarOverflowMenuItem
import com.hussain.carmind.ui.common.ObdErrorArabicMapper
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.DiagnosticsTab
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.state.TripsFuelTab
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class HomeFeatureTile(
    val id: String,
    val titleArabic: String,
    val subtitleArabic: String,
    val icon: ImageVector,
    val accentColor: Color,
    val vibrantGradientStart: Color,
    val vibrantGradientEnd: Color,
    val badgeText: String? = null,
    val badgeColor: Color = CarColors.Crimson,
    val onClick: () -> Unit
)

/**
 * Infocar-inspired dark Arabic-first Home screen:
 * 1. Compact Header + Quick Multi-Vehicle Switcher + `⋮` overflow menu + optional Top Summary Card
 * 2. Prominent one-handed Emergency Voice Capture button ("في شي مو طبيعي الحين! 🎙️")
 * 3. Direct on-grid Home customization (hide `-`, drag/tap-to-swap, collapsible hidden cards bottom drawer,
 *    column count, card size compact/wide, show/hide top summary card) persisted in DataStore
 * 4. Active CarMind AI & Maintenance feature tiles
 */
@Composable
fun HomeScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    onBuildBackupJson: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var showVehiclesManagerDialog by rememberSaveable { mutableStateOf(false) }
    var showSummaryCustomizeDialog by rememberSaveable { mutableStateOf(false) }
    var showThemeStudioDialog by rememberSaveable { mutableStateOf(false) }
    var isHomeEditMode by rememberSaveable { mutableStateOf(false) }
    var swapSelectedCardId by remember { mutableStateOf<String?>(null) }
    val cardBoundsMap = remember { mutableStateMapOf<String, Rect>() }
    var showOverlayPermissionDialog by rememberSaveable { mutableStateOf(false) }
    val homeContext = androidx.compose.ui.platform.LocalContext.current
    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (ObdPermissions.hasOverlayPermission(homeContext)) {
            onAction(CarMindAction.SetFloatingHudEnabled(true))
        }
    }
    val toggleFloatingHudAction: () -> Unit = {
        if (uiState.preferences.floatingHudEnabled) {
            onAction(CarMindAction.SetFloatingHudEnabled(false))
        } else if (ObdPermissions.hasOverlayPermission(homeContext)) {
            onAction(CarMindAction.SetFloatingHudEnabled(true))
        } else {
            showOverlayPermissionDialog = true
        }
    }

    val faultCount = when {
        uiState.dtcState.silentBadgeState is SilentDtcBadgeState.FaultsFound ->
            uiState.dtcState.silentBadgeState.totalActive
        uiState.dtcState.lastScanResult != null && uiState.dtcState.lastScanResult.activeFaultCount > 0 ->
            uiState.dtcState.lastScanResult.activeFaultCount
        else -> 0
    }

    val liveTrip = uiState.tripsState.liveTripState
    val tripsCount = uiState.tripsState.trips.size
    val latestTrip = uiState.tripsState.trips.firstOrNull()

    val tripsBadgeText: String?
    val tripsBadgeColor: Color
    when (liveTrip.phase) {
        TripRecorderPhase.RECORDING -> {
            tripsBadgeText = "جاري التسجيل"
            tripsBadgeColor = CarColors.Emerald
        }
        TripRecorderPhase.PAUSED_WAITING_RESUME -> {
            tripsBadgeText = "متوقف مؤقتاً"
            tripsBadgeColor = CarColors.Amber
        }
        TripRecorderPhase.IDLE -> {
            tripsBadgeText = if (tripsCount > 0) "${CarBidi.formatInt(tripsCount)} رحلة" else null
            tripsBadgeColor = CarColors.Cyan
        }
    }

    val historyBadgeText = when (latestTrip?.healthStatus) {
        TripHealthStatus.WARNING -> "تنبيه"
        TripHealthStatus.WATCH -> "متابعة"
        else -> null
    }
    val historyBadgeColor = when (latestTrip?.healthStatus) {
        TripHealthStatus.WARNING -> CarColors.Crimson
        TripHealthStatus.WATCH -> CarColors.Amber
        else -> CarColors.Emerald
    }

    val pendingAiCount = uiState.aiState.pendingEmergencyCount
    val aiBadgeText = if (pendingAiCount > 0) {
        "${CarBidi.formatInt(pendingAiCount)} معلّق"
    } else if (uiState.aiState.reports.isNotEmpty()) {
        "${CarBidi.formatInt(uiState.aiState.reports.size)} تقرير"
    } else {
        null
    }

    val dueMaintenanceCount = uiState.maintenanceState.dueSoonOrOverdueCount
    val overdueMaintenanceCount = uiState.maintenanceState.overdueCount
    val maintenanceBadgeText = when {
        overdueMaintenanceCount > 0 -> "${CarBidi.formatInt(overdueMaintenanceCount)} متأخر"
        dueMaintenanceCount > 0 -> "${CarBidi.formatInt(dueMaintenanceCount)} قريب"
        else -> null
    }
    val maintenanceBadgeColor = if (overdueMaintenanceCount > 0) CarColors.Crimson else CarColors.Amber

    fun vibrantGradientPair(baseAccent: Color): Pair<Color, Color> {
        val deepAnchor = if (CarColors.IsLight) CarColors.TextPrimary else CarColors.Background
        val start = CarThemeCatalog.blendColors(baseAccent, deepAnchor, if (CarColors.IsLight) 0.24f else 0.34f)
        val end = CarThemeCatalog.blendColors(baseAccent, Color.Black, 0.08f)
        return start to end
    }

    val (dashboardStart, dashboardEnd) = vibrantGradientPair(CarColors.Cyan)
    val (tripsStart, tripsEnd) = vibrantGradientPair(CarColors.Emerald)
    val diagnosticsAccent = if (faultCount > 0) CarColors.Crimson else CarColors.Amber
    val (diagnosticsStart, diagnosticsEnd) = vibrantGradientPair(diagnosticsAccent)
    val (performanceStart, performanceEnd) = vibrantGradientPair(CarColors.Needle)
    val (aiStart, aiEnd) = vibrantGradientPair(CarColors.SecondaryAccent)
    val maintenanceAccent = when {
        overdueMaintenanceCount > 0 -> CarColors.Crimson
        dueMaintenanceCount > 0 -> CarColors.Amber
        else -> CarColors.Emerald
    }
    val (maintenanceStart, maintenanceEnd) = vibrantGradientPair(maintenanceAccent)

    val allTilesById = mapOf(
        HomeCardIds.DASHBOARD to HomeFeatureTile(
            id = HomeCardIds.DASHBOARD,
            titleArabic = "لوحة القيادة",
            subtitleArabic = "عدادات حية متعددة الصفحات ووضع HUD",
            icon = CarMindIcons.Dashboard,
            accentColor = CarColors.Cyan,
            vibrantGradientStart = dashboardStart,
            vibrantGradientEnd = dashboardEnd,
            onClick = { onAction(CarMindAction.SelectDestination(CarMindDestination.DASHBOARD)) }
        ),
        HomeCardIds.TRIPS_FUEL to HomeFeatureTile(
            id = HomeCardIds.TRIPS_FUEL,
            titleArabic = "الرحلات والوقود",
            subtitleArabic = "سجل الرحلات • كفاءة الوقود • أسلوب القيادة",
            icon = CarMindIcons.RouteTrip,
            accentColor = CarColors.Emerald,
            vibrantGradientStart = tripsStart,
            vibrantGradientEnd = tripsEnd,
            badgeText = tripsBadgeText ?: latestTrip?.let { "${CarBidi.formatInt(it.safeScore)}%" },
            badgeColor = if (tripsBadgeText != null) tripsBadgeColor else if ((latestTrip?.safeScore ?: 100) >= 80) CarColors.Emerald else CarColors.Amber,
            onClick = {
                onAction(CarMindAction.SelectTripsFuelTab(TripsFuelTab.TRIPS, navigateToHub = true))
            }
        ),
        HomeCardIds.DIAGNOSTICS to HomeFeatureTile(
            id = HomeCardIds.DIAGNOSTICS,
            titleArabic = "مركز التشخيص",
            subtitleArabic = "الأعطال DTC • المراقب المباشر • المؤشرات • المحرك",
            icon = CarMindIcons.DtcFaults,
            accentColor = diagnosticsAccent,
            vibrantGradientStart = diagnosticsStart,
            vibrantGradientEnd = diagnosticsEnd,
            badgeText = if (faultCount > 0) "${CarBidi.formatInt(faultCount)} عطل" else historyBadgeText,
            badgeColor = if (faultCount > 0) CarColors.Crimson else historyBadgeColor,
            onClick = {
                onAction(CarMindAction.SelectDiagnosticsTab(DiagnosticsTab.DTC, navigateToHub = true))
            }
        ),
        HomeCardIds.PERFORMANCE to HomeFeatureTile(
            id = HomeCardIds.PERFORMANCE,
            titleArabic = "مركز الأداء",
            subtitleArabic = "تسارع 0–200 والربع ميل واختبار الكبح",
            icon = CarMindIcons.Acceleration,
            accentColor = CarColors.Needle,
            vibrantGradientStart = performanceStart,
            vibrantGradientEnd = performanceEnd,
            onClick = { onAction(CarMindAction.SelectDestination(CarMindDestination.PERFORMANCE)) }
        ),
        HomeCardIds.AI_ADVISOR to HomeFeatureTile(
            id = HomeCardIds.AI_ADVISOR,
            titleArabic = "مستشار CarMind AI",
            subtitleArabic = "تقارير Gemini والأرشيف وتشخيص الطوارئ",
            icon = CarMindIcons.SparkAi,
            accentColor = CarColors.SecondaryAccent,
            vibrantGradientStart = aiStart,
            vibrantGradientEnd = aiEnd,
            badgeText = aiBadgeText,
            badgeColor = if (pendingAiCount > 0) CarColors.Amber else CarColors.Cyan,
            onClick = { onAction(CarMindAction.SelectDestination(CarMindDestination.AI_ADVISOR)) }
        ),
        HomeCardIds.GARAGE_MAINTENANCE to HomeFeatureTile(
            id = HomeCardIds.GARAGE_MAINTENANCE,
            titleArabic = "الصيانة والكراج",
            subtitleArabic = "القطع الاستهلاكية والمصاريف وإدارة السيارات",
            icon = CarMindIcons.MaintenanceWrench,
            accentColor = maintenanceAccent,
            vibrantGradientStart = maintenanceStart,
            vibrantGradientEnd = maintenanceEnd,
            badgeText = maintenanceBadgeText,
            badgeColor = maintenanceBadgeColor,
            onClick = { onAction(CarMindAction.SelectDestination(CarMindDestination.MAINTENANCE)) }
        )
    )

    val orderedCards = remember(uiState.preferences.homeCards) {
        HomeCardIds.reconcile(uiState.preferences.homeCards)
    }
    val visibleCardPrefs = remember(orderedCards) { orderedCards.filter { it.visible } }
    val hiddenCardPrefs = remember(orderedCards) { orderedCards.filter { !it.visible } }
    val visibleFeatures = remember(visibleCardPrefs, allTilesById) {
        visibleCardPrefs.mapNotNull { allTilesById[it.id] }
    }

    fun swapCardsById(firstId: String, secondId: String) {
        if (firstId == secondId) return
        val mutable = orderedCards.toMutableList()
        val firstIdx = mutable.indexOfFirst { it.id == firstId }
        val secondIdx = mutable.indexOfFirst { it.id == secondId }
        if (firstIdx >= 0 && secondIdx >= 0) {
            val tmp = mutable[firstIdx]
            mutable[firstIdx] = mutable[secondIdx]
            mutable[secondIdx] = tmp
            onAction(CarMindAction.SaveHomeCards(mutable))
        }
    }

    fun setCardVisibility(cardId: String, visible: Boolean) {
        if (!visible && visibleCardPrefs.size <= 1) {
            onAction(CarMindAction.ShowNotice("يجب بقاء بطاقة واحدة على الأقل في الرئيسية."))
            return
        }
        val updated = orderedCards.map { pref ->
            if (pref.id == cardId) pref.copy(visible = visible) else pref
        }
        onAction(CarMindAction.SaveHomeCards(updated))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CarColors.Background)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isWideScreen = maxWidth >= 600.dp
            val isSplitNarrow = maxWidth < 460.dp
            val prefCols = uiState.preferences.homeGridColumns
            val gridColumns = when {
                maxWidth < 340.dp -> 1
                isSplitNarrow -> 2
                prefCols in 2..4 -> prefCols
                // 3x2 on car head-units/landscape (>=600dp), 2x3 on mobile portrait
                maxWidth >= 600.dp -> 3
                else -> 2
            }
            val isCompactCards = uiState.preferences.homeCardCompact || isSplitNarrow

            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(
                    key = "home_top_header",
                    span = { GridItemSpan(gridColumns) }
                ) {
                    HomeTopControlCard(
                        uiState = uiState,
                        faultCount = faultCount,
                        isHomeEditMode = isHomeEditMode,
                        onOpenVehiclesManager = { showVehiclesManagerDialog = true },
                        onOpenSummaryMetricsCustomize = { showSummaryCustomizeDialog = true },
                        onToggleEditMode = {
                            isHomeEditMode = !isHomeEditMode
                            swapSelectedCardId = null
                        },
                        onToggleFloatingHud = toggleFloatingHudAction,
                        onOpenThemeStudio = { showThemeStudioDialog = true },
                        onAction = onAction
                    )
                }

                if (uiState.warmUpBanner.phase != WarmUpBannerPhase.HIDDEN) {
                    item(
                        key = "home_warmup_banner",
                        span = { GridItemSpan(gridColumns) }
                    ) {
                        SmartWarmUpBanner(warmUp = uiState.warmUpBanner)
                    }
                }

                if (uiState.preferences.showHomeSummaryCard) {
                    item(
                        key = "home_summary_strip",
                        span = { GridItemSpan(gridColumns) }
                    ) {
                        HomeTopSummaryCard(
                            uiState = uiState,
                            onLongPressCustomize = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showSummaryCustomizeDialog = true
                            }
                        )
                    }
                }

                item(
                    key = "home_emergency_cta",
                    span = { GridItemSpan(gridColumns) }
                ) {
                    HomeEmergencyCaptureButton(
                        pendingCount = pendingAiCount,
                        onClick = { onAction(CarMindAction.OpenEmergencyCaptureModal) }
                    )
                }

                item(
                    key = "home_features_header",
                    span = { GridItemSpan(gridColumns) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = if (isHomeEditMode) "تخصيص الشبكة مباشرة" else "الوظائف الرئيسية",
                                style = Typography.titleMedium,
                                color = if (isHomeEditMode) CarColors.Amber else CarColors.TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = when {
                                    isHomeEditMode && swapSelectedCardId != null ->
                                        "اضغط على أي بطاقة أخرى لتبديل المكان معها"
                                    isHomeEditMode ->
                                        "اضغط (-) للإخفاء، أو اسحب مطولاً / اضغط (⇄) لتبديل المكان"
                                    uiState.isConnected -> "بيانات حية نشطة"
                                    else -> "جاهز للربط"
                                },
                                style = Typography.labelSmall,
                                color = when {
                                    isHomeEditMode -> CarColors.Amber
                                    uiState.isConnected -> CarColors.Emerald
                                    else -> CarColors.TextSecondary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isHomeEditMode) {
                            Button(
                                onClick = {
                                    isHomeEditMode = false
                                    swapSelectedCardId = null
                                },
                                modifier = Modifier.heightIn(min = 44.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CarColors.Emerald,
                                    contentColor = CarColors.OnEmerald
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = CarMindIcons.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تم التعديل", style = Typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = visibleFeatures,
                    key = { _, tile -> tile.id }
                ) { _, feature ->
                    val isSwapSource = swapSelectedCardId == feature.id
                    HomeFeatureCard(
                        tile = feature,
                        cardsStyle = uiState.preferences.homeCardsStyle,
                        compact = isCompactCards,
                        isEditMode = isHomeEditMode,
                        isSwapSelected = isSwapSource,
                        isSwapTarget = isHomeEditMode && swapSelectedCardId != null && !isSwapSource,
                        onHideClick = { setCardVisibility(feature.id, false) },
                        onSwapToggle = {
                            swapSelectedCardId = if (isSwapSource) null else feature.id
                        },
                        onEditModeCardClick = {
                            val currentSource = swapSelectedCardId
                            if (currentSource == null) {
                                swapSelectedCardId = feature.id
                            } else if (currentSource == feature.id) {
                                swapSelectedCardId = null
                            } else {
                                swapCardsById(currentSource, feature.id)
                                swapSelectedCardId = null
                            }
                        },
                        onBoundsChanged = { rect -> cardBoundsMap[feature.id] = rect },
                        onDragSwapEnd = { dropPosition ->
                            val targetId = cardBoundsMap.entries
                                .firstOrNull { (id, rect) -> id != feature.id && rect.contains(dropPosition) }
                                ?.key
                            if (targetId != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                swapCardsById(feature.id, targetId)
                            }
                            swapSelectedCardId = null
                        },
                        onLongPressHaptic = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            swapSelectedCardId = feature.id
                        }
                    )
                }
            }
        }

        if (showVehiclesManagerDialog) {
            VehiclesManagerDialog(
                uiState = uiState,
                onAction = onAction,
                onDismiss = { showVehiclesManagerDialog = false }
            )
        }

        if (showSummaryCustomizeDialog) {
            HomeSummaryMetricsDialog(
                selectedMetricIds = uiState.preferences.homeSummaryMetricIds,
                onDismiss = { showSummaryCustomizeDialog = false },
                onSave = { picked ->
                    showSummaryCustomizeDialog = false
                    onAction(CarMindAction.SaveHomeSummaryMetrics(picked))
                }
            )
        }

        // Clean Bottom Drawer for hidden cards + deep Home layout customization
        AnimatedVisibility(visible = isHomeEditMode) {
            HomeEditBottomDrawer(
                hiddenCards = hiddenCardPrefs,
                allTilesById = allTilesById,
                selectedColumns = uiState.preferences.homeGridColumns,
                isCompactCards = uiState.preferences.homeCardCompact,
                showSummaryCard = uiState.preferences.showHomeSummaryCard,
                onRestoreCard = { id -> setCardVisibility(id, true) },
                onSelectColumns = { cols -> onAction(CarMindAction.UpdateHomeGridColumns(cols)) },
                onSelectCompact = { compact -> onAction(CarMindAction.UpdateHomeCardCompact(compact)) },
                onToggleShowSummary = { show -> onAction(CarMindAction.UpdateShowHomeSummaryCard(show)) },
                onResetDefaults = {
                    swapSelectedCardId = null
                    onAction(CarMindAction.ResetHomeCardsToDefault)
                    onAction(CarMindAction.UpdateHomeGridColumns(0))
                    onAction(CarMindAction.UpdateHomeCardCompact(false))
                    onAction(CarMindAction.UpdateShowHomeSummaryCard(true))
                },
                onDone = {
                    isHomeEditMode = false
                    swapSelectedCardId = null
                }
            )
        }

        if (showOverlayPermissionDialog) {
            OverlayPermissionExplanationDialog(
                onConfirmOpenSettings = {
                    showOverlayPermissionDialog = false
                    overlayPermissionLauncher.launch(
                        ObdPermissions.createOverlayPermissionIntent(homeContext)
                    )
                },
                onDismiss = { showOverlayPermissionDialog = false }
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeTopControlCard(
    uiState: CarMindUiState,
    faultCount: Int,
    isHomeEditMode: Boolean,
    onOpenVehiclesManager: () -> Unit,
    onOpenSummaryMetricsCustomize: () -> Unit,
    onToggleEditMode: () -> Unit,
    onToggleFloatingHud: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onAction: (CarMindAction) -> Unit
) {
    var vehicleSwitcherExpanded by remember { mutableStateOf(false) }
    val connectionColor = when (uiState.connectionState) {
        is ObdConnectionState.Connected ->
            if (uiState.isMockMode) CarColors.Cyan else CarColors.Emerald
        is ObdConnectionState.AdapterStandbyIgnitionOff,
        is ObdConnectionState.Connecting,
        is ObdConnectionState.Initializing -> CarColors.Amber
        is ObdConnectionState.Error -> CarColors.Crimson
        ObdConnectionState.Disconnected -> CarColors.Crimson.copy(alpha = 0.78f)
    }
    val showDtcAlert = faultCount > 0 && !uiState.dtcState.isAlertBannerDismissed
    val detectedVin = uiState.detectedNewVinPrompt

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, connectionColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Full-width Vehicle Identity + Switcher + Overflow Menu (prevents name clipping)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(13.dp),
                        color = connectionColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, connectionColor.copy(alpha = 0.5f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = CarMindIcons.Car,
                                contentDescription = null,
                                tint = connectionColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            onClick = { vehicleSwitcherExpanded = true },
                            color = Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = uiState.activeVehicle.name.ifBlank { uiState.preferences.vehicleName },
                                        style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = CarColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Icon(
                                        imageVector = CarMindIcons.ChevronDown,
                                        contentDescription = "تبديل السيارة",
                                        tint = CarColors.Cyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (uiState.activeVehicle.modelYear.isNotBlank()) {
                                    Text(
                                        text = "${uiState.activeVehicle.modelYear} • ${CarBidi.isolateLtr("${CarBidi.formatDecimal(uiState.activeVehicle.engineDisplacementLiters, 1)}L")}",
                                        style = Typography.labelSmall,
                                        color = CarColors.TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = vehicleSwitcherExpanded,
                            onDismissRequest = { vehicleSwitcherExpanded = false },
                            containerColor = CarColors.SurfaceElevated
                        ) {
                            uiState.vehicles.forEach { vehicle ->
                                val isSelected = vehicle.id == uiState.activeVehicle.id
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) CarMindIcons.CheckCircle else CarMindIcons.Car,
                                                contentDescription = null,
                                                tint = if (isSelected) CarColors.Cyan else CarColors.TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = vehicle.name,
                                                    style = Typography.labelLarge,
                                                    color = if (isSelected) CarColors.Cyan else CarColors.TextPrimary
                                                )
                                                val sub = buildString {
                                                    if (vehicle.modelYear.isNotBlank()) {
                                                        append("${vehicle.modelYear} • ")
                                                    }
                                                    append("${CarBidi.formatDecimal(vehicle.engineDisplacementLiters, 1)}L")
                                                    if (vehicle.odometerKm > 0f) {
                                                        append(" • ${CarBidi.formatInt(vehicle.odometerKm.roundToInt())} كم")
                                                    }
                                                }
                                                Text(
                                                    text = sub,
                                                    style = Typography.labelSmall,
                                                    color = CarColors.TextMuted
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        vehicleSwitcherExpanded = false
                                        if (!isSelected) {
                                            onAction(CarMindAction.SelectActiveVehicle(vehicle.id))
                                        }
                                    }
                                )
                            }
                            HorizontalDivider(color = CarColors.BorderSubtle)
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = CarMindIcons.Tune,
                                            contentDescription = null,
                                            tint = CarColors.Emerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "إدارة وإضافة السيارات...",
                                            style = Typography.labelLarge,
                                            color = CarColors.Emerald
                                        )
                                    }
                                },
                                onClick = {
                                    vehicleSwitcherExpanded = false
                                    onOpenVehiclesManager()
                                }
                            )
                        }
                    }
                }

                Surface(
                    onClick = { onAction(CarMindAction.ToggleSunlightBoost) },
                    modifier = Modifier.size(46.dp),
                    shape = RoundedCornerShape(13.dp),
                    color = if (uiState.preferences.sunlightBoostActive) CarColors.Amber else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        width = if (uiState.preferences.sunlightBoostActive) 1.6.dp else 1.dp,
                        color = if (uiState.preferences.sunlightBoostActive) CarColors.Amber else CarColors.Border
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = CarMindIcons.Sun,
                            contentDescription = "وضع الشمس الحارقة",
                            tint = if (uiState.preferences.sunlightBoostActive) CarColors.OnAmber else CarColors.Amber,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                CarOverflowMenuButton(buttonSize = 46.dp) { dismiss ->
                    CarOverflowMenuItem(
                        title = "استوديو الثيمات والمظهر",
                        icon = CarMindIcons.Palette,
                        tint = CarColors.Cyan,
                        onClick = {
                            dismiss()
                            onOpenThemeStudio()
                        }
                    )
                    CarOverflowMenuItem(
                        title = "ستايل البطاقات: ${uiState.preferences.homeCardsStyle.titleArabic}",
                        icon = CarMindIcons.Layers,
                        tint = CarColors.Cyan,
                        onClick = {
                            dismiss()
                            val entries = HomeCardsStyle.entries
                            val nextIdx = (entries.indexOf(uiState.preferences.homeCardsStyle) + 1) % entries.size
                            onAction(CarMindAction.UpdateHomeCardsStyle(entries[nextIdx]))
                        }
                    )
                    HorizontalDivider(color = CarColors.BorderSubtle)
                    CarOverflowMenuItem(
                        title = if (uiState.sportMode.isActive) "إيقاف مود السبورت 🏎️" else "مود السبورت 🏎️",
                        icon = CarMindIcons.Flag,
                        tint = if (uiState.sportMode.isActive) CarColors.Crimson else CarColors.Cyan,
                        onClick = {
                            dismiss()
                            onAction(CarMindAction.ToggleSportMode)
                        }
                    )
                    CarOverflowMenuItem(
                        title = if (uiState.preferences.floatingHudEnabled) {
                            "إيقاف النافذة العائمة (Mini-HUD)"
                        } else {
                            "تشغيل النافذة العائمة (Mini-HUD)"
                        },
                        icon = CarMindIcons.Monitor,
                        tint = if (uiState.preferences.floatingHudEnabled) CarColors.Emerald else CarColors.Cyan,
                        onClick = {
                            dismiss()
                            onToggleFloatingHud()
                        }
                    )
                    HorizontalDivider(color = CarColors.BorderSubtle)
                    CarOverflowMenuItem(
                        title = "تخصيص البطاقات الـ 3 العلوية",
                        icon = CarMindIcons.Charts,
                        tint = CarColors.Cyan,
                        onClick = {
                            dismiss()
                            onOpenSummaryMetricsCustomize()
                        }
                    )
                    CarOverflowMenuItem(
                        title = if (isHomeEditMode) "إنهاء تخصيص الرئيسية" else "تخصيص الرئيسية",
                        icon = CarMindIcons.Tune,
                        tint = CarColors.Cyan,
                        onClick = {
                            dismiss()
                            onToggleEditMode()
                        }
                    )
                    CarOverflowMenuItem(
                        title = "إنهاء وحفظ الرحلة الحالية",
                        icon = CarMindIcons.CheckCircle,
                        tint = CarColors.Emerald,
                        onClick = {
                            dismiss()
                            onAction(CarMindAction.FinishAndSaveCurrentTripNow)
                        }
                    )
                    HorizontalDivider(color = CarColors.BorderSubtle)
                    CarOverflowMenuItem(
                        title = if (uiState.isMockMode) {
                            "التبديل لوضع البلوتوث الحقيقي"
                        } else {
                            "تفعيل وضع المحاكاة السريع"
                        },
                        icon = if (uiState.isMockMode) CarMindIcons.BluetoothConnect else CarMindIcons.PlaySimulator,
                        tint = CarColors.Amber,
                        onClick = {
                            dismiss()
                            val nextMode = if (uiState.isMockMode) {
                                ObdEngineMode.BLUETOOTH
                            } else {
                                ObdEngineMode.MOCK
                            }
                            onAction(CarMindAction.SetEngineMode(nextMode))
                        }
                    )
                }
            }

            // Row 2: Connection Status + Connect / Disconnect Action Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(connectionColor)
                    )
                    Text(
                        text = ObdErrorArabicMapper.connectionStateTitle(
                            state = uiState.connectionState,
                            isMockMode = uiState.isMockMode
                        ),
                        style = Typography.labelLarge,
                        color = connectionColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (uiState.isConnected) {
                    OutlinedButton(
                        onClick = { onAction(CarMindAction.Disconnect) },
                        modifier = Modifier.heightIn(min = 46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, CarColors.Crimson.copy(alpha = 0.8f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CarColors.CrimsonContainer.copy(alpha = 0.45f),
                            contentColor = CarColors.Crimson
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (uiState.isMockMode) "إيقاف" else "قطع",
                            style = Typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            if (uiState.isMockMode) {
                                onAction(CarMindAction.ActivateMockModeAndConnect)
                            } else {
                                onAction(CarMindAction.SelectDestination(CarMindDestination.OBD_CONNECT))
                            }
                        },
                        modifier = Modifier.heightIn(min = 46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.isMockMode) CarMindIcons.PlaySimulator else CarMindIcons.BluetoothConnect,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (uiState.isMockMode) "تشغيل المحاكاة" else "اتصال OBD2",
                            style = Typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (detectedVin != null) {
                Surface(
                    color = CarColors.CyanContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تم قراءة رقم هيكل جديد (VIN)",
                                style = Typography.labelMedium,
                                color = CarColors.Cyan
                            )
                            Text(
                                text = CarBidi.isolateLtr(detectedVin),
                                style = CarTypography.NumericSmall,
                                color = CarColors.TextPrimary,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = { onAction(CarMindAction.LinkDetectedVinToActiveVehicle(detectedVin)) },
                            modifier = Modifier.heightIn(min = 40.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarColors.Cyan,
                                contentColor = CarColors.OnAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("ربط بالسيارة", style = Typography.labelSmall, maxLines = 1, softWrap = false)
                        }
                        IconButton(
                            onClick = { onAction(CarMindAction.DismissVinPrompt) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Close,
                                contentDescription = "تجاهل",
                                tint = CarColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (showDtcAlert) {
                Surface(
                    onClick = {
                        onAction(CarMindAction.SelectDiagnosticsTab(DiagnosticsTab.DTC, navigateToHub = true))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = CarColors.CrimsonContainer,
                    border = BorderStroke(1.5.dp, CarColors.Crimson.copy(alpha = 0.8f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Warning,
                                contentDescription = null,
                                tint = CarColors.Crimson,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "يوجد ${CarBidi.formatInt(faultCount)} عطل",
                                style = Typography.labelLarge,
                                color = CarColors.Crimson,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        IconButton(
                            onClick = { onAction(CarMindAction.DismissDtcAlertBanner) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Close,
                                contentDescription = "إخفاء تنبيه الأعطال",
                                tint = CarColors.Crimson,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class SummaryTileSpec(
    val label: String,
    val value: String,
    val unit: String,
    val accent: Color
)

private fun resolveHomeSummaryTile(metricId: String, uiState: CarMindUiState): SummaryTileSpec {
    val connected = uiState.isConnected
    val unsupported = uiState.unsupportedSensorIds
    val summary = uiState.sessionSummary
    val t = uiState.telemetry
    val d = uiState.derived
    val dash = CarBidi.isolateLtr("--")

    return when (metricId) {
        HomeSummaryMetricIds.COOLANT_TEMP -> {
            val isSupp = SensorCatalog.ID_COOLANT !in unsupported
            SummaryTileSpec(
                label = "حرارة المحرك",
                value = when {
                    !connected -> dash
                    !isSupp -> "غير مدعوم"
                    t.coolantTemp > 0 -> CarBidi.formatInt(t.coolantTemp)
                    summary.sampleCount > 0 -> CarBidi.formatInt(summary.avgCoolantTempC.roundToInt())
                    else -> dash
                },
                unit = if (isSupp) "°C" else "",
                accent = if (t.coolantTemp >= uiState.preferences.coolantAlertThresholdC) CarColors.Crimson else CarColors.Amber
            )
        }
        HomeSummaryMetricIds.AVG_SPEED -> SummaryTileSpec(
            label = "متوسط السرعة",
            value = if (connected && summary.sampleCount > 0) CarBidi.formatInt(summary.avgSpeedKmh.roundToInt()) else dash,
            unit = "km/h",
            accent = CarColors.Cyan
        )
        HomeSummaryMetricIds.BATTERY_VOLTAGE -> {
            val isSupp = SensorCatalog.ID_BATTERY !in unsupported
            SummaryTileSpec(
                label = "جهد البطارية",
                value = when {
                    !connected -> dash
                    !isSupp -> "غير مدعوم"
                    t.batteryVoltage > 0.5f -> CarBidi.formatDecimal(t.batteryVoltage, 1)
                    else -> dash
                },
                unit = if (isSupp) "V" else "",
                accent = if (t.batteryVoltage in 0.5f..uiState.preferences.batteryLowAlertThresholdV) CarColors.Crimson else CarColors.Cyan
            )
        }
        HomeSummaryMetricIds.FUEL_FLOW -> SummaryTileSpec(
            label = "استهلاك L/h",
            value = if (connected) CarBidi.formatDecimal(d.fuelFlowLitersPerHour, 2) else dash,
            unit = "L/h",
            accent = CarColors.Amber
        )
        HomeSummaryMetricIds.RPM -> {
            val isSupp = SensorCatalog.ID_RPM !in unsupported
            SummaryTileSpec(
                label = "دورات المحرك",
                value = when {
                    !connected -> dash
                    !isSupp -> "غير مدعوم"
                    else -> CarBidi.formatInt(t.rpm)
                },
                unit = if (isSupp) "RPM" else "",
                accent = CarColors.Emerald
            )
        }
        HomeSummaryMetricIds.DISTANCE_KM -> {
            val dist = uiState.tripsState.liveTripState.distanceKm
            SummaryTileSpec(
                label = "مسافة الرحلة",
                value = if (connected) CarBidi.formatDecimal(dist, 1) else dash,
                unit = "km",
                accent = CarColors.Cyan
            )
        }
        HomeSummaryMetricIds.INSTANT_FUEL_ECONOMY -> SummaryTileSpec(
            label = "الصرف اللحظي",
            value = if (connected && d.fuelEconomyKmPerL > 0.1f) CarBidi.formatDecimal(d.fuelEconomyKmPerL, 1) else dash,
            unit = "km/L",
            accent = CarColors.Emerald
        )
        HomeSummaryMetricIds.STFT -> {
            val isSupp = SensorCatalog.ID_STFT !in unsupported
            SummaryTileSpec(
                label = "STFT الوقود",
                value = if (!connected) dash else if (!isSupp) "غير مدعوم" else CarBidi.formatSignedDecimal(t.stft, 1),
                unit = if (isSupp) "%" else "",
                accent = CarColors.Amber
            )
        }
        HomeSummaryMetricIds.LTFT -> {
            val isSupp = SensorCatalog.ID_LTFT !in unsupported
            SummaryTileSpec(
                label = "LTFT الوقود",
                value = if (!connected) dash else if (!isSupp) "غير مدعوم" else CarBidi.formatSignedDecimal(t.ltft, 1),
                unit = if (isSupp) "%" else "",
                accent = CarColors.Cyan
            )
        }
        else -> SummaryTileSpec(
            label = "كفاءة الرحلة",
            value = if (connected && summary.avgFuelEconomyKmPerL > 0.1f) CarBidi.formatDecimal(summary.avgFuelEconomyKmPerL, 1) else dash,
            unit = "km/L",
            accent = CarColors.Emerald
        )
    }
}

private fun summaryMetricTitle(metricId: String): String = when (metricId) {
    HomeSummaryMetricIds.TRIP_AVG_FUEL_ECONOMY -> "متوسط كفاءة الرحلة (km/L)"
    HomeSummaryMetricIds.COOLANT_TEMP -> "حرارة سائل التبريد (°C)"
    HomeSummaryMetricIds.AVG_SPEED -> "متوسط السرعة (km/h)"
    HomeSummaryMetricIds.BATTERY_VOLTAGE -> "جهد البطارية (V)"
    HomeSummaryMetricIds.FUEL_FLOW -> "معدل صرف الوقود (L/h)"
    HomeSummaryMetricIds.RPM -> "دورات المحرك (RPM)"
    HomeSummaryMetricIds.DISTANCE_KM -> "مسافة الرحلة الحالية (km)"
    HomeSummaryMetricIds.INSTANT_FUEL_ECONOMY -> "الكفاءة اللحظية (km/L)"
    HomeSummaryMetricIds.STFT -> "تصحيح الوقود القصير STFT (%)"
    HomeSummaryMetricIds.LTFT -> "تصحيح الوقود الطويل LTFT (%)"
    else -> metricId
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeTopSummaryCard(
    uiState: CarMindUiState,
    onLongPressCustomize: () -> Unit
) {
    val metricIds = remember(uiState.preferences.homeSummaryMetricIds) {
        HomeSummaryMetricIds.reconcile(uiState.preferences.homeSummaryMetricIds)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPressCustomize
            ),
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth < 360.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    metricIds.forEach { metricId ->
                        val spec = resolveHomeSummaryTile(metricId, uiState)
                        HomeSummaryMetricTile(
                            label = spec.label,
                            value = spec.value,
                            unit = spec.unit,
                            accentColor = spec.accent,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    metricIds.forEach { metricId ->
                        val spec = resolveHomeSummaryTile(metricId, uiState)
                        HomeSummaryMetricTile(
                            label = spec.label,
                            value = spec.value,
                            unit = spec.unit,
                            accentColor = spec.accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSummaryMetricsDialog(
    selectedMetricIds: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var picked by remember(selectedMetricIds) {
        mutableStateOf(HomeSummaryMetricIds.reconcile(selectedMetricIds))
    }

    RtlDialogShell(
        titleArabic = "تخصيص البطاقات الـ 3 العلوية",
        subtitleArabic = "اختر بالضبط 3 مؤشرات لتظهر في شريط الملخص (${CarBidi.formatInt(picked.size)}/3)",
        onDismiss = onDismiss,
        maxWidthDp = 460,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                    Text("إلغاء", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = { onSave(picked) },
                    enabled = picked.size == 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("حفظ الاختيار", maxLines = 1, softWrap = false)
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
            HomeSummaryMetricIds.ALL_ORDERED.forEach { metricId ->
                val isSelected = metricId in picked
                val orderNum = picked.indexOf(metricId) + 1
                Surface(
                    onClick = {
                        picked = if (isSelected) {
                            picked.filterNot { it == metricId }
                        } else if (picked.size < 3) {
                            picked + metricId
                        } else {
                            picked.drop(1) + metricId
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) CarColors.CyanContainer else CarColors.Background,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = summaryMetricTitle(metricId),
                            style = Typography.bodyMedium,
                            color = if (isSelected) CarColors.Cyan else CarColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Surface(
                                color = CarColors.Cyan,
                                shape = CircleShape,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = CarBidi.formatInt(orderNum),
                                        style = Typography.labelSmall,
                                        color = CarColors.Background
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeEmergencyCaptureButton(
    pendingCount: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp),
        shape = RoundedCornerShape(18.dp),
        color = CarColors.CrimsonContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.5.dp, CarColors.Crimson.copy(alpha = 0.85f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    color = CarColors.Crimson
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = CarMindIcons.Mic,
                            contentDescription = null,
                            tint = CarColors.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "في شي مو طبيعي الحين! 🎙️",
                        style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "تسجيل صوتي فوري + لقطة آخر 30 ثانية لتشخيص Gemini",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (pendingCount > 0) {
                Surface(
                    color = CarColors.AmberContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CarColors.Amber)
                ) {
                    Text(
                        text = "${CarBidi.formatInt(pendingCount)} معلّق",
                        style = Typography.labelSmall,
                        color = CarColors.Amber,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSummaryMetricTile(
    label: String,
    value: String,
    unit: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CarColors.CardBackground,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, CarColors.Border)
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(CarColors.CardBackground, CarColors.CardGradientEnd)
                    )
                )
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = CarScaledTypography.sensorLabel(),
                color = CarColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = value,
                    style = CarScaledTypography.numericLarge().copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = CarBidi.isolateLtr(unit),
                    style = Typography.labelMedium,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeFeatureCard(
    tile: HomeFeatureTile,
    cardsStyle: HomeCardsStyle,
    compact: Boolean,
    isEditMode: Boolean,
    isSwapSelected: Boolean,
    isSwapTarget: Boolean,
    onHideClick: () -> Unit,
    onSwapToggle: () -> Unit,
    onEditModeCardClick: () -> Unit,
    onBoundsChanged: (Rect) -> Unit,
    onDragSwapEnd: (Offset) -> Unit,
    onLongPressHaptic: () -> Unit
) {
    var localBounds by remember { mutableStateOf(Rect.Zero) }
    var dragAccum by remember { mutableStateOf(Offset.Zero) }

    val isVibrant = cardsStyle == HomeCardsStyle.VIBRANT_COLORED && !isSwapSelected
    val isBoldOutlined = cardsStyle == HomeCardsStyle.BOLD_OUTLINED

    val borderColor = when {
        isSwapSelected -> CarColors.Amber
        isSwapTarget -> CarColors.Cyan
        isVibrant -> Color.White.copy(alpha = 0.28f)
        isBoldOutlined -> tile.accentColor
        isEditMode -> CarColors.Border
        else -> CarColors.Border
    }

    val dragModifier = if (isEditMode) {
        Modifier
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                localBounds = rect
                onBoundsChanged(rect)
            }
            .pointerInput(tile.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        dragAccum = Offset.Zero
                        onLongPressHaptic()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragAccum += dragAmount
                    },
                    onDragEnd = {
                        val dropCenter = localBounds.center + dragAccum
                        onDragSwapEnd(dropCenter)
                        dragAccum = Offset.Zero
                    },
                    onDragCancel = {
                        dragAccum = Offset.Zero
                    }
                )
            }
    } else {
        Modifier
    }

    val backgroundBrush = when {
        isSwapSelected -> Brush.verticalGradient(listOf(CarColors.AmberContainer, CarColors.CardBackground))
        isVibrant -> Brush.verticalGradient(listOf(tile.vibrantGradientStart, tile.vibrantGradientEnd))
        isBoldOutlined -> Brush.verticalGradient(listOf(CarColors.CardBackground, CarColors.CardBackground))
        else -> Brush.verticalGradient(listOf(CarColors.CardBackground, CarColors.CardGradientEnd))
    }

    val vibrantMid = CarThemeCatalog.blendColors(tile.vibrantGradientStart, tile.vibrantGradientEnd, 0.5f)
    val vibrantForeground = CarColors.contrastForegroundFor(vibrantMid)
    val titleColor = if (isVibrant) vibrantForeground else CarColors.TextPrimary
    val subtitleColor = if (isVibrant) vibrantForeground.copy(alpha = 0.86f) else CarColors.TextSecondary

    Surface(
        onClick = {
            if (isEditMode) onEditModeCardClick() else tile.onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 86.dp else 124.dp)
            .then(dragModifier),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = when {
                isSwapSelected || isSwapTarget || isBoldOutlined -> 2.2.dp
                else -> 1.2.dp
            },
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(backgroundBrush)
                .padding(if (compact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            if (isEditMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onSwapToggle,
                        modifier = Modifier.heightIn(min = 36.dp),
                        shape = RoundedCornerShape(9.dp),
                        color = if (isSwapSelected) CarColors.Amber else CarColors.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isSwapSelected) CarColors.Amber else CarColors.Cyan.copy(alpha = 0.6f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Swap,
                                contentDescription = "تبديل المكان",
                                tint = if (isSwapSelected) CarColors.OnAmber else CarColors.Cyan,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isSwapSelected) "محدد" else if (isSwapTarget) "ضع هنا" else "تبديل",
                                style = Typography.labelSmall,
                                color = if (isSwapSelected) CarColors.OnAmber else CarColors.Cyan,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Surface(
                        onClick = onHideClick,
                        modifier = Modifier.size(36.dp),
                        shape = RoundedCornerShape(9.dp),
                        color = CarColors.CrimsonContainer,
                        border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.7f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = CarMindIcons.Remove,
                                contentDescription = "إخفاء البطاقة",
                                tint = CarColors.Crimson,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val iconBoxSize = when {
                    compact -> 40.dp
                    isBoldOutlined || isVibrant -> 50.dp
                    else -> 46.dp
                }
                val iconGlyphSize = when {
                    compact -> 22.dp
                    isBoldOutlined || isVibrant -> 28.dp
                    else -> 24.dp
                }
                Surface(
                    modifier = Modifier.size(iconBoxSize),
                    shape = RoundedCornerShape(13.dp),
                    color = if (isVibrant) vibrantForeground.copy(alpha = 0.18f) else tile.accentColor.copy(alpha = 0.16f),
                    border = BorderStroke(
                        width = if (isBoldOutlined) 1.5.dp else 1.dp,
                        color = if (isVibrant) vibrantForeground.copy(alpha = 0.42f) else tile.accentColor.copy(alpha = 0.55f)
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = tile.icon,
                            contentDescription = tile.titleArabic,
                            tint = if (isVibrant) vibrantForeground else tile.accentColor,
                            modifier = Modifier.size(iconGlyphSize)
                        )
                    }
                }

                if (!isEditMode && !tile.badgeText.isNullOrBlank()) {
                    Surface(
                        color = if (isVibrant) vibrantForeground.copy(alpha = 0.92f) else tile.badgeColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isVibrant) vibrantForeground else tile.badgeColor.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = tile.badgeText,
                            style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isVibrant) CarColors.contrastForegroundFor(vibrantForeground) else CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = tile.titleArabic,
                    style = if (compact) Typography.titleSmall else CarScaledTypography.sensorTitle().copy(fontWeight = FontWeight.Bold),
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    Text(
                        text = tile.subtitleArabic,
                        style = Typography.bodyMedium,
                        color = subtitleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeEditBottomDrawer(
    hiddenCards: List<HomeCardPreference>,
    allTilesById: Map<String, HomeFeatureTile>,
    selectedColumns: Int,
    isCompactCards: Boolean,
    showSummaryCard: Boolean,
    onRestoreCard: (String) -> Unit,
    onSelectColumns: (Int) -> Unit,
    onSelectCompact: (Boolean) -> Unit,
    onToggleShowSummary: (Boolean) -> Unit,
    onResetDefaults: () -> Unit,
    onDone: () -> Unit
) {
    var drawerExpanded by rememberSaveable { mutableStateOf(true) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (drawerExpanded) Modifier.heightIn(max = 310.dp) else Modifier
            ),
        color = CarColors.SurfaceElevated,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (drawerExpanded) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (drawerExpanded) "تخصيص البطاقات (${CarBidi.formatInt(hiddenCards.size)} مخفية)" else "وضع التخصيص نشط",
                    style = Typography.titleSmall,
                    color = CarColors.Cyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { drawerExpanded = !drawerExpanded },
                    modifier = Modifier.heightIn(min = 40.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CarColors.Border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (drawerExpanded) "طي الدرج ▼" else "توسيع الدرج ▲",
                        style = Typography.labelMedium,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Button(
                    onClick = onDone,
                    modifier = Modifier.heightIn(min = 40.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "حفظ",
                        style = Typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (drawerExpanded) {
                // Hidden cards shelf
                if (hiddenCards.isEmpty()) {
                    Text(
                        text = "جميع البطاقات ظاهرة حالياً على الشبكة (اضغط - على أي بطاقة لإخفائها هنا).",
                        style = Typography.labelSmall,
                        color = CarColors.TextMuted
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        hiddenCards.forEach { hidden ->
                            val meta = allTilesById[hidden.id] ?: return@forEach
                            Surface(
                                onClick = { onRestoreCard(hidden.id) },
                                modifier = Modifier.heightIn(min = 44.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = CarColors.Surface,
                                border = BorderStroke(1.dp, meta.accentColor.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = CarMindIcons.Add,
                                        contentDescription = null,
                                        tint = CarColors.Emerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Icon(
                                        imageVector = meta.icon,
                                        contentDescription = null,
                                        tint = meta.accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = meta.titleArabic,
                                        style = Typography.labelMedium,
                                        color = CarColors.TextPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = CarColors.BorderSubtle)

                // Deep options: Columns & Card Size
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("الأعمدة:", style = Typography.labelMedium, color = CarColors.TextSecondary)
                        listOf(0 to "تلقائي", 2 to "2", 3 to "3", 4 to "4").forEach { (cols, label) ->
                            val selected = selectedColumns == cols
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectColumns(cols) },
                                label = {
                                    Text(
                                        text = if (cols > 0) CarBidi.formatInt(cols) else label,
                                        style = Typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CarColors.Surface,
                                    selectedContainerColor = CarColors.CyanContainer,
                                    selectedLabelColor = CarColors.Cyan
                                )
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("الحجم:", style = Typography.labelMedium, color = CarColors.TextSecondary)
                        FilterChip(
                            selected = !isCompactCards,
                            onClick = { onSelectCompact(false) },
                            label = { Text("واسع", style = Typography.labelSmall, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CarColors.Surface,
                                selectedContainerColor = CarColors.EmeraldContainer,
                                selectedLabelColor = CarColors.Emerald
                            )
                        )
                        FilterChip(
                            selected = isCompactCards,
                            onClick = { onSelectCompact(true) },
                            label = { Text("مدمج", style = Typography.labelSmall, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CarColors.Surface,
                                selectedContainerColor = CarColors.EmeraldContainer,
                                selectedLabelColor = CarColors.Emerald
                            )
                        )
                    }
                }

                // Show/Hide top summary card + Reset to default
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "إظهار الملخص العلوي",
                        style = Typography.labelMedium,
                        color = CarColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = showSummaryCard,
                        onCheckedChange = onToggleShowSummary,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CarColors.OnAccent,
                            checkedTrackColor = CarColors.Cyan
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onResetDefaults) {
                        Text(
                            text = "استعادة الترتيب الافتراضي",
                            style = Typography.labelMedium,
                            color = CarColors.Amber,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
