package com.example.core.remotetools

import com.example.core.network.DockHttpClients
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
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
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLDecoder
import java.util.Properties
import java.util.Vector
import java.util.concurrent.atomic.AtomicLong

enum class RemoteToolProtocol(val id: String, val label: String, val defaultPort: Int, val uriScheme: String) {
    SSH("ssh", "SSH", 22, "ssh"),
    SFTP("sftp", "SFTP", 22, "sftp"),
    FTP("ftp", "FTP", 21, "ftp"),
    WEBDAV("webdav", "WebDAV", 5005, "http");

    val supportsFileOps: Boolean
        get() = this == SFTP || this == FTP || this == WEBDAV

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

data class RemoteFileEntry(
    val name: String,
    val fullPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = -1L
)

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
    val currentPath: String = "/",
    val entries: List<String> = emptyList(),
    val fileEntries: List<RemoteFileEntry> = emptyList(),
    val lastCommandOutput: String = "",
    val lastTransferStatus: String = "",
    val transferProgress: Float? = null,
    val transferredBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val verifiedHostFingerprint: String = "",
    val pendingHostKeyMismatch: SshHostKeyMismatch? = null,
    val latencyMs: Long? = null,
    val statusDetail: String = "Idle",
    val error: String? = null
)

/**
 * Full-featured client for:
 * - **SSH**: real authenticated command execution via JSch (`ChannelExec`) with persistent TOFU SHA-256 host key verification
 * - **SFTP**: real authenticated directory listing, streaming upload/download, mkdir, and delete via JSch (`ChannelSftp`)
 * - **FTP**: full RFC 959 passive streaming file management (`LIST`, `RETR`, `STOR`, `MKD`, `DELE`, `RMD`)
 * - **WebDAV**: full HTTP/HTTPS streaming file management (`PROPFIND`, `GET`, `PUT`, `MKCOL`, `DELETE`) via OkHttp
 */
