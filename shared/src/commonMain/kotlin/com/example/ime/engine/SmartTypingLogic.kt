package com.example.ime.engine

object SmartTypingLogic {

    val PERIOD_LONG_PRESS_MARKS = listOf(",", "?", "!", ":", ";", "-", "@", "/", "#")
    val PUNCTUATION_STRIP_PRECEDING_SPACE = setOf(',', '.', '!', '?', ':', ';')

    fun extractTrailingWordToken(beforeCursor: String): String {
        if (beforeCursor.isEmpty()) return ""
        var i = beforeCursor.length - 1
        while (i >= 0) {
            val ch = beforeCursor[i]
            if (ch.isLetter() || ch == '\'' || ch == '’' || ch == '-') {
                i--
            } else {
                break
            }
        }
        return beforeCursor.substring(i + 1)
    }

    fun extractPreviousWord(beforeCursor: String): String? {
        val current = extractTrailingWordToken(beforeCursor)
        val trimmed = beforeCursor.dropLast(current.length).trimEnd()
        if (trimmed.isEmpty()) return null
        val prev = extractTrailingWordToken(trimmed)
        return prev.takeIf { it.isNotBlank() }
    }

    fun extractPreviousTwoWords(beforeCursor: String): Pair<String, String>? {
        val current = extractTrailingWordToken(beforeCursor)
        val afterCurrent = beforeCursor.dropLast(current.length).trimEnd()
        if (afterCurrent.isEmpty()) return null
        val w2 = extractTrailingWordToken(afterCurrent)
        if (w2.isBlank()) return null
        val afterW2 = afterCurrent.dropLast(w2.length).trimEnd()
        if (afterW2.isEmpty()) return null
        val w1 = extractTrailingWordToken(afterW2)
        if (w1.isBlank()) return null
        return w1 to w2
    }

    /**
     * Strips a single trailing space before punctuation `, . ! ? : ;` while preserving ellipses
     * (`...`) and decimal values (`3.14`).
     * Returns (deleteBeforeCursorCount, textToCommit).
     */
    fun applySmartPunctuation(beforeCursor: String, rawChar: String): Pair<Int, String> {
        if (rawChar.length != 1) return 0 to rawChar
        val ch = rawChar[0]
        if (ch !in PUNCTUATION_STRIP_PRECEDING_SPACE) return 0 to rawChar
        val shouldStripSingleSpace = beforeCursor.length >= 2 &&
            beforeCursor.endsWith(" ") &&
            !beforeCursor[beforeCursor.length - 2].isWhitespace()
        return if (shouldStripSingleSpace) 1 to rawChar else 0 to rawChar
    }

    fun shouldDoubleSpaceBecomePeriod(
        beforeCursor: String,
        lastSpaceUptimeMs: Long,
        nowMs: Long
    ): Boolean {
        if (lastSpaceUptimeMs <= 0L) return false
        val delta = nowMs - lastSpaceUptimeMs
        if (delta !in 1L..480L) return false
        if (beforeCursor.length < 2 || !beforeCursor.endsWith(" ")) return false
        val beforeSpace = beforeCursor[beforeCursor.length - 2]
        return beforeSpace.isLetterOrDigit() || beforeSpace == ')' || beforeSpace == '"'
    }

    fun shouldAutoCapitalize(beforeCursor: String): Boolean {
        val trimmed = beforeCursor.trimEnd()
        if (trimmed.isEmpty()) return true
        val last = trimmed.last()
        return last == '.' || last == '!' || last == '?' || beforeCursor.endsWith("\n")
    }

    /**
     * Computes exact character length to delete from the end of [beforeCursor]
     * when swiping left from Backspace to delete [wordCount] whole words.
     */
    fun computeWordDeleteLength(beforeCursor: String, wordCount: Int): Int {
        if (beforeCursor.isEmpty() || wordCount <= 0) return 0
        var idx = beforeCursor.length - 1
        var deletedWords = 0
        while (idx >= 0 && deletedWords < wordCount) {
            while (idx >= 0 && (beforeCursor[idx] == ' ' || beforeCursor[idx] == '\t')) {
                idx--
            }
            if (idx < 0) break
            if (beforeCursor[idx] == '\n') {
                idx--
                deletedWords++
                continue
            }
            val ch = beforeCursor[idx]
            if (ch.isLetterOrDigit() || ch == '\'' || ch == '’' || ch == '-') {
                while (idx >= 0) {
                    val cur = beforeCursor[idx]
                    if (cur.isLetterOrDigit() || cur == '\'' || cur == '’' || cur == '-') {
                        idx--
                    } else {
                        break
                    }
                }
            } else {
                while (idx >= 0 && !beforeCursor[idx].isWhitespace() && !beforeCursor[idx].isLetterOrDigit()) {
                    idx--
                }
            }
            deletedWords++
        }
        return (beforeCursor.length - 1 - idx).coerceIn(0, beforeCursor.length)
    }
}
