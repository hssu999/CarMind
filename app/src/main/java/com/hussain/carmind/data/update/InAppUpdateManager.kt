package com.hussain.carmind.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.hussain.carmind.core.coroutines.DispatcherProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

data class AppUpdateReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String = "",
    val sha256Checksum: String? = null
)

sealed interface OtaUpdateState {
    data object Idle : OtaUpdateState
    data object Checking : OtaUpdateState
    data class UpToDate(
        val currentVersionCode: Int,
        val currentVersionName: String,
        val checkedAtMillis: Long
    ) : OtaUpdateState

    data class Available(
        val currentVersionCode: Int,
        val currentVersionName: String,
        val release: AppUpdateReleaseInfo
    ) : OtaUpdateState

    data class Downloading(
        val release: AppUpdateReleaseInfo,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : OtaUpdateState

    data class ReadyToInstall(
        val release: AppUpdateReleaseInfo,
        val apkFilePath: String
    ) : OtaUpdateState

    data class Error(
        val messageArabic: String,
        val release: AppUpdateReleaseInfo? = null
    ) : OtaUpdateState
}

sealed interface ApkInstallLaunchResult {
    data object LaunchedInstaller : ApkInstallLaunchResult
    data class NeedsInstallPermission(val settingsIntent: Intent) : ApkInstallLaunchResult
    data class Failed(val messageArabic: String) : ApkInstallLaunchResult
}

/**
 * Pure Android SDK In-App OTA Updater operating exclusively on [DispatcherProvider.io].
 * Supports direct `version.json` URLs, base repository folder URLs, and GitHub Releases repositories.
 */
class InAppUpdateManager(
    context: Context,
    private val dispatcherProvider: DispatcherProvider
) {
    private val appContext = context.applicationContext
    private val managerScope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)

    private val _state = MutableStateFlow<OtaUpdateState>(OtaUpdateState.Idle)
    val state: StateFlow<OtaUpdateState> = _state.asStateFlow()

    private val activeJobRef = AtomicReference<Job?>(null)
    private var lastKnownCurrentVersion: Pair<Int, String> = readInstalledVersionSafely()

    fun installedVersion(): Pair<Int, String> = lastKnownCurrentVersion

