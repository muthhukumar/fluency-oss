package com.muthukumar.fluency.domain

/** Text helpers for exercises. Pure functions so they can be unit-tested. */
object TextKit {
    const val GAP = "___"

    /**
     * Replaces the first whole-word occurrence of [word] in [sentence] with a gap.
     * Returns null when the exact form isn't there (e.g. "decided" for "decide"), because
     * the options would no longer fit the gap.
     */
    fun gap(sentence: String, word: String): String? {
        val re = Regex("(?<![A-Za-z'])${Regex.escape(word)}(?![A-Za-z'])", RegexOption.IGNORE_CASE)
        val m = re.find(sentence) ?: return null
        return sentence.substring(0, m.range.first) + GAP + sentence.substring(m.range.last + 1)
    }

    /** Lower-case words without punctuation: "Don't stop!" → [don't, stop]. */
    fun words(text: String): List<String> =
        Regex("[A-Za-z0-9']+").findAll(text.replace('’', '\'')).map { it.value.lowercase().trim('\'') }
            .filter { it.isNotEmpty() }.toList()

    /** Tiles for the sentence builder: the sentence split on spaces, punctuation kept. */
    fun tiles(sentence: String): List<String> = sentence.trim().split(Regex("\\s+"))

    /**
     * Which words of [target] were heard in [heard], aligned in order (longest common
     * subsequence), so one misrecognised word doesn't fail the whole sentence.
     */
    fun matchSpoken(target: String, heard: String): List<Boolean> {
        val t = words(target).map(::normalizeSpoken)
        val h = words(heard).map(::normalizeSpoken)
        val dp = Array(t.size + 1) { IntArray(h.size + 1) }
        for (i in t.indices.reversed()) for (j in h.indices.reversed()) {
            dp[i][j] = if (t[i] == h[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
        }
        val hit = BooleanArray(t.size)
        var i = 0
        var j = 0
        while (i < t.size && j < h.size) {
            when {
                t[i] == h[j] -> { hit[i] = true; i++; j++ }
                dp[i + 1][j] >= dp[i][j + 1] -> i++
                else -> j++
            }
        }
        return hit.toList()
    }

    private val NUMBERS = mapOf(
        "0" to "zero", "1" to "one", "2" to "two", "3" to "three", "4" to "four", "5" to "five",
        "6" to "six", "7" to "seven", "8" to "eight", "9" to "nine", "10" to "ten",
    )

    private fun normalizeSpoken(w: String): String {
        val n = NUMBERS[w] ?: w
        return when (n) {
            "ok", "okay" -> "okay"
            "mr" -> "mister"
            "mrs" -> "missus"
            else -> n
        }
    }

    /** Spelling check ignoring case and surrounding spaces. */
    fun sameSpelling(a: String, b: String) = a.trim().equals(b.trim(), ignoreCase = true)

    /** Short, display-friendly definition: first clause, capitalised. */
    fun shortDefinition(def: String, max: Int = 90): String {
        var d = def.substringBefore(";").trim()
        if (d.length > max) d = d.take(max).substringBeforeLast(' ') + "…"
        return d.replaceFirstChar { it.uppercase() }
    }
}
