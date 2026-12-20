package com.hussain.carmind.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hussain.carmind.domain.dashboard.GlobalBatchStyleRequest
import com.hussain.carmind.domain.dashboard.GlobalStyleScope
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarMindFonts
import com.hussain.carmind.ui.theme.Typography
import kotlin.math.roundToInt

/**
 * `"التنسيق الشامل (تطبيق على الجميع)"` dialog allowing one-tap uniform updates to
 * app-wide Arabic typography, numeric gauge font, uniform size/thickness multipliers,
 * and card/stat styling — with 1-tap Undo snapshot restoration.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalStyleApplyDialog(
    currentAppFontStyle: TitleFontStyle,
    canUndo: Boolean,
    initialScope: GlobalStyleScope = GlobalStyleScope.ENTIRE_APP_AND_GAUGES,
    onDismiss: () -> Unit,
    onApply: (GlobalBatchStyleRequest) -> Unit,
    onUndo: () -> Unit
) {
    var scope by remember { mutableStateOf(initialScope) }

    var applyArabicFont by remember { mutableStateOf(true) }
    var arabicFont by remember(currentAppFontStyle) { mutableStateOf(currentAppFontStyle) }

    var applyNumberFont by remember { mutableStateOf(false) }
    var numberFont by remember { mutableStateOf(NumberFontStyle.BOLD_MODERN) }

    var applyMultipliers by remember { mutableStateOf(false) }
    var tickLabelMult by remember { mutableFloatStateOf(1.0f) }
    var thicknessMult by remember { mutableFloatStateOf(1.0f) }
    var valueSizeMult by remember { mutableFloatStateOf(1.0f) }
    var labelAndStatMult by remember { mutableFloatStateOf(1.0f) }

    var applyCardAndStats by remember { mutableStateOf(false) }
    var cornerRadiusDp by remember { mutableIntStateOf(18) }
    var borderOpacity by remember { mutableFloatStateOf(0.55f) }
    var showMin by remember { mutableStateOf(false) }
    var showAvg by remember { mutableStateOf(false) }
    var showMax by remember { mutableStateOf(false) }
    var useRpmX1000 by remember { mutableStateOf(true) }

    val anythingSelected = applyArabicFont || applyNumberFont || applyMultipliers || applyCardAndStats

    RtlDialogShell(
        titleArabic = "التنسيق الشامل (تطبيق على الجميع)",
        subtitleArabic = "توحيد الخطوط والأحجام والسماكة والبطاقات بضغطة واحدة",
        onDismiss = onDismiss,
        maxWidthDp = 560,
        footer = {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (canUndo) {
                    OutlinedButton(
                        onClick = onUndo,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.7f))
                    ) {
                        Text("تراجع", color = CarColors.Amber, maxLines = 1, softWrap = false)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إغلاق", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            onApply(
                                GlobalBatchStyleRequest(
                                    scope = scope,
                                    applyArabicFont = applyArabicFont,
                                    arabicFontStyle = arabicFont,
                                    applyNumberFont = applyNumberFont,
                                    numberFontStyle = numberFont,
                                    applyMultipliers = applyMultipliers,
                                    tickLabelSizeMultiplier = tickLabelMult,
                                    thicknessMultiplier = thicknessMult,
                                    valueSizeMultiplier = valueSizeMult,
                                    labelAndStatSizeMultiplier = labelAndStatMult,
                                    applyCardAndStats = applyCardAndStats,
                                    cornerRadiusDp = cornerRadiusDp,
                                    borderOpacity = borderOpacity,
                                    showMin = showMin,
                                    showAvg = showAvg,
                                    showMax = showMax,
                                    useRpmX1000Scale = useRpmX1000
                                )
                            )
                        },
                        enabled = anythingSelected,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        )
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تطبيق التنسيق الشامل", maxLines = 1, softWrap = false)
                    }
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
            if (canUndo) {
                Surface(
                    color = CarColors.AmberContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "تتوفر لقطة تراجع عن آخر تنسيق شامل",
                            style = Typography.bodyMedium,
                            color = CarColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onUndo,
                            modifier = Modifier.heightIn(min = 42.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CarColors.Amber)
                        ) {
                            Text("تراجع", color = CarColors.Amber, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // Scope Selector
            Text(
                text = "نطاق التطبيق",
                style = Typography.titleMedium,
                color = CarColors.TextPrimary
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GlobalStyleScope.entries.forEach { item ->
                    val selected = scope == item
                    Surface(
                        onClick = { scope = item },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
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
                                    text = item.titleArabic,
                                    style = Typography.titleMedium,
                                    color = if (selected) CarColors.Cyan else CarColors.TextPrimary
                                )
                                Text(
                                    text = item.subtitleArabic,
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

            HorizontalDivider(color = CarColors.BorderSubtle)

            // 1) App-Wide Arabic Font
            BatchToggleCard(
                title = "1) خط التطبيق والعناوين",
                subtitle = "يُطبّق على القوائم والإعدادات وOBD وعناوين العدادات",
                checked = applyArabicFont,
                onCheckedChange = { applyArabicFont = it }
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 3
                ) {
                    TitleFontStyle.entries.forEach { tf ->
                        val selected = arabicFont == tf
                        Surface(
                            onClick = { arabicFont = tf },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) CarColors.CyanContainer else CarColors.Background,
                            border = BorderStroke(
                                if (selected) 1.4.dp else 1.dp,
                                if (selected) CarColors.Cyan else CarColors.BorderSubtle
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tf.shortTitleArabic,
                                    fontFamily = CarMindFonts.titleFontFamily(tf),
                                    fontSize = 13.sp,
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

            // 2) Global Live Digit Font
            BatchToggleCard(
                title = "2) خط الأرقام للجميع",
                subtitle = "توحيد خط القراءات الحية على كل عدادات النطاق",
                checked = applyNumberFont,
                onCheckedChange = { applyNumberFont = it }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NumberFontStyle.entries.forEach { nf ->
                        val selected = numberFont == nf
                        Surface(
                            onClick = { numberFont = nf },
                            modifier = Modifier.heightIn(min = 58.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) CarColors.CyanContainer else CarColors.Background,
                            border = BorderStroke(
                                if (selected) 1.4.dp else 1.dp,
                                if (selected) CarColors.Cyan else CarColors.BorderSubtle
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "128",
                                    fontFamily = CarMindFonts.numberFontFamily(nf),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) CarColors.Cyan else CarColors.TextPrimary,
                                    maxLines = 1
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
            }

            // 3) Global Size & Thickness Multipliers
            BatchToggleCard(
                title = "3) مضاعفات الأحجام والسماكة",
                subtitle = "مفيد جداً عند النقل بين الجوال وشاشة السيارة",
                checked = applyMultipliers,
                onCheckedChange = { applyMultipliers = it }
            ) {
                SliderWithValueRow(
                    label = "مضاعف أرقام التدريج",
                    valueText = "${(tickLabelMult * 100).roundToInt()}%",
                    value = tickLabelMult,
                    valueRange = 0.70f..1.50f,
                    onValueChange = { tickLabelMult = it }
                )
                SliderWithValueRow(
                    label = "مضاعف سماكة القوس / الشريط",
                    valueText = "${(thicknessMult * 100).roundToInt()}%",
                    value = thicknessMult,
                    valueRange = 0.70f..1.50f,
                    onValueChange = { thicknessMult = it }
                )
                SliderWithValueRow(
                    label = "مضاعف حجم الرقم الرئيسي",
                    valueText = "${(valueSizeMult * 100).roundToInt()}%",
                    value = valueSizeMult,
                    valueRange = 0.70f..1.50f,
                    onValueChange = { valueSizeMult = it }
                )
                SliderWithValueRow(
                    label = "مضاعف العناوين والوحدات والإحصاءات",
                    valueText = "${(labelAndStatMult * 100).roundToInt()}%",
                    value = labelAndStatMult,
                    valueRange = 0.70f..1.50f,
                    onValueChange = { labelAndStatMult = it }
                )
                OutlinedButton(
                    onClick = {
                        tickLabelMult = 1.0f
                        thicknessMult = 1.0f
                        valueSizeMult = 1.0f
                        labelAndStatMult = 1.0f
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("إعادة المضاعفات إلى 100%", style = Typography.labelMedium)
                }
            }

            // 4) Global Card & Stat Styling
            BatchToggleCard(
                title = "4) تنسيق البطاقات والإحصاءات",
                subtitle = "توحيد الزوايا والإطارات ومؤشرات Min/Avg/Max و×1000 لـ RPM",
                checked = applyCardAndStats,
                onCheckedChange = { applyCardAndStats = it }
            ) {
                SliderWithValueRow(
                    label = "انحناء زوايا البطاقات",
                    valueText = "${cornerRadiusDp} dp",
                    value = cornerRadiusDp.toFloat(),
                    valueRange = 0f..32f,
                    onValueChange = { cornerRadiusDp = it.roundToInt().coerceIn(0, 32) }
                )
                SliderWithValueRow(
                    label = "شفافية إطار البطاقة (1dp)",
                    valueText = "${(borderOpacity * 100).roundToInt()}%",
                    value = borderOpacity,
                    valueRange = 0f..1f,
                    onValueChange = { borderOpacity = it.coerceIn(0f, 1f) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple("أدنى Min", showMin) { showMin = !showMin },
                        Triple("متوسط Avg", showAvg) { showAvg = !showAvg },
                        Triple("أقصى Max", showMax) { showMax = !showMax }
                    ).forEach { (label, checked, toggle) ->
                        Surface(
                            onClick = toggle,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 46.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = if (checked) CarColors.CyanContainer else CarColors.Background,
                            border = BorderStroke(1.dp, if (checked) CarColors.Cyan else CarColors.BorderSubtle)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = Typography.labelSmall.copy(
                                        fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (checked) CarColors.Cyan else CarColors.TextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
                SettingSwitchRow(
                    title = "تدريج عداد الدوران ${CarBidi.isolateLtr("×1000")}",
                    subtitle = "يعرض 0..7 مع مؤشر ×1000 على عدادات RPM فقط",
                    checked = useRpmX1000,
                    onCheckedChange = { useRpmX1000 = it }
                )
            }
        }
    }
}

@Composable
private fun BatchToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CarColors.SurfaceElevated,
        border = BorderStroke(
            1.dp,
            if (checked) CarColors.Cyan.copy(alpha = 0.5f) else CarColors.BorderSubtle
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = Typography.titleMedium, color = CarColors.TextPrimary)
                    Text(text = subtitle, style = Typography.bodyMedium, color = CarColors.TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = CarColors.Cyan)
                )
            }
            if (checked) {
                HorizontalDivider(color = CarColors.BorderSubtle)
                content()
            }
        }
    }
}
