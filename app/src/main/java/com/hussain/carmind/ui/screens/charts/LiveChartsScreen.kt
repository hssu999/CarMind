package com.hussain.carmind.ui.screens.charts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.screens.dashboard.parseHexColorOrDefault
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.ChartComparisonPresets
import com.hussain.carmind.ui.state.ChartDisplayMode
import com.hussain.carmind.ui.state.ChartSeriesState
import com.hussain.carmind.ui.state.ChartTimeWindow
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.state.SensorCategory
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarScaledTypography
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 60fps Compose Canvas Live Multi-Sensor Charts screen:
 * - Up to 6 sensors simultaneously with quick search picker & 1-tap comparison presets
 * - Separate (independent scales) and Combined (0–100% normalized) modes
 * - Pause/Resume inspection, time windows (30s / 1m / 3m / 5m), Clear, and interactive Touch Crosshair
 * - Automatically instructs BluetoothObdEngine to poll ONLY selected chart PIDs at max speed
 */
@Composable
fun LiveChartsScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier,
    embeddedInHub: Boolean = false
) {
    val chartsState = uiState.chartsState
    var showSensorPicker by remember { mutableStateOf(false) }
    var crosshairFraction by remember { mutableStateOf<Float?>(null) }
    var toolsExpanded by rememberSaveable { mutableStateOf(true) }
    var collapsedChartIds by rememberSaveable { mutableStateOf(emptySet<String>()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (embeddedInHub) Modifier
                else Modifier
                    .background(CarColors.Background)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!embeddedInHub) {
            SubScreenTopBar(
                titleArabic = "المؤشرات",
                subtitleArabic = "الحساسات المختارة: ${CarBidi.formatInt(chartsState.selectedSensorIds.size)}/6 • المس الرسم للتدقيق",
                onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
                helpTitleArabic = "المؤشرات والرسوم البيانية الحية",
                helpExplanationArabic = "تعرض حركة الحساسات المختارة لحظياً على مدى زمني تختاره. الوضع «منفصل» يرسم كل حساس بمقياسه الحقيقي، بينما الوضع «موحّد» يجمعها على مقياس نسبي (0–100%) لمقارنة تغيّرها معاً.",
                helpTipArabic = "المس أو اسحب أفقياً فوق أي رسم لتجميد النقطة الزمنية ومشاهدة قراءة كل حساس في تلك اللحظة، ويمكنك إخفاء لوحة الأدوات لتوسيع مساحة الرسم."
            )
        }

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val columns = if (maxWidth >= 880.dp && chartsState.series.size > 1) 2 else 1
            val chartHeight = if (maxHeight < 460.dp) 138.dp else 172.dp
            val combinedHeight = (maxHeight * 0.62f).coerceIn(300.dp, 460.dp)
            val chunkedSeries = remember(chartsState.series, columns) {
                chartsState.series.chunked(columns)
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "charts_tools_toggle") {
                    Surface(
                        onClick = { toolsExpanded = !toolsExpanded },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        color = CarColors.Surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (toolsExpanded) CarColors.Border else CarColors.Cyan.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = CarMindIcons.Tune,
                                    contentDescription = null,
                                    tint = CarColors.Cyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (toolsExpanded) {
                                        "أدوات التحكّم والقوالب"
                                    } else {
                                        "${chartsState.displayMode.titleArabic} • ${chartsState.timeWindow.titleArabic} • ${CarBidi.formatInt(chartsState.selectedSensorIds.size)} حساسات"
                                    },
                                    style = Typography.labelLarge,
                                    color = CarColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (chartsState.displayMode == ChartDisplayMode.SEPARATE && chartsState.series.isNotEmpty()) {
                                    val allCollapsed = chartsState.series.all { it.sensorId in collapsedChartIds }
                                    Surface(
                                        onClick = {
                                            collapsedChartIds = if (allCollapsed) {
                                                emptySet()
                                            } else {
                                                chartsState.series.map { it.sensorId }.toSet()
                                            }
                                        },
                                        color = CarColors.Background,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, CarColors.BorderSubtle)
                                    ) {
                                        Text(
                                            text = if (allCollapsed) "إظهار الكل ▼" else "طي الكل ▲",
                                            style = Typography.labelMedium,
                                            color = CarColors.Amber,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Surface(
                                    color = CarColors.CyanContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (toolsExpanded) "إخفاء الأدوات ▲" else "إظهار الأدوات ▼",
                                        style = Typography.labelMedium,
                                        color = CarColors.Cyan,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (toolsExpanded) {
                    item(key = "charts_tools_body") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ChartsHeaderControls(
                                displayMode = chartsState.displayMode,
                                timeWindow = chartsState.timeWindow,
                                isPaused = chartsState.isPaused,
                                selectedCount = chartsState.selectedSensorIds.size,
                                onAction = onAction,
                                onOpenSensorPicker = { showSensorPicker = true },
                                onClearCrosshair = { crosshairFraction = null }
                            )

                            ChartsPresetsAndSelectionStrip(
                                selectedSensorIds = chartsState.selectedSensorIds,
                                series = chartsState.series,
                                onAction = onAction,
                                onOpenSensorPicker = { showSensorPicker = true }
                            )
                        }
                    }
                }

                crosshairFraction?.let { fraction ->
                    item(key = "charts_crosshair") {
                        CrosshairInspectorBar(
                            series = chartsState.series,
                            fraction = fraction,
                            onDismiss = { crosshairFraction = null }
                        )
                    }
                }

                if (!uiState.isConnected && chartsState.series.all { it.points.isEmpty() }) {
                    item(key = "charts_waiting") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = CarColors.Surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, CarColors.Border)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = CarMindIcons.Charts,
                                    contentDescription = null,
                                    tint = CarColors.Cyan,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = "بانتظار الاتصال لبدء رسم المؤشرات الحية",
                                    style = Typography.titleMedium,
                                    color = CarColors.TextPrimary
                                )
                                Text(
                                    text = "عند تشغيل المحاكاة أو الاتصال بمحول OBD2 سيتم رسم الحساسات المختارة لحظياً.",
                                    style = Typography.bodyMedium,
                                    color = CarColors.TextSecondary
                                )
                            }
                        }
                    }
                } else if (chartsState.displayMode == ChartDisplayMode.COMBINED) {
                    item(key = "charts_combined") {
                        CombinedMultiSensorChartCard(
                            series = chartsState.series,
                            timeWindow = chartsState.timeWindow,
                            isPaused = chartsState.isPaused,
                            crosshairFraction = crosshairFraction,
                            onCrosshairChange = { crosshairFraction = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(combinedHeight)
                        )
                    }
                } else {
                    items(
                        items = chunkedSeries,
                        key = { row -> row.first().sensorId }
                    ) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { s ->
                                val isCollapsed = s.sensorId in collapsedChartIds
                                val isSupported = !uiState.isConnected || s.sensorId !in uiState.unsupportedSensorIds
                                Box(modifier = Modifier.weight(1f)) {
                                    SeparateSensorChartCard(
                                        series = s,
                                        timeWindow = chartsState.timeWindow,
                                        chartHeightDp = chartHeight,
                                        crosshairFraction = crosshairFraction,
                                        isCollapsed = isCollapsed,
                                        isSupported = isSupported,
                                        onToggleCollapse = {
                                            collapsedChartIds = if (isCollapsed) {
                                                collapsedChartIds - s.sensorId
                                            } else {
                                                collapsedChartIds + s.sensorId
                                            }
                                        },
                                        onCrosshairChange = { crosshairFraction = it }
                                    )
                                }
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSensorPicker) {
        ChartsSensorPickerDialog(
            selectedIds = chartsState.selectedSensorIds,
            onDismiss = { showSensorPicker = false },
            onToggleSensor = { sensorId -> onAction(CarMindAction.ToggleChartSensor(sensorId)) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartsHeaderControls(
    displayMode: ChartDisplayMode,
    timeWindow: ChartTimeWindow,
    isPaused: Boolean,
    selectedCount: Int,
    onAction: (CarMindAction) -> Unit,
    onOpenSensorPicker: () -> Unit,
    onClearCrosshair: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
                // Display Mode Toggle (Separate vs Combined)
                ChartDisplayMode.entries.forEach { mode ->
                    val selected = mode == displayMode
                    Surface(
                        onClick = { onAction(CarMindAction.SetChartDisplayMode(mode)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.titleArabic,
                                style = Typography.labelLarge,
                                color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Time Window Chips (30s / 1m / 3m / 5m)
                ChartTimeWindow.entries.forEach { window ->
                    val selected = window == timeWindow
                    Surface(
                        onClick = { onAction(CarMindAction.SetChartTimeWindow(window)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) CarColors.EmeraldContainer else CarColors.SurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) CarColors.Emerald else CarColors.BorderSubtle)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = window.titleArabic,
                                style = Typography.labelLarge,
                                color = if (selected) CarColors.Emerald else CarColors.TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Pause / Resume
                OutlinedButton(
                    onClick = { onAction(CarMindAction.ToggleChartPause) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isPaused) CarColors.Amber else CarColors.Border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isPaused) CarColors.AmberContainer else CarColors.SurfaceElevated,
                        contentColor = if (isPaused) CarColors.Amber else CarColors.TextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (isPaused) CarMindIcons.PlaySimulator else CarMindIcons.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPaused) "استئناف" else "إيقاف مؤقت",
                        style = Typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // Clear Button
                OutlinedButton(
                    onClick = {
                        onClearCrosshair()
                        onAction(CarMindAction.ClearChartHistory)
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CarColors.Border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.TextSecondary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.Delete,
                        contentDescription = "مسح الرسم",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("مسح", style = Typography.labelMedium, maxLines = 1, softWrap = false)
                }

                // Select Sensors Button
                Button(
                    onClick = onOpenSensorPicker,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(imageVector = CarMindIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "الحساسات (${CarBidi.formatInt(selectedCount)}/6)",
                        style = Typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }
        }
    }
}

@Composable
private fun ChartsPresetsAndSelectionStrip(
    selectedSensorIds: List<String>,
    series: List<ChartSeriesState>,
    onAction: (CarMindAction) -> Unit,
    onOpenSensorPicker: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // One-tap comparison presets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "قوالب جاهزة:",
                style = Typography.labelMedium,
                color = CarColors.TextSecondary
            )
            ChartComparisonPresets.forEach { preset ->
                val isSelected = selectedSensorIds == preset.sensorIds
                FilterChip(
                    selected = isSelected,
                    onClick = { onAction(CarMindAction.SelectChartPreset(preset)) },
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp),
                    label = {
                        Text(
                            text = preset.titleArabic,
                            style = Typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CarColors.Surface,
                        labelColor = CarColors.TextSecondary,
                        selectedContainerColor = CarColors.CyanContainer,
                        selectedLabelColor = CarColors.Cyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = CarColors.Border,
                        selectedBorderColor = CarColors.Cyan
                    )
                )
            }
        }

        // Active selected sensors legend chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            series.forEach { item ->
                val neonColor = parseHexColorOrDefault(item.colorHex, CarColors.Cyan)
                Surface(
                    onClick = {
                        if (selectedSensorIds.size > 1) {
                            onAction(CarMindAction.ToggleChartSensor(item.sensorId))
                        } else {
                            onOpenSensorPicker()
                        }
                    },
                    modifier = Modifier.heightIn(min = 42.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, neonColor.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(neonColor)
                        )
                        Text(
                            text = item.titleArabic,
                            style = Typography.labelMedium,
                            color = CarColors.TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "${item.currentValueFormatted} ${CarBidi.isolateLtr(item.unit)}",
                            style = CarTypography.NumericSmall,
                            color = neonColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (selectedSensorIds.size > 1) {
                            Icon(
                                imageVector = CarMindIcons.Close,
                                contentDescription = "إزالة",
                                tint = CarColors.TextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CrosshairInspectorBar(
    series: List<ChartSeriesState>,
    fraction: Float,
    onDismiss: () -> Unit
) {
    val firstSeriesPoints = series.firstOrNull { it.points.isNotEmpty() }?.points.orEmpty()
    val latestTs = firstSeriesPoints.lastOrNull()?.timestampMillis ?: 0L
    val sampleTs = if (firstSeriesPoints.isNotEmpty()) {
        val idx = (fraction * (firstSeriesPoints.size - 1)).roundToInt().coerceIn(0, firstSeriesPoints.lastIndex)
        firstSeriesPoints[idx].timestampMillis
    } else 0L
    val ageSec = ((latestTs - sampleTs).coerceAtLeast(0L)) / 1000f
    val timeLabel = if (ageSec < 0.25f) {
        "الآن"
    } else {
        "قبل ${CarBidi.formatDecimal(ageSec, 1)} ثانية"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = CarColors.AmberContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = timeLabel,
                    style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = CarColors.Amber,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                series.forEach { s ->
                    val neonColor = parseHexColorOrDefault(s.colorHex, CarColors.Cyan)
                    val pts = s.points
                    val valueStr = if (pts.isNotEmpty()) {
                        val idx = (fraction * (pts.size - 1)).roundToInt().coerceIn(0, pts.lastIndex)
                        val v = pts[idx].rawValue
                        "${SensorCatalog.formatCalibratedValue(v, s.decimals, s.signed)} ${CarBidi.isolateLtr(s.unit)}"
                    } else {
                        CarBidi.isolateLtr("--")
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(neonColor)
                        )
                        Text(
                            text = s.codeLabel,
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = valueStr,
                            style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                            color = neonColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Surface(
                onClick = onDismiss,
                modifier = Modifier.size(30.dp),
                shape = CircleShape,
                color = CarColors.Background
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = CarMindIcons.Close,
                        contentDescription = "إخفاء المؤشر",
                        tint = CarColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

private data class SeparateChartBounds(
    val minDisplay: Float,
    val maxDisplay: Float,
    val minObservedStr: String,
    val maxObservedStr: String
)

@Composable
private fun SeparateSensorChartCard(
    series: ChartSeriesState,
    timeWindow: ChartTimeWindow,
    chartHeightDp: androidx.compose.ui.unit.Dp,
    crosshairFraction: Float?,
    isCollapsed: Boolean,
    isSupported: Boolean,
    onToggleCollapse: () -> Unit,
    onCrosshairChange: (Float) -> Unit
) {
    val neonColor = remember(series.colorHex) {
        parseHexColorOrDefault(series.colorHex, CarColors.Cyan)
    }

    val bounds = remember(series.points, series.minRange, series.maxRange) {
        val rawVals = series.points.map { it.rawValue }
        val obsMin = rawVals.minOrNull()
        val obsMax = rawVals.maxOrNull()
        if (obsMin == null || obsMax == null) {
            SeparateChartBounds(
                minDisplay = series.minRange,
                maxDisplay = series.maxRange,
                minObservedStr = CarBidi.isolateLtr("--"),
                maxObservedStr = CarBidi.isolateLtr("--")
            )
        } else {
            val catalogSpan = (series.maxRange - series.minRange).coerceAtLeast(1f)
            val dataSpan = (obsMax - obsMin)
            val minSpan = maxOf(catalogSpan * 0.14f, 1f)
            val effectiveSpan = maxOf(dataSpan * 1.25f, minSpan)
            val mid = (obsMin + obsMax) * 0.5f
            val lo = (mid - effectiveSpan * 0.5f).coerceAtLeast(series.minRange)
            val hi = (lo + effectiveSpan).coerceAtMost(series.maxRange.coerceAtLeast(obsMax + 1f))
            val finalLo = if (hi - lo < 0.5f) lo - 0.5f else lo
            SeparateChartBounds(
                minDisplay = finalLo,
                maxDisplay = hi,
                minObservedStr = SensorCatalog.formatCalibratedValue(obsMin, series.decimals, series.signed),
                maxObservedStr = SensorCatalog.formatCalibratedValue(obsMax, series.decimals, series.signed)
            )
        }
    }

    val loVal = bounds.minDisplay
    val hiVal = bounds.maxDisplay
    val minObservedStr = bounds.minObservedStr
    val maxObservedStr = bounds.maxObservedStr

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                            .width(4.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(neonColor)
                    )
                    Column {
                        Text(
                            text = series.titleArabic,
                            style = Typography.titleSmall,
                            color = CarColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = CarBidi.isolateLtr(series.pidTag),
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (isSupported) series.currentValueFormatted else "غير مدعوم",
                            style = if (isSupported) CarTypography.NumericLarge else Typography.labelMedium,
                            color = if (isSupported) neonColor else CarColors.TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (isSupported && series.unit.isNotBlank()) {
                            Text(
                                text = CarBidi.isolateLtr(series.unit),
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        onClick = onToggleCollapse,
                        modifier = Modifier.size(34.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = CarColors.Background,
                        border = BorderStroke(1.dp, CarColors.BorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isCollapsed) "▼" else "▲",
                                style = Typography.labelMedium,
                                color = CarColors.Cyan
                            )
                        }
                    }
                }
            }

            if (!isCollapsed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Y-axis scale bounds
                    Column(
                        modifier = Modifier.height(chartHeightDp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = SensorCatalog.formatCalibratedValue(hiVal, series.decimals, series.signed),
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary
                        )
                        Text(
                            text = SensorCatalog.formatCalibratedValue((hiVal + loVal) * 0.5f, series.decimals, series.signed),
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary
                        )
                        Text(
                            text = SensorCatalog.formatCalibratedValue(loVal, series.decimals, series.signed),
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(chartHeightDp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CarColors.CardBackground)
                    ) {
                        MultiSeriesCanvas(
                            seriesList = listOf(series),
                            combinedNormalized = false,
                            separateMin = loVal,
                            separateMax = hiVal,
                            crosshairFraction = crosshairFraction,
                            onCrosshairChange = onCrosshairChange,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "قبل ${timeWindow.titleArabic}",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "الآن",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                color = CarColors.CardBackground,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CarColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartStatInline(
                        label = "أدنى:",
                        value = if (isSupported) minObservedStr else "--",
                        color = CarColors.TextSecondary
                    )
                    ChartStatInline(
                        label = "حالي:",
                        value = if (isSupported) series.currentValueFormatted else "غير مدعوم",
                        color = if (isSupported) chartVisibleStrokeColor(neonColor) else CarColors.TextSecondary
                    )
                    ChartStatInline(
                        label = "أعلى:",
                        value = if (isSupported) maxObservedStr else "--",
                        color = CarColors.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartStatInline(
    label: String,
    value: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = Typography.labelSmall,
            color = CarColors.TextSecondary,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = value,
            style = CarScaledTypography.numericSmall(),
            color = color,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CombinedMultiSensorChartCard(
    series: List<ChartSeriesState>,
    timeWindow: ChartTimeWindow,
    isPaused: Boolean,
    crosshairFraction: Float?,
    onCrosshairChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "مقارنة موحّدة (معايرة نسبية ${CarBidi.isolateLtr("0–100%")})",
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = if (isPaused) CarColors.AmberContainer else CarColors.CyanContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        (if (isPaused) CarColors.Amber else CarColors.Cyan).copy(alpha = 0.55f)
                    )
                ) {
                    Text(
                        text = if (isPaused) "متوقف مؤقتاً للتدقيق" else "نافذة: ${timeWindow.titleArabic}",
                        style = Typography.labelMedium,
                        color = if (isPaused) CarColors.Amber else CarColors.Cyan,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(text = CarBidi.isolateLtr("100%"), style = Typography.labelSmall, color = CarColors.TextSecondary)
                    Text(text = CarBidi.isolateLtr("75%"), style = Typography.labelSmall, color = CarColors.TextSecondary)
                    Text(text = CarBidi.isolateLtr("50%"), style = Typography.labelSmall, color = CarColors.TextSecondary)
                    Text(text = CarBidi.isolateLtr("25%"), style = Typography.labelSmall, color = CarColors.TextSecondary)
                    Text(text = CarBidi.isolateLtr("0%"), style = Typography.labelSmall, color = CarColors.TextSecondary)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CarColors.CardBackground)
                ) {
                    MultiSeriesCanvas(
                        seriesList = series,
                        combinedNormalized = true,
                        separateMin = 0f,
                        separateMax = 1f,
                        crosshairFraction = crosshairFraction,
                        onCrosshairChange = onCrosshairChange,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "قبل ${timeWindow.titleArabic}",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary
                )
                Text(
                    text = "المس أو اسحب أفقياً لمقارنة القيم الحقيقية لحظة بلحظة",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary
                )
                Text(
                    text = "الآن",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun MultiSeriesCanvas(
    seriesList: List<ChartSeriesState>,
    combinedNormalized: Boolean,
    separateMin: Float,
    separateMax: Float,
    crosshairFraction: Float?,
    onCrosshairChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onCrosshairChange((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        onCrosshairChange((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas

        val padY = 8.dp.toPx()
        val plotH = (h - padY * 2f).coerceAtLeast(4f)

        val gridStrokeColor = CarColors.Border.copy(alpha = 0.55f)
        val zeroRefColor = CarColors.TextSecondary.copy(alpha = 0.65f)
        val haloBgColor = CarColors.CardBackground
        val isLightSurface = CarColors.IsLight

        // Horizontal gridlines (0%, 25%, 50%, 75%, 100%)
        val gridFractions = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        for (frac in gridFractions) {
            val y = padY + plotH * frac
            drawLine(
                color = gridStrokeColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (frac == 0f || frac == 1f) null else dashEffect
            )
        }

        // Zero reference line in separate signed charts (e.g. STFT/LTFT)
        if (!combinedNormalized && separateMin < 0f && separateMax > 0f) {
            val zeroNorm = (0f - separateMin) / (separateMax - separateMin).coerceAtLeast(0.001f)
            val zeroY = padY + plotH * (1f - zeroNorm.coerceIn(0f, 1f))
            drawLine(
                color = zeroRefColor,
                start = Offset(0f, zeroY),
                end = Offset(w, zeroY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = dashEffect
            )
        }

        val sepSpan = (separateMax - separateMin).let { if (abs(it) < 0.0001f) 1f else it }

        seriesList.forEach { series ->
            val points = series.points
            if (points.isEmpty()) return@forEach

            val rawColor = parseHexColorOrDefault(series.colorHex, CarColors.Cyan)
            val color = if (isLightSurface && CarThemeCatalog.contrastRatio(rawColor, haloBgColor) < 2.6f) {
                CarThemeCatalog.blendColors(rawColor, Color(0xFF0F172A), 0.40f)
            } else {
                rawColor
            }
            val linePath = Path()
            val fillPath = Path()
            val count = points.size
            val stepX = if (count > 1) w / (count - 1).toFloat() else w

            points.forEachIndexed { idx, pt ->
                val x = if (count == 1) w else idx * stepX
                val normY = if (combinedNormalized) {
                    pt.normalizedValue.coerceIn(0f, 1f)
                } else {
                    ((pt.rawValue - separateMin) / sepSpan).coerceIn(0f, 1f)
                }
                val y = padY + plotH * (1f - normY)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, padY + plotH)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }

            if (!combinedNormalized && count >= 2) {
                fillPath.lineTo(w, padY + plotH)
                fillPath.close()
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(color.copy(alpha = 0.28f), Color.Transparent),
                        startY = padY,
                        endY = padY + plotH
                    )
                )
            }

            if (count >= 2) {
                drawPath(
                    path = linePath,
                    color = color,
                    style = Stroke(
                        width = if (combinedNormalized) 2.4.dp.toPx() else 2.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            } else {
                val pt = points.first()
                val normY = if (combinedNormalized) pt.normalizedValue.coerceIn(0f, 1f)
                else ((pt.rawValue - separateMin) / sepSpan).coerceIn(0f, 1f)
                drawCircle(
                    color = color,
                    radius = 4.dp.toPx(),
                    center = Offset(w * 0.5f, padY + plotH * (1f - normY))
                )
            }
        }

        // Interactive Touch Crosshair Line & Sample Dots
        if (crosshairFraction != null) {
            val crossX = (crosshairFraction.coerceIn(0f, 1f)) * w
            drawLine(
                color = CarColors.Amber.copy(alpha = 0.88f),
                start = Offset(crossX, 0f),
                end = Offset(crossX, h),
                strokeWidth = 1.6.dp.toPx(),
                pathEffect = dashEffect
            )

            seriesList.forEach { series ->
                val pts = series.points
                if (pts.isEmpty()) return@forEach
                val idx = (crosshairFraction * (pts.size - 1)).roundToInt().coerceIn(0, pts.lastIndex)
                val pt = pts[idx]
                val normY = if (combinedNormalized) {
                    pt.normalizedValue.coerceIn(0f, 1f)
                } else {
                    ((pt.rawValue - separateMin) / sepSpan).coerceIn(0f, 1f)
                }
                val dotX = if (pts.size > 1) idx * (w / (pts.size - 1).toFloat()) else crossX
                val dotY = padY + plotH * (1f - normY)
                val rawColor = parseHexColorOrDefault(series.colorHex, CarColors.Cyan)
                val color = if (isLightSurface && CarThemeCatalog.contrastRatio(rawColor, haloBgColor) < 2.6f) {
                    CarThemeCatalog.blendColors(rawColor, Color(0xFF0F172A), 0.40f)
                } else {
                    rawColor
                }
                drawCircle(color = haloBgColor, radius = 6.dp.toPx(), center = Offset(dotX, dotY))
                drawCircle(color = color, radius = 4.5.dp.toPx(), center = Offset(dotX, dotY))
            }
        }
    }
}

@Composable
private fun ChartsSensorPickerDialog(
    selectedIds: List<String>,
    onDismiss: () -> Unit,
    onToggleSensor: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(SensorCategory.ALL) }

    val filteredSensors = remember(query, category) {
        val trimmed = query.trim().lowercase()
        SensorCatalog.allSensorMetadata.filter { meta ->
            val catOk = when (category) {
                SensorCategory.ALL, SensorCategory.PINNED -> true
                else -> meta.category == category
            }
            val queryOk = trimmed.isEmpty() ||
                meta.titleArabic.lowercase().contains(trimmed) ||
                meta.codeLabel.lowercase().contains(trimmed) ||
                meta.pidTag.lowercase().contains(trimmed) ||
                meta.defaultUnit.lowercase().contains(trimmed)
            catOk && queryOk
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
            color = CarColors.Surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, CarColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "اختيار الحساسات للرسم البياني",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "المختارة حالياً: ${CarBidi.formatInt(selectedIds.size)} من 6",
                            style = Typography.labelMedium,
                            color = CarColors.Cyan
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(imageVector = CarMindIcons.Close, contentDescription = "إغلاق", tint = CarColors.TextSecondary)
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text("ابحث بالاسم أو رقم PID...", style = Typography.bodyMedium, color = CarColors.TextMuted)
                    },
                    leadingIcon = {
                        Icon(imageVector = CarMindIcons.Search, contentDescription = null, tint = CarColors.Cyan)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CarColors.Background,
                        unfocusedContainerColor = CarColors.Background,
                        focusedBorderColor = CarColors.Cyan,
                        unfocusedBorderColor = CarColors.Border,
                        focusedTextColor = CarColors.TextPrimary,
                        unfocusedTextColor = CarColors.TextPrimary
                    )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        SensorCategory.ALL,
                        SensorCategory.ENGINE_FUEL,
                        SensorCategory.THERMAL_ELECTRICAL,
                        SensorCategory.PRESSURE_DIAGNOSTICS,
                        SensorCategory.CUSTOM_PIDS
                    ).forEach { cat ->
                        val active = category == cat
                        FilterChip(
                            selected = active,
                            onClick = { category = cat },
                            label = { Text(cat.arabicLabel, style = Typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CarColors.SurfaceElevated,
                                labelColor = CarColors.TextSecondary,
                                selectedContainerColor = CarColors.CyanContainer,
                                selectedLabelColor = CarColors.Cyan
                            )
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items = filteredSensors, key = { it.id }) { meta ->
                        val isSelected = meta.id in selectedIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleSensor(meta.id) },
                            color = if (isSelected) CarColors.CyanContainer else CarColors.Background,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (isSelected) CarColors.Cyan else CarColors.BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = meta.titleArabic,
                                        style = Typography.labelLarge,
                                        color = if (isSelected) CarColors.Cyan else CarColors.TextPrimary
                                    )
                                    Text(
                                        text = "${CarBidi.isolateLtr(meta.codeLabel)} • ${CarBidi.isolateLtr(meta.pidTag)} (${CarBidi.isolateLtr(meta.defaultUnit)})",
                                        style = Typography.labelSmall,
                                        color = CarColors.TextSecondary
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = CarMindIcons.Check,
                                        contentDescription = "مختار",
                                        tint = CarColors.Cyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("تم", style = Typography.labelLarge)
                }
            }
        }
    }
}

private fun chartVisibleStrokeColor(rawColor: Color): Color {
    return if (CarColors.IsLight && CarThemeCatalog.contrastRatio(rawColor, CarColors.CardBackground) < 2.6f) {
        CarThemeCatalog.blendColors(rawColor, Color(0xFF0F172A), 0.40f)
    } else {
        rawColor
    }
}
