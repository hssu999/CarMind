package com.hussain.carmind.domain.dashboard

import com.hussain.carmind.ui.state.SensorCatalog

/**
 * Pure batch style applier powering `"التنسيق الشامل (تطبيق على الجميع)"` with deterministic
 * clamping and scope isolation (`CURRENT_PAGE` vs `ALL_DASHBOARD_PAGES` vs `ENTIRE_APP_AND_GAUGES`).
 */
object GlobalStyleBatchApplier {

    fun applyBatch(
        config: DashboardConfig,
        currentAppFont: TitleFontStyle,
        request: GlobalBatchStyleRequest
    ): Pair<DashboardConfig, TitleFontStyle> {
        val nextAppFont = if (request.applyArabicFont && request.scope == GlobalStyleScope.ENTIRE_APP_AND_GAUGES) {
            request.arabicFontStyle
        } else {
            currentAppFont
        }

        val updatedPages = config.pages.map { page ->
            val shouldUpdatePage = when (request.scope) {
                GlobalStyleScope.CURRENT_PAGE -> page.id == config.activePageId
                GlobalStyleScope.ALL_DASHBOARD_PAGES,
                GlobalStyleScope.ENTIRE_APP_AND_GAUGES -> true
            }
            if (!shouldUpdatePage) {
                page
            } else {
                page.copy(
                    widgets = page.widgets.map { widget ->
                        if (widget.style.displayStyle == WidgetDisplayStyle.EMPTY_SPACE) {
                            widget
                        } else {
                            widget.copy(style = applyToWidgetStyle(widget.sensorId, widget.style, request))
                        }
                    }
                )
            }
        }

        return config.copy(pages = updatedPages) to nextAppFont
    }

    private fun applyToWidgetStyle(
        sensorId: String,
        base: WidgetStyle,
        request: GlobalBatchStyleRequest
    ): WidgetStyle {
        var next = base

        if (request.applyArabicFont) {
            next = next.copy(titleFontStyle = request.arabicFontStyle)
        }

        if (request.applyNumberFont) {
            next = next.copy(numberFontStyle = request.numberFontStyle)
        }

        if (request.applyMultipliers) {
            val tickMult = request.tickLabelSizeMultiplier.coerceIn(0.6f, 1.8f)
            val thickMult = request.thicknessMultiplier.coerceIn(0.55f, 1.85f)
            val valMult = request.valueSizeMultiplier.coerceIn(0.6f, 1.8f)
            val labelMult = request.labelAndStatSizeMultiplier.coerceIn(0.6f, 1.8f)

            next = next.copy(
                scaleNumberSizeSp = (next.scaleNumberSizeSp * tickMult).coerceIn(6f, 16f),
                gaugeThicknessScale = (next.gaugeThicknessScale * thickMult).coerceIn(0.55f, 1.85f),
                valueStyle = next.valueStyle.copy(
                    fontSizeSp = (next.valueStyle.fontSizeSp * valMult).coerceIn(12f, 60f)
                ),
                titleStyle = next.titleStyle.copy(
                    fontSizeSp = (next.titleStyle.fontSizeSp * labelMult).coerceIn(8f, 26f)
                ),
                unitStyle = next.unitStyle.copy(
                    fontSizeSp = (next.unitStyle.fontSizeSp * labelMult).coerceIn(8f, 24f)
                ),
                statsFontSizeSp = (next.statsFontSizeSp * labelMult).coerceIn(9f, 20f)
            )
        }

        if (request.applyCardAndStats) {
            val isRpm = sensorId == SensorCatalog.ID_RPM
            next = next.copy(
                cornerRadiusDp = request.cornerRadiusDp.coerceIn(0, 32),
                borderOpacity = request.borderOpacity.coerceIn(0f, 1f),
                showMin = request.showMin,
                showAvg = request.showAvg,
                showMax = request.showMax,
                useScaleX1000 = if (isRpm) request.useRpmX1000Scale else next.useScaleX1000,
                useScaleKAbbreviation = if (isRpm && request.useRpmX1000Scale) false else next.useScaleKAbbreviation
            )
        }

        return next
    }
}
