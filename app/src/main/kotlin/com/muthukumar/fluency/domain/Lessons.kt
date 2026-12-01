package com.muthukumar.fluency.domain

import com.muthukumar.fluency.data.ContentDb
import com.muthukumar.fluency.data.GrammarItem
import com.muthukumar.fluency.data.Phrase
import com.muthukumar.fluency.data.PhraseKind
import com.muthukumar.fluency.data.Word

/** What each answer trains; used for the accuracy breakdown on the progress screen. */
enum class Skill(val label: String) {
    VOCABULARY("Vocabulary"),
    GRAMMAR("Grammar"),
    LISTENING("Listening & spelling"),
    SENTENCES("Sentence building"),
    SPEAKING("Speaking"),
    PHRASES("Idioms & phrasal verbs"),
}

enum class ChoiceKind { WORD_TO_MEANING, MEANING_TO_WORD, FILL_GAP, GRAMMAR, PHRASE_MEANING, PHRASE_GAP }

/** One screen of a lesson. */
sealed interface Step {
    val key: String

    /** A new word to learn (flip card). */
    data class Intro(val word: Word, override val key: String = "intro-${word.id}") : Step

    sealed interface Question : Step {
        val skill: Skill
        val wordId: Int?
    }

    data class Choice(
        val kind: ChoiceKind,
        val title: String,
        /** Main text: a word, a phrase, a definition or a sentence containing [TextKit.GAP]. */
        val headline: String,
        val options: List<String>,
        val answer: String,
        override val skill: Skill,
        override val wordId: Int? = null,
        val chip: String? = null,
        val explain: String? = null,
        /** Spoken when the speaker is tapped / after answering. */
        val speak: String? = null,
        override val key: String,
    ) : Question

    data class Spell(val word: Word, override val key: String = "spell-${word.id}") : Question {
        override val skill get() = Skill.LISTENING
        override val wordId get() = word.id
    }

    data class Build(val sentence: String, val shuffled: List<String>, override val key: String) : Question {
        override val skill get() = Skill.SENTENCES
        override val wordId: Int? get() = null
    }

    data class Speak(val sentence: String, override val key: String) : Question {
        override val skill get() = Skill.SPEAKING
        override val wordId: Int? get() = null
    }
}

enum class LessonType(val title: String, val subtitle: String) {
    DAILY("Daily lesson", "New words, reviews and a little grammar"),
    REVIEW("Review", "Words due for a refresh"),
    VOCAB("Word quiz", "Meanings and fill-the-gap"),
    GRAMMAR("Grammar", "Fix everyday mistakes"),
    CONFUSABLES("Confusing words", "affect/effect, lend/borrow…"),
    IDIOMS("Idioms", "Sound natural, like a native"),
    PHRASAL("Phrasal verbs", "give up, figure out, put off…"),
    SPELL("Listen & spell", "Hear a word, type it"),
    BUILD("Sentence builder", "Put the words in order"),
    SPEAK("Speak", "Read aloud, get instant feedback"),
}

data class Lesson(val type: LessonType, val steps: List<Step>, val topic: String? = null)

/** Builds lessons from the bundled content and the learner's cards. */
class LessonBuilder(private val db: ContentDb, private val level: Int) {
    private var n = 0
    private fun key(prefix: String) = "$prefix-${n++}"

    fun daily(newWords: List<Word>, due: List<Word>): Lesson {
        val intros = newWords.map { Step.Intro(it) }
        val questions = mutableListOf<Step>()
        newWords.forEachIndexed { i, w ->
            questions += when (i % 3) {
                0 -> wordToMeaning(w)
                1 -> fillGap(w) ?: meaningToWord(w)
                else -> meaningToWord(w)
            }
        }
        due.forEach { questions += reviewQuestion(it) }
        db.grammar().shuffled().take(2).forEach { questions += grammar(it) }
        buildSteps(1).forEach { questions += it }
        return Lesson(LessonType.DAILY, intros + questions.shuffled())
    }

    fun review(due: List<Word>) = Lesson(LessonType.REVIEW, due.map { reviewQuestion(it) })

    fun vocab(pool: List<Word>) = Lesson(LessonType.VOCAB, pool.shuffled().take(10).map {
        listOf<() -> Step?>({ wordToMeaning(it) }, { meaningToWord(it) }, { fillGap(it) }).shuffled()
            .firstNotNullOf { make -> make() }
    })

    fun grammar(topic: String?): Lesson {
        val items = if (topic != null) db.grammar(topic) else db.grammar().filter { it.topic != CONFUSING }
        return Lesson(LessonType.GRAMMAR, items.shuffled().take(10).map { grammar(it) }, topic)
    }

    fun confusables() = Lesson(LessonType.CONFUSABLES, db.grammar(CONFUSING).shuffled().take(10).map { grammar(it) })

    fun phrases(kind: PhraseKind): Lesson {
        val all = db.phrases(kind)
        val steps = all.shuffled().take(10).mapIndexed { i, p ->
            if (i % 2 == 0) phraseMeaning(p, all) else phraseGap(p, all) ?: phraseMeaning(p, all)
        }
        return Lesson(if (kind == PhraseKind.IDIOM) LessonType.IDIOMS else LessonType.PHRASAL, steps)
    }

