package io.legado.app.ui.book.read.page.vertical

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextPaint
import androidx.core.graphics.withRotation
import io.legado.app.help.HighlightGeometry
import io.legado.app.help.HighlightStyle
import io.legado.app.help.PaintPool
import io.legado.app.help.book.isImage
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.config.UNDERLINE_MODE_DASHED
import io.legado.app.help.config.UNDERLINE_MODE_DOTTED
import io.legado.app.help.config.UNDERLINE_MODE_DOUBLE
import io.legado.app.help.config.UNDERLINE_MODE_DOUBLE_DASHED
import io.legado.app.help.config.UNDERLINE_MODE_OFF
import io.legado.app.help.config.UNDERLINE_MODE_SOLID
import io.legado.app.help.config.UNDERLINE_MODE_WAVY
import io.legado.app.model.ImageProvider
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.read.page.ContentTextView
import io.legado.app.ui.book.read.page.HighlightDraw
import io.legado.app.ui.book.read.page.entities.TextLine
import io.legado.app.ui.book.read.page.entities.TextPage
import io.legado.app.ui.book.read.page.entities.column.BaseColumn
import io.legado.app.ui.book.read.page.entities.column.ImageColumn
import io.legado.app.ui.book.read.page.entities.column.ReviewColumn
import io.legado.app.ui.book.read.page.entities.column.TextBaseColumn
import io.legado.app.ui.book.read.page.entities.column.TextColumn
import io.legado.app.ui.book.read.page.entities.column.parseImageReviewOption
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.utils.dpToPx
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * 中文直排專用 Canvas 繪製器。
 */
object VerticalPageRenderer {

