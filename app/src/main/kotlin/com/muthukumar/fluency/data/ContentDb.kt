package com.muthukumar.fluency.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import java.io.File

/**
 * The bundled, read-only English content (dictionary, learning words, sentences,
 * lessons). Shipped as `assets/english.db` and copied to app storage on first use or
 * after an app update, so it works completely offline.
 */
class ContentDb private constructor(private val db: SQLiteDatabase) {

    // ------------------------------------------------------------------ learning words

    fun word(id: Int): Word? = db.rawQuery("$WORD_SELECT WHERE l.word_id = ?", arrayOf(id.toString())).use { c ->
        if (c.moveToFirst()) c.toWord() else null
    }

    fun words(ids: Collection<Int>): List<Word> {
        if (ids.isEmpty()) return emptyList()
        val byId = ids.chunked(500).flatMap { chunk ->
            db.rawQuery("$WORD_SELECT WHERE l.word_id IN (${chunk.joinToString(",")})", null).use { it.all { toWord() } }
        }.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    /** Next unseen words at [level], most frequent first. */
    fun newWords(level: Int, exclude: Set<Int>, count: Int): List<Word> {
        val out = ArrayList<Word>(count)
        var offset = 0
        while (out.size < count) {
            val page = db.rawQuery(
                "$WORD_SELECT WHERE l.level = ? ORDER BY l.rank LIMIT 200 OFFSET ?",
                arrayOf(level.toString(), offset.toString()),
            ).use { it.all { toWord() } }
            if (page.isEmpty()) break
            page.filterTo(out) { it.id !in exclude && out.size < count }
            offset += page.size
        }
        // Finished a level: carry on with the next one.
        if (out.size < count && level < Level.ADVANCED.number) {
            out += newWords(level + 1, exclude + out.map { it.id }, count - out.size)
        }
        return out
    }

    /** Random words with the same part of speech, used as wrong answers. */
    fun distractors(word: Word, count: Int): List<Word> =
        db.rawQuery(
            "$WORD_SELECT WHERE l.pos = ? AND l.level BETWEEN ? AND ? AND l.word_id != ? ORDER BY RANDOM() LIMIT ?",
            arrayOf(word.pos, (word.level - 1).toString(), (word.level + 1).toString(), word.id.toString(), (count * 2).toString()),
        ).use { it.all { toWord() } }
            .distinctBy { it.definition }
            .filter { !it.word.equals(word.word, true) && it.definition != word.definition }
            .take(count)

    fun randomWords(level: Int, count: Int, minLen: Int = 0, maxLen: Int = 99): List<Word> =
        db.rawQuery(
            "$WORD_SELECT WHERE l.level = ? AND length(w.word) BETWEEN ? AND ? ORDER BY RANDOM() LIMIT ?",
            arrayOf(level.toString(), minLen.toString(), maxLen.toString(), count.toString()),
        ).use { it.all { toWord() } }

    /** A stable word for each day, from the intermediate-to-advanced range. */
    fun wordOfTheDay(epochDay: Long): Word? {
        val n = db.rawQuery("SELECT COUNT(*) FROM learn WHERE level IN (2, 3) AND sentences != ''", null)
            .use { it.moveToFirst(); it.getInt(0) }
        if (n == 0) return null
        val offset = ((epochDay * 7919L) % n).toInt()
        return db.rawQuery(
            "$WORD_SELECT WHERE l.level IN (2, 3) AND l.sentences != '' ORDER BY l.rank LIMIT 1 OFFSET ?",
            arrayOf(offset.toString()),
        ).use { if (it.moveToFirst()) it.toWord() else null }
    }

    fun levelSize(level: Int): Int =
        db.rawQuery("SELECT COUNT(*) FROM learn WHERE level = ?", arrayOf(level.toString())).use { it.moveToFirst(); it.getInt(0) }

    // ------------------------------------------------------------------ dictionary

    fun search(query: String, limit: Int = 60): List<EntryHit> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val sql = """
            SELECT w.id, w.word, s.pos, s.def, w.level,
                   CASE WHEN w.lower = ?1 THEN 0 WHEN w.id IN (SELECT word_id FROM form WHERE form = ?1) THEN 1 ELSE 2 END AS exact
            FROM word w JOIN sense s ON s.word_id = w.id AND s.ord = 0
            WHERE w.lower >= ?1 AND w.lower < ?2
               OR w.id IN (SELECT word_id FROM form WHERE form = ?1)
            ORDER BY exact, w.rank IS NULL, w.rank, length(w.word), w.word
            LIMIT $limit
        """
        return db.rawQuery(sql, arrayOf(q, q + "￿")).use { c ->
            c.all { EntryHit(getInt(0), getString(1), getString(2), getString(3), if (isNull(4)) null else getInt(4)) }
        }
    }

