package io.legado.app.ui.book.read.page.vertical

interface VerticalTextMeasurer {
    val textSize: Float
    val lineWidth: Float
    val cellHeight: Float
    fun measureRotatedAdvance(text: String): Float
    fun resolveGlyph(raw: String, modeHint: VerticalGlyphMode?): ResolvedVerticalGlyph
}

data class VerticalPlacedColumn(
    val rawText: String,
    val displayText: String,
    val kind: VerticalSegmentKind,
    val glyphMode: VerticalGlyphMode,
    val startY: Float,
    val endY: Float,
    val tateChuYokoIndex: Int = 0,
    val tateChuYokoCount: Int = 0,
)

data class VerticalBrokenLine(
    val text: String,
    val columns: List<VerticalPlacedColumn>,
    val usedHeight: Float,
    val indentHeight: Float,
    val indentSize: Int,
)

internal data class VerticalBreakUnit(
    val segments: List<VerticalSegment>,
    val resolved: List<ResolvedVerticalGlyph>,
    val advanceHeight: Float,
) {
    val rawText: String = buildString {
        segments.forEach { append(it.rawText) }
    }
    val isIndent: Boolean get() = segments.first().kind == VerticalSegmentKind.INDENT
    val isPlaceholder: Boolean
        get() = segments.first().kind == VerticalSegmentKind.IMAGE_PLACEHOLDER ||
            segments.first().kind == VerticalSegmentKind.REVIEW_PLACEHOLDER
}

object VerticalLineBreaker {

    fun breakParagraph(
        segments: List<VerticalSegment>,
        measurer: VerticalTextMeasurer,
        availableHeight: Float,
        firstLineHeight: Float = availableHeight,
        indentSegmentCount: Int = 0,
        isTitle: Boolean = false,
        fullJustify: Boolean = false,
        titleAlignment: Int = 0,
    ): List<VerticalBrokenLine> {
        if (segments.isEmpty()) return emptyList()
        val safeAvailableHeight = availableHeight.coerceAtLeast(maxOf(1f, measurer.cellHeight))
        val safeFirstHeight = firstLineHeight.coerceAtLeast(maxOf(1f, measurer.cellHeight))
        val units = buildUnits(segments, measurer)
        if (units.isEmpty()) return emptyList()

        val lines = ArrayList<VerticalBrokenLine>()
        var cursor = 0
        var lineIndex = 0
        while (cursor < units.size) {
            val lineMaxHeight = if (lineIndex == 0) safeFirstHeight else safeAvailableHeight
            var end = cursor
            var accumulated = 0f
            while (end < units.size) {
                val nextAdvance = units[end].advanceHeight
                if (end > cursor && accumulated + nextAdvance > lineMaxHeight + 0.5f) {
                    break
                }
                accumulated += nextAdvance
                end++
            }
            if (end <= cursor) {
                end = cursor + 1
                accumulated = units[cursor].advanceHeight
            }

            // 避頭尾禁則：若行未達最後一字，調整安全斷行點
            if (end < units.size && end - cursor > 1) {
                val nextUnit = units[end]
                val lastUnit = units[end - 1]
                val minEnd = if (lineIndex == 0 && indentSegmentCount > 0) {
                    cursor + indentSegmentCount + 1
                } else {
                    cursor + 1
                }
                if (end - 1 >= minEnd &&
                    !lastUnit.isIndent &&
                    !lastUnit.isPlaceholder &&
                    (VerticalGlyphRules.isLineStartForbidden(nextUnit.rawText) ||
                        VerticalGlyphRules.isLineEndForbidden(lastUnit.rawText))
                ) {
                    val prevLast = units[end - 2]
                    if (!VerticalGlyphRules.isLineEndForbidden(prevLast.rawText)) {
                        end--
                        accumulated = sumUnitsHeight(units, cursor, end)
                    }
                } else if (end - 1 >= minEnd && VerticalGlyphRules.isLineEndForbidden(lastUnit.rawText)) {
                    end--
                    accumulated = sumUnitsHeight(units, cursor, end)
                }
            }

            val slice = units.subList(cursor, end)
            val isLastLine = end >= units.size
            val placed = placeLineUnits(
                units = slice,
                usedHeight = accumulated,
                lineMaxHeight = lineMaxHeight,
                cellHeight = measurer.cellHeight,
                isTitle = isTitle,
                isLastLine = isLastLine,
                fullJustify = fullJustify,
                titleAlignment = titleAlignment,
            )
            val lineText = buildString {
                slice.forEach { append(it.rawText) }
            }
            val lineIndentCount = if (lineIndex == 0 && !isTitle) {
                indentSegmentCount.coerceAtMost(slice.size)
            } else {
                0
            }
            val indentHeight = if (lineIndentCount > 0) {
                placed.take(lineIndentCount).sumOf { (it.endY - it.startY).toDouble() }.toFloat()
            } else {
                0f
            }
            lines.add(
                VerticalBrokenLine(
                    text = lineText,
                    columns = placed,
                    usedHeight = placed.lastOrNull()?.endY ?: 0f,
                    indentHeight = indentHeight,
                    indentSize = lineIndentCount,
                )
            )
            cursor = end
            lineIndex++
        }
        return lines
    }

