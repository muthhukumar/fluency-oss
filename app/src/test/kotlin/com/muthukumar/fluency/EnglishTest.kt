package com.muthukumar.fluency

import com.muthukumar.fluency.domain.Srs
import com.muthukumar.fluency.domain.Stage
import com.muthukumar.fluency.domain.Streaks
import com.muthukumar.fluency.domain.TextKit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SrsTest {
    @Test fun correctAnswersPushReviewsOut() {
        var c = Srs.introduce(1, today = 100)
        c = Srs.review(c, correct = true, today = 100)
        assertEquals(1, c.box); assertEquals(101, c.due)
        c = Srs.review(c, correct = true, today = 101)
        assertEquals(2, c.box); assertEquals(103, c.due)
    }

    @Test fun mistakeResetsToTomorrow() {
        val c = Srs.review(Srs.known(1, 100), correct = false, today = 110)
        assertEquals(1, c.box); assertEquals(111, c.due); assertEquals(1, c.lapses)
    }

    @Test fun stages() {
        assertEquals(Stage.NEW, Srs.stage(0))
        assertEquals(Stage.LEARNING, Srs.stage(2))
        assertEquals(Stage.FAMILIAR, Srs.stage(5))
        assertEquals(Stage.MASTERED, Srs.stage(6))
    }

    @Test fun boxNeverExceedsLast() {
        var c = Srs.introduce(1, 0)
        repeat(20) { c = Srs.review(c, true, 0) }
        assertEquals(Srs.INTERVALS.lastIndex, c.box)
    }
}

class StreakTest {
    @Test fun streakSurvivesUntilMidnight() {
        assertEquals(3, Streaks.current(setOf(7, 8, 9), today = 10))
        assertEquals(4, Streaks.current(setOf(7, 8, 9, 10), today = 10))
        assertEquals(0, Streaks.current(setOf(7, 8), today = 10))
    }

    @Test fun longest() {
        assertEquals(3, Streaks.longest(setOf(1, 2, 3, 7, 8)))
        assertEquals(0, Streaks.longest(emptySet()))
    }
}

class TextKitTest {
    @Test fun gapReplacesWholeWordOnly() {
        assertEquals("I ___ the cake.", TextKit.gap("I ate the cake.", "ate"))
        assertEquals("___ is late.", TextKit.gap("Rain is late.", "rain"))
        assertNull(TextKit.gap("She decided to go.", "decide"))
        assertEquals("The ___ was cold.", TextKit.gap("The cat's food was cold.".replace("cat's food", "water"), "water"))
    }

    @Test fun spokenMatchToleratesOneMiss() {
        val m = TextKit.matchSpoken("I would like a cup of tea.", "I would like cup of tea")
        assertEquals(listOf(true, true, true, false, true, true, true), m)
    }

    @Test fun spokenMatchNormalisesNumbers() {
        assertEquals(listOf(true, true, true), TextKit.matchSpoken("I have two", "i have 2"))
    }

    @Test fun shortDefinition() {
        assertEquals("Move fast", TextKit.shortDefinition("move fast; run quickly"))
    }

    @Test fun spelling() {
        assert(TextKit.sameSpelling(" Receive ", "receive"))
    }
}
