package com.hussain.carmind.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hussain.carmind.data.preferences.CarDisplayScale
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.CustomThemeConfig
import com.hussain.carmind.data.preferences.HomeCardsStyle
import com.hussain.carmind.data.preferences.SavedUserTheme
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.ui.screens.dashboard.carSurfaceTexture
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarMindColorPalette
import com.hussain.carmind.ui.theme.CarMindTheme
import com.hussain.carmind.ui.theme.CarScaledTypography
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.CarThemeCategory
import com.hussain.carmind.ui.theme.CarThemePresets
import com.hussain.carmind.ui.theme.CustomThemePaletteSpec
import com.hussain.carmind.ui.theme.LocalCarColorPalette
import com.hussain.carmind.ui.theme.LocalCarDisplayScale
import com.hussain.carmind.ui.theme.LocalCarLiteGraphics
import com.hussain.carmind.ui.theme.Typography
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ThemeStudioTab(val titleArabic: String) {
    WORLD_THEMES("العوالم الكاملة"),
    CUSTOM_EDITOR("اصنع ثيمك"),
    SAVED_AND_SCHEDULE("تخصيص وحفظ")
}

private enum class CustomColorChannel(val titleArabic: String) {
    BACKGROUND("لون الخلفية"),
    CARD("لون البطاقة"),
    ACCENT("التمييز والإبرة"),
    TEXT("لون الأرقام")
}

