package com.hussain.carmind.domain.dashboard

import com.hussain.carmind.ui.state.SensorCatalog
import java.util.UUID

/**
 * Pure Format Painter and Dashboard Page Clone helpers.
 * Preserves target sensor identity, calibration, min/max bounds, decimals, and zones safely.
 */
object DashboardStyleCopier {

    fun applyFormatPainter(
        sourceStyle: WidgetStyle,
        target: WidgetConfig,
        flags: StyleCopyFlags
    ): WidgetConfig {
        if (target.style.displayStyle == WidgetDisplayStyle.EMPTY_SPACE) return target

        var next = target.style

        if (flags.colors) {
            next = next.copy(
                gaugeTrackColorHex = sourceStyle.gaugeTrackColorHex,
                gaugeAccentColorHex = sourceStyle.gaugeAccentColorHex,
                pointerColorHex = sourceStyle.pointerColorHex,
                backgroundColorHex = sourceStyle.backgroundColorHex,
                backgroundGradientEndHex = sourceStyle.backgroundGradientEndHex,
                borderColorHex = sourceStyle.borderColorHex,
                borderOpacity = sourceStyle.borderOpacity,
                customCardColorHex = sourceStyle.customCardColorHex,
                needleThemeMode = sourceStyle.needleThemeMode,
                fullCardAlertFill = sourceStyle.fullCardAlertFill,
                dynamicColorMorphing = sourceStyle.dynamicColorMorphing,
                titleStyle = next.titleStyle.copy(colorHex = sourceStyle.titleStyle.colorHex),
                valueStyle = next.valueStyle.copy(colorHex = sourceStyle.valueStyle.colorHex),
                unitStyle = next.unitStyle.copy(colorHex = sourceStyle.unitStyle.colorHex)
            )
        }

        if (flags.fonts) {
            next = next.copy(
                numberFontStyle = sourceStyle.numberFontStyle,
                titleFontStyle = sourceStyle.titleFontStyle,
                titleStyle = next.titleStyle.copy(
                    isBold = sourceStyle.titleStyle.isBold,
                    isItalic = sourceStyle.titleStyle.isItalic,
                    placement = sourceStyle.titleStyle.placement
                ),
                valueStyle = next.valueStyle.copy(
                    isBold = sourceStyle.valueStyle.isBold,
                    isItalic = sourceStyle.valueStyle.isItalic,
                    placement = sourceStyle.valueStyle.placement
                ),
                unitStyle = next.unitStyle.copy(
                    isBold = sourceStyle.unitStyle.isBold,
                    isItalic = sourceStyle.unitStyle.isItalic,
                    placement = sourceStyle.unitStyle.placement
                )
            )
        }

        if (flags.sizesAndThickness) {
            next = next.copy(
                titleStyle = next.titleStyle.copy(fontSizeSp = sourceStyle.titleStyle.fontSizeSp),
                valueStyle = next.valueStyle.copy(fontSizeSp = sourceStyle.valueStyle.fontSizeSp),
                unitStyle = next.unitStyle.copy(fontSizeSp = sourceStyle.unitStyle.fontSizeSp),
                scaleNumberSizeSp = sourceStyle.scaleNumberSizeSp,
                gaugeThicknessScale = sourceStyle.gaugeThicknessScale,
                gaugeVisualScale = sourceStyle.gaugeVisualScale,
                statsFontSizeSp = sourceStyle.statsFontSizeSp,
                cardHeightScale = sourceStyle.cardHeightScale,
                cornerRadiusDp = sourceStyle.cornerRadiusDp
            )
        }

        if (flags.scaleAndStats) {
            val isRpm = target.sensorId == SensorCatalog.ID_RPM
            next = next.copy(
                showScaleNumbers = sourceStyle.showScaleNumbers,
                useScaleKAbbreviation = sourceStyle.useScaleKAbbreviation,
                useScaleX1000 = if (isRpm) sourceStyle.useScaleX1000 else next.useScaleX1000,
                showMin = sourceStyle.showMin,
                showAvg = sourceStyle.showAvg,
                showMax = sourceStyle.showMax,
                showPingMs = sourceStyle.showPingMs
            )
        }

        if (flags.includeDisplayStyle) {
            next = next.copy(
                displayStyle = sourceStyle.displayStyle,
                orientation = sourceStyle.orientation,
                pointerStyle = sourceStyle.pointerStyle,
                gaugeStartAngle = sourceStyle.gaugeStartAngle,
                gaugeSweepAngle = sourceStyle.gaugeSweepAngle
            )
        }

        return target.copy(style = next)
    }

    /**
     * Deep-clones a [DashboardPage] with fresh unique page and widget IDs so the source
     * page or built-in preset is never mutated.
     */
    fun clonePage(
        source: DashboardPage,
        newTitle: String? = null,
        idGenerator: () -> String = { UUID.randomUUID().toString().replace("-", "").take(12) }
    ): DashboardPage {
        val clonedPageId = "page_${idGenerator()}"
        val resolvedTitle = newTitle?.trim()?.takeIf { it.isNotEmpty() } ?: "${source.title} (نسخة)"
        val clonedWidgets = source.widgets.map { w ->
            w.copy(id = "w_${idGenerator()}")
        }
        return source.copy(
            id = clonedPageId,
            title = resolvedTitle,
            widgets = clonedWidgets
        )
    }
}
