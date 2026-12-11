package io.legado.app.ui.main.bookshelf.style3

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
 * - Responsive pure vertical timeline/grid with automatic visual tiering (Active serials -> divider -> Dormant library)
 *   and native Material 3 PullToRefreshBox for shelf updates.
 * - On wide screens (`>= 600dp`), adapts to user-configurable multi-column grid (default 3, up to 5 columns)
 *   and caps the floating dock width (`<= 520dp`) with configurable Left / Center (right-handed FAB) / Right docking.
 * - Zero solid top AppBar; uses TopNonlinearScrim for Edge-to-Edge status bar legibility.
 * - Floating bottom dock: independent Unified Overlay Slot (Group / Inverted Search / Fan-Out / Batch),
 *   smoothly animated Mini-Player Hero Card, and 4-item BottomNavigationHub + `+` FAB.
 * - Scroll-preview + tap-to-dismiss guard: when an overlay is half-open, the user can still
 *   vertically scroll the exposed upper bookshelf preview, while tapping any card or blank area
 *   dismisses the overlay first without accidentally opening a book.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookshelfScreen(
    uiState: BookshelfUiState,
    scrollToTopTrigger: Int,
    onOpenBook: (String) -> Unit,
    onOpenDetails: (String) -> Unit,
    onToggleSelectBook: (String) -> Unit,
    onLongPressBook: (String) -> Unit,
    onRefreshBookshelf: () -> Unit,
    onSearchClick: () -> Unit,
    onFabClick: () -> Unit,
    onSwitchTab: (MainTabDestination) -> Unit,
    onReselectBookshelfTab: () -> Unit,
    onDismissOverlay: () -> Unit,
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
    onOpenStylePrefs: () -> Unit,
    onToggleLeftHanded: (Boolean) -> Unit,
    onToggleAmoledBlack: (Boolean) -> Unit,
    onSelectWideDockAlignment: (WideDockAlignment) -> Unit,
    onSelectWideGridColumns: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onBatchRefresh: () -> Unit,
    onBatchMoveGroup: () -> Unit,
    onApplyBatchGroupMask: (Long) -> Unit,
    onBatchMarkRead: () -> Unit,
    onConfirmBatchDelete: (Boolean) -> Unit,
    onExitSelectionMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()
    val haptic = LocalHapticFeedback.current
    var isBottomChromeVisible by remember { mutableStateOf(true) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteOriginalFile by remember { mutableStateOf(false) }

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            isBottomChromeVisible = true
            gridState.animateScrollToItem(0)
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

    val pullToRefreshState = rememberPullToRefreshState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(nestedScrollConnection),
    ) {
        val screenWidthDp = maxWidth.value.toInt()
        val isWideScreen = screenWidthDp >= WIDE_SCREEN_MIN_DP
        val gridColumns = resolveBookshelfGridColumns(screenWidthDp, uiState.wideGridColumns)
        val isCompactCard = gridColumns >= 4
        val effectiveLeftHanded = resolveEffectiveDockLeftHanded(
            isWideScreen = isWideScreen,
            isLeftHanded = uiState.isLeftHanded,
            wideDockAlignment = uiState.wideDockAlignment,
        )
        val dockBoxAlignment = if (!isWideScreen) {
            Alignment.BottomCenter
        } else {
            when (uiState.wideDockAlignment) {
                WideDockAlignment.LEFT -> Alignment.BottomStart
                WideDockAlignment.CENTER -> Alignment.BottomCenter
                WideDockAlignment.RIGHT -> Alignment.BottomEnd
            }
        }
        val dockWidthModifier = if (isWideScreen) {
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = if (uiState.wideDockAlignment == WideDockAlignment.CENTER) 0.dp else 12.dp)
        } else {
            Modifier.fillMaxWidth()
        }
        val listHorizontalPadding = if (isWideScreen) 24.dp else 14.dp

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefreshBookshelf,
            state = pullToRefreshState,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullToRefreshState,
                    isRefreshing = uiState.isRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = statusBarTop + 8.dp),
                )
            },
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
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(dismissOnBlankTapModifier),
                    contentPadding = PaddingValues(
                        start = listHorizontalPadding,
                        end = listHorizontalPadding,
                        top = statusBarTop + 14.dp,
                        bottom = bottomContentSpacer,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                            compact = isCompactCard,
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
                        item(
                            key = "dormant_tier_divider",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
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
                            compact = isCompactCard,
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
        }

        // Zero-top-bar nonlinear status bar protection scrim
        TopNonlinearScrim(modifier = Modifier.align(Alignment.TopCenter))

        // Bottom floating dock: independent Unified Overlay Slot + collapsing Hero Card & BottomNavigationHub
        Column(
            modifier = Modifier
                .align(dockBoxAlignment)
                .then(dockWidthModifier)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            BookshelfOverlaySlot(
                uiState = uiState,
                effectiveLeftHanded = effectiveLeftHanded,
                onDismiss = onDismissOverlay,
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
                onOpenStylePrefs = onOpenStylePrefs,
                onToggleLeftHanded = onToggleLeftHanded,
                onToggleAmoledBlack = onToggleAmoledBlack,
                onSelectWideDockAlignment = onSelectWideDockAlignment,
                onSelectWideGridColumns = onSelectWideGridColumns,
                onSelectAll = onSelectAll,
                onInvertSelection = onInvertSelection,
                onBatchRefresh = onBatchRefresh,
                onBatchMoveGroup = onBatchMoveGroup,
                onApplyBatchGroupMask = onApplyBatchGroupMask,
                onBatchMarkRead = onBatchMarkRead,
                onBatchDelete = {
                    deleteOriginalFile = false
                    showDeleteConfirm = true
                },
                onExitSelectionMode = onExitSelectionMode,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            PersistentBottomCollapse(visible = isBottomChromeVisible) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    val heroBook = uiState.continueReadingBook
                    var lastHeroBook by remember { mutableStateOf(heroBook) }
                    if (heroBook != null) {
                        lastHeroBook = heroBook
                    }
                    AnimatedVisibility(
                        visible = heroBook != null && !uiState.isSelectionMode && !uiState.hasActiveOverlay,
                        enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                            expandVertically(
                                expandFrom = Alignment.Bottom,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            ),
                        exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                            shrinkVertically(
                                shrinkTowards = Alignment.Bottom,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            ),
                    ) {
                        lastHeroBook?.let { displayHero ->
                            ContinueReadingHeroCard(
                                book = displayHero,
                                isLeftHanded = effectiveLeftHanded,
                                onContinueReading = { onOpenBook(displayHero.bookUrl) },
                                onOpenDetails = { onOpenDetails(displayHero.bookUrl) },
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                    }

                    BottomNavigationHub(
                        bookshelfLabel = uiState.selectedGroupName.ifBlank { "書架" },
                        hasActiveFilterOrGroup = uiState.hasActiveFilterOrGroup,
                        hasActiveSearchQuery = uiState.searchQuery.isNotBlank(),
                        activeOverlay = uiState.activeOverlay,
                        isLeftHanded = effectiveLeftHanded,
                        isRefreshing = uiState.isRefreshing,
                        isSelectionMode = uiState.isSelectionMode,
                        selectedCount = uiState.selectedBookUrls.size,
                        onReselectBookshelf = onReselectBookshelfTab,
                        onSearchClick = onSearchClick,
                        onSwitchTab = onSwitchTab,
                        onFabClick = onFabClick,
                    )
                }
            }
        }

        if (showDeleteConfirm) {
            val selectedCount = uiState.selectedBookUrls.size
            val hasLocalSelected = remember(uiState.activeBooks, uiState.dormantBooks, uiState.selectedBookUrls) {
                (uiState.activeBooks + uiState.dormantBooks).any {
                    it.isLocal && it.bookUrl in uiState.selectedBookUrls
                }
            }
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("移出書架") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("確定要將已選取的 $selectedCount 本書移出書架嗎？")
                        if (hasLocalSelected) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = deleteOriginalFile,
                                    onCheckedChange = { deleteOriginalFile = it },
                                )
                                Text(
                                    text = "同時刪除本地原檔",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirm = false
                            onConfirmBatchDelete(deleteOriginalFile)
                        },
                    ) {
                        Text("確認移除", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("取消")
                    }
                },
            )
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
                text = if (hasFilter) "點擊「書架」切換分組或按返回鍵清除篩選" else "點擊右下角 + 按鈕搜書或匯入本地書籍",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }
}
