package io.legado.app.ui.book.read.page.vertical

import android.text.Spanned
import android.text.TextPaint
import android.text.style.ImageSpan
import android.util.Size
import androidx.core.text.HtmlCompat
import androidx.core.text.parseAsHtml
import io.legado.app.constant.AppLog
import io.legado.app.constant.AppPattern
import io.legado.app.constant.AppPattern.noWordCountRegex
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.TextViewTagHandler
import io.legado.app.help.book.BookContent
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.model.ImageProvider
import io.legado.app.model.ReadBook
import io.legado.app.model.analyzeRule.AnalyzeUrl.Companion.paramPattern
import io.legado.app.ui.book.read.page.entities.TextChapter
import io.legado.app.ui.book.read.page.entities.TextLine
import io.legado.app.ui.book.read.page.entities.TextPage
import io.legado.app.ui.book.read.page.entities.column.ImageColumn
import io.legado.app.ui.book.read.page.entities.column.TextBaseColumn
import io.legado.app.ui.book.read.page.entities.column.TextColumn
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.ui.book.read.page.provider.ChapterTitleParser
import io.legado.app.ui.book.read.page.provider.LayoutProgressListener
import io.legado.app.ui.book.read.paragraph.ParagraphItems
import io.legado.app.utils.GSON
import io.legado.app.utils.StringUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.splitNotBlank
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.LinkedList
import kotlin.math.max
import kotlin.math.roundToInt

