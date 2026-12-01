package com.muthukumar.fluency.data

/** A word from the graded learning list, with its most common meaning. */
data class Word(
    val id: Int,
    val word: String,
    val ipa: String?,
    val ipaGb: String?,
    val level: Int,
    val pos: String,
    val definition: String,
    val example: String,
    /** Natural example sentences (Tatoeba), shortest-first. */
    val sentences: List<String>,
)

/** One meaning of a dictionary word. */
data class Sense(
    val pos: String,
    val definition: String,
    val examples: List<String>,
    val synonyms: List<String>,
    val antonyms: List<String>,
)

/** Full dictionary entry: every meaning, plus learning data when the word is on the list. */
data class Entry(
    val id: Int,
    val word: String,
    val ipa: String?,
    val ipaGb: String?,
    val level: Int?,
    val senses: List<Sense>,
    val sentences: List<String>,
)

/** A search hit in the dictionary. */
data class EntryHit(val id: Int, val word: String, val pos: String, val definition: String, val level: Int?)

enum class PhraseKind { IDIOM, PHRASAL }

data class Phrase(val id: Int, val kind: PhraseKind, val phrase: String, val meaning: String, val example: String)

data class GrammarItem(
    val id: Int,
    val topic: String,
    /** Sentence with a `___` gap. */
    val prompt: String,
    val answer: String,
    val options: List<String>,
    val explain: String,
)

data class Tip(val title: String, val body: String)

data class Sentence(val id: Int, val text: String, val difficulty: Int)

/** Learning levels, matching the `level` column built by tools/build_english_db.py. */
enum class Level(val number: Int, val title: String, val blurb: String) {
    FOUNDATION(1, "Foundation", "Everyday words you hear all the time"),
    INTERMEDIATE(2, "Intermediate", "Common words for confident conversation"),
    UPPER(3, "Upper-intermediate", "Richer words for work, news and books"),
    ADVANCED(4, "Advanced", "Precise, less common words that impress");

    companion object {
        fun of(n: Int) = entries.firstOrNull { it.number == n } ?: INTERMEDIATE
    }
}
