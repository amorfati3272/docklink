package com.example.wear

import android.content.Context
import android.graphics.Color
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.example.core.wear.WatchQuickShortcut

import com.example.wear.R
import com.example.core.integrations.WakeOnLanClient
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkController
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.RingerMode
import com.example.core.link.VolumeStreamType
import com.example.core.model.AdbConnectionState
import com.example.data.DockPreferences
import com.example.data.DockSettings
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Addable Wear OS Watch Card (Tile) showing the paired phone's battery percentage and
 * 6 or 9 configurable phone/remote quick toggles, synchronized with DockLink settings.
 */
class DockLinkWatchTileService : TileService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> = CallbackToFutureAdapter.getFuture { completer ->
        serviceScope.launch {
            val tile = runCatching {
                buildTileResponse(requestParams)
            }.getOrElse {
                fallbackErrorTile()
            }
            completer.set(tile)
        }
        "DockLinkWatchTileService.onTileRequest"
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> = CallbackToFutureAdapter.getFuture { completer ->
        val builder = ResourceBuilders.Resources.Builder()
            .setVersion(RESOURCES_VERSION)
        TILE_DRAWABLES.forEach { (id, resId) ->
            builder.addIdToImageMapping(
                id,
                ResourceBuilders.ImageResource.Builder()
                    .setAndroidResourceByResId(
                        ResourceBuilders.AndroidImageResourceByResId.Builder()
                            .setResourceId(resId)
                            .build()
                    )
                    .build()
            )
        }
        completer.set(builder.build())
        "DockLinkWatchTileService.onTileResourcesRequest"
    }

