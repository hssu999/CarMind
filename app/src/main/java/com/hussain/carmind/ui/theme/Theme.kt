package com.hussain.carmind.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.hussain.carmind.domain.dashboard.GaugeSmoothnessPreset
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TitleFontStyle

@Immutable
data class CarThemeAccent(
    val accentHex: String = CarThemePresets.DEFAULT_ACCENT_HEX,
    val accent: Color = CarThemeCatalog.DefaultPalette.primaryAccent,
    val accentContainer: Color = CarThemeCatalog.DefaultPalette.primaryContainer,
    val onAccent: Color = CarThemeCatalog.DefaultPalette.onAccent,
    val isSportMode: Boolean = false
)

val LocalCarThemeAccent = staticCompositionLocalOf { CarThemeAccent() }
val LocalCarLiteGraphics = staticCompositionLocalOf { false }
val LocalCarColorPalette = staticCompositionLocalOf { CarThemeCatalog.DefaultPalette }
val LocalCarDisplayScale = staticCompositionLocalOf { 1.0f }
val LocalCarSurfaceTexture = staticCompositionLocalOf { SurfaceTexture.CLEAN_MATTE }
val LocalCarAppFontStyle = staticCompositionLocalOf { TitleFontStyle.CAIRO }
val LocalGaugeSmoothness = staticCompositionLocalOf { GaugeSmoothnessPreset.BALANCED }
val LocalGlobalDynamicColorMorphing = staticCompositionLocalOf { false }
val LocalAdapterStandby = staticCompositionLocalOf { false }

/**
 * Full CarMind theme providing all curated palettes, Custom Theme Studio palettes,
 * Auto Day/Night, Sport Mode, Sunlight Boost, Arabic-First RTL, App-Wide Arabic Font, and Car Display Scale.
 */
@Composable
fun CarMindTheme(
    palette: CarMindColorPalette,
    displayScale: Float = 1.0f,
    liteGraphicsMode: Boolean = false,
    surfaceTexture: SurfaceTexture = SurfaceTexture.CLEAN_MATTE,
    appFontStyle: TitleFontStyle = TitleFontStyle.CAIRO,
    updateGlobalColors: Boolean = true,
    content: @Composable () -> Unit
) {
    if (updateGlobalColors) {
        CarColors.applyPalette(palette)
        applyAppTypographyFont(appFontStyle)
        SideEffect {
            CarColors.applyPalette(palette)
            applyAppTypographyFont(appFontStyle)
        }
    }

    val colorScheme = remember(palette) {
        if (palette.isLight) {
            lightColorScheme(
                primary = palette.primaryAccent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.primaryContainer,
                onPrimaryContainer = palette.textPrimary,
                secondary = palette.secondaryAccent,
                onSecondary = CarThemeCatalog.computeOnColor(palette.secondaryAccent),
                secondaryContainer = palette.surfaceHighlight,
                onSecondaryContainer = palette.textPrimary,
                tertiary = palette.warningColor,
                onTertiary = palette.onWarning,
                tertiaryContainer = palette.warningContainer,
                onTertiaryContainer = palette.textPrimary,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                error = palette.dangerColor,
                onError = palette.onDanger,
                errorContainer = palette.dangerContainer,
                onErrorContainer = palette.textPrimary,
                outline = palette.cardBorder,
                outlineVariant = palette.borderSubtle
            )
        } else {
            darkColorScheme(
                primary = palette.primaryAccent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.primaryContainer,
                onPrimaryContainer = palette.textPrimary,
                secondary = palette.secondaryAccent,
                onSecondary = CarThemeCatalog.computeOnColor(palette.secondaryAccent),
                secondaryContainer = palette.surfaceHighlight,
                onSecondaryContainer = palette.textPrimary,
                tertiary = palette.warningColor,
                onTertiary = palette.onWarning,
                tertiaryContainer = palette.warningContainer,
                onTertiaryContainer = palette.textPrimary,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                error = palette.dangerColor,
                onError = palette.onDanger,
                errorContainer = palette.dangerContainer,
                onErrorContainer = palette.textPrimary,
                outline = palette.cardBorder,
                outlineVariant = palette.borderSubtle
            )
        }
    }

    val themeAccent = remember(palette) {
        CarThemeAccent(
            accentHex = CarThemeCatalog.colorToHexRgb(palette.primaryAccent),
            accent = palette.primaryAccent,
            accentContainer = palette.primaryContainer,
            onAccent = palette.onAccent,
            isSportMode = palette.isSportMode
        )
    }

    val safeScale = displayScale.coerceIn(1.0f, 1.40f)

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalCarColorPalette provides palette,
        LocalCarThemeAccent provides themeAccent,
        LocalCarDisplayScale provides safeScale,
        LocalCarLiteGraphics provides liteGraphicsMode,
        LocalCarSurfaceTexture provides surfaceTexture,
        LocalCarAppFontStyle provides appFontStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

/**
 * Legacy-compatible overload kept for isolated callers passing only an accent HEX string.
 */
@Composable
fun CarMindTheme(
    accentColorHex: String = CarThemePresets.DEFAULT_ACCENT_HEX,
    isSportMode: Boolean = false,
    liteGraphicsMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = remember(accentColorHex, isSportMode) {
        if (isSportMode) {
            CarThemeCatalog.SportModePalette
        } else {
            val base = CarThemeCatalog.DefaultPalette
            val accent = CarThemePresets.parseColorOrDefault(accentColorHex, base.primaryAccent)
            base.copy(
                primaryAccent = accent,
                secondaryAccent = CarThemeCatalog.blendColors(accent, Color.White, 0.22f),
                primaryContainer = CarThemeCatalog.blendColors(base.cardBackground, accent, 0.22f),
                onAccent = CarThemeCatalog.computeOnColor(accent),
                needleColor = accent
            )
        }
    }
    CarMindTheme(
        palette = palette,
        displayScale = 1.0f,
        liteGraphicsMode = liteGraphicsMode,
        updateGlobalColors = true,
        content = content
    )
}
