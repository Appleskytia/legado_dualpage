package io.legado.app.ui.main.bookshelf.style3

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.ui.book.group.GroupManageDialog
import io.legado.app.ui.book.import.local.ImportBookActivity
import io.legado.app.ui.book.info.BookInfoActivity
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.ui.main.MainActivity
import io.legado.app.ui.main.bookshelf.BaseBookshelfFragment
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook

/**
 * Lightweight Compose host fragment for the Thumb-First Expressive Bookshelf (bookGroupStyle == 2).
 *
 * Strictly adheres to the Read-Only Backend Boundary by reusing MainViewModel,
 * BookshelfViewModel, BookDao, BookGroupDao, and existing reader/info/group/import activities.
 */
class BookshelfFragment3() : BaseBookshelfFragment(0) {

    constructor(position: Int) : this() {
        arguments = Bundle().apply {
            putInt("position", position)
        }
    }

    private val composeViewModel by viewModels<BookshelfComposeViewModel>()
    private val scrollToTopTrigger = mutableIntStateOf(0)

    override val groupId: Long
        get() = composeViewModel.uiState.value.selectedGroupId

    override val books: List<Book>
        get() = composeViewModel.currentBooksSnapshot()

    override var onlyUpdateRead: Boolean = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val uiState by composeViewModel.uiState.collectAsStateWithLifecycle()
                LegadoExpressiveTheme(amoledPureBlack = uiState.amoledPureBlack) {
                    BookshelfScreen(
                        uiState = uiState,
                        scrollToTopTrigger = scrollToTopTrigger.intValue,
                        onOpenBook = { bookUrl ->
                            composeViewModel.findBookByUrl(bookUrl)?.let { book ->
                                startActivityForBook(book)
                            }
                        },
                        onOpenDetails = { bookUrl ->
                            composeViewModel.findBookByUrl(bookUrl)?.let { book ->
                                startActivity<BookInfoActivity> {
                                    putExtra("name", book.name)
                                    putExtra("author", book.author)
                                }
                            }
                        },
                        onToggleSelectBook = composeViewModel::toggleBookSelection,
                        onLongPressBook = { bookUrl ->
                            composeViewModel.enterSelectionMode(bookUrl)
                        },
                        onFabClick = {
                            when {
                                uiState.isSelectionMode ->
                                    composeViewModel.showOverlay(BookshelfOverlay.BatchActionSheet)
                                uiState.activeOverlay is BookshelfOverlay.FabMenu ->
                                    composeViewModel.dismissOverlay()
                                else ->
                                    activityViewModel.upToc(books, onlyUpdateRead)
                            }
                        },
                        onFabLongClick = {
                            if (uiState.isSelectionMode) {
                                composeViewModel.showOverlay(BookshelfOverlay.BatchActionSheet)
                            } else {
                                composeViewModel.showOverlay(BookshelfOverlay.FabMenu)
                            }
                        },
                        onSwitchTab = { destination ->
                            composeViewModel.dismissOverlay()
                            (activity as? MainActivity)?.switchToMainTab(destination)
                        },
                        onReselectBookshelfTab = {
                            composeViewModel.showOverlay(BookshelfOverlay.GroupSheet)
                        },
                        onDismissOverlay = composeViewModel::dismissOverlay,
                        onOpenSearchSheet = {
                            composeViewModel.showOverlay(BookshelfOverlay.SearchSheet)
                        },
                        onSelectGroup = composeViewModel::selectGroup,
                        onSelectQuickFilter = composeViewModel::selectQuickFilter,
                        onOpenGroupManage = {
                            showDialogFragment<GroupManageDialog>()
                        },
                        onUpdateSearchQuery = composeViewModel::updateSearchQuery,
                        onSubmitSearchHistory = composeViewModel::recordSearchHistory,
                        onClearSearchHistory = composeViewModel::clearSearchHistory,
                        onOpenGlobalSearch = { query ->
                            SearchActivity.start(requireContext(), query)
                        },
                        onOpenLocalImport = {
                            startActivity<ImportBookActivity>()
                        },
                        onEnterSelectionMode = {
                            composeViewModel.enterSelectionMode()
                        },
                        onOpenBookshelfConfig = {
                            configBookshelf()
                        },
                        onOpenStylePrefs = {
                            composeViewModel.showOverlay(BookshelfOverlay.StylePrefsSheet)
                        },
                        onToggleLeftHanded = composeViewModel::setLeftHanded,
                        onToggleAmoledBlack = composeViewModel::setAmoledPureBlack,
                        onSelectAll = composeViewModel::selectAllVisible,
                        onInvertSelection = composeViewModel::invertVisibleSelection,
                        onBatchRefresh = {
                            val selected = composeViewModel.selectedBooksSnapshot()
                            if (selected.isNotEmpty()) {
                                activityViewModel.upToc(selected, false)
                                composeViewModel.exitSelectionMode()
                            }
                        },
                        onBatchMoveGroup = {
                            composeViewModel.showOverlay(BookshelfOverlay.BatchGroupPicker)
                        },
                        onApplyBatchGroupMask = composeViewModel::moveSelectedBooksToGroup,
                        onBatchMarkRead = composeViewModel::markSelectedBooksRead,
                        onConfirmBatchDelete = composeViewModel::deleteSelectedBooks,
                        onExitSelectionMode = composeViewModel::exitSelectionMode,
                    )
                }
            }
        }
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        activityViewModel.onUpBooksLiveData.observe(viewLifecycleOwner) { pending ->
            composeViewModel.updateRefreshPendingCount(pending)
        }
    }

    override fun upGroup(data: List<BookGroup>) = Unit

    override fun upSort() = Unit

    override fun gotoTop() {
        scrollToTopTrigger.intValue += 1
    }

    fun handleBack(): Boolean = composeViewModel.consumeBack()
}