class RemoteToolsClient(
    knownHostsFile: File? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val knownHostsStore = SshKnownHostsStore(knownHostsFile)

    private val _state = MutableStateFlow(RemoteToolsState())
    val state: StateFlow<RemoteToolsState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private val requestGen = AtomicLong(0L)

    fun trustPendingHostKey(onLog: (String) -> Unit = {}) {
        val mismatch = _state.value.pendingHostKeyMismatch ?: return
        knownHostsStore.trustHostKey(mismatch)
        _state.update {
            it.copy(
                pendingHostKeyMismatch = null,
                verifiedHostFingerprint = mismatch.actualFingerprint,
                error = null,
                statusDetail = "Trusted new SSH host key (${mismatch.actualFingerprint.take(24)}…)"
            )
        }
        onLog("SSH: Trusted updated host key for ${mismatch.host}:${mismatch.port} (${mismatch.actualFingerprint})")
    }

    fun clearKnownHost(host: String, port: Int = 22) {
        knownHostsStore.removeHost(host, port)
        _state.update { it.copy(verifiedHostFingerprint = "", pendingHostKeyMismatch = null) }
    }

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
                    RemoteToolProtocol.SSH -> {
                        if (config.username.isNotBlank() && config.password.isNotBlank()) {
                            runSshExecInternal(host, config, "uname -a && pwd")
                        } else {
                            probeSsh(host, config.port, RemoteToolProtocol.SSH)
                        }
                    }
                    RemoteToolProtocol.SFTP -> {
                        if (config.username.isNotBlank() && config.password.isNotBlank()) {
                            listSftpInternal(host, config)
                        } else {
                            probeSsh(host, config.port, RemoteToolProtocol.SFTP)
                        }
                    }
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
                    val mismatch = (err as? SshHostKeyMismatchException)?.mismatch
                    _state.update {
                        it.copy(
                            isBusy = false,
                            isReachable = false,
                            protocol = config.protocol,
                            pendingHostKeyMismatch = mismatch,
                            statusDetail = if (mismatch != null) "SSH host key mismatch!" else "Connection failed",
                            error = err.message ?: "${config.protocol.label} failed"
                        )
                    }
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

    /** Executes a real authenticated SSH command via JSch and captures stdout, stderr, and exit code. */
    fun executeSshCommand(
        config: RemoteToolsConfig,
        command: String,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val cleanCmd = command.trim()
        if (cleanCmd.isBlank()) return
        val host = config.resolveHost(fallbackLan, fallbackTailnet, fallbackWg)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a host first") }
            return
        }
        if (config.username.isBlank()) {
            _state.update { it.copy(error = "Enter SSH username and password in Settings first") }
            return
        }
        activeJob?.cancel()
        val gen = requestGen.incrementAndGet()
        _state.update { it.copy(isBusy = true, error = null, statusDetail = "SSH exec: $cleanCmd") }
        activeJob = scope.launch {
            val res = runSshExecInternal(host, config, cleanCmd)
            if (gen != requestGen.get()) return@launch
            res.onSuccess { next ->
                _state.value = next
                onLog("SSH exec OK: $cleanCmd")
            }.onFailure { err ->
                val mismatch = (err as? SshHostKeyMismatchException)?.mismatch
                _state.update {
                    it.copy(
                        isBusy = false,
                        pendingHostKeyMismatch = mismatch,
                        error = err.message ?: "SSH command failed",
                        statusDetail = if (mismatch != null) "SSH host key mismatch!" else "SSH exec failed"
                    )
                }
                onLog("SSH exec failed: ${err.message}")
            }
        }
    }

    /** Streams a file in 32 KB chunks directly to SFTP, FTP, or WebDAV without buffering it in RAM. */
    fun uploadFileStream(
        config: RemoteToolsConfig,
        fileName: String,
        contentLength: Long = -1L,
        openInputStream: () -> InputStream?,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val safeName = fileName.trim().substringAfterLast('/').ifBlank { "upload.bin" }
        val host = config.resolveHost(fallbackLan, fallbackTailnet, fallbackWg)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a host first") }
            return
        }
        val targetPath = joinRemotePath(config.remotePath, safeName)
        runFileOp(config, "Uploading $safeName…", onLog, fallbackLan, fallbackTailnet, fallbackWg) {
            val onProgress: (Long, Long) -> Unit = { done, total ->
                val pct = if (total > 0L) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                _state.update {
                    it.copy(
                        transferProgress = pct,
                        transferredBytes = done,
                        totalBytes = total,
                        statusDetail = "Uploading $safeName (${formatBytes(done)}${if (total > 0L) " / ${formatBytes(total)}" else ""})"
                    )
                }
            }
            val uploadedBytes = when (config.protocol) {
                RemoteToolProtocol.SFTP -> {
                    val src = openInputStream() ?: error("Unable to open selected file stream")
                    src.use { uploadSftpStreamInternal(host, config, targetPath, it, contentLength, onProgress) }
                }
                RemoteToolProtocol.FTP -> {
                    val src = openInputStream() ?: error("Unable to open selected file stream")
                    src.use { uploadFtpStreamInternal(host, config, targetPath, it, contentLength, onProgress) }
                }
                RemoteToolProtocol.WEBDAV -> {
                    uploadWebDavStreamInternal(host, config, targetPath, contentLength, openInputStream, onProgress)
                }
                RemoteToolProtocol.SSH -> error("Switch protocol to SFTP, FTP, or WebDAV to upload files")
            }
            "Uploaded $safeName (${formatBytes(uploadedBytes)})"
        }
    }

    /** Uploads raw bytes by delegating to [uploadFileStream]. */
    fun uploadFile(
        config: RemoteToolsConfig,
        fileName: String,
        bytes: ByteArray,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onLog: (String) -> Unit = {}
    ) {
        uploadFileStream(
            config = config,
            fileName = fileName,
            contentLength = bytes.size.toLong(),
            openInputStream = { ByteArrayInputStream(bytes) },
            fallbackLan = fallbackLan,
            fallbackTailnet = fallbackTailnet,
            fallbackWg = fallbackWg,
            onLog = onLog
        )
    }

    /** Streams a remote file in 32 KB chunks directly into the destination [OutputStream] without buffering in RAM. */
    fun downloadFileStream(
        config: RemoteToolsConfig,
        entry: RemoteFileEntry,
        openOutputStream: () -> OutputStream?,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onCompleted: (bytesWritten: Long) -> Unit = {},
        onLog: (String) -> Unit = {}
    ) {
        if (entry.isDirectory) return
        val host = config.resolveHost(fallbackLan, fallbackTailnet, fallbackWg)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a host first") }
            return
        }
        activeJob?.cancel()
        val gen = requestGen.incrementAndGet()
        _state.update {
            it.copy(
                isBusy = true,
                transferProgress = 0f,
                transferredBytes = 0L,
                totalBytes = entry.sizeBytes,
                error = null,
                statusDetail = "Downloading ${entry.name}…"
            )
        }
        activeJob = scope.launch {
            val onProgress: (Long, Long) -> Unit = { done, total ->
                val effectiveTotal = if (total > 0L) total else entry.sizeBytes
                val pct = if (effectiveTotal > 0L) (done.toFloat() / effectiveTotal.toFloat()).coerceIn(0f, 1f) else null
                _state.update {
                    it.copy(
                        transferProgress = pct,
                        transferredBytes = done,
                        totalBytes = effectiveTotal,
                        statusDetail = "Downloading ${entry.name} (${formatBytes(done)}${if (effectiveTotal > 0L) " / ${formatBytes(effectiveTotal)}" else ""})"
                    )
                }
            }
            val res = runCatching {
                val out = openOutputStream() ?: error("Unable to open destination output stream")
                out.use { sink ->
                    when (config.protocol) {
                        RemoteToolProtocol.SFTP -> downloadSftpStreamInternal(host, config, entry.fullPath, sink, entry.sizeBytes, onProgress)
                        RemoteToolProtocol.FTP -> downloadFtpStreamInternal(host, config, entry.fullPath, sink, entry.sizeBytes, onProgress)
                        RemoteToolProtocol.WEBDAV -> downloadWebDavStreamInternal(host, config, entry.fullPath, sink, onProgress)
                        RemoteToolProtocol.SSH -> error("Switch protocol to SFTP, FTP, or WebDAV to download files")
                    }
                }
            }
            if (gen != requestGen.get()) return@launch
            res.onSuccess { written ->
                val summary = "Downloaded ${entry.name} (${formatBytes(written)})"
                _state.update {
                    it.copy(
                        isBusy = false,
                        transferProgress = null,
                        transferredBytes = written,
                        totalBytes = written,
                        lastTransferStatus = summary,
                        statusDetail = summary,
                        error = null
                    )
                }
                onCompleted(written)
                onLog("${config.protocol.label} $summary")
            }.onFailure { err ->
                val mismatch = (err as? SshHostKeyMismatchException)?.mismatch
                _state.update {
                    it.copy(
                        isBusy = false,
                        transferProgress = null,
                        pendingHostKeyMismatch = mismatch,
                        error = err.message ?: "Download failed",
                        statusDetail = if (mismatch != null) "SSH host key mismatch!" else "Download failed"
                    )
                }
                onLog("${config.protocol.label} download failed: ${err.message}")
            }
        }
    }

    /** Downloads a remote file to an in-memory [ByteArray] by delegating to [downloadFileStream]. */
    fun downloadFile(
        config: RemoteToolsConfig,
        entry: RemoteFileEntry,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onDownloaded: (fileName: String, bytes: ByteArray) -> Unit,
        onLog: (String) -> Unit = {}
    ) {
        val baos = ByteArrayOutputStream()
        downloadFileStream(
            config = config,
            entry = entry,
            openOutputStream = { baos },
            fallbackLan = fallbackLan,
            fallbackTailnet = fallbackTailnet,
            fallbackWg = fallbackWg,
            onCompleted = { onDownloaded(entry.name, baos.toByteArray()) },
            onLog = onLog
        )
    }

    /** Creates a remote directory over SFTP, FTP, or WebDAV and refreshes the directory listing. */
    fun createDirectory(
        config: RemoteToolsConfig,
        folderName: String,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val clean = folderName.trim().trim('/')
        if (clean.isBlank()) return
        val host = config.resolveHost(fallbackLan, fallbackTailnet, fallbackWg)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a host first") }
            return
        }
        val targetPath = joinRemotePath(config.remotePath, clean)
        runFileOp(config, "Creating folder $clean…", onLog, fallbackLan, fallbackTailnet, fallbackWg) {
            when (config.protocol) {
                RemoteToolProtocol.SFTP -> mkdirSftpInternal(host, config, targetPath)
                RemoteToolProtocol.FTP -> mkdirFtpInternal(host, config, targetPath)
                RemoteToolProtocol.WEBDAV -> mkdirWebDavInternal(host, config, targetPath)
                RemoteToolProtocol.SSH -> error("Switch protocol to SFTP, FTP, or WebDAV to create folders")
            }
            "Created folder $clean"
        }
    }

    /** Deletes a remote file or directory over SFTP, FTP, or WebDAV and refreshes the directory listing. */
    fun deleteEntry(
        config: RemoteToolsConfig,
        entry: RemoteFileEntry,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val host = config.resolveHost(fallbackLan, fallbackTailnet, fallbackWg)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a host first") }
            return
        }
        runFileOp(config, "Deleting ${entry.name}…", onLog, fallbackLan, fallbackTailnet, fallbackWg) {
            when (config.protocol) {
                RemoteToolProtocol.SFTP -> deleteSftpInternal(host, config, entry)
                RemoteToolProtocol.FTP -> deleteFtpInternal(host, config, entry)
                RemoteToolProtocol.WEBDAV -> deleteWebDavInternal(host, config, entry)
                RemoteToolProtocol.SSH -> error("Switch protocol to SFTP, FTP, or WebDAV to delete files")
            }
            "Deleted ${entry.name}"
        }
    }

    private fun runFileOp(
        config: RemoteToolsConfig,
        progressLabel: String,
        onLog: (String) -> Unit,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        block: () -> String
    ) {
        activeJob?.cancel()
        val gen = requestGen.incrementAndGet()
        _state.update {
            it.copy(
                isBusy = true,
                transferProgress = null,
                error = null,
                statusDetail = progressLabel
            )
        }
        activeJob = scope.launch {
            val res = runCatching(block)
            if (gen != requestGen.get()) return@launch
            res.onSuccess { msg ->
                _state.update {
                    it.copy(
                        transferProgress = null,
                        lastTransferStatus = msg,
                        statusDetail = msg,
                        error = null
                    )
                }
                onLog("${config.protocol.label}: $msg")
                val host = config.resolveHost(fallbackLan, fallbackTailnet, fallbackWg)
                if (host.isNotBlank()) {
                    val refreshed = when (config.protocol) {
                        RemoteToolProtocol.SFTP -> listSftpInternal(host, config)
                        RemoteToolProtocol.FTP -> listFtp(host, config.port, config.username, config.password, config.remotePath)
                        RemoteToolProtocol.WEBDAV -> listWebDav(host, config)
                        RemoteToolProtocol.SSH -> null
                    }
                    refreshed?.onSuccess { next ->
                        _state.value = next.copy(lastTransferStatus = msg)
                    } ?: _state.update { it.copy(isBusy = false) }
                } else {
                    _state.update { it.copy(isBusy = false) }
                }
            }.onFailure { err ->
                val mismatch = (err as? SshHostKeyMismatchException)?.mismatch
                _state.update {
                    it.copy(
                        isBusy = false,
                        transferProgress = null,
                        pendingHostKeyMismatch = mismatch,
                        error = err.message ?: "Operation failed",
                        statusDetail = if (mismatch != null) "SSH host key mismatch!" else "Operation failed"
                    )
                }
                onLog("${config.protocol.label} failed: ${err.message}")
            }
        }
    }

    fun release() {
        requestGen.incrementAndGet()
        activeJob?.cancel()
        activeJob = null
        scope.cancel()
    }

    /**
     * Runs a short SSH exec command using the existing TOFU host-key store without mutating
     * the Remote Tools UI state. Used by cross-OS host volume control.
     */
    suspend fun runSshCommandQuiet(
        host: String,
        config: RemoteToolsConfig,
        command: String
    ): Result<String> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        runCatching {
            val session = openJschSession(host, config)
            try {
                val channel = session.openChannel("exec") as ChannelExec
                channel.setCommand(command)
                val stdout = ByteArrayOutputStream()
                val stderr = ByteArrayOutputStream()
                channel.setErrStream(stderr)
                val inp = channel.inputStream
                channel.connect(5_000)
                val buf = ByteArray(2048)
                val deadline = System.currentTimeMillis() + 5_000L
                while (System.currentTimeMillis() < deadline) {
                    while (inp.available() > 0) {
                        val n = inp.read(buf)
                        if (n <= 0) break
                        stdout.write(buf, 0, n)
                    }
                    if (channel.isClosed) {
                        if (inp.available() > 0) continue
                        break
                    }
                    Thread.sleep(25)
                }
                val exitCode = channel.exitStatus
                channel.disconnect()
                val outText = stdout.toString(Charsets.UTF_8.name()).trim()
                val errText = stderr.toString(Charsets.UTF_8.name()).trim()
                if (exitCode != 0 && exitCode != -1) {
                    error(errText.ifBlank { "SSH command exited with code $exitCode" })
                }
                outText
            } finally {
                session.disconnect()
            }
        }
    }

    // --- JSch SSH / SFTP Implementation ---

    private fun openJschSession(host: String, config: RemoteToolsConfig): Session {
        val user = config.username.trim()
        require(user.isNotBlank()) { "Username is required for ${config.protocol.label}" }
        val port = config.port.coerceIn(1, 65535)
        val jsch = JSch()
        jsch.hostKeyRepository = knownHostsStore
        val session = jsch.getSession(user, host, port)
        if (config.password.isNotEmpty()) {
            session.setPassword(config.password)
        }
        session.userInfo = knownHostsStore.createTofuUserInfo()
        val props = Properties()
        props["StrictHostKeyChecking"] = "ask"
        props["PreferredAuthentications"] = "password,keyboard-interactive,publickey"
        session.setConfig(props)
        try {
            session.connect(6_000)
        } catch (t: Throwable) {
            val mismatch = knownHostsStore.lastMismatch
            if (mismatch != null && mismatch.host.equals(host, ignoreCase = true) && mismatch.port == port) {
                throw SshHostKeyMismatchException(mismatch)
            }
            throw t
        }
        return session
    }

    private fun runSshExecInternal(
        host: String,
        config: RemoteToolsConfig,
        command: String
    ): Result<RemoteToolsState> = runCatching {
        val start = System.currentTimeMillis()
        val session = openJschSession(host, config)
        try {
            val channel = session.openChannel("exec") as ChannelExec
            channel.setCommand(command)
            val stdout = ByteArrayOutputStream()
            val stderr = ByteArrayOutputStream()
            channel.outputStream = stdout
            channel.setErrStream(stderr)
            val inp = channel.inputStream
            channel.connect(5_000)
            val buf = ByteArray(4096)
            while (true) {
                while (inp.available() > 0) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    stdout.write(buf, 0, n)
                }
                if (channel.isClosed) {
                    if (inp.available() > 0) continue
                    break
                }
                Thread.sleep(30)
            }
            val exitCode = channel.exitStatus
            channel.disconnect()
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val outText = stdout.toString(Charsets.UTF_8.name()).trim()
            val errText = stderr.toString(Charsets.UTF_8.name()).trim()
            val combined = buildString {
                if (outText.isNotEmpty()) append(outText)
                if (errText.isNotEmpty()) {
                    if (isNotEmpty()) append("\n")
                    append("stderr: ").append(errText)
                }
                if (isEmpty()) append("(exit $exitCode)")
            }
            RemoteToolsState(
                isBusy = false,
                isReachable = true,
                protocol = RemoteToolProtocol.SSH,
                banner = session.serverVersion ?: "SSH-2.0",
                currentPath = config.remotePath,
                entries = combined.lines().take(24),
                lastCommandOutput = combined.take(4096),
                verifiedHostFingerprint = knownHostsStore.lastVerifiedFingerprint,
                latencyMs = latency,
                statusDetail = "SSH OK (exit $exitCode · ${latency}ms)"
            )
        } finally {
            session.disconnect()
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun listSftpInternal(host: String, config: RemoteToolsConfig): Result<RemoteToolsState> = runCatching {
        val start = System.currentTimeMillis()
        val session = openJschSession(host, config)
        try {
            val sftp = session.openChannel("sftp") as ChannelSftp
            sftp.connect(5_000)
            val targetDir = config.remotePath.trim().ifBlank { "." }
            val resolvedDir = runCatching {
                sftp.cd(targetDir)
                sftp.pwd()
            }.getOrElse {
                sftp.pwd()
            }
            val rawVec = sftp.ls(resolvedDir) as Vector<ChannelSftp.LsEntry>
            val files = rawVec
                .filter { it.filename != "." && it.filename != ".." }
                .map { entry ->
                    RemoteFileEntry(
                        name = entry.filename,
                        fullPath = joinRemotePath(resolvedDir, entry.filename),
                        isDirectory = entry.attrs.isDir,
                        sizeBytes = entry.attrs.size
                    )
                }
                .sortedWith(compareByDescending<RemoteFileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
                .take(100)
            sftp.disconnect()
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            RemoteToolsState(
                isBusy = false,
                isReachable = true,
                protocol = RemoteToolProtocol.SFTP,
                banner = session.serverVersion ?: "SFTP/SSH-2.0",
                currentPath = resolvedDir,
                entries = files.map { formatEntryLine(it) },
                fileEntries = files,
                verifiedHostFingerprint = knownHostsStore.lastVerifiedFingerprint,
                latencyMs = latency,
                statusDetail = "SFTP OK · ${files.size} items · ${latency}ms"
            )
        } finally {
            session.disconnect()
        }
    }

    private fun uploadSftpStreamInternal(
        host: String,
        config: RemoteToolsConfig,
        remotePath: String,
        input: InputStream,
        totalBytes: Long,
        onProgress: (Long, Long) -> Unit
    ): Long {
        val session = openJschSession(host, config)
        try {
            val sftp = session.openChannel("sftp") as ChannelSftp
            sftp.connect(5_000)
            val counter = CountingInputStream(input, totalBytes, onProgress)
            sftp.put(counter, remotePath, ChannelSftp.OVERWRITE)
            sftp.disconnect()
            return counter.bytesRead
        } finally {
            session.disconnect()
        }
    }

    private fun downloadSftpStreamInternal(
        host: String,
        config: RemoteToolsConfig,
        remotePath: String,
        output: OutputStream,
        totalBytes: Long,
        onProgress: (Long, Long) -> Unit
    ): Long {
        val session = openJschSession(host, config)
        try {
            val sftp = session.openChannel("sftp") as ChannelSftp
            sftp.connect(5_000)
            val counter = CountingOutputStream(output, totalBytes, onProgress)
            sftp.get(remotePath, counter)
            counter.flush()
            sftp.disconnect()
            return counter.bytesWritten
        } finally {
            session.disconnect()
        }
    }

    private fun mkdirSftpInternal(host: String, config: RemoteToolsConfig, remotePath: String) {
        val session = openJschSession(host, config)
        try {
            val sftp = session.openChannel("sftp") as ChannelSftp
            sftp.connect(5_000)
            sftp.mkdir(remotePath)
            sftp.disconnect()
        } finally {
            session.disconnect()
        }
    }

    private fun deleteSftpInternal(host: String, config: RemoteToolsConfig, entry: RemoteFileEntry) {
        val session = openJschSession(host, config)
        try {
            val sftp = session.openChannel("sftp") as ChannelSftp
            sftp.connect(5_000)
            if (entry.isDirectory) sftp.rmdir(entry.fullPath) else sftp.rm(entry.fullPath)
            sftp.disconnect()
        } finally {
            session.disconnect()
        }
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
                val hint = if (protocol == RemoteToolProtocol.SFTP) {
                    "Add username & password in Settings to browse SFTP files"
                } else {
                    "Add username & password in Settings to execute SSH commands"
                }
                RemoteToolsState(
                    isBusy = false,
                    isReachable = true,
                    protocol = protocol,
                    banner = banner.ifBlank { "TCP open (no banner)" },
                    entries = listOfNotNull(banner.takeIf { it.isNotBlank() }, hint),
                    latencyMs = latency,
                    statusDetail = "${protocol.label} reachable · ${latency}ms"
                )
            }
        }

    // --- Full RFC 959 FTP Implementation ---

    private fun <T> withFtpSession(
        host: String,
        port: Int,
        user: String,
        pass: String,
        block: (ctrlOut: java.io.OutputStream, ctrlIn: BufferedReader, send: (String) -> String, banner: String) -> T
    ): T {
        Socket().use { ctrl ->
            ctrl.soTimeout = 7_000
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
            send("TYPE I")
            return try {
                block(out, reader, ::send, banner)
            } finally {
                runCatching { send("QUIT") }
            }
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
        withFtpSession(host, port, user, pass) { out, reader, send, banner ->
            if (path.isNotBlank() && path != "/") {
                send("CWD $path")
            }
            val pwdResp = send("PWD")
            val resolvedPath = Regex("\"([^\"]+)\"").find(pwdResp)?.groupValues?.getOrNull(1)
                ?: path.ifBlank { "/" }
            val pasvResp = send("PASV")
            val rawLines = parsePasvEndpoint(pasvResp)?.let { (rawPasvHost, dp) ->
                val dh = if (rawPasvHost == "0.0.0.0" || rawPasvHost.startsWith("127.")) host else rawPasvHost
                Socket().use { data ->
                    data.soTimeout = 6_000
                    data.connect(InetSocketAddress(dh, dp), 4_000)
                    out.write("LIST\r\n".toByteArray(Charsets.ISO_8859_1))
                    out.flush()
                    reader.readMultiLineFtp() // 150
                    val lines = data.getInputStream().bufferedReader().readLines().take(100)
                    reader.readMultiLineFtp() // 226
                    lines
                }
            }.orEmpty()
            val files = rawLines.mapNotNull { parseFtpListLine(it, resolvedPath) }
                .sortedWith(compareByDescending<RemoteFileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            RemoteToolsState(
                isBusy = false,
                isReachable = true,
                protocol = RemoteToolProtocol.FTP,
                banner = banner.lines().firstOrNull().orEmpty(),
                currentPath = resolvedPath,
                entries = if (files.isNotEmpty()) files.map { formatEntryLine(it) } else rawLines.ifEmpty { listOf(pwdResp.trim()) },
                fileEntries = files,
                latencyMs = latency,
                statusDetail = "FTP OK · ${files.size} items · ${latency}ms"
            )
        }
    }

    private fun uploadFtpStreamInternal(
        host: String,
        config: RemoteToolsConfig,
        remotePath: String,
        input: InputStream,
        totalBytes: Long,
        onProgress: (Long, Long) -> Unit
    ): Long = withFtpSession(host, config.port, config.username, config.password) { out, reader, send, _ ->
        val pasvResp = send("PASV")
        val (rawPasvHost, dp) = parsePasvEndpoint(pasvResp) ?: error("FTP PASV failed: $pasvResp")
        val dh = if (rawPasvHost == "0.0.0.0" || rawPasvHost.startsWith("127.")) host else rawPasvHost
        val written = Socket().use { data ->
            data.soTimeout = 15_000
            data.connect(InetSocketAddress(dh, dp), 4_000)
            out.write("STOR $remotePath\r\n".toByteArray(Charsets.ISO_8859_1))
            out.flush()
            val startResp = reader.readMultiLineFtp()
            if (!startResp.startsWith("1")) error("FTP STOR rejected: $startResp")
            data.getOutputStream().use { dataOut ->
                copyStreamWithProgress(input, dataOut, totalBytes, STREAM_BUFFER_BYTES, onProgress)
            }
        }
        val doneResp = reader.readMultiLineFtp()
        if (!doneResp.startsWith("2")) error("FTP upload failed: $doneResp")
        written
    }

    private fun downloadFtpStreamInternal(
        host: String,
        config: RemoteToolsConfig,
        remotePath: String,
        output: OutputStream,
        totalBytes: Long,
        onProgress: (Long, Long) -> Unit
    ): Long = withFtpSession(host, config.port, config.username, config.password) { out, reader, send, _ ->
        val pasvResp = send("PASV")
        val (rawPasvHost, dp) = parsePasvEndpoint(pasvResp) ?: error("FTP PASV failed: $pasvResp")
        val dh = if (rawPasvHost == "0.0.0.0" || rawPasvHost.startsWith("127.")) host else rawPasvHost
        val written = Socket().use { data ->
            data.soTimeout = 15_000
            data.connect(InetSocketAddress(dh, dp), 4_000)
            out.write("RETR $remotePath\r\n".toByteArray(Charsets.ISO_8859_1))
            out.flush()
            val startResp = reader.readMultiLineFtp()
            if (!startResp.startsWith("1")) error("FTP RETR rejected: $startResp")
            data.getInputStream().use { dataIn ->
                copyStreamWithProgress(dataIn, output, totalBytes, STREAM_BUFFER_BYTES, onProgress)
            }
        }
        reader.readMultiLineFtp() // 226
        written
    }

    private fun mkdirFtpInternal(host: String, config: RemoteToolsConfig, remotePath: String) {
        withFtpSession(host, config.port, config.username, config.password) { _, _, send, _ ->
            val resp = send("MKD $remotePath")
            if (!resp.startsWith("2")) error("FTP MKD failed: $resp")
        }
    }

    private fun deleteFtpInternal(host: String, config: RemoteToolsConfig, entry: RemoteFileEntry) {
        withFtpSession(host, config.port, config.username, config.password) { _, _, send, _ ->
            val cmd = if (entry.isDirectory) "RMD ${entry.fullPath}" else "DELE ${entry.fullPath}"
            val resp = send(cmd)
            if (!resp.startsWith("2")) error("FTP delete failed: $resp")
        }
    }

    // --- Full WebDAV Implementation ---

    private fun buildWebDavUrl(host: String, config: RemoteToolsConfig, path: String): String {
        val scheme = if (config.useHttpsForWebDav) "https" else "http"
        val cleanPath = path.trim().let { if (it.startsWith("/")) it else "/$it" }
        return "$scheme://$host:${config.port.coerceIn(1, 65535)}$cleanPath"
    }

    private fun Request.Builder.withOptionalBasicAuth(config: RemoteToolsConfig): Request.Builder {
        if (config.username.isNotBlank()) {
            header("Authorization", Credentials.basic(config.username.trim(), config.password))
        }
        return this
    }

    private fun listWebDav(host: String, config: RemoteToolsConfig): Result<RemoteToolsState> = runCatching {
        val cleanPath = config.remotePath.trim().let { if (it.startsWith("/")) it else "/$it" }
        val url = buildWebDavUrl(host, config, cleanPath)
        val xmlBody = """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:displayname/><d:resourcetype/><d:getcontentlength/></d:prop></d:propfind>"""
            .toRequestBody("application/xml".toMediaType())
        val req = Request.Builder()
            .url(url)
            .method("PROPFIND", xmlBody)
            .header("Depth", "1")
            .withOptionalBasicAuth(config)
            .build()
        val start = System.currentTimeMillis()
        DockHttpClients.shared.newCall(req).execute().use { res ->
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val body = res.body?.string().orEmpty()
            if (res.code == 401) error("WebDAV authentication required (401)")
            if (res.code !in 200..299 && res.code != 207) error("WebDAV HTTP ${res.code}")
            val files = parseWebDavMultistatus(body, cleanPath)
            RemoteToolsState(
                isBusy = false,
                isReachable = true,
                protocol = RemoteToolProtocol.WEBDAV,
                banner = "HTTP ${res.code} ${res.message}",
                currentPath = cleanPath,
                entries = if (files.isNotEmpty()) files.map { formatEntryLine(it) } else listOf(url),
                fileEntries = files,
                latencyMs = latency,
                statusDetail = "WebDAV OK (${res.code}) · ${files.size} entries · ${latency}ms"
            )
        }
    }

    private fun uploadWebDavStreamInternal(
        host: String,
        config: RemoteToolsConfig,
        remotePath: String,
        contentLength: Long,
        openInputStream: () -> InputStream?,
        onProgress: (Long, Long) -> Unit
    ): Long {
        val url = buildWebDavUrl(host, config, remotePath)
        val written = AtomicLong(0L)
        val streamingBody = object : RequestBody() {
            override fun contentType(): MediaType = "application/octet-stream".toMediaType()
            override fun contentLength(): Long = if (contentLength >= 0L) contentLength else -1L
            override fun writeTo(sink: BufferedSink) {
                val src = openInputStream() ?: error("Unable to open upload stream")
                src.use { input ->
                    val copied = copyStreamWithProgress(input, sink.outputStream(), contentLength, STREAM_BUFFER_BYTES, onProgress)
                    sink.flush()
                    written.set(copied)
                }
            }
        }
        val req = Request.Builder()
            .url(url)
            .put(streamingBody)
            .withOptionalBasicAuth(config)
            .build()
        DockHttpClients.shared.newCall(req).execute().use { res ->
            if (res.code !in 200..299) error("WebDAV PUT failed: HTTP ${res.code}")
        }
        return written.get()
    }

    private fun downloadWebDavStreamInternal(
        host: String,
        config: RemoteToolsConfig,
        remotePath: String,
        output: OutputStream,
        onProgress: (Long, Long) -> Unit
    ): Long {
        val url = buildWebDavUrl(host, config, remotePath)
        val req = Request.Builder()
            .url(url)
            .get()
            .withOptionalBasicAuth(config)
            .build()
        DockHttpClients.shared.newCall(req).execute().use { res ->
            if (res.code !in 200..299) error("WebDAV GET failed: HTTP ${res.code}")
            val body = res.body ?: return 0L
            val total = body.contentLength()
            return body.byteStream().use { input ->
                copyStreamWithProgress(input, output, total, STREAM_BUFFER_BYTES, onProgress)
            }
        }
    }

    private fun mkdirWebDavInternal(host: String, config: RemoteToolsConfig, remotePath: String) {
        val url = buildWebDavUrl(host, config, remotePath.trimEnd('/') + "/")
        val req = Request.Builder()
            .url(url)
            .method("MKCOL", ByteArray(0).toRequestBody(null))
            .withOptionalBasicAuth(config)
            .build()
        DockHttpClients.shared.newCall(req).execute().use { res ->
            if (res.code !in 200..299) error("WebDAV MKCOL failed: HTTP ${res.code}")
        }
    }

    private fun deleteWebDavInternal(host: String, config: RemoteToolsConfig, entry: RemoteFileEntry) {
        val url = buildWebDavUrl(host, config, entry.fullPath)
        val req = Request.Builder()
            .url(url)
            .delete()
            .withOptionalBasicAuth(config)
            .build()
        DockHttpClients.shared.newCall(req).execute().use { res ->
            if (res.code !in 200..299) error("WebDAV DELETE failed: HTTP ${res.code}")
        }
    }

    // --- Parsing & Formatting Helpers ---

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

    private class CountingInputStream(
        input: InputStream,
        private val totalBytes: Long,
        private val onProgress: (Long, Long) -> Unit
    ) : FilterInputStream(input) {
        var bytesRead: Long = 0L
            private set
        private var lastReported: Long = 0L

        override fun read(): Int {
            val b = super.read()
            if (b >= 0) record(1)
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) record(n.toLong())
            return n
        }

        private fun record(delta: Long) {
            bytesRead += delta
            if (bytesRead - lastReported >= STREAM_BUFFER_BYTES || (totalBytes > 0L && bytesRead >= totalBytes)) {
                lastReported = bytesRead
                onProgress(bytesRead, totalBytes)
            }
        }
    }

    private class CountingOutputStream(
        output: OutputStream,
        private val totalBytes: Long,
        private val onProgress: (Long, Long) -> Unit
    ) : FilterOutputStream(output) {
        var bytesWritten: Long = 0L
            private set
        private var lastReported: Long = 0L

        override fun write(b: Int) {
            out.write(b)
            record(1)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            if (len > 0) record(len.toLong())
        }

        private fun record(delta: Long) {
            bytesWritten += delta
            if (bytesWritten - lastReported >= STREAM_BUFFER_BYTES || (totalBytes > 0L && bytesWritten >= totalBytes)) {
                lastReported = bytesWritten
                onProgress(bytesWritten, totalBytes)
            }
        }
    }

    companion object {
        const val STREAM_BUFFER_BYTES = 32 * 1024

        /** Streams [input] into [output] in bounded chunks, reporting live byte progress without buffering in RAM. */
        fun copyStreamWithProgress(
            input: InputStream,
            output: OutputStream,
            totalBytes: Long = -1L,
            bufferSize: Int = STREAM_BUFFER_BYTES,
            onProgress: (bytesTransferred: Long, totalBytes: Long) -> Unit = { _, _ -> }
        ): Long {
            val buf = ByteArray(bufferSize.coerceIn(4096, 256 * 1024))
            var copied = 0L
            var lastReported = 0L
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                output.write(buf, 0, n)
                copied += n
                if (copied - lastReported >= buf.size) {
                    lastReported = copied
                    onProgress(copied, totalBytes)
                }
            }
            output.flush()
            onProgress(copied, totalBytes)
            return copied
        }

        fun joinRemotePath(baseDir: String, child: String): String {
            val cleanBase = baseDir.trim().ifBlank { "/" }.trimEnd('/')
            val cleanChild = child.trim().trimStart('/')
            return if (cleanBase.isEmpty()) "/$cleanChild" else "$cleanBase/$cleanChild"
        }

        fun parentRemotePath(path: String): String {
            val trimmed = path.trim().trimEnd('/')
            if (trimmed.isEmpty() || trimmed == "/") return "/"
            val idx = trimmed.lastIndexOf('/')
            return if (idx <= 0) "/" else trimmed.substring(0, idx)
        }

        fun formatEntryLine(entry: RemoteFileEntry): String {
            val prefix = if (entry.isDirectory) "[DIR] " else "      "
            val sizeTag = if (!entry.isDirectory && entry.sizeBytes >= 0L) " (${formatBytes(entry.sizeBytes)})" else ""
            return "$prefix${entry.name}$sizeTag"
        }

        fun formatBytes(bytes: Long): String = when {
            bytes >= 1024L * 1024L -> "${"%.1f".format(bytes / (1024f * 1024f))} MB"
            bytes >= 1024L -> "${bytes / 1024L} KB"
            else -> "$bytes B"
        }

        /** Parses UNIX (`drwxr-xr-x ... name`) or DOS (`01-01-25 12:00PM <DIR> name`) FTP LIST lines. */
        fun parseFtpListLine(line: String, parentDir: String): RemoteFileEntry? {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("total ", ignoreCase = true)) return null
            // UNIX format: drwxr-xr-x 2 user group 4096 Jan 01 12:00 dirname
            val unixRegex = Regex("""^([d\-lcbps])[rwxstST\-]{9}\s+\d+\s+\S+\s+\S+\s+(\d+)\s+\S+\s+\S+\s+\S+\s+(.+)$""")
            unixRegex.find(trimmed)?.let { m ->
                val isDir = m.groupValues[1] == "d"
                val size = m.groupValues[2].toLongOrNull() ?: -1L
                val rawName = m.groupValues[3].substringBefore(" -> ").trim()
                if (rawName == "." || rawName == "..") return null
                return RemoteFileEntry(rawName, joinRemotePath(parentDir, rawName), isDir, if (isDir) -1L else size)
            }
            // DOS format: 01-01-25  12:00PM       <DIR>          folder
            val dosRegex = Regex("""^\S+\s+\S+\s+(<DIR>|\d+)\s+(.+)$""")
            dosRegex.find(trimmed)?.let { m ->
                val sizeOrDir = m.groupValues[1]
                val isDir = sizeOrDir.equals("<DIR>", ignoreCase = true)
                val size = if (isDir) -1L else sizeOrDir.toLongOrNull() ?: -1L
                val rawName = m.groupValues[2].trim()
                if (rawName == "." || rawName == "..") return null
                return RemoteFileEntry(rawName, joinRemotePath(parentDir, rawName), isDir, size)
            }
            return RemoteFileEntry(trimmed, joinRemotePath(parentDir, trimmed), isDirectory = false)
        }

        /** Parses WebDAV `207 Multi-Status` XML responses into structured [RemoteFileEntry] items. */
        fun parseWebDavMultistatus(xml: String, currentPath: String): List<RemoteFileEntry> {
            val responseRegex = Regex(
                "<(?:[A-Za-z0-9_]+:)?response\\b[^>]*>(.*?)</(?:[A-Za-z0-9_]+:)?response>",
                setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
            )
            val hrefRegex = Regex("<(?:[A-Za-z0-9_]+:)?href[^>]*>([^<]+)</(?:[A-Za-z0-9_]+:)?href>", RegexOption.IGNORE_CASE)
            val lenRegex = Regex("<(?:[A-Za-z0-9_]+:)?getcontentlength[^>]*>(\\d+)</(?:[A-Za-z0-9_]+:)?getcontentlength>", RegexOption.IGNORE_CASE)
            val colRegex = Regex("<(?:[A-Za-z0-9_]+:)?collection\\s*/?>", RegexOption.IGNORE_CASE)

            val normalizedCurrent = currentPath.trimEnd('/').ifEmpty { "/" }
            val result = mutableListOf<RemoteFileEntry>()
            for (match in responseRegex.findAll(xml)) {
                val block = match.groupValues[1]
                val rawHref = hrefRegex.find(block)?.groupValues?.getOrNull(1)?.trim() ?: continue
                val pathOnly = rawHref
                    .removePrefix("http://").removePrefix("https://")
                    .let { if (rawHref.startsWith("http", ignoreCase = true)) "/" + it.substringAfter('/', "") else rawHref }
                val decoded = runCatching { URLDecoder.decode(pathOnly, "UTF-8") }.getOrDefault(pathOnly)
                val normalized = decoded.trimEnd('/').ifEmpty { "/" }
                if (normalized == normalizedCurrent) continue
                val isDir = colRegex.containsMatchIn(block) || rawHref.endsWith("/")
                val size = lenRegex.find(block)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: -1L
                val name = normalized.substringAfterLast('/').ifBlank { normalized }
                result.add(RemoteFileEntry(name = name, fullPath = normalized, isDirectory = isDir, sizeBytes = size))
            }
            return result
                .distinctBy { it.fullPath }
                .sortedWith(compareByDescending<RemoteFileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
                .take(100)
        }
    }
}
