package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.view.View
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.example.R
import com.example.core.cast.WebVideoStreamSniffer
import com.example.core.link.transports.LinkSecurityPolicy
import com.example.core.network.DockHttpClients
import java.io.ByteArrayInputStream

private data class PendingWebViewSslPrompt(
    val host: String,
    val handler: SslErrorHandler
)

/**
 * Hardened WebView wrapper with automatic WebView ProxyController routing
 * (for Embedded Tailnet / Embedded WireGuard local HTTP bridges), HTTP(S)-only
 * navigation filtering, optional Web Caster media sniffing & ad/popup blocking,
 * and a user-confirmed SSL prompt for private LAN / Tailnet self-signed certificates.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ProxiedWebView(
    initialUrl: String,
    proxyRule: String?,
    modifier: Modifier = Modifier,
    autoSyncUrl: Boolean = false,
    blockPopups: Boolean = false,
    sslProceedTestTag: String = "proxied_webview_ssl_proceed",
    sslCancelTestTag: String = "proxied_webview_ssl_cancel",
    onWebViewReady: (WebView?) -> Unit = {},
    onProxyAppliedChange: (Boolean) -> Unit = {},
    onProgressChanged: ((Int) -> Unit)? = null,
    onTitleChanged: ((String) -> Unit)? = null,
    onPageStarted: ((url: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit)? = null,
    onPageFinished: ((url: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit)? = null,
    onMediaUrlIntercepted: ((url: String, headers: Map<String, String>) -> Unit)? = null,
    onPopupBlocked: ((url: String) -> Unit)? = null,
    onEnterFullscreenVideo: ((view: View, callback: WebChromeClient.CustomViewCallback) -> Unit)? = null,
    onExitFullscreenVideo: (() -> Unit)? = null,
    onDownloadRequested: ((url: String, userAgent: String, contentDisposition: String, mimeType: String) -> Unit)? = null
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pendingSsl by remember { mutableStateOf<PendingWebViewSslPrompt?>(null) }

    val latestOnWebViewReady by rememberUpdatedState(onWebViewReady)
    val latestOnProxyAppliedChange by rememberUpdatedState(onProxyAppliedChange)
    val latestOnProgressChanged by rememberUpdatedState(onProgressChanged)
    val latestOnTitleChanged by rememberUpdatedState(onTitleChanged)
    val latestOnPageStarted by rememberUpdatedState(onPageStarted)
    val latestOnPageFinished by rememberUpdatedState(onPageFinished)
    val latestBlockPopups by rememberUpdatedState(blockPopups)
    val latestOnMediaUrlIntercepted by rememberUpdatedState(onMediaUrlIntercepted)
    val latestOnPopupBlocked by rememberUpdatedState(onPopupBlocked)
    val latestOnEnterFullscreenVideo by rememberUpdatedState(onEnterFullscreenVideo)
    val latestOnExitFullscreenVideo by rememberUpdatedState(onExitFullscreenVideo)
    val latestOnDownloadRequested by rememberUpdatedState(onDownloadRequested)

    LaunchedEffect(proxyRule) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            if (!proxyRule.isNullOrBlank()) {
                runCatching {
                    val cfg = ProxyConfig.Builder()
                        .addProxyRule(proxyRule)
                        .addBypassRule("127.0.0.1")
                        .addBypassRule("localhost")
                        .build()
                    ProxyController.getInstance().setProxyOverride(cfg, { it.run() }) {
                        latestOnProxyAppliedChange(true)
                    }
                }
            } else {
                runCatching {
                    ProxyController.getInstance().clearProxyOverride({ it.run() }) {
                        latestOnProxyAppliedChange(false)
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingSsl?.handler?.cancel()
            pendingSsl = null
            if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                runCatching {
                    ProxyController.getInstance().clearProxyOverride({ it.run() }) {}
                }
            }
            webViewRef?.destroy()
            webViewRef = null
            latestOnWebViewReady(null)
        }
    }

    pendingSsl?.let { prompt ->
        AlertDialog(
            onDismissRequest = {
                prompt.handler.cancel()
                pendingSsl = null
            },
            title = { Text(stringResource(R.string.tailnet_browser_ssl_title)) },
            text = { Text(stringResource(R.string.tailnet_browser_ssl_body, prompt.host)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        prompt.handler.proceed()
                        pendingSsl = null
                    },
                    modifier = Modifier.testTag(sslProceedTestTag)
                ) {
                    Text(stringResource(R.string.tailnet_browser_ssl_proceed))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        prompt.handler.cancel()
                        pendingSsl = null
                    },
                    modifier = Modifier.testTag(sslCancelTestTag)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.setSupportZoom(true)
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        latestOnProgressChanged?.invoke(newProgress)
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank()) {
                            latestOnTitleChanged?.invoke(title)
                        }
                    }

                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        if (view != null && callback != null) {
                            latestOnEnterFullscreenVideo?.invoke(view, callback)
                        } else {
                            super.onShowCustomView(view, callback)
                        }
                    }

                    override fun onHideCustomView() {
                        latestOnExitFullscreenVideo?.invoke()
                        super.onHideCustomView()
                    }
                }

                setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                    if (!url.isNullOrBlank()) {
                        latestOnDownloadRequested?.invoke(
                            url,
                            userAgent.orEmpty(),
                            contentDisposition.orEmpty(),
                            mimeType.orEmpty()
                        )
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val rawUrl = request?.url?.toString().orEmpty()
                        val scheme = request?.url?.scheme?.lowercase().orEmpty()
                        if (scheme != "http" && scheme != "https") return true
                        if (latestBlockPopups && WebVideoStreamSniffer.isLikelyAdOrPopupUrl(rawUrl)) {
                            latestOnPopupBlocked?.invoke(rawUrl)
                            return true
                        }
                        return false
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val rawUrl = request?.url?.toString().orEmpty()
                        if (rawUrl.isNotBlank()) {
                            if (latestBlockPopups && WebVideoStreamSniffer.isLikelyAdOrPopupUrl(rawUrl)) {
                                latestOnPopupBlocked?.invoke(rawUrl)
                                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                            }
                            latestOnMediaUrlIntercepted?.let { listener ->
                                val headers = request?.requestHeaders ?: emptyMap()
                                listener(rawUrl, headers)
                            }
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        latestOnPageStarted?.invoke(
                            url,
                            view?.canGoBack() == true,
                            view?.canGoForward() == true
                        )
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        latestOnPageFinished?.invoke(
                            url,
                            view?.canGoBack() == true,
                            view?.canGoForward() == true
                        )
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?
                    ) {
                        if (handler == null) return
                        val host = runCatching { Uri.parse(error?.url.orEmpty()).host.orEmpty() }
                            .getOrDefault("")
                        val isLocalOrTailnet = DockHttpClients.isTailnetHost(host) ||
                            LinkSecurityPolicy.isPrivateOrLocalHost(host)
                        if (isLocalOrTailnet && host.isNotBlank()) {
                            pendingSsl = PendingWebViewSslPrompt(host = host, handler = handler)
                        } else {
                            handler.cancel()
                        }
                    }
                }

                webViewRef = this
                latestOnWebViewReady(this)
                tag = initialUrl
                if (initialUrl.isNotBlank()) {
                    loadUrl(initialUrl)
                }
            }
        },
        update = { wv ->
            webViewRef = wv
            latestOnWebViewReady(wv)
            if (autoSyncUrl && initialUrl.isNotBlank() && wv.tag != initialUrl) {
                wv.tag = initialUrl
                wv.loadUrl(initialUrl)
            }
        },
        modifier = modifier
    )
}
