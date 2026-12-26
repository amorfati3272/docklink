package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.example.core.link.transports.WearDataLayerTransport
import com.example.core.network.DockHttpClients
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Helpers for installing DockLink on a paired Wear OS watch either via the watch's
 * Play Store (`RemoteActivityHelper`) or by fetching the latest Wear APK from
 * `amorfati3272/docklink` GitHub Releases and pushing it over Wireless ADB.
 */
object WearInstallHelper {

    const val PLAY_STORE_PACKAGE = "com.aistudio.docklink.v7k2mx"
    const val GITHUB_RELEASES_API = "https://api.github.com/repos/amorfati3272/docklink/releases/latest"
    const val GITHUB_RELEASES_URL = "https://github.com/amorfati3272/docklink/releases/latest"

    private val ALLOWED_DOWNLOAD_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    private val downloadClient by lazy {
        DockHttpClients.shared.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    data class GitHubApkAsset(
        val tagName: String,
        val fileName: String,
        val downloadUrl: String,
        val sizeBytes: Long
    )

    private fun isAllowedHttpsUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host in ALLOWED_DOWNLOAD_HOSTS || host.endsWith(".githubusercontent.com")
    }

    suspend fun fetchLatestWearApkAsset(preferPlayStoreVariant: Boolean): Result<GitHubApkAsset> =
        fetchLatestReleaseApkAsset(isWatchTarget = true, preferPlayStoreVariant = preferPlayStoreVariant)

    suspend fun fetchLatestMobileApkAsset(preferPlayStoreVariant: Boolean): Result<GitHubApkAsset> =
        fetchLatestReleaseApkAsset(isWatchTarget = false, preferPlayStoreVariant = preferPlayStoreVariant)

