package com.hussain.carmind.data.dashboard

import com.hussain.carmind.domain.dashboard.AlertToneType
import com.hussain.carmind.domain.dashboard.CustomDashboardPreset
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.DashboardGlobalSettings
import com.hussain.carmind.domain.dashboard.DashboardLayoutStyle
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.GaugePointerStyle
import com.hussain.carmind.domain.dashboard.GaugeSmoothnessPreset
import com.hussain.carmind.domain.dashboard.GaugeZone
import com.hussain.carmind.domain.dashboard.NeedleThemeMode
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TextElementStyle
import com.hussain.carmind.domain.dashboard.TextPlacement
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.domain.dashboard.WidgetAlertConfig
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetOrientation
import com.hussain.carmind.domain.dashboard.WidgetStyle
import org.json.JSONArray
import org.json.JSONObject

/**
 * Zero-dependency JSON serializer/deserializer for [DashboardConfig] built on `org.json`.
 */
object DashboardConfigJsonSerializer {

    private const val MAX_CONFIG_JSON_CHARS = 1_024 * 1024
    private const val MAX_PAGES = 20
    private const val MAX_WIDGETS_PER_PAGE = 64
    private const val MAX_ZONES_PER_WIDGET = 16
    private const val MAX_CUSTOM_PRESETS = 32
    private const val MAX_ID_CHARS = 64
    private const val MAX_TITLE_CHARS = 80
    private const val MAX_CUSTOM_TITLE_CHARS = 60
    private const val MAX_CUSTOM_UNIT_CHARS = 24
    private const val MAX_HEX_CHARS = 16

    fun toJson(config: DashboardConfig): String {
        val root = JSONObject().apply {
            put("version", config.version)
            put("activePageId", config.activePageId)
            put("globalSettings", globalSettingsToJson(config.globalSettings))
            put("pages", JSONArray().apply {
                config.pages.forEach { put(pageToJson(it)) }
            })
        }
        return root.toString()
    }

    fun fromJson(raw: String?): DashboardConfig? {
        if (raw.isNullOrBlank() || raw.length > MAX_CONFIG_JSON_CHARS) return null
        return runCatching {
            val root = JSONObject(raw)
            val version = root.optInt("version", DashboardConfig.CURRENT_VERSION)
            val pagesArray = root.optJSONArray("pages") ?: return null
            val pageCount = minOf(pagesArray.length(), MAX_PAGES)
            val pages = buildList {
                for (i in 0 until pageCount) {
                    pagesArray.optJSONObject(i)?.let { pageObj ->
                        parsePage(pageObj)?.let(::add)
                    }
                }
            }
            if (pages.isEmpty()) return null

            val rawActiveId = root.optString("activePageId", "")
            val activePageId = if (pages.any { it.id == rawActiveId }) {
                rawActiveId
            } else {
                pages.first().id
            }

            val globalSettings = root.optJSONObject("globalSettings")
                ?.let(::parseGlobalSettings)
                ?: DashboardGlobalSettings()

            DashboardConfig(
                version = version,
                activePageId = activePageId,
                pages = pages,
                globalSettings = globalSettings
            )
        }.getOrNull()
    }

    private fun globalSettingsToJson(settings: DashboardGlobalSettings): JSONObject = JSONObject().apply {
        put("keepScreenOn", settings.keepScreenOn)
        put("backgroundColorHex", settings.backgroundColorHex)
        put("globalAccentColorHex", settings.globalAccentColorHex)
        put("globalTitleSizeSp", settings.globalTitleSizeSp.toDouble())
        put("globalValueSizeSp", settings.globalValueSizeSp.toDouble())
        put("globalUnitSizeSp", settings.globalUnitSizeSp.toDouble())
        put("hudModeEnabled", settings.hudModeEnabled)
        put("showPageTabs", settings.showPageTabs)
        put("showConnectionBanner", settings.showConnectionBanner)
        put("gridSpacingDp", settings.gridSpacingDp)
        put("autoSwitchPageOnAlert", settings.autoSwitchPageOnAlert)
        put("autoFitScreenHeight", settings.autoFitScreenHeight)
        put("surfaceTexture", settings.surfaceTexture.name)
        put("gaugeSmoothness", settings.gaugeSmoothness.name)
        put("globalDynamicColorMorphing", settings.globalDynamicColorMorphing)
        put("safeMarginHorizontalDp", settings.safeMarginHorizontalDp)
        put("safeMarginVerticalDp", settings.safeMarginVerticalDp)
    }