internal data class VerticalHalfBounds(
    val rightEdge: Float,
    val leftEdge: Float,
    val top: Float,
    val bottom: Float,
    val isRightHalf: Boolean,
) {
    val width: Float get() = (rightEdge - leftEdge).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

internal data class VerticalLayoutMetrics(
    val viewWidth: Int,
    val viewHeight: Int,
    val paddingLeft: Int,
    val paddingTop: Int,
    val paddingRight: Int,
    val paddingBottom: Int,
    val doublePage: Boolean,
    val lineSpacingExtra: Float,
    val titleLineSpacingExtra: Float,
    val paragraphSpacing: Int,
    val titleTopSpacing: Int,
    val titleBottomSpacing: Int,
    val titleNumberSpacing: Int,
    val textBottomJustify: Boolean,
    val textFullJustify: Boolean,
    val paragraphIndent: String,
    val titleMode: Int,
)

internal data class VerticalFlowLineBox(
    var lineLeft: Float,
    var lineRight: Float,
    var lineCenterX: Float,
    val lineTop: Float,
    val lineBottom: Float,
    val isRightHalfLine: Boolean,
    val isImage: Boolean = false,
) {
    val verticalWidth: Float get() = (lineRight - lineLeft).coerceAtLeast(0f)
}

internal data class VerticalFlowPageSnapshot(
    val lines: List<VerticalFlowLineBox>,
    val rightHalfLineCount: Int,
)

/**
 * 純幾何直排雙頁／單頁流動位置計算（供 VerticalPageLayout 與 JVM 單元測試共用）。
 */
internal object VerticalPageFlowGeometry {

    fun computeBounds(
        viewWidth: Int,
        viewHeight: Int,
        paddingLeft: Int,
        paddingTop: Int,
        paddingRight: Int,
        paddingBottom: Int,
        doublePage: Boolean,
        isRightHalf: Boolean,
    ): VerticalHalfBounds {
        val top = paddingTop.toFloat()
        val bottom = (viewHeight - paddingBottom).toFloat().coerceAtLeast(top + 1f)
        return if (doublePage) {
            val midX = viewWidth / 2f
            if (isRightHalf) {
                VerticalHalfBounds(
                    rightEdge = (viewWidth - paddingRight).toFloat(),
                    leftEdge = midX + paddingLeft,
                    top = top,
                    bottom = bottom,
                    isRightHalf = true,
                )
            } else {
                VerticalHalfBounds(
                    rightEdge = midX - paddingRight,
                    leftEdge = paddingLeft.toFloat(),
                    top = top,
                    bottom = bottom,
                    isRightHalf = false,
                )
            }
        } else {
            VerticalHalfBounds(
                rightEdge = (viewWidth - paddingRight).toFloat(),
                leftEdge = paddingLeft.toFloat(),
                top = top,
                bottom = bottom,
                isRightHalf = true,
            )
        }
    }

    fun columnStepX(lineWidth: Float, lineSpacing: Float): Float {
        val safeW = lineWidth.coerceAtLeast(1f)
        return maxOf(safeW * 0.7f, safeW * lineSpacing)
    }

    fun fitImageDimensions(
        srcWidth: Int,
        srcHeight: Int,
        availW: Float,
        availH: Float,
        fillWidth: Boolean,
    ): Pair<Float, Float> {
        if (srcWidth <= 0 || srcHeight <= 0 || availW <= 0f || availH <= 0f) return 0f to 0f
        var drawW = if (fillWidth) availW else srcWidth.toFloat()
        var drawH = if (fillWidth) srcHeight * availW / srcWidth else srcHeight.toFloat()
        if (drawW > availW) {
            drawH = drawH * availW / drawW
            drawW = availW
        }
        if (drawH > availH) {
            drawW = drawW * availH / drawH
            drawH = availH
        }
        return drawW to drawH
    }

    fun justifyHalfBoxes(slice: List<VerticalFlowLineBox>, leftEdge: Float) {
        if (slice.size <= 1) return
        val lastLine = slice.last()
        if (lastLine.isImage) return
        val remaining = lastLine.lineLeft - leftEdge
        if (remaining <= 0f || remaining >= lastLine.verticalWidth) return
        val step = remaining / (slice.size - 1)
        for (i in 1 until slice.size) {
            val shift = step * i
            val line = slice[i]
            line.lineLeft -= shift
            line.lineRight -= shift
            line.lineCenterX -= shift
        }
    }

    fun simulateFlow(
        columnCountsPerParagraph: List<Int>,
        lineWidth: Float,
        lineSpacing: Float,
        paragraphSpacing: Int,
        metrics: VerticalLayoutMetrics,
    ): List<VerticalFlowPageSnapshot> {
        if (metrics.viewWidth <= 0 || metrics.viewHeight <= 0 || lineWidth <= 0f) return emptyList()
        val pages = mutableListOf<VerticalFlowPageSnapshot>()
        var currentLines = mutableListOf<VerticalFlowLineBox>()
        var rightHalfCount = 0
        var isRightHalf = metrics.doublePage
        var bounds = computeBounds(
            metrics.viewWidth, metrics.viewHeight,
            metrics.paddingLeft, metrics.paddingTop, metrics.paddingRight, metrics.paddingBottom,
            metrics.doublePage, isRightHalf,
        )
        var curX = bounds.rightEdge
        var hasLinesInHalf = false
        val stepX = columnStepX(lineWidth, lineSpacing)

        fun flushPage() {
            val rCount = if (rightHalfCount > 0) rightHalfCount else currentLines.size
            if (metrics.textBottomJustify) {
                val rLeft = if (metrics.doublePage) metrics.viewWidth / 2f + metrics.paddingLeft else metrics.paddingLeft.toFloat()
                justifyHalfBoxes(currentLines.subList(0, rCount), rLeft)
                if (metrics.doublePage && rCount < currentLines.size) {
                    justifyHalfBoxes(currentLines.subList(rCount, currentLines.size), metrics.paddingLeft.toFloat())
                }
            }
            pages.add(VerticalFlowPageSnapshot(currentLines, rCount))
            currentLines = mutableListOf()
            rightHalfCount = 0
            isRightHalf = metrics.doublePage
            bounds = computeBounds(
                metrics.viewWidth, metrics.viewHeight,
                metrics.paddingLeft, metrics.paddingTop, metrics.paddingRight, metrics.paddingBottom,
                metrics.doublePage, isRightHalf,
            )
            curX = bounds.rightEdge
            hasLinesInHalf = false
        }

        fun advanceHalfOrPage() {
            if (metrics.doublePage && isRightHalf) {
                rightHalfCount = currentLines.size
                isRightHalf = false
                bounds = computeBounds(
                    metrics.viewWidth, metrics.viewHeight,
                    metrics.paddingLeft, metrics.paddingTop, metrics.paddingRight, metrics.paddingBottom,
                    metrics.doublePage, false,
                )
                curX = bounds.rightEdge
                hasLinesInHalf = false
            } else {
                flushPage()
            }
        }

        for (count in columnCountsPerParagraph) {
            repeat(count) {
                if (hasLinesInHalf && curX - lineWidth < bounds.leftEdge - 0.5f) {
                    advanceHalfOrPage()
                }
                val right = curX
                val left = curX - lineWidth
                currentLines.add(
                    VerticalFlowLineBox(
                        lineLeft = left,
                        lineRight = right,
                        lineCenterX = (left + right) / 2f,
                        lineTop = bounds.top,
                        lineBottom = bounds.bottom,
                        isRightHalfLine = bounds.isRightHalf,
                    )
                )
                hasLinesInHalf = true
                curX -= stepX
            }
            curX -= maxOf(0f, lineWidth * paragraphSpacing / 10f)
        }
        if (currentLines.isNotEmpty()) {
            flushPage()
        }
        return pages
    }
}

internal class VerticalLayoutHost(
    val textChapter: TextChapter,
    val textPages: MutableList<TextPage>,
    val book: Book,
    val bookContent: BookContent,
    val saveChapterData: Boolean,
    val paragraphItems: ParagraphItems,
    val channel: Channel<TextPage>,
    val listenerProvider: () -> LayoutProgressListener?,
    val onFinished: () -> Unit,
)

/**
 * 中文傳統直排排版引擎：文字自上而下，直行由右至左；
 * 雙頁模式下先排滿右半頁（右→左），再接續左半頁（右→左）。
 */
internal class VerticalPageLayout(
    private val host: VerticalLayoutHost,
    private val metrics: VerticalLayoutMetrics,
) {

    private val book: Book get() = host.book
    private val textChapter: TextChapter get() = host.textChapter
    private val textPages: MutableList<TextPage> get() = host.textPages
    private val bookChapter: BookChapter get() = textChapter.chapter
    private val displayTitle: String get() = textChapter.title
    private val paragraphItems: ParagraphItems get() = host.paragraphItems

    private val splitTitle = ChapterTitleParser.split(
        displayTitle,
        ReadBookConfig.splitChapterTitle,
        bookChapter.isVolume,
    )
    private val reviewTitleOffset = if (
        metrics.titleMode != 2 || bookChapter.isVolume || !textChapter.hasBodyContent
    ) {
        if (splitTitle == null) 1 else 2
    } else {
        0
    }

    private var pendingTextPage = newVerticalTextPage()
    private val stringBuilder = StringBuilder()
    private var isRightHalf = metrics.doublePage
    private var currentBounds = computeBounds(isRightHalf)
    private var curX = currentBounds.rightEdge
    private var currentHalfHasLines = false

    suspend fun layoutChapter() {
        if (metrics.viewWidth <= 0 || metrics.viewHeight <= 0) {
            host.onFinished()
            return
        }
        val contents = host.bookContent.textList
        val imageStyle = book.getImageStyle()
        val isSingleImageStyle = imageStyle.equals(Book.imgStyleSingle, true)

        if (metrics.titleMode != 2 || bookChapter.isVolume || contents.isEmpty()) {
            paragraphItems.beginBlock("title:image", title = true)
            val titleLines = splitTitle?.let {
                listOf(it.first to true, it.second to false)
            } ?: displayTitle.splitNotBlank("\n").map { it to false }
            val titleImageIndex = titleLines.indexOfFirst { !it.second }.coerceAtLeast(0)
            val titleImg = bookChapter.imgUrl?.takeIf { it.isNotBlank() }
            var titleImgClick: String? = null
            var parsedTitleImgText: Char? = null
            if (titleImg != null) {
                val urlMatcher = paramPattern.matcher(titleImg)
                var style: String? = null
                var imgSize = ImageProvider.getImageSize(book, titleImg, ReadBook.bookSource)
                if (urlMatcher.find()) {
                    var width: String? = null
                    val urlOptionStr = titleImg.substring(urlMatcher.end())
                    GSON.fromJsonObject<Map<String, String>>(urlOptionStr).getOrNull()
                        ?.let { map ->
                            map.forEach { (key, value) ->
                                when (key) {
                                    "style" -> style = value
                                    "width" -> width = value
                                    "click" -> titleImgClick = value
                                }
                            }
                        }
                    width?.let { widthValue ->
                        val availW = currentBounds.width.toInt().coerceAtLeast(1)
                        if (widthValue.endsWith("%")) {
                            widthValue.dropLast(1).toIntOrNull()?.let { percentage ->
                                val imgWidth = availW * percentage / 100
                                val sizeWidth = imgSize.width
                                val sizeHeight = imgSize.height
                                if (sizeWidth > 0) {
                                    imgSize = Size(imgWidth, sizeHeight * imgWidth / sizeWidth)
                                }
                            }
                        } else {
                            widthValue.toIntOrNull()?.let { w ->
                                val sizeWidth = imgSize.width
                                val sizeHeight = imgSize.height
                                if (sizeWidth > 0) {
                                    imgSize = Size(w, sizeHeight * w / sizeWidth)
                                }
                            }
                        }
                    }
                }
                if (style == null) {
                    style = if (imgSize.width < 80 && imgSize.height < 80) {
                        "text"
                    } else {
                        imageStyle
                    }
                }
                when (style) {
                    "text" -> parsedTitleImgText = ChapterProvider.srcReplaceChar
                    "TEXT" -> parsedTitleImgText = ChapterProvider.reviewChar
                    else -> layoutImage(
                        src = titleImg,
                        imageStyle = style,
                        size = imgSize,
                        click = titleImgClick,
                        isTitle = true,
                    )
                }
            }

            if (metrics.titleTopSpacing > 0 && !bookChapter.isVolume && contents.isNotEmpty() && !isSingleImageStyle) {
                curX -= metrics.titleTopSpacing
            }

            val titleImgText = parsedTitleImgText
            titleLines.forEachIndexed { lineIndex, (text, isTitleNumber) ->
                paragraphItems.beginBlock("title:$lineIndex", title = true)
                val srcList = LinkedList<String>()
                val clickList = LinkedList<String?>()
                if (lineIndex == titleImageIndex && titleImg != null && titleImgText != null) {
                    srcList.add(titleImg)
                    clickList.add(titleImgClick)
                }
                val paint = if (isTitleNumber) {
                    ChapterProvider.verticalTitleNumberPaint
                } else {
                    ChapterProvider.verticalTitlePaint
                }
                layoutText(
                    text = if (lineIndex == titleImageIndex && titleImgText != null) {
                        text + titleImgText
                    } else {
                        text
                    },
                    paint = paint,
                    imageStyle = imageStyle,
                    isTitle = true,
                    isTitleNumber = isTitleNumber,
                    isFirstLine = true,
                    emptyContent = contents.isEmpty(),
                    isVolumeTitle = bookChapter.isVolume,
                    srcList = srcList,
                    clickList = clickList,
                )
                pendingTextPage.lines.lastOrNull()?.let { titleLine ->
                    titleLine.isParagraphEnd = true
                    ChapterProvider.appendReviewColumnIfNeeded(
                        titleLine,
                        chapterIndex = bookChapter.index,
                    )
                }
                if (isTitleNumber && metrics.titleNumberSpacing > 0) {
                    curX -= metrics.titleNumberSpacing
                }
                stringBuilder.append("\n")
            }

            if ((contents.isEmpty() || bookChapter.isVolume || isSingleImageStyle) &&
                textPages.isEmpty() && pendingTextPage.lines.isNotEmpty()
            ) {
                centerTitleHorizontallyOnEmptyPage()
            }

            if (metrics.titleBottomSpacing > 0) {
                curX -= metrics.titleBottomSpacing
            }
            if (isSingleImageStyle && pendingTextPage.lines.isNotEmpty() && contents.isNotEmpty()) {
                advanceHalfOrPage()
            }
        }

        textChapter.layoutTitleLength = textPages.sumOf { it.text.length } + stringBuilder.length

        val isTextImageStyle = imageStyle.equals(Book.imgStyleText, true)
        val adaptSpecialStyle = AppConfig.adaptSpecialStyle
        val sb = StringBuffer()
        var isSetTypedImage = false
        var wordCount = 0

        contents.forEachIndexed { contentIndex, content ->
            paragraphItems.beginBlock("body:$contentIndex")
            currentCoroutineContext().ensureActive()
            if (adaptSpecialStyle) {
                val trimmed = content.trim()
                if (trimmed == "[newpage]") {
                    if (currentHalfHasLines) advanceHalfOrPage()
                    return@forEachIndexed
                } else if (trimmed.startsWith("<usehtml>")) {
                    val endInt = trimmed.lastIndexOf("<")
                    if (endInt > 9) {
                        val htmlBody = trimmed.substring(9, endInt)
                        wordCount += layoutHtmlFallback(htmlBody, imageStyle)
                        return@forEachIndexed
                    }
                }
            }

            var text = content.replace(ChapterProvider.srcReplaceChar, ChapterProvider.srcReplacementChar)
            if (isTextImageStyle) {
                val srcList = LinkedList<String>()
                sb.setLength(0)
                val matcher = AppPattern.imgPattern.matcher(text)
                while (matcher.find()) {
                    matcher.group(1)?.let { src ->
                        srcList.add(src)
                        matcher.appendReplacement(sb, ChapterProvider.srcReplaceStr)
                    }
                }
                matcher.appendTail(sb)
                text = sb.toString()
                wordCount += text.replace(noWordCountRegex, "").length
                layoutText(
                    text = text,
                    paint = ChapterProvider.verticalContentPaint,
                    imageStyle = imageStyle,
                    srcList = srcList,
                    clickList = null,
                )
            } else {
                if (isSingleImageStyle && isSetTypedImage) {
                    isSetTypedImage = false
                    if (currentHalfHasLines) advanceHalfOrPage()
                }
                var start = 0
                val srcList = LinkedList<String>()
                val clickList = LinkedList<String?>()
                sb.setLength(0)
                var isFirstLine = true
                if (content.contains("<img")) {
                    val matcher = AppPattern.imgPattern.matcher(text)
                    while (matcher.find()) {
                        currentCoroutineContext().ensureActive()
                        val imgSrc = matcher.group(1)!!
                        var style: String? = null
                        var click: String? = null
                        var imgSize = ImageProvider.getImageSize(book, imgSrc, ReadBook.bookSource)
                        val urlMatcher = paramPattern.matcher(imgSrc)
                        if (urlMatcher.find()) {
                            var width: String? = null
                            val urlOptionStr = imgSrc.substring(urlMatcher.end())
                            GSON.fromJsonObject<Map<String, String>>(urlOptionStr).getOrNull()?.let { map ->
                                map.forEach { (key, value) ->
                                    when (key) {
                                        "style" -> style = value
                                        "width" -> width = value
                                        "click" -> click = value
                                    }
                                }
                            }
                            width?.let { wVal ->
                                val availW = currentBounds.width.toInt().coerceAtLeast(1)
                                if (wVal.endsWith("%")) {
                                    wVal.dropLast(1).toIntOrNull()?.let { percentage ->
                                        val imgWidth = availW * percentage / 100
                                        val sizeWidth = imgSize.width
                                        val sizeHeight = imgSize.height
                                        if (sizeWidth > 0) {
                                            imgSize = Size(imgWidth, sizeHeight * imgWidth / sizeWidth)
                                        }
                                    }
                                } else {
                                    wVal.toIntOrNull()?.let { w ->
                                        val sizeWidth = imgSize.width
                                        val sizeHeight = imgSize.height
                                        if (sizeWidth > 0) {
                                            imgSize = Size(w, sizeHeight * w / sizeWidth)
                                        }
                                    }
                                }
                            }
                        }
                        if (style == null) {
                            style = if (imgSize.width < 80 && imgSize.height < 80) "text" else imageStyle
                        }
                        if (start < matcher.start()) {
                            sb.append(text.subSequence(start, matcher.start()))
                        }
                        when (style) {
                            "TEXT" -> {
                                sb.append(ChapterProvider.reviewChar)
                                srcList.add(imgSrc)
                                clickList.add(click)
                            }
                            "text" -> {
                                sb.append(ChapterProvider.srcReplaceChar)
                                srcList.add(imgSrc)
                                clickList.add(click)
                            }
                            else -> {
                                val textBefore = sb.toString()
                                if (textBefore.isNotBlank()) {
                                    wordCount += textBefore.replace(noWordCountRegex, "").length
                                    layoutText(
                                        text = textBefore,
                                        paint = ChapterProvider.verticalContentPaint,
                                        imageStyle = "TEXT",
                                        isFirstLine = isFirstLine,
                                        srcList = srcList,
                                        clickList = clickList,
                                    )
                                    sb.setLength(0)
                                    isFirstLine = false
                                }
                                layoutImage(
                                    src = imgSrc,
                                    imageStyle = style,
                                    size = imgSize,
                                    click = click,
                                )
                                isSetTypedImage = true
                            }
                        }
                        start = matcher.end()
                    }
                }
                if (start < content.length) {
                    if (isSingleImageStyle && isSetTypedImage) {
                        isSetTypedImage = false
                        if (currentHalfHasLines) advanceHalfOrPage()
                    }
                    sb.append(content.subSequence(start, content.length))
                }
                text = sb.toString()
                if (text.isNotBlank()) {
                    wordCount += text.replace(noWordCountRegex, "").length
                    layoutText(
                        text = text,
                        paint = ChapterProvider.verticalContentPaint,
                        imageStyle = "TEXT",
                        isFirstLine = isFirstLine,
                        srcList = srcList,
                        clickList = clickList,
                    )
                }
            }
            pendingTextPage.lines.lastOrNull()?.let { line ->
                line.isParagraphEnd = true
                ChapterProvider.appendReviewColumnIfNeeded(
                    line,
                    chapterIndex = bookChapter.index,
                )
            }
            stringBuilder.append("\n")
        }

        if (host.saveChapterData) {
            val chapterWordCount = StringUtils.wordCountFormat(wordCount.toString())
            bookChapter.wordCount = chapterWordCount
            appDb.bookChapterDao.upWordCount(bookChapter.bookUrl, bookChapter.url, chapterWordCount)
        }

        val finalPage = pendingTextPage
        if (finalPage.verticalRightHalfLineSize == 0) {
            finalPage.verticalRightHalfLineSize = finalPage.lineSize
        }
        finalPage.height = metrics.viewHeight.toFloat().coerceAtLeast(1f)
        finalPage.text = stringBuilder.toString()
        currentCoroutineContext().ensureActive()
        publishPage(finalPage)
        textChapter.paragraphItems = paragraphItems.build(
            textPages.lastOrNull()?.let { page ->
                page.lines.firstOrNull()?.chapterPosition?.plus(page.charSize)
            } ?: 0
        )
        host.onFinished()
    }

    private suspend fun layoutHtmlFallback(htmlContent: String, imageStyle: String?): Int {
        val tagHandler = TextViewTagHandler()
        val spanned = htmlContent.parseAsHtml(HtmlCompat.FROM_HTML_MODE_COMPACT, tagHandler = tagHandler)
        var words = 0
        var pos = 0
        while (pos < spanned.length) {
            val nl = spanned.indexOf('\n', pos).let { if (it < 0) spanned.length else it }
            val lineSpan = spanned.subSequence(pos, nl) as Spanned
            val images = lineSpan.getSpans(0, lineSpan.length, ImageSpan::class.java)
            if (images.isNotEmpty() && lineSpan.toString().trim().length <= images.size) {
                images.forEach { img ->
                    val src = img.source ?: return@forEach
                    val size = ImageProvider.getImageSize(book, src, ReadBook.bookSource)
                    layoutImage(src = src, imageStyle = imageStyle, size = size, click = null)
                }
            } else {
                val plain = lineSpan.toString()
                if (plain.isNotBlank()) {
                    words += plain.replace(noWordCountRegex, "").length
                    layoutText(
                        text = plain,
                        paint = ChapterProvider.verticalContentPaint,
                        imageStyle = imageStyle,
                        isFirstLine = true,
                        srcList = null,
                        clickList = null,
                    )
                    pendingTextPage.lines.lastOrNull()?.let { it.isParagraphEnd = true }
                    stringBuilder.append("\n")
                }
            }
            pos = nl + 1
        }
        return words
    }

    private suspend fun layoutText(
        text: String,
        paint: TextPaint,
        imageStyle: String?,
        isTitle: Boolean = false,
        isTitleNumber: Boolean = false,
        isFirstLine: Boolean = true,
        emptyContent: Boolean = false,
        isVolumeTitle: Boolean = false,
        srcList: LinkedList<String>? = null,
        clickList: LinkedList<String?>? = null,
    ) {
        if (text.isEmpty()) return
        val indentLen = if (!isTitle && isFirstLine && text.startsWith(metrics.paragraphIndent)) {
            metrics.paragraphIndent.length
        } else {
            0
        }
        val segments = VerticalTextSegmenter.segment(text, indentLength = indentLen)
        val measurer = createMeasurer(paint)
        val lineWidth = measurer.lineWidth
        val lineSpacing = if (isTitle && !isTitleNumber) {
            metrics.titleLineSpacingExtra
        } else {
            metrics.lineSpacingExtra
        }
        val stepX = VerticalPageFlowGeometry.columnStepX(lineWidth, lineSpacing)
        val titleAlignment = when {
            !isTitle -> 0
            emptyContent || isVolumeTitle || imageStyle?.uppercase() == Book.imgStyleSingle -> 1
            else -> metrics.titleMode
        }
        val broken = VerticalLineBreaker.breakParagraph(
            segments = segments,
            measurer = measurer,
            availableHeight = currentBounds.height.coerceAtLeast(1f),
            indentSegmentCount = indentLen,
            isTitle = isTitle,
            fullJustify = metrics.textFullJustify && !isTitle,
            titleAlignment = titleAlignment,
        )

        val fm = paint.fontMetrics
        for (lineIndex in broken.indices) {
            currentCoroutineContext().ensureActive()
            val bl = broken[lineIndex]
            if (currentHalfHasLines && curX - lineWidth < currentBounds.leftEdge - 0.5f) {
                advanceHalfOrPage()
            }
            val textLine = TextLine(
                isTitle = isTitle,
                isTitleNumber = isTitleNumber,
                reviewTitleOffset = reviewTitleOffset,
                isVertical = true,
            )
            textLine.text = bl.text
            textLine.indentSize = bl.indentSize
            textLine.indentWidth = bl.indentHeight
            textLine.lineRight = curX
            textLine.lineLeft = curX - lineWidth
            textLine.lineCenterX = (textLine.lineLeft + textLine.lineRight) / 2f
            textLine.isRightHalfLine = currentBounds.isRightHalf
            textLine.isLeftLine = !currentBounds.isRightHalf

            val topY = currentBounds.top
            var minColTop = Float.POSITIVE_INFINITY
            var maxColBottom = Float.NEGATIVE_INFINITY
            for (col in bl.columns) {
                val absStartY = topY + col.startY
                val absEndY = topY + col.endY
                minColTop = minOf(minColTop, absStartY)
                maxColBottom = maxOf(maxColBottom, absEndY)
                when (col.kind) {
                    VerticalSegmentKind.IMAGE_PLACEHOLDER,
                    VerticalSegmentKind.REVIEW_PLACEHOLDER -> {
                        if (!srcList.isNullOrEmpty()) {
                            val src = srcList.removeFirst()
                            val click = clickList?.pollFirst()
                            ImageProvider.cacheImage(book, src, ReadBook.bookSource)
                            textLine.addColumn(
                                ImageColumn(
                                    start = absStartY,
                                    end = absEndY,
                                    src = src,
                                    click = click,
                                )
                            )
                        } else {
                            textLine.addColumn(
                                TextColumn(
                                    start = absStartY,
                                    end = absEndY,
                                    charData = col.rawText,
                                    verticalGlyphMode = col.glyphMode,
                                    verticalDisplayChar = col.displayText,
                                )
                            )
                        }
                    }

                    VerticalSegmentKind.INDENT,
                    VerticalSegmentKind.TEXT -> {
                        textLine.addColumn(
                            TextColumn(
                                start = absStartY,
                                end = absEndY,
                                charData = col.rawText,
                                isParagraphIndent = col.kind == VerticalSegmentKind.INDENT,
                                verticalGlyphMode = col.glyphMode,
                                verticalDisplayChar = col.displayText,
                                tateChuYokoIndex = col.tateChuYokoIndex,
                                tateChuYokoCount = col.tateChuYokoCount,
                            )
                        )
                    }
                }
            }
            textLine.lineTop = if (minColTop.isFinite()) minColTop else topY
            textLine.lineBottom = if (maxColBottom.isFinite()) maxColBottom else topY
            textLine.lineBase = textLine.lineBottom - fm.descent

            calcTextLinePosition(textLine)
            recordParagraphLine(textLine)
            stringBuilder.append(bl.text)
            pendingTextPage.addLine(textLine)
            currentHalfHasLines = true
            curX -= stepX
        }
        curX -= maxOf(0f, lineWidth * metrics.paragraphSpacing / 10f)
    }

    private suspend fun layoutImage(
        src: String,
        imageStyle: String?,
        size: Size,
        click: String?,
        isTitle: Boolean = false,
    ) {
        if (size.width <= 0 || size.height <= 0) return
        val styleUpper = imageStyle?.uppercase()
        if (styleUpper == Book.imgStyleSingle && currentHalfHasLines) {
            advanceHalfOrPage()
        }
        val availW = currentBounds.width.coerceAtLeast(1f)
        val availH = currentBounds.height.coerceAtLeast(1f)
        val fillWidth = styleUpper == Book.imgStyleSingle || styleUpper == Book.imgStyleFull
        val (drawW, drawH) = VerticalPageFlowGeometry.fitImageDimensions(
            srcWidth = size.width,
            srcHeight = size.height,
            availW = availW,
            availH = availH,
            fillWidth = fillWidth,
        )
        if (drawW <= 0f || drawH <= 0f) return
        if (currentHalfHasLines && curX - drawW < currentBounds.leftEdge - 0.5f) {
            advanceHalfOrPage()
        }

        val textLine = TextLine(
            isTitle = isTitle,
            isImage = true,
            reviewTitleOffset = reviewTitleOffset,
            isVertical = true,
        )
        textLine.text = " "
        val centeredHoriz = styleUpper == Book.imgStyleSingle || drawW >= availW * 0.85f
        if (centeredHoriz) {
            val leftPad = ((availW - drawW) / 2f).coerceAtLeast(0f)
            textLine.lineLeft = currentBounds.leftEdge + leftPad
            textLine.lineRight = textLine.lineLeft + drawW
        } else {
            textLine.lineRight = curX
            textLine.lineLeft = curX - drawW
        }
        textLine.lineCenterX = (textLine.lineLeft + textLine.lineRight) / 2f
        textLine.isRightHalfLine = currentBounds.isRightHalf
        textLine.isLeftLine = !currentBounds.isRightHalf

        val topY = currentBounds.top + ((availH - drawH) / 2f).coerceAtLeast(0f)
        val bottomY = topY + drawH
        textLine.lineTop = topY
        textLine.lineBottom = bottomY
        textLine.lineBase = bottomY
        textLine.addColumn(ImageColumn(start = topY, end = bottomY, src = src, click = click))

        calcTextLinePosition(textLine)
        recordParagraphLine(textLine)
        stringBuilder.append(" ")
        pendingTextPage.addLine(textLine)
        currentHalfHasLines = true
        val contentLineW = measurerContentWidth()
        curX = textLine.lineLeft - maxOf(0f, contentLineW * metrics.paragraphSpacing / 10f)
    }

    private fun centerTitleHorizontallyOnEmptyPage() {
        val lines = pendingTextPage.lines
        if (lines.isEmpty()) return
        val maxRight = lines.maxOf { it.lineRight }
        val minLeft = lines.minOf { it.lineLeft }
        val span = maxRight - minLeft
        val avail = currentBounds.width
        if (span > 0f && span < avail) {
            val targetRight = currentBounds.rightEdge - (avail - span) / 2f
            val shift = maxRight - targetRight
            if (shift != 0f) {
                lines.forEach {
                    it.lineLeft -= shift
                    it.lineRight -= shift
                    it.lineCenterX -= shift
                }
                curX -= shift
            }
        }
    }

    private suspend fun advanceHalfOrPage() {
        val page = pendingTextPage
        if (metrics.doublePage && isRightHalf) {
            page.verticalRightHalfLineSize = page.lineSize
            page.leftLineSize = page.lineSize
            isRightHalf = false
            currentBounds = computeBounds(isRightHalf = false)
            curX = currentBounds.rightEdge
            currentHalfHasLines = false
        } else {
            if (page.verticalRightHalfLineSize == 0) {
                page.verticalRightHalfLineSize = page.lineSize
            }
            if (page.leftLineSize == 0) {
                page.leftLineSize = page.lineSize
            }
            page.height = metrics.viewHeight.toFloat().coerceAtLeast(1f)
            page.text = stringBuilder.toString()
            currentCoroutineContext().ensureActive()
            publishPage(page)
            pendingTextPage = newVerticalTextPage()
            stringBuilder.clear()
            isRightHalf = metrics.doublePage
            currentBounds = computeBounds(isRightHalf)
            curX = currentBounds.rightEdge
            currentHalfHasLines = false
        }
    }

    private fun publishPage(textPage: TextPage) {
        textPage.index = textPages.size
        textPage.chapterIndex = bookChapter.index
        textPage.chapterSize = textChapter.chaptersSize
        textPage.title = displayTitle
        textPage.doublePage = metrics.doublePage
        textPage.isVertical = true
        textPage.paddingTop = metrics.paddingTop
        textPage.isCompleted = true
        textPage.textChapter = textChapter
        justifyLinesHorizontal(textPage, metrics)
        textPage.upRenderHeight()
        textPages.add(textPage)
        if (ChapterProvider.hasReviewCountProvider(bookChapter.index)) {
            ChapterProvider.refreshReviewColumns(textPage, bookChapter.index)
        }
        host.channel.trySend(textPage)
        try {
            host.listenerProvider()?.onLayoutPageCompleted(textPages.lastIndex, textPage)
        } catch (e: Exception) {
            e.printStackTrace()
            AppLog.put("调用布局进度监听回调出错\n${e.localizedMessage}", e)
        }
    }

    private fun newVerticalTextPage(): TextPage {
        return TextPage().apply {
            isVertical = true
            doublePage = metrics.doublePage
        }
    }

    private fun computeBounds(isRightHalf: Boolean): VerticalHalfBounds {
        return VerticalPageFlowGeometry.computeBounds(
            viewWidth = metrics.viewWidth,
            viewHeight = metrics.viewHeight,
            paddingLeft = metrics.paddingLeft,
            paddingTop = metrics.paddingTop,
            paddingRight = metrics.paddingRight,
            paddingBottom = metrics.paddingBottom,
            doublePage = metrics.doublePage,
            isRightHalf = isRightHalf,
        )
    }

    private fun calcTextLinePosition(textLine: TextLine) {
        val lastLine = pendingTextPage.lines.lastOrNull { it.paragraphNum > 0 }
            ?: textPages.lastOrNull()?.lines?.lastOrNull { it.paragraphNum > 0 }
        val paragraphNum = when {
            lastLine == null -> 1
            lastLine.isParagraphEnd -> lastLine.paragraphNum + 1
            else -> lastLine.paragraphNum
        }
        textLine.paragraphNum = paragraphNum
        textLine.chapterPosition = (textPages.lastOrNull()?.lines?.lastOrNull()?.run {
            chapterPosition + charSize + if (isParagraphEnd) 1 else 0
        } ?: 0) + stringBuilder.length
        textLine.pagePosition = stringBuilder.length
    }

    private fun recordParagraphLine(line: TextLine) {
        var position = line.chapterPosition
        var textStart = position
        val text = StringBuilder()
        fun flushText() {
            paragraphItems.appendText(text.toString(), textStart)
            text.setLength(0)
        }
        for (column in line.columns) {
            when (column) {
                is TextBaseColumn -> {
                    text.append(column.charData)
                    position += column.charData.length
                }
                is ImageColumn -> {
                    flushText()
                    paragraphItems.appendImage(column.src, column.click, position)
                    position++
                    textStart = position
                }
            }
        }
        flushText()
    }

    private fun measurerContentWidth(): Float {
        val fm = ChapterProvider.verticalContentPaint.fontMetrics
        return max(ChapterProvider.verticalContentPaint.textSize, fm.descent - fm.ascent)
    }

    private fun createMeasurer(paint: TextPaint): VerticalTextMeasurer {
        val fm = paint.fontMetrics
        val boxWidth = max(paint.textSize, fm.descent - fm.ascent).coerceAtLeast(1f)
        val letterExtra = ReadBookConfig.letterSpacing * paint.textSize
        val cellH = max(paint.textSize * 0.65f, paint.textSize + letterExtra).coerceAtLeast(1f)
        return object : VerticalTextMeasurer {
            override val textSize: Float = paint.textSize.coerceAtLeast(1f)
            override val lineWidth: Float = boxWidth
            override val cellHeight: Float = cellH

            override fun measureRotatedAdvance(text: String): Float {
                val measured = paint.measureText(text)
                return max(textSize * 0.3f, measured + letterExtra * 0.5f)
            }

            override fun resolveGlyph(raw: String, modeHint: VerticalGlyphMode?): ResolvedVerticalGlyph {
                return VerticalGlyphRules.resolveGlyph(
                    raw = raw,
                    modeHint = modeHint,
                    supportsVert = { ChapterProvider.supportsVerticalFeature(paint, it) },
                    hasGlyph = { ChapterProvider.hasVerticalGlyph(paint, it) },
                )
            }
        }
    }

    companion object {

        internal fun currentMetrics(): VerticalLayoutMetrics {
            return VerticalLayoutMetrics(
                viewWidth = ChapterProvider.viewWidth,
                viewHeight = ChapterProvider.viewHeight,
                paddingLeft = ChapterProvider.paddingLeft,
                paddingTop = ChapterProvider.paddingTop,
                paddingRight = ChapterProvider.paddingRight,
                paddingBottom = ChapterProvider.paddingBottom,
                doublePage = ChapterProvider.doublePage,
                lineSpacingExtra = ChapterProvider.lineSpacingExtra,
                titleLineSpacingExtra = ChapterProvider.titleLineSpacingExtra,
                paragraphSpacing = ChapterProvider.paragraphSpacing,
                titleTopSpacing = ChapterProvider.titleTopSpacing,
                titleBottomSpacing = ChapterProvider.titleBottomSpacing,
                titleNumberSpacing = ReadBookConfig.titleNumberSpacing.dpToPx(),
                textBottomJustify = ReadBookConfig.textBottomJustify,
                textFullJustify = ReadBookConfig.textFullJustify,
                paragraphIndent = ReadBookConfig.paragraphIndent,
                titleMode = ReadBookConfig.titleMode,
            )
        }

        fun justifyLinesHorizontal(page: TextPage) {
            justifyLinesHorizontal(
                page = page,
                metrics = VerticalLayoutMetrics(
                    viewWidth = ChapterProvider.viewWidth,
                    viewHeight = ChapterProvider.viewHeight,
                    paddingLeft = ChapterProvider.paddingLeft,
                    paddingTop = ChapterProvider.paddingTop,
                    paddingRight = ChapterProvider.paddingRight,
                    paddingBottom = ChapterProvider.paddingBottom,
                    doublePage = page.doublePage,
                    lineSpacingExtra = ChapterProvider.lineSpacingExtra,
                    titleLineSpacingExtra = ChapterProvider.titleLineSpacingExtra,
                    paragraphSpacing = ChapterProvider.paragraphSpacing,
                    titleTopSpacing = ChapterProvider.titleTopSpacing,
                    titleBottomSpacing = ChapterProvider.titleBottomSpacing,
                    titleNumberSpacing = 0,
                    textBottomJustify = ReadBookConfig.textBottomJustify,
                    textFullJustify = ReadBookConfig.textFullJustify,
                    paragraphIndent = "",
                    titleMode = ReadBookConfig.titleMode,
                )
            )
        }

        internal fun justifyLinesHorizontal(page: TextPage, metrics: VerticalLayoutMetrics) {
            if (!metrics.textBottomJustify) return
            val lines = page.lines
            if (lines.size <= 1) return
            val rightCount = page.verticalRightHalfLineSize.takeIf { it > 0 }?.coerceAtMost(lines.size)
                ?: lines.size
            val rightSliceLeftEdge = if (page.doublePage) {
                metrics.viewWidth / 2f + metrics.paddingLeft
            } else {
                metrics.paddingLeft.toFloat()
            }
            justifyHalfSlice(lines.subList(0, rightCount), rightSliceLeftEdge)
            if (page.doublePage && rightCount < lines.size) {
                justifyHalfSlice(
                    lines.subList(rightCount, lines.size),
                    metrics.paddingLeft.toFloat(),
                )
            }
        }

        internal fun justifyHalfSlice(slice: List<TextLine>, leftEdge: Float) {
            if (slice.size <= 1) return
            val lastLine = slice.last()
            if (lastLine.isImage) return
            val remaining = lastLine.lineLeft - leftEdge
            if (remaining <= 0f || remaining >= lastLine.verticalWidth) return
            val step = remaining / (slice.size - 1)
            for (i in 1 until slice.size) {
                val shift = step * i
                val line = slice[i]
                line.lineLeft -= shift
                line.lineRight -= shift
                line.lineCenterX -= shift
            }
        }
    }
}
