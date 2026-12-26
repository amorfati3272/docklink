package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.cast.DetectedWebMedia
import com.example.core.cast.WebVideoStreamSniffer
import com.example.core.link.transports.LinkSecurityPolicy
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.core.wireguard.EmbeddedWireGuardState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Bookmark
import com.example.ui.icons.filled.BookmarkAdded
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Stop
import com.example.ui.theme.MonoTextStyle
import org.json.JSONArray

data class BrowserBookmark(
    val label: String,
    val url: String
)

/**
 * Built-in browser with streamlined single-row address bar, thumb-friendly bottom toolbar,
 * collapsible bookmarks & route drawer, popup/ad blocker, and integrated Web Video Caster
 * (live HLS/DASH/MP4/audio/subtitle stream sniffer + LAN DLNA/AirPlay/DIAL/DockLink/ADB casting).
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
    adbDeviceConnected: Boolean = false,
    adbDeviceLabel: String? = null,
    onCastToLocalStage: (url: String, title: String, mimeType: String) -> Unit = { _, _, _ -> },
    onCastToAdbDevice: (url: String, mimeType: String) -> Unit = { _, _ -> },
    onNotify: (String) -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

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

    // Streamlined layout & Web Video Caster state
    var showBookmarksBar by remember { mutableStateOf(false) }
    var blockPopups by remember { mutableStateOf(true) }
    var blockedPopupsCount by remember { mutableIntStateOf(0) }
    var showCasterSheet by remember { mutableStateOf(false) }

    val customBookmarks = remember { mutableStateListOf<BrowserBookmark>() }
    val allBookmarks = remember(bookmarks, customBookmarks.size) {
        (bookmarks + customBookmarks).distinctBy { it.url }
    }

    val detectedVideos = remember { mutableStateListOf<DetectedWebMedia>() }
    val detectedSubtitles = remember { mutableStateListOf<DetectedWebMedia>() }
    val castQueue = remember { mutableStateListOf<DetectedWebMedia>() }

    fun recordDetectedMedia(candidate: DetectedWebMedia) {
        mainHandler.post {
            if (candidate.isSubtitle) {
                if (detectedSubtitles.none { it.url == candidate.url }) {
                    detectedSubtitles.add(0, candidate)
                    if (detectedSubtitles.size > 16) detectedSubtitles.removeAt(detectedSubtitles.lastIndex)
                }
            } else {
                if (detectedVideos.none { it.url == candidate.url }) {
                    detectedVideos.add(0, candidate)
                    if (detectedVideos.size > 32) detectedVideos.removeAt(detectedVideos.lastIndex)
                }
            }
        }
    }

    fun scanDomForVideos() {
        val wv = webViewRef ?: return
        wv.evaluateJavascript(DOM_MEDIA_SNIFFER_JS) { rawJson ->
            if (rawJson.isNullOrBlank() || rawJson == "null") return@evaluateJavascript
            runCatching {
                val unquoted = rawJson.trim().let {
                    if (it.startsWith("\"") && it.endsWith("\"")) {
                        it.substring(1, it.length - 1)
                            .replace("\\\"", "\"")
                            .replace("\\\\", "\\")
                    } else {
                        it
                    }
                }
                val arr = JSONArray(unquoted)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val u = obj.optString("url").trim()
                    val mime = obj.optString("mime").trim().ifBlank { null }
                    val kind = obj.optString("kind").trim()
                    if (u.startsWith("http://") || u.startsWith("https://")) {
                        val classified = WebVideoStreamSniffer.classifyUrl(
                            rawUrl = u,
                            pageTitle = pageTitle,
                            referer = currentUrl,
                            mimeHint = mime ?: if (kind == "track") "text/vtt" else if (kind == "video") "video/mp4" else null
                        )
                        if (classified != null) {
                            recordDetectedMedia(classified)
                        }
                    }
                }
            }
        }
    }

    fun navigateTo(raw: String) {
        val safe = normalizeBrowserUrl(raw)
        if (safe.isBlank()) return
        currentUrl = safe
        addressDraft = safe
        focusManager.clearFocus()
        webViewRef?.loadUrl(safe)
    }

    BackHandler {
        when {
            showCasterSheet -> showCasterSheet = false
            webViewRef?.canGoBack() == true -> webViewRef?.goBack()
            else -> onClose()
        }
    }

    val tailnetLive = tailnetState.isConnected && tailnetState.hasActiveTailnetTransport
    val (routeLabel, routeDotColor, routeBadgeContainer) = when {
        tailnetLive && proxyApplied -> Triple(
            "TAILNET :${tailnetState.localBridgePort}",
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        )
        tailnetLive -> Triple(
            "TAILNET",
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        )
        tailnetState.localProxyAvailable -> Triple(
            "PROXY OFF",
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        )
        wireguardState.isConnected && proxyApplied -> Triple(
            "WG :${wireguardState.localBridgePort}",
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
        )
        wireguardState.isConnected -> Triple(
            "WIREGUARD",
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        )
        systemTailscaleActive -> Triple(
            "TAILSCALE",
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f)
        )
        systemWireGuardActive -> Triple(
            "WG VPN",
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        )
        else -> Triple(
            "DIRECT",
            MaterialTheme.colorScheme.outline,
            MaterialTheme.colorScheme.surfaceContainerHigh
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
            // Streamlined Single-Row Top Address Chrome
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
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

                        // Compact Pill Omnibox
                        val isHttps = currentUrl.startsWith("https://", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isUrlFocused) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                }
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(routeDotColor)
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (isHttps) Icons.Filled.Lock else Icons.Filled.Language,
                                    contentDescription = null,
                                    tint = if (isHttps) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 11.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (addressDraft.isEmpty()) {
                                        Text(
                                            text = "Search or enter URL",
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

                    // Collapsible Bookmarks + Route Info Drawer
                    AnimatedVisibility(visible = showBookmarksBar) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = pageTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                TelemetryPill(
                                    label = routeLabel,
                                    dotColor = routeDotColor,
                                    containerColor = routeBadgeContainer
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        if (currentUrl.isNotBlank() && allBookmarks.none { it.url == currentUrl }) {
                                            customBookmarks.add(
                                                BrowserBookmark(
                                                    label = pageTitle.take(18).ifBlank { "Saved" },
                                                    url = currentUrl
                                                )
                                            )
                                            onNotify("Bookmarked ${pageTitle.take(24)}")
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                    },
                                    label = { Text("Save Page", style = MonoTextStyle.copy(fontSize = 11.sp)) },
                                    modifier = Modifier.testTag("tailnet_browser_add_bookmark_btn")
                                )
                                allBookmarks.forEach { bm ->
                                    val selected = currentUrl.startsWith(bm.url, ignoreCase = true)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            navigateTo(bm.url)
                                            showBookmarksBar = false
                                        },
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

            // WebView Content (Maximized viewport)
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
                    blockPopups = blockPopups,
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
                        scanDomForVideos()
                    },
                    onMediaUrlIntercepted = { url, headers ->
                        val detected = WebVideoStreamSniffer.classifyUrl(
                            rawUrl = url,
                            pageTitle = pageTitle,
                            referer = headers["Referer"] ?: currentUrl
                        )
                        if (detected != null) {
                            recordDetectedMedia(detected)
                        }
                    },
                    onPopupBlocked = {
                        mainHandler.post { blockedPopupsCount += 1 }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("tailnet_browser_webview")
                )
            }

            // Ergonomic Bottom Navigation & Web Video Caster Toolbar
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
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
                        onClick = { showBookmarksBar = !showBookmarksBar },
                        modifier = Modifier.testTag("tailnet_browser_bookmarks_btn")
                    ) {
                        Icon(
                            imageVector = if (showBookmarksBar) Icons.Filled.BookmarkAdded else Icons.Filled.Bookmark,
                            contentDescription = "Bookmarks & Route",
                            tint = if (showBookmarksBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Primary Web Video Caster Pill CTA
                    val streamCount = detectedVideos.size
                    FilledTonalButton(
                        onClick = {
                            scanDomForVideos()
                            showCasterSheet = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = if (streamCount > 0) {
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            ButtonDefaults.filledTonalButtonColors()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tailnet_browser_web_caster_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cast,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (streamCount > 0) "Cast ($streamCount)" else "Cast",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    IconButton(
                        onClick = {
                            blockPopups = !blockPopups
                            onNotify(
                                if (blockPopups) {
                                    "Popup & ad blocker enabled ($blockedPopupsCount blocked)"
                                } else {
                                    "Popup & ad blocker paused"
                                }
                            )
                        },
                        modifier = Modifier.testTag("tailnet_browser_adblock_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Toggle popup and ad blocker",
                            tint = if (blockPopups) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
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

                    if (!tailnetLive && !wireguardState.isConnected) {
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
            }
        }
    }

    if (showCasterSheet) {
        WebVideoCasterSheet(
            detectedVideos = detectedVideos,
            detectedSubtitles = detectedSubtitles,
            castQueue = castQueue,
            currentPageUrl = currentUrl,
            currentPageTitle = pageTitle,
            adbDeviceConnected = adbDeviceConnected,
            adbDeviceLabel = adbDeviceLabel,
            onRescanPage = {
                scanDomForVideos()
                onNotify("Scanned page for video & subtitle streams")
            },
            onAddToQueue = { item ->
                if (castQueue.none { it.url == item.url }) {
                    castQueue.add(item)
                }
            },
            onRemoveFromQueue = { url ->
                castQueue.removeAll { it.url == url }
            },
            onClearDetected = {
                detectedVideos.clear()
                detectedSubtitles.clear()
            },
            onCastToLocalStage = onCastToLocalStage,
            onCastToAdbDevice = onCastToAdbDevice,
            onStatusMessage = onNotify,
            onDismiss = { showCasterSheet = false }
        )
    }
}

private fun normalizeBrowserUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val lower = trimmed.lowercase()
    if (lower.startsWith("http://") || lower.startsWith("https://")) return trimmed
    if (lower.contains("://")) return ""
    // Treat plain search phrases with spaces as DuckDuckGo search queries
    if (trimmed.contains(' ') || (!trimmed.contains('.') && !trimmed.contains(':'))) {
        val encoded = Uri.encode(trimmed)
        return "https://duckduckgo.com/?q=$encoded"
    }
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

private const val DOM_MEDIA_SNIFFER_JS = """
(function() {
  var out = [];
  function push(u, m, k) {
    if (!u || typeof u !== 'string') return;
    if (u.indexOf('http://') === 0 || u.indexOf('https://') === 0) {
      out.push({url: u, mime: m || '', kind: k || 'video'});
    }
  }
  document.querySelectorAll('video, audio').forEach(function(el) {
    var k = el.tagName.toLowerCase();
    push(el.currentSrc || el.src, el.getAttribute('type') || '', k);
    el.querySelectorAll('source').forEach(function(s) {
      push(s.src, s.type || '', k);
    });
    el.querySelectorAll('track').forEach(function(t) {
      push(t.src, 'text/vtt', 'track');
    });
  });
  return JSON.stringify(out);
})();
"""
