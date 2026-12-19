package com.hussain.carmind.ui.common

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.FloatingHudLayout
import com.hussain.carmind.data.preferences.FloatingHudSize
import com.hussain.carmind.domain.alerts.AlertComparisonOp
import com.hussain.carmind.domain.alerts.ConditionalAlertCondition
import com.hussain.carmind.domain.alerts.ConditionalAlertDeliveryMode
import com.hussain.carmind.domain.alerts.ConditionalAlertRule
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarThemePresets
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import kotlin.math.roundToInt

/**
 * 12-Theme Color Swatch Picker + Custom HEX input (`#RRGGBB`) with circular live preview.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemePickerGrid(
    selectedHex: String,
    onSelectHex: (String) -> Unit,
    modifier: Modifier = Modifier,
    titleArabic: String = "ثيمات المظهر (12 ثيم + لون مخصص)"
) {
    var hexInput by remember(selectedHex) { mutableStateOf(selectedHex.uppercase()) }
    LaunchedEffect(selectedHex) {
        if (!selectedHex.equals(CarThemePresets.normalizeHexOrNull(hexInput), ignoreCase = true)) {
            hexInput = selectedHex.uppercase()
        }
    }
    val previewColor = remember(selectedHex) {
        CarThemePresets.parseColorOrDefault(selectedHex)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = titleArabic,
                style = Typography.titleSmall,
                color = CarColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(previewColor)
                        .border(1.5.dp, CarColors.TextPrimary.copy(alpha = 0.7f), CircleShape)
                )
                Text(
                    text = CarThemePresets.findPresetName(selectedHex),
                    style = Typography.labelMedium,
                    color = previewColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CarThemePresets.ALL.forEach { preset ->
                val color = remember(preset.hex) { CarThemePresets.parseColorOrDefault(preset.hex) }
                val isSelected = selectedHex.equals(preset.hex, ignoreCase = true)
                Surface(
                    onClick = {
                        hexInput = preset.hex
                        onSelectHex(preset.hex)
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) color.copy(alpha = 0.16f) else CarColors.Background,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) color else CarColors.BorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) CarColors.TextPrimary else CarColors.Border,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = CarMindIcons.Check,
                                    contentDescription = preset.nameArabic,
                                    tint = if (color.luminance() > 0.45f) Color.Black else Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Text(
                            text = preset.nameArabic,
                            style = Typography.labelMedium,
                            color = if (isSelected) color else CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val filtered = raw.take(9)
                    hexInput = filtered
                    CarThemePresets.normalizeHexOrNull(filtered)?.let(onSelectHex)
                },
                label = { Text("لون مخصص HEX (#RRGGBB)", style = Typography.labelSmall) },
                placeholder = { Text("#00E5FF") },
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
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.dp, CarColors.Border, CircleShape)
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CarColors.Background,
                    unfocusedContainerColor = CarColors.Background,
                    focusedBorderColor = CarColors.Cyan,
                    unfocusedBorderColor = CarColors.Border,
                    focusedTextColor = CarColors.TextPrimary,
                    unfocusedTextColor = CarColors.TextPrimary,
                    cursorColor = CarColors.Cyan
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Arabic explanation dialog before opening Android's ACTION_MANAGE_OVERLAY_PERMISSION settings screen.
 */
