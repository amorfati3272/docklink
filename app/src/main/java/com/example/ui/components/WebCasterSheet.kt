package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.cast.DetectedWebMedia
import com.example.core.cast.LanCastSender
import com.example.core.cast.LanCastTarget
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.Movie
import com.example.ui.icons.filled.MusicNote
import com.example.ui.icons.filled.Tv
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.launch

private const val TARGET_LOCAL_STAGE = "__local_stage__"
private const val TARGET_ADB_TV = "__adb_tv__"

/**
 * Web Caster modal sheet for inspecting detected video/audio/subtitle streams,
 * discovering LAN DLNA/AirPlay/DIAL/DockLink receivers, managing a cast queue, and casting.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebCasterSheet(
    detectedVideos: List<DetectedWebMedia>,
    detectedSubtitles: List<DetectedWebMedia>,
    castQueue: List<DetectedWebMedia>,
    currentPageUrl: String,
    currentPageTitle: String,
    adbDeviceConnected: Boolean,
    adbDeviceLabel: String?,
    onRescanPage: () -> Unit,
    onAddToQueue: (DetectedWebMedia) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    onClearDetected: () -> Unit,
    onCastToLocalStage: (url: String, title: String, mimeType: String, referer: String?) -> Unit,
    onCastToAdbDevice: (url: String, mimeType: String) -> Unit,
    onStatusMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var lanTargets by remember { mutableStateOf<List<LanCastTarget>>(emptyList()) }
    var isScanningTargets by remember { mutableStateOf(false) }
    var selectedTargetKey by remember { mutableStateOf(if (adbDeviceConnected) TARGET_ADB_TV else TARGET_LOCAL_STAGE) }
    var selectedSubtitleUrl by remember { mutableStateOf<String?>(null) }
    var manualUrlDraft by remember { mutableStateOf("") }
    var castingStatus by remember { mutableStateOf<String?>(null) }

    fun scanLanReceivers() {
        if (isScanningTargets) return
        isScanningTargets = true
        scope.launch {
            val found = runCatching { LanCastSender.discoverTargets(context) }.getOrDefault(emptyList())
            lanTargets = found
            if (found.isNotEmpty() && selectedTargetKey == TARGET_LOCAL_STAGE) {
                selectedTargetKey = found.first().id
            }
            isScanningTargets = false
        }
    }

    LaunchedEffect(Unit) {
        scanLanReceivers()
    }

    fun dispatchCast(url: String, title: String, mimeType: String, referer: String? = currentPageUrl.ifBlank { null }) {
        when (selectedTargetKey) {
            TARGET_LOCAL_STAGE -> {
                onCastToLocalStage(url, title, mimeType, referer)
                castingStatus = context.getString(R.string.web_caster_playing_local)
                onDismiss()
            }
            TARGET_ADB_TV -> {
                onCastToAdbDevice(url, mimeType)
                val msg = context.getString(R.string.web_caster_sent_adb)
                castingStatus = msg
                onStatusMessage(msg)
            }
            else -> {
                val target = lanTargets.firstOrNull { it.id == selectedTargetKey }
                if (target == null) {
                    onCastToLocalStage(url, title, mimeType, referer)
                    onDismiss()
                } else {
                    castingStatus = context.getString(R.string.web_caster_casting_to_fmt, target.name)
                    scope.launch {
                        val result = LanCastSender.castToTarget(
                            target = target,
                            mediaUrl = url,
                            title = title,
                            mimeType = mimeType,
                            subtitleUrl = selectedSubtitleUrl,
                            referer = referer
                        )
                        val msg = result.fold(
                            onSuccess = { it },
                            onFailure = { context.getString(R.string.web_caster_failed_fmt, it.message ?: "unreachable") }
                        )
                        castingStatus = msg
                        onStatusMessage(msg)
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .widthIn(max = 620.dp)
                .testTag("web_caster_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Cast,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.web_caster_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(
                                R.string.web_caster_detected_summary_fmt,
                                detectedVideos.size,
                                detectedSubtitles.size
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRescanPage,
                        modifier = Modifier.testTag("wc_rescan_page_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.web_caster_rescan_cd))
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("wc_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }

                // Cast Destination Selector (wrapping FlowRow, zero horizontal clipping)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.web_caster_destination_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { scanLanReceivers() },
                            enabled = !isScanningTargets,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wc_scan_tvs_btn")
                        ) {
                            if (isScanningTargets) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.web_caster_scanning))
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.web_caster_scan_tvs))
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedTargetKey == TARGET_LOCAL_STAGE,
                            onClick = { selectedTargetKey = TARGET_LOCAL_STAGE },
                            leadingIcon = { Icon(Icons.Filled.Tv, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(stringResource(R.string.web_caster_this_screen)) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wc_target_local")
                        )
                        if (adbDeviceConnected) {
                            FilterChip(
                                selected = selectedTargetKey == TARGET_ADB_TV,
                                onClick = { selectedTargetKey = TARGET_ADB_TV },
                                leadingIcon = { Icon(Icons.Filled.Cast, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = {
                                    Text(adbDeviceLabel?.take(18) ?: stringResource(R.string.web_caster_linked_adb))
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("wc_target_adb")
                            )
                        }
                        lanTargets.forEach { target ->
                            FilterChip(
                                selected = selectedTargetKey == target.id,
                                onClick = { selectedTargetKey = target.id },
                                leadingIcon = { Icon(Icons.Filled.Tv, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("${target.name.take(18)} (${target.kind.label.substringBefore(' ')})") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("wc_target_${target.host}")
                            )
                        }
                    }
                }

                castingStatus?.let { status ->
                    TelemetryPill(
                        label = status,
                        dotColor = MaterialTheme.colorScheme.secondary,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    )
                }

                // Detected Subtitles selector
                if (detectedSubtitles.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.web_caster_subtitle_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedSubtitleUrl == null,
                                onClick = { selectedSubtitleUrl = null },
                                label = { Text(stringResource(R.string.web_caster_subtitle_none)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            detectedSubtitles.forEach { sub ->
                                FilterChip(
                                    selected = selectedSubtitleUrl == sub.url,
                                    onClick = { selectedSubtitleUrl = sub.url },
                                    label = { Text("${sub.formatBadge}: ${sub.title.take(22)}") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Detected Video & Audio Streams
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.web_caster_detected_media_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (detectedVideos.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearDetected,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wc_clear_detected_btn")
                        ) {
                            Text(stringResource(R.string.ime_clipboard_clear))
                        }
                    }
                }

                if (detectedVideos.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.web_caster_empty_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    dispatchCast(
                                        url = currentPageUrl,
                                        title = currentPageTitle,
                                        mimeType = "video/mp4",
                                        referer = currentPageUrl.ifBlank { null }
                                    )
                                },
                                enabled = currentPageUrl.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("wc_cast_page_url_btn")
                            ) {
                                Icon(Icons.Filled.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.web_caster_cast_page_url))
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        detectedVideos.forEachIndexed { index, item ->
                            DetectedMediaRowCard(
                                item = item,
                                index = index,
                                onCast = {
                                    dispatchCast(
                                        url = item.url,
                                        title = item.title,
                                        mimeType = item.mimeType,
                                        referer = item.referer ?: currentPageUrl.ifBlank { null }
                                    )
                                },
                                onQueue = {
                                    onAddToQueue(item)
                                    onStatusMessage(context.getString(R.string.web_caster_added_queue))
                                },
                                onCopy = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Video URL", item.url))
                                    onStatusMessage(context.getString(R.string.web_caster_stream_copied))
                                },
                                onOpenExternal = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(Uri.parse(item.url), item.mimeType)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }.onFailure {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // Cast Queue
                if (castQueue.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.web_caster_queue_fmt, castQueue.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        castQueue.forEach { qItem ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = qItem.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = qItem.formatBadge,
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = {
                                        dispatchCast(
                                            url = qItem.url,
                                            title = qItem.title,
                                            mimeType = qItem.mimeType,
                                            referer = qItem.referer ?: currentPageUrl.ifBlank { null }
                                        )
                                    }) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.web_caster_cast_now))
                                    }
                                    IconButton(onClick = { onRemoveFromQueue(qItem.url) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.web_caster_remove_queue_cd))
                                    }
                                }
                            }
                        }
                    }
                }

                // Manual stream URL cast bar
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualUrlDraft,
                        onValueChange = { manualUrlDraft = it },
                        label = { Text(stringResource(R.string.web_caster_manual_url_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wc_manual_url_input")
                    )
                    Button(
                        onClick = {
                            val clean = manualUrlDraft.trim()
                            if (clean.isNotBlank()) {
                                dispatchCast(clean, context.getString(R.string.web_caster_manual_stream_title), "video/mp4", currentPageUrl.ifBlank { null })
                                manualUrlDraft = ""
                            }
                        },
                        enabled = manualUrlDraft.isNotBlank(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wc_manual_cast_btn")
                    ) {
                        Text(stringResource(R.string.browser_cast_label))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetectedMediaRowCard(
    item: DetectedWebMedia,
    index: Int,
    onCast: () -> Unit,
    onQueue: () -> Unit,
    onCopy: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (item.isAudioOnly) Icons.Filled.MusicNote else Icons.Filled.Movie,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.url,
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val badge = buildString {
                    append(item.formatBadge)
                    item.qualityHint?.let { append(" · $it") }
                }
                TelemetryPill(
                    label = badge,
                    dotColor = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = onCast,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("wc_cast_stream_$index")
                ) {
                    Icon(Icons.Filled.Cast, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.web_caster_cast_now), maxLines = 1, softWrap = false)
                }
                IconButton(
                    onClick = onQueue,
                    modifier = Modifier.testTag("wc_queue_stream_$index")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.web_caster_add_queue_cd))
                }
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("wc_copy_stream_$index")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.web_caster_copy_url_cd), modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onOpenExternal,
                    modifier = Modifier.testTag("wc_external_stream_$index")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = stringResource(R.string.tailnet_browser_open_external), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
