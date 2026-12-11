package io.legado.app.ui.main.bookshelf.style3

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.legado.app.constant.BookType
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isType
import io.legado.app.data.entities.saveReadRecordSnapshot
import io.legado.app.model.SourceCallBack
import io.legado.app.model.localBook.LocalBook
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val PREF_THUMB_FIRST_LEFT_HANDED = "thumbFirstLeftHanded"
private const val PREF_THUMB_FIRST_AMOLED_BLACK = "thumbFirstAmoledBlack"
private const val PREF_THUMB_FIRST_WIDE_DOCK_ALIGNMENT = "thumbFirstWideDockAlignment"
private const val PREF_THUMB_FIRST_WIDE_GRID_COLUMNS = "thumbFirstWideGridColumns"

/**
 * Thin UDF ViewModel for the Thumb-First Compose Bookshelf.
 *
 * Strictly obeys the Read-Only Backend Boundary:
 * - Reads existing Room flows (`BookDao`, `BookGroupDao`) without modifying DB schema.
 * - Uses `SharingStarted.WhileSubscribed(5_000)` to enforce Zero Background Tax.
 * - Batch actions delegate directly to Legado's existing BookDao / LocalBook / SourceCallBack APIs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BookshelfComposeViewModel(application: Application) : AndroidViewModel(application) {

    private data class UiControlState(
        val selectedGroupId: Long = BookGroup.IdAll,
        val activeQuickFilter: QuickFilter = QuickFilter.ALL,
        val searchQuery: String = "",
        val recentSearchHistory: List<String> = emptyList(),
        val activeOverlay: BookshelfOverlay = BookshelfOverlay.None,
        val isSelectionMode: Boolean = false,
        val selectedBookUrls: Set<String> = emptySet(),
        val refreshPendingCount: Int = 0,
        val isLeftHanded: Boolean = false,
        val amoledPureBlack: Boolean = false,
        val wideDockAlignment: WideDockAlignment = WideDockAlignment.RIGHT,
        val wideGridColumns: Int = DEFAULT_WIDE_GRID_COLUMNS,
    )

    private val controlState = MutableStateFlow(
        UiControlState(
            isLeftHanded = application.getPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, false),
            amoledPureBlack = application.getPrefBoolean(PREF_THUMB_FIRST_AMOLED_BLACK, false),
            wideDockAlignment = WideDockAlignment.fromPrefValue(
                application.getPrefInt(
                    PREF_THUMB_FIRST_WIDE_DOCK_ALIGNMENT,
                    WideDockAlignment.RIGHT.prefValue,
                ),
            ),
            wideGridColumns = application.getPrefInt(
                PREF_THUMB_FIRST_WIDE_GRID_COLUMNS,
                DEFAULT_WIDE_GRID_COLUMNS,
            ).coerceIn(MIN_WIDE_GRID_COLUMNS, MAX_WIDE_GRID_COLUMNS),
        ),
    )
    private val selectedGroupIdFlow = MutableStateFlow(BookGroup.IdAll)

    private val booksByGroupFlow = selectedGroupIdFlow.flatMapLatest { groupId ->
        appDb.bookDao.flowByGroup(groupId)
    }.flowOn(Dispatchers.IO)

    private val allGroupsFlow = appDb.bookGroupDao.flowAll().flowOn(Dispatchers.IO)

    @Volatile
    private var latestBooksSnapshot: List<Book> = emptyList()

    val uiState: StateFlow<BookshelfUiState> = combine(
        booksByGroupFlow,
        allGroupsFlow,
        controlState,
    ) { books, groups, control ->
        latestBooksSnapshot = books

        val afterQuickFilter = when (control.activeQuickFilter) {
            QuickFilter.ALL -> books
            QuickFilter.UNREAD -> books.filter { it.getUnreadChapterNum() > 0 }
            QuickFilter.LOCAL -> books.filter { it.isLocal }
            QuickFilter.UPDATE_ERROR -> books.filter { it.isType(BookType.updateError) }
        }

        val filteredBooks = if (control.searchQuery.isBlank()) {
            afterQuickFilter
        } else {
            val query = control.searchQuery.trim()
            afterQuickFilter.filter { book ->
                book.name.contains(query, ignoreCase = true) ||
                    book.author.contains(query, ignoreCase = true)
            }
        }

        val (active, dormant) = partitionBooksIntoTiers(
            books = filteredBooks,
            nowMillis = System.currentTimeMillis(),
        )

        val continueBook = selectContinueReadingBook(active, dormant)
        val visibleGroups = groups
            .filter { it.show || it.groupId == BookGroup.IdAll }
            .map { group ->
                BookGroupChipUi(
                    groupId = group.groupId,
                    name = group.groupName,
                    isSelected = group.groupId == control.selectedGroupId,
                )
            }
        val selectedGroupName = visibleGroups
            .firstOrNull { it.groupId == control.selectedGroupId }
            ?.name
            .orEmpty()

        BookshelfUiState(
            activeBooks = active.toImmutableList(),
            dormantBooks = dormant.toImmutableList(),
            continueReadingBook = continueBook,
            groups = visibleGroups.toImmutableList(),
            selectedGroupId = control.selectedGroupId,
            selectedGroupName = selectedGroupName,
            activeQuickFilter = control.activeQuickFilter,
            searchQuery = control.searchQuery,
            recentSearchHistory = control.recentSearchHistory.toImmutableList(),
            activeOverlay = control.activeOverlay,
            isSelectionMode = control.isSelectionMode,
            selectedBookUrls = control.selectedBookUrls.toImmutableSet(),
            isRefreshing = control.refreshPendingCount > 0,
            refreshPendingCount = control.refreshPendingCount,
            isLeftHanded = control.isLeftHanded,
            amoledPureBlack = control.amoledPureBlack,
            wideDockAlignment = control.wideDockAlignment,
            wideGridColumns = control.wideGridColumns,
            isLoading = false,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BookshelfUiState(isLoading = true),
    )

    fun currentBooksSnapshot(): List<Book> = latestBooksSnapshot

    fun findBookByUrl(bookUrl: String): Book? =
        latestBooksSnapshot.firstOrNull { it.bookUrl == bookUrl }

    fun selectedBooksSnapshot(): List<Book> {
        val selected = controlState.value.selectedBookUrls
        if (selected.isEmpty()) return emptyList()
        return latestBooksSnapshot.filter { it.bookUrl in selected }
    }

    fun selectGroup(groupId: Long) {
        selectedGroupIdFlow.value = groupId
        controlState.update {
            it.copy(
                selectedGroupId = groupId,
                activeOverlay = BookshelfOverlay.None,
            )
        }
    }

    fun selectQuickFilter(filter: QuickFilter) {
        controlState.update { state ->
            val next = if (state.activeQuickFilter == filter) QuickFilter.ALL else filter
            state.copy(activeQuickFilter = next)
        }
    }

    fun updateSearchQuery(query: String) {
        controlState.update { it.copy(searchQuery = query) }
    }

    fun recordSearchHistory(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        controlState.update { state ->
            val updated = (state.recentSearchHistory.filterNot { it == trimmed } + trimmed).takeLast(12)
            state.copy(recentSearchHistory = updated)
        }
    }

    fun clearSearchHistory() {
        controlState.update { it.copy(recentSearchHistory = emptyList()) }
    }

    fun showOverlay(overlay: BookshelfOverlay) {
        controlState.update {
            val next = if (it.activeOverlay == overlay) BookshelfOverlay.None else overlay
            it.copy(activeOverlay = next)
        }
    }

    fun dismissOverlay() {
        controlState.update { it.copy(activeOverlay = BookshelfOverlay.None) }
    }

    fun setLeftHanded(enabled: Boolean) {
        getApplication<Application>().putPrefBoolean(PREF_THUMB_FIRST_LEFT_HANDED, enabled)
        controlState.update { it.copy(isLeftHanded = enabled) }
    }

    fun setAmoledPureBlack(enabled: Boolean) {
        getApplication<Application>().putPrefBoolean(PREF_THUMB_FIRST_AMOLED_BLACK, enabled)
        controlState.update { it.copy(amoledPureBlack = enabled) }
    }

    fun setWideDockAlignment(alignment: WideDockAlignment) {
        getApplication<Application>().putPrefInt(PREF_THUMB_FIRST_WIDE_DOCK_ALIGNMENT, alignment.prefValue)
        controlState.update { it.copy(wideDockAlignment = alignment) }
    }

    fun setWideGridColumns(columns: Int) {
        val clamped = columns.coerceIn(MIN_WIDE_GRID_COLUMNS, MAX_WIDE_GRID_COLUMNS)
        getApplication<Application>().putPrefInt(PREF_THUMB_FIRST_WIDE_GRID_COLUMNS, clamped)
        controlState.update { it.copy(wideGridColumns = clamped) }
    }

    fun toggleBookSelection(bookUrl: String) {
        controlState.update { state ->
            val updated = state.selectedBookUrls.toMutableSet()
            if (!updated.add(bookUrl)) {
                updated.remove(bookUrl)
            }
            val stillSelecting = updated.isNotEmpty()
            state.copy(
                isSelectionMode = stillSelecting,
                selectedBookUrls = updated,
                activeOverlay = if (stillSelecting) state.activeOverlay else BookshelfOverlay.None,
            )
        }
    }

    fun selectAllVisible() {
        val current = uiState.value
        val allUrls = buildSet {
            current.activeBooks.forEach { add(it.bookUrl) }
            current.dormantBooks.forEach { add(it.bookUrl) }
        }
        controlState.update {
            it.copy(
                isSelectionMode = allUrls.isNotEmpty(),
                selectedBookUrls = allUrls,
            )
        }
    }

    fun invertVisibleSelection() {
        val current = uiState.value
        val visibleUrls = buildSet {
            current.activeBooks.forEach { add(it.bookUrl) }
            current.dormantBooks.forEach { add(it.bookUrl) }
        }
        controlState.update { state ->
            val inverted = visibleUrls - state.selectedBookUrls
            state.copy(
                isSelectionMode = inverted.isNotEmpty(),
                selectedBookUrls = inverted,
                activeOverlay = if (inverted.isNotEmpty()) state.activeOverlay else BookshelfOverlay.None,
            )
        }
    }

    fun enterSelectionMode(initialBookUrl: String? = null) {
        controlState.update { state ->
            val updated = if (initialBookUrl != null) setOf(initialBookUrl) else emptySet()
            state.copy(
                isSelectionMode = true,
                selectedBookUrls = updated,
                activeOverlay = BookshelfOverlay.None,
            )
        }
    }

    fun exitSelectionMode() {
        controlState.update {
            it.copy(
                isSelectionMode = false,
                selectedBookUrls = persistentSetOf(),
                activeOverlay = BookshelfOverlay.None,
            )
        }
    }

    fun moveSelectedBooksToGroup(groupMask: Long) {
        val selected = selectedBooksSnapshot()
        if (selected.isEmpty()) return
        exitSelectionMode()
        viewModelScope.launch(Dispatchers.IO) {
            val updated = selected.map { it.copy(group = groupMask) }.toTypedArray()
            appDb.bookDao.updatePreservingCustomCoverUrl(*updated)
        }
    }

    fun markSelectedBooksRead() {
        val selected = selectedBooksSnapshot()
        if (selected.isEmpty()) return
        exitSelectionMode()
        viewModelScope.launch(Dispatchers.IO) {
            val updated = selected.map { book ->
                val lastIndex = (book.totalChapterNum - 1).coerceAtLeast(book.durChapterIndex)
                book.copy(
                    durChapterIndex = lastIndex,
                    durChapterTitle = book.latestChapterTitle?.takeIf { it.isNotBlank() }
                        ?: book.durChapterTitle,
                    lastCheckCount = 0,
                )
            }.toTypedArray()
            appDb.bookDao.updatePreservingCustomCoverUrl(*updated)
        }
    }

    fun deleteSelectedBooks(deleteOriginal: Boolean) {
        val selected = selectedBooksSnapshot()
        if (selected.isEmpty()) return
        exitSelectionMode()
        viewModelScope.launch(Dispatchers.IO) {
            selected.forEach { it.saveReadRecordSnapshot() }
            appDb.bookDao.delete(*selected.toTypedArray())
            selected.forEach { book ->
                if (book.isLocal) {
                    LocalBook.deleteBook(book, deleteOriginal)
                } else {
                    val source = appDb.bookSourceDao.getBookSource(book.origin)
                    SourceCallBack.callBackBook(SourceCallBack.DEL_BOOK_SHELF, source, book)
                }
            }
        }
    }

    fun updateRefreshPendingCount(pendingCount: Int) {
        controlState.update { it.copy(refreshPendingCount = pendingCount.coerceAtLeast(0)) }
    }

    fun consumeBack(): Boolean {
        val current = uiState.value
        val (nextState, consumed) = computeNextStateOnBack(current)
        if (consumed) {
            if (nextState.selectedGroupId != current.selectedGroupId) {
                selectedGroupIdFlow.value = nextState.selectedGroupId
            }
            controlState.update {
                it.copy(
                    selectedGroupId = nextState.selectedGroupId,
                    activeQuickFilter = nextState.activeQuickFilter,
                    searchQuery = nextState.searchQuery,
                    activeOverlay = nextState.activeOverlay,
                    isSelectionMode = nextState.isSelectionMode,
                    selectedBookUrls = nextState.selectedBookUrls,
                )
            }
        }
        return consumed
    }
}
