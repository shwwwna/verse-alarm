package com.bysnstudio.versealarm.puzzle

import java.text.Normalizer

// Ported from js/memory.js in Verses, with its tests.

// Words keep inner apostrophes and hyphens ("LORD'S", "burnt-offering"); everything else is a gap.
private val WORD = Regex("""[\p{L}\p{N}]+(?:['’-][\p{L}\p{N}]+)*""")
private val MARKS = Regex("""\p{M}""")

/** Ignores case and accents. */
fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").lowercase()

data class Token(val text: String, val isWord: Boolean)

/** Splits text into words and the gaps between them. Joined back together they give the same text. */
fun tokenize(text: String): List<Token> = buildList {
    var last = 0
    for (m in WORD.findAll(text)) {
        if (m.range.first > last) add(Token(text.substring(last, m.range.first), false))
        add(Token(m.value, true))
        last = m.range.last + 1
    }
    if (last < text.length) add(Token(text.substring(last), false))
}
