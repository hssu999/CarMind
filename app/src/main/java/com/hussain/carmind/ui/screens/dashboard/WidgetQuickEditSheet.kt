package com.hussain.carmind.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.GaugeScaleCalculator
import com.hussain.carmind.domain.dashboard.NeedleThemeMode
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.SurfaceTexture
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
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.LocalCarSurfaceTexture
import com.hussain.carmind.ui.theme.Typography
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Long-Press Quick Edit [ModalBottomSheet] for immediate in-place customization of any dashboard gauge
 * with live preview, 8 shapes, custom card colors (Auto-Contrast), 4 number fonts, needle/scale options,
 * corner telemetry details, Full-Card Alert Fill, and one-tap apply-to-whole-page.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WidgetQuickEditBottomSheet(
    widget: WidgetConfig,
    page: DashboardPage,
    rawValue: Float?,
    stats: WidgetRuntimeStats?,
    rawHistory: List<Float>,
    isConnected: Boolean,
    pingMs: Int,
    surfaceTexture: SurfaceTexture = LocalCarSurfaceTexture.current,
    onDismiss: () -> Unit,
    onSaveWidget: (WidgetConfig) -> Unit,
    onApplyToWholePage: (WidgetConfig) -> Unit,
    onOpenAdvancedEditor: (WidgetConfig) -> Unit,
    onOpenFormatPainter: (WidgetConfig) -> Unit = {},
    onChangeSensor: () -> Unit,
    onStartMoveOrSwap: () -> Unit,
    onDeleteWidget: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(widget.id) { mutableStateOf(widget) }
    val style = draft.style
    val meta = remember(draft.sensorId) { SensorCatalog.findMetadata(draft.sensorId) }
    val sensorTitle = draft.customTitle?.takeIf { it.isNotBlank() }
        ?: meta?.titleArabic
        ?: draft.sensorId
    val accentColor = remember(style.gaugeAccentColorHex) {
        parseHexColorOrDefault(style.gaugeAccentColorHex, CarColors.Cyan)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CarColors.Surface,
        contentColor = CarColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            val windowInfo = androidx.compose.ui.platform.LocalWindowInfo.current
            val density = androidx.compose.ui.platform.LocalDensity.current
            val containerHeightDp = with(density) { windowInfo.containerSize.height.toDp() }
            val isShortHeight = containerHeightDp > 0.dp && containerHeightDp < 480.dp
            val previewWidth = if (isShortHeight) 132.dp else 156.dp
            val previewHeight = if (isShortHeight) 100.dp else 132.dp
            val maxScrollHeight = if (isShortHeight) 260.dp else 430.dp

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                // Header + Live Mini Preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (isShortHeight) 6.dp else 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DashboardWidgetCard(
                        widget = draft,
                        rawValue = rawValue ?: ((style.minValue + style.maxValue) * 0.45f),
                        stats = stats,
                        rawHistory = rawHistory,
                        isConnected = true,
                        isPreviewMode = true,
                        responsePingMs = if (pingMs > 0) pingMs else 14,
                        surfaceTexture = surfaceTexture,
                        vehicleSpeedKmh = if (draft.sensorId == SensorCatalog.ID_SPEED) rawValue?.roundToInt() else 60,
                        modifier = Modifier
                            .width(previewWidth)
                            .height(previewHeight)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "تخصيص سريع: $sensorTitle",
                            style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = CarColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${style.displayStyle.titleArabic} • ${page.title}",
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickActionMiniChip(
                                label = "الحساس",
                                icon = CarMindIcons.Engine,
                                tint = CarColors.Emerald,
                                onClick = onChangeSensor
                            )
                            QuickActionMiniChip(
                                label = if (draft.normalizedColSpan == 2) "حجم ×1" else "دمج ×2",
                                icon = CarMindIcons.Layers,
                                tint = CarColors.Amber,
                                onClick = {
                                    val nextSpan = if (draft.normalizedColSpan == 2) 1 else 2
                                    draft = draft.copy(colSpan = nextSpan)
                                }
                            )
                            QuickActionMiniChip(
                                label = "تبديل",
                                icon = CarMindIcons.Swap,
                                tint = CarColors.Cyan,
                                onClick = onStartMoveOrSwap
                            )
                            QuickActionMiniChip(
                                label = "نسخ التنسيق",
                                icon = CarMindIcons.Copy,
                                tint = CarColors.Cyan,
                                onClick = { onOpenFormatPainter(draft) }
                            )
                            QuickActionMiniChip(
                                label = "متقدم",
                                icon = CarMindIcons.Tune,
                                tint = CarColors.Cyan,
                                onClick = { onOpenAdvancedEditor(draft) }
                            )
                            QuickActionMiniChip(
                                label = "حذف",
                                icon = CarMindIcons.Delete,
                                tint = CarColors.Crimson,
                                onClick = onDeleteWidget
                            )
                        }
                    }
                }

                HorizontalDivider(color = CarColors.BorderSubtle)

                // Scrollable customization groups
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = maxScrollHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1) All 8 distinct gauge shapes
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "1) شكل العداد (8 أشكال متمايزة)",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WidgetDisplayStyle.GAUGE_SHAPES.forEach { ds ->
                                val selected = style.displayStyle == ds
                                Surface(
                                    onClick = {
                                        val nextStyle = when (ds) {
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
                                        draft = draft.copy(style = nextStyle)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                                    border = BorderStroke(
                                        width = if (selected) 1.6.dp else 1.dp,
                                        color = if (selected) CarColors.Cyan else CarColors.BorderSubtle
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        DisplayStyleMiniPreview(displayStyle = ds, accentColor = accentColor)
                                        Text(
                                            text = ds.titleArabic,
                                            style = Typography.labelMedium,
                                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2) Independent card color + Auto-Contrast protection
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "2) لون مستقل للبطاقة",
                                style = Typography.titleMedium,
                                color = CarColors.TextPrimary
                            )
                            Text(
                                text = "Auto-Contrast نشط",
                                style = Typography.labelSmall,
                                color = CarColors.Emerald
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isThemeDefault = style.customCardColorHex == null
                            Surface(
                                onClick = {
                                    draft = draft.copy(style = style.copy(customCardColorHex = null))
                                },
                                shape = RoundedCornerShape(50),
                                color = if (isThemeDefault) CarColors.CyanContainer else CarColors.SurfaceElevated,
                                border = BorderStroke(
                                    1.2.dp,
                                    if (isThemeDefault) CarColors.Cyan else CarColors.BorderSubtle
                                ),
                                modifier = Modifier.heightIn(min = 42.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "حسب الثيم النشط",
                                        style = Typography.labelMedium,
                                        color = if (isThemeDefault) CarColors.Cyan else CarColors.TextPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            CardBackgroundSwatches.forEach { sw ->
                                val col = remember(sw.hex) { parseHexColorOrDefault(sw.hex, CarColors.SurfaceElevated) }
                                val selected = style.customCardColorHex.equals(sw.hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) CarColors.Cyan else CarColors.Border,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            draft = draft.copy(style = style.copy(customCardColorHex = sw.hex))
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = CarMindIcons.Check,
                                            contentDescription = sw.nameArabic,
                                            tint = CarThemeCatalog.computeAutoTextColor(col),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3) 5 Real Bundled Number Font Styles + Separate Arabic Title Font Selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "3) خط الأرقام الحية",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NumberFontStyle.entries.forEach { fontStyle ->
                                val selected = style.numberFontStyle == fontStyle
                                Surface(
                                    onClick = {
                                        draft = draft.copy(style = style.copy(numberFontStyle = fontStyle))
                                    },
                                    modifier = Modifier.heightIn(min = 56.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (selected) CarColors.Cyan else CarColors.BorderSubtle
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "128",
                                            fontFamily = CarMindFonts.numberFontFamily(fontStyle),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = fontStyle.shortTitleArabic,
                                            style = Typography.labelSmall,
                                            color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "خط العناوين والنصوص",
                            style = Typography.labelLarge,
                            color = CarColors.TextPrimary
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = 3
                        ) {
                            TitleFontStyle.entries.forEach { tf ->
                                val selected = style.titleFontStyle == tf
                                Surface(
                                    onClick = {
                                        draft = draft.copy(style = style.copy(titleFontStyle = tf))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (selected) CarColors.Cyan else CarColors.BorderSubtle
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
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

                    // 4) Needle Mode & Scale Numbers
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "4) تخصيص الإبرة والتدريج",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NeedleThemeMode.entries.forEach { nMode ->
                                val selected = style.needleThemeMode == nMode
                                Surface(
                                    onClick = {
                                        draft = draft.copy(style = style.copy(needleThemeMode = nMode))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) CarColors.Cyan else CarColors.BorderSubtle
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = nMode.titleArabic,
                                            style = Typography.labelSmall,
                                            color = if (selected) CarColors.Cyan else CarColors.TextPrimary,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                        SettingSwitchRow(
                            title = "إظهار أرقام التدريج",
                            subtitle = "أرقام المسطرة والمقياس حول الدائرة أو الشريط",
                            checked = style.showScaleNumbers,
                            onCheckedChange = {
                                draft = draft.copy(style = style.copy(showScaleNumbers = it))
                            }
                        )

                        if (style.showScaleNumbers) {
                            val quickSteps = remember(style.minValue, style.maxValue, meta?.defaultScaleStep) {
                                GaugeScaleCalculator.suggestedSteps(
                                    minValue = style.minValue,
                                    maxValue = style.maxValue,
                                    defaultStep = meta?.defaultScaleStep
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "خطوة التدريج:",
                                    style = Typography.labelSmall,
                                    color = CarColors.TextSecondary
                                )
                                CornerToggleChip(
                                    label = "تلقائي",
                                    checked = style.scaleStep == null,
                                    onToggle = {
                                        draft = draft.copy(style = style.copy(scaleStep = null))
                                    },
                                    modifier = Modifier.width(68.dp)
                                )
                                quickSteps.forEach { stepVal ->
                                    val labelStr = if (stepVal % 1f == 0f) {
                                        stepVal.toInt().toString()
                                    } else {
                                        stepVal.toString()
                                    }
                                    val selected = style.scaleStep != null &&
                                        kotlin.math.abs(style.scaleStep - stepVal) < 0.001f
                                    CornerToggleChip(
                                        label = CarBidi.isolateLtr(labelStr),
                                        checked = selected,
                                        onToggle = {
                                            draft = draft.copy(style = style.copy(scaleStep = stepVal))
                                        },
                                        modifier = Modifier.width(62.dp)
                                    )
                                }
                            }
                            SettingSwitchRow(
                                title = "تدريج عداد الدوران (×1000)",
                                subtitle = "يعرض 0, 1, 2, 3, 4, 5, 6, 7 مع مؤشر ×1000",
                                checked = style.useScaleX1000,
                                onCheckedChange = { enabled ->
                                    draft = draft.copy(
                                        style = style.copy(
                                            useScaleX1000 = enabled,
                                            useScaleKAbbreviation = if (enabled) false else style.useScaleKAbbreviation
                                        )
                                    )
                                }
                            )
                            SettingSwitchRow(
                                title = "اختصار الآلاف (K)",
                                subtitle = "مثال: 2000 -> 2k",
                                checked = style.useScaleKAbbreviation,
                                onCheckedChange = { enabled ->
                                    draft = draft.copy(
                                        style = style.copy(
                                            useScaleKAbbreviation = enabled,
                                            useScaleX1000 = if (enabled) false else style.useScaleX1000
                                        )
                                    )
                                }
                            )
                        }
                    }

                    // 4.5) Comprehensive Size & Proportion Sliders
                    var expandSizes by remember { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CarColors.SurfaceElevated,
                        border = BorderStroke(1.dp, CarColors.BorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandSizes = !expandSizes },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "الأحجام والمقاسات (Sliders)",
                                    style = Typography.titleMedium,
                                    color = CarColors.TextPrimary
                                )
                                Text(
                                    text = if (expandSizes) "إخفاء ▲" else "توسيع ▼",
                                    style = Typography.labelMedium,
                                    color = CarColors.Cyan
                                )
                            }
                            if (expandSizes) {
                                SliderWithValueRow(
                                    label = "حجم الرقم الرئيسي",
                                    valueText = "${style.valueStyle.fontSizeSp.roundToInt()} sp",
                                    value = style.valueStyle.fontSizeSp,
                                    valueRange = 12f..56f,
                                    onValueChange = {
                                        draft = draft.copy(style = style.copy(valueStyle = style.valueStyle.copy(fontSizeSp = it)))
                                    }
                                )
                                SliderWithValueRow(
                                    label = "حجم العنوان",
                                    valueText = "${style.titleStyle.fontSizeSp.roundToInt()} sp",
                                    value = style.titleStyle.fontSizeSp,
                                    valueRange = 8f..26f,
                                    onValueChange = {
                                        draft = draft.copy(style = style.copy(titleStyle = style.titleStyle.copy(fontSizeSp = it)))
                                    }
                                )
                                SliderWithValueRow(
                                    label = "حجم الوحدة",
                                    valueText = "${style.unitStyle.fontSizeSp.roundToInt()} sp",
                                    value = style.unitStyle.fontSizeSp,
                                    valueRange = 8f..24f,
                                    onValueChange = {
                                        draft = draft.copy(style = style.copy(unitStyle = style.unitStyle.copy(fontSizeSp = it)))
                                    }
                                )
                                SliderWithValueRow(
                                    label = "حجم إحصائيات Min/Max/Avg",
                                    valueText = "${style.statsFontSizeSp.roundToInt()} sp",
                                    value = style.statsFontSizeSp,
                                    valueRange = 9f..20f,
                                    onValueChange = {
                                        draft = draft.copy(style = style.copy(statsFontSizeSp = it))
                                    }
                                )
                                SliderWithValueRow(
                                    label = "حجم أرقام التدريج",
                                    valueText = "${style.scaleNumberSizeSp.roundToInt()} sp",
                                    value = style.scaleNumberSizeSp,
                                    valueRange = 6f..16f,
                                    onValueChange = {
                                        draft = draft.copy(style = style.copy(scaleNumberSizeSp = it))
                                    }
                                )
                                SliderWithValueRow(
                                    label = "سماكة القوس / الشريط",
                                    valueText = "${(style.gaugeThicknessScale * 100).roundToInt()}%",
                                    value = style.gaugeThicknessScale,
                                    valueRange = 0.55f..1.85f,
                                    onValueChange = {
                                        draft = draft.copy(style = style.copy(gaugeThicknessScale = it))
                                    }
                                )
                                SliderWithValueRow(
                                    label = "المقياس البصري للعداد",
                                    valueText = "${(style.gaugeVisualScale * 100).roundToInt()}%",
                                    value = style.gaugeVisualScale,
                                    valueRange = 0.70f..1.25f,
                                    onValueChange = {
                                        draft = draft.copy(style = style.copy(gaugeVisualScale = it))
                                    }
                                )
                                SliderWithValueRow(
                                    label = "ارتفاع / وزن البطاقة",
                                    valueText = "${(style.cardHeightScale * 100).roundToInt()}%",
                                    value = style.cardHeightScale,
                                    valueRange = 0.75f..1.60f,
                                    onValueChange = {
                                        draft = draft.copy(style = style.copy(cardHeightScale = it))
                                    }
                                )
                                OutlinedButton(
                                    onClick = {
                                        draft = draft.copy(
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
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("إعادة ضبط المقاسات", style = Typography.labelMedium, color = CarColors.Cyan)
                                }
                            }
                        }
                    }

                    // 5) Corner Telemetry Details (Min / Avg / Max / Ping ms)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "5) تفاصيل زوايا البطاقة",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CornerToggleChip(
                                label = "أدنى Min",
                                checked = style.showMin,
                                onToggle = { draft = draft.copy(style = style.copy(showMin = !style.showMin)) },
                                modifier = Modifier.weight(1f)
                            )
                            CornerToggleChip(
                                label = "متوسط Avg",
                                checked = style.showAvg,
                                onToggle = { draft = draft.copy(style = style.copy(showAvg = !style.showAvg)) },
                                modifier = Modifier.weight(1f)
                            )
                            CornerToggleChip(
                                label = "أقصى Max",
                                checked = style.showMax,
                                onToggle = { draft = draft.copy(style = style.copy(showMax = !style.showMax)) },
                                modifier = Modifier.weight(1f)
                            )
                            CornerToggleChip(
                                label = CarBidi.isolateLtr("Ping ms"),
                                checked = style.showPingMs,
                                onToggle = { draft = draft.copy(style = style.copy(showPingMs = !style.showPingMs)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 6) Dynamic Color Morphing + Full-Card Alert Fill
                    SettingSwitchRow(
                        title = "6) تلوين ديناميكي متدرج (Dynamic Morph)",
                        subtitle = "تدرج سلس للون العداد مع تغير القراءة (أزرق بارد -> أخضر مثالي -> كهرماني -> أحمر خطر)",
                        checked = style.dynamicColorMorphing,
                        onCheckedChange = {
                            draft = draft.copy(style = style.copy(dynamicColorMorphing = it))
                        }
                    )
                    SettingSwitchRow(
                        title = "7) التلوّن الانفجاري عند الخطر (Full-Card Alert)",
                        subtitle = "تلوّن خلفية البطاقة بالكامل بالأحمر أو الأصفر الفاقع عند دخول نطاق التحذير أو الردلاين",
                        checked = style.fullCardAlertFill,
                        onCheckedChange = {
                            draft = draft.copy(style = style.copy(fullCardAlertFill = it))
                        }
                    )
                }

                HorizontalDivider(color = CarColors.BorderSubtle)

                // Footer Buttons (>= 48dp automotive touch targets)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onApplyToWholePage(draft)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, CarColors.Cyan)
                    ) {
                        Text(
                            text = "تطبيق هذا النمط على الصفحة كلها",
                            style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = CarColors.Cyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            onSaveWidget(draft)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(0.75f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        )
                    ) {
                        Text(
                            text = "حفظ العداد",
                            style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionMiniChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = CarColors.SurfaceElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.40f)),
        modifier = Modifier.heightIn(min = 44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = Typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = CarColors.TextPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CornerToggleChip(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onToggle,
        modifier = modifier.heightIn(min = 46.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (checked) CarColors.CyanContainer else CarColors.SurfaceElevated,
        border = BorderStroke(1.dp, if (checked) CarColors.Cyan else CarColors.BorderSubtle)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = Typography.labelSmall.copy(fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium),
                color = if (checked) CarColors.Cyan else CarColors.TextSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