    fun checkForUpdate(rawManifestOrRepoUrl: String) {
        val trimmedUrl = rawManifestOrRepoUrl.trim()
        if (trimmedUrl.isBlank()) {
            _state.value = OtaUpdateState.Error("أدخل رابط ملف version.json أو مستودع التحديثات أولاً.")
            return
        }
        if (!isHttpsUrl(trimmedUrl)) {
            _state.value = OtaUpdateState.Error("رابط التحديث غير آمن؛ يجب أن يبدأ بـ https:// فقط.")
            return
        }

        activeJobRef.getAndSet(null)?.cancel()
        val job = managerScope.launch {
            _state.value = OtaUpdateState.Checking
            try {
                val (currentCode, currentName) = readInstalledVersionSafely()
                    .also { lastKnownCurrentVersion = it }

                val release = fetchReleaseManifestOnIo(trimmedUrl)
                coroutineContext.ensureActive()

                if (release.versionCode > currentCode) {
                    _state.value = OtaUpdateState.Available(
                        currentVersionCode = currentCode,
                        currentVersionName = currentName,
                        release = release
                    )
                } else {
                    _state.value = OtaUpdateState.UpToDate(
                        currentVersionCode = currentCode,
                        currentVersionName = currentName,
                        checkedAtMillis = System.currentTimeMillis()
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (e: Exception) {
                _state.value = OtaUpdateState.Error(
                    messageArabic = translateNetworkErrorArabic(e)
                )
            }
        }
        activeJobRef.set(job)
    }

    fun startDownload(release: AppUpdateReleaseInfo) {
        if (release.apkUrl.isBlank()) {
            _state.value = OtaUpdateState.Error(
                messageArabic = "ملف version.json لا يحتوي على رابط apkUrl صالح.",
                release = release
            )
            return
        }
        if (!isHttpsUrl(release.apkUrl)) {
            _state.value = OtaUpdateState.Error(
                messageArabic = "رابط تحميل التحديث غير آمن؛ يجب أن يستخدم https:// فقط.",
                release = release
            )
            return
        }
        val expectedSha256 = release.sha256Checksum?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
        if (expectedSha256 != null && !isValidSha256Hex(expectedSha256)) {
            _state.value = OtaUpdateState.Error(
                messageArabic = "بصمة SHA-256 في ملف التحديث غير صالحة.",
                release = release
            )
            return
        }

        activeJobRef.getAndSet(null)?.cancel()
        val job = managerScope.launch {
            var tempFile: File? = null
            try {
                _state.value = OtaUpdateState.Downloading(
                    release = release,
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    totalBytes = -1L
                )

                val updatesDir = resolveUpdatesDir()
                cleanOldApkFiles(updatesDir)
                tempFile = File(updatesDir, "carmind_update.tmp")
                if (tempFile.exists()) {
                    tempFile.delete()
                }

                val safeName = release.versionName
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .ifBlank { release.versionCode.toString() }
                val finalApk = File(updatesDir, "CarMind-v$safeName.apk")
                if (finalApk.exists()) {
                    finalApk.delete()
                }

                val actualSha256 = downloadApkToFileOnIo(
                    apkUrl = release.apkUrl,
                    targetTempFile = tempFile,
                    release = release
                )
                coroutineContext.ensureActive()

                if (!tempFile.exists() || tempFile.length() <= 0L) {
                    throw IOException("Downloaded APK file is empty")
                }

                // 1. Optional SHA-256 checksum integrity check (constant-time byte comparison)
                if (expectedSha256 != null && !sha256MatchesConstantTime(actualSha256, expectedSha256)) {
                    throw SecurityException("فشل التحقق من بصمة SHA-256 لملف التحديث — تم إلغاء التثبيت حمايةً لجهازك.")
                }

                // 2. Mandatory APK package name, anti-downgrade, and signing certificate check
                val (currentCode, _) = readInstalledVersionSafely()
                val verificationError = ApkSignatureVerifier.verifyDownloadedApk(
                    context = appContext,
                    apkFile = tempFile,
                    minVersionCode = currentCode.toLong()
                )
                if (verificationError != null) {
                    throw SecurityException(verificationError)
                }

                if (!tempFile.renameTo(finalApk)) {
                    tempFile.copyTo(finalApk, overwrite = true)
                    tempFile.delete()
                }

                _state.value = OtaUpdateState.ReadyToInstall(
                    release = release,
                    apkFilePath = finalApk.absolutePath
                )
            } catch (cancel: CancellationException) {
                runCatching { tempFile?.delete() }
                val (curCode, curName) = lastKnownCurrentVersion
                _state.value = OtaUpdateState.Available(
                    currentVersionCode = curCode,
                    currentVersionName = curName,
                    release = release
                )
                throw cancel
            } catch (e: Exception) {
                runCatching { tempFile?.delete() }
                _state.value = OtaUpdateState.Error(
                    messageArabic = translateNetworkErrorArabic(e),
                    release = release
                )
            }
        }
        activeJobRef.set(job)
    }

    fun cancelActiveOperation() {
        val currentState = _state.value
        activeJobRef.getAndSet(null)?.cancel()
        when (currentState) {
            is OtaUpdateState.Downloading -> {
                val (curCode, curName) = lastKnownCurrentVersion
                _state.value = OtaUpdateState.Available(
                    currentVersionCode = curCode,
                    currentVersionName = curName,
                    release = currentState.release
                )
            }
            is OtaUpdateState.Checking -> _state.value = OtaUpdateState.Idle
            else -> Unit
        }
    }

    fun dismissError() {
        val current = _state.value
        if (current is OtaUpdateState.Error) {
            val rel = current.release
            _state.value = if (rel != null) {
                val (curCode, curName) = lastKnownCurrentVersion
                OtaUpdateState.Available(curCode, curName, rel)
            } else {
                OtaUpdateState.Idle
            }
        }
    }

    fun release() {
        activeJobRef.getAndSet(null)?.cancel()
        managerScope.cancel()
    }

    private suspend fun fetchReleaseManifestOnIo(inputUrl: String): AppUpdateReleaseInfo =
        withContext(dispatcherProvider.io) {
            val normalizedInput = inputUrl.trim()
            val githubMatch = GITHUB_REPO_REGEX.find(normalizedInput)
            if (githubMatch != null && !normalizedInput.endsWith(".json", ignoreCase = true)) {
                val owner = githubMatch.groupValues[1]
                val repo = githubMatch.groupValues[2].removeSuffix(".git")
                return@withContext fetchFromGitHubLatestRelease(owner, repo)
            }

            val manifestUrl = resolveManifestJsonUrl(normalizedInput)
            val body = httpGetString(manifestUrl, acceptHeader = "application/json, text/plain")
            parseVersionJson(body, baseManifestUrl = manifestUrl)
        }

    private suspend fun fetchFromGitHubLatestRelease(
        owner: String,
        repo: String
    ): AppUpdateReleaseInfo = withContext(dispatcherProvider.io) {
        val apiUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val releaseJsonStr = httpGetString(
            apiUrl,
            acceptHeader = "application/vnd.github+json"
        )
        val releaseObj = JSONObject(releaseJsonStr)
        val assets = releaseObj.optJSONArray("assets")

        // Prefer a version.json release asset if uploaded alongside app-release.apk
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name", "")
                if (assetName.equals("version.json", ignoreCase = true)) {
                    val downloadUrl = asset.optString("browser_download_url", "").trim()
                    if (downloadUrl.isNotBlank()) {
                        val manifestStr = httpGetString(downloadUrl, "application/json, text/plain")
                        return@withContext parseVersionJson(manifestStr, baseManifestUrl = downloadUrl)
                    }
                }
            }
        }

        // Otherwise inspect release APK asset + release tag/body metadata
        var apkDownloadUrl = ""
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name", "")
                if (assetName.endsWith(".apk", ignoreCase = true)) {
                    apkDownloadUrl = asset.optString("browser_download_url", "").trim()
                    break
                }
            }
        }
        val tagName = releaseObj.optString("tag_name", "").trim()
        val notes = releaseObj.optString("body", "").trim()
        val codeFromBody = Regex("versionCode\\s*[:=]\\s*(\\d+)", RegexOption.IGNORE_CASE)
            .find(notes)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
        val versionCode = codeFromBody
            ?: inferVersionCodeFromTag(tagName)
            ?: throw IOException("تعذّر قراءة versionCode من مستودع GitHub.")
        val versionName = tagName.removePrefix("v").removePrefix("V").ifBlank { versionCode.toString() }

