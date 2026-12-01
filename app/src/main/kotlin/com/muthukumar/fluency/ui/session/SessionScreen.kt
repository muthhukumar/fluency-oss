package com.muthukumar.fluency.ui.session

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muthukumar.fluency.design.Sefira
import com.muthukumar.fluency.data.EnglishRepository
import com.muthukumar.fluency.domain.Lesson
import com.muthukumar.fluency.domain.Step
import com.muthukumar.fluency.speech.Voice
import com.muthukumar.fluency.ui.components.ChunkyButton
import com.muthukumar.fluency.ui.components.LessonProgress
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Result of an answered question, shown in the feedback panel. */
data class Verdict(val correct: Boolean, val answer: String?, val explain: String?, val praise: String)

private val PRAISE = listOf("Great job!", "Nice!", "Excellent!", "You got it!", "Perfect!", "Well done!", "Brilliant!")
private val NUDGE = listOf("Not quite", "Almost!", "Good try", "Keep going")

/** Runs one lesson: intro cards, questions, mistakes again at the end, then a celebration. */
@Composable
fun SessionScreen(lesson: Lesson, onClose: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { EnglishRepository.get(context) }
    val voice = remember { Voice.get(context) }
    val haptics = LocalHapticFeedback.current
    val settings = repo.settings.value
    val scope = rememberCoroutineScope()

    val queue = remember { mutableStateListOf<Step>().apply { addAll(lesson.steps) } }
    val retried = remember { mutableSetOf<String>() }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var verdict by remember { mutableStateOf<Verdict?>(null) }
    var xp by remember { mutableIntStateOf(0) }
    var firstTry by remember { mutableIntStateOf(0) }
    var questions by remember { mutableIntStateOf(0) }
    var learned by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var toast by remember { mutableStateOf<Int?>(null) }
    var finished by remember { mutableStateOf(false) }
    var confirmQuit by remember { mutableStateOf(false) }

    BackHandler { if (finished) onClose() else confirmQuit = true }
    LaunchedEffect(Unit) { voice.configure(settings.accent, settings.speechRate) }

    fun advance() {
        verdict = null
        voice.stop()
        if (index + 1 >= queue.size) {
            val accuracy = if (questions == 0) 1f else firstTry.toFloat() / questions
            val bonus = 10 + if (accuracy >= 0.999f && questions > 0) 10 else 0
            xp += bonus
            repo.addXp(bonus)
            finished = true
        } else {
            index++
        }
    }

    fun answer(step: Step.Question, correct: Boolean, shownAnswer: String?, explain: String?) {
        val isRetry = step.key in retried || step.key.startsWith("again-")
        val gained = when {
            !correct -> 0
            isRetry -> 5
            else -> 10
        }
        xp += gained
        if (!isRetry) {
            questions++
            if (correct) firstTry++
        }
        repo.recordAnswer(step.skill.name, correct, gained, if (isRetry) null else step.wordId)
        if (correct) {
            combo++
            if (combo >= 3 && combo % 3 == 0) toast = combo
            if (settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else {
            combo = 0
            if (settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (step.key !in retried && !step.key.startsWith("again-")) {
                retried += step.key
                queue += requeue(step)
            }
        }
        verdict = Verdict(correct, shownAnswer, explain, if (correct) PRAISE.random() else NUDGE.random())
    }

    Box(Modifier.fillMaxSize().background(Sefira.Bg)) {
        AnimatedContent(finished, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(200)) }, label = "done") { done ->
            if (done) {
                LessonComplete(
                    lesson = lesson,
                    xp = xp,
                    accuracy = if (questions == 0) 1f else firstTry.toFloat() / questions,
                    learned = learned,
                    questions = questions,
                    onDone = onClose,
                )
            } else Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { confirmQuit = true }) { Icon(Icons.Rounded.Close, "Quit", tint = Sefira.TextDim) }
                        LessonProgress(index.toFloat() / queue.size.coerceAtLeast(1), Modifier.weight(1f))
                        val autoSpeak = repo.settings.collectAsState().value.autoSpeak
                        IconButton(onClick = {
                            voice.autoSpeak = !autoSpeak
                            repo.updateSettings { it.copy(autoSpeak = !autoSpeak) }
                        }) {
                            Icon(
                                if (autoSpeak) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                if (autoSpeak) "Mute auto-speak" else "Unmute auto-speak",
                                tint = if (autoSpeak) Sefira.TextDim else Sefira.TextMuted,
                            )
                        }
                        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                            ComboBadge(combo)
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        val step = queue.getOrNull(index)
                        AnimatedContent(
                            targetState = step,
                            contentKey = { it?.key },
                            transitionSpec = {
                                (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 2 } + fadeIn()) togetherWith
                                    (slideOutHorizontally(tween(250)) { -it / 3 } + fadeOut(tween(200)))
                            },
                            label = "step",
                        ) { s ->
                            when (s) {
                                null -> Unit
                                is Step.Intro -> IntroCard(
                                    word = s.word,
                                    onLearn = {
                                        learned++
                                        xp += 2
                                        repo.introduce(listOf(s.word.id))
                                        repo.addXp(2)
                                        advance()
                                    },
                                    onKnown = {
                                        repo.markKnown(s.word.id)
                                        // Drop this word's quiz questions — no need to test what they know.
                                        val later = queue.drop(index + 1).filter { it is Step.Question && it.wordId == s.word.id }
                                        queue.removeAll(later.toSet())
                                        advance()
                                    },
                                )
                                is Step.Choice -> ChoiceStep(s, locked = verdict != null) { correct ->
                                    answer(s, correct, if (correct) null else s.answer, s.explain)
                                    if (s.speak != null && (correct || s.kind != com.muthukumar.fluency.domain.ChoiceKind.WORD_TO_MEANING)) {
                                        scope.launch { delay(250); voice.say(s.speak) }
                                    }
                                }
                                is Step.Spell -> SpellStep(s, locked = verdict != null) { correct ->
                                    answer(s, correct, if (correct) null else s.word.word, "${s.word.word} — ${s.word.definition}")
                                }
                                is Step.Build -> BuildStep(s, locked = verdict != null) { correct ->
                                    answer(s, correct, if (correct) null else s.sentence, null)
                                    scope.launch { delay(200); voice.say(s.sentence) }
                                }
                                is Step.Speak -> SpeakStep(s, locked = verdict != null, onSkip = ::advance) { correct, heard ->
                                    answer(s, correct, null, heard?.let { "We heard: \"$it\"" })
                                }
                            }
                        }
                        // Pop-up after a run of correct answers.
                        LaunchedEffect(toast) {
                            if (toast != null) { delay(1600); toast = null }
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = toast != null,
                            enter = scaleIn(spring(dampingRatio = 0.45f)) + fadeIn(),
                            exit = scaleOut() + fadeOut(),
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                        ) {
                            Row(
                                Modifier.clip(CircleShape).background(Sefira.Flame).padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, null, tint = Sefira.Bg, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${toast ?: combo} in a row!", color = Sefira.Bg, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                FeedbackPanel(verdict, Modifier.align(Alignment.BottomCenter), onContinue = ::advance)
            }
        }
    }

    if (confirmQuit) {
        AlertDialog(
            onDismissRequest = { confirmQuit = false },
            title = { Text("Leave this lesson?") },
            text = { Text("Answers so far are saved, but you'll miss the completion bonus.") },
            confirmButton = { TextButton(onClick = { confirmQuit = false; voice.stop(); onClose() }) { Text("Leave") } },
            dismissButton = { TextButton(onClick = { confirmQuit = false }) { Text("Keep learning") } },
        )
    }
}

