package com.muthukumar.fluency.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muthukumar.fluency.design.Sefira
import com.muthukumar.fluency.EnglishNav
import com.muthukumar.fluency.data.ContentDb
import com.muthukumar.fluency.data.EnglishRepository
import com.muthukumar.fluency.data.Entry
import com.muthukumar.fluency.data.EntryHit
import com.muthukumar.fluency.data.Phrase
import com.muthukumar.fluency.data.PhraseKind
import com.muthukumar.fluency.data.Word
import com.muthukumar.fluency.domain.Srs
import com.muthukumar.fluency.domain.Stage
import com.muthukumar.fluency.domain.TextKit
import com.muthukumar.fluency.ui.components.Pill
import com.muthukumar.fluency.ui.components.SpeakButton
import com.muthukumar.fluency.ui.components.appear
import com.muthukumar.fluency.ui.components.pressable
import com.muthukumar.fluency.ui.session.highlight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class WordsTab(val label: String) { MINE("My words"), SAVED("Saved"), IDIOMS("Idioms"), PHRASAL("Phrasal verbs") }

@Composable
fun WordsScreen(nav: EnglishNav) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(WordsTab.MINE) }
    val hits by produceState(emptyList<EntryHit>(), query) {
        if (query.isBlank()) { value = emptyList(); return@produceState }
        delay(150) // debounce typing
        value = withContext(Dispatchers.IO) { ContentDb.get(context).search(query) }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 12.dp)) {
            Text("Words", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search 120,000+ words, offline") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") }
                },
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Sefira.Outline, unfocusedContainerColor = Sefira.Surface, focusedContainerColor = Sefira.Surface),
            )
        }
        if (query.isNotBlank()) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(hits, key = { _, h -> h.id }) { i, h ->
                    HitRow(h, Modifier.appear(i).animateItem()) { nav.openWord(h.id) }
                }
                if (hits.isEmpty()) item { Text("No matches", color = Sefira.TextMuted, modifier = Modifier.padding(8.dp)) }
            }
        } else {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WordsTab.entries.forEach { t ->
                    val on = t == tab
                    Text(
                        t.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) Sefira.Bg else Sefira.TextDim,
                        modifier = Modifier.clip(CircleShape)
                            .background(if (on) MaterialTheme.colorScheme.primary else Sefira.Surface)
                            .pressable({ tab = t })
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
            when (tab) {
                WordsTab.MINE -> MyWords(nav, saved = false)
                WordsTab.SAVED -> MyWords(nav, saved = true)
                WordsTab.IDIOMS -> Phrasebook(PhraseKind.IDIOM)
                WordsTab.PHRASAL -> Phrasebook(PhraseKind.PHRASAL)
            }
        }
    }
}

@Composable
private fun HitRow(h: EntryHit, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Sefira.Surface).pressable(onClick, pressedScale = 0.98f).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(h.word, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Text(h.pos, style = MaterialTheme.typography.bodySmall, color = Sefira.TextMuted, fontStyle = FontStyle.Italic, modifier = Modifier.weight(1f))
            LevelPill(h.level)
        }
        Spacer(Modifier.height(2.dp))
        Text(TextKit.shortDefinition(h.definition, 120), style = MaterialTheme.typography.bodyMedium, color = Sefira.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MyWords(nav: EnglishNav, saved: Boolean) {
    val context = LocalContext.current
    val repo = remember { EnglishRepository.get(context) }
    val progress by repo.progress.collectAsStateWithLifecycle()
    var stage by rememberSaveable { mutableStateOf<Stage?>(null) }
    val ids = remember(progress, saved, stage) {
        if (saved) progress.saved
        else progress.cards.values
            .filter { it.box > 0 && (stage == null || Srs.stage(it.box) == stage) }
            .sortedByDescending { it.added }
            .take(400)
            .map { it.wordId }
    }
    val words by produceState(emptyList<Word>(), ids) {
        value = withContext(Dispatchers.IO) { ContentDb.get(context).words(ids) }
    }
    val savedEntries by produceState(emptyList<EntryHit>(), ids, saved) {
        if (!saved) return@produceState
        value = withContext(Dispatchers.IO) {
            val db = ContentDb.get(context)
            ids.mapNotNull { id -> db.entry(id)?.let { e -> EntryHit(e.id, e.word, e.senses.firstOrNull()?.pos ?: "", e.senses.firstOrNull()?.definition ?: "", e.level) } }
        }
    }

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!saved) {
            item {
                val counts = progress.stageCounts()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                    listOf(null, Stage.LEARNING, Stage.FAMILIAR, Stage.MASTERED).forEach { s ->
                        val on = s == stage
                        val n = if (s == null) progress.learnedCount else counts[s] ?: 0
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .background(if (on) stageColor(s).copy(alpha = 0.22f) else Sefira.Surface)
                                .pressable({ stage = s }).padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("$n", style = MaterialTheme.typography.titleLarge, color = stageColor(s))
                            Text(s?.label ?: "All", style = MaterialTheme.typography.labelSmall, color = Sefira.TextDim)
                        }
                    }
                }
            }
        }
        if (saved) {
            itemsIndexed(savedEntries, key = { _, h -> h.id }) { i, h -> HitRow(h, Modifier.appear(i)) { nav.openWord(h.id) } }
        } else {
            itemsIndexed(words, key = { _, w -> w.id }) { i, w ->
                val box = progress.cards[w.id]?.box ?: 0
                Row(
                    Modifier.appear(i).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Sefira.Surface)
                        .pressable({ nav.openWord(w.id) }, pressedScale = 0.98f).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(w.word, style = MaterialTheme.typography.titleMedium)
                        Text(TextKit.shortDefinition(w.definition, 80), style = MaterialTheme.typography.bodySmall, color = Sefira.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(10.dp))
                    StageDots(box)
                }
            }
        }
        val empty = if (saved) savedEntries.isEmpty() else words.isEmpty()
        if (empty) {
            item {
                Text(
                    if (saved) "Tap the bookmark on any word to save it here." else "Words you learn in lessons will appear here.",
                    color = Sefira.TextMuted, modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

fun stageColor(s: Stage?) = when (s) {
    null -> Sefira.Text
    Stage.NEW -> Sefira.TextDim
    Stage.LEARNING -> Sefira.Amber
    Stage.FAMILIAR -> Sefira.Sky
    Stage.MASTERED -> Sefira.Green
}

/** Five dots filling up as a word moves toward mastery. */
@Composable
fun StageDots(box: Int) {
    val filled = (box * 5 / Srs.MASTERED_BOX).coerceIn(0, 5)
    val color = stageColor(Srs.stage(box))
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(5) { i ->
            Box(Modifier.size(7.dp).clip(CircleShape).background(if (i < filled) color else Sefira.SurfaceHighest))
        }
    }
}

@Composable
private fun Phrasebook(kind: PhraseKind) {
    val context = LocalContext.current
    val phrases by produceState(emptyList<Phrase>(), kind) {
        value = withContext(Dispatchers.IO) { ContentDb.get(context).phrases(kind) }
    }
    var open by remember { mutableStateOf<Int?>(null) }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(phrases, key = { _, p -> p.id }) { i, p ->
            val expanded = open == p.id
            Column(
                Modifier.appear(i).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(if (expanded) Sefira.SurfaceHigh else Sefira.Surface)
                    .pressable({ open = if (expanded) null else p.id }, pressedScale = 0.98f)
                    .animateContentSize(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.phrase, style = MaterialTheme.typography.titleMedium)
                        Text(p.meaning.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = Sefira.TextDim,
                            maxLines = if (expanded) 4 else 1, overflow = TextOverflow.Ellipsis)
                    }
                    SpeakButton(p.phrase, size = 38.dp)
                }
                AnimatedVisibility(expanded, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("“${p.example}”", style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        SpeakButton(p.example, size = 34.dp, color = Sefira.Teal)
                    }
                }
            }
        }
    }
}