    fun entry(id: Int): Entry? {
        val head = db.rawQuery("SELECT id, word, ipa, ipa_gb, level FROM word WHERE id = ?", arrayOf(id.toString())).use { c ->
            if (!c.moveToFirst()) return null
            Entry(c.getInt(0), c.getString(1), c.getStringOrNull(2), c.getStringOrNull(3), if (c.isNull(4)) null else c.getInt(4), emptyList(), emptyList())
        }
        val senses = db.rawQuery(
            "SELECT pos, def, examples, synonyms, antonyms FROM sense WHERE word_id = ? ORDER BY ord",
            arrayOf(id.toString()),
        ).use { c ->
            c.all {
                Sense(getString(0), getString(1), getString(2).lines().filter { it.isNotBlank() },
                    getString(3).splitList(), getString(4).splitList())
            }
        }
        val sentences = db.rawQuery("SELECT sentences FROM learn WHERE word_id = ?", arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) c.getString(0).lines().filter { it.isNotBlank() } else emptyList()
        }
        return head.copy(senses = senses, sentences = sentences)
    }

    /** Exact lookup (case-insensitive), falling back to inflected forms ("went" → "go"). */
    fun lookupId(word: String): Int? {
        val q = word.trim().lowercase()
        return db.rawQuery("SELECT id FROM word WHERE lower = ? ORDER BY rank IS NULL, rank LIMIT 1", arrayOf(q)).use { c ->
            if (c.moveToFirst()) c.getInt(0) else null
        } ?: db.rawQuery("SELECT word_id FROM form WHERE form = ? LIMIT 1", arrayOf(q)).use { c ->
            if (c.moveToFirst()) c.getInt(0) else null
        }
    }

    // ------------------------------------------------------------------ lessons

    fun phrases(kind: PhraseKind? = null): List<Phrase> {
        val where = when (kind) {
            PhraseKind.IDIOM -> "WHERE kind = 'idiom'"
            PhraseKind.PHRASAL -> "WHERE kind = 'phrasal'"
            null -> ""
        }
        return db.rawQuery("SELECT id, kind, phrase, meaning, example FROM idiom $where ORDER BY phrase", null).use { c ->
            c.all { Phrase(getInt(0), if (getString(1) == "idiom") PhraseKind.IDIOM else PhraseKind.PHRASAL, getString(2), getString(3), getString(4)) }
        }
    }

    fun grammar(topic: String? = null): List<GrammarItem> {
        val args = topic?.let { arrayOf(it) }
        val where = if (topic != null) "WHERE topic = ?" else ""
        return db.rawQuery("SELECT id, topic, prompt, answer, options, explain FROM grammar $where", args).use { c ->
            c.all {
                val opts = JSONArray(getString(4)).let { a -> List(a.length()) { a.getString(it) } }
                GrammarItem(getInt(0), getString(1), getString(2), getString(3), opts, getString(5))
            }
        }
    }

    fun grammarTopics(): List<Pair<String, Int>> =
        db.rawQuery("SELECT topic, COUNT(*) FROM grammar GROUP BY topic ORDER BY MIN(id)", null).use { c ->
            c.all { getString(0) to getInt(1) }
        }

    fun sentences(difficulty: Int, count: Int, maxWords: Int = 16): List<Sentence> =
        db.rawQuery(
            "SELECT id, text, difficulty FROM sentence WHERE difficulty = ? AND words <= ? ORDER BY RANDOM() LIMIT ?",
            arrayOf(difficulty.toString(), maxWords.toString(), count.toString()),
        ).use { c -> c.all { Sentence(getInt(0), getString(1), getInt(2)) } }

    fun tips(): List<Tip> = db.rawQuery("SELECT title, body FROM tip ORDER BY id", null).use { c ->
        c.all { Tip(getString(0), getString(1)) }
    }

    // ------------------------------------------------------------------ helpers

    private fun Cursor.toWord() = Word(
        id = getInt(0), word = getString(1), ipa = getStringOrNull(2), ipaGb = getStringOrNull(3),
        level = getInt(4), pos = getString(5), definition = getString(6), example = getString(7),
        sentences = getString(8).lines().filter { it.isNotBlank() },
    )

    companion object {
        private const val ASSET = "english.db"
        private const val WORD_SELECT =
            "SELECT l.word_id, w.word, w.ipa, w.ipa_gb, l.level, l.pos, l.def, l.example, l.sentences FROM learn l JOIN word w ON w.id = l.word_id"

        @Volatile private var instance: ContentDb? = null

        /** Opens the content database, copying it out of the APK if needed. Call off the main thread. */
        fun get(context: Context): ContentDb = instance ?: synchronized(this) {
            instance ?: open(context.applicationContext).also { instance = it }
        }

        fun isReady() = instance != null

        private fun open(context: Context): ContentDb {
            val file = File(context.noBackupFilesDir, ASSET)
            val prefs = context.getSharedPreferences("english_content", Context.MODE_PRIVATE)
            val stamp = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
            }.getOrDefault(0L)
            if (!file.exists() || prefs.getLong("stamp", -1) != stamp) {
                val tmp = File(file.parentFile, "$ASSET.tmp")
                context.assets.open(ASSET).use { input -> tmp.outputStream().use { input.copyTo(it, 1 shl 16) } }
                if (!tmp.renameTo(file)) {
                    file.delete()
                    tmp.renameTo(file)
                }
                prefs.edit().putLong("stamp", stamp).apply()
            }
            val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
            return ContentDb(db)
        }
    }
}

internal fun Cursor.getStringOrNull(i: Int): String? = if (isNull(i)) null else getString(i)

internal inline fun <T> Cursor.all(read: Cursor.() -> T): List<T> {
    val out = ArrayList<T>(count.coerceAtLeast(0))
    while (moveToNext()) out += read()
    return out
}

private fun String.splitList(): List<String> = split(", ").filter { it.isNotBlank() }
