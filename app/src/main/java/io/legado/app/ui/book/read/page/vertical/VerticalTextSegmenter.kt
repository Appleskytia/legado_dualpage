package io.legado.app.ui.book.read.page.vertical

import io.legado.app.ui.book.read.page.provider.ChapterProvider

enum class VerticalSegmentKind {
    TEXT,
    INDENT,
    IMAGE_PLACEHOLDER,
    REVIEW_PLACEHOLDER,
}

/**
 * 不可改變原文字元索引的切分片段；兩位數縱中橫會拆成兩個共享直行格位的相鄰片段，
 * 以維持 columnIndex 與 charOffset 的 1:1 對應。
 */
data class VerticalSegment(
    val rawText: String,
    val kind: VerticalSegmentKind,
    val modeHint: VerticalGlyphMode? = null,
    val tateChuYokoIndex: Int = 0,
    val tateChuYokoCount: Int = 0,
)

object VerticalTextSegmenter {

    fun segment(
        text: String,
        indentLength: Int = 0,
        imagePlaceholderChar: Char = ChapterProvider.srcReplaceChar,
        reviewPlaceholderChar: Char = ChapterProvider.reviewChar,
    ): List<VerticalSegment> {
        if (text.isEmpty()) return emptyList()
        val effectiveIndent = indentLength.coerceIn(0, text.length)
        val result = ArrayList<VerticalSegment>(text.length)
        var i = 0
        while (i < text.length) {
            if (i < effectiveIndent) {
                val end = nextClusterEnd(text, i)
                result.add(
                    VerticalSegment(
                        rawText = text.substring(i, end),
                        kind = VerticalSegmentKind.INDENT,
                        modeHint = VerticalGlyphMode.UPRIGHT,
                    )
                )
                i = end
                continue
            }
            val ch = text[i]
            if (ch == imagePlaceholderChar) {
                result.add(
                    VerticalSegment(
                        rawText = text.substring(i, i + 1),
                        kind = VerticalSegmentKind.IMAGE_PLACEHOLDER,
                    )
                )
                i++
                continue
            }
            if (ch == reviewPlaceholderChar) {
                result.add(
                    VerticalSegment(
                        rawText = text.substring(i, i + 1),
                        kind = VerticalSegmentKind.REVIEW_PLACEHOLDER,
                    )
                )
                i++
                continue
            }
            if (ch in '0'..'9') {
                var endDigit = i + 1
                while (endDigit < text.length && text[endDigit] in '0'..'9') {
                    endDigit++
                }
                val digitLen = endDigit - i
                val prev = if (i > effectiveIndent) text[i - 1] else null
                val next = if (endDigit < text.length) text[endDigit] else null
                val touchesLatinOrDecimal =
                    (prev != null && (isAsciiOrExtendedLatin(prev) || prev == '.')) ||
                        (next != null && (isAsciiOrExtendedLatin(next) ||
                            (next == '.' && endDigit + 1 < text.length && text[endDigit + 1] in '0'..'9')))
                if (digitLen in 1..2 && !touchesLatinOrDecimal) {
                    for (k in 0 until digitLen) {
                        result.add(
                            VerticalSegment(
                                rawText = text.substring(i + k, i + k + 1),
                                kind = VerticalSegmentKind.TEXT,
                                modeHint = VerticalGlyphMode.TATE_CHU_YOKO,
                                tateChuYokoIndex = k,
                                tateChuYokoCount = digitLen,
                            )
                        )
                    }
                } else {
                    for (k in i until endDigit) {
                        result.add(
                            VerticalSegment(
                                rawText = text.substring(k, k + 1),
                                kind = VerticalSegmentKind.TEXT,
                                modeHint = VerticalGlyphMode.ROTATED_90_CW,
                            )
                        )
                    }
                }
                i = endDigit
                continue
            }
            val end = nextClusterEnd(text, i)
            result.add(
                VerticalSegment(
                    rawText = text.substring(i, end),
                    kind = VerticalSegmentKind.TEXT,
                )
            )
            i = end
        }
        return result
    }

    private fun isAsciiOrExtendedLatin(ch: Char): Boolean {
        return ch in 'A'..'Z' || ch in 'a'..'z' || ch.code in 0x00C0..0x024F
    }

    private fun nextClusterEnd(text: String, start: Int): Int {
        if (start >= text.length) return text.length
        var index = start + Character.charCount(Character.codePointAt(text, start))
        while (index < text.length) {
            val cp = Character.codePointAt(text, index)
            if (cp == 0x200D) {
                // ZWJ keeps the following emoji in the same cluster.
                index += Character.charCount(cp)
                if (index < text.length) {
                    index += Character.charCount(Character.codePointAt(text, index))
                }
                continue
            }
            val type = Character.getType(cp)
            val isCombining = type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt() ||
                cp in 0xFE00..0xFE0F ||
                cp in 0xE0100..0xE01EF
            if (!isCombining) break
            index += Character.charCount(cp)
        }
        return index
    }
}
