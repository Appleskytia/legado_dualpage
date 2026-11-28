package io.legado.app.ui.book.read.page.vertical

import io.legado.app.ui.book.read.page.entities.TextLine
import io.legado.app.ui.book.read.page.entities.TextPage
import io.legado.app.ui.book.read.page.entities.TextPos
import io.legado.app.ui.book.read.page.entities.column.BaseColumn
import io.legado.app.ui.book.read.page.entities.column.ReviewColumn
import io.legado.app.ui.book.read.page.entities.column.TextColumn
import kotlin.math.abs

/**
 * 直排頁面的點擊碰撞、模糊選字定位與雙游標錨點計算。
 */
object VerticalTouchHandler {

    data class CursorAnchor(
        val x: Float,
        val y: Float,
        val menuTop: Float,
    )

    data class VerticalColumnHitBox(
        val startY: Float,
        val endY: Float,
        val isReview: Boolean = false,
        val reviewCount: Int = 0,
        val isTateChuYokoPairFirst: Boolean = false,
        val isTateChuYokoPairSecond: Boolean = false,
    )

    data class VerticalLineHitBox(
        val left: Float,
        val right: Float,
        val centerX: Float,
        val top: Float,
        val bottom: Float,
        val isRightHalfLine: Boolean,
        val columns: List<VerticalColumnHitBox>,
    )

    data class VerticalHitResult(
        val lineIndex: Int,
        val columnIndex: Int,
    )

    fun isLineTouched(
        line: TextLine,
        x: Float,
        y: Float,
        relativeOffset: Float,
        bottomSlack: Float = 24f,
    ): Boolean {
        return isLineBoxTouched(
            left = line.lineLeft,
            right = line.lineRight,
            top = line.lineTop,
            bottom = line.lineBottom,
            x = x,
            y = y,
            relativeOffset = relativeOffset,
            bottomSlack = bottomSlack,
        )
    }

    fun isLineBoxTouched(
        left: Float,
        right: Float,
        top: Float,
        bottom: Float,
        x: Float,
        y: Float,
        relativeOffset: Float,
        bottomSlack: Float = 24f,
    ): Boolean {
        if (right <= left) return false
        val localY = y - relativeOffset
        return x >= left &&
            x <= right &&
            localY >= top &&
            localY <= bottom + bottomSlack
    }

    fun hitTestExact(
        lines: List<VerticalLineHitBox>,
        x: Float,
        y: Float,
        relativeOffset: Float = 0f,
        bottomSlack: Float = 24f,
    ): VerticalHitResult? {
        val localY = y - relativeOffset
        for (lineIndex in lines.indices) {
            val line = lines[lineIndex]
            if (!isLineBoxTouched(line.left, line.right, line.top, line.bottom, x, y, relativeOffset, bottomSlack)) {
                continue
            }
            val reviewIndex = line.columns.indexOfFirst { col ->
                col.isReview && col.reviewCount > 0 && run {
                    val extra = ((col.endY - col.startY) * 0.35f).coerceAtLeast(6f)
                    localY in (col.startY - extra)..(col.endY + extra)
                }
            }
            if (reviewIndex >= 0) {
                return VerticalHitResult(lineIndex, reviewIndex)
            }
            val colIndex = findExactColumnIndex(line, x, localY, includeReview = false)
            if (colIndex >= 0) {
                return VerticalHitResult(lineIndex, colIndex)
            }
            return null
        }
        return null
    }

    fun hitTestRough(
        lines: List<VerticalLineHitBox>,
        doublePage: Boolean,
        viewWidth: Int,
        x: Float,
        y: Float,
        relativeOffset: Float = 0f,
    ): VerticalHitResult? {
        if (lines.isEmpty()) return null
        val candidateIndices = if (doublePage && viewWidth > 0) {
            val rightHalf = x >= viewWidth / 2f
            lines.indices.filter { lines[it].isRightHalfLine == rightHalf }
                .ifEmpty { lines.indices.toList() }
        } else {
            lines.indices.toList()
        }
        val lineIndex = findClosestLineIndex(lines, candidateIndices, x) ?: return null
        val line = lines[lineIndex]
        val columns = line.columns
        if (columns.isEmpty()) return null

        val localY = y - relativeOffset
        val exactIndex = findExactColumnIndex(line, x, localY, includeReview = true)
        if (exactIndex >= 0) {
            return VerticalHitResult(lineIndex, exactIndex)
        }

        val first = columns.first()
        val last = columns.last()
        return when {
            localY < first.startY -> VerticalHitResult(lineIndex, -1)
            localY > last.endY -> VerticalHitResult(lineIndex, columns.lastIndex + 1)
            else -> VerticalHitResult(lineIndex, findNearestColumnIndex(line, x, localY))
        }
    }

    fun touch(
        page: TextPage,
        x: Float,
        y: Float,
        relativeOffset: Float = 0f,
        bottomSlack: Float = 24f,
        touched: (
            relativeOffset: Float,
            textPos: TextPos,
            textPage: TextPage,
            textLine: TextLine,
            column: BaseColumn,
        ) -> Unit,
    ): Boolean {
        val hit = hitTestExact(toHitBoxes(page), x, y, relativeOffset, bottomSlack) ?: return false
        val line = page.lines[hit.lineIndex]
        touched(
            relativeOffset,
            TextPos(0, hit.lineIndex, hit.columnIndex),
            page,
            line,
            line.columns[hit.columnIndex],
        )
        return true
    }

