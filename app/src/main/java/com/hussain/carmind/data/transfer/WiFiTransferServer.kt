package com.hussain.carmind.data.transfer

import com.hussain.carmind.core.coroutines.DispatcherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface WiFiTransferState {
    data object Inactive : WiFiTransferState
    data class Running(
        val url: String,
        val ipAddress: String,
        val port: Int,
        val interfaceLabel: String,
        val hasNetworkIp: Boolean,
        val remainingSeconds: Int,
        val servedRequests: Int
    ) : WiFiTransferState

    data class Stopped(val reasonArabic: String) : WiFiTransferState
    data class Error(val messageArabic: String) : WiFiTransferState
}

/**
 * Zero-dependency lightweight HTTP/1.1 transfer server built directly on [ServerSocket]
 * executing strictly on [DispatcherProvider.io]. Serves:
 * - `GET /` — Arabic RTL mobile landing portal
 * - `GET /backup.json` — downloadable JSON backup attachment
 * - `GET /passport.html` — printable Car Health Passport HTML page with Print/PDF trigger
 *
 * Auto-stops safely after 10 minutes or immediately on [stop].
 */
class WiFiTransferServer(
    private val dispatcherProvider: DispatcherProvider
) {
    private val serverMutex = Mutex()
    private val clientSemaphore = Semaphore(MAX_CONCURRENT_CLIENTS)
    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)

    private val _state = MutableStateFlow<WiFiTransferState>(WiFiTransferState.Inactive)
    val state: StateFlow<WiFiTransferState> = _state.asStateFlow()

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var acceptJob: Job? = null

    @Volatile
    private var autoStopJob: Job? = null

    @Volatile
    private var vehicleTitle: String = "السيارة"

    @Volatile
    private var backupJsonProvider: () -> String = { "{}" }

    @Volatile
    private var passportHtmlProvider: () -> String = { "" }

    @Volatile
    private var activeUrl: String = ""

    @Volatile
    private var activeIp: String = ""

    @Volatile
    private var activePort: Int = DEFAULT_PORT

    @Volatile
    private var activeIfaceLabel: String = ""

    @Volatile
    private var hasExternalIp: Boolean = false

    @Volatile
    private var servedCount: Int = 0

    fun start(
        vehicleName: String,
        backupJsonProvider: () -> String,
        passportHtmlProvider: () -> String
    ) {
        scope.launch {
            serverMutex.withLock {
                stopLocked(emitStoppedReason = null)

                this@WiFiTransferServer.vehicleTitle = vehicleName.ifBlank { "السيارة" }
                this@WiFiTransferServer.backupJsonProvider = backupJsonProvider
                this@WiFiTransferServer.passportHtmlProvider = passportHtmlProvider
                this@WiFiTransferServer.servedCount = 0

                val socket = openAvailableServerSocket()
                if (socket == null) {
                    _state.value = WiFiTransferState.Error(
                        "تعذّر فتح منفذ الشبكة المحلي؛ تأكد من عدم حظر المنافذ ثم أعد المحاولة."
                    )
                    return@withLock
                }

                val ipResult = resolveLocalIpv4Address()
                val ip = ipResult?.first ?: "127.0.0.1"
                val iface = ipResult?.second ?: "local"
                val hasNet = ipResult != null
                val port = socket.localPort
                val url = "http://$ip:$port"

                serverSocket = socket
                activeIp = ip
                activePort = port
                activeUrl = url
                activeIfaceLabel = iface
                hasExternalIp = hasNet

                _state.value = WiFiTransferState.Running(
                    url = url,
                    ipAddress = ip,
                    port = port,
                    interfaceLabel = iface,
                    hasNetworkIp = hasNet,
                    remainingSeconds = AUTO_STOP_DURATION_SECONDS,
                    servedRequests = 0
                )

                acceptJob = scope.launch {
                    runAcceptLoop(socket)
                }

                autoStopJob = scope.launch {
                    var remaining = AUTO_STOP_DURATION_SECONDS
                    while (isActive && remaining > 0) {
                        delay(1_000L)
                        remaining--
                        val cur = _state.value
                        if (cur is WiFiTransferState.Running) {
                            _state.value = cur.copy(
                                remainingSeconds = remaining,
                                servedRequests = servedCount
                            )
                        }
                    }
                    if (isActive) {
                        serverMutex.withLock {
                            stopLocked(
                                emitStoppedReason = "تم إيقاف خادم النقل تلقائياً بعد 10 دقائق حفاظاً على الأمان."
                            )
                        }
                    }
                }
            }
        }
    }

    fun stop(reasonArabic: String? = null) {
        scope.launch {
            serverMutex.withLock {
                stopLocked(emitStoppedReason = reasonArabic)
            }
        }
    }

    fun release() {
        stopLocked(emitStoppedReason = null)
        scope.cancel()
    }

    private fun stopLocked(emitStoppedReason: String?) {
        autoStopJob?.cancel()
        autoStopJob = null
        acceptJob?.cancel()
        acceptJob = null
        val sock = serverSocket
        serverSocket = null
        runCatching { sock?.close() }
        if (emitStoppedReason != null) {
            _state.value = WiFiTransferState.Stopped(emitStoppedReason)
        } else {
            _state.value = WiFiTransferState.Inactive
        }
    }

    private fun openAvailableServerSocket(): ServerSocket? {
        for (port in CANDIDATE_PORTS) {
            val created = runCatching {
                ServerSocket(port).apply {
                    reuseAddress = true
                }
            }.getOrNull()
            if (created != null) return created
        }
        return runCatching {
            ServerSocket(0).apply { reuseAddress = true }
        }.getOrNull()
    }

    private fun runAcceptLoop(socket: ServerSocket) {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: SocketException) {
                break
            } catch (_: Throwable) {
                if (socket.isClosed) break else continue
            }

            if (!clientSemaphore.tryAcquire()) {
                runCatching { client.close() }
                continue
            }
            scope.launch {
                try {
                    handleClient(client)
                } finally {
                    clientSemaphore.release()
                }
            }
        }
    }

    private fun handleClient(client: Socket) {
        try {
            client.soTimeout = CLIENT_SO_TIMEOUT_MS
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            if (requestLine.length > MAX_REQUEST_LINE_CHARS) {
                writeResponse(
                    socket = client,
                    statusLine = "HTTP/1.1 414 URI Too Long",
                    contentType = "text/plain; charset=utf-8",
                    bodyBytes = "URI Too Long".toByteArray(Charsets.UTF_8)
                )
                return
            }
            // Drain remaining request headers until blank line (strictly bounded)
            var headerLines = 0
            while (headerLines < MAX_HEADER_LINES) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                headerLines++
            }
            if (headerLines >= MAX_HEADER_LINES) {
                writeResponse(
                    socket = client,
                    statusLine = "HTTP/1.1 431 Request Header Fields Too Large",
                    contentType = "text/plain; charset=utf-8",
                    bodyBytes = "Header Too Large".toByteArray(Charsets.UTF_8)
                )
                return
            }

            val parts = requestLine.trim().split(' ')
            val method = parts.getOrNull(0)?.uppercase(Locale.US).orEmpty()
            val rawTarget = parts.getOrNull(1).orEmpty().substringBefore('?')

            if (method != "GET" && method != "HEAD") {
                writeResponse(
                    socket = client,
                    statusLine = "HTTP/1.1 405 Method Not Allowed",
                    contentType = "text/plain; charset=utf-8",
                    bodyBytes = "Method Not Allowed".toByteArray(Charsets.UTF_8)
                )
                return
            }

            when (rawTarget) {
                "/", "/index.html" -> {
                    val html = buildPortalHtml()
                    writeResponse(
                        socket = client,
                        statusLine = "HTTP/1.1 200 OK",
                        contentType = "text/html; charset=utf-8",
                        bodyBytes = if (method == "HEAD") ByteArray(0) else html.toByteArray(Charsets.UTF_8)
                    )
                }

                "/backup.json" -> {
                    val jsonBytes = backupJsonProvider().toByteArray(Charsets.UTF_8)
                    servedCount++
                    emitUpdatedServedCount()
                    writeResponse(
                        socket = client,
                        statusLine = "HTTP/1.1 200 OK",
                        contentType = "application/json; charset=utf-8",
                        bodyBytes = if (method == "HEAD") ByteArray(0) else jsonBytes,
                        extraHeaders = mapOf(
                            "Content-Disposition" to "attachment; filename=\"carmind_backup.json\""
                        )
                    )
                }

                "/passport.html" -> {
                    val htmlBytes = passportHtmlProvider().toByteArray(Charsets.UTF_8)
                    servedCount++
                    emitUpdatedServedCount()
                    writeResponse(
                        socket = client,
                        statusLine = "HTTP/1.1 200 OK",
                        contentType = "text/html; charset=utf-8",
                        bodyBytes = if (method == "HEAD") ByteArray(0) else htmlBytes
                    )
                }

                else -> {
                    writeResponse(
                        socket = client,
                        statusLine = "HTTP/1.1 404 Not Found",
                        contentType = "text/plain; charset=utf-8",
                        bodyBytes = "Not Found".toByteArray(Charsets.UTF_8)
                    )
                }
            }
        } catch (_: SocketTimeoutException) {
            // Browser closed idle connection cleanly
        } catch (_: Throwable) {
            // Ignore malformed socket errors cleanly
        } finally {
            runCatching { client.close() }
        }
    }

    private fun emitUpdatedServedCount() {
        val cur = _state.value
        if (cur is WiFiTransferState.Running) {
            _state.value = cur.copy(servedRequests = servedCount)
        }
    }

    private fun writeResponse(
        socket: Socket,
        statusLine: String,
        contentType: String,
        bodyBytes: ByteArray,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val out = socket.getOutputStream()
        val headerBuilder = StringBuilder()
        headerBuilder.append(statusLine).append("\r\n")
        headerBuilder.append("Content-Type: ").append(contentType).append("\r\n")
        headerBuilder.append("Content-Length: ").append(bodyBytes.size).append("\r\n")
        headerBuilder.append("Cache-Control: no-store, no-cache, must-revalidate\r\n")
        headerBuilder.append("Connection: close\r\n")
        for ((k, v) in extraHeaders) {
            headerBuilder.append(k).append(": ").append(v).append("\r\n")
        }
        headerBuilder.append("\r\n")
        out.write(headerBuilder.toString().toByteArray(Charsets.US_ASCII))
        if (bodyBytes.isNotEmpty()) {
            out.write(bodyBytes)
        }
        out.flush()
    }

    private fun buildPortalHtml(): String {
        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val safeVehicle = vehicleTitle
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        return """
            <!DOCTYPE html>
            <html dir="rtl" lang="ar">
            <head>
                <meta charset="UTF-8" />
                <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                <title>CarMind — النقل السريع عبر Wi-Fi</title>
                <style>
                    * { box-sizing: border-box; }
                    body { margin: 0; padding: 20px; font-family: system-ui, -apple-system, sans-serif; background: #0B0F17; color: #F0F6FC; direction: rtl; }
                    .wrap { max-width: 520px; margin: 16px auto; background: #141B26; border: 1px solid #263244; border-radius: 18px; padding: 22px; }
                    .badge { display: inline-block; background: rgba(16, 185, 129, 0.16); color: #34D399; border: 1px solid rgba(16, 185, 129, 0.45); border-radius: 999px; padding: 4px 12px; font-size: 12px; font-weight: 700; margin-bottom: 10px; }
                    h1 { margin: 0 0 6px 0; font-size: 22px; color: #F8FAFC; }
                    .sub { margin: 0 0 18px 0; font-size: 13px; color: #94A3B8; line-height: 1.6; }
                    .btn { display: block; width: 100%; text-align: center; text-decoration: none; border-radius: 14px; padding: 16px 14px; font-size: 15px; font-weight: 800; margin-bottom: 12px; }
                    .btn-json { background: #10B981; color: #052E16; }
                    .btn-passport { background: #0284C7; color: #F8FAFC; }
                    .foot { margin-top: 14px; padding-top: 12px; border-top: 1px solid #263244; font-size: 12px; color: #64748B; text-align: center; }
                    .ltr { direction: ltr; unicode-bidi: isolate; display: inline-block; }
                </style>
            </head>
            <body>
                <div class="wrap">
                    <div class="badge">CarMind Wi-Fi Transfer • متصل بالسيارة</div>
                    <h1>نقل ملفات CarMind إلى الجوال</h1>
                    <p class="sub">
                        السيارة النشطة: <strong>$safeVehicle</strong><br />
                        اختر الملف المطلوب ليتم تنزيله أو فتحه فوراً على جوالك:
                    </p>
                    <a class="btn btn-json" href="/backup.json" download="carmind_backup.json">
                        ⬇️ تحميل النسخة الاحتياطية الكاملة (carmind_backup.json)
                    </a>
                    <a class="btn btn-passport" href="/passport.html">
                        📄 فتح وحفظ «جواز صحة السيارة» (جاهز للطباعة / PDF)
                    </a>
                    <div class="foot">
                        خادم محلي مباشر بدون إنترنت • <span class="ltr">$nowStr</span>
                    </div>
                </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun resolveLocalIpv4Address(): Pair<String, String>? {
        val candidates = mutableListOf<Triple<Int, String, String>>()
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull()
            ?: return null

        while (interfaces.hasMoreElements()) {
            val netIf = interfaces.nextElement()
            val isUp = runCatching { netIf.isUp }.getOrDefault(false)
            val isLoopback = runCatching { netIf.isLoopback }.getOrDefault(true)
            val isVirtual = runCatching { netIf.isVirtual }.getOrDefault(false)
            if (!isUp || isLoopback || isVirtual) continue

            val name = netIf.name.orEmpty().lowercase(Locale.US)
            val addrs = netIf.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr !is Inet4Address) continue
                val hostAddr = addr.hostAddress ?: continue
                if (addr.isLoopbackAddress || addr.isLinkLocalAddress || hostAddr.startsWith("127.")) continue

                val priority = when {
                    name.startsWith("ap") || name.contains("softap") -> 100
                    name.startsWith("wlan") || name.startsWith("swlan") -> 90
                    name.startsWith("rndis") || name.startsWith("usb") -> 75
                    name.startsWith("eth") -> 70
                    addr.isSiteLocalAddress -> 60
                    else -> 20
                }
                candidates += Triple(priority, hostAddr, netIf.name.orEmpty())
            }
        }

        val best = candidates.maxByOrNull { it.first } ?: return null
        return best.second to best.third
    }

    companion object {
        const val DEFAULT_PORT = 8765
        private val CANDIDATE_PORTS = intArrayOf(8765, 8766, 8767, 8768, 8769, 8770, 8771, 8772, 8775)
        private const val AUTO_STOP_DURATION_SECONDS = 10 * 60
        private const val CLIENT_SO_TIMEOUT_MS = 5_000
        private const val MAX_CONCURRENT_CLIENTS = 8
        private const val MAX_REQUEST_LINE_CHARS = 2048
        private const val MAX_HEADER_LINES = 64
    }
}
