package com.example.ime

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.ImeHandedMode
import com.example.ui.components.ImeQwertyLayout
import com.example.ui.components.ResolvedKeycapColors
import com.example.ui.icons.automirrored.filled.Backspace
import com.example.ui.icons.filled.DeleteOutline
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.PushPin
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.theme.MonoTextStyle

private enum class SymbolGridTab {
    SYMBOLS,
    CLASSIC_SMILEYS,
    EMOJI
}

private val FULL_SYMBOLS = listOf(
    ".", ",", "?", "!", "'", "\"", "-",
    "_", "@", "#", "$", "%", "&", "*",
    "(", ")", "/", ":", ";", "+", "=",
    "<", ">", "[", "]", "{", "}", "\\",
    "|", "~", "^", "€", "£", "¥", "₺",
    "°", "•", "…", "¿", "¡", "§", "✓"
)

private val CLASSIC_EMOTICONS = listOf(
    ":-)", ";-)", ":-D", ":-(",
    ":-P", ":-O", ":-/", ":-*",
    "<3", "</3", "^_^", "T_T",
    "o_O", "xD", ":3", "B-)",
    ">_<", ":-|", "=)", "^^",
    "¯\\_(ツ)_/¯", "(•_•)", "(*_*)", "¬_¬"
)

private val MODERN_EMOJIS = listOf(
    "😊", "😂", "❤️", "👍", "🔥", "🙏", "😍",
    "😭", "😎", "🤔", "🎉", "👏", "🙌", "✨",
    "👌", "🤣", "🥳", "💪", "🤝", "😅", "😉",
    "😘", "😢", "😡", "🤩", "😴", "👀", "💯",
    "✅", "❌", "⭐", "☕", "🎵", "📱", "🚀"
)

/**
 * Nokia/Classic-inspired Full Symbol, Classic Emoticon, and Emoji Grid.
 * Triggered by long-pressing * (or # when swapped) or tapping the toolbar symbol chip.
 */