    private suspend fun fetchLatestReleaseApkAsset(
        isWatchTarget: Boolean,
        preferPlayStoreVariant: Boolean
    ): Result<GitHubApkAsset> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(GITHUB_RELEASES_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "DockLink-Android")
                .build()
            downloadClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("GitHub API returned HTTP ${resp.code}. Check that a release is published at amorfati3272/docklink.")
                }
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "latest")
                val assets = json.optJSONArray("assets")
                    ?: error("Latest GitHub release ($tag) has no attached APK files.")

                val apkAssets = mutableListOf<GitHubApkAsset>()
                for (i in 0 until assets.length()) {
                    val obj = assets.optJSONObject(i) ?: continue
                    val name = obj.optString("name")
                    val url = obj.optString("browser_download_url")
                    val size = obj.optLong("size", 0L)
                    if (name.endsWith(".apk", ignoreCase = true) && isAllowedHttpsUrl(url)) {
                        apkAssets.add(GitHubApkAsset(tag, name, url, size))
                    }
                }

                selectReleaseApkAsset(
                    apkAssets = apkAssets,
                    isWatchTarget = isWatchTarget,
                    preferPlayStoreVariant = preferPlayStoreVariant
                ) ?: error(
                    if (isWatchTarget) "No Wear OS APK asset found in GitHub release $tag."
                    else "No DockLink APK asset found in GitHub release $tag."
                )
            }
        }
    }

    internal fun selectReleaseApkAsset(
        apkAssets: List<GitHubApkAsset>,
        isWatchTarget: Boolean,
        preferPlayStoreVariant: Boolean
    ): GitHubApkAsset? {
        if (apkAssets.isEmpty()) return null
        return if (isWatchTarget) {
            if (preferPlayStoreVariant) {
                apkAssets.firstOrNull { it.fileName.contains("wear-playstore", ignoreCase = true) }
                    ?: apkAssets.firstOrNull { it.fileName.contains("wear", ignoreCase = true) }
            } else {
                apkAssets.firstOrNull {
                    it.fileName.contains("wear", ignoreCase = true) &&
                        !it.fileName.contains("playstore", ignoreCase = true)
                } ?: apkAssets.firstOrNull { it.fileName.contains("wear", ignoreCase = true) }
            }
        } else {
            val mobileApks = apkAssets.filter { asset ->
                val lower = asset.fileName.lowercase()
                !lower.contains("wear") &&
                    !lower.contains("control") &&
                    !lower.contains("scrcpy") &&
                    !lower.contains("stream")
            }
            if (preferPlayStoreVariant) {
                mobileApks.firstOrNull { it.fileName.contains("playstore", ignoreCase = true) }
                    ?: mobileApks.firstOrNull()
            } else {
                mobileApks.firstOrNull { !it.fileName.contains("playstore", ignoreCase = true) }
                    ?: mobileApks.firstOrNull()
            }
        }
    }

    suspend fun downloadAssetToFile(
        asset: GitHubApkAsset,
        destFile: File,
        onProgress: (percent: Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(isAllowedHttpsUrl(asset.downloadUrl)) {
                "Blocked unexpected download host for ${asset.fileName}"
            }
            val request = Request.Builder()
                .url(asset.downloadUrl)
                .header("User-Agent", "DockLink-Android")
                .build()
            downloadClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Download failed (HTTP ${resp.code})")
                }
                val finalUrl = resp.request.url.toString()
                require(isAllowedHttpsUrl(finalUrl)) {
                    "Blocked redirect to unexpected host"
                }
                val body = resp.body ?: error("Empty download response")
                val total = if (body.contentLength() > 0L) body.contentLength() else asset.sizeBytes
                var copied = 0L
                var lastPct = -1
                body.byteStream().use { input ->
                    destFile.outputStream().use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            copied += read
                            if (total > 0L) {
                                val pct = ((copied * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct >= lastPct + 5 || pct == 100) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
                if (destFile.length() <= 0L) {
                    error("Downloaded APK file is empty")
                }
                destFile
            }
        }
    }

    fun openOnWatchPlayStore(
        context: Context,
        packageName: String = PLAY_STORE_PACKAGE,
        onResult: (Result<Unit>) -> Unit
    ) {
        val intent = Intent(Intent.ACTION_VIEW)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setData(Uri.parse("market://details?id=$packageName"))

        runCatching {
            val nodeClient = Wearable.getNodeClient(context)
            nodeClient.connectedNodes
                .addOnSuccessListener { rawNodes ->
                    val nodes = rawNodes.orEmpty().sortedByDescending { it.isNearby }
                    if (nodes.isEmpty()) {
                        onResult(
                            Result.failure(
                                IllegalStateException(
                                    "No paired Wear OS watch connected over Bluetooth/Play Services (4000). Check Wear OS / Galaxy Wearable connection or use 'Get Wear APK' via ADB."
                                )
                            )
                        )
                        return@addOnSuccessListener
                    }
                    tryStartRemotePlayStoreOnNodes(
                        context = context,
                        helper = RemoteActivityHelper(context),
                        intent = intent,
                        nodes = nodes,
                        index = 0,
                        onResult = onResult
                    )
                }
                .addOnFailureListener { err ->
                    onResult(
                        Result.failure(
                            IllegalStateException(WearDataLayerTransport.formatWearLinkError(err))
                        )
                    )
                }
        }.onFailure { err ->
            onResult(
                Result.failure(
                    IllegalStateException(WearDataLayerTransport.formatWearLinkError(err))
                )
            )
        }
    }

    private fun tryStartRemotePlayStoreOnNodes(
        context: Context,
        helper: RemoteActivityHelper,
        intent: Intent,
        nodes: List<Node>,
        index: Int,
        onResult: (Result<Unit>) -> Unit
    ) {
        val targetNode = nodes[index]
        runCatching {
            val future = helper.startRemoteActivity(intent, targetNode.id)
            future.addListener(
                {
                    runCatching { future.get() }
                        .onSuccess { onResult(Result.success(Unit)) }
                        .onFailure { err ->
                            if (index + 1 < nodes.size && WearDataLayerTransport.isTargetNodeNotConnectedError(err)) {
                                tryStartRemotePlayStoreOnNodes(context, helper, intent, nodes, index + 1, onResult)
                            } else {
                                onResult(
                                    Result.failure(
                                        IllegalStateException(WearDataLayerTransport.formatWearLinkError(err))
                                    )
                                )
                            }
                        }
                },
                ContextCompat.getMainExecutor(context)
            )
        }.onFailure { err ->
            if (index + 1 < nodes.size && WearDataLayerTransport.isTargetNodeNotConnectedError(err)) {
                tryStartRemotePlayStoreOnNodes(context, helper, intent, nodes, index + 1, onResult)
            } else {
                onResult(
                    Result.failure(
                        IllegalStateException(WearDataLayerTransport.formatWearLinkError(err))
                    )
                )
            }
        }
    }

    fun openReleasesPage(context: Context): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_RELEASES_URL))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
