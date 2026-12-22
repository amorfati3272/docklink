package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.webkit.WebSettings
import android.webkit.WebView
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.link.transports.LinkSecurityPolicy
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.core.wireguard.EmbeddedWireGuardState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.Stop
import com.example.ui.theme.MonoTextStyle

data class BrowserBookmark(
    val label: String,
    val url: String
)

/**
 * Built-in browser supporting DockLink's Embedded Tailnet proxy, Embedded WireGuard bridge,
 * system VPN detection, smooth pill URL bar, and compact bookmark chips.
 */
@Composable
fun BuiltInWebBrowserOverlay(
    initialUrl: String,
    initialTitle: String,
    tailnetState: EmbeddedTailnetState,
    systemTailscaleActive: Boolean,
    wireguardState: EmbeddedWireGuardState = EmbeddedWireGuardState(),
    systemWireGuardActive: Boolean = false,
    bookmarks: List<BrowserBookmark>,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember(initialUrl) { mutableStateOf(normalizeBrowserUrl(initialUrl)) }
    var addressDraft by remember(initialUrl) { mutableStateOf(normalizeBrowserUrl(initialUrl)) }
    var isUrlFocused by remember { mutableStateOf(false) }
    var pageTitle by remember(initialTitle) { mutableStateOf(initialTitle.ifBlank { "Built-in Browser" }) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(false) }
    var proxyApplied by remember { mutableStateOf(false) }

    fun navigateTo(raw: String) {
        val safe = normalizeBrowserUrl(raw)
        if (safe.isBlank()) return
        currentUrl = safe
        addressDraft = safe
        focusManager.clearFocus()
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
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = pageTitle,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val tailnetLive = tailnetState.isConnected && tailnetState.hasActiveTailnetTransport
                            val (routeLabel, dotColor, badgeContainer) = when {
                                tailnetLive && proxyApplied -> Triple(
                                    "TAILNET PROXY :${tailnetState.localBridgePort}",
                                    MaterialTheme.colorScheme.secondary,
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                )
                                tailnetLive -> Triple(
                                    "EMBEDDED TAILNET",
                                    MaterialTheme.colorScheme.secondary,
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                )
                                tailnetState.localProxyAvailable -> Triple(
                                    "PROXY OFFLINE :${tailnetState.localBridgePort}",
                                    MaterialTheme.colorScheme.tertiary,
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                                )
                                wireguardState.isConnected && proxyApplied -> Triple(
                                    "WG PROXY :${wireguardState.localBridgePort}",
                                    MaterialTheme.colorScheme.tertiary,
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                                )
                                wireguardState.isConnected -> Triple(
                                    "WIREGUARD BRIDGE",
                                    MaterialTheme.colorScheme.tertiary,
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                                )
                                systemTailscaleActive -> Triple(
                                    "TAILSCALE VPN",
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f)
                                )
                                systemWireGuardActive -> Triple(
                                    "WIREGUARD VPN",
                                    MaterialTheme.colorScheme.tertiary,
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                                )
                                else -> Triple(
                                    "DIRECT",
                                    MaterialTheme.colorScheme.outline,
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            }
                            TelemetryPill(
                                label = routeLabel,
                                dotColor = dotColor,
                                containerColor = badgeContainer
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

                    // Smooth Pill Address Bar + Desktop toggle + External fallback
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val isHttps = currentUrl.startsWith("https://", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isUrlFocused) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                }
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isHttps) Icons.Filled.Lock else Icons.Filled.Language,
                                    contentDescription = null,
                                    tint = if (isHttps) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (addressDraft.isEmpty()) {
                                        Text(
                                            text = "https://my-pc.tailnet.ts.net",
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = addressDraft,
                                        onValueChange = { addressDraft = it },
                                        singleLine = true,
                                        textStyle = MonoTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Uri,
                                            imeAction = ImeAction.Go
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onGo = { navigateTo(addressDraft) }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { isUrlFocused = it.isFocused }
                                            .testTag("tailnet_browser_url_input")
                                    )
                                }
                                if (addressDraft.isNotEmpty() && addressDraft != currentUrl) {
                                    IconButton(
                                        onClick = { navigateTo(addressDraft) },
                                        modifier = Modifier.testTag("tailnet_browser_go_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Go",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else if (isUrlFocused && addressDraft.isNotEmpty()) {
                                    IconButton(
                                        onClick = { addressDraft = "" },
                                        modifier = Modifier.testTag("tailnet_browser_clear_url_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear URL",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }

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
                        if (!(tailnetState.isConnected && tailnetState.hasActiveTailnetTransport) && !wireguardState.isConnected) {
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

                    // Compact Chip-Sized Bookmarks Strip
                    if (bookmarks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            bookmarks.forEach { bm ->
                                val selected = currentUrl.startsWith(bm.url, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { navigateTo(bm.url) },
                                    shape = RoundedCornerShape(99.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                    ),
                                    label = {
                                        Text(
                                            text = bm.label,
                                            style = MonoTextStyle.copy(fontSize = 11.sp),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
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
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }

            // WebView Content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                ProxiedWebView(
                    initialUrl = currentUrl,
                    proxyRule = tailnetState.localProxyRule ?: wireguardState.localProxyRule,
                    autoSyncUrl = false,
                    sslProceedTestTag = "tailnet_browser_ssl_proceed",
                    sslCancelTestTag = "tailnet_browser_ssl_cancel",
                    onWebViewReady = { webViewRef = it },
                    onProxyAppliedChange = { proxyApplied = it },
                    onProgressChanged = { progress = it },
                    onTitleChanged = { pageTitle = it },
                    onPageStarted = { url, back, forward ->
                        isLoading = true
                        if (!url.isNullOrBlank()) {
                            currentUrl = url
                            addressDraft = url
                        }
                        canGoBack = back
                        canGoForward = forward
                    },
                    onPageFinished = { url, back, forward ->
                        isLoading = false
                        progress = 100
                        if (!url.isNullOrBlank()) {
                            currentUrl = url
                            addressDraft = url
                        }
                        canGoBack = back
                        canGoForward = forward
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