        AppUpdateReleaseInfo(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkDownloadUrl,
            releaseNotes = notes
        )
    }

    private fun parseVersionJson(
        rawJson: String,
        baseManifestUrl: String
    ): AppUpdateReleaseInfo = parseVersionJsonManifest(rawJson, baseManifestUrl)

    private suspend fun downloadApkToFileOnIo(
        apkUrl: String,
        targetTempFile: File,
        release: AppUpdateReleaseInfo
    ): String = withContext(dispatcherProvider.io) {
        val conn = openConnectionWithRedirects(
            initialUrl = apkUrl,
            acceptHeader = "application/vnd.android.package-archive, application/octet-stream, */*",
            connectTimeoutMs = APK_CONNECT_TIMEOUT_MS,
            readTimeoutMs = APK_READ_TIMEOUT_MS
        )
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code أثناء تحميل ملف التحديث.")
            }

            val totalBytes = conn.contentLengthLong
            if (totalBytes > MAX_APK_BYTES) {
                throw IOException("حجم ملف التحديث يتجاوز الحد الأقصى المسموح (250 MB).")
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastReportedPct = -1
            var lastReportMs = 0L

            conn.inputStream.use { input ->
                FileOutputStream(targetTempFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw IOException("حجم ملف التحديث يتجاوز الحد الأقصى المسموح (250 MB).")
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)

                        val pct = if (totalBytes > 0L) {
                            ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        val now = System.currentTimeMillis()
                        if (pct != lastReportedPct && (now - lastReportMs >= 120L || pct == 100)) {
                            lastReportedPct = pct
                            lastReportMs = now
                            _state.value = OtaUpdateState.Downloading(
                                release = release,
                                progressPercent = pct,
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes
                            )
                        }
                    }
                    output.flush()
                }
            }
            digest.digest().toHexLower()
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun httpGetString(
        url: String,
        acceptHeader: String
    ): String = withContext(dispatcherProvider.io) {
        val conn = openConnectionWithRedirects(
            initialUrl = url,
            acceptHeader = acceptHeader,
            connectTimeoutMs = MANIFEST_TIMEOUT_MS,
            readTimeoutMs = MANIFEST_TIMEOUT_MS
        )
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code من الخادم.")
            }
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > MAX_MANIFEST_BYTES) {
                        throw IOException("حجم ملف version.json يتجاوز الحد الأقصى المسموح (512 KB).")
                    }
                    out.write(buf, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnectionWithRedirects(
        initialUrl: String,
        acceptHeader: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            if (!isHttpsUrl(currentUrl)) {
                throw SecurityException("تم رفض الاتصال غير المشفّر؛ يُسمح بروابط https:// فقط.")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("User-Agent", "CarMind-Updater/1.6 (Android)")
            }
            val code = conn.responseCode
            if (code in REDIRECT_STATUS_CODES) {
                val location = conn.getHeaderField("Location")?.trim().orEmpty()
                conn.disconnect()
                if (location.isBlank()) {
                    throw IOException("إعادة توجيه HTTP غير مكتملة من الخادم.")
                }
                val resolved = URI(currentUrl).resolve(location).toString()
                if (!isHttpsUrl(resolved)) {
                    throw SecurityException("تم حظر إعادة التوجيه إلى رابط HTTP غير مشفّر.")
                }
                currentUrl = resolved
            } else {
                return conn
            }
        }
        throw IOException("تم تجاوز الحد الأقصى لإعادة التوجيه أثناء الاتصال بالخادم.")
    }

    private fun resolveUpdatesDir(): File {
        val externalDir = runCatching { appContext.getExternalFilesDir("updates") }.getOrNull()
        val chosen = externalDir ?: File(appContext.cacheDir, "updates")
        if (!chosen.exists()) {
            chosen.mkdirs()
        }
        return chosen
    }

    private fun cleanOldApkFiles(dir: File) {
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".apk", ignoreCase = true) ||
                        file.name.endsWith(".tmp", ignoreCase = true))
                ) {
                    file.delete()
                }
            }
        }
    }

    private fun resolveManifestJsonUrl(url: String): String {
        val pathOnly = url.substringBefore('?').substringBefore('#')
        if (pathOnly.endsWith(".json", ignoreCase = true)) return url
        return if (url.endsWith("/")) "${url}version.json" else "$url/version.json"
    }

    private fun inferVersionCodeFromTag(tag: String): Int? {
        val cleaned = tag.trim().removePrefix("v").removePrefix("V")
        val parts = cleaned.split('.').mapNotNull { it.toIntOrNull() }
        if (parts.isEmpty()) return null
        return when (parts.size) {
            1 -> parts[0]
            2 -> parts[0] * 10 + parts[1]
            else -> parts[0] * 100 + parts[1] * 10 + parts[2]
        }
    }

    private fun readInstalledVersionSafely(): Pair<Int, String> = runCatching {
        val pm = appContext.packageManager
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(appContext.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(appContext.packageName, 0)
        }
        val code = PackageInfoCompat.getLongVersionCode(pkgInfo).toInt()
        val name = pkgInfo.versionName ?: code.toString()
        code to name
    }.getOrDefault(1 to "1.0")

    private fun translateNetworkErrorArabic(error: Throwable): String {
        val raw = error.message?.trim().orEmpty()
        return when {
            raw.contains("HTTP ") || raw.contains("version") || raw.contains("apkUrl") -> raw
            error is java.net.UnknownHostException -> "تعذّر الوصول إلى الخادم؛ تحقق من اتصال الإنترنت أو الرابط."
            error is java.net.SocketTimeoutException -> "انتهت مهلة الاتصال بخادم التحديثات."
            error is javax.net.ssl.SSLException -> "تعذّر التحقق من شهادة الأمان (HTTPS) للرابط."
            raw.isNotBlank() -> "تعذّر فحص/تحميل التحديث: $raw"
            else -> "حدث خطأ غير متوقع أثناء التحديث."
        }
    }

    companion object {
        private const val MANIFEST_TIMEOUT_MS = 15_000
        private const val APK_CONNECT_TIMEOUT_MS = 15_000
        private const val APK_READ_TIMEOUT_MS = 30_000
        private const val MAX_REDIRECTS = 6
        private const val MAX_MANIFEST_BYTES = 512 * 1024
        private const val MAX_APK_BYTES = 250L * 1024 * 1024
        private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)
        private val SHA256_HEX_REGEX = Regex("^[0-9a-f]{64}$")
        private val GITHUB_REPO_REGEX = Regex(
            "^https://(?:www\\.)?github\\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+?)(?:/releases.*|/tree.*|\\.git|/)?$",
            RegexOption.IGNORE_CASE
        )

        fun isHttpsUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return false
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
            val scheme = uri.scheme?.lowercase(Locale.US)
            val host = uri.host
            return scheme == "https" && !host.isNullOrBlank()
        }

        fun isValidSha256Hex(raw: String): Boolean =
            SHA256_HEX_REGEX.matches(raw.trim().lowercase(Locale.US))

        fun sha256MatchesConstantTime(actualHex: String, expectedHex: String): Boolean {
            val a = actualHex.trim().lowercase(Locale.US).toByteArray(Charsets.US_ASCII)
            val e = expectedHex.trim().lowercase(Locale.US).toByteArray(Charsets.US_ASCII)
            return a.size == e.size && MessageDigest.isEqual(a, e)
        }

        fun computeSha256Hex(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buf = ByteArray(8 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    digest.update(buf, 0, read)
                }
            }
            return digest.digest().toHexLower()
        }

        fun parseVersionJsonManifest(
            rawJson: String,
            baseManifestUrl: String
        ): AppUpdateReleaseInfo {
            val json = JSONObject(rawJson)
            val versionCode = when {
                json.has("versionCode") -> json.optInt("versionCode", -1)
                json.has("version_code") -> json.optInt("version_code", -1)
                else -> -1
            }
            if (versionCode <= 0) {
                throw IOException("حقل versionCode غير موجود أو غير صالح في version.json.")
            }

            val versionName = json.optString("versionName", "")
                .ifBlank { json.optString("version_name", "") }
                .ifBlank { versionCode.toString() }
                .trim()
                .take(48)

            val rawApkUrl = json.optString("apkUrl", "")
                .ifBlank { json.optString("apk_url", "") }
                .ifBlank { json.optString("downloadUrl", "") }
                .ifBlank { json.optString("download_url", "") }
                .ifBlank { json.optString("url", "") }
                .trim()

            val resolvedApkUrl = if (rawApkUrl.isNotBlank()) {
                runCatching { URI(baseManifestUrl).resolve(rawApkUrl).toString() }.getOrDefault(rawApkUrl)
            } else {
                ""
            }
            if (resolvedApkUrl.isNotBlank() && !isHttpsUrl(resolvedApkUrl)) {
                throw SecurityException("رابط apkUrl في version.json غير آمن؛ يجب أن يبدأ بـ https:// فقط.")
            }

            val rawChecksum = json.optString("sha256", "")
                .ifBlank { json.optString("apkSha256", "") }
                .ifBlank { json.optString("apk_sha256", "") }
                .ifBlank { json.optString("sha256Checksum", "") }
                .trim()
                .lowercase(Locale.US)
            val normalizedChecksum = if (rawChecksum.isNotEmpty()) {
                if (!isValidSha256Hex(rawChecksum)) {
                    throw IOException("صيغة بصمة sha256 في version.json غير صالحة (يجب أن تكون 64 رمزاً سداسياً).")
                }
                rawChecksum
            } else {
                null
            }

            val notes = json.optString("releaseNotes", "")
                .ifBlank { json.optString("release_notes", "") }
                .ifBlank { json.optString("notes", "") }
                .ifBlank { json.optString("changelog", "") }
                .trim()
                .take(4_000)

            return AppUpdateReleaseInfo(
                versionCode = versionCode,
                versionName = versionName,
                apkUrl = resolvedApkUrl,
                releaseNotes = notes,
                sha256Checksum = normalizedChecksum
            )
        }
    }
}