    fun touchRough(
        page: TextPage,
        viewWidth: Int,
        x: Float,
        y: Float,
        relativeOffset: Float = 0f,
        touched: (
            relativeOffset: Float,
            textPos: TextPos,
            textPage: TextPage,
            textLine: TextLine,
            column: BaseColumn,
        ) -> Unit,
    ): Boolean {
        val hit = hitTestRough(
            lines = toHitBoxes(page),
            doublePage = page.doublePage,
            viewWidth = viewWidth,
            x = x,
            y = y,
            relativeOffset = relativeOffset,
        ) ?: return false
        val line = page.lines[hit.lineIndex]
        val col = when {
            hit.columnIndex < 0 -> line.columns.first()
            hit.columnIndex >= line.columns.size -> line.columns.last()
            else -> line.columns[hit.columnIndex]
        }
        touched(
            relativeOffset,
            TextPos(0, hit.lineIndex, hit.columnIndex),
            page,
            line,
            col,
        )
        return true
    }

    fun startCursorAnchorCoords(
        lineLeft: Float,
        startY: Float,
        endY: Float,
        charIndex: Int,
        columnCount: Int,
        relativeOffset: Float,
    ): CursorAnchor {
        val anchorY = if (charIndex < columnCount) {
            startY + relativeOffset
        } else {
            endY + relativeOffset
        }
        return CursorAnchor(
            x = lineLeft,
            y = anchorY,
            menuTop = anchorY,
        )
    }

    fun endCursorAnchorCoords(
        lineRight: Float,
        startY: Float,
        endY: Float,
        charIndex: Int,
        relativeOffset: Float,
    ): CursorAnchor {
        val anchorY = if (charIndex > -1) {
            endY + relativeOffset
        } else {
            startY + relativeOffset
        }
        return CursorAnchor(
            x = lineRight,
            y = anchorY,
            menuTop = anchorY,
        )
    }

    fun startCursorAnchor(
        textLine: TextLine,
        column: BaseColumn,
        charIndex: Int,
        relativeOffset: Float,
    ): CursorAnchor {
        return startCursorAnchorCoords(
            lineLeft = textLine.lineLeft,
            startY = column.start,
            endY = column.end,
            charIndex = charIndex,
            columnCount = textLine.columns.size,
            relativeOffset = relativeOffset,
        )
    }

    fun endCursorAnchor(
        textLine: TextLine,
        column: BaseColumn,
        charIndex: Int,
        relativeOffset: Float,
    ): CursorAnchor {
        return endCursorAnchorCoords(
            lineRight = textLine.lineRight,
            startY = column.start,
            endY = column.end,
            charIndex = charIndex,
            relativeOffset = relativeOffset,
        )
    }

    private fun toHitBoxes(page: TextPage): List<VerticalLineHitBox> {
        return page.lines.map { line ->
            VerticalLineHitBox(
                left = line.lineLeft,
                right = line.lineRight,
                centerX = line.lineCenterX,
                top = line.lineTop,
                bottom = line.lineBottom,
                isRightHalfLine = line.isRightHalfLine,
                columns = line.columns.map { col ->
                    val tc = col as? TextColumn
                    VerticalColumnHitBox(
                        startY = col.start,
                        endY = col.end,
                        isReview = col is ReviewColumn,
                        reviewCount = (col as? ReviewColumn)?.count ?: 0,
                        isTateChuYokoPairFirst = tc != null && tc.tateChuYokoCount == 2 && tc.tateChuYokoIndex == 0,
                        isTateChuYokoPairSecond = tc != null && tc.tateChuYokoCount == 2 && tc.tateChuYokoIndex == 1,
                    )
                },
            )
        }
    }

    private fun findClosestLineIndex(
        lines: List<VerticalLineHitBox>,
        candidateIndices: List<Int>,
        x: Float,
    ): Int? {
        var bestIndex: Int? = null
        var bestDistance = Float.POSITIVE_INFINITY
        for (idx in candidateIndices) {
            val line = lines[idx]
            if (line.columns.isEmpty()) continue
            if (x >= line.left && x <= line.right) {
                return idx
            }
            val dist = if (x < line.left) line.left - x else x - line.right
            if (dist < bestDistance) {
                bestDistance = dist
                bestIndex = idx
            }
        }
        return bestIndex
    }

    private fun findExactColumnIndex(
        line: VerticalLineHitBox,
        x: Float,
        localY: Float,
        includeReview: Boolean,
    ): Int {
        val columns = line.columns
        for (i in columns.indices) {
            val col = columns[i]
            if (!includeReview && col.isReview) continue
            if (localY >= col.startY && localY <= col.endY) {
                if (col.isTateChuYokoPairFirst &&
                    i + 1 < columns.size &&
                    columns[i + 1].isTateChuYokoPairSecond &&
                    x > line.centerX
                ) {
                    return i + 1
                }
                return i
            }
        }
        return -1
    }

    private fun findNearestColumnIndex(line: VerticalLineHitBox, x: Float, localY: Float): Int {
        val columns = line.columns
        var bestIndex = 0
        var bestDistance = Float.POSITIVE_INFINITY
        for (i in columns.indices) {
            val col = columns[i]
            val center = (col.startY + col.endY) / 2f
            val dist = abs(localY - center)
            if (dist < bestDistance) {
                bestDistance = dist
                bestIndex = i
            }
        }
        val chosen = columns[bestIndex]
        if (chosen.isTateChuYokoPairFirst &&
            bestIndex + 1 < columns.size &&
            columns[bestIndex + 1].isTateChuYokoPairSecond &&
            x > line.centerX
        ) {
            return bestIndex + 1
        }
        return bestIndex
    }
}
