package com.muthukumar.fluency.ui.session

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muthukumar.fluency.design.Sefira
import com.muthukumar.fluency.data.Word
import com.muthukumar.fluency.domain.ChoiceKind
import com.muthukumar.fluency.domain.Step
import com.muthukumar.fluency.domain.TextKit
import com.muthukumar.fluency.speech.Hearing
import com.muthukumar.fluency.speech.Listener
import com.muthukumar.fluency.speech.Voice
import com.muthukumar.fluency.ui.components.ChunkyButton
import com.muthukumar.fluency.ui.components.Pill
import com.muthukumar.fluency.ui.components.ShakeState
import com.muthukumar.fluency.ui.components.SpeakButton
import com.muthukumar.fluency.ui.components.appear
import com.muthukumar.fluency.ui.components.pressable
import com.muthukumar.fluency.ui.components.shake
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val StepPadding = Modifier.padding(horizontal = 20.dp)

@Composable
private fun StepTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 20.dp, bottom = 16.dp).appear())
}

// ====================================================================== intro (flip card)

@Composable
fun IntroCard(word: Word, onLearn: () -> Unit, onKnown: () -> Unit) {
    val context = LocalContext.current
    var flipped by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        if (flipped) 180f else 0f,
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
        label = "flip",
    )
    LaunchedEffect(word.id) { delay(350); Voice.get(context).say(word.word) }

    Column(Modifier.fillMaxSize().then(StepPadding)) {
        Row(Modifier.padding(top = 20.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill("NEW WORD", Sefira.Flame)
            Spacer(Modifier.width(8.dp))
            Text("Tap the card to flip", style = MaterialTheme.typography.bodySmall, color = Sefira.TextMuted)
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 14f * density
                }
                .pressable({ flipped = !flipped }, pressedScale = 0.98f),
        ) {
            val front = rotation <= 90f
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { if (!front) rotationY = 180f }
                    .clip(RoundedCornerShape(32.dp))
                    .background(Sefira.Surface)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(MaterialTheme.colorScheme.primary.copy(alpha = if (front) 0.22f else 0.10f), Color.Transparent)
                        )
                    )
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(32.dp))
                    .padding(24.dp),
            ) {
                if (front) CardFront(word) else CardBack(word)
            }
        }
        Spacer(Modifier.height(16.dp))
        ChunkyButton(if (flipped) "Got it" else "Show meaning", { if (flipped) onLearn() else flipped = true }, Modifier.fillMaxWidth())
        TextButton(onClick = onKnown, modifier = Modifier.align(Alignment.CenterHorizontally).navigationBarsPadding()) {
            Text("I already know this word", color = Sefira.TextDim)
        }
    }
}

@Composable
private fun CardFront(word: Word) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Pill(word.pos, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(18.dp))
        Text(word.word, style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp), textAlign = TextAlign.Center)
        word.ipa?.let {
            Spacer(Modifier.height(6.dp))
            Text("/$it/", style = MaterialTheme.typography.titleMedium, color = Sefira.TextDim)
        }
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SpeakButton(word.word, size = 56.dp)
            SpeakButton(word.word, size = 56.dp, slow = true, icon = Icons.Rounded.SlowMotionVideo, color = Sefira.Teal)
        }
        Spacer(Modifier.height(28.dp))
        Icon(Icons.Rounded.TouchApp, null, tint = Sefira.TextMuted)
    }
}

@Composable
private fun CardBack(word: Word) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(word.word, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            SpeakButton(word.word)
        }
        Spacer(Modifier.height(14.dp))
        Text("MEANING", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Text(TextKit.shortDefinition(word.definition, 200), style = MaterialTheme.typography.titleLarge.copy(lineHeight = 30.sp))
        val examples = (word.sentences + listOfNotNull(word.example.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() })).take(3)
        if (examples.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text("EXAMPLES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            examples.forEach { ex ->
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(highlight(ex, word.word), style = MaterialTheme.typography.bodyLarge, color = Sefira.TextDim, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    SpeakButton(ex, size = 34.dp, color = Sefira.TextDim)
                }
            }
        }
    }
}