private fun ByteArray.toHexLower(): String {
    val hexChars = "0123456789abcdef"
    val out = CharArray(size * 2)
    for (i in indices) {
        val v = this[i].toInt() and 0xFF
        out[i * 2] = hexChars[v ushr 4]
        out[i * 2 + 1] = hexChars[v and 0x0F]
    }
    return String(out)
}

/**
 * Verifies downloaded APK package identity, anti-downgrade versionCode, and signing certificate
 * SHA-256 match against the currently installed CarMind app before handing off to the installer.
 */
object ApkSignatureVerifier {

    fun verifyDownloadedApk(
        context: Context,
        apkFile: File,
        minVersionCode: Long
    ): String? {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            return "ملف التحديث غير موجود أو فارغ."
        }
        val pm = context.packageManager
        val installedDigests = readInstalledSignerDigests(pm, context.packageName)
        if (installedDigests.isEmpty()) {
            return "تعذّر قراءة شهادة توقيع النسخة المثبّتة للتحقق من التحديث."
        }

        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull() ?: return "ملف التحديث تالف أو ليس حزمة Android APK صالحة."

        if (archiveInfo.packageName != context.packageName) {
            return "معرّف الحزمة داخل ملف التحديث لا يطابق CarMind — تم الحظر لأسباب أمنية."
        }

        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        if (archiveVersionCode < minVersionCode) {
            return "تم رفض التحديث لأنه أقدم من الإصدار المثبّت حالياً (حماية من التراجع)."
        }