    private fun buildUnits(
        segments: List<VerticalSegment>,
        measurer: VerticalTextMeasurer,
    ): List<VerticalBreakUnit> {
        val units = ArrayList<VerticalBreakUnit>(segments.size)
        var i = 0
        while (i < segments.size) {
            val seg = segments[i]
            if (seg.modeHint == VerticalGlyphMode.TATE_CHU_YOKO &&
                seg.tateChuYokoCount == 2 &&
                seg.tateChuYokoIndex == 0 &&
                i + 1 < segments.size &&
                segments[i + 1].modeHint == VerticalGlyphMode.TATE_CHU_YOKO &&
                segments[i + 1].tateChuYokoCount == 2 &&
                segments[i + 1].tateChuYokoIndex == 1
            ) {
                val pairSegs = listOf(seg, segments[i + 1])
                val resolved = pairSegs.map {
                    ResolvedVerticalGlyph(it.rawText, VerticalGlyphMode.TATE_CHU_YOKO)
                }
                units.add(
                    VerticalBreakUnit(
                        segments = pairSegs,
                        resolved = resolved,
                        advanceHeight = maxOf(1f, measurer.cellHeight),
                    )
                )
                i += 2
                continue
            }
            val resolved = if (seg.kind == VerticalSegmentKind.TEXT) {
                measurer.resolveGlyph(seg.rawText, seg.modeHint)
            } else {
                ResolvedVerticalGlyph(seg.rawText, VerticalGlyphMode.UPRIGHT)
            }
            val advance = when {
                seg.kind != VerticalSegmentKind.TEXT -> maxOf(1f, measurer.cellHeight)
                resolved.mode == VerticalGlyphMode.ROTATED_90_CW -> {
                    val fallbackSpace = if (seg.rawText == " ") measurer.textSize * 0.3f else measurer.textSize * 0.5f
                    maxOf(1f, measurer.measureRotatedAdvance(seg.rawText).takeIf { it > 0f } ?: fallbackSpace)
                }
                else -> maxOf(1f, measurer.cellHeight)
            }
            units.add(
                VerticalBreakUnit(
                    segments = listOf(seg),
                    resolved = listOf(resolved),
                    advanceHeight = advance,
                )
            )
            i++
        }
        return units
    }

    private fun sumUnitsHeight(units: List<VerticalBreakUnit>, start: Int, end: Int): Float {
        var total = 0f
        for (idx in start until end) {
            total += units[idx].advanceHeight
        }
        return total
    }

    private fun placeLineUnits(
        units: List<VerticalBreakUnit>,
        usedHeight: Float,
        lineMaxHeight: Float,
        cellHeight: Float,
        isTitle: Boolean,
        isLastLine: Boolean,
        fullJustify: Boolean,
        titleAlignment: Int,
    ): List<VerticalPlacedColumn> {
        val placed = ArrayList<VerticalPlacedColumn>(units.size)
        var yOffset = 0f
        var extraGap = 0f
        if (isTitle) {
            yOffset = when (titleAlignment) {
                1 -> ((lineMaxHeight - usedHeight) / 2f).coerceAtLeast(0f)
                3 -> (lineMaxHeight - usedHeight).coerceAtLeast(0f)
                else -> 0f
            }
        } else if (fullJustify && !isLastLine && units.size > 1 && usedHeight < lineMaxHeight) {
            val residual = lineMaxHeight - usedHeight
            extraGap = minOf(residual / (units.size - 1), cellHeight * 0.45f).coerceAtLeast(0f)
        }

        var y = yOffset
        for (unitIndex in units.indices) {
            val unit = units[unitIndex]
            val yEnd = y + unit.advanceHeight
            for (segIndex in unit.segments.indices) {
                val seg = unit.segments[segIndex]
                val res = unit.resolved[segIndex]
                placed.add(
                    VerticalPlacedColumn(
                        rawText = seg.rawText,
                        displayText = res.displayText,
                        kind = seg.kind,
                        glyphMode = res.mode,
                        startY = y,
                        endY = yEnd,
                        tateChuYokoIndex = seg.tateChuYokoIndex,
                        tateChuYokoCount = seg.tateChuYokoCount,
                    )
                )
            }
            y = yEnd + if (unitIndex < units.lastIndex) extraGap else 0f
        }
        return placed
    }
}
