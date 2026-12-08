package io.legado.app.ui.main.bookshelf.style3

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.legado.app.ui.compose.components.PersistentBottomCollapse
import io.legado.app.ui.compose.components.TopNonlinearScrim
import io.legado.app.ui.compose.theme.LocalSameHueColors
import io.legado.app.ui.main.bookshelf.style3.components.ContinueReadingHeroCard
import io.legado.app.ui.main.bookshelf.style3.components.TextFirstBookCard

/**
 * Main screen for the Thumb-First Expressive Bookshelf (`legado-thumb-first-spec`).
 *
 * - Pure vertical timeline with automatic visual tiering (Active serials -> divider -> Dormant library).
 * - Zero solid top AppBar; uses TopNonlinearScrim for Edge-to-Edge status bar legibility.
 * - Floating bottom dock: single Mini-Player Hero Card + 3-tab capsule + refresh-first FAB,
 *   collapsing smoothly on downward scroll without losing composition state.
 * - Tap-to-dismiss guard prevents accidental book opens when any non-modal overlay is expanded.
 */
@Composable
fun BookshelfScreen(
    uiState: BookshelfUiState,
    scrollToTopTrigger: Int,
    onOpenBook: (String) -> Unit,
    onOpenDetails: (String) -> Unit,
    onToggleSelectBook: (String) -> Unit,
    onLongPressBook: (String) -> Unit,
    onRefreshBookshelf: () -> Unit,
    onSwitchTab: (MainTabDestination) -> Unit,
    onReselectBookshelfTab: () -> Unit,
    onLongPressFab: () -> Unit,
    onDismissOverlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    var isBottomChromeVisible by remember { mutableStateOf(true) }

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            isBottomChromeVisible = true
            listState.animateScrollToItem(0)
        }
    }

    // Keep bottom hub visible whenever an overlay or selection mode is active
    LaunchedEffect(uiState.hasActiveOverlay, uiState.isSelectionMode) {
        if (uiState.hasActiveOverlay || uiState.isSelectionMode) {
            isBottomChromeVisible = true
        }
    }

    // Haptic confirmation when refresh completes
    var wasRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isRefreshing) {
        if (wasRefreshing && !uiState.isRefreshing) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        wasRefreshing = uiState.isRefreshing
    }

    val nestedScrollConnection = remember(uiState.hasActiveOverlay, uiState.isSelectionMode) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (uiState.hasActiveOverlay || uiState.isSelectionMode) {
                    isBottomChromeVisible = true
                    return Offset.Zero
                }
                if (available.y < -12f) {
                    isBottomChromeVisible = false
                } else if (available.y > 12f) {
                    isBottomChromeVisible = true
                }
                return Offset.Zero
            }
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomContentSpacer = navBarBottom + if (uiState.continueReadingBook != null) 186.dp else 104.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(nestedScrollConnection),
    ) {
        if (!uiState.isLoading && uiState.totalVisibleCount == 0) {
            EmptyBookshelfPlaceholder(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = statusBarTop + 14.dp,
                    bottom = bottomContentSpacer,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Tier 1: Active serials & recently read books
                items(
                    items = uiState.activeBooks,
                    key = { "active_${it.bookUrl}" },
                ) { book ->
                    TextFirstBookCard(
                        book = book,
                        isSelected = book.bookUrl in uiState.selectedBookUrls,
                        isSelectionMode = uiState.isSelectionMode,
                        onOpenBook = {
                            if (uiState.hasActiveOverlay) {
                                onDismissOverlay()
                            } else if (uiState.isSelectionMode) {
                                onToggleSelectBook(book.bookUrl)
                            } else {
                                onOpenBook(book.bookUrl)
                            }
                        },
                        onOpenDetails = {
                            if (uiState.hasActiveOverlay) {
                                onDismissOverlay()
                            } else {
                                onOpenDetails(book.bookUrl)
                            }
                        },
                        onLongPress = { onLongPressBook(book.bookUrl) },
                        modifier = Modifier.animateItem(),
                    )
                }

                // Automatic visual tiering divider between Active and Dormant library
                if (uiState.activeBooks.isNotEmpty() && uiState.dormantBooks.isNotEmpty()) {
                    item(key = "dormant_tier_divider") {
                        DormantLibraryDivider(
                            count = uiState.dormantBooks.size,
                            modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
                        )
                    }
                }

                // Tier 2: Dormant library (caught up / inactive / completed)
                items(
                    items = uiState.dormantBooks,
                    key = { "dormant_${it.bookUrl}" },
                ) { book ->
                    TextFirstBookCard(
                        book = book,
                        isSelected = book.bookUrl in uiState.selectedBookUrls,
                        isSelectionMode = uiState.isSelectionMode,
                        onOpenBook = {
                            if (uiState.hasActiveOverlay) {
                                onDismissOverlay()
                            } else if (uiState.isSelectionMode) {
                                onToggleSelectBook(book.bookUrl)
                            } else {
                                onOpenBook(book.bookUrl)
                            }
                        },
                        onOpenDetails = {
                            if (uiState.hasActiveOverlay) {
                                onDismissOverlay()
                            } else {
                                onOpenDetails(book.bookUrl)
                            }
                        },
                        onLongPress = { onLongPressBook(book.bookUrl) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        // Non-modal tap-to-dismiss guard over the upper exposed region when overlay is active
        if (uiState.hasActiveOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissOverlay,
                    ),
            )
        }

        // Zero-top-bar nonlinear status bar protection scrim
        TopNonlinearScrim(modifier = Modifier.align(Alignment.TopCenter))

        // Bottom floating dock (Mini-Player Hero Card + 3-Tab Floating Hub & Refresh FAB)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            PersistentBottomCollapse(visible = isBottomChromeVisible) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val heroBook = uiState.continueReadingBook
                    if (heroBook != null && !uiState.isSelectionMode && !uiState.hasActiveOverlay) {
                        ContinueReadingHeroCard(
                            book = heroBook,
                            isLeftHanded = uiState.isLeftHanded,
                            onContinueReading = { onOpenBook(heroBook.bookUrl) },
                            onOpenDetails = { onOpenDetails(heroBook.bookUrl) },
                        )
                    }

                    Phase1BottomHubBar(
                        isLeftHanded = uiState.isLeftHanded,
                        isRefreshing = uiState.isRefreshing,
                        isSelectionMode = uiState.isSelectionMode,
                        selectedCount = uiState.selectedBookUrls.size,
                        onReselectBookshelf = onReselectBookshelfTab,
                        onSwitchTab = onSwitchTab,
                        onRefreshClick = onRefreshBookshelf,
                        onFabLongClick = onLongPressFab,
                    )
                }
            }
        }
    }
}

