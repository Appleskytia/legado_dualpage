package io.legado.app.ui.main.bookshelf.style3

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import io.legado.app.ui.compose.components.PersistentBottomCollapse
import io.legado.app.ui.compose.components.TopNonlinearScrim
import io.legado.app.ui.compose.theme.LocalSameHueColors
import io.legado.app.ui.main.bookshelf.style3.components.BookshelfOverlaySlot
import io.legado.app.ui.main.bookshelf.style3.components.BottomNavigationHub
import io.legado.app.ui.main.bookshelf.style3.components.ContinueReadingHeroCard
import io.legado.app.ui.main.bookshelf.style3.components.TextFirstBookCard

/**
 * Main screen for the Thumb-First Expressive Bookshelf (`legado-thumb-first-spec`).
 *
 * - Pure vertical timeline with automatic visual tiering (Active serials -> divider -> Dormant library).
 * - Zero solid top AppBar; uses TopNonlinearScrim for Edge-to-Edge status bar legibility.
 * - Floating bottom dock: Unified Overlay Slot (Group / Inverted Search / Fan-Out / Batch),
 *   single Mini-Player Hero Card, and 3-tab BottomNavigationHub + refresh-first FAB.
 * - Scroll-preview + tap-to-dismiss guard: when an overlay is half-open, the user can still
 *   vertically scroll the exposed upper bookshelf preview, while tapping any card or blank area
 *   dismisses the overlay first without accidentally opening a book.
 */