/**
 * Theme Studio dialog featuring:
 * 1) Live Mini Preview (Speedometer + Coolant card) that reacts immediately before saving.
 * 2) Expanded Full Visual Worlds picker with category filters & live card thumbnails.
 * 3) Custom 4-channel Theme Editor with quick swatches, RGB sliders, HEX input, and Auto-Contrast.
 * 4) Saved Themes ("حفظ هذا الثيم باسم..."), Accent/Needle/Warning/Danger overrides, Auto Day/Night,
 *    Home Card style, Surface Texture, & Display Scale.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioDialog(
    preferences: CarMindPreferences,
    isSportModeActive: Boolean,
    isWideScreen: Boolean,
    onAction: (CarMindAction) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val activeTab = ThemeStudioTab.entries[activeTabIndex.coerceIn(0, ThemeStudioTab.entries.lastIndex)]

    var draftThemeId by rememberSaveable { mutableStateOf(preferences.selectedThemeId) }
    var draftBgHex by rememberSaveable { mutableStateOf(preferences.customThemeConfig.backgroundHex) }
    var draftCardHex by rememberSaveable { mutableStateOf(preferences.customThemeConfig.cardHex) }
    var draftAccentHex by rememberSaveable { mutableStateOf(preferences.customThemeConfig.accentHex) }
    var draftTextHex by rememberSaveable { mutableStateOf(preferences.customThemeConfig.textHex) }
    var draftDisplayScale by rememberSaveable { mutableStateOf(preferences.carDisplayScale) }
    var draftHomeStyle by rememberSaveable { mutableStateOf(preferences.homeCardsStyle) }
    var draftSurfaceTexture by rememberSaveable { mutableStateOf(preferences.surfaceTexture) }
    var draftOverrideAccentHex by rememberSaveable { mutableStateOf(preferences.customAccentOverrideHex) }
    var draftOverrideNeedleHex by rememberSaveable { mutableStateOf(preferences.customNeedleOverrideHex) }
    var draftOverrideWarningHex by rememberSaveable { mutableStateOf(preferences.customWarningOverrideHex) }
    var draftOverrideDangerHex by rememberSaveable { mutableStateOf(preferences.customDangerOverrideHex) }
    var selectedWorldCategory by rememberSaveable { mutableStateOf(CarThemeCategory.ALL) }

    var selectedChannelIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedChannel = CustomColorChannel.entries[selectedChannelIndex.coerceIn(0, CustomColorChannel.entries.lastIndex)]

    var showSaveNameDialog by rememberSaveable { mutableStateOf(false) }
    var saveThemeNameInput by rememberSaveable { mutableStateOf("") }

    var dayNightTargetPickingFor by rememberSaveable { mutableStateOf<String?>(null) } // "day" or "night"

    val draftCustomConfig = remember(draftBgHex, draftCardHex, draftAccentHex, draftTextHex) {
        CustomThemeConfig(
            backgroundHex = CarThemePresets.normalizeHexOrDefault(draftBgHex, CarThemeCatalog.DEFAULT_CUSTOM_BG_HEX),
            cardHex = CarThemePresets.normalizeHexOrDefault(draftCardHex, CarThemeCatalog.DEFAULT_CUSTOM_CARD_HEX),
            accentHex = CarThemePresets.normalizeHexOrDefault(draftAccentHex, CarThemeCatalog.DEFAULT_CUSTOM_ACCENT_HEX),
            textHex = CarThemePresets.normalizeHexOrNull(draftTextHex)
        )
    }

    val previewPalette = remember(
        draftThemeId,
        draftCustomConfig,
        preferences.savedCustomThemes,
        activeTab,
        draftOverrideAccentHex,
        draftOverrideNeedleHex,
        draftOverrideWarningHex,
        draftOverrideDangerHex
    ) {
        val base = if (activeTab == ThemeStudioTab.CUSTOM_EDITOR) {
            CarThemeCatalog.buildCustomPalette(
                backgroundHex = draftCustomConfig.backgroundHex,
                cardHex = draftCustomConfig.cardHex,
                accentHex = draftCustomConfig.accentHex,
                textHex = draftCustomConfig.textHex,
                id = CarThemeCatalog.THEME_CUSTOM,
                nameArabic = "معاينة ثيمك المخصص",
                subtitleArabic = if (draftCustomConfig.textHex == null) {
                    "تباين ذكي تلقائي نشط"
                } else {
                    "لون أرقام يدوي"
                }
            )
        } else {
            CarThemeCatalog.resolveThemeById(
                themeId = draftThemeId,
                customSpec = CustomThemePaletteSpec(
                    id = CarThemeCatalog.THEME_CUSTOM,
                    name = "ثيم مخصص",
                    backgroundHex = draftCustomConfig.backgroundHex,
                    cardHex = draftCustomConfig.cardHex,
                    accentHex = draftCustomConfig.accentHex,
                    textHex = draftCustomConfig.textHex
                ),
                savedSpecs = preferences.savedCustomThemes.map {
                    CustomThemePaletteSpec(
                        id = it.id,
                        name = it.name,
                        backgroundHex = it.config.backgroundHex,
                        cardHex = it.config.cardHex,
                        accentHex = it.config.accentHex,
                        textHex = it.config.textHex
                    )
                }
            )
        }
        CarThemeCatalog.applyColorOverrides(
            base = base,
            accentOverrideHex = draftOverrideAccentHex,
            needleOverrideHex = draftOverrideNeedleHex,
            warningOverrideHex = draftOverrideWarningHex,
            dangerOverrideHex = draftOverrideDangerHex
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .widthIn(max = 760.dp)
                    .fillMaxHeight(0.92f),
                shape = RoundedCornerShape(24.dp),
                color = CarColors.Background,
                border = BorderStroke(1.5.dp, CarColors.Border)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CarColors.Surface)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = CarColors.CyanContainer,
                                border = BorderStroke(1.dp, CarColors.Cyan)
                            ) {
                                Icon(
                                    imageVector = CarMindIcons.Palette,
                                    contentDescription = null,
                                    tint = CarColors.Cyan,
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "استوديو الثيمات والمظهر",
                                    style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = CarColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isSportModeActive -> "وضع السبورت نشط مؤقتاً — سيعود ثيمك فور إيقافه"
                                        preferences.sunlightBoostActive -> "وضع الشمس الحارقة نشط — تطبيق ثيم جديد يوقفه تلقائياً"
                                        preferences.autoDayNightEnabled -> "التبديل التلقائي نهار/ليل مفعّل"
                                        else -> "عايِن التغييرات لحظياً قبل الحفظ والتطبيق"
                                    },
                                    style = Typography.bodyMedium,
                                    color = CarColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Close,
                                contentDescription = "إغلاق",
                                tint = CarColors.TextPrimary
                            )
                        }
                    }

                    HorizontalDivider(color = CarColors.BorderSubtle)

                    // Live Mini Preview (Pinned cleanly at top, reacts in real time before saving)
                    LiveThemeMiniPreview(
                        previewPalette = previewPalette,
                        displayScale = draftDisplayScale,
                        surfaceTexture = draftSurfaceTexture,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )

                    // Mode Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeStudioTab.entries.forEachIndexed { idx, tab ->
                            val selected = idx == activeTabIndex
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeTabIndex = idx },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) CarColors.Cyan else CarColors.SurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) CarColors.Cyan else CarColors.BorderSubtle
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = if (tab == ThemeStudioTab.WORLD_THEMES) {
                                            "العوالم (${CarThemeCatalog.FULL_THEMES.size})"
                                        } else {
                                            tab.titleArabic
                                        },
                                        style = Typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = if (selected) CarColors.OnAccent else CarColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Single unified LazyColumn for the selected Studio tab
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (activeTab) {
                            ThemeStudioTab.WORLD_THEMES -> {
                                item(key = "worlds_intro") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "اختر من ${CarThemeCatalog.FULL_THEMES.size} عالماً لونياً",
                                                style = Typography.titleMedium,
                                                color = CarColors.TextPrimary
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                TextButton(
                                                    onClick = {
                                                        activeTabIndex = ThemeStudioTab.SAVED_AND_SCHEDULE.ordinal
                                                    }
                                                ) {
                                                    Text(
                                                        text = "الإبرة والتنبيهات",
                                                        color = CarColors.TextSecondary,
                                                        style = Typography.labelLarge
                                                    )
                                                }
                                                TextButton(
                                                    onClick = {
                                                        draftBgHex = CarThemeCatalog.colorToHexRgb(previewPalette.background)
                                                        draftCardHex = CarThemeCatalog.colorToHexRgb(previewPalette.cardBackground)
                                                        draftAccentHex = CarThemeCatalog.colorToHexRgb(previewPalette.primaryAccent)
                                                        draftTextHex = null
                                                        activeTabIndex = ThemeStudioTab.CUSTOM_EDITOR.ordinal
                                                    }
                                                ) {
                                                    Text(
                                                        text = "تخصيص ألوانه",
                                                        color = CarColors.Cyan,
                                                        style = Typography.labelLarge
                                                    )
                                                }
                                            }
                                        }

                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            items(CarThemeCategory.entries, key = { it.name }) { category ->
                                                val selected = selectedWorldCategory == category
                                                val count = if (category == CarThemeCategory.ALL) {
                                                    CarThemeCatalog.FULL_THEMES.size
                                                } else {
                                                    CarThemeCatalog.FULL_THEMES.count { it.category == category }
                                                }
                                                Surface(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable { selectedWorldCategory = category },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (selected) CarColors.Cyan else CarColors.SurfaceElevated,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (selected) CarColors.Cyan else CarColors.BorderSubtle
                                                    )
                                                ) {
                                                    Text(
                                                        text = "${category.titleArabic} ($count)",
                                                        style = Typography.labelMedium.copy(
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (selected) CarColors.OnAccent else CarColors.TextPrimary,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                val filteredWorlds = if (selectedWorldCategory == CarThemeCategory.ALL) {
                                    CarThemeCatalog.FULL_THEMES
                                } else {
                                    CarThemeCatalog.FULL_THEMES.filter { it.category == selectedWorldCategory }
                                }
                                val paired = filteredWorlds.chunked(2)
                                items(paired, key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        pair.forEach { world ->
                                            val isSelectedInPreview = draftThemeId == world.id
                                            val isCurrentlyApplied = preferences.selectedThemeId == world.id &&
                                                !preferences.autoDayNightEnabled &&
                                                !preferences.sunlightBoostActive
                                            ThemeWorldPreviewCard(
                                                palette = world,
                                                isSelected = isSelectedInPreview,
                                                isApplied = isCurrentlyApplied,
                                                onClick = { draftThemeId = world.id },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            ThemeStudioTab.CUSTOM_EDITOR -> {
                                item(key = "custom_channels") {
                                    Text(
                                        text = "اضبط الألوان الأربعة وشاهد النتيجة فوق فوراً",
                                        style = Typography.titleMedium,
                                        color = CarColors.TextPrimary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CustomChannelSelectorTile(
                                                title = CustomColorChannel.BACKGROUND.titleArabic,
                                                hex = draftCustomConfig.backgroundHex,
                                                swatch = previewPalette.background,
                                                selected = selectedChannel == CustomColorChannel.BACKGROUND,
                                                onClick = { selectedChannelIndex = CustomColorChannel.BACKGROUND.ordinal },
                                                modifier = Modifier.weight(1f)
                                            )
                                            CustomChannelSelectorTile(
                                                title = CustomColorChannel.CARD.titleArabic,
                                                hex = draftCustomConfig.cardHex,
                                                swatch = previewPalette.cardBackground,
                                                selected = selectedChannel == CustomColorChannel.CARD,
                                                onClick = { selectedChannelIndex = CustomColorChannel.CARD.ordinal },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CustomChannelSelectorTile(
                                                title = CustomColorChannel.ACCENT.titleArabic,
                                                hex = draftCustomConfig.accentHex,
                                                swatch = previewPalette.primaryAccent,
                                                selected = selectedChannel == CustomColorChannel.ACCENT,
                                                onClick = { selectedChannelIndex = CustomColorChannel.ACCENT.ordinal },
                                                modifier = Modifier.weight(1f)
                                            )
                                            CustomChannelSelectorTile(
                                                title = CustomColorChannel.TEXT.titleArabic,
                                                hex = draftCustomConfig.textHex ?: "تلقائي ذكي",
                                                swatch = previewPalette.textPrimary,
                                                selected = selectedChannel == CustomColorChannel.TEXT,
                                                onClick = { selectedChannelIndex = CustomColorChannel.TEXT.ordinal },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                item(key = "channel_editor") {
                                    val activeHex = when (selectedChannel) {
                                        CustomColorChannel.BACKGROUND -> draftCustomConfig.backgroundHex
                                        CustomColorChannel.CARD -> draftCustomConfig.cardHex
                                        CustomColorChannel.ACCENT -> draftCustomConfig.accentHex
                                        CustomColorChannel.TEXT -> draftCustomConfig.textHex
                                            ?: CarThemeCatalog.colorToHexRgb(previewPalette.textPrimary)
                                    }
                                    val swatches = when (selectedChannel) {
                                        CustomColorChannel.BACKGROUND -> CarThemeCatalog.CUSTOM_QUICK_BG_SWATCHES
                                        CustomColorChannel.CARD -> CarThemeCatalog.CUSTOM_QUICK_CARD_SWATCHES
                                        CustomColorChannel.ACCENT -> CarThemeCatalog.CUSTOM_QUICK_ACCENT_SWATCHES
                                        CustomColorChannel.TEXT -> CarThemeCatalog.CUSTOM_QUICK_TEXT_SWATCHES
                                    }

                                    CustomColorChannelEditor(
                                        channel = selectedChannel,
                                        currentHex = activeHex,
                                        isTextAutoMode = draftCustomConfig.textHex == null,
                                        autoResolvedTextColor = CarThemeCatalog.computeAutoTextColor(previewPalette.cardBackground),
                                        cardColorForContrast = previewPalette.cardBackground,
                                        quickSwatches = swatches,
                                        onToggleTextAuto = { useAuto ->
                                            draftTextHex = if (useAuto) {
                                                null
                                            } else {
                                                CarThemeCatalog.colorToHexRgb(
                                                    CarThemeCatalog.computeAutoTextColor(previewPalette.cardBackground)
                                                )
                                            }
                                        },
                                        onHexChanged = { updatedHex ->
                                            when (selectedChannel) {
                                                CustomColorChannel.BACKGROUND -> draftBgHex = updatedHex
                                                CustomColorChannel.CARD -> draftCardHex = updatedHex
                                                CustomColorChannel.ACCENT -> draftAccentHex = updatedHex
                                                CustomColorChannel.TEXT -> draftTextHex = updatedHex
                                            }
                                            draftThemeId = CarThemeCatalog.THEME_CUSTOM
                                        }
                                    )
                                }

                                item(key = "custom_save_actions") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                saveThemeNameInput = ""
                                                showSaveNameDialog = true
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp),
                                            border = BorderStroke(1.2.dp, CarColors.Cyan),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = CarColors.Cyan
                                            )
                                        ) {
                                            Icon(
                                                imageVector = CarMindIcons.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "حفظ هذا الثيم باسم...",
                                                style = Typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                onAction(
                                                    CarMindAction.ApplyCustomThemeConfig(
                                                        config = draftCustomConfig,
                                                        activate = true
                                                    )
                                                )
                                                draftThemeId = CarThemeCatalog.THEME_CUSTOM
                                                onDismiss()
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = CarColors.Cyan,
                                                contentColor = CarColors.OnAccent
                                            )
                                        ) {
                                            Text(
                                                text = "تطبيق الثيم المخصص",
                                                style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            ThemeStudioTab.SAVED_AND_SCHEDULE -> {
                                // Saved Themes ("ثيماتي المحفوظة")
                                item(key = "saved_themes_header") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "ثيماتي المحفوظة (${preferences.savedCustomThemes.size})",
                                            style = Typography.titleMedium,
                                            color = CarColors.TextPrimary
                                        )
                                        TextButton(
                                            onClick = {
                                                saveThemeNameInput = ""
                                                showSaveNameDialog = true
                                            }
                                        ) {
                                            Icon(
                                                imageVector = CarMindIcons.Add,
                                                contentDescription = null,
                                                tint = CarColors.Cyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("حفظ الحالي", color = CarColors.Cyan)
                                        }
                                    }
                                }

                                if (preferences.savedCustomThemes.isEmpty()) {
                                    item(key = "no_saved_themes") {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = CarColors.Surface,
                                            border = BorderStroke(1.dp, CarColors.BorderSubtle),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "لا توجد ثيمات مخصصة محفوظة بعد. صمّم ألوانك في تبويب «اصنع ثيمك» ثم اضغط «حفظ هذا الثيم باسم...» (مثل: ثيم الظهر، ثيم المازدا).",
                                                style = Typography.bodyMedium,
                                                color = CarColors.TextSecondary,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                    }
                                } else {
                                    items(
                                        items = preferences.savedCustomThemes,
                                        key = { "saved_${it.id}" }
                                    ) { saved ->
                                        SavedThemeRowCard(
                                            saved = saved,
                                            isActive = preferences.selectedThemeId == "${CarThemeCatalog.SAVED_THEME_PREFIX}${saved.id}",
                                            onApply = {
                                                val fullId = "${CarThemeCatalog.SAVED_THEME_PREFIX}${saved.id}"
                                                draftThemeId = fullId
                                                draftBgHex = saved.config.backgroundHex
                                                draftCardHex = saved.config.cardHex
                                                draftAccentHex = saved.config.accentHex
                                                draftTextHex = saved.config.textHex
                                                onAction(CarMindAction.SelectFullTheme(fullId))
                                            },
                                            onDelete = {
                                                onAction(CarMindAction.DeleteSavedCustomTheme(saved.id))
                                            }
                                        )
                                    }
                                }

                                // Auto Day/Night Switcher
                                item(key = "auto_day_night") {
                                    AutoDayNightCard(
                                        enabled = preferences.autoDayNightEnabled,
                                        dayThemeId = preferences.autoDayThemeId,
                                        nightThemeId = preferences.autoNightThemeId,
                                        savedThemes = preferences.savedCustomThemes,
                                        customConfig = draftCustomConfig,
                                        onToggleEnabled = { enabled ->
                                            onAction(
                                                CarMindAction.UpdateAutoDayNight(
                                                    enabled = enabled,
                                                    dayThemeId = preferences.autoDayThemeId,
                                                    nightThemeId = preferences.autoNightThemeId
                                                )
                                            )
                                        },
                                        onPickDayTheme = { dayNightTargetPickingFor = "day" },
                                        onPickNightTheme = { dayNightTargetPickingFor = "night" }
                                    )
                                }

                                // Home Cards Style & Display Scale
                                item(key = "home_style_and_scale") {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = CarColors.Surface,
                                            border = BorderStroke(1.dp, CarColors.BorderSubtle),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "ستايل بطاقات الصفحة الرئيسية",
                                                    style = Typography.titleMedium,
                                                    color = CarColors.TextPrimary
                                                )
                                                HomeCardsStyle.entries.forEach { style ->
                                                    val selected = draftHomeStyle == style
                                                    Surface(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .clickable {
                                                                draftHomeStyle = style
                                                                onAction(CarMindAction.UpdateHomeCardsStyle(style))
                                                            },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                                                        border = BorderStroke(
                                                            1.2.dp,
                                                            if (selected) CarColors.Cyan else CarColors.BorderSubtle
                                                        )
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = style.titleArabic,
                                                                    style = Typography.labelLarge,
                                                                    color = CarColors.TextPrimary
                                                                )
                                                                Text(
                                                                    text = style.subtitleArabic,
                                                                    style = Typography.bodyMedium,
                                                                    color = CarColors.TextSecondary
                                                                )
                                                            }
                                                            if (selected) {
                                                                Icon(
                                                                    imageVector = CarMindIcons.CheckCircle,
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

                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = CarColors.Surface,
                                            border = BorderStroke(1.dp, CarColors.BorderSubtle),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "خامة سطح البطاقات والعدادات",
                                                    style = Typography.titleMedium,
                                                    color = CarColors.TextPrimary
                                                )
                                                SurfaceTexture.entries.forEach { tex ->
                                                    val selected = draftSurfaceTexture == tex
                                                    Surface(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .clickable {
                                                                draftSurfaceTexture = tex
                                                                onAction(CarMindAction.UpdateSurfaceTexture(tex))
                                                            },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                                                        border = BorderStroke(
                                                            1.2.dp,
                                                            if (selected) CarColors.Cyan else CarColors.BorderSubtle
                                                        )
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = tex.titleArabic,
                                                                    style = Typography.labelLarge,
                                                                    color = CarColors.TextPrimary
                                                                )
                                                                Text(
                                                                    text = tex.subtitleArabic,
                                                                    style = Typography.bodyMedium,
                                                                    color = CarColors.TextSecondary
                                                                )
                                                            }
                                                            if (selected) {
                                                                Icon(
                                                                    imageVector = CarMindIcons.CheckCircle,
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

                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = CarColors.Surface,
                                            border = BorderStroke(1.dp, CarColors.BorderSubtle),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "تخصيص التمييز والإبرة والتنبيهات",
                                                            style = Typography.titleMedium,
                                                            color = CarColors.TextPrimary
                                                        )
                                                        Text(
                                                            text = "يعمل فوق أي ثيم (مع استثناء وضع السبورت والشمس الحارقة)",
                                                            style = Typography.labelSmall,
                                                            color = CarColors.TextSecondary
                                                        )
                                                    }
                                                    val hasOverrides = draftOverrideAccentHex != null ||
                                                        draftOverrideNeedleHex != null ||
                                                        draftOverrideWarningHex != null ||
                                                        draftOverrideDangerHex != null
                                                    if (hasOverrides) {
                                                        TextButton(
                                                            onClick = {
                                                                draftOverrideAccentHex = null
                                                                draftOverrideNeedleHex = null
                                                                draftOverrideWarningHex = null
                                                                draftOverrideDangerHex = null
                                                                onAction(CarMindAction.ResetThemeColorOverrides)
                                                            }
                                                        ) {
                                                            Text(
                                                                text = "استعادة الافتراضي",
                                                                color = CarColors.Crimson,
                                                                style = Typography.labelMedium
                                                            )
                                                        }
                                                    }
                                                }

                                                ThemeOverrideSwatchRow(
                                                    label = "لون التمييز الأساسي (Accent)",
                                                    selectedHex = draftOverrideAccentHex,
                                                    swatches = CarThemeCatalog.CUSTOM_QUICK_ACCENT_SWATCHES,
                                                    onSelectHex = { hex ->
                                                        draftOverrideAccentHex = hex
                                                        onAction(
                                                            CarMindAction.UpdateThemeColorOverrides(
                                                                accentHex = hex,
                                                                needleHex = draftOverrideNeedleHex,
                                                                warningHex = draftOverrideWarningHex,
                                                                dangerHex = draftOverrideDangerHex
                                                            )
                                                        )
                                                    }
                                                )
                                                ThemeOverrideSwatchRow(
                                                    label = "لون إبرة العدادات (Needle)",
                                                    selectedHex = draftOverrideNeedleHex,
                                                    swatches = listOf(
                                                        "#FF2E4C", "#FF6B00", "#FACC15", "#00E5FF",
                                                        "#38BDF8", "#10B981", "#FFFFFF", "#EC4899"
                                                    ),
                                                    onSelectHex = { hex ->
                                                        draftOverrideNeedleHex = hex
                                                        onAction(
                                                            CarMindAction.UpdateThemeColorOverrides(
                                                                accentHex = draftOverrideAccentHex,
                                                                needleHex = hex,
                                                                warningHex = draftOverrideWarningHex,
                                                                dangerHex = draftOverrideDangerHex
                                                            )
                                                        )
                                                    }
                                                )
                                                ThemeOverrideSwatchRow(
                                                    label = "لون التحذير (Warning)",
                                                    selectedHex = draftOverrideWarningHex,
                                                    swatches = listOf(
                                                        "#FBBF24", "#F59E0B", "#FF9800", "#FACC15",
                                                        "#FB923C", "#EAB308"
                                                    ),
                                                    onSelectHex = { hex ->
                                                        draftOverrideWarningHex = hex
                                                        onAction(
                                                            CarMindAction.UpdateThemeColorOverrides(
                                                                accentHex = draftOverrideAccentHex,
                                                                needleHex = draftOverrideNeedleHex,
                                                                warningHex = hex,
                                                                dangerHex = draftOverrideDangerHex
                                                            )
                                                        )
                                                    }
                                                )
                                                ThemeOverrideSwatchRow(
                                                    label = "لون الخطر (Danger)",
                                                    selectedHex = draftOverrideDangerHex,
                                                    swatches = listOf(
                                                        "#FF3B5C", "#EF4444", "#DC2626", "#FF1744",
                                                        "#E11D48", "#FF5722"
                                                    ),
                                                    onSelectHex = { hex ->
                                                        draftOverrideDangerHex = hex
                                                        onAction(
                                                            CarMindAction.UpdateThemeColorOverrides(
                                                                accentHex = draftOverrideAccentHex,
                                                                needleHex = draftOverrideNeedleHex,
                                                                warningHex = draftOverrideWarningHex,
                                                                dangerHex = hex
                                                            )
                                                        )
                                                    }
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = CarColors.Surface,
                                            border = BorderStroke(1.dp, CarColors.BorderSubtle),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "مقياس خط شاشة السيارة",
                                                        style = Typography.titleMedium,
                                                        color = CarColors.TextPrimary
                                                    )
                                                    if (isWideScreen && draftDisplayScale == CarDisplayScale.NORMAL) {
                                                        Surface(
                                                            shape = RoundedCornerShape(8.dp),
                                                            color = CarColors.CyanContainer,
                                                            border = BorderStroke(1.dp, CarColors.Cyan)
                                                        ) {
                                                            Text(
                                                                text = "مقترح للشاشة: 1.18x",
                                                                style = Typography.labelSmall,
                                                                color = CarColors.TextPrimary,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                FlowRow(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    CarDisplayScale.entries.forEach { scale ->
                                                        val selected = draftDisplayScale == scale
                                                        Surface(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .clickable {
                                                                    draftDisplayScale = scale
                                                                    onAction(CarMindAction.UpdateCarDisplayScale(scale))
                                                                },
                                                            shape = RoundedCornerShape(12.dp),
                                                            color = if (selected) CarColors.Cyan else CarColors.SurfaceElevated,
                                                            border = BorderStroke(
                                                                1.dp,
                                                                if (selected) CarColors.Cyan else CarColors.BorderSubtle
                                                            )
                                                        ) {
                                                            Text(
                                                                text = scale.titleArabic,
                                                                style = Typography.labelLarge,
                                                                color = if (selected) CarColors.OnAccent else CarColors.TextPrimary,
                                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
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

                    // Bottom Action Bar
                    HorizontalDivider(color = CarColors.BorderSubtle)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CarColors.Surface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                onAction(CarMindAction.ToggleSunlightBoost)
                            },
                            modifier = Modifier.height(50.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (preferences.sunlightBoostActive) CarColors.Amber else CarColors.Border
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (preferences.sunlightBoostActive) CarColors.AmberContainer else Color.Transparent,
                                contentColor = CarColors.TextPrimary
                            )
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Sun,
                                contentDescription = null,
                                tint = if (preferences.sunlightBoostActive) CarColors.Amber else CarColors.Cyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (preferences.sunlightBoostActive) "إيقاف الشمس" else "شمس حارقة",
                                style = Typography.labelLarge,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                onAction(
                                    CarMindAction.UpdateThemeColorOverrides(
                                        accentHex = draftOverrideAccentHex,
                                        needleHex = draftOverrideNeedleHex,
                                        warningHex = draftOverrideWarningHex,
                                        dangerHex = draftOverrideDangerHex
                                    )
                                )
                                if (activeTab == ThemeStudioTab.CUSTOM_EDITOR) {
                                    onAction(
                                        CarMindAction.ApplyCustomThemeConfig(
                                            config = draftCustomConfig,
                                            activate = true
                                        )
                                    )
                                } else {
                                    onAction(CarMindAction.SelectFullTheme(draftThemeId))
                                }
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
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
                            Text(
                                text = "تطبيق «${previewPalette.nameArabic}»",
                                style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    // "Save this theme as..." name prompt dialog
    if (showSaveNameDialog) {
        AlertDialog(
            onDismissRequest = { showSaveNameDialog = false },
            containerColor = CarColors.SurfaceElevated,
            titleContentColor = CarColors.TextPrimary,
            textContentColor = CarColors.TextSecondary,
            title = {
                Text(
                    text = "حفظ الثيم باسم",
                    style = Typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "أدخل اسماً مميزاً لحفظ هذه الألوان في قائمتك المفضلة (مثل: ثيم الظهر، ثيم المازدا):",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                    OutlinedTextField(
                        value = saveThemeNameInput,
                        onValueChange = { saveThemeNameInput = it.take(32) },
                        singleLine = true,
                        placeholder = { Text("مثال: ثيم الظهر") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = CarColors.TextPrimary,
                            unfocusedTextColor = CarColors.TextPrimary,
                            focusedBorderColor = CarColors.Cyan,
                            unfocusedBorderColor = CarColors.Border,
                            cursorColor = CarColors.Cyan
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = saveThemeNameInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onAction(CarMindAction.SaveCustomTheme(trimmed, draftCustomConfig))
                            showSaveNameDialog = false
                            activeTabIndex = ThemeStudioTab.SAVED_AND_SCHEDULE.ordinal
                        }
                    },
                    enabled = saveThemeNameInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("حفظ وتفعيل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveNameDialog = false }) {
                    Text("إلغاء", color = CarColors.TextSecondary)
                }
            }
        )
    }

    // Day/Night theme picker dialog
    val pickingTarget = dayNightTargetPickingFor
    if (pickingTarget != null) {
        val currentSelection = if (pickingTarget == "day") {
            preferences.autoDayThemeId
        } else {
            preferences.autoNightThemeId
        }
        val title = if (pickingTarget == "day") {
            "اختر ثيم النهار (6 صباحاً – 6 مساءً)"
        } else {
            "اختر ثيم الليل (6 مساءً – 6 صباحاً)"
        }
        DayNightThemePickerDialog(
            title = title,
            selectedThemeId = currentSelection,
            savedThemes = preferences.savedCustomThemes,
            customConfig = draftCustomConfig,
            onSelect = { chosenId ->
                val newDay = if (pickingTarget == "day") chosenId else preferences.autoDayThemeId
                val newNight = if (pickingTarget == "night") chosenId else preferences.autoNightThemeId
                onAction(
                    CarMindAction.UpdateAutoDayNight(
                        enabled = true,
                        dayThemeId = newDay,
                        nightThemeId = newNight
                    )
                )
                dayNightTargetPickingFor = null
            },
            onDismiss = { dayNightTargetPickingFor = null }
        )
    }
}

/**
 * Isolated Live Mini Preview showing two live automotive cards (Speed Gauge + Coolant card)
 * rendered inside a local [CarMindTheme] without altering global app colors until applied.
 */
