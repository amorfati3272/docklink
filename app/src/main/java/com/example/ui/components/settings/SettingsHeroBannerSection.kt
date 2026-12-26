package com.example.ui.components.settings

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeckHeroBannerStyle
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.FolderOpen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val DECK_SLOT_LABELS = listOf("Link", "Control", "Stream", "Term", "Apps")

private val STUDIO_DEFAULT_5_DRAWABLES = listOf(
    R.drawable.img_deck_link_bg,
    R.drawable.img_deck_control_bg,
    R.drawable.img_dock_hero_banner_1797562393701,
    R.drawable.img_deck_terminal_bg,
    R.drawable.img_deck_apps_bg
)

/**
 * Deck Hero Banner selector:
 * - "5 Deck Photos" custom slot gallery (maps up to 5 photos to Link, Control, Stream, Terminal, Apps)
 * - Collapsed-by-default Artwork Gallery showing each style's 5 main deck thumbnails
 * Note: This entire section is hidden in [SettingsDecksCard] whenever Touch Grid is active.
 */
@Composable
internal fun DeckHeroBannerPickerSection(
    selectedStyle: DeckHeroBannerStyle,
    customHeroBannerPaths: List<String>,
    onSelectStyle: (DeckHeroBannerStyle) -> Unit,
    onLaunchMultiPhotoPicker: () -> Unit,
    onClearCustomPhotos: () -> Unit,
    modifier: Modifier = Modifier
) {
    var artworksExpanded by rememberSaveable { mutableStateOf(false) }

    val customBitmaps by produceState<List<ImageBitmap?>>(
        initialValue = List(5) { null },
        key1 = customHeroBannerPaths
    ) {
        value = withContext(Dispatchers.IO) {
            List(5) { slot ->
                val path = if (customHeroBannerPaths.isEmpty()) {
                    ""
                } else {
                    customHeroBannerPaths.getOrNull(slot)
                        ?: customHeroBannerPaths[slot % customHeroBannerPaths.size]
                }
                if (path.isBlank()) {
                    null
                } else {
                    runCatching {
                        val file = File(path)
                        if (!file.exists()) return@runCatching null
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.absolutePath, bounds)
                        var sampleSize = 1
                        while ((bounds.outWidth / sampleSize) > 360 || (bounds.outHeight / sampleSize) > 200) {
                            sampleSize *= 2
                        }
                        BitmapFactory.decodeFile(
                            file.absolutePath,
                            BitmapFactory.Options().apply { inSampleSize = sampleSize }
                        )?.asImageBitmap()
                    }.getOrNull()
                }
            }
        }
    }

    val nonCustomStyles = remember {
        DeckHeroBannerStyle.entries.filter { it != DeckHeroBannerStyle.CUSTOM_IMAGE }
    }
    val customSelected = selectedStyle == DeckHeroBannerStyle.CUSTOM_IMAGE
    val hasCustomPhotos = customHeroBannerPaths.isNotEmpty()

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Deck Hero Banner",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (customSelected && hasCustomPhotos) {
                "Using ${customHeroBannerPaths.size}/5 custom photo(s) across Link, Control, Stream, Terminal & Apps"
            } else {
                selectedStyle.description
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        // 5-Deck Custom Photos Card (replaces standalone Pick Photo button)
        Surface(
            onClick = onLaunchMultiPhotoPicker,
            shape = RoundedCornerShape(14.dp),
            color = if (customSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            border = BorderStroke(
                width = if (customSelected) 2.dp else 1.dp,
                color = if (customSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
                .testTag("hero_banner_style_${DeckHeroBannerStyle.CUSTOM_IMAGE.id}")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Pick 5 Deck Banner Photos",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hasCustomPhotos) {
                                    "Tap to pick up to 5 photos (Link → Apps)"
                                } else {
                                    "Choose 1–5 photos from your phone to theme the 5 Dock decks"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (customSelected) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "5 Deck Photos active",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // 5-slot strip preview: Link, Control, Stream, Term, Apps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DECK_SLOT_LABELS.forEachIndexed { idx, label ->
                        val bmp = customBitmaps.getOrNull(idx)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "$label custom photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.56f))
                                        .padding(vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (hasCustomPhotos) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!customSelected) {
                    OutlinedButton(
                        onClick = { onSelectStyle(DeckHeroBannerStyle.CUSTOM_IMAGE) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_use_custom_photos_btn")
                    ) {
                        Text("Use Saved 5 Photos", maxLines = 1, softWrap = false)
                    }
                }
                OutlinedButton(
                    onClick = onClearCustomPhotos,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_clear_hero_banner_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove custom banner photos",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Remove Photos", maxLines = 1, softWrap = false)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Collapsed-by-default Artwork Styles Gallery showing all 5 main photos per style
        Surface(
            onClick = { artworksExpanded = !artworksExpanded },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_toggle_artworks_btn")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Built-in Artwork Styles (${nonCustomStyles.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (customSelected) {
                            "Tap to browse studio artworks (5 deck previews each)"
                        } else {
                            "Active: ${selectedStyle.label} · tap to view all 5-deck previews"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (artworksExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (artworksExpanded) "Collapse artworks" else "Expand artworks",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(visible = artworksExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                nonCustomStyles.forEach { style ->
                    val isSelected = selectedStyle == style
                    val fiveDrawables: List<Int?> = when (style) {
                        DeckHeroBannerStyle.STUDIO_DEFAULT -> STUDIO_DEFAULT_5_DRAWABLES
                        DeckHeroBannerStyle.STUDIO_LINK -> List(5) { R.drawable.img_deck_link_bg }
                        DeckHeroBannerStyle.STUDIO_CONTROL -> List(5) { R.drawable.img_deck_control_bg }
                        DeckHeroBannerStyle.STUDIO_STREAM -> List(5) { R.drawable.img_dock_hero_banner_1797562393701 }
                        DeckHeroBannerStyle.STUDIO_TERMINAL -> List(5) { R.drawable.img_deck_terminal_bg }
                        DeckHeroBannerStyle.STUDIO_APPS -> List(5) { R.drawable.img_deck_apps_bg }
                        DeckHeroBannerStyle.THEME_GRADIENT,
                        DeckHeroBannerStyle.MINIMAL,
                        DeckHeroBannerStyle.CUSTOM_IMAGE -> List(5) { null }
                    }
                    Surface(
                        onClick = { onSelectStyle(style) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 84.dp)
                            .testTag("hero_banner_style_${style.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = style.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            // 5 main photos for this artwork style
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                DECK_SLOT_LABELS.forEachIndexed { idx, slotLabel ->
                                    val resId = fiveDrawables[idx]
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    ) {
                                        when {
                                            resId != null -> Image(
                                                painter = painterResource(id = resId),
                                                contentDescription = "${style.label} $slotLabel preview",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            style == DeckHeroBannerStyle.THEME_GRADIENT -> Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.linearGradient(
                                                            colors = listOf(
                                                                MaterialTheme.colorScheme.primaryContainer,
                                                                MaterialTheme.colorScheme.secondaryContainer,
                                                                MaterialTheme.colorScheme.surfaceContainer
                                                            )
                                                        )
                                                    )
                                            )
                                            else -> Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .background(Color.Black.copy(alpha = 0.52f))
                                                .padding(vertical = 1.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = slotLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                maxLines = 1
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
    }
}