@Composable
internal fun ImeSymbolEmojiPanel(
    theme: ResolvedKeycapColors,
    onInsert: (String) -> Unit,
    onBackspace: () -> Unit,
    onClose: () -> Unit,
    onFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(SymbolGridTab.SYMBOLS) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = theme.modFace.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, theme.alphaSkirt.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .height(296.dp)
            .testTag("ime_symbol_emoji_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ImeToolbarChip(
                        label = stringResource(R.string.ime_sym_tab_symbols),
                        theme = theme,
                        highlighted = activeTab == SymbolGridTab.SYMBOLS,
                        onClick = {
                            onFeedback()
                            activeTab = SymbolGridTab.SYMBOLS
                        },
                        tag = "ime_sym_tab_symbols"
                    )
                    ImeToolbarChip(
                        label = stringResource(R.string.ime_sym_tab_classic),
                        theme = theme,
                        highlighted = activeTab == SymbolGridTab.CLASSIC_SMILEYS,
                        onClick = {
                            onFeedback()
                            activeTab = SymbolGridTab.CLASSIC_SMILEYS
                        },
                        tag = "ime_sym_tab_classic"
                    )
                    ImeToolbarChip(
                        label = stringResource(R.string.ime_sym_tab_emoji),
                        theme = theme,
                        highlighted = activeTab == SymbolGridTab.EMOJI,
                        onClick = {
                            onFeedback()
                            activeTab = SymbolGridTab.EMOJI
                        },
                        tag = "ime_sym_tab_emoji"
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ImeToolbarChip(
                        label = "",
                        icon = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = stringResource(R.string.kbd_t9_bksp),
                        theme = theme,
                        onClick = {
                            onFeedback()
                            onBackspace()
                        },
                        tag = "ime_sym_bksp"
                    )
                    ImeToolbarChip(
                        label = "",
                        icon = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        theme = theme,
                        onClick = {
                            onFeedback()
                            onClose()
                        },
                        tag = "ime_sym_close"
                    )
                }
            }

            val itemsList = when (activeTab) {
                SymbolGridTab.SYMBOLS -> FULL_SYMBOLS
                SymbolGridTab.CLASSIC_SMILEYS -> CLASSIC_EMOTICONS
                SymbolGridTab.EMOJI -> MODERN_EMOJIS
            }
            val columns = if (activeTab == SymbolGridTab.CLASSIC_SMILEYS) 4 else 7
            val rows = remember(itemsList, columns) { itemsList.chunked(columns) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        rowItems.forEach { token ->
                            Surface(
                                onClick = {
                                    onFeedback()
                                    onInsert(token)
                                },
                                shape = RoundedCornerShape(9.dp),
                                color = theme.alphaFace,
                                border = BorderStroke(1.dp, theme.alphaSkirt.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = token,
                                        fontSize = when (activeTab) {
                                            SymbolGridTab.EMOJI -> 19.sp
                                            SymbolGridTab.CLASSIC_SMILEYS -> 12.sp
                                            SymbolGridTab.SYMBOLS -> 16.sp
                                        },
                                        fontWeight = FontWeight.SemiBold,
                                        color = theme.alphaInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        repeat(columns - rowItems.size) {
                            Box(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * In-keyboard Clipboard History panel with 1-tap paste, pinning, single-item delete, and clear unpinned.
 */
@Composable
internal fun ImeClipboardPanel(
    theme: ResolvedKeycapColors,
    entries: List<ImeClipboardEntry>,
    onPasteEntry: (String) -> Unit,
    onTogglePin: (Long) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onClearUnpinned: () -> Unit,
    onClose: () -> Unit,
    onFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = theme.modFace.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, theme.alphaSkirt.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .height(296.dp)
            .testTag("ime_clipboard_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ime_clipboard_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = theme.modInk
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (entries.any { !it.pinned }) {
                        ImeToolbarChip(
                            label = stringResource(R.string.ime_clipboard_clear),
                            theme = theme,
                            onClick = {
                                onFeedback()
                                onClearUnpinned()
                            },
                            tag = "ime_clipboard_clear_btn"
                        )
                    }
                    ImeToolbarChip(
                        label = "",
                        icon = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        theme = theme,
                        onClick = {
                            onFeedback()
                            onClose()
                        },
                        tag = "ime_clipboard_close"
                    )
                }
            }

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.ime_clipboard_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.modInk.copy(alpha = 0.68f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(entries, key = { it.id }) { item ->
                        Surface(
                            onClick = {
                                onFeedback()
                                onPasteEntry(item.text)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = theme.alphaFace,
                            border = BorderStroke(
                                1.dp,
                                if (item.pinned) theme.accentFace else theme.alphaSkirt.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ime_clip_item_${item.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.text.replace('\n', ' '),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = theme.alphaInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        onFeedback()
                                        onTogglePin(item.id)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = stringResource(R.string.ime_clipboard_pin),
                                        tint = if (item.pinned) theme.accentFace else theme.alphaInk.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onFeedback()
                                        onDeleteEntry(item.id)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = stringResource(R.string.ime_clipboard_delete),
                                        tint = theme.alphaInk.copy(alpha = 0.55f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Wraps the entire keyboard deck for One-Handed Left or Right docking with an ergonomic rail.
 */
@Composable
internal fun ImeOneHandedWrapper(
    handedMode: ImeHandedMode,
    theme: ResolvedKeycapColors,
    onHandedModeChange: (ImeHandedMode) -> Unit,
    onOpenSettings: () -> Unit,
    onFeedback: () -> Unit,
    content: @Composable () -> Unit
) {
    if (handedMode == ImeHandedMode.FULL) {
        content()
        return
    }

    @Composable
    fun SideRail(modifier: Modifier) {
        Column(
            modifier = modifier
                .padding(horizontal = 3.dp, vertical = 10.dp)
                .background(theme.modFace.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            IconButton(
                onClick = {
                    onFeedback()
                    val flipped = if (handedMode == ImeHandedMode.LEFT) ImeHandedMode.RIGHT else ImeHandedMode.LEFT
                    onHandedModeChange(flipped)
                },
                modifier = Modifier.testTag("ime_onehand_flip")
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = stringResource(R.string.ime_onehand_flip),
                    tint = theme.modInk,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = {
                    onFeedback()
                    onHandedModeChange(ImeHandedMode.FULL)
                },
                modifier = Modifier.testTag("ime_onehand_expand")
            ) {
                Icon(
                    imageVector = Icons.Filled.Fullscreen,
                    contentDescription = stringResource(R.string.ime_onehand_expand),
                    tint = theme.accentFace,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = {
                    onFeedback()
                    onOpenSettings()
                },
                modifier = Modifier.testTag("ime_onehand_settings")
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.ime_settings_title),
                    tint = theme.modInk.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (handedMode == ImeHandedMode.RIGHT) {
            SideRail(modifier = Modifier.weight(0.16f))
        }
        Box(modifier = Modifier.weight(0.84f)) {
            content()
        }
        if (handedMode == ImeHandedMode.LEFT) {
            SideRail(modifier = Modifier.weight(0.16f))
        }
    }
}

@Composable
internal fun handedModeLabel(mode: ImeHandedMode): String = when (mode) {
    ImeHandedMode.FULL -> stringResource(R.string.ime_handed_full)
    ImeHandedMode.LEFT -> stringResource(R.string.ime_handed_left)
    ImeHandedMode.RIGHT -> stringResource(R.string.ime_handed_right)
}

@Composable
internal fun qwertyLayoutLabel(layout: ImeQwertyLayout): String = when (layout) {
    ImeQwertyLayout.AUTO -> stringResource(R.string.ime_layout_auto)
    else -> layout.shortLabel
}
