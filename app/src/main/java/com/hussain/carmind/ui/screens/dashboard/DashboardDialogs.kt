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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hussain.carmind.data.dashboard.DashboardTemplateCategory
import com.hussain.carmind.data.dashboard.DashboardTemplateId
import com.hussain.carmind.domain.dashboard.CopyStyleScope
import com.hussain.carmind.domain.dashboard.CustomDashboardPreset
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.DashboardGlobalSettings
import com.hussain.carmind.domain.dashboard.DashboardLayoutStyle
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.GaugeSmoothnessPreset
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.ThemePickerGrid
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.state.SensorCategory
import com.hussain.carmind.ui.state.SensorMetadata
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarThemePresets
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import kotlin.math.roundToInt

@Composable
fun RtlDialogShell(
    titleArabic: String,
    subtitleArabic: String? = null,
    onDismiss: () -> Unit,
    maxWidthDp: Int = 560,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 20.dp)
                    .widthIn(max = maxWidthDp.dp)
                    .fillMaxWidth()
                    .heightIn(max = 680.dp),
                shape = RoundedCornerShape(22.dp),
                color = CarColors.Surface,
                border = BorderStroke(1.dp, CarColors.Border)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CarColors.SurfaceElevated)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = titleArabic,
                                style = Typography.titleLarge,
                                color = CarColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subtitleArabic.isNullOrBlank()) {
                                Text(
                                    text = subtitleArabic,
                                    style = Typography.bodyMedium,
                                    color = CarColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Close,
                                contentDescription = "إغلاق",
                                tint = CarColors.TextSecondary
                            )
                        }
                    }

                    HorizontalDivider(color = CarColors.BorderSubtle)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        content()
                    }

                    if (footer != null) {
                        HorizontalDivider(color = CarColors.BorderSubtle)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CarColors.SurfaceElevated)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            footer()
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPaletteAndHexPicker(
    labelArabic: String,
    selectedHex: String,
    onColorSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var hexText by remember { mutableStateOf(selectedHex) }
    androidx.compose.runtime.LaunchedEffect(selectedHex) {
        if (!selectedHex.equals(normalizeHexInputOrNull(hexText), ignoreCase = true)) {
            hexText = selectedHex
        }
    }
    val previewColor = remember(selectedHex) {
        parseHexColorOrDefault(selectedHex, CarColors.Cyan)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = labelArabic,
                style = Typography.labelLarge,
                color = CarColors.TextPrimary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(previewColor)
                        .border(1.dp, CarColors.Border, CircleShape)
                )
                Text(
                    text = CarBidi.isolateLtr(selectedHex.uppercase()),
                    style = CarTypography.NumericSmall,
                    color = CarColors.TextSecondary
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AutomotiveColorSwatches.forEach { swatch ->
                val color = remember(swatch.hex) { parseHexColorOrDefault(swatch.hex, CarColors.Cyan) }
                val isSelected = selectedHex.equals(swatch.hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) CarColors.TextPrimary else CarColors.Border,
                            shape = CircleShape
                        )
                        .clickable {
                            hexText = swatch.hex
                            onColorSelected(swatch.hex)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = CarMindIcons.Check,
                            contentDescription = swatch.nameArabic,
                            tint = if (color.luminance() > 0.5f) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = hexText,
                onValueChange = { raw ->
                    val filtered = raw.take(9)
                    hexText = filtered
                    normalizeHexInputOrNull(filtered)?.let(onColorSelected)
                },
                label = { Text("HEX (#RRGGBB)", style = Typography.labelSmall) },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = CarTypography.NumericSmall.fontFamily,
                    fontSize = 14.sp,
                    color = CarColors.TextPrimary,
                    textDirection = TextDirection.Ltr
                ),
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.dp, CarColors.Border, CircleShape)
                    )
                },
                colors = carOutlinedFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun WidgetActionMenuDialog(
    widget: WidgetConfig,
    page: DashboardPage,
    onDismiss: () -> Unit,
    onCustomizeWidget: () -> Unit,
    onChangeSensor: () -> Unit,
    onChangeDisplayStyle: () -> Unit,
    onToggleColSpan: () -> Unit,
    onStartMoveOrSwap: () -> Unit,
    onRenameWidget: () -> Unit,
    onCopyStyle: () -> Unit,
    onOpenPageSettings: () -> Unit,
    onDeleteWidget: () -> Unit
) {
    val meta = remember(widget.sensorId) { SensorCatalog.findMetadata(widget.sensorId) }
    val widgetName = widget.customTitle?.takeIf { it.isNotBlank() }
        ?: meta?.titleArabic
        ?: widget.sensorId

    RtlDialogShell(
        titleArabic = widgetName,
        subtitleArabic = "${widget.style.displayStyle.titleArabic} • ${page.title}",
        onDismiss = onDismiss,
        maxWidthDp = 460
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionMenuRow(
                title = "تخصيص العنصر",
                subtitle = "الألوان، التدرج، المؤشر، الخانات، والتنبيهات",
                icon = CarMindIcons.Tune,
                accentColor = CarColors.Cyan,
                onClick = onCustomizeWidget
            )
            ActionMenuRow(
                title = "تغيير الحساس",
                subtitle = meta?.let { "${it.titleArabic} (${CarBidi.isolateLtr(it.pidTag)})" } ?: "اختر حساساً",
                icon = CarMindIcons.Engine,
                accentColor = CarColors.Emerald,
                onClick = onChangeSensor
            )
            ActionMenuRow(
                title = "تغيير نوع العرض",
                subtitle = widget.style.displayStyle.titleArabic,
                icon = CarMindIcons.Dashboard,
                accentColor = CarColors.Cyan,
                onClick = onChangeDisplayStyle
            )
            ActionMenuRow(
                title = if (widget.normalizedColSpan == 2) "إلغاء دمج الخانتين (عرض عادي ×1)" else "دمج خانتين (Span 2)",
                subtitle = "توسيع البطاقة على عمودين في الشبكة",
                icon = CarMindIcons.Layers,
                accentColor = CarColors.Amber,
                onClick = onToggleColSpan
            )
            ActionMenuRow(
                title = "نقل / تبديل المكان",
                subtitle = "اختر عنصراً آخر على اللوحة لتبديل موقعهما",
                icon = CarMindIcons.Swap,
                accentColor = CarColors.TextPrimary,
                onClick = onStartMoveOrSwap
            )
            ActionMenuRow(
                title = "إعادة تسمية",
                subtitle = "تعديل العنوان والوحدة المعروضة",
                icon = CarMindIcons.Edit,
                accentColor = CarColors.TextPrimary,
                onClick = onRenameWidget
            )
            ActionMenuRow(
                title = "نسخ النمط",
                subtitle = "تطبيق نفس التنسيق على العناصر أو الصفحات",
                icon = CarMindIcons.Copy,
                accentColor = CarColors.Cyan,
                onClick = onCopyStyle
            )
            ActionMenuRow(
                title = "إعدادات الصفحة",
                subtitle = "${page.title} (${page.rows} صفوف)",
                icon = CarMindIcons.Settings,
                accentColor = CarColors.TextSecondary,
                onClick = onOpenPageSettings
            )
            ActionMenuRow(
                title = "حذف العنصر",
                subtitle = "إزالة العنصر من هذه الصفحة",
                icon = CarMindIcons.Delete,
                accentColor = CarColors.Crimson,
                isDestructive = true,
                onClick = onDeleteWidget
            )
        }
    }
}

