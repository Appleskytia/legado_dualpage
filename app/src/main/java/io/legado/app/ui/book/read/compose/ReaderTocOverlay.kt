package io.legado.app.ui.book.read.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch

/**
 * Virtualized long-TOC overlay with inverted bottom thumb hotzone
 * (`legado-thumb-first-spec` Section 5.2).
 *
 * - Virtualized `LazyColumn` handles thousands of chapters cleanly.
 * - High-frequency controls ("Locate Current", "Reverse Order", "Search Chapter", "Bookmarks")
 *   are anchored at the very bottom edge closest to the thumb and keyboard (`NavBar ∪ IME`).
 */
@Composable
fun ReaderTocOverlay(
    chapters: ImmutableList<ReaderTocItemUi>,
    currentChapterIndex: Int,
    onSelectChapter: (Int) -> Unit,
    onOpenLegacyToc: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Strictly decoupled local TOC search & order state
    var searchQuery by remember { mutableStateOf("") }
    var isReversed by remember { mutableStateOf(false) }

    val displayedChapters = remember(chapters, searchQuery, isReversed) {
        val base = if (searchQuery.isBlank()) {
            chapters
        } else {
            val q = searchQuery.trim()
            chapters.filter { it.title.contains(q, ignoreCase = true) }
        }
        if (isReversed) base.asReversed() else base
    }

    // Auto-scroll to current chapter once on open
    LaunchedEffect(chapters.size, currentChapterIndex) {
        val targetPos = displayedChapters.indexOfFirst { it.index == currentChapterIndex }
        if (targetPos >= 0) {
            listState.scrollToItem((targetPos - 2).coerceAtLeast(0))
        }
    }

    SteplessOverlaySheet(
        modifier = modifier,
        initialHeight = 420.dp,
        minHeight = 200.dp,
        maxHeight = 620.dp,
        applySystemAndImeInsets = true,
        onDismissByDrag = onDismiss,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(
                items = displayedChapters,
                key = { it.index },
            ) { item ->
                val bg = if (item.isCurrent) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val textColor = when {
                    item.isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
                    item.isVolume -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!item.isVolume) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectChapter(item.index)
                            }
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = bg,
                ) {
                    Text(
                        text = item.title,
                        style = if (item.isCurrent || item.isVolume) {
                            MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        } else {
                            MaterialTheme.typography.bodyMedium
                        },
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            modifier = Modifier.padding(horizontal = 14.dp),
        )

        // Inverted bottom hotzone: chapter search + high-frequency thumb actions
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            singleLine = true,
            shape = CircleShape,
            placeholder = { Text("搜尋章節（共 ${chapters.size} 章）…") },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "清除", modifier = Modifier.size(18.dp))
                    }
                }
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TocBottomActionChip(
                icon = Icons.Rounded.MyLocation,
                label = "定位當前",
                onClick = {
                    val pos = displayedChapters.indexOfFirst { it.index == currentChapterIndex }
                    if (pos >= 0) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            listState.animateScrollToItem((pos - 2).coerceAtLeast(0))
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            )
            TocBottomActionChip(
                icon = Icons.Rounded.SwapVert,
                label = if (isReversed) "倒序" else "正序",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isReversed = !isReversed
                },
                modifier = Modifier.weight(1f),
            )
            TocBottomActionChip(
                icon = Icons.Rounded.BookmarkBorder,
                label = "書籤",
                onClick = {
                    onDismiss()
                    onOpenLegacyToc()
                },
                modifier = Modifier.weight(0.9f),
            )
        }
    }
}

@Composable
private fun TocBottomActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
