package io.legado.app.ui.main.bookshelf.style3.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FlipToBack
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.main.bookshelf.style3.BookGroupChipUi
import io.legado.app.ui.main.bookshelf.style3.BookshelfOverlay
import io.legado.app.ui.main.bookshelf.style3.BookshelfUiState
import io.legado.app.ui.main.bookshelf.style3.MAX_WIDE_GRID_COLUMNS
import io.legado.app.ui.main.bookshelf.style3.MIN_WIDE_GRID_COLUMNS
import io.legado.app.ui.main.bookshelf.style3.QuickFilter
import io.legado.app.ui.main.bookshelf.style3.WideDockAlignment

/**
 * Unified non-modal overlay slot growing directly above the BottomNavigationHub.
 *
 * Strictly mutually exclusive via `sealed interface BookshelfOverlay`:
 * - [BookshelfOverlay.GroupSheet]: stepless non-modal group & quick-filter sheet.
 * - [BookshelfOverlay.SearchSheet]: inverted bottom-up history + bottom-edge input.
 * - [BookshelfOverlay.FabMenu]: thumb-aligned fan-out quick actions.
 * - [BookshelfOverlay.BatchActionSheet]: non-modal multi-select batch toolbar.
 */
@Composable
fun BookshelfOverlaySlot(
    uiState: BookshelfUiState,
    effectiveLeftHanded: Boolean,
    onDismiss: () -> Unit,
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
    onBatchDelete: () -> Unit,
    onExitSelectionMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pivotX = if (effectiveLeftHanded) 0.15f else 0.85f

    AnimatedContent(
        targetState = uiState.activeOverlay,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            val enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                scaleIn(
                    initialScale = 0.92f,
                    transformOrigin = TransformOrigin(pivotX, 1f),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            val exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                scaleOut(
                    targetScale = 0.94f,
                    transformOrigin = TransformOrigin(pivotX, 1f),
                )
            enter togetherWith exit
        },
        label = "unified_overlay_slot",
    ) { overlay ->
        when (overlay) {
            BookshelfOverlay.None -> Unit

            BookshelfOverlay.GroupSheet -> {
                GroupFilterOverlay(
                    groups = uiState.groups,
                    activeQuickFilter = uiState.activeQuickFilter,
                    onSelectGroup = onSelectGroup,
                    onSelectQuickFilter = onSelectQuickFilter,
                    onOpenGroupManage = onOpenGroupManage,
                    onDismiss = onDismiss,
                )
            }

            BookshelfOverlay.SearchSheet -> {
                InvertedSearchOverlay(
                    query = uiState.searchQuery,
                    history = uiState.recentSearchHistory,
                    onQueryChange = onUpdateSearchQuery,
                    onSubmitHistory = onSubmitSearchHistory,
                    onClearHistory = onClearSearchHistory,
                    onOpenGlobalSearch = onOpenGlobalSearch,
                    onDismiss = onDismiss,
                )
            }

            BookshelfOverlay.FabMenu -> {
                FabFanOutMenu(
                    isLeftHanded = effectiveLeftHanded,
                    onOpenGlobalSearch = { onDismiss(); onOpenGlobalSearch(null) },
                    onOpenLocalImport = { onDismiss(); onOpenLocalImport() },
                    onEnterSelectionMode = onEnterSelectionMode,
                    onOpenStylePrefs = onOpenStylePrefs,
                    onOpenBookshelfConfig = { onDismiss(); onOpenBookshelfConfig() },
                )
            }

            BookshelfOverlay.BatchActionSheet -> {
                BatchActionOverlay(
                    selectedCount = uiState.selectedBookUrls.size,
                    onSelectAll = onSelectAll,
                    onInvertSelection = onInvertSelection,
                    onBatchRefresh = onBatchRefresh,
                    onBatchMoveGroup = onBatchMoveGroup,
                    onBatchMarkRead = onBatchMarkRead,
                    onBatchDelete = onBatchDelete,
                    onExitSelectionMode = onExitSelectionMode,
                )
            }

            BookshelfOverlay.BatchGroupPicker -> {
                BatchGroupPickerOverlay(
                    groups = uiState.groups.filter { it.groupId > 0L },
                    selectedCount = uiState.selectedBookUrls.size,
                    onApplyMask = onApplyBatchGroupMask,
                    onDismiss = onDismiss,
                )
            }

            BookshelfOverlay.StylePrefsSheet -> {
                StylePrefsOverlay(
                    isLeftHanded = uiState.isLeftHanded,
                    amoledPureBlack = uiState.amoledPureBlack,
                    wideDockAlignment = uiState.wideDockAlignment,
                    wideGridColumns = uiState.wideGridColumns,
                    onToggleLeftHanded = onToggleLeftHanded,
                    onToggleAmoledBlack = onToggleAmoledBlack,
                    onSelectWideDockAlignment = onSelectWideDockAlignment,
                    onSelectWideGridColumns = onSelectWideGridColumns,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun GroupFilterOverlay(
    groups: List<BookGroupChipUi>,
    activeQuickFilter: QuickFilter,
    onSelectGroup: (Long) -> Unit,
    onSelectQuickFilter: (QuickFilter) -> Unit,
    onOpenGroupManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Strictly decoupled local input state for filtering groups (never shares state with book search)
    var groupFilterKeyword by remember { mutableStateOf("") }
    val filteredGroups = remember(groups, groupFilterKeyword) {
        if (groupFilterKeyword.isBlank()) {
            groups
        } else {
            groups.filter { it.name.contains(groupFilterKeyword.trim(), ignoreCase = true) }
        }
    }

    SteplessOverlaySheet(
        initialHeight = 290.dp,
        minHeight = 128.dp,
        maxHeight = 520.dp,
        onDismissByDrag = onDismiss,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "分組與快速篩選",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(onClick = { onDismiss(); onOpenGroupManage() }) {
                Text(text = "管理分組", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Virtualized group list
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(
                items = filteredGroups.chunked(3),
                key = { row -> row.joinToString("_") { it.groupId.toString() } },
            ) { rowGroups ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (group in rowGroups) {
                        FilterChip(
                            selected = group.isSelected,
                            onClick = { onSelectGroup(group.groupId) },
                            label = {
                                Text(
                                    text = group.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - rowGroups.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        // Inverted ergonomics: highest-frequency quick status chips anchored at very bottom closest to thumb
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = activeQuickFilter == QuickFilter.ALL,
                    onClick = { onSelectQuickFilter(QuickFilter.ALL) },
                    label = { Text("全部狀態") },
                )
            }
            item {
                FilterChip(
                    selected = activeQuickFilter == QuickFilter.UNREAD,
                    onClick = { onSelectQuickFilter(QuickFilter.UNREAD) },
                    label = { Text("有未讀") },
                )
            }
            item {
                FilterChip(
                    selected = activeQuickFilter == QuickFilter.LOCAL,
                    onClick = { onSelectQuickFilter(QuickFilter.LOCAL) },
                    label = { Text("本地書") },
                )
            }
            item {
                FilterChip(
                    selected = activeQuickFilter == QuickFilter.UPDATE_ERROR,
                    onClick = { onSelectQuickFilter(QuickFilter.UPDATE_ERROR) },
                    label = { Text("更新異常") },
                )
            }
        }
    }
}

@Composable
private fun InvertedSearchOverlay(
    query: String,
    history: List<String>,
    onQueryChange: (String) -> Unit,
    onSubmitHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenGlobalSearch: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 250.dp,
        minHeight = 128.dp,
        maxHeight = 460.dp,
        onDismissByDrag = onDismiss,
    ) {
        // Inverted history: newest entries placed closest to bottom search box & thumb
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            reverseLayout = true,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(
                items = history.asReversed(),
                key = { it },
            ) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onQueryChange(item) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (history.isNotEmpty()) {
                item(key = "clear_history_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "最近搜尋（最新在最下）",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onClearHistory) {
                            Text("清空", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Bottom-most search input bar closest to thumb & IME
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = CircleShape,
                placeholder = { Text("篩選書櫃書名或作者…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清除",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { onSubmitHistory(query) },
                ),
            )
            Surface(
                onClick = {
                    onSubmitHistory(query)
                    onOpenGlobalSearch(query.takeIf { it.isNotBlank() })
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.height(50.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = "全站搜書",
                        modifier = Modifier.size(18.dp),
                    )
                    Text("全站", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun FabFanOutMenu(
    isLeftHanded: Boolean,
    onOpenGlobalSearch: () -> Unit,
    onOpenLocalImport: () -> Unit,
    onEnterSelectionMode: () -> Unit,
    onOpenStylePrefs: () -> Unit,
    onOpenBookshelfConfig: () -> Unit,
) {
    val alignment = if (isLeftHanded) Alignment.Start else Alignment.End

    // Ordered farthest-to-closest from top to bottom so highest-frequency items sit closest to + FAB
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FanOutMenuItem(
            icon = Icons.Rounded.Tune,
            label = "書櫃樣式設定",
            onClick = onOpenBookshelfConfig,
        )
        FanOutMenuItem(
            icon = Icons.Rounded.Tune,
            label = "單手與純黑偏好",
            onClick = onOpenStylePrefs,
        )
        FanOutMenuItem(
            icon = Icons.Rounded.Checklist,
            label = "多選管理",
            onClick = onEnterSelectionMode,
        )
        FanOutMenuItem(
            icon = Icons.Rounded.FileOpen,
            label = "匯入本地書",
            onClick = onOpenLocalImport,
        )
        FanOutMenuItem(
            icon = Icons.Rounded.Public,
            label = "全站搜書",
            onClick = onOpenGlobalSearch,
            emphasized = true,
        )
    }
}

@Composable
private fun BatchGroupPickerOverlay(
    groups: List<BookGroupChipUi>,
    selectedCount: Int,
    onApplyMask: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedMask by remember { mutableStateOf(0L) }

    SteplessOverlaySheet(
        initialHeight = 270.dp,
        minHeight = 148.dp,
        maxHeight = 460.dp,
        onDismissByDrag = onDismiss,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "移至分組（$selectedCount 本）",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(onClick = { onApplyMask(selectedMask) }) {
                Text(
                    text = if (selectedMask == 0L) "移出分組" else "套用分組",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }

        if (groups.isEmpty()) {
            Text(
                text = "尚未建立自訂分組",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(
                    items = groups.chunked(3),
                    key = { row -> row.joinToString("_") { it.groupId.toString() } },
                ) { rowGroups ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (group in rowGroups) {
                            val checked = (selectedMask and group.groupId) != 0L
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    selectedMask = if (checked) {
                                        selectedMask and group.groupId.inv()
                                    } else {
                                        selectedMask or group.groupId
                                    }
                                },
                                label = {
                                    Text(
                                        text = group.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowGroups.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StylePrefsOverlay(
    isLeftHanded: Boolean,
    amoledPureBlack: Boolean,
    wideDockAlignment: WideDockAlignment,
    wideGridColumns: Int,
    onToggleLeftHanded: (Boolean) -> Unit,
    onToggleAmoledBlack: (Boolean) -> Unit,
    onSelectWideDockAlignment: (WideDockAlignment) -> Unit,
    onSelectWideGridColumns: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "單手與外觀偏好",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "關閉", modifier = Modifier.size(18.dp))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = isLeftHanded,
                    onClick = { onToggleLeftHanded(!isLeftHanded) },
                    label = { Text("左手鏡像模式", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = amoledPureBlack,
                    onClick = { onToggleAmoledBlack(!amoledPureBlack) },
                    label = { Text("AMOLED 純黑", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            // Wide-screen dock alignment: Left / Center (FAB on right) / Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "寬螢幕底欄停靠",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "置中時 + 鈕在右",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    WideDockAlignment.LEFT to "靠左",
                    WideDockAlignment.CENTER to "置中",
                    WideDockAlignment.RIGHT to "靠右",
                ).forEach { (alignment, label) ->
                    FilterChip(
                        selected = wideDockAlignment == alignment,
                        onClick = { onSelectWideDockAlignment(alignment) },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Wide-screen bookshelf grid column count: 2..5 (default 3)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "寬螢幕書架欄數",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "預設 3 欄，最高 5 欄",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (MIN_WIDE_GRID_COLUMNS..MAX_WIDE_GRID_COLUMNS).forEach { cols ->
                    FilterChip(
                        selected = wideGridColumns == cols,
                        onClick = { onSelectWideGridColumns(cols) },
                        label = { Text("${cols} 欄", maxLines = 1) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FanOutMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    emphasized: Boolean = false,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (emphasized) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (emphasized) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            )
        }
    }
}

@Composable
private fun BatchActionOverlay(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onBatchRefresh: () -> Unit,
    onBatchMoveGroup: () -> Unit,
    onBatchMarkRead: () -> Unit,
    onBatchDelete: () -> Unit,
    onExitSelectionMode: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "已選取 $selectedCount 本書",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onSelectAll, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = "全選", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onInvertSelection, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.FlipToBack, contentDescription = "反選", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onExitSelectionMode, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "退出多選", modifier = Modifier.size(20.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BatchActionChip(
                    icon = Icons.Rounded.FolderOpen,
                    label = "分組",
                    onClick = onBatchMoveGroup,
                    modifier = Modifier.weight(1f),
                )
                BatchActionChip(
                    icon = Icons.Rounded.DoneAll,
                    label = "已讀",
                    onClick = onBatchMarkRead,
                    modifier = Modifier.weight(1f),
                )
                BatchActionChip(
                    icon = Icons.Rounded.Refresh,
                    label = "更新",
                    onClick = onBatchRefresh,
                    modifier = Modifier.weight(1f),
                )
                BatchActionChip(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "刪除",
                    onClick = onBatchDelete,
                    isDestructive = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BatchActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
) {
    val bg = if (isDestructive) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val fg = if (isDestructive) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        contentColor = fg,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
