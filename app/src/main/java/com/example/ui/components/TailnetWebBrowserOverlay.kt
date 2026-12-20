package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.example.R
import com.example.core.link.transports.LinkSecurityPolicy
import com.example.core.network.DockHttpClients
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.ui.theme.MonoTextStyle

data class TailnetBrowserBookmark(
    val label: String,
    val url: String
)

private data class PendingSslPrompt(
    val host: String,
    val handler: SslErrorHandler
)

/**
 * Full-featured built-in Tailnet & Web Hub browser.
 *
 * When DockLink's embedded Tailnet proxy is active, automatically applies `androidx.webkit`
 * `ProxyController` override so `*.ts.net` and `100.64.0.0/10` pages load right inside DockLink
 * even though external system browsers cannot reach the app-private Tailnet connection.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TailnetWebBrowserOverlay(
    initialUrl: String,
    initialTitle: String,
    tailnetState: EmbeddedTailnetState,
    systemTailscaleActive: Boolean,
    bookmarks: List<TailnetBrowserBookmark>,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember(initialUrl) { mutableStateOf(normalizeBrowserUrl(initialUrl)) }
    var addressDraft by remember(initialUrl) { mutableStateOf(normalizeBrowserUrl(initialUrl)) }
    var pageTitle by remember(initialTitle) { mutableStateOf(initialTitle.ifBlank { "Tailnet Browser" }) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(false) }
    var proxyApplied by remember { mutableStateOf(false) }
    var pendingSsl by remember { mutableStateOf<PendingSslPrompt?>(null) }

    // Apply WebView proxy override when Embedded Tailnet local bridge is active
    LaunchedEffect(tailnetState.localProxyRule) {
        val proxyRule = tailnetState.localProxyRule
        if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            if (!proxyRule.isNullOrBlank()) {
                runCatching {
                    val cfg = ProxyConfig.Builder()
                        .addProxyRule(proxyRule)
                        .addBypassRule("127.0.0.1")
                        .addBypassRule("localhost")
                        .build()
                    ProxyController.getInstance().setProxyOverride(cfg, { it.run() }) {
                        proxyApplied = true
                    }
                }
            } else {
                runCatching {
                    ProxyController.getInstance().clearProxyOverride({ it.run() }) {
                        proxyApplied = false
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
        }
    }

    fun navigateTo(raw: String) {
        val safe = normalizeBrowserUrl(raw)
        if (safe.isBlank()) return
        currentUrl = safe
        addressDraft = safe
        webViewRef?.loadUrl(safe)
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    pendingSsl?.let { prompt ->
        AlertDialog(
            onDismissRequest = {
                prompt.handler.cancel()
                pendingSsl = null
            },
            title = { Text(stringResource(R.string.tailnet_browser_ssl_title)) },
            text = {
                Text(stringResource(R.string.tailnet_browser_ssl_body, prompt.host))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        prompt.handler.proceed()
                        pendingSsl = null
                    },
                    modifier = Modifier.testTag("tailnet_browser_ssl_proceed")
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
                    modifier = Modifier.testTag("tailnet_browser_ssl_cancel")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("tailnet_web_browser_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Chrome Bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("tailnet_browser_close_btn")
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.action_close)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pageTitle,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val routeLabel = when {
                                tailnetState.isConnected && proxyApplied -> "EMBEDDED PROXY :${tailnetState.localBridgePort}"
                                tailnetState.isConnected -> "EMBEDDED TAILNET"
                                systemTailscaleActive -> "TAILSCALE APP"
                                else -> "DIRECT"
                            }
                            TelemetryPill(
                                label = routeLabel,
                                dotColor = when {
                                    tailnetState.isConnected -> MaterialTheme.colorScheme.primary
                                    systemTailscaleActive -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            )
                        }
                        IconButton(
                            onClick = { webViewRef?.takeIf { it.canGoBack() }?.goBack() },
                            enabled = canGoBack,
                            modifier = Modifier.testTag("tailnet_browser_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        IconButton(
                            onClick = { webViewRef?.takeIf { it.canGoForward() }?.goForward() },
                            enabled = canGoForward,
                            modifier = Modifier.testTag("tailnet_browser_forward_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                        }
                        IconButton(
                            onClick = {
                                if (isLoading) webViewRef?.stopLoading() else webViewRef?.reload()
                            },
                            modifier = Modifier.testTag("tailnet_browser_reload_btn")
                        ) {
                            Icon(
                                imageVector = if (isLoading) Icons.Filled.Stop else Icons.Filled.Refresh,
                                contentDescription = if (isLoading) "Stop" else "Reload"
                            )
                        }
                    }

                    // Address bar + Desktop toggle + External fallback
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = addressDraft,
                            onValueChange = { addressDraft = it },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (currentUrl.startsWith("https://")) Icons.Filled.Lock else Icons.Filled.Language,
                                    contentDescription = null,
                                    tint = if (currentUrl.startsWith("https://")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            placeholder = { Text("https://my-pc.tailnet.ts.net") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(onGo = { navigateTo(addressDraft) }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tailnet_browser_url_input")
                        )
                        IconButton(
                            onClick = {
                                desktopMode = !desktopMode
                                webViewRef?.let { wv ->
                                    wv.settings.userAgentString = if (desktopMode) {
                                        DESKTOP_USER_AGENT
                                    } else {
                                        WebSettings.getDefaultUserAgent(context)
                                    }
                                    wv.settings.useWideViewPort = desktopMode
                                    wv.settings.loadWithOverviewMode = desktopMode
                                    wv.reload()
                                }
                            },
                            modifier = Modifier.testTag("tailnet_browser_desktop_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DesktopWindows,
                                contentDescription = stringResource(R.string.tailnet_browser_desktop_mode),
                                tint = if (desktopMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!tailnetState.isConnected) {
                            IconButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("tailnet_browser_external_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = stringResource(R.string.tailnet_browser_open_external)
                                )
                            }
                        }
                    }

                    // Quick Tailnet & Web Hub Bookmarks strip
                    if (bookmarks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            bookmarks.forEach { bm ->
                                val selected = currentUrl.startsWith(bm.url, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { navigateTo(bm.url) },
                                    label = { Text(bm.label, maxLines = 1) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isLoading && progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // WebView Content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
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
                                    progress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) pageTitle = title
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                    // Block non-HTTP(S) schemes inside the built-in Tailnet browser
                                    return scheme != "http" && scheme != "https"
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isLoading = true
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        addressDraft = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    progress = 100
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        addressDraft = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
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
                                        // Prompt user explicitly for self-signed Tailnet/LAN certs (e.g. Sunshine :47990)
                                        pendingSsl = PendingSslPrompt(host = host, handler = handler)
                                    } else {
                                        handler.cancel()
                                    }
                                }
                            }

                            webViewRef = this
                            if (currentUrl.isNotBlank()) {
                                loadUrl(currentUrl)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("tailnet_browser_webview")
                )
            }
        }
    }
}

private fun normalizeBrowserUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val lower = trimmed.lowercase()
    if (lower.startsWith("http://") || lower.startsWith("https://")) return trimmed
    if (lower.contains("://")) return ""
    val hostPart = lower.substringBefore('/').substringBefore('?').substringBefore(':')
    val scheme = if (hostPart.endsWith(".ts.net") || !LinkSecurityPolicy.isPrivateOrLocalHost(hostPart)) {
        "https"
    } else {
        "http"
    }
    return "$scheme://$trimmed"
}

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
