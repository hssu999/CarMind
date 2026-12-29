package com.hussain.carmind.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hussain.carmind.domain.dashboard.AlertToneType
import com.hussain.carmind.domain.dashboard.CopyStyleScope
import com.hussain.carmind.domain.dashboard.GaugePointerStyle
import com.hussain.carmind.domain.dashboard.GaugeScaleCalculator
import com.hussain.carmind.domain.dashboard.GaugeZone
import com.hussain.carmind.domain.dashboard.NeedleThemeMode
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.TextElementStyle
import com.hussain.carmind.domain.dashboard.TextPlacement
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetOrientation
import com.hussain.carmind.domain.dashboard.WidgetRuntimeStats
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarMindFonts
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import androidx.compose.ui.text.font.FontWeight
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class EditorTab(val titleArabic: String) {
    VALUES("البيانات والقيم"),
    COLORS("الألوان والتدرج"),
    POINTER_TEXT("المؤشر والنصوص"),
    ALERTS("التنبيهات والصوت")
}

@Composable
fun AdvancedWidgetEditorDialog(
    initialWidget: WidgetConfig,
    rawValues: Map<String, Float>,
    rawHistoryBySensor: Map<String, List<Float>>,
    statsMap: Map<String, WidgetRuntimeStats>,
    isConnected: Boolean,
    onDismiss: () -> Unit,
    onSave: (WidgetConfig) -> Unit,
    onCopyStyle: (updatedWidget: WidgetConfig, scope: CopyStyleScope, includeDisplayStyle: Boolean) -> Unit,
    onOpenFormatPainter: ((WidgetConfig) -> Unit)? = null,
    onResetStats: (String) -> Unit,
    onPreviewTone: (AlertToneType) -> Unit
) {
    var draft by remember(initialWidget.id) { mutableStateOf(initialWidget) }
    var activeTab by remember { mutableStateOf(EditorTab.VALUES) }
    var showSensorPicker by remember { mutableStateOf(false) }
    var showCopyStyleDialog by remember { mutableStateOf(false) }

    // Optional interactive preview override so users can test alerts/zones anytime
    var useSimulatedPreviewValue by remember { mutableStateOf(!isConnected) }
    var simulatedBaseValue by remember(initialWidget.id) {
        val mid = (initialWidget.style.minValue + initialWidget.style.maxValue) / 2f
        mutableFloatStateOf(mid)
    }

    val previewRawValue: Float? = if (useSimulatedPreviewValue) {
        simulatedBaseValue
    } else {
        rawValues[draft.sensorId]
    }
    val previewConnected = isConnected || useSimulatedPreviewValue
    val previewHistory = rawHistoryBySensor[draft.sensorId].orEmpty()
    val previewStats = statsMap[draft.id] ?: if (useSimulatedPreviewValue) {
        WidgetRuntimeStats(
            min = draft.style.minValue + (draft.style.maxValue - draft.style.minValue) * 0.15f,
            max = simulatedBaseValue + draft.style.calibrationOffset,
            avg = (draft.style.minValue + simulatedBaseValue) / 2f,
            sampleCount = 12
        )
    } else {
        null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isCompactHeight = maxHeight < 460.dp
                val isWideSplit = maxWidth >= 600.dp
                val dialogHPadding = if (isCompactHeight) 6.dp else 10.dp
                val dialogVPadding = if (isCompactHeight) 6.dp else 14.dp
                val sensorDisplayName = SensorCatalog.findMetadata(draft.sensorId)?.titleArabic ?: draft.sensorId

                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = dialogHPadding, vertical = dialogVPadding),
                    shape = RoundedCornerShape(if (isCompactHeight) 16.dp else 22.dp),
                    color = CarColors.Background,
                    border = BorderStroke(1.dp, CarColors.Border)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Editor Top Header: 2-row on narrow/portrait, compact 1-row on landscape/wide
                        val onCopyAction = {
                            if (onOpenFormatPainter != null) {
                                onOpenFormatPainter(draft)
                            } else {
                                showCopyStyleDialog = true
                            }
                        }
                        if (isWideSplit) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CarColors.Surface)
                                    .padding(
                                        horizontal = 14.dp,
                                        vertical = if (isCompactHeight) 6.dp else 10.dp
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "محرر العداد",
                                        style = if (isCompactHeight) Typography.titleMedium else Typography.titleLarge,
                                        color = CarColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = sensorDisplayName,
                                        style = if (isCompactHeight) Typography.labelMedium else Typography.bodyMedium,
                                        color = CarColors.Cyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onCopyAction,
                                        modifier = Modifier.heightIn(min = if (isCompactHeight) 40.dp else 44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = CarMindIcons.Copy,
                                            contentDescription = null,
                                            tint = CarColors.Cyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "نسخ التنسيق",
                                            style = Typography.labelMedium,
                                            color = CarColors.Cyan,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        modifier = Modifier.heightIn(min = if (isCompactHeight) 40.dp else 44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "إلغاء",
                                            style = Typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Button(
                                        onClick = { onSave(draft) },
                                        modifier = Modifier.heightIn(min = if (isCompactHeight) 40.dp else 44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CarColors.Cyan,
                                            contentColor = CarColors.OnAccent
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = CarMindIcons.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "حفظ",
                                            style = Typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CarColors.Surface)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "محرر العداد",
                                        style = Typography.titleLarge,
                                        color = CarColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = sensorDisplayName,
                                        style = Typography.bodyMedium,
                                        color = CarColors.Cyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = onCopyAction,
                                        modifier = Modifier
                                            .weight(1.25f)
                                            .heightIn(min = 44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = CarMindIcons.Copy,
                                            contentDescription = null,
                                            tint = CarColors.Cyan,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "نسخ التنسيق",
                                            style = Typography.labelMedium,
                                            color = CarColors.Cyan,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .weight(0.8f)
                                            .heightIn(min = 44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "إلغاء",
                                            style = Typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Button(
                                        onClick = { onSave(draft) },
                                        modifier = Modifier
                                            .weight(0.95f)
                                            .heightIn(min = 44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CarColors.Cyan,
                                            contentColor = CarColors.OnAccent
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = CarMindIcons.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "حفظ",
                                            style = Typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = CarColors.BorderSubtle)

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            val bodyMaxWidth = maxWidth
                            val bodyMaxHeight = maxHeight

                            if (isWideSplit) {
                                val maxAllowedPane = (bodyMaxWidth * 0.45f).coerceAtLeast(140.dp)
                                val minAllowedPane = minOf(220.dp, maxAllowedPane)
                                val upperAllowedPane = maxOf(minAllowedPane, minOf(390.dp, maxAllowedPane))
                                val previewPaneWidth = (bodyMaxWidth * 0.38f).coerceIn(minAllowedPane, upperAllowedPane)

                                // Landscape / Head Unit: Sticky Preview on start side + scrollable tabs on end side
                                Row(modifier = Modifier.fillMaxSize()) {
                                    StickyPreviewPanel(
                                        widget = draft,
                                        rawValue = previewRawValue,
                                        stats = previewStats,
                                        rawHistory = previewHistory,
                                        isConnected = previewConnected,
                                        useSimulatedValue = useSimulatedPreviewValue,
                                        simulatedValue = simulatedBaseValue,
                                        isWideSplit = true,
                                        isCompactHeight = isCompactHeight,
                                        portraitPreviewMaxHeight = bodyMaxHeight,
                                        onToggleSimulated = { useSimulatedPreviewValue = it },
                                        onSimulatedValueChange = { simulatedBaseValue = it },
                                        modifier = Modifier
                                            .width(previewPaneWidth)
                                            .fillMaxHeight()
                                            .background(CarColors.Surface.copy(alpha = 0.65f))
                                            .padding(if (isCompactHeight) 8.dp else 14.dp)
                                    )

                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .background(CarColors.BorderSubtle)
                                    )

                                    EditorTabsAndContent(
                                        draft = draft,
                                        activeTab = activeTab,
                                        onSelectTab = { activeTab = it },
                                        onUpdateDraft = { draft = it },
                                        onOpenSensorPicker = { showSensorPicker = true },
                                        onResetStats = { onResetStats(draft.id) },
                                        onPreviewTone = onPreviewTone,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                            } else {
                                val portraitCapHeight = (bodyMaxHeight * 0.36f).coerceAtLeast(110.dp)
                                // Portrait Phone: Enlarged sticky live preview pinned at top + scrollable tabs below
                                Column(modifier = Modifier.fillMaxSize()) {
                                    StickyPreviewPanel(
                                        widget = draft,
                                        rawValue = previewRawValue,
                                        stats = previewStats,
                                        rawHistory = previewHistory,
                                        isConnected = previewConnected,
                                        useSimulatedValue = useSimulatedPreviewValue,
                                        simulatedValue = simulatedBaseValue,
                                        isWideSplit = false,
                                        isCompactHeight = isCompactHeight,
                                        portraitPreviewMaxHeight = minOf(210.dp, portraitCapHeight),
                                        onToggleSimulated = { useSimulatedPreviewValue = it },
                                        onSimulatedValueChange = { simulatedBaseValue = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(CarColors.Surface.copy(alpha = 0.65f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    )

                                    HorizontalDivider(color = CarColors.BorderSubtle)

                                    EditorTabsAndContent(
                                        draft = draft,
                                        activeTab = activeTab,
                                        onSelectTab = { activeTab = it },
                                        onUpdateDraft = { draft = it },
                                        onOpenSensorPicker = { showSensorPicker = true },
                                        onResetStats = { onResetStats(draft.id) },
                                        onPreviewTone = onPreviewTone,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSensorPicker) {
        SensorPickerDialog(
            currentSensorId = draft.sensorId,
            rawValues = rawValues,
            isConnected = isConnected,
            showResetDefaultsOption = true,
            onDismiss = { showSensorPicker = false },
            onSelectSensor = { newSensorId, applyDefaults ->
                val meta = SensorCatalog.findMetadata(newSensorId)
                draft = if (applyDefaults && meta != null) {
                    draft.copy(
                        sensorId = newSensorId,
                        customTitle = null,
                        customUnit = null,
                        style = draft.style.copy(
                            decimalPlaces = meta.defaultDecimals,
                            calibrationOffset = 0f,
                            minValue = meta.defaultMin,
                            maxValue = meta.defaultMax,
                            zonesEnabled = meta.defaultZones.isNotEmpty(),
                            zones = meta.defaultZones
                        ),
                        alert = draft.alert.copy(
                            upperThreshold = meta.defaultUpperAlert,
                            lowerThreshold = meta.defaultLowerAlert
                        )
                    )
                } else {
                    draft.copy(sensorId = newSensorId)
                }
                simulatedBaseValue = (draft.style.minValue + draft.style.maxValue) / 2f
                showSensorPicker = false
            }
        )
    }

    if (showCopyStyleDialog) {
        CopyStyleScopeDialog(
            sourceWidget = draft,
            onDismiss = { showCopyStyleDialog = false },
            onConfirmCopy = { scope, includeDisplay ->
                showCopyStyleDialog = false
                onCopyStyle(draft, scope, includeDisplay)
            }
        )
    }
}

@Composable
private fun StickyPreviewPanel(
    widget: WidgetConfig,
    rawValue: Float?,
    stats: WidgetRuntimeStats?,
    rawHistory: List<Float>,
    isConnected: Boolean,
    useSimulatedValue: Boolean,
    simulatedValue: Float,
    isWideSplit: Boolean,
    isCompactHeight: Boolean,
    portraitPreviewMaxHeight: androidx.compose.ui.unit.Dp,
    onToggleSimulated: (Boolean) -> Unit,
    onSimulatedValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeMin = if (widget.style.minValue.isFinite()) widget.style.minValue else 0f
    val safeMax = widget.style.maxValue.takeIf { it.isFinite() && it > safeMin } ?: (safeMin + 100f)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "معاينة حية مباشرة",
                style = if (isCompactHeight) Typography.labelMedium else Typography.labelLarge,
                color = CarColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                onClick = { onToggleSimulated(!useSimulatedValue) },
                shape = RoundedCornerShape(8.dp),
                color = if (useSimulatedValue) CarColors.AmberContainer else CarColors.SurfaceElevated,
                border = BorderStroke(
                    1.dp,
                    if (useSimulatedValue) CarColors.Amber else CarColors.BorderSubtle
                )
            ) {
                Text(
                    text = if (useSimulatedValue) "تجربة يدوية" else "قراءة حية",
                    style = Typography.labelSmall,
                    color = if (useSimulatedValue) CarColors.Amber else CarColors.Cyan,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        val previewBoxModifier = if (isWideSplit) {
            Modifier
                .fillMaxWidth()
                .weight(1f)
        } else {
            Modifier
                .fillMaxWidth()
                .height(portraitPreviewMaxHeight.coerceAtLeast(110.dp))
        }
        BoxWithConstraints(
            modifier = previewBoxModifier,
            contentAlignment = Alignment.Center
        ) {
            val isWideSpan = widget.normalizedColSpan == 2
            val heightScale = widget.style.cardHeightScale.takeIf { it.isFinite() }?.coerceIn(0.75f, 1.35f) ?: 1f
            val availW = maxWidth.coerceAtLeast(1.dp)
            val availH = maxHeight.coerceAtLeast(1.dp)
            val cardModifier = if (isWideSpan) {
                val maxW = (availW * 0.96f).coerceAtLeast(1.dp)
                val w = maxW
                val maxH = (availH * 0.92f).coerceAtLeast(1.dp)
                val minH = minOf(84.dp, maxH)
                val h = minOf(maxH, w * 0.56f * heightScale).coerceIn(minH, maxH)
                Modifier.width(w).height(h)
            } else {
                val maxW = (availW * 0.96f).coerceAtLeast(1.dp)
                val maxH = (availH * 0.96f).coerceAtLeast(1.dp)
                val maxSide = minOf(maxW, maxH).coerceAtLeast(1.dp)
                val minSide = minOf(80.dp, maxSide)
                val side = minOf(availW * 0.94f, availH * 0.92f).coerceIn(minSide, maxSide)
                val minH = minOf(80.dp, maxH)
                val h = (side * heightScale).coerceIn(minH, maxH)
                Modifier.width(side).height(h)
            }
            DashboardWidgetCard(
                widget = widget,
                rawValue = rawValue,
                stats = stats,
                rawHistory = rawHistory,
                isConnected = isConnected,
                isPreviewMode = true,
                vehicleSpeedKmh = if (widget.sensorId == SensorCatalog.ID_SPEED) rawValue?.roundToInt() else 60,
                modifier = cardModifier
            )
        }

        if (useSimulatedValue) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "اختبار:",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
                Slider(
                    value = simulatedValue.takeIf { it.isFinite() }?.coerceIn(safeMin, safeMax) ?: safeMin,
                    onValueChange = onSimulatedValueChange,
                    valueRange = safeMin..safeMax,
                    colors = SliderDefaults.colors(
                        thumbColor = CarColors.Amber,
                        activeTrackColor = CarColors.Amber,
                        inactiveTrackColor = CarColors.GaugeTrack
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = SensorCatalog.formatCalibratedValue(
                        simulatedValue,
                        widget.style.decimalPlaces,
                        safeMin < 0f
                    ),
                    style = CarTypography.NumericSmall,
                    color = CarColors.Amber,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun EditorTabsAndContent(
    draft: WidgetConfig,
    activeTab: EditorTab,
    onSelectTab: (EditorTab) -> Unit,
    onUpdateDraft: (WidgetConfig) -> Unit,
    onOpenSensorPicker: () -> Unit,
    onResetStats: () -> Unit,
    onPreviewTone: (AlertToneType) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        // Horizontal Tab Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarColors.Surface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EditorTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Surface(
                    onClick = { onSelectTab(tab) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Text(
                        text = tab.titleArabic,
                        style = Typography.labelLarge,
                        color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = CarColors.BorderSubtle)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (activeTab) {
                EditorTab.VALUES -> EditorValuesTab(
                    draft = draft,
                    onUpdateDraft = onUpdateDraft,
                    onOpenSensorPicker = onOpenSensorPicker,
                    onResetStats = onResetStats
                )

                EditorTab.COLORS -> EditorColorsTab(
                    draft = draft,
                    onUpdateDraft = onUpdateDraft
                )

                EditorTab.POINTER_TEXT -> EditorPointerAndTextTab(
                    draft = draft,
                    onUpdateDraft = onUpdateDraft
                )

                EditorTab.ALERTS -> EditorAlertsTab(
                    draft = draft,
                    onUpdateDraft = onUpdateDraft,
                    onPreviewTone = onPreviewTone
                )
            }
        }
    }
}

// ============================================================================
// Tab 1: Data, Display Style, Orientation, Span, Decimals, Offset, Range, Stats
// ============================================================================
@Composable
private fun EditorValuesTab(
    draft: WidgetConfig,
    onUpdateDraft: (WidgetConfig) -> Unit,
    onOpenSensorPicker: () -> Unit,
    onResetStats: () -> Unit
) {
    val style = draft.style
    val meta = remember(draft.sensorId) { SensorCatalog.findMetadata(draft.sensorId) }
    val accent = remember(style.gaugeAccentColorHex) {
        parseHexColorOrDefault(style.gaugeAccentColorHex, CarColors.Cyan)
    }

    // Sensor button
    Surface(
        onClick = onOpenSensorPicker,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = CarColors.SurfaceElevated,
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("الحساس المرتبط", style = Typography.labelMedium, color = CarColors.TextSecondary)
                Text(
                    text = meta?.titleArabic ?: draft.sensorId,
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary
                )
                if (meta != null) {
                    Text(
                        text = "${CarBidi.isolateLtr(meta.codeLabel)} • ${CarBidi.isolateLtr(meta.pidTag)}",
                        style = Typography.labelSmall,
                        color = CarColors.Cyan
                    )
                }
            }
            Text("تغيير الحساس", style = Typography.labelLarge, color = CarColors.Cyan)
        }
    }

    // 8 Real Display Styles + Empty Space with Visual Mini Previews
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("نوع العرض", style = Typography.titleMedium, color = CarColors.TextPrimary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetDisplayStyle.entries.forEach { ds ->
                val selected = style.displayStyle == ds
                Surface(
                    onClick = {
                        val updatedStyle = when (ds) {
                            WidgetDisplayStyle.CLASSIC_DIAL,
                            WidgetDisplayStyle.BOLD_RING -> style.copy(
                                displayStyle = ds,
                                gaugeStartAngle = 135f,
                                gaugeSweepAngle = 270f
                            )
                            WidgetDisplayStyle.WIDE_SEMI_ARC -> style.copy(
                                displayStyle = ds,
                                gaugeStartAngle = 180f,
                                gaugeSweepAngle = 180f
                            )
                            WidgetDisplayStyle.GRADUATED_BAR -> style.copy(
                                displayStyle = ds,
                                orientation = WidgetOrientation.HORIZONTAL
                            )
                            WidgetDisplayStyle.VERTICAL_PILL -> style.copy(
                                displayStyle = ds,
                                orientation = WidgetOrientation.VERTICAL
                            )
                            else -> style.copy(displayStyle = ds)
                        }
                        onUpdateDraft(draft.copy(style = updatedStyle))
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DisplayStyleMiniPreview(displayStyle = ds, accentColor = accent)
                        Text(
                            text = ds.titleArabic,
                            style = Typography.labelMedium,
                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                        )
                    }
                }
            }
        }
    }

    // 5 Real Bundled Number Fonts + Separate Arabic Title Font Selector
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("خط الأرقام الحية", style = Typography.labelLarge, color = CarColors.TextPrimary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NumberFontStyle.entries.forEach { nf ->
                val selected = style.numberFontStyle == nf
                Surface(
                    onClick = { onUpdateDraft(draft.copy(style = style.copy(numberFontStyle = nf))) },
                    modifier = Modifier.heightIn(min = 56.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "128",
                            fontFamily = CarMindFonts.numberFontFamily(nf),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = nf.shortTitleArabic,
                            style = Typography.labelSmall,
                            color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Text("خط العناوين والنصوص", style = Typography.labelLarge, color = CarColors.TextPrimary)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 3
        ) {
            TitleFontStyle.entries.forEach { tf ->
                val selected = style.titleFontStyle == tf
                Surface(
                    onClick = { onUpdateDraft(draft.copy(style = style.copy(titleFontStyle = tf))) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = tf.shortTitleArabic,
                            fontFamily = CarMindFonts.titleFontFamily(tf),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }

    // Column Span (1 vs 2)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("عرض الخانة في الشبكة", style = Typography.labelLarge, color = CarColors.TextPrimary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(1 to "خانة واحدة (×1)", 2 to "دمج خانتين (Span 2)").forEach { (span, label) ->
                val selected = draft.normalizedColSpan == span
                Surface(
                    onClick = { onUpdateDraft(draft.copy(colSpan = span)) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = Typography.labelMedium,
                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                        )
                    }
                }
            }
        }
    }

    // Title & Unit
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = draft.customTitle.orEmpty(),
            onValueChange = { v ->
                onUpdateDraft(draft.copy(customTitle = v.takeIf { it.isNotBlank() }))
            },
            label = { Text("العنوان المخصص") },
            placeholder = { Text(meta?.titleArabic ?: "") },
            singleLine = true,
            colors = carOutlinedFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = draft.customUnit.orEmpty(),
            onValueChange = { v ->
                onUpdateDraft(draft.copy(customUnit = v.takeIf { it.isNotBlank() }))
            },
            label = { Text("الوحدة المخصصة") },
            placeholder = { Text(meta?.defaultUnit ?: "") },
            singleLine = true,
            colors = carOutlinedFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(0.7f)
        )
    }

    // Decimal Places
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("الخانات العشرية", style = Typography.labelLarge, color = CarColors.TextPrimary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            (0..3).forEach { decimals ->
                val selected = style.decimalPlaces == decimals
                Surface(
                    onClick = { onUpdateDraft(draft.copy(style = style.copy(decimalPlaces = decimals))) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = CarBidi.formatInt(decimals),
                            style = CarTypography.NumericSmall,
                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                        )
                    }
                }
            }
        }
    }

    // Calibration Offset (Stepper + Direct Input with clean 0.0 default)
    var offsetText by remember(draft.id) {
        mutableStateOf(formatOffsetNumber(style.calibrationOffset))
    }
    androidx.compose.runtime.LaunchedEffect(style.calibrationOffset) {
        if (offsetText.toFloatOrNull() != style.calibrationOffset) {
            offsetText = formatOffsetNumber(style.calibrationOffset)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("معايرة الإزاحة (Offset)", style = Typography.labelLarge, color = CarColors.TextPrimary)
                Text("خطوة ±0.5", style = Typography.labelSmall, color = CarColors.TextMuted)
                HelpInfoButton(
                    titleArabic = "معايرة الإزاحة (Offset)",
                    explanationArabic = "تُضاف هذه القيمة (بالموجب أو السالب) مباشرةً إلى القراءة القادمة من كمبيوتر السيارة لتصحيح أي فرق ثابت في الحساس.",
                    tipArabic = "إذا كانت سرعة العداد في الطبلون أعلى من قراءة OBD بمقدار 3 كم/س، ضع +3 في خانة الإزاحة ليتطابقا تماماً."
                )
            }
            TextButton(onClick = {
                offsetText = "0.0"
                onUpdateDraft(draft.copy(style = style.copy(calibrationOffset = 0f)))
            }) {
                Text("تصفير", color = CarColors.Amber, maxLines = 1, softWrap = false)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val next = ((style.calibrationOffset - 0.5f) * 10f).roundToInt() / 10f
                    offsetText = formatOffsetNumber(next)
                    onUpdateDraft(draft.copy(style = style.copy(calibrationOffset = next)))
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text("−", style = CarTypography.NumericMedium)
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = offsetText,
                    onValueChange = { raw ->
                        offsetText = raw
                        raw.toFloatOrNull()?.takeIf { it.isFinite() }?.let { v ->
                            onUpdateDraft(draft.copy(style = style.copy(calibrationOffset = v)))
                        }
                    },
                    placeholder = {
                        Text("0.0", style = CarTypography.NumericSmall, color = CarColors.TextMuted)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        fontFamily = CarTypography.NumericSmall.fontFamily,
                        fontSize = 14.sp,
                        color = CarColors.TextPrimary,
                        textDirection = TextDirection.Ltr
                    ),
                    colors = carOutlinedFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedButton(
                onClick = {
                    val next = ((style.calibrationOffset + 0.5f) * 10f).roundToInt() / 10f
                    offsetText = formatOffsetNumber(next)
                    onUpdateDraft(draft.copy(style = style.copy(calibrationOffset = next)))
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text("+", style = CarTypography.NumericMedium)
            }
        }
    }

    // Min / Max Range
    var minText by remember(draft.id) { mutableStateOf(formatCleanNumber(style.minValue)) }
    var maxText by remember(draft.id) { mutableStateOf(formatCleanNumber(style.maxValue)) }
    androidx.compose.runtime.LaunchedEffect(style.minValue) {
        if (minText.toFloatOrNull() != style.minValue) {
            minText = formatCleanNumber(style.minValue)
        }
    }
    androidx.compose.runtime.LaunchedEffect(style.maxValue) {
        if (maxText.toFloatOrNull() != style.maxValue) {
            maxText = formatCleanNumber(style.maxValue)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("نطاق المقياس (Min / Max)", style = Typography.labelLarge, color = CarColors.TextPrimary)
            if (meta != null) {
                TextButton(onClick = {
                    minText = formatCleanNumber(meta.defaultMin)
                    maxText = formatCleanNumber(meta.defaultMax)
                    onUpdateDraft(
                        draft.copy(
                            style = style.copy(
                                minValue = meta.defaultMin,
                                maxValue = meta.defaultMax
                            )
                        )
                    )
                }) {
                    Text("النطاق الافتراضي", color = CarColors.Cyan)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = minText,
                    onValueChange = { raw ->
                        minText = raw
                        raw.toFloatOrNull()?.takeIf { it.isFinite() }?.let { v ->
                            onUpdateDraft(draft.copy(style = style.copy(minValue = v)))
                        }
                    },
                    label = { Text("الحد الأدنى (Min)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        fontFamily = CarTypography.NumericSmall.fontFamily,
                        fontSize = 14.sp,
                        color = CarColors.TextPrimary,
                        textDirection = TextDirection.Ltr
                    ),
                    colors = carOutlinedFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxText,
                    onValueChange = { raw ->
                        maxText = raw
                        raw.toFloatOrNull()?.takeIf { it.isFinite() }?.let { v ->
                            onUpdateDraft(draft.copy(style = style.copy(maxValue = v)))
                        }
                    },
                    label = { Text("الحد الأقصى (Max)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        fontFamily = CarTypography.NumericSmall.fontFamily,
                        fontSize = 14.sp,
                        color = CarColors.TextPrimary,
                        textDirection = TextDirection.Ltr
                    ),
                    colors = carOutlinedFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Manual Scale Step Interval Control (Applies cleanly across all gauge shapes)
    var stepText by remember(draft.id) {
        mutableStateOf(style.scaleStep?.let(::formatCleanNumber).orEmpty())
    }
    androidx.compose.runtime.LaunchedEffect(style.scaleStep) {
        val formatted = style.scaleStep?.let(::formatCleanNumber).orEmpty()
        if (stepText.toFloatOrNull() != style.scaleStep && !(stepText.isBlank() && style.scaleStep == null)) {
            stepText = formatted
        }
    }
    val suggestedSteps = remember(style.minValue, style.maxValue, meta?.defaultScaleStep) {
        GaugeScaleCalculator.suggestedSteps(
            minValue = style.minValue,
            maxValue = style.maxValue,
            defaultStep = meta?.defaultScaleStep
        )
    }
    val computedScalePreview = remember(
        style.minValue,
        style.maxValue,
        style.scaleStep,
        meta?.defaultScaleStep,
        style.decimalPlaces,
        style.useScaleKAbbreviation,
        style.useScaleX1000
    ) {
        GaugeScaleCalculator.computeScale(
            minValue = style.minValue,
            maxValue = style.maxValue,
            manualStep = style.scaleStep,
            defaultStep = meta?.defaultScaleStep,
            decimalPlaces = style.decimalPlaces,
            useKAbbreviation = style.useScaleKAbbreviation,
            useX1000Scale = style.useScaleX1000
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "خطوة التدريج والأرقام (Scale Step)",
                style = Typography.labelLarge,
                color = CarColors.TextPrimary
            )
            TextButton(onClick = {
                stepText = ""
                onUpdateDraft(draft.copy(style = style.copy(scaleStep = null)))
            }) {
                Text("تلقائي نظيف", color = CarColors.Cyan)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = stepText,
                    onValueChange = { raw ->
                        stepText = raw
                        if (raw.isBlank()) {
                            onUpdateDraft(draft.copy(style = style.copy(scaleStep = null)))
                        } else {
                            raw.toFloatOrNull()?.takeIf { it.isFinite() && it > 0.0001f }?.let { v ->
                                onUpdateDraft(draft.copy(style = style.copy(scaleStep = v)))
                            }
                        }
                    },
                    label = { Text("مقدار الخطوة (Step)") },
                    placeholder = { Text(formatCleanNumber(computedScalePreview.stepUsed)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        fontFamily = CarTypography.NumericSmall.fontFamily,
                        fontSize = 14.sp,
                        color = CarColors.TextPrimary,
                        textDirection = TextDirection.Ltr
                    ),
                    colors = carOutlinedFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val isAuto = style.scaleStep == null
            FilterChip(
                selected = isAuto,
                onClick = {
                    stepText = ""
                    onUpdateDraft(draft.copy(style = style.copy(scaleStep = null)))
                },
                label = { Text("تلقائي", maxLines = 1, softWrap = false) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = CarColors.SurfaceElevated,
                    selectedContainerColor = CarColors.CyanContainer,
                    selectedLabelColor = CarColors.Cyan
                )
            )
            suggestedSteps.forEach { presetStep ->
                val isSelected = style.scaleStep != null &&
                    kotlin.math.abs(style.scaleStep - presetStep) < 0.001f
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        stepText = formatCleanNumber(presetStep)
                        onUpdateDraft(draft.copy(style = style.copy(scaleStep = presetStep)))
                    },
                    label = {
                        Text(
                            text = CarBidi.isolateLtr(formatCleanNumber(presetStep)),
                            style = CarTypography.NumericSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CarColors.SurfaceElevated,
                        selectedContainerColor = CarColors.CyanContainer,
                        selectedLabelColor = CarColors.Cyan
                    )
                )
            }
        }

        val previewStr = computedScalePreview.majorTicks.joinToString(" • ") { it.label }
        Text(
            text = "معاينة التدريج: ${CarBidi.isolateLtr(previewStr)}",
            style = Typography.labelSmall,
            color = CarColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        SettingSwitchRow(
            title = "تدريج عداد الدوران (×1000)",
            subtitle = "يعرض 0, 1, 2, 3, 4, 5, 6, 7 مع مؤشر ×1000 صغير للـ RPM",
            checked = style.useScaleX1000,
            onCheckedChange = { enabled ->
                onUpdateDraft(
                    draft.copy(
                        style = style.copy(
                            useScaleX1000 = enabled,
                            useScaleKAbbreviation = if (enabled) false else style.useScaleKAbbreviation
                        )
                    )
                )
            }
        )
        SettingSwitchRow(
            title = "اختصار الآلاف بحرف K في التدريج",
            subtitle = "يعرض الأرقام الكبيرة مثل 2000 بصيغة 2k فقط عند التفعيل",
            checked = style.useScaleKAbbreviation,
            onCheckedChange = { enabled ->
                onUpdateDraft(
                    draft.copy(
                        style = style.copy(
                            useScaleKAbbreviation = enabled,
                            useScaleX1000 = if (enabled) false else style.useScaleX1000
                        )
                    )
                )
            }
        )
    }

    // Min / Max / Avg Corner Stats
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("إحصائيات الزوايا (Min/Max/Avg)", style = Typography.titleMedium, color = CarColors.TextPrimary)
            TextButton(onClick = onResetStats) {
                Text("تصفير القيم", color = CarColors.Amber)
            }
        }
        SettingSwitchRow(
            title = "عرض أقل قيمة (Min)",
            checked = style.showMin,
            onCheckedChange = { onUpdateDraft(draft.copy(style = style.copy(showMin = it))) }
        )
        SettingSwitchRow(
            title = "عرض أعلى قيمة (Max)",
            checked = style.showMax,
            onCheckedChange = { onUpdateDraft(draft.copy(style = style.copy(showMax = it))) }
        )
        SettingSwitchRow(
            title = "عرض المتوسط (Avg)",
            checked = style.showAvg,
            onCheckedChange = { onUpdateDraft(draft.copy(style = style.copy(showAvg = it))) }
        )
        SettingSwitchRow(
            title = "عرض سرعة الاستجابة (Ping ms)",
            checked = style.showPingMs,
            onCheckedChange = { onUpdateDraft(draft.copy(style = style.copy(showPingMs = it))) }
        )
        SettingSwitchRow(
            title = "إظهار أرقام التدريج على المسطرة والقوس",
            checked = style.showScaleNumbers,
            onCheckedChange = { onUpdateDraft(draft.copy(style = style.copy(showScaleNumbers = it))) }
        )
        SettingSwitchRow(
            title = "التلوّن الانفجاري عند الخطر (Full-Card Alert)",
            subtitle = "ملء البطاقة بالكامل بالأحمر أو الأصفر الفاقع عند دخول نطاق الخطر",
            checked = style.fullCardAlertFill,
            onCheckedChange = { onUpdateDraft(draft.copy(style = style.copy(fullCardAlertFill = it))) }
        )
    }
}

// ============================================================================
// Tab 2: Colors, Card Background Gradient, Border, Corner Radius
// ============================================================================
@Composable
private fun EditorColorsTab(
    draft: WidgetConfig,
    onUpdateDraft: (WidgetConfig) -> Unit
) {
    val style = draft.style
    val gradientEnabled = style.backgroundGradientEndHex != null

    ColorPaletteAndHexPicker(
        labelArabic = "لون التمييز والمقياس (Accent)",
        selectedHex = style.gaugeAccentColorHex,
        onColorSelected = {
            onUpdateDraft(draft.copy(style = style.copy(gaugeAccentColorHex = it)))
        }
    )

    HorizontalDivider(color = CarColors.BorderSubtle)

    ColorPaletteAndHexPicker(
        labelArabic = "لون المسار الخلفي للمقياس (Track)",
        selectedHex = style.gaugeTrackColorHex,
        onColorSelected = {
            onUpdateDraft(draft.copy(style = style.copy(gaugeTrackColorHex = it)))
        }
    )

    HorizontalDivider(color = CarColors.BorderSubtle)

    ColorPaletteAndHexPicker(
        labelArabic = "لون خلفية البطاقة (البداية)",
        selectedHex = style.backgroundColorHex,
        onColorSelected = {
            onUpdateDraft(draft.copy(style = style.copy(backgroundColorHex = it)))
        }
    )

    SettingSwitchRow(
        title = "تفعيل التدرج اللوني للخلفية",
        subtitle = "تدرج سلس من أعلى البطاقة إلى أسفلها",
        checked = gradientEnabled,
        onCheckedChange = { enabled ->
            val endHex = if (enabled) style.backgroundGradientEndHex ?: "#071B24" else null
            onUpdateDraft(draft.copy(style = style.copy(backgroundGradientEndHex = endHex)))
        }
    )

    if (gradientEnabled) {
        ColorPaletteAndHexPicker(
            labelArabic = "لون نهاية التدرج للخلفية",
            selectedHex = style.backgroundGradientEndHex ?: "#071B24",
            onColorSelected = {
                onUpdateDraft(draft.copy(style = style.copy(backgroundGradientEndHex = it)))
            }
        )
    }

    HorizontalDivider(color = CarColors.BorderSubtle)

    SettingSwitchRow(
        title = "تلوين ديناميكي متدرج (Dynamic Morph)",
        subtitle = "تدرج سلس للون العداد (أزرق بارد -> أخضر مثالي -> كهرماني -> أحمر خطر)",
        checked = style.dynamicColorMorphing,
        onCheckedChange = {
            onUpdateDraft(draft.copy(style = style.copy(dynamicColorMorphing = it)))
        }
    )

    HorizontalDivider(color = CarColors.BorderSubtle)

    ColorPaletteAndHexPicker(
        labelArabic = "لون إطار البطاقة",
        selectedHex = style.borderColorHex,
        onColorSelected = {
            onUpdateDraft(draft.copy(style = style.copy(borderColorHex = it)))
        }
    )

    SliderWithValueRow(
        label = "شفافية إطار البطاقة (1dp)",
        valueText = "${(style.borderOpacity * 100).roundToInt()}%",
        value = style.borderOpacity,
        valueRange = 0f..1f,
        onValueChange = {
            onUpdateDraft(draft.copy(style = style.copy(borderOpacity = it.coerceIn(0f, 1f))))
        }
    )

    SliderWithValueRow(
        label = "استدارة حواف البطاقة",
        valueText = "${style.cornerRadiusDp} dp",
        value = style.cornerRadiusDp.toFloat(),
        valueRange = 0f..36f,
        onValueChange = {
            onUpdateDraft(draft.copy(style = style.copy(cornerRadiusDp = it.roundToInt().coerceIn(0, 36))))
        }
    )
}

// ============================================================================
// Tab 3: Pointer Style, Gauge Angles, Color Zones, and Text Typography
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorPointerAndTextTab(
    draft: WidgetConfig,
    onUpdateDraft: (WidgetConfig) -> Unit
) {
    val style = draft.style
    val accent = remember(style.gaugeAccentColorHex) {
        parseHexColorOrDefault(style.gaugeAccentColorHex, CarColors.Cyan)
    }

    // Comprehensive Size & Visual Proportion Sliders (always expanded)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CarColors.SurfaceElevated,
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("الأحجام والمقاسات البصرية", style = Typography.titleMedium, color = CarColors.TextPrimary)
                TextButton(
                    onClick = {
                        onUpdateDraft(
                            draft.copy(
                                style = style.copy(
                                    valueStyle = style.valueStyle.copy(fontSizeSp = 26f),
                                    titleStyle = style.titleStyle.copy(fontSizeSp = 13f),
                                    unitStyle = style.unitStyle.copy(fontSizeSp = 12f),
                                    statsFontSizeSp = 13.5f,
                                    scaleNumberSizeSp = 8.5f,
                                    gaugeThicknessScale = 1.0f,
                                    gaugeVisualScale = 1.0f,
                                    cardHeightScale = 1.0f
                                )
                            )
                        )
                    }
                ) {
                    Text("استعادة المقاسات", color = CarColors.Amber, maxLines = 1, softWrap = false)
                }
            }
            SliderWithValueRow(
                label = "حجم الرقم الرئيسي",
                valueText = "${style.valueStyle.fontSizeSp.roundToInt()} sp",
                value = style.valueStyle.fontSizeSp,
                valueRange = 12f..56f,
                onValueChange = {
                    onUpdateDraft(draft.copy(style = style.copy(valueStyle = style.valueStyle.copy(fontSizeSp = it))))
                }
            )
            SliderWithValueRow(
                label = "حجم العنوان",
                valueText = "${style.titleStyle.fontSizeSp.roundToInt()} sp",
                value = style.titleStyle.fontSizeSp,
                valueRange = 8f..26f,
                onValueChange = {
                    onUpdateDraft(draft.copy(style = style.copy(titleStyle = style.titleStyle.copy(fontSizeSp = it))))
                }
            )
            SliderWithValueRow(
                label = "حجم الوحدة",
                valueText = "${style.unitStyle.fontSizeSp.roundToInt()} sp",
                value = style.unitStyle.fontSizeSp,
                valueRange = 8f..24f,
                onValueChange = {
                    onUpdateDraft(draft.copy(style = style.copy(unitStyle = style.unitStyle.copy(fontSizeSp = it))))
                }
            )
            SliderWithValueRow(
                label = "حجم إحصائيات Min/Max/Avg",
                valueText = "${style.statsFontSizeSp.roundToInt()} sp",
                value = style.statsFontSizeSp,
                valueRange = 9f..20f,
                onValueChange = {
                    onUpdateDraft(draft.copy(style = style.copy(statsFontSizeSp = it)))
                }
            )
            SliderWithValueRow(
                label = "حجم أرقام التدريج",
                valueText = "${style.scaleNumberSizeSp.roundToInt()} sp",
                value = style.scaleNumberSizeSp,
                valueRange = 6f..16f,
                onValueChange = {
                    onUpdateDraft(draft.copy(style = style.copy(scaleNumberSizeSp = it)))
                }
            )
            SliderWithValueRow(
                label = "سماكة القوس / الشريط",
                valueText = "${(style.gaugeThicknessScale * 100).roundToInt()}%",
                value = style.gaugeThicknessScale,
                valueRange = 0.55f..1.85f,
                onValueChange = {
                    onUpdateDraft(draft.copy(style = style.copy(gaugeThicknessScale = it)))
                }
            )
            SliderWithValueRow(
                label = "المقياس البصري للعداد",
                valueText = "${(style.gaugeVisualScale * 100).roundToInt()}%",
                value = style.gaugeVisualScale,
                valueRange = 0.70f..1.25f,
                onValueChange = {
                    onUpdateDraft(draft.copy(style = style.copy(gaugeVisualScale = it)))
                }
            )
            SliderWithValueRow(
                label = "ارتفاع / وزن البطاقة",
                valueText = "${(style.cardHeightScale * 100).roundToInt()}%",
                value = style.cardHeightScale,
                valueRange = 0.75f..1.60f,
                onValueChange = {
                    onUpdateDraft(draft.copy(style = style.copy(cardHeightScale = it)))
                }
            )
        }
    }

    HorizontalDivider(color = CarColors.BorderSubtle)

    // Pointer Style (4 visual options)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("نمط المؤشر", style = Typography.titleMedium, color = CarColors.TextPrimary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GaugePointerStyle.entries.forEach { ps ->
                val selected = style.pointerStyle == ps
                Surface(
                    onClick = { onUpdateDraft(draft.copy(style = style.copy(pointerStyle = ps))) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (selected) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PointerStyleMiniPreview(pointerStyle = ps, accentColor = accent)
                        Text(
                            text = ps.titleArabic,
                            style = Typography.labelMedium,
                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                        )
                    }
                }
            }
        }
    }

    ColorPaletteAndHexPicker(
        labelArabic = "لون الإبرة / المؤشر",
        selectedHex = style.pointerColorHex,
        onColorSelected = {
            onUpdateDraft(draft.copy(style = style.copy(pointerColorHex = it)))
        }
    )

    if (style.displayStyle == WidgetDisplayStyle.CLASSIC_DIAL ||
        style.displayStyle == WidgetDisplayStyle.WIDE_SEMI_ARC ||
        style.displayStyle == WidgetDisplayStyle.BOLD_RING
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NeedleThemeMode.entries.forEach { nMode ->
                val selected = style.needleThemeMode == nMode
                Surface(
                    onClick = { onUpdateDraft(draft.copy(style = style.copy(needleThemeMode = nMode))) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            text = nMode.titleArabic,
                            style = Typography.labelSmall,
                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = CarColors.BorderSubtle)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("زوايا القوس", style = Typography.titleMedium, color = CarColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnglePresetChip("180°") {
                        onUpdateDraft(
                            draft.copy(
                                style = style.copy(gaugeStartAngle = 180f, gaugeSweepAngle = 180f)
                            )
                        )
                    }
                    AnglePresetChip("270°") {
                        onUpdateDraft(
                            draft.copy(
                                style = style.copy(gaugeStartAngle = 135f, gaugeSweepAngle = 270f)
                            )
                        )
                    }
                    AnglePresetChip("360°") {
                        onUpdateDraft(
                            draft.copy(
                                style = style.copy(gaugeStartAngle = 270f, gaugeSweepAngle = 360f)
                            )
                        )
                    }
                }
            }
            SliderWithValueRow(
                label = "زاوية البداية",
                valueText = "${style.gaugeStartAngle.roundToInt()}°",
                value = style.gaugeStartAngle,
                valueRange = 0f..360f,
                onValueChange = {
                    onUpdateDraft(draft.copy(style = style.copy(gaugeStartAngle = it)))
                }
            )
            SliderWithValueRow(
                label = "زاوية الامتداد",
                valueText = "${style.gaugeSweepAngle.roundToInt()}°",
                value = style.gaugeSweepAngle,
                valueRange = 60f..360f,
                onValueChange = {
                    onUpdateDraft(draft.copy(style = style.copy(gaugeSweepAngle = it)))
                }
            )
        }
    }

    HorizontalDivider(color = CarColors.BorderSubtle)

    // Color Zones Editor
    ZonesEditorSection(
        sensorId = draft.sensorId,
        minValue = style.minValue,
        maxValue = style.maxValue,
        zonesEnabled = style.zonesEnabled,
        zones = style.zones,
        onToggleZonesEnabled = { enabled ->
            onUpdateDraft(draft.copy(style = style.copy(zonesEnabled = enabled)))
        },
        onZonesChanged = { updatedZones ->
            onUpdateDraft(draft.copy(style = style.copy(zones = updatedZones)))
        }
    )

    HorizontalDivider(color = CarColors.BorderSubtle)

    // Title, Value, Unit Typography Controls
    TextElementStyleEditorCard(
        sectionTitle = "تنسيق العنوان (Title)",
        elementStyle = style.titleStyle,
        maxFontSp = 28f,
        onChange = { onUpdateDraft(draft.copy(style = style.copy(titleStyle = it))) }
    )
    TextElementStyleEditorCard(
        sectionTitle = "تنسيق القيمة الرقمية (Value)",
        elementStyle = style.valueStyle,
        maxFontSp = 56f,
        onChange = { onUpdateDraft(draft.copy(style = style.copy(valueStyle = it))) }
    )
    TextElementStyleEditorCard(
        sectionTitle = "تنسيق الوحدة (Unit)",
        elementStyle = style.unitStyle,
        maxFontSp = 26f,
        onChange = { onUpdateDraft(draft.copy(style = style.copy(unitStyle = it))) }
    )
}

@Composable
private fun AnglePresetChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = CarColors.SurfaceElevated,
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Text(
            text = CarBidi.isolateLtr(label),
            style = CarTypography.NumericSmall,
            color = CarColors.Cyan,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZonesEditorSection(
    sensorId: String,
    minValue: Float,
    maxValue: Float,
    zonesEnabled: Boolean,
    zones: List<GaugeZone>,
    onToggleZonesEnabled: (Boolean) -> Unit,
    onZonesChanged: (List<GaugeZone>) -> Unit
) {
    val meta = remember(sensorId) { SensorCatalog.findMetadata(sensorId) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var newStartText by remember(minValue) { mutableStateOf(formatCleanNumber(minValue)) }
    var newEndText by remember(maxValue) { mutableStateOf(formatCleanNumber(maxValue)) }
    var newZoneColor by remember { mutableStateOf("#FF3B5C") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingSwitchRow(
            title = "تفعيل نطاقات الألوان (Zones)",
            subtitle = "عند تفعيله يتجاوز لون التمييز الموحد",
            checked = zonesEnabled,
            onCheckedChange = onToggleZonesEnabled
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text("نطاقات الألوان (Zones)", style = Typography.titleMedium, color = CarColors.TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (meta != null && meta.defaultZones.isNotEmpty()) {
                    TextButton(onClick = {
                        editingIndex = null
                        onToggleZonesEnabled(true)
                        onZonesChanged(normalizeNonOverlappingZones(meta.defaultZones))
                    }) {
                        Text("نطاقات الحساس", color = CarColors.Cyan, maxLines = 1, softWrap = false)
                    }
                }
                if (zones.isNotEmpty()) {
                    TextButton(onClick = {
                        editingIndex = null
                        onZonesChanged(emptyList())
                    }) {
                        Text("مسح", color = CarColors.Crimson, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        zones.forEachIndexed { index, zone ->
            val zColor = remember(zone.colorHex) { parseHexColorOrDefault(zone.colorHex, CarColors.Cyan) }
            val isEditingThis = editingIndex == index
            Surface(
                onClick = {
                    editingIndex = index
                    newStartText = formatCleanNumber(zone.startValue)
                    newEndText = formatCleanNumber(zone.endValue)
                    newZoneColor = zone.colorHex
                },
                shape = RoundedCornerShape(10.dp),
                color = if (isEditingThis) CarColors.CyanContainer else CarColors.SurfaceElevated,
                border = BorderStroke(1.dp, if (isEditingThis) CarColors.Cyan else CarColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(zColor)
                        )
                        Text(
                            text = CarBidi.isolateLtr("${formatCleanNumber(zone.startValue)} .. ${formatCleanNumber(zone.endValue)}"),
                            style = CarTypography.NumericSmall,
                            color = CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                editingIndex = index
                                newStartText = formatCleanNumber(zone.startValue)
                                newEndText = formatCleanNumber(zone.endValue)
                                newZoneColor = zone.colorHex
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Edit,
                                contentDescription = "تعديل النطاق",
                                tint = CarColors.Cyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (editingIndex == index) editingIndex = null
                                onZonesChanged(zones.filterIndexed { i, _ -> i != index })
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Delete,
                                contentDescription = "حذف النطاق",
                                tint = CarColors.Crimson,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Add or Edit zone row (auto-sorted and non-overlapping)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = newStartText,
                    onValueChange = { newStartText = it },
                    label = { Text("من") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = carOutlinedFieldColors(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = newEndText,
                    onValueChange = { newEndText = it },
                    label = { Text("إلى") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = carOutlinedFieldColors(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = {
                    val s = newStartText.toFloatOrNull()
                    val e = newEndText.toFloatOrNull()
                    if (s != null && e != null && e > s) {
                        val candidate = GaugeZone(s, e, newZoneColor)
                        val updated = upsertZoneWithoutOverlap(zones, editingIndex, candidate)
                        onZonesChanged(updated)
                        editingIndex = null
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CarColors.Cyan,
                    contentColor = CarColors.OnAccent
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
            ) {
                Text(
                    text = if (editingIndex != null) "تحديث" else "إضافة",
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (editingIndex != null) {
                OutlinedButton(
                    onClick = { editingIndex = null },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp)
                ) {
                    Text("إلغاء", maxLines = 1, softWrap = false)
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("#00E676", "#00E5FF", "#FFB300", "#FF3B5C", "#A855F7").forEach { hex ->
                val c = parseHexColorOrDefault(hex, CarColors.Cyan)
                val selected = newZoneColor.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (selected) 2.dp else 1.dp, Color.White, CircleShape)
                        .clickable { newZoneColor = hex }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextElementStyleEditorCard(
    sectionTitle: String,
    elementStyle: TextElementStyle,
    maxFontSp: Float,
    onChange: (TextElementStyle) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val previewColor = remember(elementStyle.colorHex) {
        parseHexColorOrDefault(elementStyle.colorHex, CarColors.TextPrimary)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CarColors.SurfaceElevated,
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                    )
                    Text(
                        text = sectionTitle,
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${CarBidi.isolateLtr("${elementStyle.fontSizeSp.roundToInt()}sp")} • ${elementStyle.placement.titleArabic}",
                    style = Typography.labelMedium,
                    color = CarColors.Cyan,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (expanded) {
                SliderWithValueRow(
                    label = "حجم الخط",
                    valueText = "${elementStyle.fontSizeSp.roundToInt()} sp",
                    value = elementStyle.fontSizeSp,
                    valueRange = 8f..maxFontSp,
                    onValueChange = { onChange(elementStyle.copy(fontSizeSp = it)) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = elementStyle.isBold,
                        onClick = { onChange(elementStyle.copy(isBold = !elementStyle.isBold)) },
                        label = { Text("عريض Bold", style = Typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CarColors.CyanContainer,
                            selectedLabelColor = CarColors.Cyan
                        )
                    )
                    FilterChip(
                        selected = elementStyle.isItalic,
                        onClick = { onChange(elementStyle.copy(isItalic = !elementStyle.isItalic)) },
                        label = { Text("مائل Italic", style = Typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CarColors.CyanContainer,
                            selectedLabelColor = CarColors.Cyan
                        )
                    )
                }

                Text("الموضع:", style = Typography.labelMedium, color = CarColors.TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TextPlacement.entries.forEach { placement ->
                        val selected = elementStyle.placement == placement
                        FilterChip(
                            selected = selected,
                            onClick = { onChange(elementStyle.copy(placement = placement)) },
                            label = { Text(placement.titleArabic, style = Typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CarColors.CyanContainer,
                                selectedLabelColor = CarColors.Cyan
                            )
                        )
                    }
                }

                ColorPaletteAndHexPicker(
                    labelArabic = "لون النص",
                    selectedHex = elementStyle.colorHex,
                    onColorSelected = { onChange(elementStyle.copy(colorHex = it)) }
                )
            }
        }
    }
}

// ============================================================================
// Tab 4: Alerts (Thresholds + Visual Infocar Glow + 5 Audio Tones + ▶ Preview)
// ============================================================================
@Composable
private fun EditorAlertsTab(
    draft: WidgetConfig,
    onUpdateDraft: (WidgetConfig) -> Unit,
    onPreviewTone: (AlertToneType) -> Unit
) {
    val alert = draft.alert

    SettingSwitchRow(
        title = "تفعيل التنبيهات الذكية",
        subtitle = "مراقبة الحدود الحرجة وإطلاق التنبيه المرئي والصوتي",
        checked = alert.enabled,
        onCheckedChange = {
            onUpdateDraft(draft.copy(alert = alert.copy(enabled = it)))
        }
    )

    var upperText by remember(draft.id) {
        mutableStateOf(alert.upperThreshold?.let(::formatCleanNumber).orEmpty())
    }
    var lowerText by remember(draft.id) {
        mutableStateOf(alert.lowerThreshold?.let(::formatCleanNumber).orEmpty())
    }
    androidx.compose.runtime.LaunchedEffect(alert.upperThreshold) {
        val current = upperText.toFloatOrNull()
        if (current != alert.upperThreshold && !(upperText.isBlank() && alert.upperThreshold == null)) {
            upperText = alert.upperThreshold?.let(::formatCleanNumber).orEmpty()
        }
    }
    androidx.compose.runtime.LaunchedEffect(alert.lowerThreshold) {
        val current = lowerText.toFloatOrNull()
        if (current != alert.lowerThreshold && !(lowerText.isBlank() && alert.lowerThreshold == null)) {
            lowerText = alert.lowerThreshold?.let(::formatCleanNumber).orEmpty()
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = upperText,
                onValueChange = { raw ->
                    upperText = raw
                    val parsed = if (raw.isBlank()) null else raw.toFloatOrNull()?.takeIf { it.isFinite() }
                    if (raw.isBlank() || parsed != null) {
                        onUpdateDraft(draft.copy(alert = alert.copy(upperThreshold = parsed)))
                    }
                },
                label = { Text("عتبة الحد الأعلى") },
                placeholder = { Text("مثال: 108") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = carOutlinedFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = lowerText,
                onValueChange = { raw ->
                    lowerText = raw
                    val parsed = if (raw.isBlank()) null else raw.toFloatOrNull()?.takeIf { it.isFinite() }
                    if (raw.isBlank() || parsed != null) {
                        onUpdateDraft(draft.copy(alert = alert.copy(lowerThreshold = parsed)))
                    }
                },
                label = { Text("عتبة الحد الأدنى") },
                placeholder = { Text("مثال: 11.8") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = carOutlinedFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
        }
    }

    HorizontalDivider(color = CarColors.BorderSubtle)

    SettingSwitchRow(
        title = "تنبيه مرئي بأسلوب Infocar",
        subtitle = "توهّج إطار وخلفية البطاقة وتغيير لون الرقم عند الخطر",
        checked = alert.visualAlertEnabled,
        onCheckedChange = {
            onUpdateDraft(draft.copy(alert = alert.copy(visualAlertEnabled = it)))
        }
    )

    if (alert.visualAlertEnabled) {
        ColorPaletteAndHexPicker(
            labelArabic = "لون التنبيه المرئي",
            selectedHex = alert.visualAlertColorHex,
            onColorSelected = {
                onUpdateDraft(draft.copy(alert = alert.copy(visualAlertColorHex = it)))
            }
        )
    }

    HorizontalDivider(color = CarColors.BorderSubtle)

    SettingSwitchRow(
        title = "تنبيه صوتي",
        subtitle = "تشغيل نغمة تحذير مع تهدئة ذكية تمنع التكرار المزعج",
        checked = alert.audioAlertEnabled,
        onCheckedChange = {
            onUpdateDraft(draft.copy(alert = alert.copy(audioAlertEnabled = it)))
        }
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("نغمة التنبيه الصوتي", style = Typography.titleMedium, color = CarColors.TextPrimary)
        AlertToneType.entries.forEach { tone ->
            val selected = alert.toneType == tone
            Surface(
                onClick = { onUpdateDraft(draft.copy(alert = alert.copy(toneType = tone))) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.VolumeUp,
                            contentDescription = null,
                            tint = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tone.titleArabic,
                            style = Typography.titleMedium,
                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                        )
                    }
                    Surface(
                        onClick = { onPreviewTone(tone) },
                        shape = RoundedCornerShape(10.dp),
                        color = CarColors.Background,
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "▶",
                                style = Typography.labelMedium,
                                color = CarColors.Cyan
                            )
                            Text(
                                text = "معاينة",
                                style = Typography.labelSmall,
                                color = CarColors.TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "فترة التهدئة الذكية (Cooldown)",
            style = Typography.labelLarge,
            color = CarColors.TextPrimary
        )
        HelpInfoButton(
            titleArabic = "فترة التهدئة (Cooldown)",
            explanationArabic = "الفاصل الزمني الأدنى بالثواني بين كل تنبيه صوتي وآخر لنفس الحساس عند بقائه فوق عتبة الخطر.",
            tipArabic = "يُفضل ضبطها على 5–10 ثوانٍ حتى لا يتكرر صوت الإنذار بشكل مزعج أثناء التسارع أو الصعود."
        )
    }
    SliderWithValueRow(
        label = "مدة الانتظار",
        valueText = "${alert.cooldownSeconds} ثانية",
        value = alert.cooldownSeconds.toFloat(),
        valueRange = 1f..120f,
        onValueChange = {
            onUpdateDraft(
                draft.copy(
                    alert = alert.copy(cooldownSeconds = it.roundToInt().coerceIn(1, 120))
                )
            )
        }
    )
}

private fun upsertZoneWithoutOverlap(
    existing: List<GaugeZone>,
    editIndex: Int?,
    candidate: GaugeZone
): List<GaugeZone> {
    val others = if (editIndex != null && editIndex in existing.indices) {
        existing.filterIndexed { i, _ -> i != editIndex }
    } else {
        existing
    }
    val adjusted = mutableListOf<GaugeZone>()
    for (z in others) {
        if (z.endValue <= candidate.startValue || z.startValue >= candidate.endValue) {
            adjusted.add(z)
        } else {
            if (z.startValue < candidate.startValue) {
                adjusted.add(z.copy(endValue = candidate.startValue))
            }
            if (z.endValue > candidate.endValue) {
                adjusted.add(z.copy(startValue = candidate.endValue))
            }
        }
    }
    adjusted.add(candidate)
    return normalizeNonOverlappingZones(adjusted)
}

private fun normalizeNonOverlappingZones(zones: List<GaugeZone>): List<GaugeZone> {
    val sorted = zones.filter { it.endValue > it.startValue }.sortedBy { it.startValue }
    val result = mutableListOf<GaugeZone>()
    for (z in sorted) {
        val prev = result.lastOrNull()
        if (prev == null) {
            result.add(z)
        } else if (z.startValue < prev.endValue) {
            val clampedStart = prev.endValue
            if (z.endValue > clampedStart) {
                result.add(z.copy(startValue = clampedStart))
            }
        } else {
            result.add(z)
        }
    }
    return result
}

private fun formatCleanNumber(value: Float): String {
    return if (value % 1f == 0f) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

private fun formatOffsetNumber(value: Float): String {
    return if (abs(value) < 0.0001f) {
        "0.0"
    } else {
        formatCleanNumber(value)
    }
}