@Composable
private fun ActionMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (isDestructive) CarColors.CrimsonContainer.copy(alpha = 0.55f) else CarColors.SurfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (isDestructive) CarColors.Crimson.copy(alpha = 0.4f) else CarColors.BorderSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = Typography.titleMedium,
                    color = if (isDestructive) CarColors.Crimson else CarColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SensorPickerDialog(
    currentSensorId: String?,
    rawValues: Map<String, Float>,
    isConnected: Boolean,
    showResetDefaultsOption: Boolean,
    onDismiss: () -> Unit,
    onSelectSensor: (sensorId: String, applyDefaults: Boolean) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SensorCategory.ALL) }
    var applyDefaults by remember { mutableStateOf(true) }

    val catalogSensors = SensorCatalog.allSensorMetadata
    val filteredSensors = remember(query, selectedCategory, catalogSensors) {
        val q = query.trim().lowercase()
        catalogSensors.filter { meta ->
            val catOk = selectedCategory == SensorCategory.ALL || meta.category == selectedCategory
            val queryOk = q.isEmpty() ||
                meta.titleArabic.lowercase().contains(q) ||
                meta.codeLabel.lowercase().contains(q) ||
                meta.pidTag.lowercase().contains(q) ||
                meta.defaultUnit.lowercase().contains(q)
            catOk && queryOk
        }
    }

    RtlDialogShell(
        titleArabic = "اختيار الحساس",
        subtitleArabic = "اختر القراءة المطلوب عرضها في اللوحة",
        onDismiss = onDismiss,
        maxWidthDp = 560
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("ابحث بالاسم أو PID (مثل 010C)...") },
                leadingIcon = {
                    Icon(
                        imageVector = CarMindIcons.Search,
                        contentDescription = null,
                        tint = CarColors.TextSecondary
                    )
                },
                singleLine = true,
                colors = carOutlinedFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    SensorCategory.ALL,
                    SensorCategory.ENGINE_FUEL,
                    SensorCategory.THERMAL_ELECTRICAL,
                    SensorCategory.PRESSURE_DIAGNOSTICS,
                    SensorCategory.CUSTOM_PIDS
                ).forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.arabicLabel, style = Typography.labelMedium, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CarColors.SurfaceElevated,
                            labelColor = CarColors.TextSecondary,
                            selectedContainerColor = CarColors.CyanContainer,
                            selectedLabelColor = CarColors.Cyan
                        )
                    )
                }
            }

            if (showResetDefaultsOption) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CarColors.SurfaceElevated)
                        .clickable { applyDefaults = !applyDefaults }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = applyDefaults,
                        onCheckedChange = { applyDefaults = it },
                        colors = CheckboxDefaults.colors(checkedColor = CarColors.Cyan)
                    )
                    Text(
                        text = "تطبيق النطاق الافتراضي ونطاقات الألوان للحساس الجديد",
                        style = Typography.bodyMedium,
                        color = CarColors.TextPrimary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredSensors, key = { it.id }) { meta ->
                    val isSelected = meta.id == currentSensorId
                    val liveVal = if (isConnected) rawValues[meta.id] else null
                    SensorPickerRow(
                        meta = meta,
                        liveValue = liveVal,
                        isSelected = isSelected,
                        onClick = { onSelectSensor(meta.id, applyDefaults) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SensorPickerRow(
    meta: SensorMetadata,
    liveValue: Float?,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) CarColors.CyanContainer else CarColors.SurfaceElevated,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) CarColors.Cyan else CarColors.BorderSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = meta.titleArabic,
                    style = Typography.titleMedium,
                    color = if (isSelected) CarColors.Cyan else CarColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${CarBidi.isolateLtr(meta.codeLabel)} • ${CarBidi.isolateLtr(meta.pidTag)}",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary,
                    maxLines = 1
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (liveValue != null) {
                        SensorCatalog.formatCalibratedValue(
                            liveValue,
                            meta.defaultDecimals,
                            meta.supportsSignedDisplay
                        )
                    } else {
                        CarBidi.isolateLtr("--")
                    },
                    style = CarTypography.NumericMedium,
                    color = CarColors.Cyan
                )
                Text(
                    text = CarBidi.isolateLtr(meta.defaultUnit),
                    style = Typography.labelSmall,
                    color = CarColors.TextMuted
                )
            }
        }
    }
}

