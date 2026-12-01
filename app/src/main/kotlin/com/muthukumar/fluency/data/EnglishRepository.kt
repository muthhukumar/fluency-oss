package com.muthukumar.fluency.data

import android.content.Context
import com.muthukumar.fluency.domain.Card
import com.muthukumar.fluency.domain.DayStat
import com.muthukumar.fluency.domain.Srs
import com.muthukumar.fluency.domain.Stage
import com.muthukumar.fluency.domain.Streaks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class Accent(val label: String) { US("American"), UK("British") }

data class EnglishSettings(
    val onboarded: Boolean = false,
    val level: Int = Level.INTERMEDIATE.number,
    val dailyGoal: Int = 50,
    val newPerLesson: Int = 5,
    val accent: Accent = Accent.US,
    val speechRate: Float = 0.9f,
    /** Read words and answers aloud on their own; the speaker buttons always work. */
    val autoSpeak: Boolean = true,
    val haptics: Boolean = true,
    val reminder: Boolean = false,
    val reminderHour: Int = 19,
)

/** Settings can be read without constructing the repository (receivers do this on a cold process). */
fun loadSettings(context: Context): EnglishSettings {
    val prefs = context.getSharedPreferences("english_settings", Context.MODE_PRIVATE)
    return EnglishSettings(
        onboarded = prefs.getBoolean("onboarded", false),
        level = prefs.getInt("level", Level.INTERMEDIATE.number),
        dailyGoal = prefs.getInt("goal", 50),
        newPerLesson = prefs.getInt("newPerLesson", 5),
        accent = runCatching { Accent.valueOf(prefs.getString("accent", null) ?: "US") }.getOrDefault(Accent.US),
        speechRate = prefs.getFloat("rate", 0.9f),
        autoSpeak = prefs.getBoolean("autoSpeak", true),
        haptics = prefs.getBoolean("haptics", true),
        reminder = prefs.getBoolean("reminder", false),
        reminderHour = prefs.getInt("hour", 19),
    )
}

/** Everything the screens show about the learner's progress. */
data class Progress(
    val loaded: Boolean = false,
    val today: Long = LocalDate.now().toEpochDay(),
    val todayXp: Int = 0,
    val streak: Int = 0,
    val longestStreak: Int = 0,
    val totalXp: Int = 0,
    val days: Map<Long, DayStat> = emptyMap(),
    val cards: Map<Int, Card> = emptyMap(),
    val skills: Map<String, Pair<Int, Int>> = emptyMap(),
    val saved: List<Int> = emptyList(),
) {
    val dueCount: Int get() = cards.values.count { it.box > 0 && it.due <= today }
    val learnedCount: Int get() = cards.values.count { it.box > 0 }
    val masteredCount: Int get() = cards.values.count { Srs.stage(it.box) == Stage.MASTERED }
    val doneToday: Boolean get() = todayXp > 0
    fun stageCounts(): Map<Stage, Int> = cards.values.groupingBy { Srs.stage(it.box) }.eachCount()
}

/** Single source of truth for the English module. All database work happens off the main thread. */
class EnglishRepository private constructor(private val context: Context) {
    // One writer thread keeps read-modify-write updates (cards, day totals) in order.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val prefs = context.getSharedPreferences("english_settings", Context.MODE_PRIVATE)
    private val progressDb = ProgressDb(context)

    private val _settings = MutableStateFlow(loadSettings(context))
    val settings: StateFlow<EnglishSettings> = _settings.asStateFlow()

    private val _progress = MutableStateFlow(Progress())
    val progress: StateFlow<Progress> = _progress.asStateFlow()

    private val _content = MutableStateFlow<ContentDb?>(null)
    /** The bundled content; null until it has been unpacked on first launch. */
    val content: StateFlow<ContentDb?> = _content.asStateFlow()

    private val _contentError = MutableStateFlow(false)
    val contentError: StateFlow<Boolean> = _contentError.asStateFlow()

    init { loadContent() }

    private fun loadContent() {
        scope.launch {
            _contentError.value = false
            val loaded = runCatching { ContentDb.get(context) }.getOrNull()
            _content.value = loaded
            _contentError.value = loaded == null
            if (loaded != null) refresh()
        }
    }