@Composable
private fun LiveThemeMiniPreview(
    previewPalette: CarMindColorPalette,
    displayScale: CarDisplayScale,
    surfaceTexture: SurfaceTexture = SurfaceTexture.CLEAN_MATTE,
    modifier: Modifier = Modifier
) {
    CarMindTheme(
        palette = previewPalette,
        displayScale = displayScale.scaleFactor,
        liteGraphicsMode = LocalCarLiteGraphics.current,
        surfaceTexture = surfaceTexture,
        updateGlobalColors = false
    ) {
        val palette = LocalCarColorPalette.current
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .carSurfaceTexture(
                    texture = surfaceTexture,
                    cardBgStart = palette.background,
                    cardBgEnd = palette.cardGradientEnd,
                    accentColor = palette.primaryAccent,
                    liteGraphicsMode = LocalCarLiteGraphics.current,
                    isSunlightBoost = palette.isSunlightBoost
                ),
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, palette.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "معاينة حية: ${palette.nameArabic}",
                        style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.primaryContainer,
                        border = BorderStroke(1.dp, palette.primaryAccent)
                    ) {
                        Text(
                            text = if (palette.isLight) "نهاري واضح" else "داكن عالي التباين",
                            style = Typography.labelSmall,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Card 1: Mini Speed Gauge
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(palette.cardBackground, palette.cardGradientEnd)
                                )
                            )
                            .border(1.2.dp, palette.cardBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "السرعة",
                                    style = CarScaledTypography.sensorLabel(),
                                    color = palette.textSecondary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "94",
                                    style = CarScaledTypography.numericLarge(),
                                    color = palette.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = CarBidi.isolateLtr("km/h"),
                                    style = Typography.labelSmall,
                                    color = palette.primaryAccent,
                                    maxLines = 1
                                )
                            }

                            MiniPreviewGaugeArc(
                                fraction = 0.56f,
                                trackColor = palette.gaugeTrack,
                                accentColor = palette.primaryAccent,
                                needleColor = palette.needleColor,
                                centerDotColor = palette.textPrimary,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                    }

                    // Card 2: Mini Coolant Temp
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(palette.cardBackground, palette.cardGradientEnd)
                                )
                            )
                            .border(1.2.dp, palette.cardBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "حرارة المحرك",
                                    style = CarScaledTypography.sensorLabel(),
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = palette.successContainer,
                                    border = BorderStroke(1.dp, palette.successColor)
                                ) {
                                    Text(
                                        text = "طبيعي",
                                        style = Typography.labelSmall,
                                        color = palette.textPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "90",
                                    style = CarScaledTypography.numericLarge(),
                                    color = palette.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = CarBidi.isolateLtr("°C"),
                                    style = Typography.labelLarge,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.gaugeTrack)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.62f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(palette.successColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPreviewGaugeArc(
    fraction: Float,
    trackColor: Color,
    accentColor: Color,
    needleColor: Color,
    centerDotColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.13f
        val inset = strokeWidth / 2f + 2f
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)
        val startAngle = 140f
        val sweepMax = 260f

        drawArc(
            color = trackColor,
            startAngle = startAngle,
            sweepAngle = sweepMax,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        drawArc(
            color = accentColor,
            startAngle = startAngle,
            sweepAngle = sweepMax * fraction.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        val angleRad = ((startAngle + sweepMax * fraction.coerceIn(0f, 1f)) * PI / 180.0)
        val radius = arcSize.minDimension * 0.42f
        val center = Offset(size.width / 2f, size.height / 2f)
        val tip = Offset(
            x = center.x + (radius * cos(angleRad)).toFloat(),
            y = center.y + (radius * sin(angleRad)).toFloat()
        )
        drawLine(
            color = needleColor,
            start = center,
            end = tip,
            strokeWidth = (strokeWidth * 0.65f).coerceAtLeast(3f),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = centerDotColor,
            radius = (strokeWidth * 0.5f).coerceAtLeast(3f),
            center = center
        )
    }
}

@Composable
private fun ThemeWorldPreviewCard(
    palette: CarMindColorPalette,
    isSelected: Boolean,
    isApplied: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = palette.background,
        border = BorderStroke(
            width = if (isSelected) 2.5.dp else 1.2.dp,
            color = if (isSelected) palette.primaryAccent else palette.cardBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Inner simulated gauge card in that theme's exact palette
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(palette.cardBackground, palette.cardGradientEnd)
                        )
                    )
                    .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "2,450",
                            style = Typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = CarBidi.isolateLtr("RPM"),
                            style = Typography.labelSmall,
                            color = palette.primaryAccent
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(palette.primaryAccent)
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(palette.needleColor)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = palette.nameArabic,
                        style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = CarThemeCatalog.computeAutoTextColor(palette.background),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = palette.subtitleArabic,
                        style = Typography.labelSmall,
                        color = CarThemeCatalog.blendColors(
                            palette.background,
                            CarThemeCatalog.computeAutoTextColor(palette.background),
                            0.78f
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isApplied) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.primaryAccent
                    ) {
                        Text(
                            text = "نشط",
                            style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.onAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (isSelected) {
                    Icon(
                        imageVector = CarMindIcons.CheckCircle,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomChannelSelectorTile(
    title: String,
    hex: String,
    swatch: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) CarColors.CyanContainer else CarColors.Surface,
        border = BorderStroke(
            if (selected) 1.8.dp else 1.dp,
            if (selected) CarColors.Cyan else CarColors.BorderSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.5.dp, CarColors.Border, CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = Typography.labelLarge,
                    color = CarColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (hex.startsWith("#")) CarBidi.isolateLtr(hex) else hex,
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomColorChannelEditor(
    channel: CustomColorChannel,
    currentHex: String,
    isTextAutoMode: Boolean,
    autoResolvedTextColor: Color,
    cardColorForContrast: Color,
    quickSwatches: List<String>,
    onToggleTextAuto: (Boolean) -> Unit,
    onHexChanged: (String) -> Unit
) {
    var hexInput by remember(channel, currentHex) { mutableStateOf(currentHex) }
    val parsedColor = remember(currentHex) {
        CarThemePresets.parseColorOrDefault(currentHex, Color(0xFF38BDF8))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, CarColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تعديل ${channel.titleArabic}",
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary
                )
                val contrast = CarThemeCatalog.contrastRatio(parsedColor, cardColorForContrast)
                if (channel == CustomColorChannel.TEXT || channel == CustomColorChannel.ACCENT) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (contrast >= 4.5f) CarColors.EmeraldContainer else CarColors.AmberContainer,
                        border = BorderStroke(
                            1.dp,
                            if (contrast >= 4.5f) CarColors.Emerald else CarColors.Amber
                        )
                    ) {
                        Text(
                            text = if (contrast >= 4.5f) "تباين ممتاز" else "تباين متوسط",
                            style = Typography.labelSmall,
                            color = CarColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (channel == CustomColorChannel.TEXT) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (isTextAutoMode) CarColors.Cyan else CarColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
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
                                text = "تباين ذكي تلقائي (Auto-Contrast)",
                                style = Typography.labelLarge,
                                color = CarColors.TextPrimary
                            )
                            val resolvedHex = CarThemeCatalog.colorToHexRgb(autoResolvedTextColor)
                            Text(
                                text = "يضبط الأرقام تلقائياً (${CarBidi.isolateLtr(resolvedHex)}) حسب سطوع البطاقة",
                                style = Typography.bodyMedium,
                                color = CarColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = isTextAutoMode,
                            onCheckedChange = onToggleTextAuto,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CarColors.OnAccent,
                                checkedTrackColor = CarColors.Cyan
                            )
                        )
                    }
                }
            }

            if (channel != CustomColorChannel.TEXT || !isTextAutoMode) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    quickSwatches.forEach { hex ->
                        val swatchColor = remember(hex) { CarThemePresets.parseColorOrDefault(hex) }
                        val selected = hex.equals(currentHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (selected) 3.dp else 1.2.dp,
                                    color = if (selected) CarColors.Cyan else CarColors.Border,
                                    shape = CircleShape
                                )
                                .clickable {
                                    hexInput = hex
                                    onHexChanged(hex)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = CarMindIcons.Check,
                                    contentDescription = null,
                                    tint = CarThemeCatalog.computeOnColor(swatchColor),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Fine RGB Sliders
                RgbChannelSliders(
                    color = parsedColor,
                    onColorChanged = { updated ->
                        val newHex = CarThemeCatalog.colorToHexRgb(updated)
                        hexInput = newHex
                        onHexChanged(newHex)
                    }
                )

                // Direct HEX input
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val filtered = raw.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }
                            .take(7)
                        hexInput = filtered
                        CarThemePresets.normalizeHexOrNull(filtered)?.let(onHexChanged)
                    },
                    label = { Text("كود اللون HEX") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CarColors.TextPrimary,
                        unfocusedTextColor = CarColors.TextPrimary,
                        focusedBorderColor = CarColors.Cyan,
                        unfocusedBorderColor = CarColors.Border,
                        focusedLabelColor = CarColors.Cyan,
                        unfocusedLabelColor = CarColors.TextSecondary,
                        cursorColor = CarColors.Cyan
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun RgbChannelSliders(
    color: Color,
    onColorChanged: (Color) -> Unit
) {
    val r = (color.red * 255f).roundToInt().coerceIn(0, 255)
    val g = (color.green * 255f).roundToInt().coerceIn(0, 255)
    val b = (color.blue * 255f).roundToInt().coerceIn(0, 255)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        RgbSliderRow(
            label = "أحمر R",
            value = r,
            trackTint = Color(0xFFEF4444),
            onValueChange = { newR ->
                onColorChanged(Color(red = newR / 255f, green = color.green, blue = color.blue))
            }
        )
        RgbSliderRow(
            label = "أخضر G",
            value = g,
            trackTint = Color(0xFF10B981),
            onValueChange = { newG ->
                onColorChanged(Color(red = color.red, green = newG / 255f, blue = color.blue))
            }
        )
        RgbSliderRow(
            label = "أزرق B",
            value = b,
            trackTint = Color(0xFF3B82F6),
            onValueChange = { newB ->
                onColorChanged(Color(red = color.red, green = color.green, blue = newB / 255f))
            }
        )
    }
}

@Composable
private fun RgbSliderRow(
    label: String,
    value: Int,
    trackTint: Color,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = Typography.labelMedium,
            color = CarColors.TextSecondary,
            modifier = Modifier.width(56.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = trackTint,
                activeTrackColor = trackTint,
                inactiveTrackColor = CarColors.BorderSubtle
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = CarBidi.isolateLtr(value.toString()),
            style = CarScaledTypography.numericSmall(),
            color = CarColors.TextPrimary,
            modifier = Modifier.width(34.dp)
        )
    }
}

@Composable
private fun SavedThemeRowCard(
    saved: SavedUserTheme,
    isActive: Boolean,
    onApply: () -> Unit,
    onDelete: () -> Unit
) {
    val bg = remember(saved.config.backgroundHex) { CarThemePresets.parseColorOrDefault(saved.config.backgroundHex) }
    val card = remember(saved.config.cardHex) { CarThemePresets.parseColorOrDefault(saved.config.cardHex) }
    val accent = remember(saved.config.accentHex) { CarThemePresets.parseColorOrDefault(saved.config.accentHex) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) CarColors.CyanContainer else CarColors.Surface,
        border = BorderStroke(1.2.dp, if (isActive) CarColors.Cyan else CarColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .border(1.dp, CarColors.Border, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(card)
                            .border(1.dp, CarColors.Border, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(accent)
                            .border(1.dp, CarColors.Border, CircleShape)
                    )
                }
                Column {
                    Text(
                        text = saved.name,
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isActive) "نشط حالياً" else CarBidi.isolateLtr(saved.config.accentHex),
                        style = Typography.labelSmall,
                        color = if (isActive) CarColors.Cyan else CarColors.TextSecondary
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isActive) CarColors.SurfaceElevated else CarColors.Cyan,
                        contentColor = if (isActive) CarColors.TextPrimary else CarColors.OnAccent
                    )
                ) {
                    Text(if (isActive) "مُطبّق" else "تطبيق")
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.Delete,
                        contentDescription = "حذف الثيم",
                        tint = CarColors.Crimson
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoDayNightCard(
    enabled: Boolean,
    dayThemeId: String,
    nightThemeId: String,
    savedThemes: List<SavedUserTheme>,
    customConfig: CustomThemeConfig,
    onToggleEnabled: (Boolean) -> Unit,
    onPickDayTheme: () -> Unit,
    onPickNightTheme: () -> Unit
) {
    val customSpec = remember(customConfig) {
        CustomThemePaletteSpec(
            id = CarThemeCatalog.THEME_CUSTOM,
            name = "ثيم مخصص",
            backgroundHex = customConfig.backgroundHex,
            cardHex = customConfig.cardHex,
            accentHex = customConfig.accentHex,
            textHex = customConfig.textHex
        )
    }
    val savedSpecs = remember(savedThemes) {
        savedThemes.map {
            CustomThemePaletteSpec(
                id = it.id,
                name = it.name,
                backgroundHex = it.config.backgroundHex,
                cardHex = it.config.cardHex,
                accentHex = it.config.accentHex,
                textHex = it.config.textHex
            )
        }
    }
    val dayPalette = remember(dayThemeId, customSpec, savedSpecs) {
        CarThemeCatalog.resolveThemeById(dayThemeId, customSpec, savedSpecs)
    }
    val nightPalette = remember(nightThemeId, customSpec, savedSpecs) {
        CarThemeCatalog.resolveThemeById(nightThemeId, customSpec, savedSpecs)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, if (enabled) CarColors.Cyan else CarColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "التبديل التلقائي نهار / ليل",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "النهار (6 صباحاً – 6 مساءً) • الليل (6 مساءً – 6 صباحاً)",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnAccent,
                        checkedTrackColor = CarColors.Cyan
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onPickDayTheme),
                    shape = RoundedCornerShape(12.dp),
                    color = CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, CarColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Sun,
                            contentDescription = null,
                            tint = CarColors.Amber,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ثيم النهار",
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary
                            )
                            Text(
                                text = dayPalette.nameArabic,
                                style = Typography.labelLarge,
                                color = CarColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onPickNightTheme),
                    shape = RoundedCornerShape(12.dp),
                    color = CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, CarColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Moon,
                            contentDescription = null,
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ثيم الليل",
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary
                            )
                            Text(
                                text = nightPalette.nameArabic,
                                style = Typography.labelLarge,
                                color = CarColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayNightThemePickerDialog(
    title: String,
    selectedThemeId: String,
    savedThemes: List<SavedUserTheme>,
    customConfig: CustomThemeConfig,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = remember(savedThemes, customConfig) {
        buildList {
            CarThemeCatalog.FULL_THEMES.forEach { add(it.id to it) }
            add(
                CarThemeCatalog.THEME_CUSTOM to CarThemeCatalog.buildCustomPalette(
                    backgroundHex = customConfig.backgroundHex,
                    cardHex = customConfig.cardHex,
                    accentHex = customConfig.accentHex,
                    textHex = customConfig.textHex,
                    id = CarThemeCatalog.THEME_CUSTOM,
                    nameArabic = "الثيم المخصص الحالي"
                )
            )
            savedThemes.forEach { saved ->
                val fullId = "${CarThemeCatalog.SAVED_THEME_PREFIX}${saved.id}"
                add(
                    fullId to CarThemeCatalog.buildCustomPalette(
                        backgroundHex = saved.config.backgroundHex,
                        cardHex = saved.config.cardHex,
                        accentHex = saved.config.accentHex,
                        textHex = saved.config.textHex,
                        id = fullId,
                        nameArabic = saved.name
                    )
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarColors.SurfaceElevated,
        titleContentColor = CarColors.TextPrimary,
        textContentColor = CarColors.TextSecondary,
        title = {
            Text(text = title, style = Typography.titleMedium)
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(options, key = { it.first }) { (id, palette) ->
                    val selected = id == selectedThemeId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CarColors.CyanContainer else CarColors.Surface,
                        border = BorderStroke(
                            1.2.dp,
                            if (selected) CarColors.Cyan else CarColors.BorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(palette.cardBackground)
                                        .border(2.dp, palette.primaryAccent, CircleShape)
                                )
                                Column {
                                    Text(
                                        text = palette.nameArabic,
                                        style = Typography.labelLarge,
                                        color = CarColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = palette.subtitleArabic,
                                        style = Typography.labelSmall,
                                        color = CarColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (selected) {
                                Icon(
                                    imageVector = CarMindIcons.CheckCircle,
                                    contentDescription = null,
                                    tint = CarColors.Cyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = CarColors.Cyan)
            }
        }
    )
}

@Composable
private fun ThemeOverrideSwatchRow(
    label: String,
    selectedHex: String?,
    swatches: List<String>,
    onSelectHex: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = CarColors.TextPrimary
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            item(key = "auto_default") {
                val isAuto = selectedHex == null
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectHex(null) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isAuto) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        1.2.dp,
                        if (isAuto) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Text(
                        text = "تلقائي من الثيم",
                        style = Typography.labelSmall.copy(
                            fontWeight = if (isAuto) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = CarColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
            items(swatches, key = { it }) { hex ->
                val color = remember(hex) { CarThemePresets.parseColorOrDefault(hex) }
                val isPicked = selectedHex?.equals(hex, ignoreCase = true) == true
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isPicked) 2.5.dp else 1.dp,
                            color = if (isPicked) Color.White else CarColors.Border,
                            shape = CircleShape
                        )
                        .clickable { onSelectHex(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isPicked) {
                        Icon(
                            imageVector = CarMindIcons.Check,
                            contentDescription = null,
                            tint = CarThemeCatalog.computeOnColor(color),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
