package com.muthukumar.fluency.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Abc
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muthukumar.fluency.design.Sefira
import com.muthukumar.fluency.EnglishNav
import com.muthukumar.fluency.data.ContentDb
import com.muthukumar.fluency.domain.LessonBuilder
import com.muthukumar.fluency.domain.LessonType
import com.muthukumar.fluency.ui.components.appear
import com.muthukumar.fluency.ui.components.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PracticeLook(val icon: ImageVector, val color: Color)

fun practiceLook(t: LessonType): PracticeLook = when (t) {
    LessonType.DAILY -> PracticeLook(Icons.Rounded.WbSunny, Sefira.Flame)
    LessonType.REVIEW -> PracticeLook(Icons.Rounded.Replay, Sefira.Sky)
    LessonType.VOCAB -> PracticeLook(Icons.Rounded.Quiz, Sefira.Amber)
    LessonType.GRAMMAR -> PracticeLook(Icons.Rounded.EditNote, Sefira.Violet)
    LessonType.CONFUSABLES -> PracticeLook(Icons.AutoMirrored.Rounded.CompareArrows, Sefira.Rose)
    LessonType.IDIOMS -> PracticeLook(Icons.Rounded.FormatQuote, Sefira.Teal)
    LessonType.PHRASAL -> PracticeLook(Icons.Rounded.Shuffle, Sefira.Lime)
    LessonType.SPELL -> PracticeLook(Icons.Rounded.Hearing, Sefira.Sky)
    LessonType.BUILD -> PracticeLook(Icons.Rounded.Abc, Sefira.Gold)
    LessonType.SPEAK -> PracticeLook(Icons.Rounded.Mic, Sefira.Pink)
}

private val MODES = listOf(
    LessonType.VOCAB, LessonType.GRAMMAR, LessonType.SPEAK, LessonType.SPELL,
    LessonType.BUILD, LessonType.CONFUSABLES, LessonType.IDIOMS, LessonType.PHRASAL,
)

@Composable
fun PracticeScreen(nav: EnglishNav) {
    val context = LocalContext.current
    val topics by produceState(emptyList<Pair<String, Int>>()) {
        value = withContext(Dispatchers.IO) {
            ContentDb.get(context).grammarTopics().filter { it.first != LessonBuilder.CONFUSING }
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column(Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp)) {
                Text("Practice", style = MaterialTheme.typography.headlineSmall)
                Text("Pick a skill. Each round takes 2–4 minutes.", style = MaterialTheme.typography.bodySmall, color = Sefira.TextDim)
            }
        }
        itemsIndexed(MODES) { i, t ->
            val look = practiceLook(t)
            Column(
                Modifier
                    .appear(i)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Sefira.Surface)
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(look.color.copy(alpha = 0.22f), Color.Transparent)))
                    .pressable({ nav.startLesson(t, null) })
                    .padding(16.dp),
            ) {
                IconBlob(look.icon, look.color, 50.dp)
                Spacer(Modifier.weight(1f))
                Text(t.title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(t.subtitle, style = MaterialTheme.typography.bodySmall, color = Sefira.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (topics.isNotEmpty()) {
            item(span = { GridItemSpan(2) }) {
                Column(Modifier.padding(top = 8.dp).appear(MODES.size)) {
                    Text("GRAMMAR BY TOPIC", style = MaterialTheme.typography.labelMedium, color = Sefira.TextMuted, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        topics.forEach { (topic, count) ->
                            Row(
                                Modifier.clip(CircleShape).background(Sefira.Violet.copy(alpha = 0.14f))
                                    .pressable({ nav.startLesson(LessonType.GRAMMAR, topic) })
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                            ) {
                                Text(topic, style = MaterialTheme.typography.labelLarge, color = Sefira.Text)
                                Spacer(Modifier.width(6.dp))
                                Text("$count", style = MaterialTheme.typography.labelLarge, color = Sefira.Violet)
                            }
                        }
                    }
                }
            }
        }
    }
}
