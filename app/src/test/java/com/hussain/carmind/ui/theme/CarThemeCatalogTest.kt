package com.hussain.carmind.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarThemeCatalogTest {

    @Test
    fun `expanded theme library has at least 25 unique palettes with readable contrast`() {
        val themes = CarThemeCatalog.FULL_THEMES
        assertTrue("Expected at least 25 built-in themes, got ${themes.size}", themes.size >= 25)
        assertEquals(28, themes.size)
        assertEquals(themes.size, themes.map { it.id }.distinct().size)

        CarThemeCategory.entries.filter { it != CarThemeCategory.ALL }.forEach { category ->
            assertTrue(
                "Category ${category.name} should have at least 2 themes",
                themes.count { it.category == category } >= 2
            )
        }

        themes.forEach { palette ->
            val contrast = CarThemeCatalog.contrastRatio(palette.textPrimary, palette.cardBackground)
            assertTrue(
                "Theme ${palette.id} contrast was $contrast (< 4.5)",
                contrast >= 4.5f
            )
        }
    }

    @Test
    fun `color overrides apply to normal and custom themes but not Sport or Sunlight`() {
        val customBase = CustomThemePaletteSpec(
            id = CarThemeCatalog.THEME_CUSTOM,
            name = "مخصص",
            backgroundHex = "#111827",
            cardHex = "#1E293B",
            accentHex = "#38BDF8"
        )
        val overridden = CarThemeCatalog.resolvePalette(
            selectedThemeId = CarThemeCatalog.THEME_COBALT_PRO,
            customSpec = customBase,
            savedSpecs = emptyList(),
            accentOverrideHex = "#10B981",
            needleOverrideHex = "#FACC15",
            warningOverrideHex = "#FB923C",
            dangerOverrideHex = "#FF1744"
        )
        assertEquals(Color(0xFF10B981), overridden.primaryAccent)
        assertEquals(Color(0xFFFACC15), overridden.needleColor)
        assertEquals(Color(0xFFFB923C), overridden.warningColor)
        assertEquals(Color(0xFFFF1744), overridden.dangerColor)

        val sportResolved = CarThemeCatalog.resolvePalette(
            selectedThemeId = CarThemeCatalog.THEME_COBALT_PRO,
            customSpec = customBase,
            savedSpecs = emptyList(),
            isSportMode = true,
            accentOverrideHex = "#10B981",
            needleOverrideHex = "#FACC15"
        )
        assertTrue(sportResolved.isSportMode)
        assertEquals(CarThemeCatalog.SportModePalette.primaryAccent, sportResolved.primaryAccent)
    }
}
