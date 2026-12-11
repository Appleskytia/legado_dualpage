package io.legado.app.ui.main.bookshelf.style3.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.ui.main.bookshelf.style3.BookShelfCardUi
import io.legado.app.ui.main.bookshelf.style3.cover.LegadoBookCoverThumbnail

/**
 * Text-first pure Tonal Surface bookshelf card (`legado-thumb-first-spec` Section 2).
 *
 * - Never uses the book cover as a card background (avoids multi-card visual noise).
 * - Left: compact 0.71 aspect-ratio thumbnail (or same-hue initial fallback).
 * - Center: bold title (max 2 lines) + secondary author & chapter line.
 * - Right: exact unread chapter count capsule (`+N`) when unread > 0, clean whitespace when caught up.
 * - Single tap: enter reader directly; Left swipe / long-press / subtle `⋮`: open book details or selection.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TextFirstBookCard(
    book: BookShelfCardUi,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onOpenBook: () -> Unit,
    onOpenDetails: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val contentAlpha = if (book.isActiveTier || isSelected) 1f else 0.72f
    val coverWidth = if (compact) 38.dp else 44.dp
    val coverHeight = if (compact) 54.dp else 62.dp
    val rightSlotSize = if (compact) 34.dp else 40.dp

    val swipeState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart && !isSelectionMode) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onOpenDetails()
            }
            // Always snap back: left swipe is a quick action trigger, not destructive removal.
            false
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.28f },
    )

    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier.fillMaxWidth(),
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = !isSelectionMode,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "詳情",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        },
    ) {
        val containerColor = when {
            isSelected -> MaterialTheme.colorScheme.secondaryContainer
            book.isActiveTier -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .combinedClickable(
                    onClick = onOpenBook,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    },
                ),
            shape = RoundedCornerShape(18.dp),
            color = containerColor,
            tonalElevation = if (book.isActiveTier) 1.dp else 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(contentAlpha)
                    .padding(
                        start = if (compact) 10.dp else 12.dp,
                        top = if (compact) 8.dp else 10.dp,
                        bottom = if (compact) 8.dp else 10.dp,
                        end = 4.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left: fixed-ratio small rounded cover thumbnail as color memory anchor
                Box(
                    modifier = Modifier
                        .width(coverWidth)
                        .height(coverHeight)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    LegadoBookCoverThumbnail(
                        bookName = book.name,
                        coverUrl = book.coverUrl,
                        sourceOrigin = book.origin,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Spacer(modifier = Modifier.width(if (compact) 8.dp else 12.dp))

                // Center: primary visual weight on title + author/chapter subtitle
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = book.name,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (compact) 14.sp else 15.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (book.subtitleLine.isNotBlank()) {
                        Text(
                            text = book.subtitleLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(if (compact) 4.dp else 8.dp))

                // Right: exact unread count capsule (+N) + fixed action/selection slot (zero horizontal shift)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (book.isUpdateError) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (book.unreadCount > 0) {
                        val badgeText = if (book.unreadCount > 999) "+999" else "+${book.unreadCount}"
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                ),
                                modifier = Modifier.padding(
                                    horizontal = if (compact) 6.dp else 8.dp,
                                    vertical = 3.dp,
                                ),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.size(rightSlotSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelectionMode) {
                            Icon(
                                imageVector = if (isSelected) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = if (isSelected) "已選取" else "未選取",
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                },
                                modifier = Modifier.size(if (compact) 20.dp else 22.dp),
                            )
                        } else {
                            IconButton(
                                onClick = onOpenDetails,
                                modifier = Modifier.size(rightSlotSize),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "詳情",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
