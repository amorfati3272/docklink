package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.example.core.network.DockHttpClients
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
        withContext(Dispatchers.IO) {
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

                    val picked = if (preferPlayStoreVariant) {
                        apkAssets.firstOrNull {
                            it.fileName.contains("wear-playstore", ignoreCase = true)
                        } ?: apkAssets.firstOrNull {
                            it.fileName.contains("wear", ignoreCase = true)
                        }
                    } else {
                        apkAssets.firstOrNull {
                            it.fileName.contains("wear", ignoreCase = true) &&
                                !it.fileName.contains("playstore", ignoreCase = true)
                        } ?: apkAssets.firstOrNull {
                            it.fileName.contains("wear", ignoreCase = true)
                        }
                    } ?: error("No Wear OS APK asset found in GitHub release $tag.")

                    picked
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
        runCatching {
            val helper = RemoteActivityHelper(context)
            val intent = Intent(Intent.ACTION_VIEW)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setData(Uri.parse("market://details?id=$packageName"))
            val future = helper.startRemoteActivity(intent)
            future.addListener(
                {
                    runCatching { future.get() }
                        .onSuccess { onResult(Result.success(Unit)) }
                        .onFailure { onResult(Result.failure(it)) }
                },
                ContextCompat.getMainExecutor(context)
            )
        }.onFailure { err ->
            onResult(Result.failure(err))
        }
    }

    fun openReleasesPage(context: Context): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_RELEASES_URL))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