    private suspend fun buildTileResponse(requestParams: RequestBuilders.TileRequest): TileBuilders.Tile {
        val app = applicationContext as? DockLinkWearApplication
        val prefs = app?.preferences ?: DockPreferences(applicationContext)
        val settings = prefs.settingsFlow.first()
        val controller = app?.let { DeviceLinkController(it.adbClient, it.linkTransportRouter) }
        var isLinked = app != null && (
            app.linkTransportRouter.isUsingDirectPeerTransport() ||
                app.adbClient.connectionState.value == AdbConnectionState.CONNECTED
            )

        // If Wear app hasn't been opened yet, silently attach to the paired phone via Wear Data Layer
        if (!isLinked && app != null && app.linkTransportRouter.wearDataLayer.isPlayServicesAvailable()) {
            withTimeoutOrNull(1400L) {
                val wear = app.linkTransportRouter.wearDataLayer
                wear.startListening()
                val nodes = wear.refreshConnectedNodes()
                val phoneNode = nodes.firstOrNull()
                if (phoneNode != null) {
                    app.linkTransportRouter.connectPeer(phoneNode)
                }
            }
            isLinked = app.linkTransportRouter.isUsingDirectPeerTransport() ||
                app.adbClient.connectionState.value == AdbConnectionState.CONNECTED
        }

        val clickId = requestParams.currentState.lastClickableId
        var linkState = cachedState

        if (clickId.startsWith("toggle:") && controller != null) {
            val shortcutId = clickId.removePrefix("toggle:")
            val shortcut = WatchQuickShortcut.fromId(shortcutId)
            if (shortcut != null) {
                linkState = executeShortcutAction(shortcut, linkState, settings, controller, isLinked)
                cachedState = linkState
            }
        } else if (clickId == CLICK_REFRESH || (isLinked && shouldRefreshCache(linkState))) {
            if (controller != null && isLinked) {
                linkState = refreshSnapshot(controller, linkState)
                cachedState = linkState
                if (!linkState.isPartialSync && linkState.lastError == null) {
                    lastRefreshAtMs = System.currentTimeMillis()
                }
            }
        }

        val batteryPct = linkState.powerSystem.batteryPercent.takeIf { it in 0..100 }
        val isCharging = linkState.powerSystem.isCharging
        val cardCount = WatchQuickShortcut.sanitizeCount(settings.watchQuickCardCount)
        val visibleSlots = WatchQuickShortcut
            .normalizeSlots(settings.watchQuickShortcuts.map { it.id })
            .take(cardCount)
        val compactGrid = cardCount >= 9
        val screenWidthDp = requestParams.deviceConfiguration.screenWidthDp.takeIf { it > 0 } ?: 210

        val layout = buildCardLayout(
            batteryPct = batteryPct,
            isCharging = isCharging,
            isLinked = isLinked,
            compactGrid = compactGrid,
            screenWidthDp = screenWidthDp,
            slots = visibleSlots,
            linkState = linkState
        )

        return TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setFreshnessIntervalMillis(60_000L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
    }

    private suspend fun executeShortcutAction(
        shortcut: WatchQuickShortcut,
        current: DeviceLinkState,
        settings: DockSettings,
        controller: DeviceLinkController,
        isLinked: Boolean
    ): DeviceLinkState {
        if (shortcut == WatchQuickShortcut.WAKE_PC) {
            val mac = settings.homePcMacAddress.trim()
            if (mac.isNotBlank()) {
                val localSent = withTimeoutOrNull(1800L) {
                    WakeOnLanClient.sendMagicPacket(
                        macAddress = mac,
                        broadcastIp = settings.homePcBroadcastIp,
                        port = settings.homePcWolPort
                    ).isSuccess
                } == true
                if (!localSent && isLinked) {
                    withTimeoutOrNull(1800L) {
                        controller.wakePc(
                            macAddress = mac,
                            broadcastIp = settings.homePcBroadcastIp,
                            port = settings.homePcWolPort
                        )
                    }
                }
            }
            return current
        }
        if (!isLinked) return current

        var updated = current
        withTimeoutOrNull(2400L) {
            when (shortcut) {
                WatchQuickShortcut.WIFI -> {
                    val target = !current.quickToggles.wifiEnabled
                    updated = current.copy(quickToggles = current.quickToggles.copy(wifiEnabled = target))
                    controller.setQuickToggle("wifi", target).onSuccess { (qt, _) ->
                        updated = updated.copy(quickToggles = qt)
                    }
                }
                WatchQuickShortcut.BLUETOOTH -> {
                    val target = !current.quickToggles.bluetoothEnabled
                    updated = current.copy(quickToggles = current.quickToggles.copy(bluetoothEnabled = target))
                    controller.setQuickToggle("bt", target).onSuccess { (qt, _) ->
                        updated = updated.copy(quickToggles = qt)
                    }
                }
                WatchQuickShortcut.MOBILE_DATA -> {
                    val target = !current.quickToggles.mobileDataEnabled
                    updated = current.copy(quickToggles = current.quickToggles.copy(mobileDataEnabled = target))
                    controller.setQuickToggle("mobile_data", target).onSuccess { (qt, _) ->
                        updated = updated.copy(quickToggles = qt)
                    }
                }
                WatchQuickShortcut.FLASHLIGHT -> {
                    val target = !current.quickToggles.flashlightEnabled
                    updated = current.copy(quickToggles = current.quickToggles.copy(flashlightEnabled = target))
                    controller.setQuickToggle("flashlight", target).onSuccess { (qt, _) ->
                        updated = updated.copy(quickToggles = qt)
                    }
                }
                WatchQuickShortcut.TETHER -> {
                    val target = !current.quickToggles.tetherEnabled
                    updated = current.copy(quickToggles = current.quickToggles.copy(tetherEnabled = target))
                    controller.setQuickToggle("tether", target).onSuccess { (qt, _) ->
                        updated = updated.copy(quickToggles = qt)
                    }
                }
                WatchQuickShortcut.RING_MODE -> {
                    val next = when (current.soundMedia.ringerMode) {
                        RingerMode.NORMAL -> RingerMode.VIBRATE
                        RingerMode.VIBRATE -> RingerMode.SILENT
                        RingerMode.SILENT -> RingerMode.NORMAL
                    }
                    updated = current.copy(soundMedia = current.soundMedia.copy(ringerMode = next))
                    controller.setRingerMode(next)
                }
                WatchQuickShortcut.DND -> {
                    val next = if (current.soundMedia.dndMode == DndMode.OFF) DndMode.PRIORITY else DndMode.OFF
                    updated = current.copy(soundMedia = current.soundMedia.copy(dndMode = next))
                    controller.setDndMode(next)
                }
                WatchQuickShortcut.DARK_MODE -> {
                    val next = if (current.display.darkMode == DarkModeState.YES) DarkModeState.NO else DarkModeState.YES
                    updated = current.copy(display = current.display.copy(darkMode = next))
                    controller.setDarkMode(next)
                }
                WatchQuickShortcut.BATTERY_SAVER -> {
                    val next = !current.powerSystem.batterySaverEnabled
                    updated = current.copy(powerSystem = current.powerSystem.copy(batterySaverEnabled = next))
                    controller.setBatterySaver(next)
                }
                WatchQuickShortcut.AUTO_ROTATE -> {
                    val next = !current.display.autoRotation
                    updated = current.copy(display = current.display.copy(autoRotation = next))
                    controller.setAutoRotation(next)
                }
                WatchQuickShortcut.NIGHT_LIGHT -> {
                    val next = !current.display.nightLightEnabled
                    updated = current.copy(display = current.display.copy(nightLightEnabled = next))
                    controller.setNightLight(next)
                }
                WatchQuickShortcut.KEEP_AWAKE -> {
                    val next = !current.display.keepScreenAwake
                    updated = current.copy(display = current.display.copy(keepScreenAwake = next))
                    controller.setKeepScreenAwake(next)
                }
                WatchQuickShortcut.FIND_PHONE -> {
                    val currentlyRinging = current.soundMedia.isFindingDevice
                    updated = current.copy(soundMedia = current.soundMedia.copy(isFindingDevice = !currentlyRinging))
                    if (currentlyRinging) {
                        controller.stopFindDeviceAlert()
                    } else {
                        val notifMax = current.soundMedia.volumes[VolumeStreamType.NOTIFICATION]?.max ?: 7
                        val mediaMax = current.soundMedia.volumes[VolumeStreamType.MEDIA]?.max ?: 15
                        controller.triggerFindDevicePulse(notifMax, mediaMax)
                    }
                }
                WatchQuickShortcut.MEDIA_PLAY_PAUSE -> {
                    val playing = !current.soundMedia.activeMedia.isPlaying
                    updated = current.copy(
                        soundMedia = current.soundMedia.copy(
                            activeMedia = current.soundMedia.activeMedia.copy(isPlaying = playing)
                        )
                    )
                    controller.sendMediaAction("play_pause")
                }
                WatchQuickShortcut.VOL_UP -> {
                    val vs = current.soundMedia.volumes[VolumeStreamType.MEDIA]
                    if (vs != null) {
                        val nextVol = (vs.current + 1).coerceAtMost(vs.max)
                        controller.setVolume(VolumeStreamType.MEDIA, nextVol, vs.max)
                        updated = current.copy(
                            soundMedia = current.soundMedia.copy(
                                volumes = current.soundMedia.volumes + (VolumeStreamType.MEDIA to vs.copy(current = nextVol))
                            )
                        )
                    }
                }
                WatchQuickShortcut.VOL_DOWN -> {
                    val vs = current.soundMedia.volumes[VolumeStreamType.MEDIA]
                    if (vs != null) {
                        val nextVol = (vs.current - 1).coerceAtLeast(vs.min)
                        controller.setVolume(VolumeStreamType.MEDIA, nextVol, vs.max)
                        updated = current.copy(
                            soundMedia = current.soundMedia.copy(
                                volumes = current.soundMedia.volumes + (VolumeStreamType.MEDIA to vs.copy(current = nextVol))
                            )
                        )
                    }
                }
                WatchQuickShortcut.WAKE_PC, WatchQuickShortcut.STREAM_TOGGLE -> Unit
            }
        }
        return updated
    }

    private suspend fun refreshSnapshot(
        controller: DeviceLinkController,
        previous: DeviceLinkState
    ): DeviceLinkState {
        var next = previous
        var succeeded = 0
        var lastErr: String? = null
        val completed = withTimeoutOrNull(2400L) {
            serviceScope.let { scope ->
                val pwr = scope.async { controller.fetchPowerSystemState(previous.powerSystem) }
                val qt = scope.async { controller.fetchQuickTogglesState(previous.quickToggles) }
                val sm = scope.async { controller.fetchSoundMediaState(previous.soundMedia) }
                val disp = scope.async { controller.fetchDisplayState(previous.display) }

                pwr.await().onSuccess {
                    next = next.copy(powerSystem = it)
                    succeeded++
                }.onFailure { lastErr = it.message ?: lastErr }

                qt.await().onSuccess {
                    next = next.copy(quickToggles = it)
                    succeeded++
                }.onFailure { lastErr = it.message ?: lastErr }

                sm.await().onSuccess {
                    next = next.copy(soundMedia = it)
                    succeeded++
                }.onFailure { lastErr = it.message ?: lastErr }

                disp.await().onSuccess {
                    next = next.copy(display = it)
                    succeeded++
                }.onFailure { lastErr = it.message ?: lastErr }
            }
        } != null
        val total = 4
        val partial = succeeded in 1 until total || (!completed && succeeded > 0)
        val allOk = completed && succeeded == total
        return next.copy(
            lastSyncedAtMs = if (allOk) System.currentTimeMillis() else previous.lastSyncedAtMs,
            isPartialSync = partial,
            syncSummary = when {
                allOk -> "Synced ($total/$total)"
                partial -> "Partial sync ($succeeded/$total)"
                else -> "Sync failed"
            },
            lastError = if (allOk) null else (lastErr ?: if (!completed) "Sync timed out" else "Sync failed")
        )
    }

    private fun shouldRefreshCache(state: DeviceLinkState): Boolean {
        val elapsed = System.currentTimeMillis() - lastRefreshAtMs
        return elapsed > 15_000L || state.powerSystem.batteryPercent !in 0..100
    }

    private fun buildCardLayout(
        batteryPct: Int?,
        isCharging: Boolean,
        isLinked: Boolean,
        compactGrid: Boolean,
        screenWidthDp: Int,
        slots: List<WatchQuickShortcut>,
        linkState: DeviceLinkState
    ): LayoutElementBuilders.LayoutElement {
        val horizPad = if (screenWidthDp < 200) 14f else 18f
        val topPad = if (compactGrid) 10f else 14f
        val rowGap = if (compactGrid) 3f else 5f
        val tileHeight = if (compactGrid) 38f else 46f
        val tileWidth = ((screenWidthDp - horizPad * 2f - 8f) / 3f).coerceIn(44f, 64f)

        val battColor = when {
            linkState.isPartialSync -> COLOR_AMBER
            linkState.lastError != null && batteryPct == null && isLinked -> COLOR_CORAL
            batteryPct == null -> COLOR_MUTED
            batteryPct <= 20 -> COLOR_CORAL
            isCharging -> COLOR_CYAN
            else -> COLOR_EMERALD
        }
        val battLabel = when {
            linkState.isPartialSync && batteryPct != null -> "⚠ $batteryPct%"
            linkState.isPartialSync -> "Partial"
            linkState.lastError != null && batteryPct == null && isLinked -> "Sync Err"
            batteryPct != null && isCharging -> "⚡ $batteryPct%"
            batteryPct != null -> "Phone $batteryPct%"
            isLinked -> "Sync --%"
            else -> "Open Link"
        }

        val batteryPill = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.wrap())
            .setHeight(DimensionBuilders.dp(24f))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(withAlpha(battColor, 0x28)))
                            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(DimensionBuilders.dp(12f)).build())
                            .build()
                    )
                    .setBorder(
                        ModifiersBuilders.Border.Builder()
                            .setWidth(DimensionBuilders.dp(1f))
                            .setColor(ColorBuilders.argb(withAlpha(battColor, 0x88)))
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(DimensionBuilders.dp(10f))
                            .setEnd(DimensionBuilders.dp(10f))
                            .build()
                    )
                    .setClickable(
                        ModifiersBuilders.Clickable.Builder()
                            .setId(CLICK_REFRESH)
                            .setOnClick(ActionBuilders.LoadAction.Builder().build())
                            .build()
                    )
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Row.Builder()
                    .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                    .addContent(
                        LayoutElementBuilders.Image.Builder()
                            .setResourceId(RES_BATTERY)
                            .setWidth(DimensionBuilders.dp(12f))
                            .setHeight(DimensionBuilders.dp(12f))
                            .setColorFilter(
                                LayoutElementBuilders.ColorFilter.Builder()
                                    .setTint(ColorBuilders.argb(battColor))
                                    .build()
                            )
                            .build()
                    )
                    .addContent(
                        LayoutElementBuilders.Spacer.Builder()
                            .setWidth(DimensionBuilders.dp(4f))
                            .build()
                    )
                    .addContent(
                        LayoutElementBuilders.Text.Builder()
                            .setText(battLabel)
                            .setMaxLines(1)
                            .setFontStyle(
                                LayoutElementBuilders.FontStyle.Builder()
                                    .setSize(DimensionBuilders.sp(10f))
                                    .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                                    .setColor(ColorBuilders.argb(COLOR_WHITE))
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()

        val columnBuilder = LayoutElementBuilders.Column.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(batteryPill)
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(rowGap + 1f)).build())

        slots.chunked(3).forEachIndexed { rowIdx, rowItems ->
            val rowBuilder = LayoutElementBuilders.Row.Builder()
                .setWidth(DimensionBuilders.wrap())
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)

            rowItems.forEachIndexed { colIdx, shortcut ->
                if (colIdx > 0) {
                    rowBuilder.addContent(
                        LayoutElementBuilders.Spacer.Builder().setWidth(DimensionBuilders.dp(4f)).build()
                    )
                }
                rowBuilder.addContent(
                    buildShortcutTile(
                        shortcut = shortcut,
                        linkState = linkState,
                        widthDp = tileWidth,
                        heightDp = tileHeight,
                        compact = compactGrid
                    )
                )
            }

            columnBuilder.addContent(rowBuilder.build())
            if (rowIdx < (slots.size - 1) / 3) {
                columnBuilder.addContent(
                    LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(rowGap)).build()
                )
            }
        }

        val customizePill = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.wrap())
            .setHeight(DimensionBuilders.dp(22f))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(0xFF1F222A.toInt()))
                            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(DimensionBuilders.dp(11f)).build())
                            .build()
                    )
                    .setBorder(
                        ModifiersBuilders.Border.Builder()
                            .setWidth(DimensionBuilders.dp(1f))
                            .setColor(ColorBuilders.argb(0xFF383C47.toInt()))
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(DimensionBuilders.dp(10f))
                            .setEnd(DimensionBuilders.dp(10f))
                            .build()
                    )
                    .setClickable(
                        ModifiersBuilders.Clickable.Builder()
                            .setId(CLICK_CUSTOMIZE)
                            .setOnClick(launchMainActivityAction("settings"))
                            .build()
                    )
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Row.Builder()
                    .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                    .addContent(
                        LayoutElementBuilders.Image.Builder()
                            .setResourceId(RES_TUNE)
                            .setWidth(DimensionBuilders.dp(11f))
                            .setHeight(DimensionBuilders.dp(11f))
                            .setColorFilter(
                                LayoutElementBuilders.ColorFilter.Builder()
                                    .setTint(ColorBuilders.argb(COLOR_CYAN))
                                    .build()
                            )
                            .build()
                    )
                    .addContent(
                        LayoutElementBuilders.Spacer.Builder().setWidth(DimensionBuilders.dp(4f)).build()
                    )
                    .addContent(
                        LayoutElementBuilders.Text.Builder()
                            .setText("Customize")
                            .setMaxLines(1)
                            .setFontStyle(
                                LayoutElementBuilders.FontStyle.Builder()
                                    .setSize(DimensionBuilders.sp(9.5f))
                                    .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                                    .setColor(ColorBuilders.argb(COLOR_WHITE))
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()

        columnBuilder.addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(rowGap + 1f)).build())
        columnBuilder.addContent(customizePill)

        return LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHeight(DimensionBuilders.expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(COLOR_BG))
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(DimensionBuilders.dp(horizPad))
                            .setEnd(DimensionBuilders.dp(horizPad))
                            .setTop(DimensionBuilders.dp(topPad))
                            .setBottom(DimensionBuilders.dp(topPad))
                            .build()
                    )
                    .build()
            )
            .addContent(columnBuilder.build())
            .build()
    }

    private fun buildShortcutTile(
        shortcut: WatchQuickShortcut,
        linkState: DeviceLinkState,
        widthDp: Float,
        heightDp: Float,
        compact: Boolean
    ): LayoutElementBuilders.LayoutElement {
        val visual = resolveTileVisual(shortcut, linkState)
        val bgColor = if (visual.active) withAlpha(visual.accent, 0x36) else 0xFF1A1D24.toInt()
        val borderColor = if (visual.active) visual.accent else 0xFF323642.toInt()
        val iconColor = if (visual.active) visual.accent else 0xFFB4BAC4.toInt()
        val textColor = if (visual.active) COLOR_WHITE else 0xFFD5DAE2.toInt()
        val iconSize = if (compact) 14f else 16f
        val fontSize = if (compact) 8.5f else 9.5f

        val action = if (shortcut == WatchQuickShortcut.STREAM_TOGGLE) {
            launchMainActivityAction("dock")
        } else {
            ActionBuilders.LoadAction.Builder().build()
        }

        return LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.dp(widthDp))
            .setHeight(DimensionBuilders.dp(heightDp))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(bgColor))
                            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(DimensionBuilders.dp(12f)).build())
                            .build()
                    )
                    .setBorder(
                        ModifiersBuilders.Border.Builder()
                            .setWidth(DimensionBuilders.dp(1f))
                            .setColor(ColorBuilders.argb(borderColor))
                            .build()
                    )
                    .setClickable(
                        ModifiersBuilders.Clickable.Builder()
                            .setId("toggle:${shortcut.id}")
                            .setOnClick(action)
                            .build()
                    )
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Column.Builder()
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .addContent(
                        LayoutElementBuilders.Image.Builder()
                            .setResourceId(visual.resourceId)
                            .setWidth(DimensionBuilders.dp(iconSize))
                            .setHeight(DimensionBuilders.dp(iconSize))
                            .setColorFilter(
                                LayoutElementBuilders.ColorFilter.Builder()
                                    .setTint(ColorBuilders.argb(iconColor))
                                    .build()
                            )
                            .build()
                    )
                    .addContent(
                        LayoutElementBuilders.Spacer.Builder()
                            .setHeight(DimensionBuilders.dp(2f))
                            .build()
                    )
                    .addContent(
                        LayoutElementBuilders.Text.Builder()
                            .setText(visual.title)
                            .setMaxLines(1)
                            .setFontStyle(
                                LayoutElementBuilders.FontStyle.Builder()
                                    .setSize(DimensionBuilders.sp(fontSize))
                                    .setWeight(
                                        if (visual.active) LayoutElementBuilders.FONT_WEIGHT_BOLD
                                        else LayoutElementBuilders.FONT_WEIGHT_MEDIUM
                                    )
                                    .setColor(ColorBuilders.argb(textColor))
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()
    }

    private fun launchMainActivityAction(wearSurface: String): ActionBuilders.LaunchAction {
        return ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName)
                    .setClassName(WearMainActivity::class.java.name)
                    .addKeyToExtraMapping(
                        "wear_surface",
                        ActionBuilders.AndroidStringExtra.Builder()
                            .setValue(wearSurface)
                            .build()
                    )
                    .build()
            )
            .build()
    }

    private fun fallbackErrorTile(): TileBuilders.Tile {
        val box = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHeight(DimensionBuilders.expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(COLOR_BG))
                            .build()
                    )
                    .setClickable(
                        ModifiersBuilders.Clickable.Builder()
                            .setId(CLICK_CUSTOMIZE)
                            .setOnClick(launchMainActivityAction("settings"))
                            .build()
                    )
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("DockLink")
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(14f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(ColorBuilders.argb(COLOR_CYAN))
                            .build()
                    )
                    .build()
            )
            .build()
        return TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(box))
            .build()
    }

    private data class TileShortcutVisual(
        val title: String,
        val resourceId: String,
        val active: Boolean,
        val accent: Int
    )

    private fun resolveTileVisual(shortcut: WatchQuickShortcut, state: DeviceLinkState): TileShortcutVisual {
        val qt = state.quickToggles
        val sm = state.soundMedia
        val disp = state.display
        val pwr = state.powerSystem
        return when (shortcut) {
            WatchQuickShortcut.WIFI -> TileShortcutVisual("Wi-Fi", RES_WIFI, qt.wifiEnabled, COLOR_CYAN)
            WatchQuickShortcut.BLUETOOTH -> TileShortcutVisual("BT", RES_BT, qt.bluetoothEnabled, COLOR_CYAN)
            WatchQuickShortcut.MOBILE_DATA -> TileShortcutVisual("Data", RES_DATA, qt.mobileDataEnabled, COLOR_EMERALD)
            WatchQuickShortcut.RING_MODE -> when (sm.ringerMode) {
                RingerMode.NORMAL -> TileShortcutVisual("Ring", RES_RING, true, COLOR_EMERALD)
                RingerMode.VIBRATE -> TileShortcutVisual("Vibe", RES_RING, true, COLOR_AMBER)
                RingerMode.SILENT -> TileShortcutVisual("Silent", RES_RING, false, COLOR_CORAL)
            }
            WatchQuickShortcut.FLASHLIGHT -> TileShortcutVisual("Flash", RES_FLASH, qt.flashlightEnabled, COLOR_AMBER)
            WatchQuickShortcut.TETHER -> TileShortcutVisual("Tether", RES_TETHER, qt.tetherEnabled, COLOR_EMERALD)
            WatchQuickShortcut.DND -> TileShortcutVisual(
                if (sm.dndMode == DndMode.OFF) "DND" else sm.dndMode.label,
                RES_DND,
                sm.dndMode != DndMode.OFF,
                COLOR_CORAL
            )
            WatchQuickShortcut.DARK_MODE -> TileShortcutVisual("Dark", RES_DARK, disp.darkMode == DarkModeState.YES, COLOR_CYAN)
            WatchQuickShortcut.BATTERY_SAVER -> TileShortcutVisual("Saver", RES_SAVER, pwr.batterySaverEnabled, COLOR_AMBER)
            WatchQuickShortcut.AUTO_ROTATE -> TileShortcutVisual("Rotate", RES_ROTATE, disp.autoRotation, COLOR_EMERALD)
            WatchQuickShortcut.NIGHT_LIGHT -> TileShortcutVisual("Night", RES_NIGHT, disp.nightLightEnabled, COLOR_AMBER)
            WatchQuickShortcut.KEEP_AWAKE -> TileShortcutVisual("Awake", RES_AWAKE, disp.keepScreenAwake, COLOR_EMERALD)
            WatchQuickShortcut.FIND_PHONE -> TileShortcutVisual(
                if (sm.isFindingDevice) "Stop Ph" else "Ring Ph",
                RES_FIND_PHONE,
                sm.isFindingDevice,
                COLOR_CORAL
            )
            WatchQuickShortcut.MEDIA_PLAY_PAUSE -> TileShortcutVisual(
                if (sm.activeMedia.isPlaying) "Pause" else "Play",
                RES_MEDIA,
                sm.activeMedia.isPlaying,
                COLOR_AMBER
            )
            WatchQuickShortcut.VOL_UP -> TileShortcutVisual("Vol +", RES_VOL_UP, false, COLOR_CYAN)
            WatchQuickShortcut.VOL_DOWN -> TileShortcutVisual("Vol -", RES_VOL_DOWN, false, COLOR_CYAN)
            WatchQuickShortcut.WAKE_PC -> TileShortcutVisual("Wake PC", RES_POWER, false, COLOR_BLUE)
            WatchQuickShortcut.STREAM_TOGGLE -> TileShortcutVisual("Stream", RES_STREAM, false, COLOR_EMERALD)
        }
    }

    companion object {
        private const val RESOURCES_VERSION = "v2"
        private const val CLICK_REFRESH = "refresh"
        private const val CLICK_CUSTOMIZE = "customize"

        private const val RES_WIFI = "wt_wifi"
        private const val RES_BT = "wt_bt"
        private const val RES_DATA = "wt_data"
        private const val RES_RING = "wt_ring"
        private const val RES_FLASH = "wt_flash"
        private const val RES_TETHER = "wt_tether"
        private const val RES_BATTERY = "wt_battery"
        private const val RES_TUNE = "wt_tune"
        private const val RES_DND = "wt_dnd"
        private const val RES_DARK = "wt_dark"
        private const val RES_SAVER = "wt_saver"
        private const val RES_ROTATE = "wt_rotate"
        private const val RES_NIGHT = "wt_night"
        private const val RES_AWAKE = "wt_awake"
        private const val RES_FIND_PHONE = "wt_find_phone"
        private const val RES_MEDIA = "wt_media"
        private const val RES_VOL_UP = "wt_vol_up"
        private const val RES_VOL_DOWN = "wt_vol_down"
        private const val RES_POWER = "wt_power"
        private const val RES_STREAM = "wt_stream"

        private val TILE_DRAWABLES = mapOf(
            RES_WIFI to R.drawable.ic_watch_tile_wifi,
            RES_BT to R.drawable.ic_watch_tile_bt,
            RES_DATA to R.drawable.ic_watch_tile_data,
            RES_RING to R.drawable.ic_watch_tile_ring,
            RES_FLASH to R.drawable.ic_watch_tile_flash,
            RES_TETHER to R.drawable.ic_watch_tile_tether,
            RES_BATTERY to R.drawable.ic_watch_tile_battery,
            RES_TUNE to R.drawable.ic_watch_tile_tune,
            RES_DND to R.drawable.ic_watch_tile_dnd,
            RES_DARK to R.drawable.ic_watch_tile_dark,
            RES_SAVER to R.drawable.ic_watch_tile_saver,
            RES_ROTATE to R.drawable.ic_watch_tile_rotate,
            RES_NIGHT to R.drawable.ic_watch_tile_night,
            RES_AWAKE to R.drawable.ic_watch_tile_awake,
            RES_FIND_PHONE to R.drawable.ic_watch_tile_find_phone,
            RES_MEDIA to R.drawable.ic_watch_tile_media,
            RES_VOL_UP to R.drawable.ic_watch_tile_vol_up,
            RES_VOL_DOWN to R.drawable.ic_watch_tile_vol_down,
            RES_POWER to R.drawable.ic_watch_tile_power,
            RES_STREAM to R.drawable.ic_watch_tile_stream
        )

        private const val COLOR_BG = 0xFF0B0D12.toInt()
        private const val COLOR_WHITE = Color.WHITE
        private const val COLOR_CYAN = 0xFF22D3EE.toInt()
        private const val COLOR_EMERALD = 0xFF34D399.toInt()
        private const val COLOR_AMBER = 0xFFFBBF24.toInt()
        private const val COLOR_CORAL = 0xFFF87171.toInt()
        private const val COLOR_BLUE = 0xFF8AB4F8.toInt()
        private const val COLOR_MUTED = 0xFF9AA0AA.toInt()

        @Volatile
        private var cachedState: DeviceLinkState = DeviceLinkState()

        @Volatile
        private var lastRefreshAtMs: Long = 0L

        fun requestTileUpdate(context: Context) {
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return
            runCatching {
                getUpdater(context.applicationContext).requestUpdate(DockLinkWatchTileService::class.java)
            }
        }

        private fun withAlpha(argb: Int, alphaByte: Int): Int =
            (argb and 0x00FFFFFF) or ((alphaByte and 0xFF) shl 24)
    }
}
