package com.example.ui.components

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.core.cast.DetectedWebMedia
import com.example.core.cast.WebVideoStreamSniffer
import com.example.core.link.transports.LinkSecurityPolicy
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.core.wireguard.EmbeddedWireGuardState
import com.example.ui.components.common.HeaderActionGrid
import com.example.ui.components.common.HeaderActionItem
import com.example.ui.components.common.HeaderActionTone
import com.example.ui.components.common.HeaderDrawerCard
import com.example.ui.components.common.HeaderDrawerDivider
import com.example.ui.components.common.HeaderDrawerSectionLabel
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Bookmark
import com.example.ui.icons.filled.BookmarkAdded
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Stop
import com.example.ui.theme.MonoTextStyle
import org.json.JSONArray
import org.json.JSONObject

data class BrowserBookmark(
    val label: String,
    val url: String
)

private enum class BrowserDrawerPanel {
    NONE,
    BOOKMARKS,
    TOOLS
}

/**
 * Built-in browser with clean domain-first address bar (auto-selects full URL on tap),
 * optional Top or Bottom 5-button toolbar, unified 3-zone Tools & persisted Bookmarks drawers,
 * Find in Page, fullscreen HTML5 video playback, zero-permission DownloadManager support,
 * popup/ad blocker, and integrated Web Caster.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun BuiltInWebBrowserOverlay(
    initialUrl: String,
    initialTitle: String,
    tailnetState: EmbeddedTailnetState,
    systemTailscaleActive: Boolean,
    wireguardState: EmbeddedWireGuardState = EmbeddedWireGuardState(),
    systemWireGuardActive: Boolean = false,
    bookmarks: List<BrowserBookmark>,
    customBookmarksRaw: String = "",
    toolbarAtTop: Boolean = true,
    onSetToolbarAtTop: (Boolean) -> Unit = {},
    onSaveCustomBookmarksRaw: (String) -> Unit = {},
    adbDeviceConnected: Boolean = false,
    adbDeviceLabel: String? = null,
    onCastToLocalStage: (url: String, title: String, mimeType: String, referer: String?) -> Unit = { _, _, _, _ -> },
    onCastToAdbDevice: (url: String, mimeType: String) -> Unit = { _, _ -> },
    onNotify: (String) -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val urlFocusRequester = remember { FocusRequester() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val defaultBrowserTitle = stringResource(R.string.browser_default_title)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember(initialUrl) { mutableStateOf(normalizeBrowserUrl(initialUrl)) }
    var addressFieldValue by remember(initialUrl) {
        val norm = normalizeBrowserUrl(initialUrl)
        mutableStateOf(TextFieldValue(norm))
    }
    var isUrlFocused by remember { mutableStateOf(false) }
    var pageTitle by remember(initialTitle) { mutableStateOf(initialTitle.ifBlank { defaultBrowserTitle }) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(false) }
    var proxyApplied by remember { mutableStateOf(false) }

    // Drawers, Find-in-Page, Adblock, Fullscreen Video & Web Caster state
    var activeDrawer by remember { mutableStateOf(BrowserDrawerPanel.NONE) }
    var blockPopups by remember { mutableStateOf(true) }
    var blockedPopupsCount by remember { mutableIntStateOf(0) }
    var showCasterSheet by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var fullscreenVideoView by remember { mutableStateOf<View?>(null) }
    var fullscreenVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Persisted custom bookmarks
    val customBookmarks = remember { mutableStateListOf<BrowserBookmark>() }
    LaunchedEffect(customBookmarksRaw) {
        val decoded = decodeBrowserBookmarks(customBookmarksRaw)
        customBookmarks.clear()
        customBookmarks.addAll(decoded)
    }

    fun persistCustomBookmarks() {
        onSaveCustomBookmarksRaw(encodeBrowserBookmarks(customBookmarks))
    }

    val detectedVideos = remember { mutableStateListOf<DetectedWebMedia>() }
    val detectedSubtitles = remember { mutableStateListOf<DetectedWebMedia>() }
    val castQueue = remember { mutableStateListOf<DetectedWebMedia>() }

    DisposableEffect(Unit) {
        onDispose {
            fullscreenVideoCallback?.onCustomViewHidden()
            fullscreenVideoCallback = null
            fullscreenVideoView = null
        }
    }

    fun exitFullscreenVideo() {
        fullscreenVideoCallback?.onCustomViewHidden()
        fullscreenVideoCallback = null
        fullscreenVideoView = null
    }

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
        addressFieldValue = TextFieldValue(safe)
        activeDrawer = BrowserDrawerPanel.NONE
        focusManager.clearFocus()
        webViewRef?.loadUrl(safe)
    }

    fun closeFindBar() {
        showFindBar = false
        findQuery = ""
        webViewRef?.clearMatches()
    }

    fun handleDownload(url: String, userAgent: String, contentDisposition: String, mimeType: String) {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType).ifBlank { "download" }
        val enqueued = runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return@runCatching false
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                if (mimeType.isNotBlank()) setMimeType(mimeType)
                val cookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                if (!cookies.isNullOrBlank()) addRequestHeader("cookie", cookies)
                if (userAgent.isNotBlank()) addRequestHeader("User-Agent", userAgent)
                setTitle(fileName)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            dm.enqueue(request)
            true
        }.getOrDefault(false)

        if (enqueued) {
            onNotify(context.getString(R.string.browser_download_started, fileName))
        } else {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    BackHandler {
        when {
            fullscreenVideoView != null -> exitFullscreenVideo()
            showCasterSheet -> showCasterSheet = false
            showFindBar -> closeFindBar()
            activeDrawer != BrowserDrawerPanel.NONE -> activeDrawer = BrowserDrawerPanel.NONE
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

    val isCurrentPageBookmarked = customBookmarks.any { it.url == currentUrl } ||
        bookmarks.any { it.url == currentUrl }
    val streamCount = detectedVideos.size

    // Reusable 5-button navigation & Cast toolbar (placed at Top or Bottom per preference)
    val browserToolbar: @Composable () -> Unit = {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = if (toolbarAtTop) 1.dp else 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tailnet_browser_toolbar")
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
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.browser_nav_back)
                    )
                }
                IconButton(
                    onClick = { webViewRef?.takeIf { it.canGoForward() }?.goForward() },
                    enabled = canGoForward,
                    modifier = Modifier.testTag("tailnet_browser_forward_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.browser_nav_forward)
                    )
                }

                // Primary Web Caster Pill CTA
                FilledTonalButton(
                    onClick = {
                        activeDrawer = BrowserDrawerPanel.NONE
                        scanDomForVideos()
                        showCasterSheet = true
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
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
                        text = if (streamCount > 0) {
                            stringResource(R.string.browser_cast_count_fmt, streamCount)
                        } else {
                            stringResource(R.string.browser_cast_label)
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                IconButton(
                    onClick = {
                        activeDrawer = if (activeDrawer == BrowserDrawerPanel.BOOKMARKS) {
                            BrowserDrawerPanel.NONE
                        } else {
                            BrowserDrawerPanel.BOOKMARKS
                        }
                    },
                    modifier = Modifier.testTag("tailnet_browser_bookmarks_btn")
                ) {
                    Icon(
                        imageVector = if (activeDrawer == BrowserDrawerPanel.BOOKMARKS || isCurrentPageBookmarked) {
                            Icons.Filled.BookmarkAdded
                        } else {
                            Icons.Filled.Bookmark
                        },
                        contentDescription = stringResource(R.string.browser_bookmarks_title),
                        tint = if (activeDrawer == BrowserDrawerPanel.BOOKMARKS) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                IconButton(
                    onClick = {
                        activeDrawer = if (activeDrawer == BrowserDrawerPanel.TOOLS) {
                            BrowserDrawerPanel.NONE
                        } else {
                            BrowserDrawerPanel.TOOLS
                        }
                    },
                    modifier = Modifier.testTag("tailnet_browser_tools_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.browser_tools_title),
                        tint = if (activeDrawer == BrowserDrawerPanel.TOOLS) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }

    // Reusable Bookmarks & Tools drawer (renders near whichever edge hosts the toolbar)
    val browserDrawers: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = activeDrawer == BrowserDrawerPanel.BOOKMARKS,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            HeaderDrawerCard(
                maxHeight = 320.dp,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = pageTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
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

                HeaderDrawerDivider()

                // Save / Remove current page action
                val existingCustomIndex = customBookmarks.indexOfFirst { it.url == currentUrl }
                HeaderActionGrid(
                    columns = 1,
                    items = listOf(
                        if (existingCustomIndex >= 0) {
                            HeaderActionItem(
                                label = stringResource(R.string.browser_remove_bookmark),
                                icon = Icons.Filled.Delete,
                                tone = HeaderActionTone.DESTRUCTIVE,
                                testTag = "tailnet_browser_remove_bookmark_btn",
                                onClick = {
                                    customBookmarks.removeAt(existingCustomIndex)
                                    persistCustomBookmarks()
                                    onNotify(context.getString(R.string.browser_bookmark_removed))
                                }
                            )
                        } else {
                            HeaderActionItem(
                                label = stringResource(R.string.browser_save_page),
                                icon = Icons.Filled.Add,
                                selected = true,
                                tone = HeaderActionTone.PRIMARY,
                                testTag = "tailnet_browser_add_bookmark_btn",
                                onClick = {
                                    if (currentUrl.isNotBlank() && customBookmarks.none { it.url == currentUrl }) {
                                        val cleanLabel = pageTitle.trim().take(24).ifBlank {
                                            formatDisplayHost(currentUrl)
                                        }
                                        customBookmarks.add(0, BrowserBookmark(cleanLabel, currentUrl))
                                        persistCustomBookmarks()
                                        onNotify(context.getString(R.string.browser_bookmarked_fmt, cleanLabel))
                                    }
                                }
                            )
                        }
                    )
                )

                if (customBookmarks.isNotEmpty()) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.browser_saved_bookmarks_header))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        customBookmarks.forEach { bm ->
                            val selected = currentUrl.startsWith(bm.url, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { navigateTo(bm.url) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            customBookmarks.removeAll { it.url == bm.url }
                                            persistCustomBookmarks()
                                            onNotify(context.getString(R.string.browser_bookmark_removed))
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.browser_remove_bookmark),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(99.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                ),
                                label = {
                                    Text(
                                        text = bm.label,
                                        style = MonoTextStyle.copy(fontSize = 11.sp),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                if (bookmarks.isNotEmpty()) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.browser_quick_links_header))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        bookmarks.forEach { bm ->
                            val selected = currentUrl.startsWith(bm.url, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { navigateTo(bm.url) },
                                shape = RoundedCornerShape(99.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                ),
                                label = {
                                    Text(
                                        text = bm.label,
                                        style = MonoTextStyle.copy(fontSize = 11.sp),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = activeDrawer == BrowserDrawerPanel.TOOLS,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            HeaderDrawerCard(
                maxHeight = 360.dp,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                // Page tools in a compact 2-column grid (includes 1-tap Top/Bottom bar switch)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.browser_tools_header))
                    val adblockSubtitle = if (blockPopups && blockedPopupsCount > 0) {
                        stringResource(R.string.browser_blocked_count_fmt, blockedPopupsCount)
                    } else null
                    val toolItems = buildList {
                        add(
                            HeaderActionItem(
                                label = stringResource(R.string.tailnet_browser_desktop_mode),
                                icon = Icons.Filled.DesktopWindows,
                                selected = desktopMode,
                                testTag = "tailnet_browser_desktop_btn",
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
                                    activeDrawer = BrowserDrawerPanel.NONE
                                }
                            )
                        )
                        add(
                            HeaderActionItem(
                                label = stringResource(R.string.browser_adblock_label),
                                subtitle = adblockSubtitle,
                                icon = Icons.Filled.Security,
                                selected = blockPopups,
                                tone = HeaderActionTone.SECONDARY,
                                testTag = "tailnet_browser_adblock_btn",
                                onClick = {
                                    blockPopups = !blockPopups
                                    onNotify(
                                        if (blockPopups) {
                                            context.getString(R.string.browser_adblock_enabled_fmt, blockedPopupsCount)
                                        } else {
                                            context.getString(R.string.browser_adblock_paused)
                                        }
                                    )
                                }
                            )
                        )
                        add(
                            HeaderActionItem(
                                label = stringResource(R.string.browser_find_in_page),
                                icon = Icons.Filled.Search,
                                selected = showFindBar,
                                testTag = "tailnet_browser_find_btn",
                                onClick = {
                                    showFindBar = !showFindBar
                                    if (!showFindBar) {
                                        closeFindBar()
                                    }
                                    activeDrawer = BrowserDrawerPanel.NONE
                                }
                            )
                        )
                        add(
                            HeaderActionItem(
                                label = stringResource(
                                    R.string.browser_toolbar_pos_fmt,
                                    stringResource(if (toolbarAtTop) R.string.browser_toolbar_top else R.string.browser_toolbar_bottom)
                                ),
                                icon = if (toolbarAtTop) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                selected = toolbarAtTop,
                                testTag = "tailnet_browser_toolbar_toggle_btn",
                                onClick = { onSetToolbarAtTop(!toolbarAtTop) }
                            )
                        )
                        add(
                            HeaderActionItem(
                                label = stringResource(R.string.browser_share_url),
                                icon = Icons.Filled.Share,
                                testTag = "tailnet_browser_share_url_btn",
                                onClick = {
                                    runCatching {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, pageTitle)
                                            putExtra(Intent.EXTRA_TEXT, currentUrl)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(
                                                shareIntent,
                                                context.getString(R.string.browser_share_url)
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                    activeDrawer = BrowserDrawerPanel.NONE
                                }
                            )
                        )
                        if (!tailnetLive && !wireguardState.isConnected) {
                            add(
                                HeaderActionItem(
                                    label = stringResource(R.string.tailnet_browser_open_external),
                                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                                    testTag = "tailnet_browser_external_btn",
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                        activeDrawer = BrowserDrawerPanel.NONE
                                    }
                                )
                            )
                        }
                    }
                    HeaderActionGrid(items = toolItems, columns = 2)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tailnet_web_browser_overlay")
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Address Chrome (+ optional top toolbar & drawers)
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

                            // Clean domain-first Pill Omnibox (expands + auto-selects full URL on tap)
                            val isHttps = currentUrl.startsWith("https://", ignoreCase = true)
                            val displayHost = remember(currentUrl) { formatDisplayHost(currentUrl) }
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
                                            .then(
                                                if (!isUrlFocused) {
                                                    Modifier.combinedClickable(
                                                        onClick = { urlFocusRequester.requestFocus() },
                                                        onLongClick = {
                                                            if (currentUrl.isNotBlank()) {
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                                cm?.setPrimaryClip(ClipData.newPlainText("URL", currentUrl))
                                                                onNotify(context.getString(R.string.browser_url_copied))
                                                            }
                                                        }
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(vertical = 11.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (!isUrlFocused && currentUrl.isNotBlank()) {
                                            Text(
                                                text = displayHost,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else if (addressFieldValue.text.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.browser_url_placeholder),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = addressFieldValue,
                                            onValueChange = { addressFieldValue = it },
                                            singleLine = true,
                                            textStyle = if (isUrlFocused) {
                                                MonoTextStyle.copy(color = MaterialTheme.colorScheme.onSurface)
                                            } else {
                                                MonoTextStyle.copy(color = Color.Transparent)
                                            },
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Uri,
                                                imeAction = ImeAction.Go
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onGo = { navigateTo(addressFieldValue.text) }
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(urlFocusRequester)
                                                .onFocusChanged { focusState ->
                                                    val nowFocused = focusState.isFocused
                                                    if (nowFocused && !isUrlFocused) {
                                                        addressFieldValue = TextFieldValue(
                                                            text = currentUrl,
                                                            selection = TextRange(0, currentUrl.length)
                                                        )
                                                    } else if (!nowFocused && isUrlFocused) {
                                                        addressFieldValue = TextFieldValue(currentUrl)
                                                    }
                                                    isUrlFocused = nowFocused
                                                }
                                                .testTag("tailnet_browser_url_input")
                                        )
                                    }
                                    if (isUrlFocused && addressFieldValue.text.isNotEmpty() && addressFieldValue.text != currentUrl) {
                                        IconButton(
                                            onClick = { navigateTo(addressFieldValue.text) },
                                            modifier = Modifier.testTag("tailnet_browser_go_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = stringResource(R.string.browser_action_go),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else if (isUrlFocused && addressFieldValue.text.isNotEmpty()) {
                                        IconButton(
                                            onClick = { addressFieldValue = TextFieldValue("") },
                                            modifier = Modifier.testTag("tailnet_browser_clear_url_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = stringResource(R.string.browser_clear_url),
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
                                    contentDescription = stringResource(
                                        if (isLoading) R.string.action_stop else R.string.browser_action_reload
                                    )
                                )
                            }
                        }

                        // Find in Page bar
                        AnimatedVisibility(visible = showFindBar) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (findQuery.isEmpty()) {
                                                Text(
                                                    text = stringResource(R.string.browser_find_placeholder),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                                    maxLines = 1
                                                )
                                            }
                                            BasicTextField(
                                                value = findQuery,
                                                onValueChange = { next ->
                                                    findQuery = next
                                                    if (next.isBlank()) {
                                                        webViewRef?.clearMatches()
                                                    } else {
                                                        webViewRef?.findAllAsync(next)
                                                    }
                                                },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurface
                                                ),
                                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("tailnet_browser_find_input")
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { webViewRef?.findNext(false) },
                                    enabled = findQuery.isNotBlank()
                                ) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowUp,
                                        contentDescription = stringResource(R.string.browser_find_prev)
                                    )
                                }
                                IconButton(
                                    onClick = { webViewRef?.findNext(true) },
                                    enabled = findQuery.isNotBlank()
                                ) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.browser_find_next)
                                    )
                                }
                                IconButton(onClick = { closeFindBar() }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.action_close)
                                    )
                                }
                            }
                        }

                        if (toolbarAtTop) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            browserToolbar()
                            browserDrawers()
                        }
                    }
                }

                if (isLoading && progress in 1..99) {
                    com.example.ui.components.common.DockLinearProgressBar(
                        progress = { progress / 100f },
                        nodeCount = 5,
                        height = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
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
                                if (!isUrlFocused) {
                                    addressFieldValue = TextFieldValue(url)
                                }
                            }
                            canGoBack = back
                            canGoForward = forward
                        },
                        onPageFinished = { url, back, forward ->
                            isLoading = false
                            progress = 100
                            if (!url.isNullOrBlank()) {
                                currentUrl = url
                                if (!isUrlFocused) {
                                    addressFieldValue = TextFieldValue(url)
                                }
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
                        onEnterFullscreenVideo = { view, callback ->
                            fullscreenVideoCallback?.onCustomViewHidden()
                            fullscreenVideoView = view
                            fullscreenVideoCallback = callback
                        },
                        onExitFullscreenVideo = {
                            fullscreenVideoView = null
                            fullscreenVideoCallback = null
                        },
                        onDownloadRequested = { url, ua, disp, mime ->
                            handleDownload(url, ua, disp, mime)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("tailnet_browser_webview")
                    )
                }

                // Optional Bottom Toolbar + Drawers when toolbarAtTop is false
                if (!toolbarAtTop) {
                    browserDrawers()
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    browserToolbar()
                }
            }
        }

        // Fullscreen HTML5 Video Container (for YouTube / web players)
        fullscreenVideoView?.let { customView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("tailnet_browser_fullscreen_video")
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            (customView.parent as? ViewGroup)?.removeView(customView)
                            addView(
                                customView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showCasterSheet) {
        WebCasterSheet(
            detectedVideos = detectedVideos,
            detectedSubtitles = detectedSubtitles,
            castQueue = castQueue,
            currentPageUrl = currentUrl,
            currentPageTitle = pageTitle,
            adbDeviceConnected = adbDeviceConnected,
            adbDeviceLabel = adbDeviceLabel,
            onRescanPage = {
                scanDomForVideos()
                onNotify(context.getString(R.string.web_caster_rescanned_msg))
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

private fun formatDisplayHost(url: String): String {
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return url
    val host = parsed.host.orEmpty().removePrefix("www.")
    if (host.isBlank()) return url
    val port = parsed.port
    return if (port > 0 && port != 80 && port != 443) "$host:$port" else host
}

private fun decodeBrowserBookmarks(raw: String): List<BrowserBookmark> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val label = obj.optString("label").trim()
                val url = obj.optString("url").trim()
                if (url.isNotBlank()) {
                    add(BrowserBookmark(label = label.ifBlank { formatDisplayHost(url) }, url = url))
                }
            }
        }
    }.getOrDefault(emptyList())
}

private fun encodeBrowserBookmarks(bookmarks: List<BrowserBookmark>): String {
    val arr = JSONArray()
    bookmarks.forEach { bm ->
        arr.put(
            JSONObject().apply {
                put("label", bm.label)
                put("url", bm.url)
            }
        )
    }
    return arr.toString()
}

private fun normalizeBrowserUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val lower = trimmed.lowercase()
    if (lower.startsWith("http://") || lower.startsWith("https://")) return trimmed
    if (lower.contains("://")) return ""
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
