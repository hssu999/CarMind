package com.hussain.carmind

import com.hussain.carmind.data.dashboard.DashboardConfigJsonSerializer
import com.hussain.carmind.data.dashboard.ThemeStylePackage
import com.hussain.carmind.data.dashboard.ThemeStyleShareCodec
import com.hussain.carmind.data.obd.PidFormulaEvaluator
import com.hussain.carmind.data.preferences.CarMindBackupSerializer
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.update.InAppUpdateManager
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetStyle
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.zip.Deflater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SecurityHardeningTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // =========================================================================
    // 1. PidFormulaEvaluator hardening
    // =========================================================================

    @Test
    fun `pid formula evaluator accepts valid formulas and computes accurately`() {
        assertNull(PidFormulaEvaluator.validate("A-40"))
        assertEquals(50f, PidFormulaEvaluator.evaluate("A-40", listOf(90)))
        assertNull(PidFormulaEvaluator.validate("((A*256)+B)/16"))
        assertEquals(16f, PidFormulaEvaluator.evaluate("((A*256)+B)/16", listOf(1, 0)))
        assertNull(PidFormulaEvaluator.validate("C-43"))
        assertEquals(57f, PidFormulaEvaluator.evaluate("C-43", listOf(0, 0, 100)))
    }

    @Test
    fun `pid formula evaluator rejects excessive length and deep nesting safely`() {
        val longFormula = "A+" + "1+".repeat(150) + "1"
        assertNotNull(PidFormulaEvaluator.validate(longFormula))
        assertNull(PidFormulaEvaluator.evaluate(longFormula, listOf(10)))

        val deepParens = "(".repeat(200) + "A" + ")".repeat(200)
        assertNotNull(PidFormulaEvaluator.validate(deepParens))
        assertNull(PidFormulaEvaluator.evaluate(deepParens, listOf(10)))

        val deepUnary = "-".repeat(200) + "A"
        assertNotNull(PidFormulaEvaluator.validate(deepUnary))
        assertNull(PidFormulaEvaluator.evaluate(deepUnary, listOf(10)))
    }

    @Test
    fun `pid formula evaluator rejects disallowed chars, division by zero, and float overflow`() {
        assertNotNull(PidFormulaEvaluator.validate("A; DROP TABLE"))
        assertNull(PidFormulaEvaluator.evaluate("A;1", listOf(10)))
        assertNull(PidFormulaEvaluator.evaluate("A/0", listOf(10)))

        val hugeOverflow = "99999999999999999999*99999999999999999999"
        assertNull(PidFormulaEvaluator.evaluate(hugeOverflow, listOf(10)))
    }

    // =========================================================================
    // 2. ThemeStyleShareCodec & DashboardConfigJsonSerializer limits
    // =========================================================================

    @Test
    fun `theme share codec round trips valid package and rejects oversized json`() {
        val pkg = ThemeStylePackage(
            packageName = "ليلي فاخر",
            selectedThemeId = "midnight_cyan"
        )
        val json = ThemeStyleShareCodec.toJson(pkg)
        val parsed = ThemeStyleShareCodec.fromJsonOrQrString(json).getOrThrow()
        assertEquals("ليلي فاخر", parsed.packageName)
        assertEquals("midnight_cyan", parsed.selectedThemeId)

        val qr = ThemeStyleShareCodec.encodeForQr(pkg)
        val fromQr = ThemeStyleShareCodec.fromJsonOrQrString(qr).getOrThrow()
        assertEquals("ليلي فاخر", fromQr.packageName)

        val oversized = "{\"schema\":\"carmind_style_v1\",\"name\":\"" +
            "a".repeat(ThemeStyleShareCodec.MAX_RAW_JSON_BYTES + 1024) + "\"}"
        assertTrue(ThemeStyleShareCodec.fromJson(oversized).isFailure)
    }

    @Test
    fun `theme share codec blocks qr zip bomb safely without OOM`() {
        val rawHuge = ("{\"schema\":\"carmind_style_v1\",\"name\":\"" +
            "A".repeat(700_000) + "\"}").toByteArray(Charsets.UTF_8)
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(rawHuge)
        deflater.finish()
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            baos.write(buf, 0, n)
        }
        deflater.end()
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(baos.toByteArray())
        val payload = "${ThemeStylePackage.QR_PREFIX}$b64"
        assertTrue(payload.length < ThemeStyleShareCodec.MAX_QR_PAYLOAD_CHARS)
        assertTrue(ThemeStyleShareCodec.decodeFromQr(payload).isFailure)
    }

    @Test
    fun `dashboard config serializer clamps invalid min max and caps widgets`() {
        val manyWidgets = (1..90).joinToString(",") { i ->
            """{"id":"w$i","sensorId":"rpm","style":{"minValue":200,"maxValue":100,"calibrationOffset":1e309,"cornerRadiusDp":999}}"""
        }
        val raw = """
            {
              "version": 1,
              "activePageId": "p1",
              "pages": [
                {
                  "id": "p1",
                  "title": "${"X".repeat(120)}",
                  "widgets": [$manyWidgets]
                }
              ]
            }
        """.trimIndent()
        val config = DashboardConfigJsonSerializer.fromJson(raw)
        assertNotNull(config)
        val page = config!!.pages.first()
        assertEquals(64, page.widgets.size)
        assertEquals(80, page.title.length)
        val firstStyle = page.widgets.first().style
        assertTrue(firstStyle.maxValue > firstStyle.minValue)
        assertTrue(firstStyle.calibrationOffset.isFinite())
        assertEquals(36, firstStyle.cornerRadiusDp)
    }

    @Test
    fun `dashboard config serializer preserves valid config round trip`() {
        val valid = DashboardConfig(
            activePageId = "main",
            pages = listOf(
                DashboardPage(
                    id = "main",
                    title = "الرئيسية",
                    widgets = listOf(WidgetConfig(id = "rpm1", sensorId = "rpm", style = WidgetStyle()))
                )
            )
        )
        val json = DashboardConfigJsonSerializer.toJson(valid)
        val decoded = DashboardConfigJsonSerializer.fromJson(json)
        assertNotNull(decoded)
        assertEquals("main", decoded!!.activePageId)
        assertEquals(1, decoded.pages.first().widgets.size)
    }

    // =========================================================================
    // 3. CarMindBackupSerializer hardening
    // =========================================================================

    @Test
    fun `backup serializer rejects oversized payload and strips insecure update url`() {
        val current = CarMindPreferences(updateManifestUrl = "https://example.com/version.json")
        val oversized = "{\"app\":\"CarMind\",\"pad\":\"" +
            "a".repeat(CarMindBackupSerializer.MAX_BACKUP_JSON_CHARS + 100) + "\"}"
        assertTrue(CarMindBackupSerializer.parseBackupJson(oversized, current).isFailure)

        val insecureBackup = """
            {
              "app": "CarMind",
              "preferences": {
                "vehicleName": "كامري",
                "updateManifestUrl": "http://evil.example.com/version.json"
              }
            }
        """.trimIndent()
        val parsed = CarMindBackupSerializer.parseBackupJson(insecureBackup, current).getOrThrow()
        assertEquals("كامري", parsed.preferences.vehicleName)
        assertEquals("https://example.com/version.json", parsed.preferences.updateManifestUrl)
    }

    // =========================================================================
    // 4. InAppUpdateManager HTTPS & SHA-256 verification
    // =========================================================================

    @Test
    fun `ota updater enforces https urls only`() {
        assertTrue(InAppUpdateManager.isHttpsUrl("https://github.com/hssu999/CarMind/releases/latest"))
        assertFalse(InAppUpdateManager.isHttpsUrl("http://github.com/hssu999/CarMind/releases/latest"))
        assertFalse(InAppUpdateManager.isHttpsUrl("ftp://example.com/app.apk"))
        assertFalse(InAppUpdateManager.isHttpsUrl("javascript:alert(1)"))
        assertFalse(InAppUpdateManager.isHttpsUrl(""))
        assertFalse(InAppUpdateManager.isHttpsUrl("https://"))
    }

    @Test
    fun `ota updater parses sha256 checksum and rejects insecure apkUrl or bad checksum`() {
        val validHash = "a".repeat(64)
        val validJson = """
            {
              "versionCode": 9,
              "versionName": "1.8",
              "apkUrl": "https://example.com/CarMind-v1.8.apk",
              "sha256": "$validHash",
              "changelog": "تحديث أمني"
            }
        """.trimIndent()
        val release = InAppUpdateManager.parseVersionJsonManifest(
            validJson,
            "https://example.com/version.json"
        )
        assertEquals(9, release.versionCode)
        assertEquals(validHash, release.sha256Checksum)

        val httpApkJson = """
            {
              "versionCode": 9,
              "versionName": "1.8",
              "apkUrl": "http://example.com/CarMind-v1.8.apk"
            }
        """.trimIndent()
        val httpFailed = runCatching {
            InAppUpdateManager.parseVersionJsonManifest(httpApkJson, "https://example.com/version.json")
        }
        assertTrue(httpFailed.isFailure)

        val badHashJson = """
            {
              "versionCode": 9,
              "versionName": "1.8",
              "apkUrl": "https://example.com/CarMind-v1.8.apk",
              "sha256": "not-a-valid-sha256"
            }
        """.trimIndent()
        val badHashFailed = runCatching {
            InAppUpdateManager.parseVersionJsonManifest(badHashJson, "https://example.com/version.json")
        }
        assertTrue(badHashFailed.isFailure)
    }

    @Test
    fun `ota sha256 computation detects tampered bytes`() {
        val file = File(tempFolder.newFolder(), "sample.apk")
        file.writeBytes("CarMind-Valid-APK-Bytes".toByteArray(Charsets.UTF_8))
        val expected = InAppUpdateManager.computeSha256Hex(file)
        assertTrue(InAppUpdateManager.isValidSha256Hex(expected))
        assertTrue(InAppUpdateManager.sha256MatchesConstantTime(expected, expected.uppercase()))

        file.writeBytes("CarMind-Tampered-APK-Bytes".toByteArray(Charsets.UTF_8))
        val actual = InAppUpdateManager.computeSha256Hex(file)
        assertFalse(InAppUpdateManager.sha256MatchesConstantTime(actual, expected))
    }
}
