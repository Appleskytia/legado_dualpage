package io.legado.app.ui.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Non-modal bottom overlay sheet with stepless drag-handle resizing.
 *
 * Designed for the Unified Overlay Slot in `legado-thumb-first-spec`:
 * - Grows directly above the bottom control hub with NO full-screen dimming scrim.
 * - Supports stepless resizing between [minHeight] and [maxHeight], dynamically clamped
 *   against the current viewport height and IME height so short landscape tablets never clip.
 * - Can optionally apply `NavigationBar ∪ IME` padding when hosted standalone.
 */
@Composable
fun SteplessOverlaySheet(
    modifier: Modifier = Modifier,
    initialHeight: Dp = 280.dp,
    minHeight: Dp = 112.dp,
    maxHeight: Dp = 560.dp,
    applySystemAndImeInsets: Boolean = false,
    onDismissByDrag: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val imeBottomDp = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val chromeReserve = if (applySystemAndImeInsets) 64.dp else 132.dp
    val availableViewportHeight = (screenHeightDp - imeBottomDp - chromeReserve).coerceAtLeast(minHeight)
    val effectiveMaxHeight = minOf(
        maxHeight,
        (availableViewportHeight * 0.78f).coerceAtLeast(minHeight),
    )
    val effectiveInitialHeight = initialHeight.coerceIn(minHeight, effectiveMaxHeight)

    var currentHeight by remember(initialHeight) {
        mutableStateOf(effectiveInitialHeight)
    }
    val clampedHeight = currentHeight.coerceIn(minHeight, effectiveMaxHeight)

    val insetModifier = if (applySystemAndImeInsets) {
        Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(insetModifier)
            .heightIn(min = minHeight, max = effectiveMaxHeight)
            .height(clampedHeight),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Drag handle area supporting stepless vertical resizing
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(minHeight, effectiveMaxHeight, onDismissByDrag) {
                        var pendingCollapse = false
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (pendingCollapse) {
                                    onDismissByDrag?.invoke()
                                }
                                pendingCollapse = false
                            },
                            onVerticalDrag = { _, dragAmountPx ->
                                val deltaDp = with(density) { (-dragAmountPx).toDp() }
                                val next = currentHeight + deltaDp
                                pendingCollapse = onDismissByDrag != null && next < (minHeight - 32.dp)
                                currentHeight = next.coerceIn(minHeight, effectiveMaxHeight)
                            },
                        )
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                )
            }
            content()
        }
    }
}
