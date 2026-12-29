package com.hussain.carmind.data.dashboard

import com.hussain.carmind.data.preferences.CustomThemeConfig
import com.hussain.carmind.data.preferences.ThemeConfigJsonSerializer
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.DashboardStyleCopier
import com.hussain.carmind.domain.dashboard.GaugeSmoothnessPreset
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater
import org.json.JSONObject

/**
 * Portable theme & dashboard style package used for:
 * 1. Clipboard compact JSON (`"نسخ كود الثيم"` / `"لصق كود الثيم"`)
 * 2. `.carmind.json` file export/import via Android SAF
 * 3. Offline QR code transfer (`"CM1:<deflate+base64url>"`)
 */
data class ThemeStylePackage(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val packageName: String,
    val selectedThemeId: String? = null,
    val customThemeConfig: CustomThemeConfig? = null,
    val appFontStyle: TitleFontStyle? = null,
    val surfaceTexture: SurfaceTexture? = null,
    val gaugeSmoothness: GaugeSmoothnessPreset? = null,
    val gridSpacingDp: Int? = null,
    val safeMarginHorizontalDp: Int? = null,
    val safeMarginVerticalDp: Int? = null,
    val page: DashboardPage? = null
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
        const val SCHEMA_ID = "carmind_style_v1"
        const val QR_PREFIX = "CM1:"
    }
}

object ThemeStyleShareCodec {

    const val MAX_RAW_JSON_BYTES = 512 * 1024
    const val MAX_QR_PAYLOAD_CHARS = 16_384
    const val MAX_INFLATED_BYTES = 512 * 1024
    private const val MAX_PACKAGE_NAME_CHARS = 80
    private const val MAX_THEME_ID_CHARS = 64

    fun toJson(pkg: ThemeStylePackage): String {
        val root = JSONObject().apply {
            put("schema", ThemeStylePackage.SCHEMA_ID)
            put("v", pkg.formatVersion)
            put("name", pkg.packageName.trim().ifBlank { "ثيم CarMind" })
            pkg.selectedThemeId?.takeIf { it.isNotBlank() }?.let { put("themeId", it) }
            pkg.customThemeConfig?.let {
                put("customTheme", JSONObject(ThemeConfigJsonSerializer.customToJson(it)))
            }
            pkg.appFontStyle?.let { put("appFont", it.name) }
            pkg.surfaceTexture?.let { put("surfaceTexture", it.name) }
            pkg.gaugeSmoothness?.let { put("smoothness", it.name) }
            pkg.gridSpacingDp?.let { put("gridSpacing", it.coerceIn(2, 16)) }
            pkg.safeMarginHorizontalDp?.let { put("marginH", it.coerceIn(0, 24)) }
            pkg.safeMarginVerticalDp?.let { put("marginV", it.coerceIn(0, 24)) }
            pkg.page?.let { put("page", DashboardConfigJsonSerializer.pageToJsonObject(it)) }
        }
        return root.toString()
    }

