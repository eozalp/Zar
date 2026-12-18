package com.example.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

@Immutable
data class NetworkDiagnostics(
    val isConnected: Boolean,
    val transportLabel: String,
    val isValidated: Boolean,
    val isMetered: Boolean,
    val isVpnActive: Boolean,
    val localIpv4: String,
    val localIpv6: String?,
    val gateway: String?,
    val dnsServers: List<String>,
    val linkSpeedMbps: Int?,
    val signalDbm: Int?,
    val downstreamKbps: Int?,
    val upstreamKbps: Int?
)

@Immutable
data class PingSample(
    val seq: Int,
    val rttMs: Long?,
    val success: Boolean
)

@Immutable
data class PingReport(
    val host: String,
    val resolvedIp: String?,
    val port: Int,
    val samples: List<PingSample>,
    val transmitted: Int,
    val received: Int,
    val minMs: Long?,
    val avgMs: Long?,
    val maxMs: Long?,
    val errorMessage: String? = null
) {
    val lossPercent: Int
        get() = if (transmitted <= 0) 100 else ((transmitted - received) * 100) / transmitted
}

@Immutable
data class ApkExportResult(
    val appLabel: String,
    val packageName: String,
    val file: File,
    val savedToDownloads: Boolean
)

/**
 * Power-user Android Network Röntgen, live TCP/ICMP Ping Probe, and Installed APK Backup engine.
 */
object NetworkAndApkTools {

    fun inspectNetwork(context: Context): NetworkDiagnostics {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return emptyDiagnostics()
        val activeNetwork = cm.activeNetwork ?: return emptyDiagnostics()
        val caps = cm.getNetworkCapabilities(activeNetwork)
        val link = cm.getLinkProperties(activeNetwork)

        val transport = when {
            caps == null -> "Bağlı Değil"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobil Veri"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Ağ Aktif"
        }
        val isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val isMetered = cm.isActiveNetworkMetered
        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

        val addresses = link?.linkAddresses.orEmpty().map { it.address }
        val ipv4 = addresses.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }?.hostAddress ?: "Yok"
        val ipv6 = addresses.firstOrNull { it is Inet6Address && !it.isLoopbackAddress }?.hostAddress
            ?.substringBefore('%')
        val gateway = link?.routes.orEmpty()
            .firstOrNull { it.isDefaultRoute && it.gateway != null }
            ?.gateway?.hostAddress
        val dns = link?.dnsServers.orEmpty().mapNotNull { it.hostAddress }.distinct()

        @Suppress("DEPRECATION")
        val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        val wifiInfo = runCatching { wifiMgr?.connectionInfo }.getOrNull()
        val linkSpeed = wifiInfo?.linkSpeed?.takeIf {
            it > 0 && caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }
        val rssi = wifiInfo?.rssi?.takeIf {
            it in -120..-1 && caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }

        val downKbps = caps?.linkDownstreamBandwidthKbps?.takeIf { it > 0 }
        val upKbps = caps?.linkUpstreamBandwidthKbps?.takeIf { it > 0 }