/** Bold the learning word inside an example. */
@Composable
fun highlight(text: String, word: String) = buildAnnotatedString {
    val re = Regex("(?i)\\b${Regex.escape(word)}\\w*")
    var last = 0
    re.findAll(text).forEach { m ->
        append(text.substring(last, m.range.first))
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) { append(m.value) }
        last = m.range.last + 1
    }
    append(text.substring(last))
}

// ====================================================================== multiple choice

@Composable
fun ChoiceStep(step: Step.Choice, locked: Boolean, onAnswer: (Boolean) -> Unit) {
    var picked by remember(step.key) { mutableStateOf<String?>(null) }
    val shake = remember(step.key) { ShakeState() }
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).then(StepPadding).padding(bottom = 260.dp)) {
        StepTitle(step.title)
        when (step.kind) {
            ChoiceKind.WORD_TO_MEANING, ChoiceKind.PHRASE_MEANING -> {
                Row(Modifier.fillMaxWidth().appear(1), verticalAlignment = Alignment.CenterVertically) {
                    if (step.speak != null) {
                        SpeakButton(step.headline, size = 52.dp)
                        Spacer(Modifier.width(14.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(step.headline, style = MaterialTheme.typography.headlineMedium)
                        step.chip?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Sefira.TextMuted, fontStyle = FontStyle.Italic) }
                    }
                }
            }
            ChoiceKind.MEANING_TO_WORD -> {
                Column(
                    Modifier.fillMaxWidth().appear(1).clip(RoundedCornerShape(20.dp)).background(Sefira.Surface).padding(18.dp),
                ) {
                    step.chip?.let { Pill(it, accent); Spacer(Modifier.height(10.dp)) }
                    Text(step.headline, style = MaterialTheme.typography.titleLarge.copy(lineHeight = 30.sp))
                }
            }
            ChoiceKind.FILL_GAP, ChoiceKind.GRAMMAR, ChoiceKind.PHRASE_GAP -> {
                Column(
                    Modifier.fillMaxWidth().appear(1).clip(RoundedCornerShape(20.dp)).background(Sefira.Surface).padding(18.dp),
                ) {
                    step.chip?.let { Pill(it, accent); Spacer(Modifier.height(10.dp)) }
                    val fill = picked?.let { if (locked) step.answer else it }
                    GapText(step.headline, fill, if (picked == step.answer) Sefira.Green else if (locked) Sefira.Green else accent)
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Column(Modifier.shake(shake), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            step.options.forEachIndexed { i, option ->
                val state = when {
                    !locked -> OptionState.IDLE
                    option == step.answer -> OptionState.RIGHT
                    option == picked -> OptionState.WRONG
                    else -> OptionState.DIM
                }
                OptionButton(option, i, state, enabled = !locked, modifier = Modifier.appear(i + 2)) {
                    picked = option
                    val ok = option == step.answer
                    if (!ok) scope.launch { shake.shake() }
                    onAnswer(ok)
                }
            }
        }
    }
}

enum class OptionState { IDLE, RIGHT, WRONG, DIM }

@Composable
fun OptionButton(text: String, index: Int, state: OptionState, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val border by animateColorAsState(
        when (state) {
            OptionState.RIGHT -> Sefira.Green
            OptionState.WRONG -> Sefira.Red
            else -> Sefira.Outline
        }, tween(250), label = "border",
    )
    val bg by animateColorAsState(
        when (state) {
            OptionState.RIGHT -> Sefira.Green.copy(alpha = 0.16f)
            OptionState.WRONG -> Sefira.Red.copy(alpha = 0.14f)
            else -> Sefira.Surface
        }, tween(250), label = "bg",
    )
    val pop by animateFloatAsState(if (state == OptionState.RIGHT) 1.03f else 1f, spring(dampingRatio = 0.4f), label = "pop")
    val alpha by animateFloatAsState(if (state == OptionState.DIM) 0.45f else 1f, label = "dim")
    Row(
        modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = pop; scaleY = pop; this.alpha = alpha }
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(BorderStroke(if (state == OptionState.IDLE) 1.dp else 2.dp, border), RoundedCornerShape(18.dp))
            .pressable(onClick, enabled = enabled)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(if (state == OptionState.IDLE || state == OptionState.DIM) Sefira.SurfaceHighest else border),
            contentAlignment = Alignment.Center,
        ) {
            when (state) {
                OptionState.RIGHT -> Icon(Icons.Rounded.Check, null, tint = Sefira.Bg, modifier = Modifier.size(18.dp))
                OptionState.WRONG -> Icon(Icons.Rounded.Close, null, tint = Sefira.Bg, modifier = Modifier.size(18.dp))
                else -> Text("${index + 1}", style = MaterialTheme.typography.labelMedium, color = Sefira.TextDim)
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(text.replace("—", "(no word)"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}

/** A sentence with its gap drawn as a blank line, or filled with [fill]. */
@Composable
fun GapText(text: String, fill: String?, fillColor: Color) {
    val parts = text.split(TextKit.GAP, limit = 2)
    val annotated = buildAnnotatedString {
        append(parts[0])
        if (parts.size > 1) {
            if (fill == null) {
                withStyle(SpanStyle(color = Sefira.TextMuted, letterSpacing = 1.sp)) { append(" ________ ") }
            } else {
                withStyle(SpanStyle(color = fillColor, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)) {
                    append(fill.replace("—", "∅"))
                }
            }
            append(parts[1])
        }
    }
    Text(annotated, style = MaterialTheme.typography.titleLarge.copy(lineHeight = 32.sp))
}

// ====================================================================== listen & spell

@Composable
fun SpellStep(step: Step.Spell, locked: Boolean, onAnswer: (Boolean) -> Unit) {
    val context = LocalContext.current
    val voice = remember { Voice.get(context) }
    var text by remember(step.key) { mutableStateOf("") }
    var hint by remember(step.key) { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val shake = remember(step.key) { ShakeState() }
    val scope = rememberCoroutineScope()
    val result = if (locked) TextKit.sameSpelling(text, step.word.word) else null
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    LaunchedEffect(step.key) {
        delay(400)
        voice.say(step.word.word)
        runCatching { focus.requestFocus() }
    }
    fun check() {
        if (text.isBlank() || locked) return
        keyboard?.hide()
        val ok = TextKit.sameSpelling(text, step.word.word)
        if (!ok) scope.launch { shake.shake() }
        onAnswer(ok)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).then(StepPadding).imePadding().padding(bottom = 24.dp)) {
        StepTitle("Type what you hear")
        Row(Modifier.fillMaxWidth().appear(1), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            SpeakButton(step.word.word, size = 96.dp)
            Spacer(Modifier.width(20.dp))
            SpeakButton(step.word.word, size = 64.dp, slow = true, icon = Icons.Rounded.SlowMotionVideo, color = Sefira.Teal)
        }
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { if (!locked) text = it.take(30) },
            modifier = Modifier.fillMaxWidth().focusRequester(focus).shake(shake).appear(2),
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
            placeholder = { Text("Type the word", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Sefira.TextMuted) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { check() }),
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = when (result) { true -> Sefira.Green; false -> Sefira.Red; null -> MaterialTheme.colorScheme.primary },
                unfocusedBorderColor = when (result) { true -> Sefira.Green; false -> Sefira.Red; null -> Sefira.Outline },
            ),
        )
        if (result == false) {
            Spacer(Modifier.height(10.dp))
            SpellingDiff(text.trim(), step.word.word)
        }
        Spacer(Modifier.height(14.dp))
        AnimatedVisibility(hint, enter = fadeIn() + scaleIn(initialScale = 0.9f)) {
            Text(
                "Hint: ${TextKit.shortDefinition(step.word.definition)} (${step.word.word.length} letters)",
                style = MaterialTheme.typography.bodyMedium, color = Sefira.TextDim,
            )
        }
        if (!hint && !locked) {
            TextButton(onClick = { hint = true }) {
                Icon(Icons.Rounded.Lightbulb, null, tint = Sefira.Amber, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Show a hint", color = Sefira.Amber)
            }
        }
        Spacer(Modifier.height(16.dp))
        if (!locked) ChunkyButton("Check", ::check, Modifier.fillMaxWidth(), enabled = text.isNotBlank())
    }
}

/** Letter-by-letter comparison: correct letters green, wrong ones red. */
@Composable
private fun SpellingDiff(typed: String, correct: String) {
    val annotated = buildAnnotatedString {
        correct.forEachIndexed { i, ch ->
            val ok = typed.getOrNull(i)?.equals(ch, ignoreCase = true) == true
            withStyle(SpanStyle(color = if (ok) Sefira.Green else Sefira.Red, fontWeight = FontWeight.Bold)) { append(ch) }
        }
    }
    Text(annotated, style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 3.sp), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
}

// ====================================================================== sentence builder

@Composable
fun BuildStep(step: Step.Build, locked: Boolean, onAnswer: (Boolean) -> Unit) {
    // Tiles are tracked by index so repeated words ("the … the") stay distinct.
    val placed = remember(step.key) { mutableStateListOf<Int>() }
    val shake = remember(step.key) { ShakeState() }
    val scope = rememberCoroutineScope()
    val target = TextKit.tiles(step.sentence)
    val built = placed.map { step.shuffled[it] }
    val result = if (locked) built == target else null

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).then(StepPadding).padding(bottom = 24.dp)) {
        StepTitle("Build the sentence")
        Text("Tap the words in the right order.", style = MaterialTheme.typography.bodyMedium, color = Sefira.TextDim)
        Spacer(Modifier.height(18.dp))
        // Answer area, drawn as ruled lines like a notebook.
        val lineColor = Sefira.Outline
        FlowRow(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 132.dp)
                .shake(shake)
                .drawBehind {
                    val gap = 58.dp.toPx()
                    var y = gap
                    while (y < size.height) {
                        drawLine(lineColor, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1.5f)
                        y += gap
                    }
                }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            placed.forEach { i ->
                key(i) {
                    Tile(
                        step.shuffled[i],
                        color = when (result) { true -> Sefira.Green; false -> Sefira.Red; null -> Sefira.Text },
                        modifier = Modifier.appear(),
                        enabled = !locked,
                    ) { placed.remove(i) }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            step.shuffled.forEachIndexed { i, word ->
                val used = i in placed
                val a by animateFloatAsState(if (used) 0f else 1f, tween(180), label = "tile")
                Box(Modifier.graphicsLayer { alpha = 0.25f + 0.75f * a; scaleX = 0.9f + 0.1f * a; scaleY = 0.9f + 0.1f * a }) {
                    Tile(word, color = if (used) Sefira.TextMuted else Sefira.Text, enabled = !used && !locked) { placed.add(i) }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        if (!locked) {
            ChunkyButton("Check", {
                val ok = built == target
                if (!ok) scope.launch { shake.shake() }
                onAnswer(ok)
            }, Modifier.fillMaxWidth(), enabled = placed.size == step.shuffled.size)
        }
    }
}

@Composable
private fun Tile(text: String, color: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Sefira.SurfaceHigh)
            .border(1.dp, Sefira.OutlineStrong, RoundedCornerShape(14.dp))
            .pressable(onClick, enabled = enabled, pressedScale = 0.9f)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

// ====================================================================== speaking

@Composable
fun SpeakStep(step: Step.Speak, locked: Boolean, onSkip: () -> Unit, onAnswer: (Boolean, String?) -> Unit) {
    val context = LocalContext.current
    val listener = remember(step.key) { Listener(context) }
    val hearing by listener.state.collectAsState()
    val level by listener.level.collectAsState()
    var permission by remember { mutableStateOf(MicPermission.check(context)) }
    val askPermission = MicPermission.rememberRequest { permission = it; if (it) listener.start() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, step.key) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_PAUSE) { listener.stop(); listener.reset() }
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            listener.stop()
        }
    }

    val heardText = when (val h = hearing) {
        is Hearing.Heard -> h.text
        is Hearing.Partial -> h.text
        else -> null
    }
    val matches = heardText?.let { TextKit.matchSpoken(step.sentence, it) }
    val score = matches?.let { m -> if (m.isEmpty()) 0f else m.count { it }.toFloat() / m.size } ?: 0f

    LaunchedEffect(hearing) {
        val h = hearing
        if (h is Hearing.Heard && !locked) {
            delay(400)
            onAnswer(score >= 0.7f, h.text)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).then(StepPadding).padding(bottom = 260.dp)) {
        StepTitle("Read this aloud")
        Column(Modifier.fillMaxWidth().appear(1).clip(RoundedCornerShape(20.dp)).background(Sefira.Surface).padding(18.dp)) {
            val words = TextKit.tiles(step.sentence)
            val annotated = buildAnnotatedString {
                words.forEachIndexed { i, w ->
                    val color = when (matches?.getOrNull(i)) {
                        true -> Sefira.Green
                        false -> if (hearing is Hearing.Heard) Sefira.Red else Sefira.Text
                        null -> Sefira.Text
                    }
                    withStyle(SpanStyle(color = color)) { append(w) }
                    if (i < words.lastIndex) append(" ")
                }
            }
            Text(annotated, style = MaterialTheme.typography.headlineSmall.copy(lineHeight = 34.sp))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpeakButton(step.sentence, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                SpeakButton(step.sentence, size = 40.dp, slow = true, icon = Icons.Rounded.SlowMotionVideo, color = Sefira.Teal)
                Spacer(Modifier.width(12.dp))
                Text("Listen first", style = MaterialTheme.typography.bodySmall, color = Sefira.TextMuted)
            }
        }
        Spacer(Modifier.height(36.dp))
        val listening = hearing is Hearing.Listening || hearing is Hearing.Partial
        val ring by animateFloatAsState(if (listening) level else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "mic")
        val micColor = if (listening) Sefira.Red else MaterialTheme.colorScheme.primary
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(112.dp)
                    .drawBehind {
                        drawCircle(micColor.copy(alpha = 0.18f), radius = size.minDimension / 2 * (1f + ring * 0.45f))
                        drawCircle(micColor.copy(alpha = 0.10f), radius = size.minDimension / 2 * (1f + ring * 0.85f))
                    }
                    .clip(CircleShape)
                    .background(micColor)
                    .pressable({
                        when {
                            locked -> Unit
                            listening -> listener.stop().also { listener.reset() }
                            !permission -> askPermission()
                            else -> listener.start()
                        }
                    }, pressedScale = 0.9f),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Mic, "Speak", tint = Sefira.Bg, modifier = Modifier.size(48.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            when (val h = hearing) {
                Hearing.Idle -> if (listener.available) "Tap the mic and read the sentence" else "Speech recognition isn't available on this phone"
                Hearing.Listening -> "Listening…"
                is Hearing.Partial -> "\"${h.text}\""
                is Hearing.Heard -> "${(score * 100).toInt()}% of words recognised"
                is Hearing.Failed -> h.message
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (hearing is Hearing.Failed) Sefira.Amber else Sefira.TextDim,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!locked) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { listener.stop(); onSkip() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Can't speak now — skip", color = Sefira.TextMuted)
            }
        }
    }
}
