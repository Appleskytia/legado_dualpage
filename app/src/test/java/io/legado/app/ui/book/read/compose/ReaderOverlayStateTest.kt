package io.legado.app.ui.book.read.compose

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderOverlayStateTest {

    @Test
    fun computeNextReaderStateOnBack_followsReaderOnionLayerPriority() {
        // 1. Typography sub-panel takes highest priority
        assertEquals(
            ReaderBackAction.DISMISS_TYPOGRAPHY,
            computeNextReaderStateOnBack(ReaderOverlay.Typography, isHudVisible = true),
        )

        // 2. TOC overlay next
        assertEquals(
            ReaderBackAction.DISMISS_TOC,
            computeNextReaderStateOnBack(ReaderOverlay.Toc, isHudVisible = true),
        )

        // 3. Top/Bottom HUD next when no overlay is active
        assertEquals(
            ReaderBackAction.HIDE_HUD,
            computeNextReaderStateOnBack(ReaderOverlay.None, isHudVisible = true),
        )

        // 4. Pass through to exit Reader when everything is dismissed
        assertEquals(
            ReaderBackAction.PASS_THROUGH,
            computeNextReaderStateOnBack(ReaderOverlay.None, isHudVisible = false),
        )
    }
}