// ====================================================================== word detail

@Composable
fun WordDetailScreen(id: Int, nav: EnglishNav) {
    val context = LocalContext.current
    val repo = remember { EnglishRepository.get(context) }
    val progress by repo.progress.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val entry by produceState<Entry?>(null, id) {
        value = withContext(Dispatchers.IO) { ContentDb.get(context).entry(id) }
    }
    val e = entry
    val card = progress.cards[id]
    val saved = id in progress.saved

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { repo.setSaved(id, !saved) }) {
                Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "Save",
                    tint = if (saved) MaterialTheme.colorScheme.primary else Sefira.TextDim)
            }
        }
        if (e == null) return@Column
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.appear(0)) {
                Column(Modifier.weight(1f)) {
                    Text(e.word, style = MaterialTheme.typography.displaySmall)
                    val ipa = listOfNotNull(e.ipa?.let { "US /$it/" }, e.ipaGb?.let { "UK /$it/" }).joinToString("   ")
                    if (ipa.isNotEmpty()) Text(ipa, style = MaterialTheme.typography.bodyLarge, color = Sefira.TextDim)
                }
                SpeakButton(e.word, size = 54.dp)
                Spacer(Modifier.width(10.dp))
                SpeakButton(e.word, size = 44.dp, slow = true, icon = Icons.Rounded.SlowMotionVideo, color = Sefira.Teal)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.appear(1)) {
                LevelPill(e.level)
                if (card != null && card.box > 0) {
                    Pill(Srs.stage(card.box).label, stageColor(Srs.stage(card.box)))
                    StageDots(card.box)
                } else if (e.level != null) {
                    TextButton(onClick = { repo.introduce(listOf(id)) }) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add to my words")
                    }
                }
            }
            var n = 0
            e.senses.groupBy { it.pos }.forEach { (pos, senses) ->
                Spacer(Modifier.height(22.dp))
                Text(pos.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.appear(2 + n))
                senses.take(8).forEachIndexed { i, s ->
                    Column(Modifier.padding(top = 12.dp).appear(3 + n++)) {
                        Row {
                            Text("${i + 1}.", style = MaterialTheme.typography.bodyLarge, color = Sefira.TextMuted, modifier = Modifier.width(26.dp))
                            Column {
                                Text(s.definition.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyLarge)
                                s.examples.take(2).forEach {
                                    Text("“$it”", style = MaterialTheme.typography.bodyMedium, color = Sefira.TextDim, fontStyle = FontStyle.Italic, modifier = Modifier.padding(top = 4.dp))
                                }
                                if (s.synonyms.isNotEmpty() || s.antonyms.isNotEmpty()) {
                                    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        s.synonyms.forEach { syn -> RelatedChip(syn, Sefira.Teal) { scope.launch { open(context, syn, nav) } } }
                                        s.antonyms.forEach { ant -> RelatedChip("≠ $ant", Sefira.Rose) { scope.launch { open(context, ant, nav) } } }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (e.sentences.isNotEmpty()) {
                Spacer(Modifier.height(26.dp))
                Text("IN REAL SENTENCES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                e.sentences.forEach { s ->
                    Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Sefira.Surface).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(highlight(s, e.word), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        SpeakButton(s, size = 36.dp)
                    }
                }
            }
        }
    }
}

private suspend fun open(context: android.content.Context, word: String, nav: EnglishNav) {
    val id = withContext(Dispatchers.IO) { ContentDb.get(context).lookupId(word) } ?: return
    nav.openWord(id)
}

@Composable
private fun RelatedChip(text: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.14f)).pressable(onClick).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
