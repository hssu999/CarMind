package com.hussain.carmind.ui.screens.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.screens.dashboard.toCarColor
import com.hussain.carmind.ui.screens.dashboard.toContainerColor
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.SensorCategory
import com.hussain.carmind.ui.state.SensorMonitorItem
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography

/**
 * High-speed Live Monitor list with Arabic search, category filtering,
 * pinning, and lightweight Canvas sparklines.
 */
@Composable
fun LiveMonitorScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier,
    embeddedInHub: Boolean = false
) {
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
                titleArabic = "المراقب المباشر",
                subtitleArabic = "عدد القراءات: ${CarBidi.formatInt(uiState.monitorSensors.size)} • المثبّتة: ${CarBidi.formatInt(uiState.preferences.pinnedSensorIds.size)}",
                onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
                helpTitleArabic = "المراقب المباشر للحساسات",
                helpExplanationArabic = "يعرض جميع قراءات كمبيوتر السيارة المباشرة مع رسم مصغّر لاتجاه كل حساس وتصنيف فوري للحالة (طبيعي / تحذير / خطر).",
                helpTipArabic = "ابحث بالاسم أو رمز PID مثل 010C، واضغط على أيقونة الدبوس لتثبيت أهم الحساسات في أعلى القائمة."
            )
        }

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val columns = when {
                maxWidth >= 1020.dp -> 3
                maxWidth >= 640.dp -> 2
                else -> 1
            }
            val rows = remember(uiState.monitorSensors, columns) {
                uiState.monitorSensors.chunked(columns)
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "monitor_header_bar") {
                    MonitorHeaderBar(
                        query = uiState.monitorQuery,
                        selectedCategory = uiState.monitorCategory,
                        sortSupportedFirst = uiState.monitorSortSupportedFirst,
                        onAction = onAction
                    )
                }

                if (uiState.monitorSensors.isEmpty()) {
                    item(key = "monitor_empty_state") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = CarColors.Surface,
                            shape = RoundedCornerShape(20.dp),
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
                                    imageVector = CarMindIcons.Search,
                                    contentDescription = null,
                                    tint = CarColors.TextMuted,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (uiState.monitorCategory == SensorCategory.PINNED) {
                                        "لا توجد حساسات مثبّتة حالياً"
                                    } else {
                                        "لا توجد حساسات مطابقة لبحثك"
                                    },
                                    style = Typography.titleMedium,
                                    color = CarColors.TextPrimary
                                )
                                Text(
                                    text = "اضغط على أيقونة الدبوس لتثبيت الحساسات المهمة في الأعلى.",
                                    style = Typography.bodyMedium,
                                    color = CarColors.TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = rows,
                        key = { row -> row.first().id },
                        contentType = { "sensor_row" }
                    ) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { sensor ->
                                Box(modifier = Modifier.weight(1f)) {
                                    SensorMonitorCard(
                                        item = sensor,
                                        onTogglePin = { onAction(CarMindAction.TogglePinSensor(sensor.id)) }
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitorHeaderBar(
    query: String,
    selectedCategory: SensorCategory,
    sortSupportedFirst: Boolean,
    onAction: (CarMindAction) -> Unit
) {
    Surface(
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            OutlinedTextField(
                value = query,
                onValueChange = { onAction(CarMindAction.UpdateMonitorQuery(it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                singleLine = true,
                placeholder = {
                    Text(
                        text = "ابحث بالاسم أو رقم PID مثل 010C أو MAF...",
                        style = Typography.bodyMedium,
                        color = CarColors.TextMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = CarMindIcons.Search,
                        contentDescription = null,
                        tint = CarColors.Cyan
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { onAction(CarMindAction.UpdateMonitorQuery("")) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Close,
                                contentDescription = "مسح البحث",
                                tint = CarColors.TextSecondary
                            )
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
                    cursorColor = CarColors.Cyan
                )
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SensorCategory.entries.forEach { category ->
                    val selected = category == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { onAction(CarMindAction.SelectMonitorCategory(category)) },
                        label = {
                            Text(
                                text = category.arabicLabel,
                                style = Typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CarColors.SurfaceElevated,
                            labelColor = CarColors.TextSecondary,
                            selectedContainerColor = CarColors.CyanContainer,
                            selectedLabelColor = CarColors.Cyan
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = CarColors.Border,
                            selectedBorderColor = CarColors.Cyan
                        )
                    )
                }

                FilterChip(
                    selected = sortSupportedFirst,
                    onClick = { onAction(CarMindAction.ToggleMonitorSortSupportedFirst) },
                    label = {
                        Text(
                            text = "المدعومة أولاً",
                            style = Typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CarColors.SurfaceElevated,
                        labelColor = CarColors.TextSecondary,
                        selectedContainerColor = CarColors.EmeraldContainer,
                        selectedLabelColor = CarColors.Emerald
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = sortSupportedFirst,
                        borderColor = CarColors.Border,
                        selectedBorderColor = CarColors.Emerald
                    )
                )
            }
        }
    }
}

@Composable
private fun SensorMonitorCard(
    item: SensorMonitorItem,
    onTogglePin: () -> Unit
) {
    val activeColor = if (!item.isSupported) CarColors.TextMuted else item.severity.toCarColor()
    val borderColor = when {
        !item.isSupported -> CarColors.BorderSubtle
        item.isPinned -> CarColors.Cyan.copy(alpha = 0.6f)
        item.severity == com.hussain.carmind.ui.state.TelemetrySeverity.DANGER ->
            CarColors.Crimson.copy(alpha = 0.65f)
        else -> CarColors.Border
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isSupported) 1f else 0.58f),
        color = CarColors.Surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Pin Button (44dp touch target)
            Surface(
                onClick = onTogglePin,
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = if (item.isPinned) CarColors.CyanContainer else CarColors.SurfaceElevated,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (item.isPinned) CarColors.Cyan.copy(alpha = 0.6f) else CarColors.BorderSubtle
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (item.isPinned) CarMindIcons.Pin else CarMindIcons.PinOutline,
                        contentDescription = if (item.isPinned) "إلغاء التثبيت" else "تثبيت الحساس",
                        tint = if (item.isPinned) CarColors.Cyan else CarColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Sensor Name, PID, Status & Slim Sparkline
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.titleArabic,
                    style = Typography.titleSmall,
                    color = CarColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = CarColors.Background,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = CarBidi.isolateLtr(item.pidTag),
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = item.severity.toContainerColor(),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = item.statusArabic,
                            style = Typography.labelSmall,
                            color = activeColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                SensorSparklineCanvas(
                    history = item.history,
                    progress = item.normalizedProgress,
                    accentColor = activeColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                )
            }

            // Large Tabular Numeric Value + Unit
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                if (item.isSupported) {
                    Text(
                        text = item.formattedValue,
                        style = CarTypography.NumericMedium,
                        color = activeColor,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (item.unit.isNotBlank()) {
                        Text(
                            text = CarBidi.isolateLtr(item.unit),
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Text(
                        text = "غير مدعوم",
                        style = Typography.labelMedium,
                        color = CarColors.TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun SensorSparklineCanvas(
    history: List<Float>,
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val barHeight = 4.dp.toPx()

        if (history.size >= 2) {
            val chartHeight = (h - barHeight - 4.dp.toPx()).coerceAtLeast(6f)
            val stepX = w / (history.size - 1).coerceAtLeast(1)
            val linePath = Path()
            val fillPath = Path()

            history.forEachIndexed { index, value ->
                val x = index * stepX
                val y = chartHeight * (1f - value.coerceIn(0f, 1f))
                if (index == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, chartHeight)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, chartHeight)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.25f), Color.Transparent),
                    startY = 0f,
                    endY = chartHeight
                )
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Bottom live linear progress indicator
        val barTop = h - barHeight
        drawRoundRect(
            color = CarColors.GaugeTrack,
            topLeft = Offset(0f, barTop),
            size = Size(w, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
        )
        val fillW = w * progress.coerceIn(0f, 1f)
        if (fillW > 1f) {
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(0f, barTop),
                size = Size(fillW, barHeight),
                cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
            )
        }
    }
}
