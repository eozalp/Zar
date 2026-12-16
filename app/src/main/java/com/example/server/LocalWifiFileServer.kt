package com.example.server

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.example.system.SafFileItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicInteger

@Immutable
data class LocalShareSession(
    val isRunning: Boolean = false,
    val useHttps: Boolean = true,
    val title: String = "",
    val shortUrl: String = "",
    val lanIp: String = "",
    val port: Int = 8443,
    val slug: String = "",
    val pin: String? = null,
    val files: List<SafFileItem> = emptyList(),
    val requestCount: Int = 0,
    val qrBitmap: ImageBitmap? = null,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class LocalWifiFileServer(private val context: Context) {

    private val clientDispatcher = Dispatchers.IO.limitedParallelism(6)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var idleWatchdogJob: Job? = null
    private val requestsCounter = AtomicInteger(0)

    companion object {
        // Automatically shut down forgotten local Wi-Fi share sessions after 15 minutes of zero requests
        private const val IDLE_AUTO_STOP_MS = 15L * 60_000L
        private const val STREAM_BUFFER_BYTES = 32 * 1024
    }

    private val _session = MutableStateFlow(LocalShareSession())
    val session: StateFlow<LocalShareSession> = _session.asStateFlow()

    fun start(
        title: String,
        files: List<SafFileItem>,
        useHttps: Boolean = true,
        requirePin: Boolean = false
    ) {
        stop()
        if (files.isEmpty()) {
            _session.value = LocalShareSession(
                isRunning = false,
                errorMessage = "Paylaşılacak dosya bulunamadı. Önce .d.bağla ile bir klasör bağlayın."
            )
            return
        }

        val slug = randomSlug()
        val pin = if (requirePin) (1000 + SecureRandom().nextInt(9000)).toString() else null
        requestsCounter.set(0)

        scope.launch {
            val lanIp = findLocalIpv4()
            var actualHttps = useHttps
            var socket: ServerSocket? = null
            val preferredPorts = if (useHttps) listOf(8443, 8444, 9443, 0) else listOf(8080, 8081, 8888, 0)

            if (useHttps) {
                val sslRes = SelfSignedTlsHelper.createSslContext(lanIp)
                if (sslRes.isSuccess) {
                    val factory = sslRes.getOrThrow().serverSocketFactory
                    for (p in preferredPorts) {
                        socket = runCatching {
                            factory.createServerSocket(p).apply { reuseAddress = true }
                        }.getOrNull()
                        if (socket != null) break
                    }
                } else {
                    actualHttps = false
                }
            }

            if (socket == null) {
                actualHttps = false
                for (p in listOf(8080, 8081, 8888, 0)) {
                    socket = runCatching {
                        ServerSocket(p).apply { reuseAddress = true }
                    }.getOrNull()
                    if (socket != null) break
                }
            }

            if (socket == null) {
                _session.value = LocalShareSession(
                    isRunning = false,
                    errorMessage = "Yerel Wi-Fi sunucu portu açılamadı."
                )
                return@launch
            }

            serverSocket = socket
            val boundPort = socket.localPort
            val scheme = if (actualHttps) "https" else "http"
            val shortUrl = "$scheme://$lanIp:$boundPort/$slug"
            val qr = QrCodeGenerator.generate(shortUrl)

            _session.value = LocalShareSession(
                isRunning = true,
                useHttps = actualHttps,
                title = title,
                shortUrl = shortUrl,
                lanIp = lanIp,
                port = boundPort,
                slug = slug,
                pin = pin,
                files = files,
                requestCount = 0,
                qrBitmap = qr
            )

            resetIdleWatchdog()

            acceptJob = launch {
                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    resetIdleWatchdog()
                    launch(clientDispatcher) { handleClient(client, slug, pin, title, files) }
                }
            }
        }
    }

    private fun resetIdleWatchdog() {
        idleWatchdogJob?.cancel()
        idleWatchdogJob = scope.launch {
            delay(IDLE_AUTO_STOP_MS)
            if (_session.value.isRunning) {
                stop()
            }
        }
    }

    fun toggleProtocol() {
        val current = _session.value
        if (!current.isRunning) return
        start(
            title = current.title,
            files = current.files,
            useHttps = !current.useHttps,
            requirePin = current.pin != null
        )
    }

    fun stop() {
        idleWatchdogJob?.cancel()
        idleWatchdogJob = null
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _session.value = LocalShareSession(isRunning = false)
    }

    fun destroy() {
        stop()
        scope.cancel()
    }

    private fun handleClient(
        socket: Socket,
        slug: String,
        pin: String?,
        title: String,
        files: List<SafFileItem>
    ) {
        socket.use { client ->
            client.soTimeout = 15_000
            runCatching {
                val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                val requestLine = reader.readLine() ?: return
                // Drain HTTP headers
                while (true) {
                    val line = reader.readLine()
                    if (line.isNullOrEmpty()) break
                }

                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val fullPath = parts[1]
                val pathOnly = fullPath.substringBefore('?')
                val queryPart = fullPath.substringAfter('?', "")
                val queryParams = queryPart.split("&").mapNotNull { kv ->
                    val eq = kv.indexOf('=')
                    if (eq > 0) kv.substring(0, eq) to kv.substring(eq + 1) else null
                }.toMap()

                val out = BufferedOutputStream(client.getOutputStream(), STREAM_BUFFER_BYTES)
                val reqCount = requestsCounter.incrementAndGet()
                _session.value = _session.value.copy(requestCount = reqCount)

                // Validate slug prefix
                val cleanPath = pathOnly.trimEnd('/')
                if (cleanPath != "/$slug" && !cleanPath.startsWith("/$slug/")) {
                    writeHtml(out, 404, "Not Found", "<h2>404 — Geçersiz Zar bağlantısı</h2>")
                    return
                }

                // Optional PIN gate
                if (pin != null && queryParams["pin"] != pin) {
                    writeHtml(out, 200, "OK", buildPinPage(slug, title))
                    return
                }

                val subPath = cleanPath.removePrefix("/$slug")
                val pinQuery = if (pin != null) "?pin=$pin" else ""

                when {
                    subPath.isEmpty() -> {
                        writeHtml(out, 200, "OK", buildDirectoryHtml(slug, title, files, pinQuery))
                    }
                    subPath.startsWith("/f/") -> {
                        val idx = subPath.removePrefix("/f/").toIntOrNull()
                        val file = idx?.let { files.getOrNull(it) }
                        if (file == null) {
                            writeHtml(out, 404, "Not Found", "<h2>Dosya bulunamadı</h2>")
                        } else {
                            streamFile(out, file, asAttachment = false)
                        }
                    }
                    subPath.startsWith("/dl/") -> {
                        val idx = subPath.removePrefix("/dl/").toIntOrNull()
                        val file = idx?.let { files.getOrNull(it) }
                        if (file == null) {
                            writeHtml(out, 404, "Not Found", "<h2>Dosya bulunamadı</h2>")
                        } else {
                            streamFile(out, file, asAttachment = true)
                        }
                    }
                    else -> {
                        writeHtml(out, 404, "Not Found", "<h2>Sayfa bulunamadı</h2>")
                    }
                }
            }
        }
    }

    private fun streamFile(out: OutputStream, file: SafFileItem, asAttachment: Boolean) {
        val safeName = runCatching { URLEncoder.encode(file.name, "UTF-8").replace("+", "%20") }.getOrDefault("file")
        val disposition = if (asAttachment) "attachment; filename*=UTF-8''$safeName" else "inline; filename*=UTF-8''$safeName"
        val headers = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: ${file.mimeType}\r\n")
            if (file.sizeBytes > 0L) append("Content-Length: ${file.sizeBytes}\r\n")
            append("Content-Disposition: $disposition\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.UTF_8))
        context.contentResolver.openInputStream(file.documentUri)?.use { input ->
            val buf = ByteArray(STREAM_BUFFER_BYTES)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                out.write(buf, 0, read)
            }
        }
        out.flush()
    }

    private fun writeHtml(out: OutputStream, code: Int, reason: String, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 $code $reason\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun buildPinPage(slug: String, title: String): String = """
        <!doctype html><html lang="tr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>Zar · $title</title>
        <style>body{font-family:system-ui,sans-serif;background:#f8f9fa;color:#1f1f1f;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0}
        .card{background:#fff;padding:28px;border-radius:24px;box-shadow:0 2px 12px rgba(0,0,0,.06);width:min(340px,90vw);text-align:center}
        input{width:100%;box-sizing:border-box;padding:12px 16px;border-radius:14px;border:1px solid #dce1e9;font-size:18px;text-align:center;margin:14px 0}
        button{width:100%;padding:12px;border:none;border-radius:999px;background:#0b57d0;color:#fff;font-weight:600;font-size:15px}</style></head>
        <body><div class="card"><h3>Zar Yerel Paylaşım</h3><p>${escapeHtml(title)}</p>
        <form method="GET" action="/$slug"><input name="pin" placeholder="4 haneli PIN" inputmode="numeric" autofocus><button type="submit">Eriş</button></form>
        </div></body></html>
    """.trimIndent()

    private fun buildDirectoryHtml(slug: String, title: String, files: List<SafFileItem>, pinQuery: String): String {
        val rows = files.mapIndexed { idx, file ->
            """
            <div class="row">
              <div class="meta">
                <div class="name">${escapeHtml(file.name)}</div>
                <div class="sub">${escapeHtml(file.formattedSize)} · ${escapeHtml(file.folderLabel)}</div>
              </div>
              <div class="actions">
                <a class="btn ghost" href="/$slug/f/$idx$pinQuery" target="_blank">Önizle</a>
                <a class="btn primary" href="/$slug/dl/$idx$pinQuery">İndir</a>
              </div>
            </div>
            """.trimIndent()
        }.joinToString("\n")

        return """
            <!doctype html><html lang="tr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>Zar · ${escapeHtml(title)}</title>
            <style>
            body{font-family:system-ui,-apple-system,sans-serif;background:#f8f9fa;color:#1f1f1f;margin:0;padding:20px}
            .wrap{max-width:720px;margin:0 auto}
            .head{background:#fff;border-radius:24px;padding:20px 24px;margin-bottom:16px;border:1px solid #dce1e9}
            .head h1{margin:0 0 4px;font-size:20px}
            .head p{margin:0;color:#5f6368;font-size:14px}
            .row{background:#fff;border-radius:18px;padding:14px 18px;margin-bottom:10px;display:flex;align-items:center;justify-content:space-between;gap:12px;border:1px solid #e7edf6}
            .meta{min-width:0;flex:1}
            .name{font-weight:600;word-break:break-word;font-size:15px}
            .sub{color:#5f6368;font-size:12px;margin-top:2px}
            .actions{display:flex;gap:8px;flex-shrink:0}
            .btn{text-decoration:none;padding:8px 14px;border-radius:999px;font-size:13px;font-weight:600}
            .btn.primary{background:#0b57d0;color:#fff}
            .btn.ghost{background:#e8f0fe;color:#0b57d0}
            </style></head><body><div class="wrap">
            <div class="head"><h1>Zar · ${escapeHtml(title)}</h1><p>${files.size} dosya yerel Wi-Fi üzerinden paylaşılıyor</p></div>
            $rows
            </div></body></html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun randomSlug(): String {
        val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
        val rnd = SecureRandom()
        return buildString {
            repeat(2) { append(alphabet[rnd.nextInt(alphabet.length)]) }
        }
    }

    private fun findLocalIpv4(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<Pair<Int, String>>()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val priority = when {
                    iface.name.startsWith("wlan") -> 1
                    iface.name.startsWith("eth") -> 2
                    else -> 3
                }
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            candidates.add(priority to ip)
                        }
                    }
                }
            }
            candidates.minByOrNull { it.first }?.second ?: "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }
}
