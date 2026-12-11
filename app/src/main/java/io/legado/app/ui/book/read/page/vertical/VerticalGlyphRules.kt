package io.legado.app.ui.book.read.page.vertical

enum class VerticalGlyphMode {
    UPRIGHT,
    ROTATED_90_CW,
    TATE_CHU_YOKO,
    PUNCTUATION_VERTICAL,
}

data class ResolvedVerticalGlyph(
    val displayText: String,
    val mode: VerticalGlyphMode,
)

/**
 * 中文直排字形與標點轉換規則（純函式，無 Android View 耦合）。
 */
object VerticalGlyphRules {

    /**
     * 當字體不支援 OpenType `vert` 時的 Unicode 直排呈現形式映射表。
     */
    val VERTICAL_PUNCTUATION_MAP: Map<Char, String> = mapOf(
        '「' to "\uFE41", // ﹁
        '」' to "\uFE42", // ﹂
        '『' to "\uFE43", // ﹃
        '』' to "\uFE44", // ﹄
        '（' to "\uFE35", // ︵
        '）' to "\uFE36", // ︶
        '(' to "\uFE35",
        ')' to "\uFE36",
        '｛' to "\uFE37", // ︷
        '｝' to "\uFE38", // ︸
        '{' to "\uFE37",
        '}' to "\uFE38",
        '〔' to "\uFE39", // ︹
        '〕' to "\uFE3A", // ︺
        '【' to "\uFE3B", // ︻
        '】' to "\uFE3C", // ︼
        '[' to "\uFE47", // ﹇
        ']' to "\uFE48", // ﹈
        '《' to "\uFE3D", // ︽
        '》' to "\uFE3E", // ︾
        '〈' to "\uFE3F", // ︿
        '〉' to "\uFE40", // ﹀
        '—' to "\uFE31", // ︱
        '–' to "\uFE32", // ︲
        '…' to "\uFE19", // ︙
        '⋯' to "\uFE19", // ︙
        '﹏' to "\uFE34", // ︴
        '，' to "\uFE10", // ︐
        '、' to "\uFE11", // ︑
        '。' to "\uFE12", // ︒
    )

    /** 優先依賴 OpenType `vert`、不支援時映射或旋轉的符號 */
    private const val VERT_REQUIRED_BRACKETS_AND_DASHES =
        "「」『』（）｛｝〔〕【】《》〈〉—–…⋯﹏～~"

    /** 頓號/逗號/句號：優先 `vert`，無 `vert` 時嘗試 `︐︑︒`，仍無則正立微調 */
    private const val CORNER_PUNCTUATION = "，、。"

    /** 不可置於直行頂端的避頭禁則標點 */
    const val LINE_START_FORBIDDEN =
        "。，、；：？！）」』】》〉〕｝”’・…⋯—–～~.,;:?!)]}" +
            "\uFE35\uFE36\uFE41\uFE42\uFE43\uFE44\uFE3B\uFE3C\uFE3D\uFE3E\uFE3F\uFE40" +
            "\uFE39\uFE3A\uFE37\uFE38\uFE10\uFE11\uFE12\uFE13\uFE14\uFE15\uFE16\uFE19\uFE31\uFE32"

    /** 不可孤立懸於直行底端的避尾禁則標點 */
    const val LINE_END_FORBIDDEN =
        "（「『【《〈〔｛“‘([{\uFE35\uFE41\uFE43\uFE3B\uFE3D\uFE3F\uFE39\uFE37"

    private const val ASCII_SYMBOLS_ROTATED =
        "-+=/\\|<>~*_:;,.!?'\"@#$%^&`"

    fun isLineStartForbidden(text: String): Boolean {
        return text.length == 1 && LINE_START_FORBIDDEN.indexOf(text[0]) >= 0
    }

    fun isLineEndForbidden(text: String): Boolean {
        return text.length == 1 && LINE_END_FORBIDDEN.indexOf(text[0]) >= 0
    }