        return NetworkDiagnostics(
            isConnected = caps != null,
            transportLabel = transport,
            isValidated = isValidated,
            isMetered = isMetered,
            isVpnActive = isVpn,
            localIpv4 = ipv4,
            localIpv6 = ipv6,
            gateway = gateway,
            dnsServers = dns,
            linkSpeedMbps = linkSpeed,
            signalDbm = rssi,
            downstreamKbps = downKbps,
            upstreamKbps = upKbps
        )
    }

    suspend fun runPingProbe(rawHost: String, count: Int = 4): PingReport = withContext(Dispatchers.IO) {
        val cleaned = rawHost.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .ifBlank { "1.1.1.1" }

        val hostPart = cleaned.substringBefore(':')
        val customPort = cleaned.substringAfter(':', "").toIntOrNull()?.takeIf { it in 1..65535 }
        val targetPort = customPort ?: 443

        val resolved = runCatching { InetAddress.getByName(hostPart) }.getOrNull()
            ?: return@withContext PingReport(
                host = hostPart,
                resolvedIp = null,
                port = targetPort,
                samples = emptyList(),
                transmitted = count,
                received = 0,
                minMs = null,
                avgMs = null,
                maxMs = null,
                errorMessage = "DNS çözümlenemedi: $hostPart"
            )

        val resolvedIp = resolved.hostAddress ?: hostPart
        val samples = mutableListOf<PingSample>()
        var actualPort = targetPort

        for (seq in 1..count) {
            val probe = measureSingleProbe(resolved, actualPort, customPort != null)
            if (probe.second != null) actualPort = probe.second!!
            samples += PingSample(
                seq = seq,
                rttMs = probe.first,
                success = probe.first != null
            )
        }

        val okRtts = samples.mapNotNull { it.rttMs }
        PingReport(
            host = hostPart,
            resolvedIp = resolvedIp,
            port = actualPort,
            samples = samples,
            transmitted = count,
            received = okRtts.size,
            minMs = okRtts.minOrNull(),
            avgMs = if (okRtts.isNotEmpty()) okRtts.sum() / okRtts.size else null,
            maxMs = okRtts.maxOrNull(),
            errorMessage = if (okRtts.isEmpty()) "Yanıt alınamadı (zaman aşımı)" else null
        )
    }

    suspend fun exportInstalledAppApk(
        context: Context,
        app: InstalledApp,
        alsoCopyToDownloads: Boolean = true
    ): Result<ApkExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(app.packageName, 0)
            val sourcePath = appInfo.publicSourceDir ?: appInfo.sourceDir
                ?: error("APK kaynak yolu okunamadı")
            val sourceFile = File(sourcePath)
            require(sourceFile.exists() && sourceFile.canRead()) { "APK dosyasına erişilemedi" }

            val safeLabel = app.label.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().ifBlank { app.packageName }
            val safeVer = app.versionName.replace(Regex("[^a-zA-Z0-9._\\-]"), "")
            val fileName = if (safeVer.isNotBlank()) "${safeLabel}_v${safeVer}.apk" else "${safeLabel}.apk"

            val cacheDir = File(context.cacheDir, "shared_apks").apply { mkdirs() }
            val cachedApk = File(cacheDir, fileName)
            FileInputStream(sourceFile).use { fis ->
                FileOutputStream(cachedApk).use { fos ->
                    fis.copyTo(fos, bufferSize = 32 * 1024)
                }
            }

            var savedDownloads = false
            if (alsoCopyToDownloads) {
                val dlDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ZarAPKs")
                runCatching {
                    if ((dlDir.exists() || dlDir.mkdirs()) && dlDir.canWrite()) {
                        val dlFile = File(dlDir, fileName)
                        FileInputStream(cachedApk).use { fis ->
                            FileOutputStream(dlFile).use { fos ->
                                fis.copyTo(fos, bufferSize = 32 * 1024)
                            }
                        }
                        savedDownloads = true
                    }
                }
            }

            ApkExportResult(
                appLabel = app.label,
                packageName = app.packageName,
                file = cachedApk,
                savedToDownloads = savedDownloads
            )
        }
    }

    private fun measureSingleProbe(
        address: InetAddress,
        preferredPort: Int,
        strictPort: Boolean
    ): Pair<Long?, Int?> {
        val portsToTry = if (strictPort) listOf(preferredPort) else listOf(preferredPort, 80, 53).distinct()
        for (port in portsToTry) {
            val startNs = System.nanoTime()
            val ok = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(address, port), 1500)
                }
                true
            }.getOrDefault(false)
            if (ok) {
                val rtt = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                return rtt to port
            }
        }
        val startNs = System.nanoTime()
        val reachable = runCatching { address.isReachable(1500) }.getOrDefault(false)
        return if (reachable) {
            ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L) to 0
        } else {
            null to null
        }
    }

    private fun emptyDiagnostics() = NetworkDiagnostics(
        isConnected = false,
        transportLabel = "Çevrimdışı",
        isValidated = false,
        isMetered = false,
        isVpnActive = false,
        localIpv4 = "Yok",
        localIpv6 = null,
        gateway = null,
        dnsServers = emptyList(),
        linkSpeedMbps = null,
        signalDbm = null,
        downstreamKbps = null,
        upstreamKbps = null
    )
}
