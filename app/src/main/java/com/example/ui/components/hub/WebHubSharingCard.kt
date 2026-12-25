package com.example.ui.components.hub

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.View
import android.view.Window
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.PowerSettingsNew
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.webhub.WebHubShareCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

/**
 * Modular Web Hub sharing & visible-window preview section displayed inside the Unified Web Hub card.
 * Uses zero-permission SAF pickers (4 MiB streamed via cacheDir) and PixelCopy (API 26+) with
 * Canvas fallback on API 24-25.
 */
@Composable
fun WebHubSharingCard(
    coordinator: WebHubShareCoordinator,
    isServerRunning: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isServerRunning) return

    val context = LocalContext.current
    val view = LocalView.current
    val uiScope = rememberCoroutineScope()

    val incoming by coordinator.incomingFile.collectAsStateWithLifecycle()
    val outgoing by coordinator.outgoingFile.collectAsStateWithLifecycle()
    val previewEnabled by coordinator.previewEnabled.collectAsStateWithLifecycle()
    val acceptingUpload by coordinator.acceptingUpload.collectAsStateWithLifecycle()

    var statusNote by remember { mutableStateOf("") }
    var pendingSave by remember { mutableStateOf<WebHubShareCoordinator.SharedFileMeta?>(null) }
    var pickEpoch by remember { mutableIntStateOf(-1) }

    val msgCannotReadOrTooLarge = stringResource(R.string.hub_webhub_share_too_large)
    val msgAvailable2Min = stringResource(R.string.hub_webhub_share_available)
    val msgSaved = stringResource(R.string.hub_webhub_share_saved)
    val msgSaveFailed = stringResource(R.string.hub_webhub_share_save_failed)
    val msgPreviewStopped = stringResource(R.string.hub_webhub_preview_stopped)
    val msgSharingCleared = stringResource(R.string.hub_webhub_share_cleared)

    val pickFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val epoch = pickEpoch
        if (uri != null && epoch == coordinator.currentEpoch() && isServerRunning) {
            uiScope.launch {
                val res = withContext(Dispatchers.IO) {
                    coordinator.stageOutgoingUri(context.contentResolver, uri, epoch)
                }
                statusNote = if (res.isSuccess) msgAvailable2Min else msgCannotReadOrTooLarge
            }
        }
    }

    val saveIncomingLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val meta = pendingSave
        pendingSave = null
        if (uri != null && meta != null) {
            uiScope.launch {
                val res = withContext(Dispatchers.IO) {
                    coordinator.saveIncomingToUri(context.contentResolver, uri, meta)
                }
                statusNote = if (res.isSuccess) msgSaved else msgSaveFailed
            }
        }
    }

    // Stop screen preview capture cleanly if the user navigates away from the Hub screen
    DisposableEffect(coordinator) {
        onDispose {
            coordinator.setPreviewEnabled(false)
        }
    }

    LaunchedEffect(previewEnabled, isServerRunning) {
        if (!previewEnabled || !isServerRunning) {
            coordinator.setPreviewEnabled(false)
            return@LaunchedEffect
        }
        val window = context.findWindow()
        val epoch = coordinator.currentEpoch()
        val deadline = SystemClock.elapsedRealtime() + WebHubShareCoordinator.SHARE_TTL_MS
        try {
            while (
                coordinator.previewEnabled.value &&
                isServerRunning &&
                view.hasWindowFocus() &&
                view.isShown &&
                view.width > 0 &&
                view.height > 0 &&
                SystemClock.elapsedRealtime() < deadline
            ) {
                val jpegBytes = captureWindowFrameJpeg(view, window)
                if (jpegBytes != null && coordinator.previewEnabled.value) {
                    coordinator.updatePreviewFrame(jpegBytes, epoch)
                }
                delay(1_000L)
            }
        } catch (_: RuntimeException) {
            statusNote = msgPreviewStopped
        } finally {
            coordinator.setPreviewEnabled(false)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Monitor,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.hub_webhub_share_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.hub_webhub_share_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { coordinator.setPreviewEnabled(!previewEnabled) },
                colors = if (previewEnabled) {
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                } else {
                    ButtonDefaults.filledTonalButtonColors()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("hub_webhub_toggle_preview_button")
            ) {
                Icon(
                    imageVector = if (previewEnabled) Icons.Filled.PowerSettingsNew else Icons.Filled.Monitor,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (previewEnabled) {
                        stringResource(R.string.hub_webhub_preview_stop)
                    } else {
                        stringResource(R.string.hub_webhub_preview_start)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        pickEpoch = coordinator.currentEpoch()
                        pickFileLauncher.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hub_webhub_share_file_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = outgoing?.let {
                            stringResource(R.string.hub_webhub_sharing_file_replace, it.name)
                        } ?: stringResource(R.string.hub_webhub_choose_file),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val pending = incoming
                if (pending == null) {
                    OutlinedButton(
                        onClick = { coordinator.setAcceptingUpload(!acceptingUpload) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hub_webhub_allow_upload_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (acceptingUpload) {
                                stringResource(R.string.hub_webhub_cancel_upload)
                            } else {
                                stringResource(R.string.hub_webhub_allow_upload)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    FilledTonalButton(
                        onClick = {
                            pendingSave = pending
                            saveIncomingLauncher.launch(pending.name)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hub_webhub_save_upload_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.hub_webhub_save_upload, pending.name, pending.sizeBytes),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (incoming != null || outgoing != null || acceptingUpload || previewEnabled || statusNote.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        coordinator.clearSharing()
                        statusNote = msgSharingCleared
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("hub_webhub_clear_transfers_button")
                ) {
                    Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.hub_webhub_clear_transfers), maxLines = 1)
                }
            }

            if (statusNote.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = statusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private tailrec fun Context.findWindow(): Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findWindow()
    else -> null
}

private suspend fun captureWindowFrameJpeg(view: View, window: Window?): ByteArray? {
    val width = view.width
    val height = view.height
    if (width <= 0 || height <= 0) return null
    val scale = minOf(1f, 960f / maxOf(width, height))
    val targetW = maxOf(1, (width * scale).toInt())
    val targetH = maxOf(1, (height * scale).toInt())
    val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    return try {
        val captured = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
            val loc = IntArray(2)
            view.getLocationInWindow(loc)
            val srcRect = Rect(loc[0], loc[1], loc[0] + width, loc[1] + height)
            suspendCancellableCoroutine { cont ->
                try {
                    PixelCopy.request(
                        window,
                        srcRect,
                        bitmap,
                        { copyResult ->
                            if (cont.isActive) {
                                cont.resume(copyResult == PixelCopy.SUCCESS)
                            }
                        },
                        Handler(Looper.getMainLooper())
                    )
                } catch (_: IllegalArgumentException) {
                    if (cont.isActive) cont.resume(false)
                }
            }
        } else {
            false
        }

        if (!captured) {
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            view.draw(canvas)
        }

        withContext(Dispatchers.Default) {
            ByteArrayOutputStream().use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 70, out)) null else out.toByteArray()
            }
        }
    } finally {
        bitmap.recycle()
    }
}
