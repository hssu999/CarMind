package com.hussain.carmind.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.provider.Settings
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussain.carmind.data.preferences.NavigationLayoutMode
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.SilentDtcBadgeState
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.ConditionalAlertBannerOverlay
import com.hussain.carmind.ui.common.EndOfTripPopupCard
import com.hussain.carmind.ui.common.ShiftLightOverlay
import com.hussain.carmind.ui.screens.ai.AiAdvisorScreen
import com.hussain.carmind.ui.screens.ai.EmergencyCaptureDialog
import com.hussain.carmind.ui.screens.connect.ObdConnectScreen
import com.hussain.carmind.ui.screens.dashboard.DashboardScreen
import com.hussain.carmind.ui.screens.home.HomeScreen
import com.hussain.carmind.ui.screens.hubs.DiagnosticsHubScreen
import com.hussain.carmind.ui.screens.hubs.TripsFuelHubScreen
import com.hussain.carmind.ui.screens.maintenance.MaintenanceScreen
import com.hussain.carmind.ui.screens.performance.PerformanceScreen
import com.hussain.carmind.ui.screens.settings.SettingsScreen
import com.hussain.carmind.ui.screens.trips.TripMapScreen
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.DiagnosticsTab
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.Typography
import com.hussain.carmind.ui.viewmodel.CarMindViewModel

/**
 * Root CarMind Automotive UI Shell featuring an RTL Side Navigation Rail
 * (with automatic compact split-screen adaptation) and 4 car-grade screens.
 */
@Composable
fun CarMindApp(
    viewModel: CarMindViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    CarMindAppContent(
        uiState = uiState,
        onAction = viewModel::onAction,
        onBuildBackupJson = viewModel::buildBackupJson,
        modifier = modifier
    )
}

