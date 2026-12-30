package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL
import java.util.Locale

data class NetworkStatus(
  val isOnline: Boolean,
  val transportLabel: String, // "Wi-Fi", "Seluler", "Ethernet", "Offline"
  val localIp: String,
  val hasInternetValidated: Boolean,
  val dnsServers: String
)

data class PingResult(
  val host: String,
  val resolvedIp: String?,
  val reachable: Boolean,
  val latencyMs: Long,
  val detail: String
)

data class HttpProbeResult(
  val url: String,
  val statusCode: Int,
  val contentType: String,
  val latencyMs: Long,
  val bodyPreview: String,
  val error: String? = null
)

object NetworkBridge {

  fun getNetworkStatus(context: Context): NetworkStatus {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val activeNetwork = cm?.activeNetwork
    val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }

    val isOnline = caps != null && (
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    )
    val validated = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    val transport = when {
      caps == null -> "Offline"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Seluler"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
      else -> "Terhubung"
    }

    val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }
    val dnsList = linkProps?.dnsServers?.mapNotNull { it.hostAddress }?.joinToString(", ")
      ?.ifBlank { "8.8.8.8, 1.1.1.1" } ?: "8.8.8.8, 1.1.1.1"

    return NetworkStatus(
      isOnline = isOnline,
      transportLabel = transport,
      localIp = findLocalIpv4(),
      hasInternetValidated = validated,
      dnsServers = dnsList
    )
  }

  private fun findLocalIpv4(): String {
    return try {
      val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
      for (ni in interfaces) {
        if (!ni.isUp || ni.isLoopback) continue
        val addrs = ni.inetAddresses
        for (addr in addrs) {
          if (addr is Inet4Address && !addr.isLoopbackAddress) {
            return addr.hostAddress ?: "127.0.0.1"
          }
        }
      }
      "127.0.0.1"
    } catch (_: Exception) {
      "127.0.0.1"
    }
  }

  fun writeContainerNetworkConfig(
    driveC: File,
    enabled: Boolean,
    networkMode: String,
    dnsServers: String,
    proxyUrl: String,
    status: NetworkStatus
  ) {
    val etcDir = File(driveC, "Windows/System32/drivers/etc").apply { mkdirs() }
    val hostsFile = File(etcDir, "hosts")
    if (!hostsFile.exists()) {
      hostsFile.writeText(
        """
        # Avox EXE Runner Virtual Hosts File
        127.0.0.1       localhost
        127.0.0.1       winbox.local
        """.trimIndent()
      )
    }

    val netJson = File(driveC, "Windows/winbox_network.json")
    netJson.writeText(
      """
      {
        "bridgeEnabled": $enabled,
        "mode": "$networkMode",
        "hostOnline": ${status.isOnline},
        "transport": "${status.transportLabel}",
        "hostLocalIp": "${status.localIp}",
        "dns": "${dnsServers.ifBlank { status.dnsServers }}",
        "proxy": "$proxyUrl",
        "env": {
          "HTTP_PROXY": "$proxyUrl",
          "HTTPS_PROXY": "$proxyUrl",
          "WINBOX_NET_MODE": "$networkMode"
        }
      }
      """.trimIndent()
    )
  }

  fun pingHost(rawHost: String, timeoutMs: Int = 3500): PingResult {
    val host = rawHost.trim()
      .removePrefix("https://")
      .removePrefix("http://")
      .substringBefore('/')
      .substringBefore(':')
      .ifBlank { "1.1.1.1" }

    val start = System.currentTimeMillis()
    return try {
      val addr = InetAddress.getByName(host)
      val ip = addr.hostAddress
      // Try TCP connect on port 443, then 80, then InetAddress.isReachable
      var reachable = false
      var portUsed = 0
      for (port in listOf(443, 80, 53)) {
        try {
          Socket().use { socket ->
            socket.connect(InetSocketAddress(addr, port), timeoutMs / 2)
            reachable = true
            portUsed = port
          }
          if (reachable) break
        } catch (_: Exception) {
          // Try next port
        }
      }
      if (!reachable) {
        reachable = addr.isReachable(timeoutMs / 2)
      }
      val elapsed = System.currentTimeMillis() - start
      PingResult(
        host = host,
        resolvedIp = ip,
        reachable = reachable,
        latencyMs = elapsed,
        detail = if (reachable) {
          if (portUsed > 0) "TCP/$portUsed terhubung dalam ${elapsed} ms" else "ICMP/host merespons dalam ${elapsed} ms"
        } else {
          "Host teresolusi ($ip) namun port tidak merespons."
        }
      )
    } catch (e: Exception) {
      PingResult(
        host = host,
        resolvedIp = null,
        reachable = false,
        latencyMs = System.currentTimeMillis() - start,
        detail = "Gagal resolusi DNS/koneksi: ${e.message ?: "unknown error"}"
      )
    }
  }

  fun httpGetProbe(rawUrl: String): HttpProbeResult {
    val normalized = if (rawUrl.startsWith("http://", true) || rawUrl.startsWith("https://", true)) {
      rawUrl.trim()
    } else {
      "https://${rawUrl.trim()}"
    }
    val start = System.currentTimeMillis()
    return try {
      val conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 6000
        readTimeout = 6000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "AvoxEXERunner-Android/2.0")
      }
      val code = conn.responseCode
      val contentType = conn.contentType ?: "unknown"
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val body = stream?.bufferedReader()?.use { reader ->
        val buf = CharArray(512)
        val read = reader.read(buf)
        if (read > 0) String(buf, 0, read) else ""
      } ?: ""
      conn.disconnect()
      HttpProbeResult(
        url = normalized,
        statusCode = code,
        contentType = contentType,
        latencyMs = System.currentTimeMillis() - start,
        bodyPreview = body.replace('\n', ' ').take(240)
      )
    } catch (e: Exception) {
      HttpProbeResult(
        url = normalized,
        statusCode = 0,
        contentType = "",
        latencyMs = System.currentTimeMillis() - start,
        bodyPreview = "",
        error = e.message ?: "Koneksi gagal"
      )
    }
  }

  fun downloadFile(
    rawUrl: String,
    destDir: File,
    onProgress: ((downloadedBytes: Long, totalBytes: Long) -> Unit)? = null
  ): Result<File> {
    val normalized = rawUrl.trim()
    if (!normalized.startsWith("https://", true) && !normalized.startsWith("http://", true)) {
      return Result.failure(IllegalArgumentException("URL harus diawali https:// atau http://"))
    }
    return try {
      destDir.mkdirs()
      val conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10000
        readTimeout = 20000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "AvoxEXERunner-Android/2.0")
      }
      val code = conn.responseCode
      if (code !in 200..299) {
        conn.disconnect()
        return Result.failure(IllegalStateException("HTTP $code dari server"))
      }

      val disposition = conn.getHeaderField("Content-Disposition") ?: ""
      val nameFromDisp = Regex("""filename="?([^";]+)"?""", RegexOption.IGNORE_CASE)
        .find(disposition)?.groupValues?.getOrNull(1)
      val nameFromUrl = normalized.substringBefore('?').substringAfterLast('/').ifBlank { "unduhan.bin" }
      val fileName = ContainerFsManager.sanitizeFileName(nameFromDisp ?: nameFromUrl).ifBlank { "unduhan.bin" }
      var targetFile = File(destDir, fileName)
      if (targetFile.exists()) {
        val base = fileName.substringBeforeLast('.')
        val ext = fileName.substringAfterLast('.', "")
        val suffix = System.currentTimeMillis() % 10000
        targetFile = File(destDir, if (ext.isNotEmpty()) "${base}_$suffix.$ext" else "${base}_$suffix")
      }

      val total = conn.contentLengthLong
      var downloaded = 0L
      conn.inputStream.buffered().use { input ->
        targetFile.outputStream().buffered().use { output ->
          val buf = ByteArray(16 * 1024)
          var read = input.read(buf)
          while (read != -1) {
            output.write(buf, 0, read)
            downloaded += read
            onProgress?.invoke(downloaded, total)
            read = input.read(buf)
          }
        }
      }
      conn.disconnect()
      Result.success(targetFile)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun formatSummary(status: NetworkStatus, bridgeEnabled: Boolean, mode: String): String {
    return if (!bridgeEnabled || mode.contains("Offline", true)) {
      "Isolasi Offline"
    } else if (status.isOnline) {
      "${status.transportLabel} · ${status.localIp}"
    } else {
      "Tidak ada jaringan"
    }
  }
}
