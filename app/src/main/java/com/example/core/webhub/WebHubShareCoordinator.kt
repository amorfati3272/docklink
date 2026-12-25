package com.example.core.webhub

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.net.URLDecoder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Thread-safe, disk-backed coordinator for Web Hub file transfers (<= 4 MiB) and
 * time-boxed visible window preview sharing (2-minute TTL).
 *
 * Streams uploads and downloads through temporary files in [shareDir] (app cacheDir)
 * instead of holding full 4 MiB payloads on the JVM heap.
 */
class WebHubShareCoordinator(
    private val shareDir: File,
    private val scope: CoroutineScope
) {
    data class SharedFileMeta(
        val name: String,
        val sizeBytes: Long,
        val file: File,
        val epoch: Int,
        val createdAtMs: Long
    )

    class ConflictException(message: String) : Exception(message)
    class IncompleteUploadException(message: String) : Exception(message)

    private val stateLock = Any()
    private val sharingEpoch = AtomicInteger(0)
    private val uploadBusy = AtomicBoolean(false)
    private val previewFrameRef = AtomicReference<ByteArray?>(null)

    private val _incomingFile = MutableStateFlow<SharedFileMeta?>(null)
    val incomingFile: StateFlow<SharedFileMeta?> = _incomingFile.asStateFlow()

    private val _outgoingFile = MutableStateFlow<SharedFileMeta?>(null)
    val outgoingFile: StateFlow<SharedFileMeta?> = _outgoingFile.asStateFlow()

    private val _previewEnabled = MutableStateFlow(false)
    val previewEnabled: StateFlow<Boolean> = _previewEnabled.asStateFlow()

    private val _acceptingUpload = MutableStateFlow(false)
    val acceptingUpload: StateFlow<Boolean> = _acceptingUpload.asStateFlow()

    private var outgoingExpiryJob: Job? = null
    private var acceptExpiryJob: Job? = null
    private var previewExpiryJob: Job? = null

    init {
        purgeShareDir()
    }

    fun currentEpoch(): Int = sharingEpoch.get()

    fun setPreviewEnabled(enabled: Boolean) {
        synchronized(stateLock) {
            previewExpiryJob?.cancel()
            previewExpiryJob = null
            _previewEnabled.value = enabled
            if (!enabled) {
                previewFrameRef.set(null)
            } else {
                val epoch = sharingEpoch.get()
                previewExpiryJob = scope.launch {
                    delay(SHARE_TTL_MS)
                    synchronized(stateLock) {
                        if (epoch == sharingEpoch.get() && _previewEnabled.value) {
                            _previewEnabled.value = false
                            previewFrameRef.set(null)
                        }
                    }
                }
            }
        }
    }

    fun updatePreviewFrame(jpegBytes: ByteArray?, expectedEpoch: Int) {
        if (jpegBytes == null || jpegBytes.size > MAX_PREVIEW_FRAME_BYTES) {
            previewFrameRef.set(null)
            return
        }
        if (_previewEnabled.value && sharingEpoch.get() == expectedEpoch) {
            previewFrameRef.set(jpegBytes)
        } else {
            previewFrameRef.set(null)
        }
    }

    fun getPreviewFrame(): ByteArray? {
        return if (_previewEnabled.value) previewFrameRef.get() else null
    }

    fun isPreviewReady(): Boolean = _previewEnabled.value && previewFrameRef.get() != null

    fun setAcceptingUpload(enabled: Boolean) {
        synchronized(stateLock) {
            acceptExpiryJob?.cancel()
            acceptExpiryJob = null
            _acceptingUpload.value = enabled
            if (enabled) {
                val epoch = sharingEpoch.get()
                acceptExpiryJob = scope.launch {
                    delay(SHARE_TTL_MS)
                    synchronized(stateLock) {
                        if (epoch == sharingEpoch.get()) {
                            _acceptingUpload.value = false
                        }
                    }
                }
            }
        }
    }

    /**
     * Streams exactly [size] bytes from [input] into a temporary file under [shareDir].
     * Enforces single active upload, [FILE_LIMIT], and [sharingEpoch] validity.
     */
    fun acceptIncomingUpload(
        input: BufferedInputStream,
        size: Int,
        encodedName: String?
    ): SharedFileMeta {
        if (!_acceptingUpload.value || !uploadBusy.compareAndSet(false, true)) {
            throw ConflictException("Enable receiving on Android before uploading.")
        }
        val epoch = sharingEpoch.get()
        var tempFile: File? = null
        try {
            if (size <= 0 || size > FILE_LIMIT) {
                throw ConflictException("Upload must be between 1 byte and 4 MiB.")
            }
            val sanitizedName = sanitizeFileName(encodedName, fallback = "upload.bin")
            if (!shareDir.exists() && !shareDir.mkdirs()) {
                throw IOException("Unable to prepare cache directory for Web Hub transfer.")
            }
            val target = File(shareDir, "in_${epoch}_${System.nanoTime()}.bin")
            tempFile = target

            val buffer = ByteArray(STREAM_BUFFER_SIZE)
            var remaining = size
            target.outputStream().buffered(STREAM_BUFFER_SIZE).use { out ->
                while (remaining > 0) {
                    val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                    if (read < 0) {
                        throw IncompleteUploadException("Incomplete upload body")
                    }
                    out.write(buffer, 0, read)
                    remaining -= read
                }
                out.flush()
            }

            val committed = SharedFileMeta(
                name = sanitizedName,
                sizeBytes = size.toLong(),
                file = target,
                epoch = epoch,
                createdAtMs = System.currentTimeMillis()
            )
            synchronized(stateLock) {
                if (
                    epoch != sharingEpoch.get() ||
                    !_acceptingUpload.compareAndSet(true, false) ||
                    !_incomingFile.compareAndSet(null, committed)
                ) {
                    runCatching { target.delete() }
                    throw ConflictException("Transfer expired or replaced.")
                }
                acceptExpiryJob?.cancel()
                acceptExpiryJob = null
            }
            tempFile = null // Ownership transferred to _incomingFile
            return committed
        } finally {
            if (tempFile != null) {
                runCatching { tempFile.delete() }
            }
            uploadBusy.set(false)
        }
    }

    /**
     * Streams a user-selected document from SAF [uri] into a temporary file under [shareDir]
     * for 2 minutes of Web Hub download availability.
     */
    fun stageOutgoingUri(
        resolver: ContentResolver,
        uri: Uri,
        expectedEpoch: Int
    ): Result<SharedFileMeta> = runCatching {
        if (expectedEpoch != sharingEpoch.get()) {
            throw ConflictException("Sharing session was reset.")
        }
        val rawName = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        val cleanName = sanitizeFileName(rawName, fallback = "download.bin")
        if (!shareDir.exists() && !shareDir.mkdirs()) {
            throw IOException("Unable to prepare cache directory for Web Hub transfer.")
        }
        val target = File(shareDir, "out_${expectedEpoch}_${System.nanoTime()}.bin")
        var committed = false
        try {
            var totalBytes = 0L
            val source = resolver.openInputStream(uri)
                ?: throw IOException("Cannot read selected file")
            source.use { input ->
                target.outputStream().buffered(STREAM_BUFFER_SIZE).use { out ->
                    val buffer = ByteArray(STREAM_BUFFER_SIZE)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        totalBytes += n
                        require(totalBytes <= FILE_LIMIT) { "Selected file exceeds 4 MiB limit." }
                        out.write(buffer, 0, n)
                    }
                    out.flush()
                }
            }
            val meta = SharedFileMeta(
                name = cleanName,
                sizeBytes = totalBytes,
                file = target,
                epoch = expectedEpoch,
                createdAtMs = System.currentTimeMillis()
            )
            synchronized(stateLock) {
                if (expectedEpoch != sharingEpoch.get()) {
                    throw ConflictException("Sharing session was reset.")
                }
                val previous = _outgoingFile.value
                _outgoingFile.value = meta
                previous?.let { if (it.file != target) runCatching { it.file.delete() } }
                outgoingExpiryJob?.cancel()
                outgoingExpiryJob = scope.launch {
                    delay(SHARE_TTL_MS)
                    synchronized(stateLock) {
                        if (_outgoingFile.compareAndSet(meta, null)) {
                            runCatching { meta.file.delete() }
                        }
                    }
                }
            }
            committed = true
            meta
        } finally {
            if (!committed) {
                runCatching { target.delete() }
            }
        }
    }

    fun snapshotOutgoing(): SharedFileMeta? {
        val current = _outgoingFile.value ?: return null
        return if (current.file.exists()) current else null
    }

    fun streamFileTo(file: File, output: OutputStream) {
        file.inputStream().buffered(STREAM_BUFFER_SIZE).use { input ->
            val buffer = ByteArray(STREAM_BUFFER_SIZE)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                output.write(buffer, 0, n)
            }
            output.flush()
        }
    }

    fun saveIncomingToUri(
        resolver: ContentResolver,
        uri: Uri,
        expected: SharedFileMeta
    ): Result<Unit> = runCatching {
        check(_incomingFile.value === expected && expected.file.exists()) {
            "Uploaded file is no longer available."
        }
        val out = resolver.openOutputStream(uri)
            ?: throw IOException("Cannot write to destination file.")
        out.use { stream ->
            streamFileTo(expected.file, stream)
        }
        synchronized(stateLock) {
            if (_incomingFile.compareAndSet(expected, null)) {
                runCatching { expected.file.delete() }
            }
        }
    }

    fun discardIncoming() {
        synchronized(stateLock) {
            val prev = _incomingFile.value
            _incomingFile.value = null
            prev?.let { runCatching { it.file.delete() } }
        }
    }

    fun clearSharing() {
        synchronized(stateLock) {
            sharingEpoch.incrementAndGet()
            outgoingExpiryJob?.cancel()
            outgoingExpiryJob = null
            acceptExpiryJob?.cancel()
            acceptExpiryJob = null
            previewExpiryJob?.cancel()
            previewExpiryJob = null

            _acceptingUpload.value = false
            _previewEnabled.value = false
            previewFrameRef.set(null)

            val oldOut = _outgoingFile.value
            _outgoingFile.value = null
            oldOut?.let { runCatching { it.file.delete() } }

            val oldIn = _incomingFile.value
            _incomingFile.value = null
            oldIn?.let { runCatching { it.file.delete() } }

            purgeShareDir()
        }
    }

    private fun purgeShareDir() {
        runCatching {
            if (shareDir.exists()) {
                shareDir.listFiles()?.forEach { child ->
                    if (child.isFile) runCatching { child.delete() }
                }
            }
        }
    }

    companion object {
        const val FILE_LIMIT = WebHubTemplates.FILE_LIMIT
        const val SHARE_TTL_MS = 120_000L
        private const val MAX_PREVIEW_FRAME_BYTES = 2 * 1024 * 1024
        private const val STREAM_BUFFER_SIZE = 8192

        fun sanitizeFileName(rawEncoded: String?, fallback: String): String {
            val decoded = runCatching {
                URLDecoder.decode(rawEncoded.orEmpty(), "UTF-8")
            }.getOrNull() ?: rawEncoded.orEmpty()
            return decoded
                .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                .trim(' ', '.')
                .take(100)
                .takeIf { it.isNotEmpty() }
                ?: fallback
        }
    }
}