    private data class RenderScratch(
        val fillPaint: Paint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        },
        val strokePaint: Paint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
        },
        val path: Path = Path(),
        val borderPath: Path = Path(),
        val rect: RectF = RectF(),
        val ink: Rect = Rect(),
        val radii: FloatArray = FloatArray(8),
    )

    private val scratch = object : ThreadLocal<RenderScratch>() {
        override fun initialValue() = RenderScratch()
    }

    @Suppress("DEPRECATION")
    fun drawPage(page: TextPage, view: ContentTextView, canvas: Canvas) {
        val overflow = 16.dpToPx().toFloat()
        val viewHeight = view.height.toFloat().coerceAtLeast(ChapterProvider.viewHeight.toFloat())
        for (i in page.lines.indices) {
            val line = page.lines[i]
            if (line.onlyTextColumn && !line.hasOverflowTextStyle && canvas.quickReject(
                    line.lineLeft - overflow,
                    0f,
                    line.lineRight + overflow,
                    viewHeight,
                    Canvas.EdgeType.AA
                )
            ) {
                continue
            }
            drawLine(line, view, canvas)
        }
    }

    fun drawLine(line: TextLine, view: ContentTextView, canvas: Canvas) {
        if (line.fillColumnCount > 0) {
            drawHighlightFills(line, canvas)
        }
        if (line.styledColumnCount > 0) {
            drawHighlightRuns(line, canvas, underlineBeforeText = true)
        }
        drawColumns(line, view, canvas)
        if (line.styledColumnCount > 0) {
            drawHighlightRuns(line, canvas, underlineBeforeText = false)
        }
        if (AppConfig.isEInkMode && (line.isReadAloud || line.searchResultColumnCount > 0)) {
            drawEInkIndicator(line, canvas)
        }
        activeUnderlineMode(line)?.let { mode ->
            drawGlobalLeftUnderline(line, canvas, mode)
        }
    }

    private fun basePaintFor(line: TextLine): TextPaint {
        return when {
            line.isTitleNumber -> ChapterProvider.verticalTitleNumberPaint
            line.isTitle -> ChapterProvider.verticalTitlePaint
            else -> ChapterProvider.verticalContentPaint
        }
    }

    private fun drawColumns(line: TextLine, view: ContentTextView, canvas: Canvas) {
        val columns = line.columns
        val basePaint = basePaintFor(line)
        var i = 0
        while (i < columns.size) {
            val column = columns[i]
            when (column) {
                is TextColumn -> {
                    if (column.tateChuYokoCount == 2 &&
                        column.tateChuYokoIndex == 0 &&
                        i + 1 < columns.size
                    ) {
                        val next = columns[i + 1] as? TextColumn
                        if (next != null &&
                            next.tateChuYokoCount == 2 &&
                            next.tateChuYokoIndex == 1
                        ) {
                            drawTateChuYokoPair(line, column, next, basePaint, view, canvas)
                            i += 2
                            continue
                        }
                    }
                    drawTextColumn(line, column, basePaint, view, canvas)
                }

                is ImageColumn -> drawImageColumn(line, column, view, canvas)
                is ReviewColumn -> drawReviewColumn(line, column, canvas)
                is TextBaseColumn -> {
                    if (column.selected) {
                        canvas.drawRect(line.lineLeft, column.start, line.lineRight, column.end, view.selectedPaint)
                    }
                }
            }
            i++
        }
    }

    private fun resolvedColor(line: TextLine, column: TextBaseColumn): Int {
        val styleColor = column.highlightStyle?.textColor ?: 0
        return when {
            column.isReadAloud || column.isSearchResult -> ReadBookConfig.textAccentColor
            styleColor != 0 -> styleColor
            else -> line.textColor
        }
    }

    private fun obtainColumnPaint(
        basePaint: TextPaint,
        style: HighlightStyle?,
        color: Int,
        text: String,
    ): Paint {
        val hasCustom = style != null && (
            style.textColor != 0 || style.bold || style.italic || style.shadow != null ||
                style.resolvedFontPath.isNotEmpty() || style.changesTextMetrics
            )
        val paint = if (hasCustom) {
            HighlightDraw.obtainTextPaint(basePaint, style, color, text)
        } else {
            PaintPool.obtain().apply {
                set(basePaint)
                this.color = color
            }
        }
        paint.letterSpacing = 0f
        paint.textAlign = Paint.Align.CENTER
        return paint
    }

    private fun drawTextColumn(
        line: TextLine,
        column: TextColumn,
        basePaint: TextPaint,
        view: ContentTextView,
        canvas: Canvas,
    ) {
        val style = column.highlightStyle
        val textColor = resolvedColor(line, column)
        val glyph = column.verticalDisplayChar ?: column.charData
        val mode = column.verticalGlyphMode ?: VerticalGlyphMode.UPRIGHT
        val paint = obtainColumnPaint(basePaint, style, textColor, glyph)
        val centerY = (column.start + column.end) / 2f
        val fm = paint.fontMetrics
        try {
            when (mode) {
                VerticalGlyphMode.ROTATED_90_CW -> {
                    val baselineY = centerY - (fm.ascent + fm.descent) / 2f
                    canvas.withRotation(90f, line.lineCenterX, centerY) {
                        drawText(glyph, line.lineCenterX, baselineY, paint)
                    }
                }

                VerticalGlyphMode.TATE_CHU_YOKO -> {
                    val baselineY = centerY - (fm.ascent + fm.descent) / 2f
                    val maxWidth = (line.verticalWidth * 0.92f).coerceAtLeast(1f)
                    val measured = paint.measureText(glyph)
                    if (measured > maxWidth) {
                        paint.textScaleX *= (maxWidth / measured)
                    }
                    canvas.drawText(glyph, line.lineCenterX, baselineY, paint)
                }

                VerticalGlyphMode.PUNCTUATION_VERTICAL,
                VerticalGlyphMode.UPRIGHT -> {
                    var drawX = line.lineCenterX
                    var baselineY = centerY - (fm.ascent + fm.descent) / 2f
                    if (mode == VerticalGlyphMode.UPRIGHT &&
                        VerticalGlyphRules.isCornerPunctuation(column.charData) &&
                        !ChapterProvider.supportsVerticalFeature(basePaint, column.charData)
                    ) {
                        val ink = scratch.get()!!.ink
                        paint.getTextBounds(glyph, 0, glyph.length, ink)
                        if (!ink.isEmpty && ink.centerX() < 0 && ink.centerY() > 0) {
                            drawX += paint.textSize * 0.28f
                            baselineY -= paint.textSize * 0.28f
                        }
                    }
                    canvas.drawText(glyph, drawX, baselineY, paint)
                }
            }
        } finally {
            HighlightDraw.recycleTextPaint(paint)
        }
        if (column.selected) {
            canvas.drawRect(line.lineLeft, column.start, line.lineRight, column.end, view.selectedPaint)
        }
    }

    private fun drawTateChuYokoPair(
        line: TextLine,
        first: TextColumn,
        second: TextColumn,
        basePaint: TextPaint,
        view: ContentTextView,
        canvas: Canvas,
    ) {
        val color1 = resolvedColor(line, first)
        val color2 = resolvedColor(line, second)
        val sameStyle = color1 == color2 &&
            first.highlightStyle == second.highlightStyle &&
            first.isReadAloud == second.isReadAloud &&
            first.isSearchResult == second.isSearchResult
        val centerY = (first.start + first.end) / 2f

        if (sameStyle) {
            val pairText = first.charData + second.charData
            val paint = obtainColumnPaint(basePaint, first.highlightStyle, color1, pairText)
            try {
                val maxWidth = (line.verticalWidth * 0.92f).coerceAtLeast(1f)
                val measured = paint.measureText(pairText)
                if (measured > maxWidth) {
                    paint.textScaleX *= (maxWidth / measured)
                }
                val fm = paint.fontMetrics
                val baselineY = centerY - (fm.ascent + fm.descent) / 2f
                canvas.drawText(pairText, line.lineCenterX, baselineY, paint)
            } finally {
                HighlightDraw.recycleTextPaint(paint)
            }
        } else {
            val halfWidth = (line.verticalWidth * 0.45f).coerceAtLeast(1f)
            val leftX = (line.lineLeft + line.lineCenterX) / 2f
            val rightX = (line.lineCenterX + line.lineRight) / 2f
            listOf(Triple(first, color1, leftX), Triple(second, color2, rightX)).forEach { (col, colColor, xPos) ->
                val paint = obtainColumnPaint(basePaint, col.highlightStyle, colColor, col.charData)
                try {
                    val measured = paint.measureText(col.charData)
                    if (measured > halfWidth) {
                        paint.textScaleX *= (halfWidth / measured)
                    }
                    val fm = paint.fontMetrics
                    val baselineY = centerY - (fm.ascent + fm.descent) / 2f
                    canvas.drawText(col.charData, xPos, baselineY, paint)
                } finally {
                    HighlightDraw.recycleTextPaint(paint)
                }
            }
        }

        when {
            first.selected && second.selected -> {
                canvas.drawRect(line.lineLeft, first.start, line.lineRight, first.end, view.selectedPaint)
            }
            first.selected -> {
                canvas.drawRect(line.lineLeft, first.start, line.lineCenterX, first.end, view.selectedPaint)
            }
            second.selected -> {
                canvas.drawRect(line.lineCenterX, second.start, line.lineRight, second.end, view.selectedPaint)
            }
        }
    }

    private fun drawImageColumn(
        line: TextLine,
        column: ImageColumn,
        view: ContentTextView,
        canvas: Canvas,
    ) {
        parseImageReviewOption(column.src, column.click)?.let { (count, _) ->
            if (!line.isImage) {
                drawReviewBadge(
                    left = line.lineLeft,
                    top = column.start,
                    right = line.lineRight,
                    bottom = column.end,
                    count = count,
                    canvas = canvas,
                )
                return
            }
        }
        val book = ReadBook.book ?: return
        val colWidth = line.verticalWidth.roundToInt().coerceAtLeast(1)
        val colHeight = (column.end - column.start).roundToInt().coerceAtLeast(1)
        val bitmap = ImageProvider.getImage(book, column.src, colWidth, colHeight)
        val rect = scratch.get()!!.rect
        if (line.isImage) {
            rect.set(line.lineLeft, column.start, line.lineRight, column.end)
        } else {
            val bw = bitmap.width.coerceAtLeast(1).toFloat()
            val bh = bitmap.height.coerceAtLeast(1).toFloat()
            val availW = line.verticalWidth.coerceAtLeast(1f)
            val availH = (column.end - column.start).coerceAtLeast(1f)
            val scale = minOf(availW / bw, availH / bh)
            val drawW = bw * scale
            val drawH = bh * scale
            val left = line.lineLeft + (availW - drawW) / 2f
            val top = column.start + (availH - drawH) / 2f
            rect.set(left, top, left + drawW, top + drawH)
        }
        runCatching {
            canvas.drawBitmap(bitmap, null, rect, view.imagePaint)
        }
    }

    private fun drawReviewColumn(line: TextLine, column: ReviewColumn, canvas: Canvas) {
        if (column.count <= 0) return
        drawReviewBadge(
            left = line.lineLeft,
            top = column.start,
            right = line.lineRight,
            bottom = column.end,
            count = column.count,
            canvas = canvas,
        )
    }

    private fun drawReviewBadge(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        count: Int,
        canvas: Canvas,
    ) {
        val availW = (right - left).coerceAtLeast(1f)
        val availH = (bottom - top).coerceAtLeast(1f)
        val iconH = availH * 0.85f
        val iconW = minOf(availW * 0.9f, iconH * 1.2f)
        val drawLeft = left + (availW - iconW) / 2f
        val drawTop = top + (availH - iconH) / 2f
        val rect = scratch.get()!!.rect
        ChapterProvider.getReviewIconBitmap(
            count,
            iconW.roundToInt().coerceAtLeast(1),
            iconH.roundToInt().coerceAtLeast(1),
        )?.let { bitmap ->
            val ratio = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
            val finalW = minOf(availW * 0.9f, iconH * ratio)
            val finalH = finalW / ratio
            val l = left + (availW - finalW) / 2f
            val t = top + (availH - finalH) / 2f
            rect.set(l, t, l + finalW, t + finalH)
            canvas.drawBitmap(bitmap, null, rect, null)
            return
        }
        val paint = PaintPool.obtain()
        try {
            paint.set(ChapterProvider.reviewPaint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f.dpToPx()
            rect.set(drawLeft, drawTop, drawLeft + iconW, drawTop + iconH)
            val radius = 3f.dpToPx()
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.style = Paint.Style.FILL
            paint.textAlign = Paint.Align.CENTER
            val fm = paint.fontMetrics
            val textY = rect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(ChapterProvider.getReviewCountText(count), rect.centerX(), textY, paint)
        } finally {
            PaintPool.recycle(paint)
        }
    }

    private fun drawHighlightFills(line: TextLine, canvas: Canvas) {
        val columns = line.columns
        val s = scratch.get()!!
        val fillPaint = s.fillPaint
        val rect = s.rect
        val path = s.path
        val borderPath = s.borderPath
        val basePaint = basePaintFor(line)
        val baseTextSize = basePaint.textSize
        var index = 0
        while (index < columns.size) {
            val first = columns[index] as? TextBaseColumn
            val style = first?.highlightStyle
            if (first == null || style == null || style.fill == 0) {
                index++
                continue
            }
            val fill = style.fill
            val shape = style.resolvedFillShape
            val textSize = HighlightDraw.textSize(baseTextSize, style)
            var endIndex = index + 1
            while (endIndex < columns.size) {
                val next = columns[endIndex] as? TextBaseColumn ?: break
                val nextStyle = next.highlightStyle ?: break
                val nextSize = HighlightDraw.textSize(baseTextSize, nextStyle)
                if (style.hasSameFillGeometry(nextStyle) && nextSize == textSize) {
                    endIndex++
                } else {
                    break
                }
            }
            val last = columns[endIndex - 1] as TextBaseColumn
            val y0 = first.start
            val y1 = last.end
            val x0 = line.lineLeft
            val x1 = line.lineRight
            if (x1 > x0 && y1 > y0) {
                fillPaint.shader = null
                when (shape) {
                    HighlightStyle.FillShape.RECTANGLE -> {
                        fillPaint.color = fill
                        canvas.drawRect(x0, y0, x1, y1, fillPaint)
                    }

                    HighlightStyle.FillShape.ROUNDED -> {
                        val radius = 3f.dpToPx()
                        fillPaint.color = fill
                        rect.set(x0, y0, x1, y1)
                        canvas.drawRoundRect(rect, radius, radius, fillPaint)
                    }

                    HighlightStyle.FillShape.MARKER -> {
                        fillPaint.color = fill
                        fillPaint.shader = LinearGradient(
                            0f, y0, 0f, y1,
                            intArrayOf(fill and 0x00FFFFFF, fill, fill, fill and 0x00FFFFFF),
                            floatArrayOf(0f, 0.04f, 0.96f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                        rect.set(x0, y0, x1, y1)
                        val radius = 2.5f.dpToPx()
                        canvas.drawRoundRect(rect, radius, radius, fillPaint)
                        fillPaint.shader = null
                    }

                    HighlightStyle.FillShape.HALF -> {
                        fillPaint.color = fill
                        canvas.drawRect(x0, y0, line.lineCenterX, y1, fillPaint)
                    }

                    HighlightStyle.FillShape.BASELINE -> {
                        fillPaint.color = fill
                        val strip = minOf(4f.dpToPx(), line.verticalWidth * 0.25f)
                        canvas.drawRect(x0, y0, x0 + strip, y1, fillPaint)
                    }

                    HighlightStyle.FillShape.PILL -> {
                        val rx = (x1 - x0) / 2f
                        val capR = minOf(rx, (y1 - y0) / 2f)
                        rect.set(x0, y0, x1, y1)
                        path.reset()
                        path.addRoundRect(rect, capR, capR, Path.Direction.CW)
                        fillPaint.color = scaleAlpha(fill, 0.35f)
                        canvas.drawPath(path, fillPaint)
                        val border = 1f.dpToPx()
                        if (x1 - x0 > border * 2f && y1 - y0 > border * 2f) {
                            borderPath.set(path)
                            borderPath.fillType = Path.FillType.EVEN_ODD
                            rect.set(x0 + border, y0 + border, x1 - border, y1 - border)
                            val innerR = (capR - border).coerceAtLeast(0f)
                            borderPath.addRoundRect(rect, innerR, innerR, Path.Direction.CW)
                            fillPaint.color = fill
                            canvas.drawPath(borderPath, fillPaint)
                        }
                    }
                }
            }
            index = endIndex
        }
    }

    private fun drawHighlightRuns(
        line: TextLine,
        canvas: Canvas,
        underlineBeforeText: Boolean,
    ) {
        val columns = line.columns
        val s = scratch.get()!!
        val strokePaint = s.strokePaint
        val fillPaint = s.fillPaint
        val defaultStrokeWidth = 1.5f.dpToPx()
        var index = 0
        while (index < columns.size) {
            val first = columns[index] as? TextBaseColumn
            val style = first?.highlightStyle
            val underline = style?.underline
            val strike = style?.strike
            val box = style?.box
            val emphasis = style?.takeIf { it.underline == null }?.emphasis
            if (first == null || style == null ||
                (underline == null && strike == null && box == null && emphasis == null)
            ) {
                index++
                continue
            }
            var endIndex = index + 1
            while (endIndex < columns.size) {
                val next = columns[endIndex] as? TextBaseColumn ?: break
                val nextStyle = next.highlightStyle ?: break
                if (nextStyle.underline == underline &&
                    nextStyle.strike == strike &&
                    nextStyle.box == box &&
                    nextStyle.emphasis == emphasis &&
                    nextStyle.textColor == style.textColor
                ) {
                    endIndex++
                } else {
                    break
                }
            }
            val last = columns[endIndex - 1] as TextBaseColumn
            val y0 = first.start
            val y1 = last.end
            val fallbackColor = style.textColor.takeIf { it != 0 } ?: line.textColor
            if (underlineBeforeText) {
                underline?.normalized()?.takeIf { it.width > 0f }?.let { ul ->
                    val strokeW = ul.width.dpToPx()
                    strokePaint.strokeWidth = strokeW
                    strokePaint.pathEffect = null
                    strokePaint.color = if (ul.color != 0) ul.color else fallbackColor
                    val lineX = maxOf(1f, line.lineLeft - ul.distance.dpToPx())
                    drawVerticalLineByKind(
                        canvas = canvas,
                        kind = ul.kind,
                        x = lineX,
                        y0 = y0,
                        y1 = y1,
                        strokePaint = strokePaint,
                        fillPaint = fillPaint,
                        wavePath = s.path,
                    )
                }
            } else {
                strokePaint.strokeWidth = defaultStrokeWidth
                strokePaint.pathEffect = null
                strike?.let { st ->
                    strokePaint.color = if (st.color != 0) st.color else fallbackColor
                    canvas.drawLine(line.lineCenterX, y0, line.lineCenterX, y1, strokePaint)
                }
                box?.let { bx ->
                    strokePaint.color = if (bx.color != 0) bx.color else fallbackColor
                    val inset = strokePaint.strokeWidth / 2f
                    val left = line.lineLeft + inset
                    val right = line.lineRight - inset
                    val top = y0 + inset
                    val bottom = y1 - inset
                    if (right > left && bottom > top) {
                        canvas.drawRect(left, top, right, bottom, strokePaint)
                    }
                }
                emphasis?.let { em ->
                    fillPaint.shader = null
                    fillPaint.color = if (em.color != 0) em.color else fallbackColor
                    val radius = 1.6f.dpToPx()
                    val dotX = line.lineRight + radius + 0.5f.dpToPx()
                    var colIdx = index
                    while (colIdx < endIndex) {
                        val col = columns[colIdx]
                        if (col is TextColumn &&
                            col.tateChuYokoCount == 2 &&
                            col.tateChuYokoIndex == 0 &&
                            colIdx + 1 < endIndex
                        ) {
                            canvas.drawCircle(dotX, (col.start + col.end) / 2f, radius, fillPaint)
                            colIdx += 2
                            continue
                        }
                        canvas.drawCircle(dotX, (col.start + col.end) / 2f, radius, fillPaint)
                        colIdx++
                    }
                }
            }
            index = endIndex
        }
    }

    private fun drawEInkIndicator(line: TextLine, canvas: Canvas) {
        val paint = PaintPool.obtain()
        try {
            paint.set(ChapterProvider.verticalContentPaint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.dpToPx().toFloat()
            val lineX = maxOf(1f, line.lineLeft - 1.dpToPx())
            if (line.searchResultColumnCount > 0) {
                val y0 = line.lineTop + line.indentWidth
                val y1 = line.lineBottom
                if (y1 > y0) {
                    canvas.drawLine(lineX, y0, lineX, y1, paint)
                }
            } else {
                line.columns.filterIsInstance<TextBaseColumn>().filter { it.isReadAloud }.forEach {
                    canvas.drawLine(lineX, it.start, lineX, it.end, paint)
                }
            }
        } finally {
            PaintPool.recycle(paint)
        }
    }

    private fun activeUnderlineMode(line: TextLine): Int? {
        val mode = ReadBookConfig.underlineMode
        if (mode == UNDERLINE_MODE_OFF) return null
        val enabled = if (line.isTitle) {
            ReadBookConfig.underlineTitleEnabled
        } else {
            ReadBookConfig.underlineBodyEnabled
        }
        return mode.takeIf {
            enabled && ReadBookConfig.underlineWidth > 0f &&
                !line.isImage && !line.isHtml && ReadBook.book?.isImage != true
        }
    }

    private fun drawGlobalLeftUnderline(line: TextLine, canvas: Canvas, underlineMode: Int) {
        val firstNonIndent = line.columns.firstOrNull {
            it is TextBaseColumn && !it.isParagraphIndent
        } ?: return
        val lastText = line.columns.lastOrNull { it is TextBaseColumn } ?: return
        val y0 = firstNonIndent.start
        val y1 = lastText.end
        if (y1 <= y0) return
        val s = scratch.get()!!
        val paint = PaintPool.obtain()
        try {
            paint.set(basePaintFor(line))
            paint.style = Paint.Style.STROKE
            paint.pathEffect = null
            paint.strokeWidth = ReadBookConfig.underlineWidth.dpToPx()
            paint.color = if (ReadBookConfig.underlineColorSet) {
                ReadBookConfig.underlineColor
            } else {
                line.textColor
            }
            paint.isAntiAlias = true
            val lineX = maxOf(1f, line.lineLeft - ReadBookConfig.underlineDistance.dpToPx())
            val kind = when (underlineMode) {
                UNDERLINE_MODE_DASHED -> HighlightStyle.Kind.DASHED
                UNDERLINE_MODE_DOTTED -> HighlightStyle.Kind.DOTTED
                UNDERLINE_MODE_DOUBLE -> HighlightStyle.Kind.DOUBLE
                UNDERLINE_MODE_WAVY -> HighlightStyle.Kind.WAVY
                UNDERLINE_MODE_DOUBLE_DASHED -> {
                    val separation = paint.strokeWidth + 1f.dpToPx()
                    drawVerticalLineByKind(
                        canvas, HighlightStyle.Kind.DASHED,
                        maxOf(1f, lineX - separation / 2f), y0, y1, paint, s.fillPaint, s.path
                    )
                    drawVerticalLineByKind(
                        canvas, HighlightStyle.Kind.DASHED,
                        maxOf(1f, lineX + separation / 2f), y0, y1, paint, s.fillPaint, s.path
                    )
                    return
                }
                else -> HighlightStyle.Kind.SOLID
            }
            drawVerticalLineByKind(canvas, kind, lineX, y0, y1, paint, s.fillPaint, s.path)
        } finally {
            PaintPool.recycle(paint)
        }
    }

    private fun drawVerticalLineByKind(
        canvas: Canvas,
        kind: HighlightStyle.Kind,
        x: Float,
        y0: Float,
        y1: Float,
        strokePaint: Paint,
        fillPaint: Paint,
        wavePath: Path,
    ) {
        if (y1 <= y0) return
        when (kind) {
            HighlightStyle.Kind.SOLID -> canvas.drawLine(x, y0, x, y1, strokePaint)
            HighlightStyle.Kind.DOUBLE -> {
                val separation = strokePaint.strokeWidth + 1f.dpToPx()
                canvas.drawLine(x - separation / 2f, y0, x - separation / 2f, y1, strokePaint)
                canvas.drawLine(x + separation / 2f, y0, x + separation / 2f, y1, strokePaint)
            }

            HighlightStyle.Kind.DASHED -> {
                val dashLen = 6f.dpToPx()
                val step = dashLen + 4f.dpToPx()
                var pos = y0
                while (pos < y1) {
                    canvas.drawLine(x, pos, x, minOf(pos + dashLen, y1), strokePaint)
                    pos += step
                }
            }

            HighlightStyle.Kind.DOTTED -> {
                val radius = (strokePaint.strokeWidth / 2f).coerceAtLeast(0.5f.dpToPx())
                val step = (radius * 2.5f).coerceAtLeast(2f.dpToPx())
                fillPaint.shader = null
                fillPaint.color = strokePaint.color
                var center = y0 + radius
                while (center <= y1) {
                    canvas.drawCircle(x, center, radius, fillPaint)
                    center += step
                }
            }

            HighlightStyle.Kind.WAVY -> {
                val points = HighlightGeometry.wavePoints(
                    y0,
                    y1,
                    x,
                    strokePaint.strokeWidth.coerceAtLeast(1f.dpToPx()),
                    6f.dpToPx(),
                    2f.dpToPx(),
                )
                if (points.size < 4) return
                wavePath.reset()
                wavePath.moveTo(points[1], points[0])
                var idx = 2
                while (idx < points.size) {
                    wavePath.lineTo(points[idx + 1], points[idx])
                    idx += 2
                }
                canvas.drawPath(wavePath, strokePaint)
            }
        }
    }

    private fun scaleAlpha(color: Int, factor: Float): Int {
        val alpha = ((color ushr 24) * factor).toInt().coerceIn(0, 255)
        return (alpha shl 24) or (color and 0x00FFFFFF)
    }
}