@Composable
private fun DormantLibraryDivider(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val dividerColor = LocalSameHueColors.current.dormantDivider
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = dividerColor,
        )
        Text(
            text = "已追平 · 沉澱書庫 ($count)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = dividerColor,
        )
    }
}

@Composable
private fun EmptyBookshelfPlaceholder(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoStories,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = "書架目前空空的",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "長按右下角按鈕搜書或匯入本地書籍",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }
}

/**
 * Compact 3-tab floating capsule + refresh-first circular FAB for Phase 1.
 * Will be expanded in Phase 2 with the full Unified Overlay Slot (group sheet,
 * inverted search, fan-out menu, and batch action sheet).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Phase1BottomHubBar(
    isLeftHanded: Boolean,
    isRefreshing: Boolean,
    isSelectionMode: Boolean,
    selectedCount: Int,
    onReselectBookshelf: () -> Unit,
    onSwitchTab: (MainTabDestination) -> Unit,
    onRefreshClick: () -> Unit,
    onFabLongClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val sameHue = LocalSameHueColors.current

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
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                HubNavPillItem(
                    icon = Icons.Rounded.AutoStories,
                    label = "書架",
                    selected = true,
                    onClick = onReselectBookshelf,
                    modifier = Modifier.weight(1f),
                )
                HubNavPillItem(
                    icon = Icons.Rounded.Explore,
                    label = "發現",
                    selected = false,
                    onClick = { onSwitchTab(MainTabDestination.EXPLORE) },
                    modifier = Modifier.weight(1f),
                )
                HubNavPillItem(
                    icon = Icons.Rounded.Settings,
                    label = "設定",
                    selected = false,
                    onClick = { onSwitchTab(MainTabDestination.SETTINGS) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    val fabHub: @Composable () -> Unit = {
        val fabColor = if (isSelectionMode) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        }
        val fabContentColor = if (isSelectionMode) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        }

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
                            onRefreshClick()
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onFabLongClick()
                        },
                    ),
                shape = CircleShape,
                color = fabColor,
                contentColor = fabContentColor,
                shadowElevation = 6.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isSelectionMode) {
                        Text(
                            text = selectedCount.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "刷新書架",
                            modifier = Modifier.size(24.dp),
                        )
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
        modifier = Modifier.fillMaxWidth(),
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        if (selected) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = tint,
                maxLines = 1,
            )
        }
    }
}