private fun requeue(step: Step.Question): Step = when (step) {
    is Step.Choice -> step.copy(key = "again-${step.key}", options = step.options.shuffled())
    is Step.Spell -> step.copy(key = "again-${step.key}")
    is Step.Build -> step.copy(key = "again-${step.key}", shuffled = step.shuffled.shuffled())
    is Step.Speak -> step.copy(key = "again-${step.key}")
}

@Composable
private fun ComboBadge(combo: Int) {
    AnimatedContent(
        combo,
        transitionSpec = { (scaleIn(spring(dampingRatio = 0.4f)) + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
        label = "combo",
    ) { c ->
        if (c >= 2) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocalFireDepartment, null, tint = Sefira.Flame, modifier = Modifier.size(18.dp))
                Text("$c", style = MaterialTheme.typography.labelLarge, color = Sefira.Flame)
            }
        }
    }
}

@Composable
private fun FeedbackPanel(verdict: Verdict?, modifier: Modifier, onContinue: () -> Unit) {
    // Keep showing the last verdict while the panel slides away.
    var last by remember { mutableStateOf(verdict) }
    if (verdict != null) last = verdict
    AnimatedVisibility(
        visible = verdict != null,
        enter = slideInVertically(spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(),
        exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220)),
        modifier = modifier,
    ) {
        val v = last ?: return@AnimatedVisibility
        val color = if (v.correct) Sefira.Green else Sefira.Red
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Sefira.SurfaceHigh)
                .background(color.copy(alpha = 0.12f))
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (v.correct) Icons.Rounded.CheckCircle else Icons.Rounded.Error, null, tint = color, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Text(v.praise, style = MaterialTheme.typography.titleLarge, color = color)
            }
            if (v.answer != null) {
                Spacer(Modifier.padding(top = 10.dp))
                Text("Correct answer", style = MaterialTheme.typography.labelMedium, color = color)
                Text(v.answer.replace("—", "(no word)"), style = MaterialTheme.typography.titleMedium, color = Sefira.Text)
            }
            if (!v.explain.isNullOrBlank()) {
                Spacer(Modifier.padding(top = 8.dp))
                Text(v.explain, style = MaterialTheme.typography.bodyMedium, color = Sefira.TextDim)
            }
            Spacer(Modifier.padding(top = 16.dp))
            ChunkyButton("Continue", onContinue, Modifier.fillMaxWidth(), color = color)
        }
    }
}
