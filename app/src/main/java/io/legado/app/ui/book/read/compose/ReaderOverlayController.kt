package io.legado.app.ui.book.read.compose

import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.LifecycleCoroutineScope
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.model.ReadBook
import io.legado.app.utils.postEvent
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lightweight lazy controller bridging `ReadBookActivity` with the decoupled Compose
 * Reader overlays (non-modal typography live-preview + virtualized inverted TOC).
 *
 * Zero Background Tax: does not compose or query chapters until the user actually
 * opens an overlay.
 */
class ReaderOverlayController(
    private val composeView: ComposeView,
    private val lifecycleScope: LifecycleCoroutineScope,
    private val onHideReadMenuHud: () -> Unit,
    private val onOpenLegacyStyleDialog: () -> Unit,
    private val onOpenLegacyToc: () -> Unit,
    private val onJumpToChapter: (Int) -> Unit,
) {
    private var isInitialized = false
    private var tocLoadJob: Job? = null

    private var activeOverlay by mutableStateOf<ReaderOverlay>(ReaderOverlay.None)
    private var typographyState by mutableStateOf(ReaderTypographyUiState())
    private var tocChapters by mutableStateOf<ImmutableList<ReaderTocItemUi>>(persistentListOf())
    private var currentChapterIndex by mutableIntStateOf(0)

    val isOverlayOpen: Boolean
        get() = activeOverlay !is ReaderOverlay.None

    fun openTypography() {
        ensureInitialized()
        onHideReadMenuHud()
        typographyState = captureTypographyState()
        activeOverlay = ReaderOverlay.Typography
        composeView.visibility = View.VISIBLE
    }

    fun openToc() {
        ensureInitialized()
        onHideReadMenuHud()
        val book = ReadBook.book ?: return
        val curIndex = ReadBook.durChapterIndex
        currentChapterIndex = curIndex
        activeOverlay = ReaderOverlay.Toc
        composeView.visibility = View.VISIBLE

        tocLoadJob?.cancel()
        tocLoadJob = lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                appDb.bookChapterDao.getChapterList(book.bookUrl).map { chapter ->
                    ReaderTocItemUi(
                        index = chapter.index,
                        title = chapter.title,
                        isCurrent = chapter.index == curIndex,
                        isVolume = chapter.isVolume,
                    )
                }.toImmutableList()
            }
            tocChapters = loaded
        }
    }

    fun dismiss() {
        tocLoadJob?.cancel()
        activeOverlay = ReaderOverlay.None
        composeView.visibility = View.GONE
    }

    fun handleBack(isHudVisible: Boolean, hideHud: () -> Unit): Boolean {
        return when (computeNextReaderStateOnBack(activeOverlay, isHudVisible)) {
            ReaderBackAction.DISMISS_TYPOGRAPHY,
            ReaderBackAction.DISMISS_TOC -> {
                dismiss()
                true
            }
            ReaderBackAction.HIDE_HUD -> {
                hideHud()
                true
            }
            ReaderBackAction.PASS_THROUGH -> false
        }
    }

    private fun ensureInitialized() {
        if (isInitialized) return
        isInitialized = true
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            ReaderOverlayHost(
                activeOverlay = activeOverlay,
                isDarkTheme = AppConfig.isNightTheme,
                typographyState = typographyState,
                tocChapters = tocChapters,
                currentChapterIndex = currentChapterIndex,
                onTextSizeChange = { size ->
                    ReadBookConfig.textSize = size
                    applyConfigUpdate(arrayListOf(8, 5))
                },
                onLetterSpacingChange = { spacing ->
                    ReadBookConfig.letterSpacing = spacing
                    applyConfigUpdate(arrayListOf(8, 5))
                },
                onLineSpacingChange = { lineExtra ->
                    ReadBookConfig.lineSpacingExtra = lineExtra
                    applyConfigUpdate(arrayListOf(8, 5))
                },
                onParagraphSpacingChange = { paraSpacing ->
                    ReadBookConfig.paragraphSpacing = paraSpacing
                    applyConfigUpdate(arrayListOf(8, 5))
                },
                onPaddingHorizontalChange = { padding ->
                    ReadBookConfig.paddingLeft = padding
                    ReadBookConfig.paddingRight = padding
                    applyConfigUpdate(arrayListOf(2, 10, 5))
                },
                onPaddingVerticalChange = { padding ->
                    ReadBookConfig.paddingTop = padding
                    ReadBookConfig.paddingBottom = padding
                    applyConfigUpdate(arrayListOf(2, 10, 5))
                },
                onToggleVerticalLayout = { vertical ->
                    ReadBookConfig.verticalLayout = vertical
                    applyConfigUpdate(arrayListOf(2, 8, 10, 5))
                },
                onSelectStylePreset = { index ->
                    ReadBookConfig.styleSelect = index
                    applyConfigUpdate(arrayListOf(1, 2, 8, 10, 5))
                },
                onOpenLegacyStyleDialog = {
                    dismiss()
                    onOpenLegacyStyleDialog()
                },
                onSelectChapter = { index ->
                    dismiss()
                    onJumpToChapter(index)
                },
                onOpenLegacyToc = {
                    dismiss()
                    onOpenLegacyToc()
                },
                onDismiss = ::dismiss,
            )
        }
    }

    private fun applyConfigUpdate(codes: ArrayList<Int>) {
        ReadBookConfig.save()
        typographyState = captureTypographyState()
        postEvent(EventBus.UP_CONFIG, codes)
    }
}