@Composable
fun OverlayPermissionExplanationDialog(
    onConfirmOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    RtlDialogShell(
        titleArabic = "إذن الظهور فوق التطبيقات",
        subtitleArabic = "مطلوب لتشغيل النافذة العائمة (Mini-HUD)",
        onDismiss = onDismiss,
        maxWidthDp = 460,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                    Text("لاحقاً", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onConfirmOpenSettings,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("منح الإذن الآن", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "لإظهار كبسولة القراءات الحية (السرعة، حرارة التبريد، البطارية...) فوق خرائط جوجل ويوتيوب أثناء القيادة، يرجى تفعيل خيار «الظهور فوق التطبيقات الأخرى» لتطبيق CarMind.",
                style = Typography.bodyLarge,
                color = CarColors.TextPrimary
            )
            Surface(
                color = CarColors.CyanContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.5f))
            ) {
                Text(
                    text = "بمجرد منح الإذن والعودة، ستعمل النافذة العائمة تلقائياً ويمكنك سحبها لأي مكان أو قفل موضعها.",
                    style = Typography.bodyMedium,
                    color = CarColors.TextPrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

/**
 * Complete Floating Mini-HUD customization dialog:
 * - Toggle ON/OFF (with overlay permission awareness)
 * - 1..4 sensors from SensorCatalog
 * - Size (Small / Medium / Large)
 * - Opacity (30%..100%)
 * - Layout (Horizontal / Vertical)
 * - Position Lock + Reset position
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingHudSettingsDialog(
    prefs: CarMindPreferences,
    isShowing: Boolean,
    hasOverlayPermission: Boolean,
    onRequestPermission: () -> Unit,
    onAction: (CarMindAction) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val selectedSensors = remember(prefs.floatingHudSensorIds) {
        prefs.floatingHudSensorIds.take(4).ifEmpty { CarMindPreferences.DEFAULT_FLOATING_HUD_SENSOR_IDS }
    }
    val filteredCatalog = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        SensorCatalog.allSensorMetadata.filter { meta ->
            q.isEmpty() ||
                meta.titleArabic.lowercase().contains(q) ||
                meta.dashboardTitleArabic.lowercase().contains(q) ||
                meta.codeLabel.lowercase().contains(q) ||
                meta.pidTag.lowercase().contains(q)
        }
    }

    RtlDialogShell(
        titleArabic = "إعدادات النافذة العائمة (Mini-HUD)",
        subtitleArabic = "تطفو فوق خرائط جوجل ويوتيوب بالبيانات الحية",
        onDismiss = onDismiss,
        maxWidthDp = 560,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { onAction(CarMindAction.ResetFloatingHudPosition) }) {
                    Text("إعادة الموضع", color = CarColors.Amber, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("تم", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Enable / Disable Toggle
            Surface(
                onClick = {
                    if (!prefs.floatingHudEnabled && !hasOverlayPermission) {
                        onRequestPermission()
                    } else {
                        onAction(CarMindAction.SetFloatingHudEnabled(!prefs.floatingHudEnabled))
                    }
                },
                shape = RoundedCornerShape(14.dp),
                color = if (prefs.floatingHudEnabled) CarColors.CyanContainer else CarColors.SurfaceElevated,
                border = BorderStroke(
                    1.dp,
                    if (prefs.floatingHudEnabled) CarColors.Cyan else CarColors.BorderSubtle
                )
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
                            text = if (isShowing) "النافذة العائمة نشطة الآن" else "تفعيل النافذة العائمة",
                            style = Typography.titleSmall,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = if (!hasOverlayPermission) {
                                "يتطلب إذن الظهور فوق التطبيقات الأخرى"
                            } else {
                                "اسحب الكبسولة لأي مكان أو انقر مزدوجاً للعودة للتطبيق"
                            },
                            style = Typography.labelSmall,
                            color = if (!hasOverlayPermission) CarColors.Amber else CarColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = prefs.floatingHudEnabled && hasOverlayPermission,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable && !hasOverlayPermission) {
                                onRequestPermission()
                            } else {
                                onAction(CarMindAction.SetFloatingHudEnabled(wantEnable))
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CarColors.OnAccent,
                            checkedTrackColor = CarColors.Cyan
                        )
                    )
                }
            }

            // Size + Layout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الحجم", style = Typography.labelLarge, color = CarColors.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FloatingHudSize.entries.forEach { sz ->
                            val selected = prefs.floatingHudSize == sz
                            Surface(
                                onClick = { onAction(CarMindAction.UpdateFloatingHudSize(sz)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) CarColors.CyanContainer else CarColors.Background,
                                border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = sz.titleArabic,
                                        style = Typography.labelSmall,
                                        color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("التخطيط", style = Typography.labelLarge, color = CarColors.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FloatingHudLayout.entries.forEach { layout ->
                            val selected = prefs.floatingHudLayout == layout
                            Surface(
                                onClick = { onAction(CarMindAction.UpdateFloatingHudLayout(layout)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) CarColors.CyanContainer else CarColors.Background,
                                border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = layout.titleArabic,
                                        style = Typography.labelSmall,
                                        color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Opacity Slider (30% .. 100%)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("الشفافية", style = Typography.labelLarge, color = CarColors.TextPrimary)
                    Text(
                        text = CarBidi.isolateLtr("${prefs.floatingHudOpacityPercent}%"),
                        style = CarTypography.NumericSmall,
                        color = CarColors.Cyan
                    )
                }
                Slider(
                    value = prefs.floatingHudOpacityPercent.toFloat(),
                    onValueChange = { v ->
                        onAction(CarMindAction.UpdateFloatingHudOpacity(v.roundToInt().coerceIn(30, 100)))
                    },
                    valueRange = 30f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = CarColors.Cyan,
                        activeTrackColor = CarColors.Cyan
                    )
                )
            }

            // Position Lock
            Surface(
                onClick = { onAction(CarMindAction.UpdateFloatingHudPositionLocked(!prefs.floatingHudPositionLocked)) },
                shape = RoundedCornerShape(12.dp),
                color = CarColors.Background,
                border = BorderStroke(
                    1.dp,
                    if (prefs.floatingHudPositionLocked) CarColors.Amber.copy(alpha = 0.7f) else CarColors.BorderSubtle
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("قفل الموقع أثناء القيادة", style = Typography.titleSmall, color = CarColors.TextPrimary)
                        Text(
                            text = "يمنع تحريك الكبسولة بالغلط عند لمس الشاشة",
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = prefs.floatingHudPositionLocked,
                        onCheckedChange = { onAction(CarMindAction.UpdateFloatingHudPositionLocked(it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CarColors.OnAmber,
                            checkedTrackColor = CarColors.Amber
                        )
                    )
                }
            }

            HorizontalDivider(color = CarColors.BorderSubtle)

            // Sensor Picker (1..4 sensors)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الحساسات المعروضة (${CarBidi.formatInt(selectedSensors.size)}/4)",
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "اختر من 1 إلى 4 حساسات",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    selectedSensors.forEach { id ->
                        val meta = SensorCatalog.findMetadata(id)
                        Surface(
                            onClick = {
                                if (selectedSensors.size > 1) {
                                    onAction(CarMindAction.UpdateFloatingHudSensors(selectedSensors.filterNot { it == id }))
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = CarColors.CyanContainer,
                            border = BorderStroke(1.dp, CarColors.Cyan)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = meta?.dashboardTitleArabic ?: id,
                                    style = Typography.labelMedium,
                                    color = CarColors.Cyan
                                )
                                if (selectedSensors.size > 1) {
                                    Icon(
                                        imageVector = CarMindIcons.Close,
                                        contentDescription = "إزالة",
                                        tint = CarColors.Cyan,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث لإضافة أو استبدال حساس...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CarColors.Background,
                        unfocusedContainerColor = CarColors.Background,
                        focusedBorderColor = CarColors.Cyan,
                        unfocusedBorderColor = CarColors.Border,
                        focusedTextColor = CarColors.TextPrimary,
                        unfocusedTextColor = CarColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filteredCatalog.forEach { meta ->
                        val isPicked = meta.id in selectedSensors
                        Surface(
                            onClick = {
                                val next = if (isPicked) {
                                    if (selectedSensors.size > 1) selectedSensors.filterNot { it == meta.id } else selectedSensors
                                } else if (selectedSensors.size < 4) {
                                    selectedSensors + meta.id
                                } else {
                                    selectedSensors.drop(1) + meta.id
                                }
                                onAction(CarMindAction.UpdateFloatingHudSensors(next))
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isPicked) CarColors.CyanContainer.copy(alpha = 0.6f) else CarColors.Background,
                            border = BorderStroke(1.dp, if (isPicked) CarColors.Cyan else CarColors.BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = meta.titleArabic,
                                        style = Typography.bodyMedium,
                                        color = if (isPicked) CarColors.Cyan else CarColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${CarBidi.isolateLtr(meta.pidTag)} • ${CarBidi.isolateLtr(meta.defaultUnit)}",
                                        style = Typography.labelSmall,
                                        color = CarColors.TextMuted
                                    )
                                }
                                Checkbox(
                                    checked = isPicked,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(checkedColor = CarColors.Cyan)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable Conditional Alert Rules list + Add/Edit launcher.
 * Safe to embed directly inside SettingsScreen's LazyColumn (no nested LazyColumn!).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConditionalAlertRulesPanel(
    rules: List<ConditionalAlertRule>,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingRule by remember { mutableStateOf<ConditionalAlertRule?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "قواعد ثنائية الشرط (${CarBidi.formatInt(rules.count { it.enabled })}/${CarBidi.formatInt(rules.size)} نشطة)",
                style = Typography.labelLarge,
                color = CarColors.TextSecondary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onAction(CarMindAction.ResetBuiltInConditionalAlerts) }) {
                Text("استعادة المدمجة", style = Typography.labelSmall, color = CarColors.Amber)
            }
        }

        rules.forEach { rule ->
            val summaryText = remember(rule) { formatRuleSummaryArabic(rule) }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CarColors.Background,
                border = BorderStroke(
                    1.dp,
                    if (rule.enabled) CarColors.Cyan.copy(alpha = 0.5f) else CarColors.BorderSubtle
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = rule.nameArabic,
                                    style = Typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (rule.enabled) CarColors.TextPrimary else CarColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (rule.isBuiltIn) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = CarColors.CyanContainer
                                    ) {
                                        Text(
                                            text = "مدمجة",
                                            style = Typography.labelSmall,
                                            color = CarColors.Cyan,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = summaryText,
                                style = Typography.bodyMedium,
                                color = CarColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = {
                                onAction(CarMindAction.ToggleConditionalAlertRule(rule.id, it))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CarColors.OnAccent,
                                checkedTrackColor = CarColors.Cyan
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${rule.deliveryMode.titleArabic} • تهدئة ${CarBidi.formatInt(rule.cooldownSeconds)}ث",
                            style = Typography.labelSmall,
                            color = CarColors.TextMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    isCreatingNew = false
                                    editingRule = rule
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("تعديل", style = Typography.labelSmall, color = CarColors.Cyan)
                            }
                            if (!rule.isBuiltIn) {
                                TextButton(
                                    onClick = { onAction(CarMindAction.DeleteConditionalAlertRule(rule.id)) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("حذف", style = Typography.labelSmall, color = CarColors.Crimson)
                                }
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                isCreatingNew = true
                editingRule = ConditionalAlertRule(
                    id = "custom_rule_${System.currentTimeMillis()}",
                    nameArabic = "تنبيه ذكي مخصّص",
                    enabled = true,
                    isBuiltIn = false,
                    condition1 = ConditionalAlertCondition(
                        sensorId = SensorCatalog.ID_COOLANT,
                        operator = AlertComparisonOp.GREATER_THAN,
                        threshold = 102f
                    ),
                    condition2 = ConditionalAlertCondition(
                        sensorId = SensorCatalog.ID_RPM,
                        operator = AlertComparisonOp.GREATER_THAN,
                        threshold = 3000f
                    ),
                    durationSeconds = 5,
                    cooldownSeconds = 30,
                    deliveryMode = ConditionalAlertDeliveryMode.VISUAL_AND_TONE
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CarColors.Cyan,
                contentColor = CarColors.OnAccent
            )
        ) {
            Icon(imageVector = CarMindIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("إضافة قاعدة ذكية مخصّصة", style = Typography.labelLarge)
        }
    }

    editingRule?.let { target ->
        ConditionalAlertRuleEditorDialog(
            initialRule = target,
            isNew = isCreatingNew,
            onDismiss = { editingRule = null },
            onSave = { saved ->
                onAction(CarMindAction.SaveConditionalAlertRule(saved))
                editingRule = null
            }
        )
    }
}

@Composable
fun ConditionalAlertsManagerDialog(
    rules: List<ConditionalAlertRule>,
    onAction: (CarMindAction) -> Unit,
    onDismiss: () -> Unit
) {
    RtlDialogShell(
        titleArabic = "التنبيهات الذكية المركّبة",
        subtitleArabic = "قواعد ثنائية الشرط لحماية المحرك والكهرباء",
        onDismiss = onDismiss,
        maxWidthDp = 560,
        footer = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
            ConditionalAlertRulesPanel(
                rules = rules,
                onAction = onAction
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConditionalAlertRuleEditorDialog(
    initialRule: ConditionalAlertRule,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (ConditionalAlertRule) -> Unit
) {
    var name by remember(initialRule.id) { mutableStateOf(initialRule.nameArabic) }
    var s1 by remember(initialRule.id) { mutableStateOf(initialRule.condition1.sensorId) }
    var op1 by remember(initialRule.id) { mutableStateOf(initialRule.condition1.operator) }
    var val1Text by remember(initialRule.id) { mutableStateOf(formatCleanThreshold(initialRule.condition1.threshold)) }

    var s2 by remember(initialRule.id) { mutableStateOf(initialRule.condition2.sensorId) }
    var op2 by remember(initialRule.id) { mutableStateOf(initialRule.condition2.operator) }
    var val2Text by remember(initialRule.id) { mutableStateOf(formatCleanThreshold(initialRule.condition2.threshold)) }

    var durationSec by remember(initialRule.id) { mutableIntStateOf(initialRule.durationSeconds) }
    var cooldownSec by remember(initialRule.id) { mutableIntStateOf(initialRule.cooldownSeconds) }
    var deliveryMode by remember(initialRule.id) { mutableStateOf(initialRule.deliveryMode) }
    var suppressInSport by remember(initialRule.id) { mutableStateOf(initialRule.suppressInSportMode) }

    RtlDialogShell(
        titleArabic = if (isNew) "إضافة قاعدة ذكية مخصّصة" else "تعديل القاعدة الذكية",
        subtitleArabic = "إذا تحقق الشرط 1 وَ الشرط 2 للمدة المحددة",
        onDismiss = onDismiss,
        maxWidthDp = 520,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                    Text("إلغاء", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        val t1 = val1Text.toFloatOrNull() ?: initialRule.condition1.threshold
                        val t2 = val2Text.toFloatOrNull() ?: initialRule.condition2.threshold
                        onSave(
                            initialRule.copy(
                                nameArabic = name.trim().ifBlank { "قاعدة تنبيه ذكية" },
                                condition1 = ConditionalAlertCondition(s1, op1, t1),
                                condition2 = ConditionalAlertCondition(s2, op2, t2),
                                durationSeconds = durationSec.coerceIn(0, 600),
                                cooldownSeconds = cooldownSec.coerceIn(5, 600),
                                deliveryMode = deliveryMode,
                                suppressInSportMode = suppressInSport
                            )
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("حفظ القاعدة", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("اسم القاعدة") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CarColors.Background,
                    unfocusedContainerColor = CarColors.Background,
                    focusedBorderColor = CarColors.Cyan,
                    unfocusedBorderColor = CarColors.Border,
                    focusedTextColor = CarColors.TextPrimary,
                    unfocusedTextColor = CarColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            ConditionEditorBlock(
                headerLabel = "الشرط الأول (إذا)",
                sensorId = s1,
                operator = op1,
                thresholdText = val1Text,
                onSensorChange = { s1 = it },
                onOperatorChange = { op1 = it },
                onThresholdChange = { val1Text = it }
            )

            ConditionEditorBlock(
                headerLabel = "الشرط الثاني (وَ)",
                sensorId = s2,
                operator = op2,
                thresholdText = val2Text,
                onSensorChange = { s2 = it },
                onOperatorChange = { op2 = it },
                onThresholdChange = { val2Text = it }
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "مدة الاستمرار المطلوبة: ${if (durationSec == 0) "فوري" else "${CarBidi.formatInt(durationSec)} ثانية"}",
                    style = Typography.labelLarge,
                    color = CarColors.TextPrimary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "فوري", 5 to "5ث", 15 to "15ث", 30 to "30ث", 60 to "1د", 120 to "2د").forEach { (sec, label) ->
                        val selected = durationSec == sec
                        Surface(
                            onClick = { durationSec = sec },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) CarColors.CyanContainer else CarColors.Background,
                            border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                        ) {
                            Text(
                                text = label,
                                style = Typography.labelMedium,
                                color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "فترة التهدئة لمنع التكرار (Cooldown): ${CarBidi.formatInt(cooldownSec)} ثانية",
                    style = Typography.labelLarge,
                    color = CarColors.TextPrimary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10, 20, 30, 45, 60, 120).forEach { sec ->
                        val selected = cooldownSec == sec
                        Surface(
                            onClick = { cooldownSec = sec },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) CarColors.CyanContainer else CarColors.Background,
                            border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                        ) {
                            Text(
                                text = "${CarBidi.formatInt(sec)}ث",
                                style = Typography.labelMedium,
                                color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("طريقة التنبيه", style = Typography.labelLarge, color = CarColors.TextPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ConditionalAlertDeliveryMode.entries.forEach { mode ->
                        val selected = deliveryMode == mode
                        Surface(
                            onClick = { deliveryMode = mode },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) CarColors.CyanContainer else CarColors.Background,
                            border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                        ) {
                            Text(
                                text = mode.titleArabic,
                                style = Typography.labelMedium,
                                color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                onClick = { suppressInSport = !suppressInSport },
                shape = RoundedCornerShape(12.dp),
                color = CarColors.Background,
                border = BorderStroke(1.dp, CarColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "كتم القاعدة تلقائياً أثناء مود السبورت",
                        style = Typography.bodyMedium,
                        color = CarColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = suppressInSport,
                        onCheckedChange = { suppressInSport = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CarColors.OnAccent,
                            checkedTrackColor = CarColors.Cyan
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ConditionEditorBlock(
    headerLabel: String,
    sensorId: String,
    operator: AlertComparisonOp,
    thresholdText: String,
    onSensorChange: (String) -> Unit,
    onOperatorChange: (AlertComparisonOp) -> Unit,
    onThresholdChange: (String) -> Unit
) {
    var sensorMenuExpanded by remember { mutableStateOf(false) }
    val meta = remember(sensorId) { SensorCatalog.findMetadata(sensorId) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CarColors.SurfaceElevated,
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = headerLabel, style = Typography.labelLarge, color = CarColors.Cyan)

            Box {
                OutlinedButton(
                    onClick = { sensorMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = meta?.let { "${it.titleArabic} (${it.defaultUnit})" } ?: sensorId,
                        style = Typography.bodyMedium,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(imageVector = CarMindIcons.ChevronDown, contentDescription = null, tint = CarColors.Cyan)
                }
                DropdownMenu(
                    expanded = sensorMenuExpanded,
                    onDismissRequest = { sensorMenuExpanded = false },
                    containerColor = CarColors.SurfaceElevated
                ) {
                    SensorCatalog.allSensorMetadata.forEach { item ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${item.titleArabic} (${item.defaultUnit})",
                                    style = Typography.bodyMedium,
                                    color = if (item.id == sensorId) CarColors.Cyan else CarColors.TextPrimary
                                )
                            },
                            onClick = {
                                sensorMenuExpanded = false
                                onSensorChange(item.id)
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1.3f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AlertComparisonOp.entries.forEach { op ->
                        val selected = operator == op
                        Surface(
                            onClick = { onOperatorChange(op) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) CarColors.CyanContainer else CarColors.Background,
                            border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = op.titleArabic,
                                    style = Typography.labelSmall,
                                    color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = onThresholdChange,
                        singleLine = true,
                        label = { Text("القيمة", style = Typography.labelSmall) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = CarTypography.NumericSmall.copy(color = CarColors.TextPrimary),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CarColors.Background,
                            unfocusedContainerColor = CarColors.Background,
                            focusedBorderColor = CarColors.Cyan,
                            unfocusedBorderColor = CarColors.Border
                        ),
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
        }
    }
}

private fun formatRuleSummaryArabic(rule: ConditionalAlertRule): String {
    val m1 = SensorCatalog.findMetadata(rule.condition1.sensorId)
    val m2 = SensorCatalog.findMetadata(rule.condition2.sensorId)
    val t1 = m1?.dashboardTitleArabic ?: rule.condition1.sensorId
    val t2 = m2?.dashboardTitleArabic ?: rule.condition2.sensorId
    val u1 = m1?.defaultUnit.orEmpty()
    val u2 = m2?.defaultUnit.orEmpty()
    val v1 = formatCleanThreshold(rule.condition1.threshold)
    val v2 = formatCleanThreshold(rule.condition2.threshold)
    val durText = if (rule.durationSeconds > 0) " لمدة ${CarBidi.formatInt(rule.durationSeconds)}ث" else ""
    return "إذا $t1 ${rule.condition1.operator.symbol} ${CarBidi.isolateLtr("$v1$u1")} و $t2 ${rule.condition2.operator.symbol} ${CarBidi.isolateLtr("$v2$u2")}$durText"
}

private fun formatCleanThreshold(v: Float): String {
    val intVal = v.roundToInt()
    return if (kotlin.math.abs(v - intVal.toFloat()) < 0.01f) {
        intVal.toString()
    } else {
        String.format(java.util.Locale.US, "%.1f", v)
    }
}