@Composable
fun BookshelfScreen(
    uiState: BookshelfUiState,
    scrollToTopTrigger: Int,
    onOpenBook: (String) -> Unit,
    onOpenDetails: (String) -> Unit,
    onToggleSelectBook: (String) -> Unit,
    onLongPressBook: (String) -> Unit,
    onFabClick: () -> Unit,
    onFabLongClick: () -> Unit,
    onSwitchTab: (MainTabDestination) -> Unit,
    onReselectBookshelfTab: () -> Unit,
    onDismissOverlay: () -> Unit,
    onOpenSearchSheet: () -> Unit,
    onSelectGroup: (Long) -> Unit,
    onSelectQuickFilter: (QuickFilter) -> Unit,
    onOpenGroupManage: () -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onSubmitSearchHistory: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onOpenGlobalSearch: (String?) -> Unit,
    onOpenLocalImport: () -> Unit,
    onEnterSelectionMode: () -> Unit,
    onOpenBookshelfConfig: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onBatchRefresh: () -> Unit,
    onBatchMoveGroup: () -> Unit,
    onBatchMarkRead: () -> Unit,
    onBatchDelete: () -> Unit,
    onExitSelectionMode: () -> Unit,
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

    LaunchedEffect(uiState.hasActiveOverlay, uiState.isSelectionMode) {
        if (uiState.hasActiveOverlay || uiState.isSelectionMode) {
            isBottomChromeVisible = true
        }
    }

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

    val dismissOnBlankTapModifier = Modifier.pointerInput(uiState.hasActiveOverlay) {
        if (uiState.hasActiveOverlay) {
            detectTapGestures(onTap = { onDismissOverlay() })
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(nestedScrollConnection),
    ) {
        if (!uiState.isLoading && uiState.totalVisibleCount == 0) {
            EmptyBookshelfPlaceholder(
                hasFilter = uiState.hasActiveFilterOrGroup,
                modifier = Modifier
                    .fillMaxSize()
                    .then(dismissOnBlankTapModifier)
                    .padding(horizontal = 32.dp),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(dismissOnBlankTapModifier),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = statusBarTop + 14.dp,
                    bottom = bottomContentSpacer,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = uiState.activeBooks,
                    key = { "active_${it.bookUrl}" },
                ) { book ->
                    TextFirstBookCard(
                        book = book,
                        isSelected = book.bookUrl in uiState.selectedBookUrls,
                        isSelectionMode = uiState.isSelectionMode,
                        onOpenBook = {
                            when {
                                uiState.hasActiveOverlay -> onDismissOverlay()
                                uiState.isSelectionMode -> onToggleSelectBook(book.bookUrl)
                                else -> onOpenBook(book.bookUrl)
                            }
                        },
                        onOpenDetails = {
                            if (uiState.hasActiveOverlay) {
                                onDismissOverlay()
                            } else {
                                onOpenDetails(book.bookUrl)
                            }
                        },
                        onLongPress = {
                            if (uiState.hasActiveOverlay) {
                                onDismissOverlay()
                            } else {
                                onLongPressBook(book.bookUrl)
                            }
                        },
                        modifier = Modifier.animateItem(),
                    )
                }

                if (uiState.activeBooks.isNotEmpty() && uiState.dormantBooks.isNotEmpty()) {
                    item(key = "dormant_tier_divider") {
                        DormantLibraryDivider(
                            count = uiState.dormantBooks.size,
                            modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
                        )
                    }
                }

                items(
                    items = uiState.dormantBooks,
                    key = { "dormant_${it.bookUrl}" },
                ) { book ->
                    TextFirstBookCard(
                        book = book,
                        isSelected = book.bookUrl in uiState.selectedBookUrls,
                        isSelectionMode = uiState.isSelectionMode,
                        onOpenBook = {
                            when {
                                uiState.hasActiveOverlay -> onDismissOverlay()
                                uiState.isSelectionMode -> onToggleSelectBook(book.bookUrl)
                                else -> onOpenBook(book.bookUrl)
                            }
                        },
                        onOpenDetails = {
                            if (uiState.hasActiveOverlay) {
                                onDismissOverlay()
                            } else {
                                onOpenDetails(book.bookUrl)
                            }
                        },
                        onLongPress = {
                            if (uiState.hasActiveOverlay) {
                                onDismissOverlay()
                            } else {
                                onLongPressBook(book.bookUrl)
                            }
                        },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        // Zero-top-bar nonlinear status bar protection scrim
        TopNonlinearScrim(modifier = Modifier.align(Alignment.TopCenter))

        // Bottom floating dock: Unified Overlay Slot + Hero Card + BottomNavigationHub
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
                    BookshelfOverlaySlot(
                        uiState = uiState,
                        onDismiss = onDismissOverlay,
                        onOpenSearchSheet = onOpenSearchSheet,
                        onSelectGroup = onSelectGroup,
                        onSelectQuickFilter = onSelectQuickFilter,
                        onOpenGroupManage = onOpenGroupManage,
                        onUpdateSearchQuery = onUpdateSearchQuery,
                        onSubmitSearchHistory = onSubmitSearchHistory,
                        onClearSearchHistory = onClearSearchHistory,
                        onOpenGlobalSearch = onOpenGlobalSearch,
                        onOpenLocalImport = onOpenLocalImport,
                        onEnterSelectionMode = onEnterSelectionMode,
                        onOpenBookshelfConfig = onOpenBookshelfConfig,
                        onSelectAll = onSelectAll,
                        onInvertSelection = onInvertSelection,
                        onBatchRefresh = onBatchRefresh,
                        onBatchMoveGroup = onBatchMoveGroup,
                        onBatchMarkRead = onBatchMarkRead,
                        onBatchDelete = onBatchDelete,
                        onExitSelectionMode = onExitSelectionMode,
                    )

                    val heroBook = uiState.continueReadingBook
                    if (heroBook != null && !uiState.isSelectionMode && !uiState.hasActiveOverlay) {
                        ContinueReadingHeroCard(
                            book = heroBook,
                            isLeftHanded = uiState.isLeftHanded,
                            onContinueReading = { onOpenBook(heroBook.bookUrl) },
                            onOpenDetails = { onOpenDetails(heroBook.bookUrl) },
                        )
                    }

                    BottomNavigationHub(
                        bookshelfLabel = uiState.selectedGroupName.ifBlank { "書架" },
                        hasActiveFilterOrGroup = uiState.hasActiveFilterOrGroup,
                        activeOverlay = uiState.activeOverlay,
                        isLeftHanded = uiState.isLeftHanded,
                        isRefreshing = uiState.isRefreshing,
                        isSelectionMode = uiState.isSelectionMode,
                        selectedCount = uiState.selectedBookUrls.size,
                        onReselectBookshelf = onReselectBookshelfTab,
                        onSwitchTab = onSwitchTab,
                        onFabClick = onFabClick,
                        onFabLongClick = onFabLongClick,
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
private fun EmptyBookshelfPlaceholder(
    hasFilter: Boolean,
    modifier: Modifier = Modifier,
) {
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
                text = if (hasFilter) "沒有符合目前篩選條件的書籍" else "書架目前空空的",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (hasFilter) "點擊「書架」切換分組或按返回鍵清除篩選" else "長按右下角按鈕搜書或匯入本地書籍",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }
}