    private fun parseGlobalSettings(obj: JSONObject): DashboardGlobalSettings {
        val defaults = DashboardGlobalSettings()
        return DashboardGlobalSettings(
            keepScreenOn = obj.optBoolean("keepScreenOn", defaults.keepScreenOn),
            backgroundColorHex = obj.optString("backgroundColorHex", defaults.backgroundColorHex).take(MAX_HEX_CHARS),
            globalAccentColorHex = obj.optString("globalAccentColorHex", defaults.globalAccentColorHex).take(MAX_HEX_CHARS),
            globalTitleSizeSp = finiteFloat(obj, "globalTitleSizeSp", defaults.globalTitleSizeSp).coerceIn(9f, 24f),
            globalValueSizeSp = finiteFloat(obj, "globalValueSizeSp", defaults.globalValueSizeSp).coerceIn(14f, 52f),
            globalUnitSizeSp = finiteFloat(obj, "globalUnitSizeSp", defaults.globalUnitSizeSp).coerceIn(8f, 22f),
            hudModeEnabled = obj.optBoolean("hudModeEnabled", defaults.hudModeEnabled),
            showPageTabs = obj.optBoolean("showPageTabs", defaults.showPageTabs),
            showConnectionBanner = obj.optBoolean("showConnectionBanner", defaults.showConnectionBanner),
            gridSpacingDp = obj.optInt("gridSpacingDp", defaults.gridSpacingDp).coerceIn(2, 24),
            autoSwitchPageOnAlert = obj.optBoolean("autoSwitchPageOnAlert", defaults.autoSwitchPageOnAlert),
            autoFitScreenHeight = obj.optBoolean("autoFitScreenHeight", defaults.autoFitScreenHeight),
            surfaceTexture = enumValueOrDefault(obj.optString("surfaceTexture"), defaults.surfaceTexture),
            gaugeSmoothness = enumValueOrDefault(obj.optString("gaugeSmoothness"), defaults.gaugeSmoothness),
            globalDynamicColorMorphing = obj.optBoolean("globalDynamicColorMorphing", defaults.globalDynamicColorMorphing),
            safeMarginHorizontalDp = obj.optInt("safeMarginHorizontalDp", defaults.safeMarginHorizontalDp).coerceIn(0, 24),
            safeMarginVerticalDp = obj.optInt("safeMarginVerticalDp", defaults.safeMarginVerticalDp).coerceIn(0, 24)
        )
    }

    fun pageToJsonObject(page: DashboardPage): JSONObject = pageToJson(page)

    fun parsePageJsonObject(obj: JSONObject): DashboardPage? = parsePage(obj)

    fun customPresetsToJson(presets: List<CustomDashboardPreset>): String {
        val arr = JSONArray()
        presets.forEach { preset ->
            arr.put(
                JSONObject().apply {
                    put("id", preset.id)
                    put("name", preset.name)
                    put("savedAtMs", preset.savedAtMs)
                    put("page", pageToJson(preset.page))
                }
            )
        }
        return arr.toString()
    }

