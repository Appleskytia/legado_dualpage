package io.legado.app.ui.book.read.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList

/**
 * Calm, non-modal Compose overlay host for the Reader layer.
 *
 * - Uses smooth non-bouncy fade/slide transitions to prevent reading fatigue.
 * - Zero full-screen dark scrim so the exposed reading text remains live-previewable.
 * - Tapping the exposed reading region dismisses the active overlay without turning pages.
 * - Caps overlay width (`<= 560dp`) on wide screens so tablet landscape layouts stay balanced.
 */
@Composable
fun ReaderOverlayHost(
    activeOverlay: ReaderOverlay,
    isDarkTheme: Boolean,
    typographyState: ReaderTypographyUiState,
    tocChapters: ImmutableList<ReaderTocItemUi>,
    currentChapterIndex: Int,
    onTextSizeChange: (Int) -> Unit,
    onLetterSpacingChange: (Float) -> Unit,
    onLineSpacingChange: (Int) -> Unit,
    onParagraphSpacingChange: (Int) -> Unit,
    onPaddingHorizontalChange: (Int) -> Unit,
    onPaddingVerticalChange: (Int) -> Unit,
    onToggleVerticalLayout: (Boolean) -> Unit,
    onSelectStylePreset: (Int) -> Unit,
    onOpenLegacyStyleDialog: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onOpenLegacyToc: () -> Unit,
    onDismiss: () -> Unit,
) {
    ReaderEyeCareTheme(darkTheme = isDarkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Non-modal transparent tap-outside-to-dismiss area over exposed reading text
            if (activeOverlay !is ReaderOverlay.None) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(activeOverlay) {
                            detectTapGestures(onTap = { onDismiss() })
                        },
                )
            }

            AnimatedContent(
                targetState = activeOverlay,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                transitionSpec = {
                    val enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 }
                    val exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 3 }
                    enter togetherWith exit
                },
                label = "reader_overlay_host",
            ) { overlay ->
                when (overlay) {
                    ReaderOverlay.None -> Unit

                    ReaderOverlay.Typography -> {
                        ReaderTypographyOverlay(
                            state = typographyState,
                            onTextSizeChange = onTextSizeChange,
                            onLetterSpacingChange = onLetterSpacingChange,
                            onLineSpacingChange = onLineSpacingChange,
                            onParagraphSpacingChange = onParagraphSpacingChange,
                            onPaddingHorizontalChange = onPaddingHorizontalChange,
                            onPaddingVerticalChange = onPaddingVerticalChange,
                            onToggleVerticalLayout = onToggleVerticalLayout,
                            onSelectStylePreset = onSelectStylePreset,
                            onOpenLegacyStyleDialog = onOpenLegacyStyleDialog,
                            onDismiss = onDismiss,
                        )
                    }

                    ReaderOverlay.Toc -> {
                        ReaderTocOverlay(
                            chapters = tocChapters,
                            currentChapterIndex = currentChapterIndex,
                            onSelectChapter = onSelectChapter,
                            onOpenLegacyToc = onOpenLegacyToc,
                            onDismiss = onDismiss,
                        )
                    }
                }
            }
        }
    }
}
