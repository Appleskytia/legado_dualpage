package io.legado.app.ui.main.bookshelf.style3

import androidx.compose.runtime.Immutable
import io.legado.app.constant.BookType
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

const val DEFAULT_ACTIVE_WINDOW_MILLIS: Long = 14L * 24L * 60L * 60L * 1000L

enum class MainTabDestination {
    BOOKSHELF,
    EXPLORE,
    RSS,
    SETTINGS,
}

enum class QuickFilter {
    ALL,
    UNREAD,
    LOCAL,
    UPDATE_ERROR,
}

sealed interface BookshelfOverlay {
    data object None : BookshelfOverlay
    data object GroupSheet : BookshelfOverlay
    data object SearchSheet : BookshelfOverlay
    data object FabMenu : BookshelfOverlay
    data object BatchActionSheet : BookshelfOverlay
    data object BatchGroupPicker : BookshelfOverlay
    data object StylePrefsSheet : BookshelfOverlay
}

@Immutable
data class BookShelfCardUi(
    val bookUrl: String,
    val name: String,
    val author: String,
    val coverUrl: String?,
    val origin: String,
    val durChapterTitle: String?,
    val latestChapterTitle: String?,
    val unreadCount: Int,
    val readProgress: Float,
    val isLocal: Boolean,
    val isUpdateError: Boolean,
    val isActiveTier: Boolean,
    val durChapterTime: Long,
    val lastCheckTime: Long,
    val groupMask: Long,
) {
    val subtitleLine: String
        get() {
            val chapter = if (unreadCount > 0 && !latestChapterTitle.isNullOrBlank()) {
                latestChapterTitle
            } else {
                durChapterTitle?.takeIf { it.isNotBlank() } ?: latestChapterTitle
            }
            return when {
                author.isNotBlank() && !chapter.isNullOrBlank() -> "$author · $chapter"
                author.isNotBlank() -> author
                !chapter.isNullOrBlank() -> chapter
                else -> ""
            }
        }
}

@Immutable
data class BookGroupChipUi(
    val groupId: Long,
    val name: String,
    val isSelected: Boolean,
)

@Immutable
data class BookshelfUiState(
    val activeBooks: ImmutableList<BookShelfCardUi> = persistentListOf(),
    val dormantBooks: ImmutableList<BookShelfCardUi> = persistentListOf(),
    val continueReadingBook: BookShelfCardUi? = null,
    val groups: ImmutableList<BookGroupChipUi> = persistentListOf(),
    val selectedGroupId: Long = BookGroup.IdAll,
    val selectedGroupName: String = "",
    val activeQuickFilter: QuickFilter = QuickFilter.ALL,
    val searchQuery: String = "",
    val recentSearchHistory: ImmutableList<String> = persistentListOf(),
    val activeOverlay: BookshelfOverlay = BookshelfOverlay.None,
    val isSelectionMode: Boolean = false,
    val selectedBookUrls: ImmutableSet<String> = persistentSetOf(),
    val isRefreshing: Boolean = false,
    val refreshPendingCount: Int = 0,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
    val isLoading: Boolean = true,
) {
    val totalVisibleCount: Int
        get() = activeBooks.size + dormantBooks.size

    val hasActiveOverlay: Boolean
        get() = activeOverlay !is BookshelfOverlay.None

    val hasActiveFilterOrGroup: Boolean
        get() = selectedGroupId != BookGroup.IdAll ||
            activeQuickFilter != QuickFilter.ALL ||
            searchQuery.isNotBlank()
}

/**
 * Pure tiering function partitioning books into:
 * 1. Active serial/reading tier (unread updates OR recently opened within [activeWindowMillis]),
 *    with books having unread chapters floating naturally to the top.
 * 2. Dormant library tier (caught up / inactive / completed).
 */