@Composable
fun DisplayStylePickerDialog(
    currentStyle: WidgetDisplayStyle,
    accentColorHex: String,
    onDismiss: () -> Unit,
    onSelectStyle: (WidgetDisplayStyle) -> Unit
) {
    val accentColor = remember(accentColorHex) { parseHexColorOrDefault(accentColorHex, CarColors.Cyan) }
    val descriptions = remember {
        mapOf(
            WidgetDisplayStyle.CLASSIC_DIAL to "دائرة مدرّجة بأرقام وإبرة سباق ومنطقة ردلاين (ستايل Car Scanner)",
            WidgetDisplayStyle.GIANT_DIGITAL to "رقم عملاق يتمدد لملء عرض البطاقة لقراءة بنصف ثانية",
            WidgetDisplayStyle.GRADUATED_BAR to "شريط عريض مع مسطرة تدريج رقمية واضحة تحته",
            WidgetDisplayStyle.BOLD_RING to "حلقة دائرية سميكة جداً مع قطاع خطر ورقم مركزي ضخم",
            WidgetDisplayStyle.WIDE_SEMI_ARC to "نصف قوس 180° سميك وواضح بتباين عالٍ",
            WidgetDisplayStyle.VERTICAL_PILL to "كبسولة تعبئة عمودية بجانب القيمة الكبيرة للحرارة والوقود",
            WidgetDisplayStyle.LIVE_SPARKLINE to "رقم كبير مع منحنى حي لآخر 30 ثانية لمتابعة التغيّر",
            WidgetDisplayStyle.STATUS_PILL to "بطاقة ملونة دلالياً بالكامل (أخضر/أصفر/أحمر) بتباين فائق",
            WidgetDisplayStyle.EMPTY_SPACE to "خانة فارغة لترتيب تخطيط الشبكة"
        )
    }

    RtlDialogShell(
        titleArabic = "اختيار نوع العرض",
        subtitleArabic = "8 أشكال عالية الوضوح لعدادات السيارة + فراغ",
        onDismiss = onDismiss,
        maxWidthDp = 520
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 440.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(WidgetDisplayStyle.entries) { style ->
                val selected = style == currentStyle
                Surface(
                    onClick = { onSelectStyle(style) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CarColors.Background),
                            contentAlignment = Alignment.Center
                        ) {
                            DisplayStyleMiniPreview(
                                displayStyle = style,
                                accentColor = accentColor
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = style.titleArabic,
                                style = Typography.titleMedium,
                                color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                            )
                            Text(
                                text = descriptions[style].orEmpty(),
                                style = Typography.bodyMedium,
                                color = CarColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = CarMindIcons.Check,
                                contentDescription = null,
                                tint = CarColors.Cyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetRenameDialog(
    widget: WidgetConfig,
    onDismiss: () -> Unit,
    onSave: (customTitle: String?, customUnit: String?) -> Unit
) {
    val meta = remember(widget.sensorId) { SensorCatalog.findMetadata(widget.sensorId) }
    var titleText by remember(widget.id) { mutableStateOf(widget.customTitle.orEmpty()) }
    var unitText by remember(widget.id) { mutableStateOf(widget.customUnit.orEmpty()) }

    RtlDialogShell(
        titleArabic = "إعادة تسمية العنصر",
        subtitleArabic = meta?.titleArabic,
        onDismiss = onDismiss,
        maxWidthDp = 440,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        titleText = ""
                        unitText = ""
                    }
                ) {
                    Text("استعادة الافتراضي", color = CarColors.Amber)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إلغاء", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            onSave(
                                titleText.trim().takeIf { it.isNotEmpty() },
                                unitText.trim().takeIf { it.isNotEmpty() }
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        )
                    ) {
                        Text("حفظ", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = { Text("العنوان المخصص") },
                placeholder = { Text(meta?.titleArabic ?: "اتركه فارغاً للافتراضي") },
                singleLine = true,
                colors = carOutlinedFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = unitText,
                onValueChange = { unitText = it },
                label = { Text("الوحدة المخصصة") },
                placeholder = { Text(meta?.defaultUnit ?: "اتركها فارغة للافتراضي") },
                singleLine = true,
                colors = carOutlinedFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun CopyStyleScopeDialog(
    sourceWidget: WidgetConfig,
    onDismiss: () -> Unit,
    onConfirmCopy: (scope: CopyStyleScope, includeDisplayStyle: Boolean) -> Unit
) {
    var selectedScope by remember { mutableStateOf(CopyStyleScope.SAME_TYPE_IN_PAGE) }
    var includeDisplayStyle by remember { mutableStateOf(false) }

    RtlDialogShell(
        titleArabic = "نسخ النمط",
        subtitleArabic = "تطبيق مظهر هذا العنصر على عناصر أخرى",
        onDismiss = onDismiss,
        maxWidthDp = 480,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("إلغاء", maxLines = 1, softWrap = false)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onConfirmCopy(selectedScope, includeDisplayStyle) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("تطبيق النسخ", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CopyStyleScope.entries.forEach { scope ->
                val isSelected = scope == selectedScope
                Surface(
                    onClick = { selectedScope = scope },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = scope.titleArabic,
                                style = Typography.titleMedium,
                                color = if (isSelected) CarColors.Cyan else CarColors.TextPrimary
                            )
                            Text(
                                text = scope.descriptionArabic,
                                style = Typography.bodyMedium,
                                color = CarColors.TextSecondary
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = CarMindIcons.Check,
                                contentDescription = null,
                                tint = CarColors.Cyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (selectedScope != CopyStyleScope.SAME_TYPE_IN_PAGE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CarColors.SurfaceElevated)
                        .clickable { includeDisplayStyle = !includeDisplayStyle }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = includeDisplayStyle,
                        onCheckedChange = { includeDisplayStyle = it },
                        colors = CheckboxDefaults.colors(checkedColor = CarColors.Cyan)
                    )
                    Text(
                        text = "نسخ نوع العرض أيضاً (${sourceWidget.style.displayStyle.titleArabic})",
                        style = Typography.bodyMedium,
                        color = CarColors.TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun PageManagerDialog(
    config: DashboardConfig,
    onDismiss: () -> Unit,
    onSelectPage: (String) -> Unit,
    onAddPage: () -> Unit,
    onEditPage: (DashboardPage) -> Unit,
    onDeletePage: (String) -> Unit,
    onDuplicatePage: (String) -> Unit = {},
    onSavePageAsPreset: (DashboardPage) -> Unit = {},
    onOpenThemeShare: (() -> Unit)? = null
) {
    RtlDialogShell(
        titleArabic = "إدارة الصفحات",
        subtitleArabic = "عدد الصفحات الحالية: ${config.pages.size}",
        onDismiss = onDismiss,
        maxWidthDp = 520,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onOpenThemeShare != null) {
                    OutlinedButton(
                        onClick = onOpenThemeShare,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f))
                    ) {
                        Text("مشاركة / QR", color = CarColors.Cyan, maxLines = 1, softWrap = false)
                    }
                }
                Button(
                    onClick = onAddPage,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Icon(imageVector = CarMindIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة صفحة جديدة", style = Typography.labelLarge)
                }
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(config.pages, key = { it.id }) { page ->
                val isActive = page.id == config.activePageId
                val colLabel = if (page.autoColumns) "تلقائي" else "${page.columns} أعمدة"
                Surface(
                    onClick = {
                        onSelectPage(page.id)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isActive) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = page.title,
                                style = Typography.titleMedium,
                                color = if (isActive) CarColors.Cyan else CarColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${page.widgets.size} عنصر • ${page.rows} صفوف × $colLabel",
                                style = Typography.bodyMedium,
                                color = CarColors.TextSecondary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onDuplicatePage(page.id) }) {
                                Icon(
                                    imageVector = CarMindIcons.Copy,
                                    contentDescription = "استنساخ صفحة الطبلون",
                                    tint = CarColors.Emerald
                                )
                            }
                            IconButton(onClick = { onSavePageAsPreset(page) }) {
                                Icon(
                                    imageVector = CarMindIcons.Layers,
                                    contentDescription = "حفظ كقالب شخصي",
                                    tint = CarColors.Amber
                                )
                            }
                            IconButton(onClick = { onEditPage(page) }) {
                                Icon(
                                    imageVector = CarMindIcons.Edit,
                                    contentDescription = "تعديل الصفحة",
                                    tint = CarColors.Cyan
                                )
                            }
                            if (config.pages.size > 1) {
                                IconButton(onClick = { onDeletePage(page.id) }) {
                                    Icon(
                                        imageVector = CarMindIcons.Delete,
                                        contentDescription = "حذف الصفحة",
                                        tint = CarColors.Crimson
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PageEditDialog(
    existingPage: DashboardPage?,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        rows: Int,
        columns: Int,
        autoColumns: Boolean,
        layoutStyle: DashboardLayoutStyle,
        twinDialSwapped: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)? = null,
    onSelectTemplate: ((DashboardTemplateId) -> Unit)? = null,
    customPresets: List<CustomDashboardPreset> = emptyList(),
    onSelectCustomPreset: ((String) -> Unit)? = null,
    onRenameCustomPreset: ((CustomDashboardPreset) -> Unit)? = null,
    onDeleteCustomPreset: ((String) -> Unit)? = null
) {
    val showTemplateChoice = existingPage == null && onSelectTemplate != null
    var useTemplateMode by remember(existingPage?.id) { mutableStateOf(showTemplateChoice) }
    var title by remember(existingPage?.id) { mutableStateOf(existingPage?.title ?: "صفحة جديدة") }
    var rows by remember(existingPage?.id) { mutableIntStateOf((existingPage?.rows ?: 2).coerceIn(1, 10)) }
    var columns by remember(existingPage?.id) { mutableIntStateOf((existingPage?.columns ?: 4).coerceIn(1, 6)) }
    var autoColumns by remember(existingPage?.id) { mutableStateOf(existingPage?.autoColumns ?: true) }
    var layoutStyle by remember(existingPage?.id) {
        mutableStateOf(existingPage?.layoutStyle ?: DashboardLayoutStyle.CARPLAY_CARDS)
    }
    var twinDialSwapped by remember(existingPage?.id) {
        mutableStateOf(existingPage?.twinDialSwapped ?: false)
    }

    RtlDialogShell(
        titleArabic = if (existingPage == null) "إضافة صفحة جديدة" else "إعدادات الصفحة",
        subtitleArabic = when {
            existingPage != null -> existingPage.title
            useTemplateMode -> "اختر صفحة فارغة أو أحد القوالب الاحترافية الجاهزة"
            else -> "تخصيص الشبكة والأبعاد (حتى 10×6)"
        },
        onDismiss = onDismiss,
        maxWidthDp = 520,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (existingPage != null && canDelete && onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("حذف الصفحة", color = CarColors.Crimson, maxLines = 1, softWrap = false)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                        Text("إلغاء", maxLines = 1, softWrap = false)
                    }
                    if (!useTemplateMode) {
                        Button(
                            onClick = { onSave(title, rows, columns, autoColumns, layoutStyle, twinDialSwapped) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarColors.Cyan,
                                contentColor = CarColors.OnAccent
                            )
                        ) {
                            Text("حفظ", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (showTemplateChoice) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { useTemplateMode = false },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (!useTemplateMode) CarColors.CyanContainer else CarColors.SurfaceElevated,
                        border = BorderStroke(
                            width = if (!useTemplateMode) 1.5.dp else 1.dp,
                            color = if (!useTemplateMode) CarColors.Cyan else CarColors.BorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Add,
                                contentDescription = null,
                                tint = if (!useTemplateMode) CarColors.Cyan else CarColors.TextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "صفحة فارغة",
                                style = Typography.labelLarge,
                                color = if (!useTemplateMode) CarColors.Cyan else CarColors.TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Surface(
                        onClick = { useTemplateMode = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (useTemplateMode) CarColors.CyanContainer else CarColors.SurfaceElevated,
                        border = BorderStroke(
                            width = if (useTemplateMode) 1.5.dp else 1.dp,
                            color = if (useTemplateMode) CarColors.Cyan else CarColors.BorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Dashboard,
                                contentDescription = null,
                                tint = if (useTemplateMode) CarColors.Cyan else CarColors.TextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "قوالب جاهزة (${DashboardTemplateId.entries.size})",
                                style = Typography.labelLarge,
                                color = if (useTemplateMode) CarColors.Cyan else CarColors.TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (useTemplateMode && onSelectTemplate != null) {
                var showMyPresets by remember { mutableStateOf(false) }
                var selectedTplCategory by remember { mutableStateOf(DashboardTemplateCategory.ALL) }
                val filteredTemplates = remember(selectedTplCategory) {
                    if (selectedTplCategory == DashboardTemplateCategory.ALL) {
                        DashboardTemplateId.entries
                    } else {
                        DashboardTemplateId.entries.filter { it.category == selectedTplCategory }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = showMyPresets,
                            onClick = { showMyPresets = true },
                            label = {
                                Text(
                                    text = "قوالبي الخاصة (${customPresets.size})",
                                    style = Typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CarColors.SurfaceElevated,
                                labelColor = CarColors.TextSecondary,
                                selectedContainerColor = CarColors.AmberContainer,
                                selectedLabelColor = CarColors.Amber
                            )
                        )
                        DashboardTemplateCategory.entries.forEach { cat ->
                            val isSel = !showMyPresets && cat == selectedTplCategory
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    showMyPresets = false
                                    selectedTplCategory = cat
                                },
                                label = {
                                    Text(
                                        text = cat.titleArabic,
                                        style = Typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CarColors.SurfaceElevated,
                                    labelColor = CarColors.TextSecondary,
                                    selectedContainerColor = CarColors.CyanContainer,
                                    selectedLabelColor = CarColors.Cyan
                                )
                            )
                        }
                    }

                    if (showMyPresets) {
                        if (customPresets.isEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = CarColors.SurfaceElevated,
                                border = BorderStroke(1.dp, CarColors.BorderSubtle)
                            ) {
                                Text(
                                    text = "لا توجد قوالب شخصية محفوظة بعد. يمكنك حفظ أي صفحة من قائمة الطبلون عبر «حفظ كقالب شخصي».",
                                    style = Typography.bodyMedium,
                                    color = CarColors.TextSecondary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            customPresets.forEach { preset ->
                                Surface(
                                    onClick = { onSelectCustomPreset?.invoke(preset.id) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = CarColors.SurfaceElevated,
                                    border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = preset.name,
                                                style = Typography.titleMedium,
                                                color = CarColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${preset.page.widgets.size} عنصر • ${preset.page.layoutStyle.titleArabic}",
                                                style = Typography.bodyMedium,
                                                color = CarColors.TextSecondary
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            onRenameCustomPreset?.let { renameCb ->
                                                IconButton(onClick = { renameCb(preset) }) {
                                                    Icon(
                                                        imageVector = CarMindIcons.Edit,
                                                        contentDescription = "إعادة تسمية القالب",
                                                        tint = CarColors.Cyan
                                                    )
                                                }
                                            }
                                            onDeleteCustomPreset?.let { deleteCb ->
                                                IconButton(onClick = { deleteCb(preset.id) }) {
                                                    Icon(
                                                        imageVector = CarMindIcons.Delete,
                                                        contentDescription = "حذف القالب",
                                                        tint = CarColors.Crimson
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                    filteredTemplates.forEach { tpl ->
                        val tplAccent = remember(tpl.accentHex) {
                            CarThemePresets.parseColorOrDefault(tpl.accentHex, CarColors.Cyan)
                        }
                        val tplIcon = when (tpl.category) {
                            DashboardTemplateCategory.OEM -> if (tpl == DashboardTemplateId.TWIN_DIAL_OEM) CarMindIcons.Swap else CarMindIcons.Dashboard
                            DashboardTemplateCategory.PERFORMANCE -> if (tpl == DashboardTemplateId.FULL_BLEED_WALL_PRESET) CarMindIcons.Layers else CarMindIcons.Acceleration
                            DashboardTemplateCategory.THERMAL_HEALTH -> CarMindIcons.MaintenanceWrench
                            DashboardTemplateCategory.MINIMAL_NIGHT_HUD -> CarMindIcons.Layers
                            DashboardTemplateCategory.ECO -> CarMindIcons.Fuel
                            DashboardTemplateCategory.ALL -> CarMindIcons.Dashboard
                        }
                        Surface(
                            onClick = { onSelectTemplate(tpl) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = CarColors.SurfaceElevated,
                            border = BorderStroke(1.dp, tplAccent.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.size(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = tplAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, tplAccent.copy(alpha = 0.45f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = tplIcon,
                                            contentDescription = null,
                                            tint = tplAccent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = tpl.titleArabic,
                                            style = Typography.titleMedium,
                                            color = CarColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = tplAccent.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = tpl.badgeText,
                                                style = Typography.labelSmall,
                                                color = tplAccent,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = tpl.layoutStyle.titleArabic,
                                        style = Typography.labelSmall,
                                        color = tplAccent.copy(alpha = 0.9f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tpl.descriptionArabic,
                                        style = Typography.bodyMedium,
                                        color = CarColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            } else {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم الصفحة") },
                    singleLine = true,
                    colors = carOutlinedFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Cockpit Layout Style selector (4 modes)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "نمط الكوكبيت وتوزيع اللوحة",
                        style = Typography.labelLarge,
                        color = CarColors.TextPrimary
                    )
                    DashboardLayoutStyle.entries.forEach { ls ->
                        val selected = layoutStyle == ls
                        Surface(
                            onClick = { layoutStyle = ls },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) CarColors.Cyan else CarColors.BorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ls.titleArabic,
                                        style = Typography.titleMedium,
                                        color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                                    )
                                    Text(
                                        text = ls.subtitleArabic,
                                        style = Typography.bodyMedium,
                                        color = CarColors.TextSecondary
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = CarMindIcons.Check,
                                        contentDescription = null,
                                        tint = CarColors.Cyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (layoutStyle == DashboardLayoutStyle.TWIN_DIAL_COCKPIT) {
                        SettingSwitchRow(
                            title = "تبديل موقع العدادين (السرعة ⇄ RPM)",
                            subtitle = "عكس موضع عداد السرعة ودورات المحرك يميناً ويساراً",
                            checked = twinDialSwapped,
                            onCheckedChange = { twinDialSwapped = it }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "عدد الصفوف: ${CarBidi.formatInt(rows)} (حتى 10)",
                        style = Typography.labelLarge,
                        color = CarColors.TextPrimary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        maxItemsInEachRow = 5
                    ) {
                        (1..10).forEach { r ->
                            val selected = rows == r
                            Surface(
                                onClick = { rows = r },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                                border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = CarBidi.formatInt(r),
                                        style = CarTypography.NumericSmall,
                                        color = if (selected) CarColors.Cyan else CarColors.TextPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "عدد الأعمدة (حتى 6)",
                        style = Typography.labelLarge,
                        color = CarColors.TextPrimary
                    )
                    Surface(
                        onClick = { autoColumns = !autoColumns },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (autoColumns) CarColors.CyanContainer else CarColors.SurfaceElevated,
                        border = BorderStroke(1.dp, if (autoColumns) CarColors.Cyan else CarColors.BorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تكيّف ذكي تلقائي",
                                    style = Typography.titleMedium,
                                    color = if (autoColumns) CarColors.Cyan else CarColors.TextPrimary
                                )
                                Text(
                                    text = "3 أعمدة بالجوال طولياً • 4 أعمدة بشاشة السيارة عرضياً",
                                    style = Typography.bodyMedium,
                                    color = CarColors.TextSecondary
                                )
                            }
                            Switch(
                                checked = autoColumns,
                                onCheckedChange = { autoColumns = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = CarColors.Cyan)
                            )
                        }
                    }

                    if (!autoColumns) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = 3
                        ) {
                            (1..6).forEach { c ->
                                val selected = columns == c
                                Surface(
                                    onClick = { columns = c },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                                    border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${CarBidi.formatInt(c)} أعمدة",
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
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalDashboardSettingsDialog(
    settings: DashboardGlobalSettings,
    onDismiss: () -> Unit,
    onUpdateSettings: (DashboardGlobalSettings) -> Unit,
    onApplyAppearanceToWidgets: (
        accentColorHex: String,
        titleSizeSp: Float,
        valueSizeSp: Float,
        unitSizeSp: Float
    ) -> Unit,
    onResetDefaults: () -> Unit,
    appThemeHex: String = CarThemePresets.DEFAULT_ACCENT_HEX,
    onSelectAppThemeHex: ((String) -> Unit)? = null,
    surfaceTexture: SurfaceTexture = settings.surfaceTexture,
    onSelectSurfaceTexture: (SurfaceTexture) -> Unit = {},
    onOpenGlobalStyleApply: (() -> Unit)? = null
) {
    var draft by remember(settings) { mutableStateOf(settings) }
    var draftTexture by remember(surfaceTexture) { mutableStateOf(surfaceTexture) }
    var accentHex by remember(settings) { mutableStateOf(settings.globalAccentColorHex) }
    var titleSize by remember(settings) { mutableFloatStateOf(settings.globalTitleSizeSp) }
    var valueSize by remember(settings) { mutableFloatStateOf(settings.globalValueSizeSp) }
    var unitSize by remember(settings) { mutableFloatStateOf(settings.globalUnitSizeSp) }
    var confirmReset by remember { mutableStateOf(false) }

    val previewWidget = remember(accentHex, titleSize, valueSize, unitSize, draft.backgroundColorHex) {
        SensorCatalog.createDefaultWidgetConfig(
            sensorId = SensorCatalog.ID_RPM,
            displayStyle = WidgetDisplayStyle.CLASSIC_DIAL,
            globalAccentColorHex = accentHex,
            titleSizeSp = titleSize,
            valueSizeSp = valueSize,
            unitSizeSp = unitSize
        ).let { base ->
            base.copy(
                style = base.style.copy(
                    zonesEnabled = false,
                    backgroundColorHex = CarColors.Surface.let { base.style.backgroundColorHex }
                )
            )
        }
    }
    val previewBg = remember(draft.backgroundColorHex) {
        parseHexColorOrDefault(draft.backgroundColorHex, CarColors.Background)
    }

    RtlDialogShell(
        titleArabic = "إعدادات اللوحة العامة",
        subtitleArabic = "تخصيص المظهر العام وأحجام الخطوط وسلوك العرض",
        onDismiss = onDismiss,
        maxWidthDp = 560,
        footer = {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (confirmReset) {
                    Button(
                        onClick = {
                            onResetDefaults()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Crimson,
                            contentColor = CarColors.OnDanger
                        )
                    ) {
                        Text("تأكيد الاستعادة", maxLines = 1, softWrap = false)
                    }
                } else {
                    TextButton(onClick = { confirmReset = true }) {
                        Text("استعادة الافتراضي", color = CarColors.Crimson, maxLines = 1, softWrap = false)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                        Text("إغلاق", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            onUpdateSettings(
                                draft.copy(
                                    globalAccentColorHex = accentHex,
                                    globalTitleSizeSp = titleSize,
                                    globalValueSizeSp = valueSize,
                                    globalUnitSizeSp = unitSize
                                )
                            )
                            onApplyAppearanceToWidgets(accentHex, titleSize, valueSize, unitSize)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        )
                    ) {
                        Text("تطبيق على الكل", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sticky Live Mini Preview Card reacting immediately to accent & font sizes
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(16.dp),
                color = previewBg,
                border = BorderStroke(1.dp, CarColors.Border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DashboardWidgetCard(
                        widget = previewWidget,
                        rawValue = 3250f,
                        stats = null,
                        rawHistory = emptyList(),
                        isConnected = true,
                        isPreviewMode = true,
                        surfaceTexture = draftTexture,
                        modifier = Modifier
                            .width(140.dp)
                            .height(118.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "معاينة حية مصغّرة",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "تعكس لون التمييز وأحجام العنوان والقيمة والوحدة لحظياً.",
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary
                        )
                        Text(
                            text = "العنوان ${titleSize.roundToInt()} • القيمة ${valueSize.roundToInt()} • الوحدة ${unitSize.roundToInt()}",
                            style = CarTypography.NumericSmall,
                            color = parseHexColorOrDefault(accentHex, CarColors.Cyan)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (onSelectAppThemeHex != null) {
                    ThemePickerGrid(
                        titleArabic = "ثيم التطبيق العام (اختصار سريع)",
                        selectedHex = appThemeHex,
                        onSelectHex = { hex ->
                            onSelectAppThemeHex(hex)
                            accentHex = hex
                        }
                    )
                    HorizontalDivider(color = CarColors.BorderSubtle)
                }

                ColorPaletteAndHexPicker(
                    labelArabic = "لون التمييز العام",
                    selectedHex = accentHex,
                    onColorSelected = { accentHex = it }
                )

                HorizontalDivider(color = CarColors.BorderSubtle)

                // Global font sizes
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "أحجام الخطوط العامة",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    SliderWithValueRow(
                        label = "حجم العنوان",
                        valueText = "${titleSize.roundToInt()} sp",
                        value = titleSize,
                        valueRange = 10f..22f,
                        onValueChange = { titleSize = it }
                    )
                    SliderWithValueRow(
                        label = "حجم القيمة",
                        valueText = "${valueSize.roundToInt()} sp",
                        value = valueSize,
                        valueRange = 16f..46f,
                        onValueChange = { valueSize = it }
                    )
                    SliderWithValueRow(
                        label = "حجم الوحدة",
                        valueText = "${unitSize.roundToInt()} sp",
                        value = unitSize,
                        valueRange = 9f..20f,
                        onValueChange = { unitSize = it }
                    )
                }

                HorizontalDivider(color = CarColors.BorderSubtle)

                ColorPaletteAndHexPicker(
                    labelArabic = "لون خلفية اللوحة",
                    selectedHex = draft.backgroundColorHex,
                    onColorSelected = {
                        val updated = draft.copy(backgroundColorHex = it)
                        draft = updated
                        onUpdateSettings(updated)
                    }
                )

                // 4 Surface Textures selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "خامة سطح العدادات والبطاقات",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    SurfaceTexture.entries.forEach { tex ->
                        val selected = draftTexture == tex
                        Surface(
                            onClick = {
                                draftTexture = tex
                                val updated = draft.copy(surfaceTexture = tex)
                                draft = updated
                                onUpdateSettings(updated)
                                onSelectSurfaceTexture(tex)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                            border = BorderStroke(
                                if (selected) 1.4.dp else 1.dp,
                                if (selected) CarColors.Cyan else CarColors.BorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tex.titleArabic,
                                        style = Typography.titleMedium,
                                        color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                                    )
                                    Text(
                                        text = tex.subtitleArabic,
                                        style = Typography.bodyMedium,
                                        color = CarColors.TextSecondary
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = CarMindIcons.Check,
                                        contentDescription = null,
                                        tint = CarColors.Cyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (onOpenGlobalStyleApply != null) {
                    Button(
                        onClick = {
                            onDismiss()
                            onOpenGlobalStyleApply()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.CyanContainer,
                            contentColor = CarColors.Cyan
                        ),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f))
                    ) {
                        Icon(CarMindIcons.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("التنسيق الشامل (تطبيق على الجميع)", style = Typography.titleMedium)
                    }
                    HorizontalDivider(color = CarColors.BorderSubtle)
                }

                // 4.1 Smooth Telemetry Interpolation preset picker
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "نعومة حركة العدادات",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GaugeSmoothnessPreset.entries.forEach { preset ->
                            val selected = draft.gaugeSmoothness == preset
                            Surface(
                                onClick = {
                                    val updated = draft.copy(gaugeSmoothness = preset)
                                    draft = updated
                                    onUpdateSettings(updated)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                                border = BorderStroke(
                                    if (selected) 1.4.dp else 1.dp,
                                    if (selected) CarColors.Cyan else CarColors.BorderSubtle
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = preset.titleArabic,
                                        style = Typography.labelLarge,
                                        color = if (selected) CarColors.Cyan else CarColors.TextPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                SettingSwitchRow(
                    title = "تلوين ديناميكي متدرج للجميع",
                    subtitle = "تدرج لوني سلس (lerp) حسب مدى الحساس بدلاً من القفز المفاجئ بين الألوان",
                    checked = draft.globalDynamicColorMorphing,
                    onCheckedChange = {
                        val updated = draft.copy(globalDynamicColorMorphing = it)
                        draft = updated
                        onUpdateSettings(updated)
                    }
                )

                HorizontalDivider(color = CarColors.BorderSubtle)

                // 4.3 Grid Spacing & Safe Screen Margins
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
                        Text(
                            text = "تباعد البطاقات وهوامش الشاشة",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        SliderWithValueRow(
                            label = "تباعد البطاقات",
                            valueText = "${draft.gridSpacingDp.coerceIn(2, 16)} dp",
                            value = draft.gridSpacingDp.coerceIn(2, 16).toFloat(),
                            valueRange = 2f..16f,
                            onValueChange = { v ->
                                val updated = draft.copy(gridSpacingDp = v.roundToInt().coerceIn(2, 16))
                                draft = updated
                                onUpdateSettings(updated)
                            }
                        )
                        SliderWithValueRow(
                            label = "الهامش الأفقي الآمن",
                            valueText = "${draft.safeMarginHorizontalDp.coerceIn(0, 24)} dp",
                            value = draft.safeMarginHorizontalDp.coerceIn(0, 24).toFloat(),
                            valueRange = 0f..24f,
                            onValueChange = { v ->
                                val updated = draft.copy(safeMarginHorizontalDp = v.roundToInt().coerceIn(0, 24))
                                draft = updated
                                onUpdateSettings(updated)
                            }
                        )
                        SliderWithValueRow(
                            label = "الهامش العمودي الآمن",
                            valueText = "${draft.safeMarginVerticalDp.coerceIn(0, 24)} dp",
                            value = draft.safeMarginVerticalDp.coerceIn(0, 24).toFloat(),
                            valueRange = 0f..24f,
                            onValueChange = { v ->
                                val updated = draft.copy(safeMarginVerticalDp = v.roundToInt().coerceIn(0, 24))
                                draft = updated
                                onUpdateSettings(updated)
                            }
                        )
                    }
                }

                HorizontalDivider(color = CarColors.BorderSubtle)

                SettingSwitchRow(
                    title = "ملء الشاشة تلقائياً بدون تمرير",
                    subtitle = "توزيع ارتفاع العدادات تلقائياً لتلائم الشاشة كاملةً دفعة واحدة",
                    checked = draft.autoFitScreenHeight,
                    onCheckedChange = {
                        val updated = draft.copy(autoFitScreenHeight = it)
                        draft = updated
                        onUpdateSettings(updated)
                    }
                )
                SettingSwitchRow(
                    title = "إظهار تبويبات الصفحات",
                    subtitle = "شريط الانتقال السريع بين صفحات اللوحة",
                    checked = draft.showPageTabs,
                    onCheckedChange = {
                        val updated = draft.copy(showPageTabs = it)
                        draft = updated
                        onUpdateSettings(updated)
                    }
                )
                SettingSwitchRow(
                    title = "إظهار شريط الاتصال العلوي",
                    subtitle = "حالة محول OBD2 وزر التشغيل السريع",
                    checked = draft.showConnectionBanner,
                    onCheckedChange = {
                        val updated = draft.copy(showConnectionBanner = it)
                        draft = updated
                        onUpdateSettings(updated)
                    }
                )
                SettingSwitchRow(
                    title = "إبقاء الشاشة مضاءة دائماً",
                    subtitle = "منع انطفاء الشاشة أثناء القيادة",
                    checked = draft.keepScreenOn,
                    onCheckedChange = {
                        val updated = draft.copy(keepScreenOn = it)
                        draft = updated
                        onUpdateSettings(updated)
                    }
                )
                SettingSwitchRow(
                    title = "الانتقال التلقائي عند التنبيه",
                    subtitle = "التبديل لصفحة الحساس تلقائياً عند تجاوز عتبة الخطر",
                    checked = draft.autoSwitchPageOnAlert,
                    onCheckedChange = {
                        val updated = draft.copy(autoSwitchPageOnAlert = it)
                        draft = updated
                        onUpdateSettings(updated)
                    }
                )
            }
        }
    }
}

@Composable
fun HelpInfoButton(
    titleArabic: String,
    explanationArabic: String,
    tipArabic: String? = null,
    modifier: Modifier = Modifier,
    buttonSize: androidx.compose.ui.unit.Dp = 28.dp
) {
    var showDialog by remember { mutableStateOf(false) }

    IconButton(
        onClick = { showDialog = true },
        modifier = modifier.size(maxOf(buttonSize, 48.dp))
    ) {
        Surface(
            modifier = Modifier.size(buttonSize),
            shape = CircleShape,
            color = CarColors.SurfaceElevated,
            border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = CarMindIcons.HelpQuestion,
                    contentDescription = "شرح $titleArabic",
                    tint = CarColors.Cyan,
                    modifier = Modifier.size(buttonSize * 0.6f)
                )
            }
        }
    }

    if (showDialog) {
        RtlDialogShell(
            titleArabic = titleArabic,
            subtitleArabic = "دليل الاستخدام العملي",
            onDismiss = { showDialog = false },
            maxWidthDp = 440,
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { showDialog = false },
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
                    text = explanationArabic,
                    style = Typography.bodyLarge,
                    color = CarColors.TextPrimary
                )
                if (!tipArabic.isNullOrBlank()) {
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
                            Text(
                                text = "نصيحة عملية:",
                                style = Typography.labelLarge,
                                color = CarColors.Cyan
                            )
                            Text(
                                text = tipArabic,
                                style = Typography.bodyMedium,
                                color = CarColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SliderWithValueRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = Typography.bodyMedium, color = CarColors.TextSecondary)
            Text(
                text = CarBidi.isolateLtr(valueText),
                style = CarTypography.NumericSmall,
                color = CarColors.Cyan
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = CarColors.Cyan,
                activeTrackColor = CarColors.Cyan,
                inactiveTrackColor = CarColors.GaugeTrack
            )
        )
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CarColors.SurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = Typography.titleMedium, color = CarColors.TextPrimary)
            if (!subtitle.isNullOrBlank()) {
                Text(text = subtitle, style = Typography.bodyMedium, color = CarColors.TextSecondary)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        // Only explicit Switch taps toggle state so vertical scrolling never triggers accidental flips.
        Box(
            modifier = Modifier.heightIn(min = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedTrackColor = CarColors.Cyan)
            )
        }
    }
}

@Composable
fun carOutlinedFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CarColors.Cyan,
    unfocusedBorderColor = CarColors.Border,
    focusedTextColor = CarColors.TextPrimary,
    unfocusedTextColor = CarColors.TextPrimary,
    focusedLabelColor = CarColors.Cyan,
    unfocusedLabelColor = CarColors.TextSecondary,
    cursorColor = CarColors.Cyan
)
