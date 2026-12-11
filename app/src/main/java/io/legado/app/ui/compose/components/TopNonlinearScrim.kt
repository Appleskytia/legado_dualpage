package io.legado.app.ui.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Nonlinear top status-bar protection scrim replacing heavy solid AppBars.
 *
 * Per `legado-thumb-first-spec`: keeps 88% background opacity across the status-bar
 * band so bright content scrolling underneath never washes out dark-mode status icons,
 * then decays rapidly and smoothly to 0% within the extra feather zone.
 */
@Composable
fun TopNonlinearScrim(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.background,
    extraFeather: Dp = 14.dp,
) {
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val totalHeight = statusBarHeight + extraFeather
    val scrimBrush = Brush.verticalGradient(
        0.0f to color.copy(alpha = 0.88f),
        0.55f to color.copy(alpha = 0.85f),
        0.78f to color.copy(alpha = 0.42f),
        1.0f to Color.Transparent,
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .background(scrimBrush),
    )
}
