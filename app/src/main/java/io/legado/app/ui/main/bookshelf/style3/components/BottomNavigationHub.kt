package io.legado.app.ui.main.bookshelf.style3.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.ui.compose.theme.LocalSameHueColors
import io.legado.app.ui.main.bookshelf.style3.BookshelfOverlay
import io.legado.app.ui.main.bookshelf.style3.MainTabDestination

/**
 * Floating bottom navigation capsule + refresh-first circular FAB hub
 * (`legado-thumb-first-spec` Section 4).
 *
 * - Full-width 3-tab capsule (`書架`, `發現`, `設定`); re-tapping `書架` summons the
 *   non-modal GroupSheet directly above this bar.
 * - Circular FAB:
 *   - Normal single tap: refresh bookshelf updates (with same-hue outer progress ring).
 *   - Long press: expand staggered fan-out menu (when open, single tap collapses).
 *   - Selection mode: morphs into secondary-container counter orb; tap opens BatchActionSheet.
 * - Automatically mirrors order in left-handed mode.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomNavigationHub(
    bookshelfLabel: String,
    hasActiveFilterOrGroup: Boolean,
    activeOverlay: BookshelfOverlay,
    isLeftHanded: Boolean,
    isRefreshing: Boolean,
    isSelectionMode: Boolean,
    selectedCount: Int,
    onReselectBookshelf: () -> Unit,
    onSwitchTab: (MainTabDestination) -> Unit,
    onFabClick: () -> Unit,
    onFabLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val sameHue = LocalSameHueColors.current
    val isFabMenuOpen = activeOverlay is BookshelfOverlay.FabMenu
    val isGroupSheetOpen = activeOverlay is BookshelfOverlay.GroupSheet

    val navCapsule: @Composable (Modifier) -> Unit = { capsuleModifier ->
        Surface(
            modifier = capsuleModifier.height(60.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val bookshelfTab: @Composable (Modifier) -> Unit = { itemMod ->
                    HubNavPillItem(
                        icon = Icons.Rounded.AutoStories,
                        label = bookshelfLabel.ifBlank { "書架" },
                        selected = true,
                        showChevron = true,
                        chevronExpanded = isGroupSheetOpen,
                        showFilterDot = hasActiveFilterOrGroup,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onReselectBookshelf()
                        },
                        modifier = itemMod,
                    )
                }
                val exploreTab: @Composable (Modifier) -> Unit = { itemMod ->
                    HubNavPillItem(
                        icon = Icons.Rounded.Explore,
                        label = "發現",
                        selected = false,
                        onClick = { onSwitchTab(MainTabDestination.EXPLORE) },
                        modifier = itemMod,
                    )
                }
                val settingsTab: @Composable (Modifier) -> Unit = { itemMod ->
                    HubNavPillItem(
                        icon = Icons.Rounded.Settings,
                        label = "設定",
                        selected = false,
                        onClick = { onSwitchTab(MainTabDestination.SETTINGS) },
                        modifier = itemMod,
                    )
                }

                // Mirror high-frequency bookshelf tab closer to the FAB side
                if (isLeftHanded) {
                    bookshelfTab(Modifier.weight(1.35f))
                    exploreTab(Modifier.weight(0.85f))
                    settingsTab(Modifier.weight(0.85f))
                } else {
                    settingsTab(Modifier.weight(0.85f))
                    exploreTab(Modifier.weight(0.85f))
                    bookshelfTab(Modifier.weight(1.35f))
                }
            }
        }
    }

    val fabHub: @Composable () -> Unit = {
        val targetBg by animateColorAsState(
            targetValue = when {
                isSelectionMode -> MaterialTheme.colorScheme.secondaryContainer
                isFabMenuOpen -> sameHue.deepConfirm
                else -> MaterialTheme.colorScheme.primaryContainer
            },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "fab_bg",
        )
        val targetFg by animateColorAsState(
            targetValue = when {
                isSelectionMode -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onPrimaryContainer
            },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "fab_fg",
        )

        Box(
            modifier = Modifier.size(60.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onFabClick()
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onFabLongClick()
                        },
                    ),
                shape = CircleShape,
                color = targetBg,
                contentColor = targetFg,
                shadowElevation = 6.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = when {
                            isSelectionMode -> "count_$selectedCount"
                            isFabMenuOpen -> "close"
                            else -> "refresh"
                        },
                        transitionSpec = {
                            (fadeIn() + scaleIn(initialScale = 0.78f)) togetherWith
                                (fadeOut() + scaleOut(targetScale = 0.78f))
                        },
                        label = "fab_persona",
                    ) { persona ->
                        when {
                            persona.startsWith("count_") -> {
                                Text(
                                    text = selectedCount.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                            persona == "close" -> {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "關閉選單",
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "刷新書架",
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (isRefreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(60.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = sameHue.progressRingTrack,
                )
            }
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isLeftHanded) {
            fabHub()
            navCapsule(Modifier.weight(1f))
        } else {
            navCapsule(Modifier.weight(1f))
            fabHub()
        }
    }
}

@Composable
private fun HubNavPillItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showChevron: Boolean = false,
    chevronExpanded: Boolean = false,
    showFilterDot: Boolean = false,
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val tint = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (chevronExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "group_chevron",
    )

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            if (showFilterDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showChevron) {
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    tint = tint.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(chevronRotation),
                )
            }
        }
    }
}
