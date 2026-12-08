package io.legado.app.ui.main.bookshelf.style3

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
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

/**
 * Thin read-only UDF ViewModel for the Thumb-First Compose Bookshelf.
 *
 * Strictly obeys the Read-Only Backend Boundary:
 * - Reads existing Room flows (`BookDao`, `BookGroupDao`) without modifying DB schema.
 * - Uses `SharingStarted.WhileSubscribed(5_000)` to enforce Zero Background Tax.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BookshelfComposeViewModel(application: Application) : AndroidViewModel(application) {

    private data class UiControlState(
        val selectedGroupId: Long = BookGroup.IdAll,
        val searchQuery: String = "",
        val activeOverlay: BookshelfOverlay = BookshelfOverlay.None,
        val isSelectionMode: Boolean = false,
        val selectedBookUrls: Set<String> = emptySet(),
        val refreshPendingCount: Int = 0,
        val isLeftHanded: Boolean = false,
    )

    private val controlState = MutableStateFlow(UiControlState())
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

        val filteredBooks = if (control.searchQuery.isBlank()) {
            books
        } else {
            val query = control.searchQuery.trim()
            books.filter { book ->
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
            searchQuery = control.searchQuery,
            activeOverlay = control.activeOverlay,
            isSelectionMode = control.isSelectionMode,
            selectedBookUrls = control.selectedBookUrls.toImmutableSet(),
            isRefreshing = control.refreshPendingCount > 0,
            refreshPendingCount = control.refreshPendingCount,
            isLeftHanded = control.isLeftHanded,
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

    fun selectGroup(groupId: Long) {
        selectedGroupIdFlow.value = groupId
        controlState.update {
            it.copy(
                selectedGroupId = groupId,
                activeOverlay = BookshelfOverlay.None,
            )
        }
    }

    fun updateSearchQuery(query: String) {
        controlState.update { it.copy(searchQuery = query) }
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