@Composable
fun CarMindAppContent(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    onBuildBackupJson: () -> String = { "{}" },
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isFullscreenDashboard = uiState.isFullscreenMode &&
        uiState.currentDestination == CarMindDestination.DASHBOARD
    val isTripMapDestination = uiState.currentDestination == CarMindDestination.TRIP_MAP

    BackHandler(enabled = isFullscreenDashboard || uiState.currentDestination != CarMindDestination.HOME) {
        if (isFullscreenDashboard) {
            onAction(CarMindAction.ToggleFullscreenMode)
        } else if (isTripMapDestination) {
            onAction(CarMindAction.CloseTripMap)
        } else {
            onAction(CarMindAction.SelectDestination(CarMindDestination.HOME))
        }
    }

    LaunchedEffect(uiState.uiNoticeMessage) {
        val msg = uiState.uiNoticeMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
            onAction(CarMindAction.DismissNotice)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(CarColors.Background),
        containerColor = CarColors.Background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                key(data) {
                    val dismissState = rememberSwipeToDismissBoxState()
                    LaunchedEffect(dismissState.currentValue) {
                        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
                            data.dismiss()
                        }
                    }
                    SwipeToDismissBox(
                        state = dismissState,
                        backgroundContent = {}
                    ) {
                        Snackbar(
                            snackbarData = data,
                            containerColor = CarColors.SurfaceElevated,
                            contentColor = CarColors.TextPrimary,
                            actionColor = CarColors.Cyan,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isFullscreenDashboard = uiState.isFullscreenMode &&
                uiState.currentDestination == CarMindDestination.DASHBOARD
            val isFullViewport = isFullscreenDashboard || uiState.currentDestination == CarMindDestination.TRIP_MAP
            val useBottomNavigation = when (uiState.preferences.navigationLayoutMode) {
                NavigationLayoutMode.AUTO -> maxWidth < 600.dp
                NavigationLayoutMode.SIDE_ALWAYS -> false
                NavigationLayoutMode.BOTTOM_ALWAYS -> true
            }
            val isShortHeight = maxHeight < 480.dp
            val railWidth = if (isShortHeight) 68.dp else 72.dp

            if (isFullViewport) {
                DestinationHost(
                    uiState = uiState,
                    onAction = onAction,
                    onBuildBackupJson = onBuildBackupJson,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (useBottomNavigation) {
                Column(modifier = Modifier.fillMaxSize()) {
                    DestinationHost(
                        uiState = uiState,
                        onAction = onAction,
                        onBuildBackupJson = onBuildBackupJson,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    CompactSplitBottomNav(
                        currentDestination = uiState.currentDestination,
                        onSelect = { onAction(CarMindAction.SelectDestination(it)) }
                    )
                }
            } else {
                Row(modifier = Modifier.fillMaxSize()) {
                    CarNavigationRail(
                        uiState = uiState,
                        railWidth = railWidth,
                        isCompactHeight = isShortHeight,
                        onSelect = { onAction(CarMindAction.SelectDestination(it)) }
                    )
                    DestinationHost(
                        uiState = uiState,
                        onAction = onAction,
                        onBuildBackupJson = onBuildBackupJson,
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f)
                    )
                }
            }

            if (uiState.aiState.emergencyDraft != null) {
                EmergencyCaptureDialog(
                    uiState = uiState,
                    onAction = onAction
                )
            }

            uiState.activeConditionalAlert?.let { activeAlert ->
                ConditionalAlertBannerOverlay(
                    alert = activeAlert,
                    onDismiss = { onAction(CarMindAction.DismissActiveConditionalAlert) },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }

            uiState.endOfTripPopup?.let { tripPopup ->
                EndOfTripPopupCard(
                    popup = tripPopup,
                    onDismiss = { onAction(CarMindAction.DismissEndOfTripPopup) },
                    onFinishAndSaveNow = { onAction(CarMindAction.SaveAndCloseEndOfTripPopupNow) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                )
            }

            ShiftLightOverlay(
                shiftLight = uiState.shiftLight,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun DestinationHost(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    onBuildBackupJson: () -> String,
    modifier: Modifier = Modifier
) {
    val badgeState = uiState.dtcState.silentBadgeState
    val onDtcTab = uiState.currentDestination == CarMindDestination.DIAGNOSTICS &&
        uiState.selectedDiagnosticsTab == DiagnosticsTab.DTC
    val showExternalDtcBanner = uiState.currentDestination != CarMindDestination.HOME &&
        uiState.currentDestination != CarMindDestination.DASHBOARD &&
        !onDtcTab &&
        !uiState.dtcState.isAlertBannerDismissed &&
        badgeState is SilentDtcBadgeState.FaultsFound &&
        badgeState.totalActive > 0

    Column(modifier = modifier) {
        if (showExternalDtcBanner && badgeState is SilentDtcBadgeState.FaultsFound) {
            GlobalSilentDtcStrip(
                faultCount = badgeState.totalActive,
                onOpenDtc = {
                    onAction(CarMindAction.SelectDiagnosticsTab(DiagnosticsTab.DTC, navigateToHub = true))
                },
                onDismiss = { onAction(CarMindAction.DismissDtcAlertBanner) }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val context = LocalContext.current
            val reduceMotion = remember(context) {
                runCatching {
                    Settings.Global.getFloat(
                        context.contentResolver,
                        Settings.Global.ANIMATOR_DURATION_SCALE,
                        1f
                    ) == 0f
                }.getOrDefault(false)
            }
            Crossfade(
                targetState = uiState.currentDestination,
                animationSpec = tween(durationMillis = if (reduceMotion) 0 else 160),
                label = "DestinationCrossfade"
            ) { destination ->
                when (destination) {
                    CarMindDestination.HOME -> HomeScreen(
                        uiState = uiState,
                        onAction = onAction,
                        onBuildBackupJson = onBuildBackupJson
                    )

                    CarMindDestination.DASHBOARD -> DashboardScreen(
                        uiState = uiState,
                        onAction = onAction
                    )

                    CarMindDestination.TRIPS_FUEL -> TripsFuelHubScreen(
                        uiState = uiState,
                        onAction = onAction
                    )

                    CarMindDestination.DIAGNOSTICS -> DiagnosticsHubScreen(
                        uiState = uiState,
                        onAction = onAction
                    )

                    CarMindDestination.TRIP_MAP -> TripMapScreen(
                        uiState = uiState,
                        onAction = onAction
                    )

                    CarMindDestination.AI_ADVISOR -> AiAdvisorScreen(
                        uiState = uiState,
                        onAction = onAction
                    )

                    CarMindDestination.MAINTENANCE -> MaintenanceScreen(
                        uiState = uiState,
                        onAction = onAction,
                        onBuildBackupJson = onBuildBackupJson
                    )

                    CarMindDestination.PERFORMANCE -> PerformanceScreen(
                        uiState = uiState,
                        onAction = onAction
                    )

                    CarMindDestination.OBD_CONNECT -> ObdConnectScreen(
                        uiState = uiState,
                        onAction = onAction
                    )

                    CarMindDestination.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        onAction = onAction,
                        onBuildBackupJson = onBuildBackupJson
                    )
                }
            }
        }
    }
}

@Composable
private fun GlobalSilentDtcStrip(
    faultCount: Int,
    onOpenDtc: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        onClick = onOpenDtc,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        color = CarColors.CrimsonContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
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
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp)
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

@Composable
private fun CarNavigationRail(
    uiState: CarMindUiState,
    railWidth: Dp,
    isCompactHeight: Boolean,
    onSelect: (CarMindDestination) -> Unit
) {
    val statusDotColor = when (uiState.connectionState) {
        is ObdConnectionState.Connected ->
            if (uiState.isMockMode) CarColors.Cyan else CarColors.Emerald
        is ObdConnectionState.AdapterStandbyIgnitionOff,
        is ObdConnectionState.Connecting,
        is ObdConnectionState.Initializing -> CarColors.Amber
        is ObdConnectionState.Error -> CarColors.Crimson
        ObdConnectionState.Disconnected -> CarColors.Crimson.copy(alpha = 0.72f)
    }

    Surface(
        modifier = Modifier
            .width(railWidth)
            .fillMaxHeight(),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = if (isCompactHeight) 6.dp else 8.dp,
                    vertical = if (isCompactHeight) 8.dp else 10.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 5.dp else 7.dp)
        ) {
            val connectionDescription = when (uiState.connectionState) {
                is ObdConnectionState.Connected ->
                    if (uiState.isMockMode) "حالة الاتصال: وضع المحاكاة نشط" else "حالة الاتصال: متصل بالسيارة"
                is ObdConnectionState.AdapterStandbyIgnitionOff -> "حالة الاتصال: المحول متصل في وضع السكون"
                is ObdConnectionState.Connecting,
                is ObdConnectionState.Initializing -> "حالة الاتصال: جاري الاتصال"
                is ObdConnectionState.Error -> "حالة الاتصال: تعذّر الاتصال"
                ObdConnectionState.Disconnected -> "حالة الاتصال: غير متصل"
            }
            // Brand header + live status indicator (compact CarPlay Side Rail pill)
            Surface(
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = connectionDescription
                },
                color = CarColors.CardBackground,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CarColors.Border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Text(
                        text = if (uiState.isMockMode) "محاكي" else "OBD",
                        style = Typography.labelSmall,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            CarMindDestination.PRIMARY_NAV_DESTINATIONS.forEach { destination ->
                val selected = destination == uiState.currentDestination
                val rawFaultCount = (uiState.dtcState.silentBadgeState as? SilentDtcBadgeState.FaultsFound)?.totalActive
                val faultCount = if (!uiState.dtcState.isAlertBannerDismissed && (rawFaultCount ?: 0) > 0) {
                    rawFaultCount
                } else {
                    null
                }
                RailDestinationButton(
                    titleArabic = destination.titleArabic,
                    icon = destination.icon(),
                    selected = selected,
                    isCompactHeight = isCompactHeight,
                    badgeCount = if (destination == CarMindDestination.HOME) faultCount else null,
                    showCleanDot = false,
                    onClick = { onSelect(destination) }
                )
            }
        }
    }
}

@Composable
private fun RailDestinationButton(
    titleArabic: String,
    icon: ImageVector,
    selected: Boolean,
    isCompactHeight: Boolean,
    badgeCount: Int? = null,
    showCleanDot: Boolean = false,
    onClick: () -> Unit
) {
    val selectedTint = if (CarColors.IsLight) CarColors.SecondaryAccent else CarColors.Cyan
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (isCompactHeight) 50.dp else 62.dp)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                role = Role.Tab
                if (badgeCount != null && badgeCount > 0) {
                    contentDescription = "$titleArabic، يوجد ${CarBidi.formatInt(badgeCount)} عطل"
                }
            },
        shape = RoundedCornerShape(if (isCompactHeight) 12.dp else 14.dp),
        color = if (selected) CarColors.CyanContainer else CarColors.Surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = when {
                selected -> selectedTint
                badgeCount != null && badgeCount > 0 -> CarColors.Crimson.copy(alpha = 0.7f)
                else -> CarColors.BorderSubtle
            }
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 4.dp,
                        vertical = if (isCompactHeight) 5.dp else 8.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = titleArabic,
                    tint = when {
                        selected -> selectedTint
                        badgeCount != null && badgeCount > 0 -> CarColors.Crimson
                        else -> CarColors.TextSecondary
                    },
                    modifier = Modifier.size(if (isCompactHeight) 20.dp else 23.dp)
                )
                Spacer(modifier = Modifier.height(if (isCompactHeight) 2.dp else 4.dp))
                Text(
                    text = titleArabic,
                    style = Typography.labelSmall,
                    color = if (selected) selectedTint else CarColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (badgeCount != null && badgeCount > 0) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                    shape = CircleShape,
                    color = CarColors.Crimson
                ) {
                    Text(
                        text = CarBidi.formatInt(badgeCount),
                        style = Typography.labelSmall,
                        color = CarColors.OnDanger,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            } else if (showCleanDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(CarColors.Emerald)
                )
            }
        }
    }
}

@Composable
private fun CompactSplitBottomNav(
    currentDestination: CarMindDestination,
    onSelect: (CarMindDestination) -> Unit
) {
    Surface(
        color = CarColors.Surface,
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CarMindDestination.PRIMARY_NAV_DESTINATIONS.forEach { destination ->
                val selected = destination == currentDestination
                val selectedTint = if (CarColors.IsLight) CarColors.SecondaryAccent else CarColors.Cyan
                Surface(
                    onClick = { onSelect(destination) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .semantics(mergeDescendants = true) {
                            this.selected = selected
                            role = Role.Tab
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) selectedTint else CarColors.BorderSubtle
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = destination.icon(),
                            contentDescription = destination.titleArabic,
                            tint = if (selected) selectedTint else CarColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = destination.titleArabic,
                            style = Typography.labelSmall,
                            color = if (selected) selectedTint else CarColors.TextSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun CarMindDestination.icon(): ImageVector = when (this) {
    CarMindDestination.HOME -> CarMindIcons.Home
    CarMindDestination.DASHBOARD -> CarMindIcons.Dashboard
    CarMindDestination.TRIPS_FUEL -> CarMindIcons.RouteTrip
    CarMindDestination.DIAGNOSTICS -> CarMindIcons.DtcFaults
    CarMindDestination.TRIP_MAP -> CarMindIcons.RouteTrip
    CarMindDestination.AI_ADVISOR -> CarMindIcons.SparkAi
    CarMindDestination.MAINTENANCE -> CarMindIcons.MaintenanceWrench
    CarMindDestination.PERFORMANCE -> CarMindIcons.Acceleration
    CarMindDestination.OBD_CONNECT -> CarMindIcons.BluetoothConnect
    CarMindDestination.SETTINGS -> CarMindIcons.Settings
}
