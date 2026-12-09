package io.legado.app.ui.main.bookshelf.style3

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookshelfUiStateTest {

    @Test
    fun partitionBooksIntoTiers_separatesActiveUpdatesFromDormantLibrary() {
        val now = 1_750_000_000_000L
        val oneDay = 24L * 60L * 60L * 1000L

        val unreadSerial = Book(
            bookUrl = "url_unread",
            name = "更新中",
            author = "作者A",
            totalChapterNum = 100,
            durChapterIndex = 95,
            durChapterTime = now - 30 * oneDay,
            lastCheckTime = now - 1000L,
        )
        val recentCaughtUp = Book(
            bookUrl = "url_recent",
            name = "最近讀過",
            author = "作者B",
            totalChapterNum = 50,
            durChapterIndex = 49,
            durChapterTime = now - 2 * oneDay,
            lastCheckTime = now - 2 * oneDay,
        )
        val dormantCompleted = Book(
            bookUrl = "url_dormant",
            name = "已完結沉澱",
            author = "作者C",
            totalChapterNum = 200,
            durChapterIndex = 199,
            durChapterTime = now - 60 * oneDay,
            lastCheckTime = now - 60 * oneDay,
        )

        val (active, dormant) = partitionBooksIntoTiers(
            books = listOf(dormantCompleted, recentCaughtUp, unreadSerial),
            nowMillis = now,
        )

        assertEquals(listOf("url_unread", "url_recent"), active.map { it.bookUrl })
        assertEquals(listOf("url_dormant"), dormant.map { it.bookUrl })
        assertTrue(active.first().unreadCount > 0)
        assertFalse(dormant.first().isActiveTier)
    }

    @Test
    fun selectContinueReadingBook_picksMostRecentlyReadAcrossTiers() {
        val now = 1_750_000_000_000L
        val oneDay = 24L * 60L * 60L * 1000L

        val unreadOld = Book(
            bookUrl = "url_unread",
            name = "更新中但很久沒點",
            totalChapterNum = 100,
            durChapterIndex = 90,
            durChapterTime = now - 20 * oneDay,
        )
        val justRead = Book(
            bookUrl = "url_just_read",
            name = "剛讀過這本",
            totalChapterNum = 100,
            durChapterIndex = 99,
            durChapterTime = now - 5_000L,
        )

        val (active, dormant) = partitionBooksIntoTiers(listOf(unreadOld, justRead), now)
        val hero = selectContinueReadingBook(active, dormant)

        assertEquals("url_just_read", hero?.bookUrl)
    }

    @Test
    fun computeNextStateOnBack_followsOnionLayerPriority() {
        var state = BookshelfUiState(
            selectedGroupId = 4L,
            activeQuickFilter = QuickFilter.UNREAD,
            searchQuery = "詭秘",
            isSelectionMode = true,
            selectedBookUrls = persistentSetOf("url_1"),
            activeOverlay = BookshelfOverlay.FabMenu,
        )

        // 1. Dismiss FAB menu
        var step = computeNextStateOnBack(state)
        assertTrue(step.second)
        assertEquals(BookshelfOverlay.None, step.first.activeOverlay)
        state = step.first

        // 2. Exit selection mode
        step = computeNextStateOnBack(state)
        assertTrue(step.second)
        assertFalse(step.first.isSelectionMode)
        assertTrue(step.first.selectedBookUrls.isEmpty())
        state = step.first

        // 3. Clear search query
        step = computeNextStateOnBack(state)
        assertTrue(step.second)
        assertEquals("", step.first.searchQuery)
        state = step.first

        // 4. Reset quick filter back to ALL
        step = computeNextStateOnBack(state)
        assertTrue(step.second)
        assertEquals(QuickFilter.ALL, step.first.activeQuickFilter)
        state = step.first

        // 5. Reset non-default group back to IdAll
        step = computeNextStateOnBack(state)
        assertTrue(step.second)
        assertEquals(BookGroup.IdAll, step.first.selectedGroupId)
        state = step.first

        // 6. Nothing left to peel -> hand off to MainActivity (false)
        step = computeNextStateOnBack(state)
        assertFalse(step.second)
    }

    @Test
    fun computeNextStateOnBack_peelsBatchGroupPickerToBatchActionSheet() {
        val state = BookshelfUiState(
            isSelectionMode = true,
            selectedBookUrls = persistentSetOf("url_1"),
            activeOverlay = BookshelfOverlay.BatchGroupPicker,
        )
        val (next, consumed) = computeNextStateOnBack(state)
        assertTrue(consumed)
        assertEquals(BookshelfOverlay.BatchActionSheet, next.activeOverlay)
        assertTrue(next.isSelectionMode)

        val prefsState = BookshelfUiState(activeOverlay = BookshelfOverlay.StylePrefsSheet)
        val (afterPrefs, prefsConsumed) = computeNextStateOnBack(prefsState)
        assertTrue(prefsConsumed)
        assertEquals(BookshelfOverlay.None, afterPrefs.activeOverlay)
    }
}