    fun fromJsonOrQrString(raw: String): Result<ThemeStylePackage> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("الكود أو الملف فارغ."))
        }
        return if (trimmed.startsWith(ThemeStylePackage.QR_PREFIX)) {
            decodeFromQr(trimmed)
        } else {
            fromJson(trimmed)
        }
    }

    fun fromJson(rawJson: String): Result<ThemeStylePackage> = runCatching {
        require(rawJson.toByteArray(Charsets.UTF_8).size <= MAX_RAW_JSON_BYTES) {
            "حجم ملف الثيم يتجاوز الحد المسموح (512 KB)."
        }
        val root = JSONObject(rawJson)
        val schema = root.optString("schema", "")
        val hasKnownContent = root.has("themeId") || root.has("customTheme") ||
            root.has("appFont") || root.has("page")
        require(schema == ThemeStylePackage.SCHEMA_ID || hasKnownContent) {
            "كود الثيم غير صالح أو لا يخص CarMind."
        }

        val parsedPage = root.optJSONObject("page")?.let { pageObj ->
            DashboardConfigJsonSerializer.parsePageJsonObject(pageObj)?.let { rawPage ->
                DashboardStyleCopier.clonePage(rawPage, newTitle = rawPage.title)
            }
        }

        val customTheme = root.optJSONObject("customTheme")?.let {
            ThemeConfigJsonSerializer.customFromJson(it.toString())
        }

        val pkg = ThemeStylePackage(
            formatVersion = root.optInt("v", ThemeStylePackage.CURRENT_FORMAT_VERSION),
            packageName = root.optString("name", "").trim().take(MAX_PACKAGE_NAME_CHARS).ifBlank { "ثيم مستورد" },
            selectedThemeId = root.optString("themeId", "").trim().take(MAX_THEME_ID_CHARS).takeIf { it.isNotEmpty() },
            customThemeConfig = customTheme,
            appFontStyle = root.optString("appFont", "").takeIf { it.isNotBlank() }?.let { raw ->
                TitleFontStyle.entries.firstOrNull { it.name == raw }
            },
            surfaceTexture = root.optString("surfaceTexture", "").takeIf { it.isNotBlank() }?.let { raw ->
                SurfaceTexture.entries.firstOrNull { it.name == raw }
            },
            gaugeSmoothness = root.optString("smoothness", "").takeIf { it.isNotBlank() }?.let { raw ->
                GaugeSmoothnessPreset.entries.firstOrNull { it.name == raw }
            },
            gridSpacingDp = if (root.has("gridSpacing")) root.optInt("gridSpacing").coerceIn(2, 16) else null,
            safeMarginHorizontalDp = if (root.has("marginH")) root.optInt("marginH").coerceIn(0, 24) else null,
            safeMarginVerticalDp = if (root.has("marginV")) root.optInt("marginV").coerceIn(0, 24) else null,
            page = parsedPage
        )
        require(
            pkg.selectedThemeId != null ||
                pkg.customThemeConfig != null ||
                pkg.appFontStyle != null ||
                pkg.surfaceTexture != null ||
                pkg.gaugeSmoothness != null ||
                pkg.page != null
        ) {
            "حزمة الثيم لا تحتوي على إعدادات صالحة للاستيراد."
        }
        pkg
    }

    fun encodeForQr(pkg: ThemeStylePackage): String {
        val jsonBytes = toJson(pkg).toByteArray(Charsets.UTF_8)
        val compressed = deflate(jsonBytes)
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
        return "${ThemeStylePackage.QR_PREFIX}$encoded"
    }

    fun decodeFromQr(payload: String): Result<ThemeStylePackage> = runCatching {
        val trimmed = payload.trim()
        require(trimmed.length <= MAX_QR_PAYLOAD_CHARS) {
            "حجم رمز QR يتجاوز الحد المسموح."
        }
        require(trimmed.startsWith(ThemeStylePackage.QR_PREFIX)) {
            "رمز QR لا يخص ثيمات CarMind."
        }
        val b64 = trimmed.removePrefix(ThemeStylePackage.QR_PREFIX)
        val compressed = Base64.getUrlDecoder().decode(b64)
        val jsonBytes = inflate(compressed)
        fromJson(String(jsonBytes, Charsets.UTF_8)).getOrThrow()
    }

    private fun deflate(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream(input.size)
            val buf = ByteArray(1024)
            while (!deflater.finished()) {
                val count = deflater.deflate(buf)
                out.write(buf, 0, count)
            }
            return out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    private fun inflate(input: ByteArray): ByteArray {
        val inflater = Inflater()
        try {
            inflater.setInput(input)
            val out = ByteArrayOutputStream(minOf(input.size * 2, MAX_INFLATED_BYTES))
            val buf = ByteArray(1024)
            var total = 0
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                total += count
                if (total > MAX_INFLATED_BYTES) {
                    throw IllegalArgumentException("البيانات المضغوطة داخل QR تتجاوز الحد الآمن (512 KB).")
                }
                out.write(buf, 0, count)
            }
            return out.toByteArray()
        } finally {
            inflater.end()
        }
    }
}