    /** Retries unpacking the dictionary after a failed first launch. */
    fun retryContent() { loadContent() }

    private fun today() = LocalDate.now().toEpochDay()

    private fun refresh() {
        val days = progressDb.days()
        val active = days.filter { it.xp > 0 }.map { it.day }.toSet()
        val today = today()
        _progress.value = Progress(
            loaded = true,
            today = today,
            todayXp = days.firstOrNull { it.day == today }?.xp ?: 0,
            streak = Streaks.current(active, today),
            longestStreak = Streaks.longest(active),
            totalXp = days.sumOf { it.xp },
            days = days.associateBy { it.day },
            cards = progressDb.cards().associateBy { it.wordId },
            skills = progressDb.skills(),
            saved = progressDb.saved(),
        )
    }

    /** Re-reads progress; call when the date may have changed (e.g. app resumed). */
    fun reload() = scope.launch { refresh() }

    // ------------------------------------------------------------------ learning

    suspend fun lessonWords(count: Int): List<Word> = withContext(Dispatchers.IO) {
        val content = ContentDb.get(context)
        content.newWords(_settings.value.level, _progress.value.cards.keys, count)
    }

    suspend fun dueWords(limit: Int): List<Word> = withContext(Dispatchers.IO) {
        val today = today()
        val due = _progress.value.cards.values.filter { it.box > 0 && it.due <= today }
            .sortedWith(compareBy({ it.due }, { it.box }))
            .take(limit)
            .map { it.wordId }
        ContentDb.get(context).words(due)
    }

    fun introduce(wordIds: List<Int>) = scope.launch {
        val today = today()
        progressDb.putCards(wordIds.map { Srs.introduce(it, today) })
        progressDb.addToDay(today, newWords = wordIds.size)
        refresh()
    }

    fun markKnown(wordId: Int) = scope.launch {
        progressDb.putCards(listOf(Srs.known(wordId, today())))
        refresh()
    }

    fun forget(wordId: Int) = scope.launch {
        progressDb.removeCard(wordId)
        refresh()
    }

    /** Records one answered question. [wordId] updates that word's review schedule. */
    fun recordAnswer(skill: String, correct: Boolean, xp: Int, wordId: Int? = null) = scope.launch {
        val today = today()
        var review = 0
        if (wordId != null) {
            val card = progressDb.card(wordId) ?: Srs.introduce(wordId, today)
            // Only the first answer of the day moves a word between boxes.
            if (card.box == 0 || card.due <= today || !correct) {
                progressDb.putCards(listOf(Srs.review(card, correct, today)))
                review = 1
            }
        }
        progressDb.addSkill(skill, correct)
        progressDb.addToDay(today, xp = xp, reviews = review, correct = if (correct) 1 else 0, answered = 1)
        refresh()
    }

    fun addXp(xp: Int) = scope.launch {
        progressDb.addToDay(today(), xp = xp)
        refresh()
    }

    fun setSaved(wordId: Int, saved: Boolean) = scope.launch {
        progressDb.setSaved(wordId, saved)
        refresh()
    }

    fun resetProgress() = scope.launch {
        progressDb.reset()
        refresh()
    }

    // ------------------------------------------------------------------ settings

    fun updateSettings(transform: (EnglishSettings) -> EnglishSettings) {
        val s = transform(_settings.value)
        _settings.value = s
        prefs.edit()
            .putBoolean("onboarded", s.onboarded)
            .putInt("level", s.level)
            .putInt("goal", s.dailyGoal)
            .putInt("newPerLesson", s.newPerLesson)
            .putString("accent", s.accent.name)
            .putFloat("rate", s.speechRate)
            .putBoolean("autoSpeak", s.autoSpeak)
            .putBoolean("haptics", s.haptics)
            .putBoolean("reminder", s.reminder)
            .putInt("hour", s.reminderHour)
            .apply()
    }

    companion object {
        @Volatile private var instance: EnglishRepository? = null
        fun get(context: Context): EnglishRepository = instance ?: synchronized(this) {
            instance ?: EnglishRepository(context.applicationContext).also { instance = it }
        }
    }
}