        val archiveDigests = extractSignerDigests(archiveInfo)
        if (archiveDigests.isEmpty()) {
            return "ملف التحديث لا يحتوي على شهادة توقيع صالحة."
        }
        val matched = archiveDigests.any { it in installedDigests }
        if (!matched) {
            return "شهادة توقيع التحديث لا تطابق توقيع التطبيق الأصلي — تم رفض التثبيت!"
        }
        return null
    }

    private fun readInstalledSignerDigests(pm: PackageManager, packageName: String): Set<String> =
        runCatching {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
            extractSignerDigests(pkgInfo)
        }.getOrDefault(emptySet())

    private fun extractSignerDigests(pkgInfo: android.content.pm.PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures
        } ?: return emptySet()

        return signatures.mapNotNull { sig ->
            runCatching {
                MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).toHexLower()
            }.getOrNull()
        }.toSet()
    }
}

/**
 * Stateless UI-boundary helper for launching the Android Package Installer safely via [FileProvider]
 * and handling Android 8+ `canRequestPackageInstalls()` permission checks without crashes.
 */
object InAppUpdateInstaller {

    fun canRequestPackageInstalls(context: Context): Boolean {
        return runCatching { context.packageManager.canRequestPackageInstalls() }
            .getOrDefault(false)
    }

