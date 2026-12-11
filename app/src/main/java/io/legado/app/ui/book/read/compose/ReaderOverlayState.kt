package io.legado.app.ui.book.read.compose

import androidx.compose.runtime.Immutable
import io.legado.app.help.config.ReadBookConfig
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

sealed interface ReaderOverlay {
    data object None : ReaderOverlay
    data object Typography : ReaderOverlay
    data object Toc : ReaderOverlay
}

enum class ReaderBackAction {
    DISMISS_TYPOGRAPHY,
    DISMISS_TOC,
    HIDE_HUD,
    PASS_THROUGH,
}

@Immutable
data class ReaderTypographyUiState(
    val textSize: Int = 20,
    val letterSpacing: Float = 0f,
    val lineSpacingExtra: Int = 12,
    val paragraphSpacing: Int = 4,
    val paddingHorizontal: Int = 16,
    val paddingVertical: Int = 8,
    val verticalLayout: Boolean = false,
    val styleSelect: Int = 0,
    val styleNames: ImmutableList<String> = persistentListOf(),
)

@Immutable
data class ReaderTocItemUi(
    val index: Int,
    val title: String,
    val isCurrent: Boolean,
    val isVolume: Boolean,
)

fun captureTypographyState(): ReaderTypographyUiState {
    val names = ReadBookConfig.configList.mapIndexed { idx, config ->
        config.name.ifBlank { "樣式 ${idx + 1}" }
    }.toImmutableList()
    return ReaderTypographyUiState(
        textSize = ReadBookConfig.textSize,
        letterSpacing = ReadBookConfig.letterSpacing,
        lineSpacingExtra = ReadBookConfig.lineSpacingExtra,
        paragraphSpacing = ReadBookConfig.paragraphSpacing,
        paddingHorizontal = ReadBookConfig.paddingLeft,
        paddingVertical = ReadBookConfig.paddingTop,
        verticalLayout = ReadBookConfig.verticalLayout,
        styleSelect = ReadBookConfig.styleSelect,
        styleNames = names,
    )
}

/**
 * Onion-layer back navigation priority for the Reader layer (`legado-thumb-first-spec` Section 6):
 * Typography sub-panel -> TOC overlay -> Top/Bottom HUD -> Pass through to exit Reader.
 */
fun computeNextReaderStateOnBack(
    activeOverlay: ReaderOverlay,
    isHudVisible: Boolean,
): ReaderBackAction {
    return when {
        activeOverlay is ReaderOverlay.Typography -> ReaderBackAction.DISMISS_TYPOGRAPHY
        activeOverlay is ReaderOverlay.Toc -> ReaderBackAction.DISMISS_TOC
        isHudVisible -> ReaderBackAction.HIDE_HUD
        else -> ReaderBackAction.PASS_THROUGH
    }
}
