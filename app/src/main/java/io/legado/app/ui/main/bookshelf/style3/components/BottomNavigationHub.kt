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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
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
 * Floating bottom navigation capsule + action `+` circular FAB hub
 * (`legado-thumb-first-spec` Section 4).
 *
 * - 4-item capsule (handedness-mirrored so highest-frequency controls sit closest to the FAB):
 *   - Right-handed: `[ 設定 | 發現 | 書架▾ | 🔍 ]  ( + )`
 *   - Left-handed:  `( + )  [ 🔍 | 書架▾ | 發現 | 設定 ]`
 * - Re-tapping `書架▾` toggles the non-modal GroupSheet; tapping `🔍` toggles SearchSheet.
 * - Circular FAB:
 *   - Normal single tap: smoothly rotates `+` by 135° into `×` and toggles the 5-action FabMenu.
 *   - Selection mode: morphs into secondary-container counter orb; tap toggles BatchActionSheet.
 *   - Pull-to-refresh active: displays a same-hue outer progress ring around the FAB.
 */
@Composable
fun BottomNavigationHub(
    bookshelfLabel: String,
    hasActiveFilterOrGroup: Boolean,
    hasActiveSearchQuery: Boolean,
    activeOverlay: BookshelfOverlay,
    isLeftHanded: Boolean,
    isRefreshing: Boolean,
    isSelectionMode: Boolean,
    selectedCount: Int,
    onReselectBookshelf: () -> Unit,
    onSearchClick: () -> Unit,
    onSwitchTab: (MainTabDestination) -> Unit,
    onFabClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val sameHue = LocalSameHueColors.current
    val isFabMenuOpen = activeOverlay is BookshelfOverlay.FabMenu
    val isGroupSheetOpen = activeOverlay is BookshelfOverlay.GroupSheet
    val isSearchActive = activeOverlay is BookshelfOverlay.SearchSheet || hasActiveSearchQuery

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
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val settingsButton: @Composable () -> Unit = {
                    HubIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "設定",
                        highlighted = false,
                        onClick = { onSwitchTab(MainTabDestination.SETTINGS) },
                    )
                }
                val exploreButton: @Composable () -> Unit = {
                    HubIconButton(
                        icon = Icons.Rounded.Explore,
                        contentDescription = "發現",
                        highlighted = false,
                        onClick = { onSwitchTab(MainTabDestination.EXPLORE) },
                    )
                }
                val bookshelfPill: @Composable (Modifier) -> Unit = { itemMod ->
                    HubBookshelfPill(
                        label = bookshelfLabel.ifBlank { "書架" },
                        chevronExpanded = isGroupSheetOpen,
                        showFilterDot = hasActiveFilterOrGroup,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onReselectBookshelf()
                        },
                        modifier = itemMod,
                    )
                }
                val searchButton: @Composable () -> Unit = {
                    HubIconButton(
                        icon = Icons.Rounded.Search,
                        contentDescription = "書櫃搜尋",
                        highlighted = isSearchActive,
                        showDot = hasActiveSearchQuery,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSearchClick()
                        },
                    )
                }

                // Place highest-frequency 書架▾ & 🔍 closest to the FAB side
                if (isLeftHanded) {
                    searchButton()
                    bookshelfPill(Modifier.weight(1f))
                    exploreButton()
                    settingsButton()
                } else {
                    settingsButton()
                    exploreButton()
                    bookshelfPill(Modifier.weight(1f))
                    searchButton()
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
        val fabRotation by animateFloatAsState(
            targetValue = if (isFabMenuOpen) 135f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "fab_add_rotation",
        )

        Box(
            modifier = Modifier.size(60.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .clickable(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFabClick()
                        },
                    ),
                shape = CircleShape,
                color = targetBg,
                contentColor = targetFg,
                shadowElevation = 6.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = isSelectionMode,
                        transitionSpec = {
                            (fadeIn() + scaleIn(initialScale = 0.78f)) togetherWith
                                (fadeOut() + scaleOut(targetScale = 0.78f))
                        },
                        label = "fab_persona",
                    ) { selecting ->
                        if (selecting) {
                            Text(
                                text = selectedCount.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = if (isFabMenuOpen) "關閉動作選單" else "展開動作選單",
                                modifier = Modifier
                                    .size(26.dp)
                                    .rotate(fabRotation),
                            )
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
private fun HubIconButton(
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDot: Boolean = false,
) {
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "hub_icon_bg",
    )
    val tint by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "hub_icon_tint",
    )

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun HubBookshelfPill(
    label: String,
    chevronExpanded: Boolean,
    showFilterDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = MaterialTheme.colorScheme.secondaryContainer
    val tint = MaterialTheme.colorScheme.onSecondaryContainer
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
                imageVector = Icons.Rounded.AutoStories,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp),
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
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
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