fun partitionBooksIntoTiers(
    books: List<Book>,
    nowMillis: Long,
    activeWindowMillis: Long = DEFAULT_ACTIVE_WINDOW_MILLIS,
): Pair<List<BookShelfCardUi>, List<BookShelfCardUi>> {
    val active = ArrayList<BookShelfCardUi>()
    val dormant = ArrayList<BookShelfCardUi>()
    val recentThreshold = nowMillis - activeWindowMillis

    for (book in books) {
        val unread = book.getUnreadChapterNum().coerceAtLeast(0)
        val total = book.totalChapterNum.coerceAtLeast(1)
        val progress = ((book.durChapterIndex + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val isActive = unread > 0 || book.durChapterTime >= recentThreshold

        val card = BookShelfCardUi(
            bookUrl = book.bookUrl,
            name = book.name,
            author = book.author,
            coverUrl = book.getDisplayCover(),
            origin = book.origin,
            durChapterTitle = book.durChapterTitle,
            latestChapterTitle = book.latestChapterTitle,
            unreadCount = unread,
            readProgress = progress,
            isLocal = book.isLocal,
            isUpdateError = book.isType(BookType.updateError),
            isActiveTier = isActive,
            durChapterTime = book.durChapterTime,
            lastCheckTime = book.lastCheckTime,
            groupMask = book.group,
        )
        if (isActive) {
            active.add(card)
        } else {
            dormant.add(card)
        }
    }

    // Active tier: books with unread updates float above caught-up recent books,
    // ordered by most recent update/read activity.
    active.sortWith(
        compareByDescending<BookShelfCardUi> { it.unreadCount > 0 }
            .thenByDescending { maxOf(it.durChapterTime, it.lastCheckTime) },
    )
    // Dormant tier: most recently touched first for predictable browsing.
    dormant.sortByDescending { it.durChapterTime }

    return active to dormant
}

/**
 * Selects the single most recently read book for the floating Mini-Player Hero Card.
 */
fun selectContinueReadingBook(
    activeBooks: List<BookShelfCardUi>,
    dormantBooks: List<BookShelfCardUi>,
): BookShelfCardUi? {
    val all = sequenceOf(activeBooks, dormantBooks).flatten()
    return all
        .filter { it.durChapterTime > 0L }
        .maxByOrNull { it.durChapterTime }
        ?: activeBooks.firstOrNull()
        ?: dormantBooks.firstOrNull()
}

/**
 * Onion-layer back navigation priority per `legado-thumb-first-spec`:
 * FAB menu -> Search overlay -> Group overlay -> Batch overlay / Selection mode ->
 * Clear search -> Reset non-default group -> Return false (hand off to MainActivity).
 */
fun computeNextStateOnBack(state: BookshelfUiState): Pair<BookshelfUiState, Boolean> {
    return when {
        state.activeOverlay is BookshelfOverlay.BatchGroupPicker ->
            state.copy(activeOverlay = BookshelfOverlay.BatchActionSheet) to true

        state.activeOverlay is BookshelfOverlay.StylePrefsSheet ->
            state.copy(activeOverlay = BookshelfOverlay.None) to true

        state.activeOverlay is BookshelfOverlay.FabMenu ->
            state.copy(activeOverlay = BookshelfOverlay.None) to true

        state.activeOverlay is BookshelfOverlay.SearchSheet ->
            state.copy(activeOverlay = BookshelfOverlay.None) to true

        state.activeOverlay is BookshelfOverlay.GroupSheet ->
            state.copy(activeOverlay = BookshelfOverlay.None) to true

        state.activeOverlay is BookshelfOverlay.BatchActionSheet ->
            state.copy(activeOverlay = BookshelfOverlay.None) to true

        state.isSelectionMode ->
            state.copy(isSelectionMode = false, selectedBookUrls = persistentSetOf()) to true

        state.searchQuery.isNotBlank() ->
            state.copy(searchQuery = "") to true

        state.activeQuickFilter != QuickFilter.ALL ->
            state.copy(activeQuickFilter = QuickFilter.ALL) to true

        state.selectedGroupId != BookGroup.IdAll ->
            state.copy(selectedGroupId = BookGroup.IdAll) to true

        else -> state to false
    }
}