    fun buildUnknownSourcesSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun launchApkInstall(context: Context, apkFilePath: String): ApkInstallLaunchResult {
        val apkFile = File(apkFilePath)
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ApkInstallLaunchResult.Failed("ملف التحديث المحمّل غير موجود؛ أعد المحاولة.")
        }

        // Strict path containment check inside app updates directories
        val allowedRoots = listOfNotNull(
            runCatching { context.getExternalFilesDir("updates")?.canonicalPath }.getOrNull(),
            runCatching { File(context.cacheDir, "updates").canonicalPath }.getOrNull()
        )
        val canonicalApkPath = runCatching { apkFile.canonicalPath }.getOrNull()
        if (canonicalApkPath == null || allowedRoots.none { root ->
                canonicalApkPath.startsWith(root + File.separator)
            }
        ) {
            return ApkInstallLaunchResult.Failed("مسار ملف التحديث غير موثوق؛ أعد تحميل التحديث.")
        }

        // Re-verify package identity and signing certificate right before launching installer
        val verifyErr = ApkSignatureVerifier.verifyDownloadedApk(
            context = context,
            apkFile = apkFile,
            minVersionCode = 0L
        )
        if (verifyErr != null) {
            return ApkInstallLaunchResult.Failed(verifyErr)
        }

        if (!canRequestPackageInstalls(context)) {
            return ApkInstallLaunchResult.NeedsInstallPermission(
                buildUnknownSourcesSettingsIntent(context)
            )
        }

        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApkInstallLaunchResult.LaunchedInstaller
        }.getOrElse { err ->
            ApkInstallLaunchResult.Failed(
                "تعذّر فتح مثبّت التطبيقات: ${err.localizedMessage ?: err.javaClass.simpleName}"
            )
        }
    }
}
