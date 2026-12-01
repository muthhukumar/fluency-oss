package com.muthukumar.fluency.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.muthukumar.fluency.domain.Card
import com.muthukumar.fluency.domain.DayStat

/** The learner's own data: word cards, daily activity, skill accuracy and saved words. */
internal class ProgressDb(context: Context) : SQLiteOpenHelper(context, "english_progress.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE card (word_id INTEGER PRIMARY KEY, box INTEGER, due INTEGER, reps INTEGER, lapses INTEGER, added INTEGER)")
        db.execSQL("CREATE INDEX card_due ON card(due)")
        db.execSQL("CREATE TABLE day (day INTEGER PRIMARY KEY, xp INTEGER, new_words INTEGER, reviews INTEGER, correct INTEGER, answered INTEGER)")
        db.execSQL("CREATE TABLE skill (skill TEXT PRIMARY KEY, correct INTEGER, answered INTEGER)")
        db.execSQL("CREATE TABLE saved (word_id INTEGER PRIMARY KEY, added INTEGER)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun cards(): List<Card> = readableDatabase.rawQuery("SELECT word_id, box, due, reps, lapses, added FROM card", null).use { c ->
        c.all { Card(getInt(0), getInt(1), getLong(2), getInt(3), getInt(4), getLong(5)) }
    }

    fun putCards(cards: Collection<Card>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            cards.forEach { card ->
                db.insertWithOnConflict("card", null, ContentValues().apply {
                    put("word_id", card.wordId); put("box", card.box); put("due", card.due)
                    put("reps", card.reps); put("lapses", card.lapses); put("added", card.added)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun removeCard(wordId: Int) {
        writableDatabase.delete("card", "word_id = ?", arrayOf(wordId.toString()))
    }

    fun days(): List<DayStat> =
        readableDatabase.rawQuery("SELECT day, xp, new_words, reviews, correct, answered FROM day ORDER BY day", null).use { c ->
            c.all { DayStat(getLong(0), getInt(1), getInt(2), getInt(3), getInt(4), getInt(5)) }
        }

    fun addToDay(day: Long, xp: Int = 0, newWords: Int = 0, reviews: Int = 0, correct: Int = 0, answered: Int = 0) {
        // Plain UPDATE-then-INSERT: Android 8's SQLite predates UPSERT.
        val db = writableDatabase
        db.execSQL(
            "UPDATE day SET xp = xp + ?, new_words = new_words + ?, reviews = reviews + ?, correct = correct + ?, answered = answered + ? WHERE day = ?",
            arrayOf<Any>(xp, newWords, reviews, correct, answered, day),
        )
        if (changes(db) == 0) {
            db.execSQL("INSERT INTO day (day, xp, new_words, reviews, correct, answered) VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf<Any>(day, xp, newWords, reviews, correct, answered))
        }
    }

    fun skills(): Map<String, Pair<Int, Int>> =
        readableDatabase.rawQuery("SELECT skill, correct, answered FROM skill", null).use { c ->
            c.all { getString(0) to (getInt(1) to getInt(2)) }.toMap()
        }

    fun addSkill(skill: String, correct: Boolean) {
        val db = writableDatabase
        val c = if (correct) 1 else 0
        db.execSQL("UPDATE skill SET correct = correct + ?, answered = answered + 1 WHERE skill = ?", arrayOf<Any>(c, skill))
        if (changes(db) == 0) db.execSQL("INSERT INTO skill (skill, correct, answered) VALUES (?, ?, 1)", arrayOf<Any>(skill, c))
    }

    fun card(wordId: Int): Card? =
        readableDatabase.rawQuery("SELECT word_id, box, due, reps, lapses, added FROM card WHERE word_id = ?", arrayOf(wordId.toString())).use { c ->
            if (c.moveToFirst()) Card(c.getInt(0), c.getInt(1), c.getLong(2), c.getInt(3), c.getInt(4), c.getLong(5)) else null
        }

    private fun changes(db: SQLiteDatabase): Int =
        db.rawQuery("SELECT changes()", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    fun saved(): List<Int> = readableDatabase.rawQuery("SELECT word_id FROM saved ORDER BY added DESC", null).use { c ->
        c.all { getInt(0) }
    }

    fun setSaved(wordId: Int, saved: Boolean) {
        if (saved) {
            writableDatabase.insertWithOnConflict("saved", null, ContentValues().apply {
                put("word_id", wordId); put("added", System.currentTimeMillis())
            }, SQLiteDatabase.CONFLICT_REPLACE)
        } else {
            writableDatabase.delete("saved", "word_id = ?", arrayOf(wordId.toString()))
        }
    }

    fun reset() {
        val db = writableDatabase
        listOf("card", "day", "skill").forEach { db.delete(it, null, null) }
    }
}