    fun spell(pool: List<Word>): Lesson {
        val words = (pool.filter { it.word.length in 4..11 }.shuffled() +
            db.randomWords(level, 20, minLen = 4, maxLen = 10)).distinctBy { it.id }.take(10)
        return Lesson(LessonType.SPELL, words.map { Step.Spell(it) })
    }

    fun build() = Lesson(LessonType.BUILD, buildSteps(8))

    fun speak() = Lesson(LessonType.SPEAK, db.sentences(sentenceDifficulty(), 6, maxWords = 12).map {
        Step.Speak(it.text, key("speak"))
    })

    // ------------------------------------------------------------------ question makers

    private fun reviewQuestion(w: Word): Step = when ((w.id + n++) % 4) {
        0 -> meaningToWord(w)
        1 -> fillGap(w) ?: wordToMeaning(w)
        2 -> if (w.word.length in 4..11) Step.Spell(w, key("spell")) else meaningToWord(w)
        else -> wordToMeaning(w)
    }

    private fun wordToMeaning(w: Word): Step {
        val wrong = db.distractors(w, 3).map { TextKit.shortDefinition(it.definition) }
        val answer = TextKit.shortDefinition(w.definition)
        return Step.Choice(
            ChoiceKind.WORD_TO_MEANING, "What does this word mean?", w.word,
            (wrong + answer).distinct().shuffled(), answer, Skill.VOCABULARY, w.id,
            chip = w.pos, speak = w.word, key = key("wm"),
        )
    }

    private fun meaningToWord(w: Word): Step {
        val wrong = db.distractors(w, 3).map { it.word }
        return Step.Choice(
            ChoiceKind.MEANING_TO_WORD, "Which word matches?", TextKit.shortDefinition(w.definition, 140),
            (wrong + w.word).distinct().shuffled(), w.word, Skill.VOCABULARY, w.id,
            chip = w.pos, speak = w.word, key = key("mw"),
        )
    }

    private fun fillGap(w: Word): Step? {
        val sentence = (w.sentences + w.example.replaceFirstChar { it.uppercase() })
            .filter { it.isNotBlank() }
            .firstNotNullOfOrNull { s -> TextKit.gap(s, w.word)?.let { it to s } } ?: return null
        val wrong = db.distractors(w, 3).map { it.word }
        return Step.Choice(
            ChoiceKind.FILL_GAP, "Complete the sentence", sentence.first,
            (wrong + w.word).distinct().shuffled(), w.word, Skill.VOCABULARY, w.id,
            explain = "${w.word} — ${TextKit.shortDefinition(w.definition)}", speak = sentence.second, key = key("gap"),
        )
    }

    private fun grammar(g: GrammarItem): Step = Step.Choice(
        ChoiceKind.GRAMMAR, if (g.topic == CONFUSING) "Pick the right word" else "Choose the correct option",
        g.prompt, g.options.shuffled(), g.answer, Skill.GRAMMAR, chip = g.topic, explain = g.explain,
        speak = g.prompt.replace(TextKit.GAP, g.answer.replace("—", "")).replace("  ", " "), key = key("gr"),
    )

    private fun phraseMeaning(p: Phrase, all: List<Phrase>): Step {
        val wrong = all.filter { it.id != p.id }.shuffled().take(3).map { it.meaning.cap() }
        return Step.Choice(
            ChoiceKind.PHRASE_MEANING, if (p.kind == PhraseKind.IDIOM) "What does this idiom mean?" else "What does this phrasal verb mean?",
            p.phrase, (wrong + p.meaning.cap()).shuffled(), p.meaning.cap(), Skill.PHRASES,
            explain = p.example, speak = p.example, key = key("pm"),
        )
    }

    private fun phraseGap(p: Phrase, all: List<Phrase>): Step? {
        // Only when the example uses the phrase exactly as listed (not "brought up" for "bring up").
        val gapped = TextKit.gap(p.example, p.phrase) ?: return null
        val size = p.phrase.split(" ").size
        val wrong = all.filter { it.id != p.id && it.phrase.split(" ").size == size }.shuffled().take(3).map { it.phrase }
        if (wrong.size < 3) return null
        return Step.Choice(
            ChoiceKind.PHRASE_GAP, "Complete the sentence", gapped,
            (wrong + p.phrase).shuffled(), p.phrase, Skill.PHRASES,
            explain = "${p.phrase} — ${p.meaning}", speak = p.example, key = key("pg"),
        )
    }

    private fun buildSteps(count: Int) = db.sentences(sentenceDifficulty(), count * 2, maxWords = 10)
        .filter { TextKit.tiles(it.text).size in 4..10 }
        .take(count)
        .map { s ->
            val tiles = TextKit.tiles(s.text)
            var shuffled = tiles.shuffled()
            repeat(5) { if (shuffled == tiles) shuffled = tiles.shuffled() }
            Step.Build(s.text, shuffled, key("build"))
        }

    private fun sentenceDifficulty() = level.coerceIn(1, 4)

    private fun String.cap() = replaceFirstChar { it.uppercase() }

    companion object {
        const val CONFUSING = "Confusing words"
    }
}