    fun customPresetsFromJson(raw: String?): List<CustomDashboardPreset> {
        if (raw.isNullOrBlank() || raw.length > MAX_CONFIG_JSON_CHARS) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val count = minOf(arr.length(), MAX_CUSTOM_PRESETS)
            buildList {
                for (i in 0 until count) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim().take(MAX_ID_CHARS)
                    val name = obj.optString("name", "").trim().take(MAX_TITLE_CHARS)
                    val pageObj = obj.optJSONObject("page") ?: continue
                    val page = parsePage(pageObj) ?: continue
                    if (id.isNotEmpty() && name.isNotEmpty()) {
                        add(
                            CustomDashboardPreset(
                                id = id,
                                name = name,
                                savedAtMs = obj.optLong("savedAtMs", 0L),
                                page = page
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun pageToJson(page: DashboardPage): JSONObject = JSONObject().apply {
        put("id", page.id)
        put("title", page.title)
        put("rows", page.rows)
        put("columns", page.columns)
        put("autoColumns", page.autoColumns)
        put("layoutStyle", page.layoutStyle.name)
        put("twinDialSwapped", page.twinDialSwapped)
        put("widgets", JSONArray().apply {
            page.widgets.forEach { put(widgetToJson(it)) }
        })
    }

    private fun parsePage(obj: JSONObject): DashboardPage? {
        val id = obj.optString("id", "").take(MAX_ID_CHARS).takeIf { it.isNotBlank() } ?: return null
        val title = obj.optString("title", "").take(MAX_TITLE_CHARS).ifBlank { "صفحة مخصصة" }
        val rows = obj.optInt("rows", 2).coerceIn(1, 10)
        val columns = obj.optInt("columns", 3).coerceIn(1, 6)
        val autoColumns = obj.optBoolean("autoColumns", true)
        val layoutStyle = enumValueOrDefault(obj.optString("layoutStyle"), DashboardLayoutStyle.CARPLAY_CARDS)
        val twinDialSwapped = obj.optBoolean("twinDialSwapped", false)
        val widgetsArray = obj.optJSONArray("widgets")
        val widgets = buildList {
            if (widgetsArray != null) {
                val widgetCount = minOf(widgetsArray.length(), MAX_WIDGETS_PER_PAGE)
                for (i in 0 until widgetCount) {
                    widgetsArray.optJSONObject(i)?.let { wObj ->
                        parseWidget(wObj)?.let(::add)
                    }
                }
            }
        }
        return DashboardPage(
            id = id,
            title = title,
            rows = rows,
            columns = columns,
            autoColumns = autoColumns,
            layoutStyle = layoutStyle,
            twinDialSwapped = twinDialSwapped,
            widgets = widgets
        )
    }

    private fun widgetToJson(widget: WidgetConfig): JSONObject = JSONObject().apply {
        put("id", widget.id)
        put("sensorId", widget.sensorId)
        if (widget.customTitle != null) put("customTitle", widget.customTitle)
        if (widget.customUnit != null) put("customUnit", widget.customUnit)
        put("colSpan", widget.normalizedColSpan)
        put("style", styleToJson(widget.style))
        put("alert", alertToJson(widget.alert))
    }

    private fun parseWidget(obj: JSONObject): WidgetConfig? {
        val id = obj.optString("id", "").take(MAX_ID_CHARS).takeIf { it.isNotBlank() } ?: return null
        val sensorId = obj.optString("sensorId", "").take(MAX_ID_CHARS)
        val customTitle = if (obj.has("customTitle") && !obj.isNull("customTitle")) {
            obj.optString("customTitle").take(MAX_CUSTOM_TITLE_CHARS).takeIf { it.isNotBlank() }
        } else null
        val customUnit = if (obj.has("customUnit") && !obj.isNull("customUnit")) {
            obj.optString("customUnit").take(MAX_CUSTOM_UNIT_CHARS).takeIf { it.isNotBlank() }
        } else null
        val colSpan = obj.optInt("colSpan", 1).coerceIn(1, 2)
        val style = obj.optJSONObject("style")?.let(::parseStyle) ?: WidgetStyle()
        val alert = obj.optJSONObject("alert")?.let(::parseAlert) ?: WidgetAlertConfig()

        return WidgetConfig(
            id = id,
            sensorId = sensorId,
            customTitle = customTitle,
            customUnit = customUnit,
            colSpan = colSpan,
            style = style,
            alert = alert
        )
    }

    private fun styleToJson(style: WidgetStyle): JSONObject = JSONObject().apply {
        put("displayStyle", style.displayStyle.name)
        put("orientation", style.orientation.name)
        put("titleStyle", textStyleToJson(style.titleStyle))
        put("valueStyle", textStyleToJson(style.valueStyle))
        put("unitStyle", textStyleToJson(style.unitStyle))
        put("decimalPlaces", style.decimalPlaces)
        put("calibrationOffset", style.calibrationOffset.toDouble())
        put("minValue", style.minValue.toDouble())
        put("maxValue", style.maxValue.toDouble())
        put("pointerStyle", style.pointerStyle.name)
        put("gaugeStartAngle", style.gaugeStartAngle.toDouble())
        put("gaugeSweepAngle", style.gaugeSweepAngle.toDouble())
        put("gaugeTrackColorHex", style.gaugeTrackColorHex)
        put("gaugeAccentColorHex", style.gaugeAccentColorHex)
        put("pointerColorHex", style.pointerColorHex)
        put("zonesEnabled", style.zonesEnabled)
        put("zones", JSONArray().apply {
            style.zones.forEach { zone ->
                put(JSONObject().apply {
                    put("startValue", zone.startValue.toDouble())
                    put("endValue", zone.endValue.toDouble())
                    put("colorHex", zone.colorHex)
                })
            }
        })
        put("backgroundColorHex", style.backgroundColorHex)
        if (style.backgroundGradientEndHex != null) {
            put("backgroundGradientEndHex", style.backgroundGradientEndHex)
        }
        put("borderColorHex", style.borderColorHex)
        put("cornerRadiusDp", style.cornerRadiusDp)
        put("showMin", style.showMin)
        put("showMax", style.showMax)
        put("showAvg", style.showAvg)
        style.customCardColorHex?.let { put("customCardColorHex", it) }
        put("numberFontStyle", style.numberFontStyle.name)
        put("needleThemeMode", style.needleThemeMode.name)
        put("showScaleNumbers", style.showScaleNumbers)
        style.scaleStep?.takeIf { it.isFinite() && it > 0f }?.let {
            put("scaleStep", it.toDouble())
        }
        put("useScaleKAbbreviation", style.useScaleKAbbreviation)
        put("showPingMs", style.showPingMs)
        put("fullCardAlertFill", style.fullCardAlertFill)
        put("titleFontStyle", style.titleFontStyle.name)
        put("useScaleX1000", style.useScaleX1000)
        put("scaleNumberSizeSp", style.scaleNumberSizeSp.toDouble())
        put("gaugeThicknessScale", style.gaugeThicknessScale.toDouble())
        put("gaugeVisualScale", style.gaugeVisualScale.toDouble())
        put("statsFontSizeSp", style.statsFontSizeSp.toDouble())
        put("cardHeightScale", style.cardHeightScale.toDouble())
        put("dynamicColorMorphing", style.dynamicColorMorphing)
        put("borderOpacity", style.borderOpacity.toDouble())
    }

    private fun parseStyle(obj: JSONObject): WidgetStyle {
        val defaults = WidgetStyle()
        val orientation = enumValueOrDefault(obj.optString("orientation"), defaults.orientation)
        val displayStyle = WidgetDisplayStyle.fromPersistedName(
            rawName = obj.optString("displayStyle"),
            legacyOrientation = orientation
        )
        val pointerStyle = enumValueOrDefault(obj.optString("pointerStyle"), defaults.pointerStyle)

        val zonesArray = obj.optJSONArray("zones")
        val zones = buildList {
            if (zonesArray != null) {
                val zoneCount = minOf(zonesArray.length(), MAX_ZONES_PER_WIDGET)
                for (i in 0 until zoneCount) {
                    zonesArray.optJSONObject(i)?.let { z ->
                        val start = z.optDouble("startValue", Double.NaN).toFloat()
                        val end = z.optDouble("endValue", Double.NaN).toFloat()
                        val color = z.optString("colorHex", "").take(MAX_HEX_CHARS)
                        if (start.isFinite() && end.isFinite() && color.isNotBlank()) {
                            add(GaugeZone(start, end, color))
                        }
                    }
                }
            }
        }

        val gradientEnd = if (obj.has("backgroundGradientEndHex") && !obj.isNull("backgroundGradientEndHex")) {
            obj.optString("backgroundGradientEndHex").take(MAX_HEX_CHARS).takeIf { it.isNotBlank() }
        } else null
        val customCardColorHex = if (obj.has("customCardColorHex") && !obj.isNull("customCardColorHex")) {
            obj.optString("customCardColorHex").take(MAX_HEX_CHARS).takeIf { it.isNotBlank() }
        } else null
        val numberFontStyle = enumValueOrDefault(obj.optString("numberFontStyle"), defaults.numberFontStyle)
        val needleThemeMode = enumValueOrDefault(obj.optString("needleThemeMode"), defaults.needleThemeMode)
        val scaleStep = if (obj.has("scaleStep") && !obj.isNull("scaleStep")) {
            obj.optDouble("scaleStep", Double.NaN).toFloat().takeIf { it.isFinite() && it > 0f }
        } else null

        val parsedMin = finiteFloat(obj, "minValue", defaults.minValue)
        val rawMax = finiteFloat(obj, "maxValue", defaults.maxValue)
        val parsedMax = if (rawMax > parsedMin) rawMax else parsedMin + 1f

        val titleFontStyle = enumValueOrDefault(obj.optString("titleFontStyle"), defaults.titleFontStyle)
        return WidgetStyle(
            displayStyle = displayStyle,
            orientation = orientation,
            titleStyle = obj.optJSONObject("titleStyle")?.let { parseTextStyle(it, defaults.titleStyle) }
                ?: defaults.titleStyle,
            valueStyle = obj.optJSONObject("valueStyle")?.let { parseTextStyle(it, defaults.valueStyle) }
                ?: defaults.valueStyle,
            unitStyle = obj.optJSONObject("unitStyle")?.let { parseTextStyle(it, defaults.unitStyle) }
                ?: defaults.unitStyle,
            decimalPlaces = obj.optInt("decimalPlaces", defaults.decimalPlaces).coerceIn(0, 3),
            calibrationOffset = finiteFloat(obj, "calibrationOffset", defaults.calibrationOffset).coerceIn(-10_000f, 10_000f),
            minValue = parsedMin,
            maxValue = parsedMax,
            pointerStyle = pointerStyle,
            gaugeStartAngle = finiteFloat(obj, "gaugeStartAngle", defaults.gaugeStartAngle).coerceIn(-360f, 360f),
            gaugeSweepAngle = finiteFloat(obj, "gaugeSweepAngle", defaults.gaugeSweepAngle).coerceIn(30f, 360f),
            gaugeTrackColorHex = obj.optString("gaugeTrackColorHex", defaults.gaugeTrackColorHex).take(MAX_HEX_CHARS),
            gaugeAccentColorHex = obj.optString("gaugeAccentColorHex", defaults.gaugeAccentColorHex).take(MAX_HEX_CHARS),
            pointerColorHex = obj.optString("pointerColorHex", defaults.pointerColorHex).take(MAX_HEX_CHARS),
            zonesEnabled = obj.optBoolean("zonesEnabled", defaults.zonesEnabled),
            zones = zones,
            backgroundColorHex = obj.optString("backgroundColorHex", defaults.backgroundColorHex).take(MAX_HEX_CHARS),
            backgroundGradientEndHex = gradientEnd,
            borderColorHex = obj.optString("borderColorHex", defaults.borderColorHex).take(MAX_HEX_CHARS),
            cornerRadiusDp = obj.optInt("cornerRadiusDp", defaults.cornerRadiusDp).coerceIn(0, 36),
            showMin = obj.optBoolean("showMin", defaults.showMin),
            showMax = obj.optBoolean("showMax", defaults.showMax),
            showAvg = obj.optBoolean("showAvg", defaults.showAvg),
            customCardColorHex = customCardColorHex,
            numberFontStyle = numberFontStyle,
            needleThemeMode = needleThemeMode,
            showScaleNumbers = obj.optBoolean("showScaleNumbers", defaults.showScaleNumbers),
            scaleStep = scaleStep,
            useScaleKAbbreviation = obj.optBoolean("useScaleKAbbreviation", defaults.useScaleKAbbreviation),
            showPingMs = obj.optBoolean("showPingMs", defaults.showPingMs),
            fullCardAlertFill = obj.optBoolean("fullCardAlertFill", defaults.fullCardAlertFill),
            titleFontStyle = titleFontStyle,
            useScaleX1000 = obj.optBoolean("useScaleX1000", defaults.useScaleX1000),
            scaleNumberSizeSp = finiteFloat(obj, "scaleNumberSizeSp", defaults.scaleNumberSizeSp).coerceIn(6f, 16f),
            gaugeThicknessScale = finiteFloat(obj, "gaugeThicknessScale", defaults.gaugeThicknessScale).coerceIn(0.55f, 1.85f),
            gaugeVisualScale = finiteFloat(obj, "gaugeVisualScale", defaults.gaugeVisualScale).coerceIn(0.70f, 1.25f),
            statsFontSizeSp = finiteFloat(obj, "statsFontSizeSp", defaults.statsFontSizeSp).coerceIn(9f, 20f),
            cardHeightScale = finiteFloat(obj, "cardHeightScale", defaults.cardHeightScale).coerceIn(0.75f, 1.60f),
            dynamicColorMorphing = obj.optBoolean("dynamicColorMorphing", defaults.dynamicColorMorphing),
            borderOpacity = finiteFloat(obj, "borderOpacity", defaults.borderOpacity).coerceIn(0f, 1f)
        )
    }

    private fun textStyleToJson(ts: TextElementStyle): JSONObject = JSONObject().apply {
        put("colorHex", ts.colorHex)
        put("fontSizeSp", ts.fontSizeSp.toDouble())
        put("isBold", ts.isBold)
        put("isItalic", ts.isItalic)
        put("placement", ts.placement.name)
    }

    private fun parseTextStyle(obj: JSONObject, fallback: TextElementStyle): TextElementStyle = TextElementStyle(
        colorHex = obj.optString("colorHex", fallback.colorHex).take(MAX_HEX_CHARS),
        fontSizeSp = finiteFloat(obj, "fontSizeSp", fallback.fontSizeSp).coerceIn(8f, 64f),
        isBold = obj.optBoolean("isBold", fallback.isBold),
        isItalic = obj.optBoolean("isItalic", fallback.isItalic),
        placement = enumValueOrDefault(obj.optString("placement"), fallback.placement)
    )

    private fun alertToJson(alert: WidgetAlertConfig): JSONObject = JSONObject().apply {
        put("enabled", alert.enabled)
        if (alert.upperThreshold != null) put("upperThreshold", alert.upperThreshold.toDouble())
        if (alert.lowerThreshold != null) put("lowerThreshold", alert.lowerThreshold.toDouble())
        put("visualAlertEnabled", alert.visualAlertEnabled)
        put("visualAlertColorHex", alert.visualAlertColorHex)
        put("audioAlertEnabled", alert.audioAlertEnabled)
        put("toneType", alert.toneType.name)
        put("cooldownSeconds", alert.cooldownSeconds)
    }

    private fun parseAlert(obj: JSONObject): WidgetAlertConfig {
        val defaults = WidgetAlertConfig()
        val upper = if (obj.has("upperThreshold") && !obj.isNull("upperThreshold")) {
            obj.optDouble("upperThreshold", Double.NaN).toFloat().takeIf { it.isFinite() }
        } else null
        val lower = if (obj.has("lowerThreshold") && !obj.isNull("lowerThreshold")) {
            obj.optDouble("lowerThreshold", Double.NaN).toFloat().takeIf { it.isFinite() }
        } else null
        return WidgetAlertConfig(
            enabled = obj.optBoolean("enabled", defaults.enabled),
            upperThreshold = upper,
            lowerThreshold = lower,
            visualAlertEnabled = obj.optBoolean("visualAlertEnabled", defaults.visualAlertEnabled),
            visualAlertColorHex = obj.optString("visualAlertColorHex", defaults.visualAlertColorHex),
            audioAlertEnabled = obj.optBoolean("audioAlertEnabled", defaults.audioAlertEnabled),
            toneType = enumValueOrDefault(obj.optString("toneType"), defaults.toneType),
            cooldownSeconds = obj.optInt("cooldownSeconds", defaults.cooldownSeconds).coerceIn(1, 120)
        )
    }

    private fun finiteFloat(obj: JSONObject, key: String, fallback: Float): Float {
        if (!obj.has(key) || obj.isNull(key)) return fallback
        val value = obj.optDouble(key, fallback.toDouble()).toFloat()
        return if (value.isFinite()) value else fallback
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(name: String, defaultValue: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: defaultValue
}