    fun isCornerPunctuation(text: String): Boolean {
        return text.length == 1 && CORNER_PUNCTUATION.indexOf(text[0]) >= 0
    }

    fun isLatinOrRotatedAscii(ch: Char): Boolean {
        return ch in 'A'..'Z' ||
            ch in 'a'..'z' ||
            ch in '0'..'9' ||
            ch.code in 0x00C0..0x024F ||
            ASCII_SYMBOLS_ROTATED.indexOf(ch) >= 0
    }

    fun resolveGlyph(
        raw: String,
        modeHint: VerticalGlyphMode? = null,
        supportsVert: (String) -> Boolean,
        hasGlyph: (String) -> Boolean,
    ): ResolvedVerticalGlyph {
        if (raw.isEmpty()) {
            return ResolvedVerticalGlyph(raw, VerticalGlyphMode.UPRIGHT)
        }
        if (modeHint == VerticalGlyphMode.TATE_CHU_YOKO) {
            return ResolvedVerticalGlyph(raw, VerticalGlyphMode.TATE_CHU_YOKO)
        }
        if (modeHint == VerticalGlyphMode.ROTATED_90_CW) {
            return ResolvedVerticalGlyph(raw, VerticalGlyphMode.ROTATED_90_CW)
        }
        if (raw.length == 1) {
            val ch = raw[0]
            when {
                ch == '(' || ch == ')' || ch == '[' || ch == ']' || ch == '{' || ch == '}' -> {
                    val mapped = VERTICAL_PUNCTUATION_MAP[ch]
                    if (mapped != null && hasGlyph(mapped)) {
                        return ResolvedVerticalGlyph(mapped, VerticalGlyphMode.PUNCTUATION_VERTICAL)
                    }
                    return ResolvedVerticalGlyph(raw, VerticalGlyphMode.ROTATED_90_CW)
                }

                VERT_REQUIRED_BRACKETS_AND_DASHES.indexOf(ch) >= 0 -> {
                    if (supportsVert(raw)) {
                        return ResolvedVerticalGlyph(raw, VerticalGlyphMode.UPRIGHT)
                    }
                    val mapped = VERTICAL_PUNCTUATION_MAP[ch]
                    if (mapped != null && hasGlyph(mapped)) {
                        return ResolvedVerticalGlyph(mapped, VerticalGlyphMode.PUNCTUATION_VERTICAL)
                    }
                    return ResolvedVerticalGlyph(raw, VerticalGlyphMode.ROTATED_90_CW)
                }

                CORNER_PUNCTUATION.indexOf(ch) >= 0 -> {
                    if (supportsVert(raw)) {
                        return ResolvedVerticalGlyph(raw, VerticalGlyphMode.UPRIGHT)
                    }
                    val mapped = VERTICAL_PUNCTUATION_MAP[ch]
                    if (mapped != null && hasGlyph(mapped)) {
                        return ResolvedVerticalGlyph(mapped, VerticalGlyphMode.PUNCTUATION_VERTICAL)
                    }
                    return ResolvedVerticalGlyph(raw, VerticalGlyphMode.UPRIGHT)
                }

                ch == '“' || ch == '”' || ch == '‘' || ch == '’' -> {
                    return if (supportsVert(raw)) {
                        ResolvedVerticalGlyph(raw, VerticalGlyphMode.UPRIGHT)
                    } else {
                        ResolvedVerticalGlyph(raw, VerticalGlyphMode.ROTATED_90_CW)
                    }
                }

                isLatinOrRotatedAscii(ch) -> {
                    return ResolvedVerticalGlyph(raw, VerticalGlyphMode.ROTATED_90_CW)
                }
            }
        } else if (raw.all { isLatinOrRotatedAscii(it) }) {
            return ResolvedVerticalGlyph(raw, VerticalGlyphMode.ROTATED_90_CW)
        }
        return ResolvedVerticalGlyph(raw, VerticalGlyphMode.UPRIGHT)
    }
}
