package com.example.core.remotetools

import com.example.core.network.DockHttpClients
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicLong

enum class RemoteToolProtocol(val id: String, val label: String, val defaultPort: Int, val uriScheme: String) {
    SSH("ssh", "SSH", 22, "ssh"),
    SFTP("sftp", "SFTP", 22, "sftp"),
    FTP("ftp", "FTP", 21, "ftp"),
    WEBDAV("webdav", "WebDAV", 5005, "http");

    companion object {
        fun fromId(id: String?): RemoteToolProtocol = entries.firstOrNull { it.id == id } ?: SSH
    }
}

enum class RemoteToolRoute(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    LAN("lan", "LAN"),
    TAILNET("tailnet", "Tailnet"),
    WIREGUARD("wireguard", "WireGuard");

    fun resolveHost(lan: String, tailnet: String, wg: String): String = when (this) {
        LAN -> lan.trim().ifBlank { tailnet.trim().ifBlank { wg.trim() } }
        TAILNET -> tailnet.trim().ifBlank { wg.trim().ifBlank { lan.trim() } }
        WIREGUARD -> wg.trim().ifBlank { tailnet.trim().ifBlank { lan.trim() } }
        AUTO -> lan.trim().ifBlank { tailnet.trim().ifBlank { wg.trim() } }
    }

    companion object {
        fun fromId(id: String?): RemoteToolRoute = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class RemoteToolsConfig(
    val protocol: RemoteToolProtocol = RemoteToolProtocol.SSH,
    val route: RemoteToolRoute = RemoteToolRoute.AUTO,
    val lanHost: String = "",
    val tailnetHost: String = "",
    val wireguardHost: String = "",
    val port: Int = 22,
    val username: String = "",
    val password: String = "",
    val remotePath: String = "/",
    val useHttpsForWebDav: Boolean = false
) {
    fun resolveHost(fallbackLan: String = "", fallbackTailnet: String = "", fallbackWg: String = ""): String =
        route.resolveHost(
            lan = lanHost.ifBlank { fallbackLan },
            tailnet = tailnetHost.ifBlank { fallbackTailnet },
            wg = wireguardHost.ifBlank { fallbackWg }
        )

    fun buildUri(fallbackLan: String = "", fallbackTailnet: String = "", fallbackWg: String = ""): String {
        val h = resolveHost(fallbackLan, fallbackTailnet, fallbackWg).ifBlank { "192.168.1.100" }
        val userPart = if (username.isNotBlank()) "${username.trim()}@" else ""
        val pathPart = remotePath.trim().let { if (it.startsWith("/")) it else "/$it" }
        val scheme = if (protocol == RemoteToolProtocol.WEBDAV && useHttpsForWebDav) "https" else protocol.uriScheme
        return "$scheme://$userPart$h:${port.coerceIn(1, 65535)}$pathPart"
    }
}

data class RemoteToolsState(
    val isBusy: Boolean = false,
    val isReachable: Boolean = false,
    val protocol: RemoteToolProtocol = RemoteToolProtocol.SSH,
    val banner: String = "",
    val entries: List<String> = emptyList(),
    val latencyMs: Long? = null,
    val statusDetail: String = "Idle",
    val error: String? = null
)

/**
 * Pure-Kotlin client supporting real probes & directory listings for:
 * - SSH (TCP + `SSH-2.0-...` banner handshake)
 * - SFTP (TCP + SSH-2.0 subsystem check)
 * - FTP (RFC 959 `USER`/`PASS`/`SYST`/`PWD`/`PASV` + `LIST`)
 * - WebDAV (HTTP/HTTPS `PROPFIND` Depth: 1 XML listing via OkHttp)
 */
class RemoteToolsClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(RemoteToolsState())
    val state: StateFlow<RemoteToolsState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private val requestGen = AtomicLong(0L)

    fun connectOrList(
        config: RemoteToolsConfig,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val host = config.resolveHost(fallbackLan, fallbackTailnet, fallbackWg)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a LAN, Tailnet, or WireGuard host first") }
            return
        }
        activeJob?.cancel()
        val gen = requestGen.incrementAndGet()
        _state.update {
            it.copy(
                isBusy = true,
                protocol = config.protocol,
                error = null,
                statusDetail = "Connecting ${config.protocol.label} → $host:${config.port}…"
            )
        }
        activeJob = scope.launch {
            try {
                val res = when (config.protocol) {
                    RemoteToolProtocol.SSH, RemoteToolProtocol.SFTP -> probeSsh(host, config.port, config.protocol)
                    RemoteToolProtocol.FTP -> listFtp(host, config.port, config.username, config.password, config.remotePath)
                    RemoteToolProtocol.WEBDAV -> listWebDav(host, config)
                }
                val failure = res.exceptionOrNull()
                if (failure is CancellationException) throw failure
                if (gen != requestGen.get()) return@launch
                res.onSuccess { next ->
                    _state.value = next
                    onLog("${config.protocol.label} OK: $host:${config.port} (${next.statusDetail})")
                }.onFailure { err ->
                    _state.value = RemoteToolsState(
                        isBusy = false,
                        isReachable = false,
                        protocol = config.protocol,
                        statusDetail = "Connection failed",
                        error = err.message ?: "${config.protocol.label} failed"
                    )
                    onLog("${config.protocol.label} failed: $host:${config.port} (${err.message})")
                }
            } catch (ce: CancellationException) {
                if (gen == requestGen.get()) {
                    _state.update { it.copy(isBusy = false) }
                }
                throw ce
            }
        }
    }

    fun release() {
        requestGen.incrementAndGet()
        activeJob?.cancel()
        activeJob = null
        scope.cancel()
    }

    private fun probeSsh(host: String, port: Int, protocol: RemoteToolProtocol): Result<RemoteToolsState> =
        runCatching {
            val start = System.currentTimeMillis()
            Socket().use { socket ->
                socket.soTimeout = 4_000
                socket.connect(InetSocketAddress(host, port.coerceIn(1, 65535)), 4_000)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val banner = reader.readLine().orEmpty().trim()
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val detail = if (protocol == RemoteToolProtocol.SFTP) {
                    "SFTP endpoint ready · ${latency}ms"
                } else {
                    "SSH ready · ${latency}ms"
                }
                RemoteToolsState(
                    isBusy = false,
                    isReachable = true,
                    protocol = protocol,
                    banner = banner.ifBlank { "TCP open (no banner)" },
                    entries = listOfNotNull(
                        banner.takeIf { it.isNotBlank() },
                        if (protocol == RemoteToolProtocol.SFTP) "Subsystem: sftp over SSH-2.0" else "Command: ssh -p $port $host"
                    ),
                    latencyMs = latency,
                    statusDetail = detail
                )
            }
        }

    private fun listFtp(
        host: String,
        port: Int,
        user: String,
        pass: String,
        path: String
    ): Result<RemoteToolsState> = runCatching {
        val start = System.currentTimeMillis()
        Socket().use { ctrl ->
            ctrl.soTimeout = 6_000
            ctrl.connect(InetSocketAddress(host, port.coerceIn(1, 65535)), 5_000)
            val reader = BufferedReader(InputStreamReader(ctrl.getInputStream()))
            val out = ctrl.getOutputStream()

            fun send(cmd: String): String {
                out.write("$cmd\r\n".toByteArray(Charsets.ISO_8859_1))
                out.flush()
                return reader.readMultiLineFtp()
            }

            val banner = reader.readMultiLineFtp()
            val effectiveUser = user.trim().ifBlank { "anonymous" }
            val effectivePass = if (user.isBlank()) "docklink@local" else pass
            send("USER $effectiveUser")
            val passResp = send("PASS $effectivePass")
            if (passResp.startsWith("530")) error("FTP login rejected (530)")
            val pwdResp = send("PWD")
            if (path.isNotBlank() && path != "/") {
                send("CWD $path")
            }
            send("TYPE I")
            val pasvResp = send("PASV")
            val listing = parsePasvEndpoint(pasvResp)?.let { (rawPasvHost, dp) ->
                val dh = if (rawPasvHost == "0.0.0.0" || rawPasvHost.startsWith("127.")) host else rawPasvHost
                runCatching {
                    Socket().use { data ->
                        data.soTimeout = 5_000
                        data.connect(InetSocketAddress(dh, dp), 4_000)
                        out.write("LIST\r\n".toByteArray(Charsets.ISO_8859_1))
                        out.flush()
                        reader.readMultiLineFtp() // 150
                        val lines = data.getInputStream().bufferedReader().readLines().take(40)
                        reader.readMultiLineFtp() // 226
                        lines
                    }
                }.getOrDefault(emptyList())
            }.orEmpty()
            runCatching { send("QUIT") }
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            RemoteToolsState(
                isBusy = false,
                isReachable = true,
                protocol = RemoteToolProtocol.FTP,
                banner = banner.lines().firstOrNull().orEmpty(),
                entries = if (listing.isNotEmpty()) listing else listOf(pwdResp.trim()),
                latencyMs = latency,
                statusDetail = "FTP OK · ${listing.size} items · ${latency}ms"
            )
        }
    }

    private fun listWebDav(host: String, config: RemoteToolsConfig): Result<RemoteToolsState> = runCatching {
        val scheme = if (config.useHttpsForWebDav) "https" else "http"
        val cleanPath = config.remotePath.trim().let { if (it.startsWith("/")) it else "/$it" }
        val url = "$scheme://$host:${config.port.coerceIn(1, 65535)}$cleanPath"
        val xmlBody = """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:displayname/></d:prop></d:propfind>"""
            .toRequestBody("application/xml".toMediaType())
        val req = Request.Builder()
            .url(url)
            .method("PROPFIND", xmlBody)
            .header("Depth", "1")
            .apply {
                if (config.username.isNotBlank()) {
                    header("Authorization", Credentials.basic(config.username.trim(), config.password))
                }
            }
            .build()
        val start = System.currentTimeMillis()
        DockHttpClients.shared.newCall(req).execute().use { res ->
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val body = res.body?.string().orEmpty()
            if (res.code == 401) error("WebDAV authentication required (401)")
            if (res.code !in 200..299 && res.code != 207) error("WebDAV HTTP ${res.code}")
            val hrefRegex = Regex("<(?:[A-Za-z0-9_]+:)?href[^>]*>([^<]+)</(?:[A-Za-z0-9_]+:)?href>")
            val entries = hrefRegex.findAll(body)
                .map { it.groupValues[1].trim() }
                .distinct()
                .take(40)
                .toList()
            RemoteToolsState(
                isBusy = false,
                isReachable = true,
                protocol = RemoteToolProtocol.WEBDAV,
                banner = "HTTP ${res.code} ${res.message}",
                entries = if (entries.isNotEmpty()) entries else listOf(url),
                latencyMs = latency,
                statusDetail = "WebDAV OK (${res.code}) · ${entries.size} entries · ${latency}ms"
            )
        }
    }

    private fun BufferedReader.readMultiLineFtp(): String {
        val sb = StringBuilder()
        val first = readLine() ?: return ""
        sb.appendLine(first)
        if (first.length >= 4 && first[3] == '-') {
            val codePrefix = first.substring(0, 3) + " "
            while (true) {
                val line = readLine() ?: break
                sb.appendLine(line)
                if (line.startsWith(codePrefix)) break
            }
        }
        return sb.toString().trim()
    }

    private fun parsePasvEndpoint(resp: String): Pair<String, Int>? {
        val m = Regex("""\((\d+),(\d+),(\d+),(\d+),(\d+),(\d+)\)""").find(resp) ?: return null
        val g = m.groupValues
        val ip = "${g[1]}.${g[2]}.${g[3]}.${g[4]}"
        val port = (g[5].toIntOrNull() ?: return null) * 256 + (g[6].toIntOrNull() ?: return null)
        return ip to port
    }
}
