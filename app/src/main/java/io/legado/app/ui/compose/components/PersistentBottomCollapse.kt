package io.legado.app.ui.compose.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/**
 * Collapses a bottom-anchored bar smoothly past the bottom edge without removing
 * its content from composition.
 *
 * Avoids the `AnimatedVisibility` pitfall where internal scroll offsets, marquee
 * animations, or tab indicator positions reset whenever the bottom hub hides on scroll.
 */
@Composable
fun PersistentBottomCollapse(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    // 0f = fully expanded, 1f = fully collapsed off the bottom edge
    val collapseFraction = remember { Animatable(if (visible) 0f else 1f) }
    var measuredHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible) {
        val target = if (visible) 0f else 1f
        if (collapseFraction.value == target) return@LaunchedEffect
        collapseFraction.animateTo(
            targetValue = target,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val naturalHeight: Dp = with(density) { measuredHeightPx.toDp() }
    val isAnimatingOrCollapsed = collapseFraction.value > 0.001f && measuredHeightPx > 0
    val appliedModifier = if (isAnimatingOrCollapsed) {
        modifier
            .fillMaxWidth()
            .height(naturalHeight * (1f - collapseFraction.value))
            .clipToBounds()
    } else {
        modifier.fillMaxWidth()
    }

    Box(modifier = appliedModifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .onSizeChanged { measuredHeightPx = it.height },
        ) {
            content()
        }
    }
}
