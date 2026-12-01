package com.muthukumar.fluency.domain

/** Learning state of one word. [box] grows with every correct recall (Leitner system). */
data class Card(
    val wordId: Int,
    val box: Int,
    val due: Long,
    val reps: Int = 0,
    val lapses: Int = 0,
    val added: Long,
)

enum class Stage(val label: String) { NEW("New"), LEARNING("Learning"), FAMILIAR("Familiar"), MASTERED("Mastered") }

/** Spaced repetition: each correct answer pushes the next review further out. */
object Srs {
    /** Days until the next review after reaching each box. */
    val INTERVALS = intArrayOf(0, 1, 2, 4, 8, 16, 35, 75, 150)
    const val MASTERED_BOX = 6
    /** Box for words the learner says they already know: checked again in a couple of weeks. */
    const val KNOWN_BOX = 5

    fun introduce(wordId: Int, today: Long) = Card(wordId, box = 0, due = today, added = today)

    fun known(wordId: Int, today: Long) =
        Card(wordId, box = KNOWN_BOX, due = today + INTERVALS[KNOWN_BOX], added = today)

    fun review(card: Card, correct: Boolean, today: Long): Card =
        if (correct) {
            val box = (card.box + 1).coerceAtMost(INTERVALS.lastIndex)
            card.copy(box = box, due = today + INTERVALS[box], reps = card.reps + 1)
        } else {
            // Forgotten: back to the start, see it again tomorrow.
            card.copy(box = 1, due = today + 1, reps = card.reps + 1, lapses = card.lapses + 1)
        }

    fun stage(box: Int) = when {
        box <= 0 -> Stage.NEW
        box <= 2 -> Stage.LEARNING
        box < MASTERED_BOX -> Stage.FAMILIAR
        else -> Stage.MASTERED
    }
}

/** Day-by-day activity. */
data class DayStat(val day: Long, val xp: Int, val newWords: Int, val reviews: Int, val correct: Int, val answered: Int)

object Streaks {
    /** Consecutive active days ending today — or yesterday, so the streak survives until midnight. */
    fun current(activeDays: Set<Long>, today: Long): Int {
        var d = if (today in activeDays) today else today - 1
        var n = 0
        while (d in activeDays) { n++; d-- }
        return n
    }

    fun longest(activeDays: Set<Long>): Int {
        var best = 0
        var run = 0
        var prev = Long.MIN_VALUE
        for (d in activeDays.sorted()) {
            run = if (d == prev + 1) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        return best
    }
}
