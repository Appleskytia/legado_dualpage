package io.legado.app.ui.book.read.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import kotlin.math.roundToInt

/**
 * Non-modal bottom typography & spacing live-preview overlay (`legado-thumb-first-spec` Section 5.1).
 *
 * - Grows directly from the bottom with NO full-screen dark scrim so the user watches the live
 *   book text above re-layout in real time as sliders move.
 * - Supports stepless drag-handle height resizing.
 * - Uses calm eye-care colors decoupled from system Dynamic Color.
 */
@Composable
fun ReaderTypographyOverlay(
    state: ReaderTypographyUiState,
    onTextSizeChange: (Int) -> Unit,
    onLetterSpacingChange: (Float) -> Unit,
    onLineSpacingChange: (Int) -> Unit,
    onParagraphSpacingChange: (Int) -> Unit,
    onPaddingHorizontalChange: (Int) -> Unit,
    onPaddingVerticalChange: (Int) -> Unit,
    onToggleVerticalLayout: (Boolean) -> Unit,
    onSelectStylePreset: (Int) -> Unit,
    onOpenLegacyStyleDialog: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SteplessOverlaySheet(
        modifier = modifier,
        initialHeight = 320.dp,
        minHeight = 140.dp,
        maxHeight = 520.dp,
        applySystemAndImeInsets = true,
        onDismissByDrag = onDismiss,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "排版與版面調參",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(onClick = { onDismiss(); onOpenLegacyStyleDialog() }) {
                Text("進階樣式", style = MaterialTheme.typography.labelMedium)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Layout orientation toggle (Horizontal vs Traditional Vertical-RL)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !state.verticalLayout,
                    onClick = { if (state.verticalLayout) onToggleVerticalLayout(false) },
                    label = { Text("橫排閱讀") },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = state.verticalLayout,
                    onClick = { if (!state.verticalLayout) onToggleVerticalLayout(true) },
                    label = { Text("傳統直排 (vertical-rl)") },
                    modifier = Modifier.weight(1f),
                )
            }

            // Typography sliders (live re-layout)
            TypographySliderRow(
                label = "字號",
                valueLabel = "${state.textSize}",
                value = state.textSize.toFloat(),
                valueRange = 12f..40f,
                onValueChange = { onTextSizeChange(it.roundToInt()) },
            )
            TypographySliderRow(
                label = "字距",
                valueLabel = String.format("%.2f", state.letterSpacing),
                value = state.letterSpacing,
                valueRange = -0.1f..0.4f,
                onValueChange = { onLetterSpacingChange((it * 20f).roundToInt() / 20f) },
            )
            TypographySliderRow(
                label = "行距",
                valueLabel = "${state.lineSpacingExtra}",
                value = state.lineSpacingExtra.toFloat(),
                valueRange = 0f..24f,
                onValueChange = { onLineSpacingChange(it.roundToInt()) },
            )
            TypographySliderRow(
                label = "段距",
                valueLabel = "${state.paragraphSpacing}",
                value = state.paragraphSpacing.toFloat(),
                valueRange = 0f..24f,
                onValueChange = { onParagraphSpacingChange(it.roundToInt()) },
            )
            TypographySliderRow(
                label = "左右邊距",
                valueLabel = "${state.paddingHorizontal}dp",
                value = state.paddingHorizontal.toFloat(),
                valueRange = 0f..48f,
                onValueChange = { onPaddingHorizontalChange(it.roundToInt()) },
            )
            TypographySliderRow(
                label = "上下邊距",
                valueLabel = "${state.paddingVertical}dp",
                value = state.paddingVertical.toFloat(),
                valueRange = 0f..48f,
                onValueChange = { onPaddingVerticalChange(it.roundToInt()) },
            )
        }

        // Bottom-most quick preset strip closest to thumb
        if (state.styleNames.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(state.styleNames) { index, name ->
                    FilterChip(
                        selected = index == state.styleSelect,
                        onClick = { onSelectStylePreset(index) },
                        label = { Text(name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TypographySliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 2.dp),
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
