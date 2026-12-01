package com.muthukumar.fluency.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiObjects
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muthukumar.fluency.design.Sefira
import com.muthukumar.fluency.EnglishNav
import com.muthukumar.fluency.Tab
import com.muthukumar.fluency.data.ContentDb
import com.muthukumar.fluency.data.EnglishRepository
import com.muthukumar.fluency.data.Tip
import com.muthukumar.fluency.data.Word
import com.muthukumar.fluency.domain.LessonType
import com.muthukumar.fluency.domain.TextKit
import com.muthukumar.fluency.ui.components.ChunkyButton
import com.muthukumar.fluency.ui.components.GoalRing
import com.muthukumar.fluency.ui.components.Pill
import com.muthukumar.fluency.ui.components.SoftCard
import com.muthukumar.fluency.ui.components.SpeakButton
import com.muthukumar.fluency.ui.components.StreakFlame
import com.muthukumar.fluency.ui.components.appear
import com.muthukumar.fluency.ui.components.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(nav: EnglishNav, onTab: (Tab) -> Unit) {
    val context = LocalContext.current
    val repo = remember { EnglishRepository.get(context) }
    val progress by repo.progress.collectAsStateWithLifecycle()
    val settings by repo.settings.collectAsStateWithLifecycle()
    var wotd by remember { mutableStateOf<Word?>(null) }
    var tip by remember { mutableStateOf<Tip?>(null) }
    LaunchedEffect(progress.today) {
        withContext(Dispatchers.IO) {
            val db = ContentDb.get(context)
            wotd = db.wordOfTheDay(progress.today)
            tip = db.tips().let { if (it.isEmpty()) null else it[(progress.today % it.size).toInt()] }
        }
    }
    val greeting = remember {
        when (LocalTime.now().hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Hello, night owl"
        }
    }
    val goalDone = progress.todayXp >= settings.dailyGoal

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(greeting, style = MaterialTheme.typography.headlineSmall)
                Text("Let's grow your English", style = MaterialTheme.typography.bodySmall, color = Sefira.TextDim)
            }
            Row(
                Modifier.clip(CircleShape).background(Sefira.Flame.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StreakFlame(lit = progress.doneToday, size = 22.dp)
                Spacer(Modifier.width(4.dp))
                Text("${progress.streak}", style = MaterialTheme.typography.titleMedium, color = if (progress.doneToday) Sefira.Flame else Sefira.TextDim)
            }
            IconButton(onClick = nav.openSettings) { Icon(Icons.Rounded.Settings, "Settings", tint = Sefira.TextDim) }
        }

        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Spacer(Modifier.height(4.dp))
            // ---- daily goal hero
            SoftCard(Modifier.fillMaxWidth().appear(0), tint = MaterialTheme.colorScheme.primary) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GoalRing(progress.todayXp.toFloat() / settings.dailyGoal, Modifier.size(104.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (goalDone) {
                                    Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                } else {
                                    Text("${progress.todayXp}", style = MaterialTheme.typography.headlineMedium)
                                    Text("/ ${settings.dailyGoal} XP", style = MaterialTheme.typography.labelSmall, color = Sefira.TextDim)
                                }
                            }
                        }
                        Spacer(Modifier.width(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (goalDone) "Goal reached!" else "Daily goal", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                when {
                                    goalDone -> "Amazing work today. Extra practice still counts."
                                    progress.todayXp == 0 -> "One lesson takes about 5 minutes."
                                    else -> "${settings.dailyGoal - progress.todayXp} XP to go — you're nearly there."
                                },
                                style = MaterialTheme.typography.bodyMedium, color = Sefira.TextDim,
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    ChunkyButton(
                        if (progress.todayXp == 0) "Start today's lesson" else "Next lesson",
                        { nav.startLesson(LessonType.DAILY, null) },
                        Modifier.fillMaxWidth(),
                    )
                }
            }

            WeekStrip(progress.days.filterValues { it.xp > 0 }.keys, progress.today, Modifier.appear(1))

            // ---- reviews
            if (progress.dueCount > 0) {
                SoftCard(Modifier.fillMaxWidth().appear(2), tint = Sefira.Sky, onClick = { nav.startLesson(LessonType.REVIEW, null) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBlob(Icons.Rounded.Replay, Sefira.Sky)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${progress.dueCount} word${if (progress.dueCount == 1) "" else "s"} to review", style = MaterialTheme.typography.titleMedium)
                            Text("Refresh them before they fade", style = MaterialTheme.typography.bodySmall, color = Sefira.TextDim)
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Sefira.Sky)
                    }
                }
            }

            // ---- word of the day
            wotd?.let { w ->
                SoftCard(Modifier.fillMaxWidth().appear(3), tint = Sefira.Amber, onClick = { nav.openWord(w.id) }) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = Sefira.Amber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("WORD OF THE DAY", style = MaterialTheme.typography.labelMedium, color = Sefira.Amber)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(w.word, style = MaterialTheme.typography.headlineMedium)
                                Text(listOfNotNull(w.ipa?.let { "/$it/" }, w.pos).joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium, color = Sefira.TextDim)
                            }
                            SpeakButton(w.word, color = Sefira.Amber, size = 48.dp)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(TextKit.shortDefinition(w.definition, 160), style = MaterialTheme.typography.bodyLarge)
                        w.sentences.firstOrNull()?.let {
                            Spacer(Modifier.height(8.dp))
                            Text("“$it”", style = MaterialTheme.typography.bodyMedium, color = Sefira.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // ---- quick practice
            Text("QUICK PRACTICE", style = MaterialTheme.typography.labelMedium, color = Sefira.TextMuted, modifier = Modifier.padding(start = 4.dp, top = 6.dp).appear(4))
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp).appear(5),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            listOf(LessonType.GRAMMAR, LessonType.SPEAK, LessonType.SPELL, LessonType.IDIOMS, LessonType.BUILD).forEach { t ->
                val look = practiceLook(t)
                Column(
                    Modifier.width(132.dp).clip(RoundedCornerShape(22.dp)).background(look.color.copy(alpha = 0.14f))
                        .pressable({ nav.startLesson(t, null) }).padding(14.dp),
                ) {
                    IconBlob(look.icon, look.color, 40.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(t.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(
                Modifier.width(132.dp).clip(RoundedCornerShape(22.dp)).background(Sefira.SurfaceHigh)
                    .pressable({ onTab(Tab.PRACTICE) }).padding(14.dp),
            ) {
                IconBlob(Icons.AutoMirrored.Rounded.ArrowForward, Sefira.TextDim, 40.dp)
                Spacer(Modifier.height(12.dp))
                Text("All practice", style = MaterialTheme.typography.titleSmall)
            }
        }

        // ---- tip
        tip?.let { t ->
            SoftCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp).appear(6), tint = Sefira.Teal) {
                Row {
                    Icon(Icons.Rounded.EmojiObjects, null, tint = Sefira.Teal)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Tip · ${t.title}", style = MaterialTheme.typography.titleSmall, color = Sefira.Teal)
                        Spacer(Modifier.height(4.dp))
                        Text(t.body, style = MaterialTheme.typography.bodyMedium, color = Sefira.TextDim)
                    }
                }
            }
        }
    }
}

/** Mon–Sun row with a filled dot for each active day this week. */
@Composable
private fun WeekStrip(active: Set<Long>, today: Long, modifier: Modifier = Modifier) {
    val date = LocalDate.ofEpochDay(today)
    val monday = today - (date.dayOfWeek.value - 1)
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Sefira.Surface).padding(vertical = 12.dp, horizontal = 8.dp)) {
        (0 until 7).forEach { i ->
            val d = monday + i
            val on = d in active
            val isToday = d == today
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) MaterialTheme.colorScheme.primary else Sefira.TextMuted,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(
                        when {
                            on -> Sefira.Flame
                            isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            else -> Sefira.SurfaceHighest
                        }
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) Icon(Icons.Rounded.Check, null, tint = Sefira.Bg, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun IconBlob(icon: androidx.compose.ui.graphics.vector.ImageVector, color: androidx.compose.ui.graphics.Color, size: androidx.compose.ui.unit.Dp = 46.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.34f)).background(color.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = color, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
internal fun LevelPill(level: Int?) {
    if (level == null) return
    val l = com.muthukumar.fluency.data.Level.of(level)
    Pill(l.title, listOf(Sefira.Green, Sefira.Sky, Sefira.Violet, Sefira.Pink)[l.number - 1])
}
