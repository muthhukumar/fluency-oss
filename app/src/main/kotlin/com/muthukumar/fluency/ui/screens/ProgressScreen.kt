package com.muthukumar.fluency.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muthukumar.fluency.design.Sefira
import com.muthukumar.fluency.data.EnglishRepository
import com.muthukumar.fluency.domain.Skill
import com.muthukumar.fluency.domain.Stage
import com.muthukumar.fluency.ui.components.CountUp
import com.muthukumar.fluency.ui.components.appear
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ProgressScreen() {
    val context = LocalContext.current
    val repo = remember { EnglishRepository.get(context) }
    val p by repo.progress.collectAsStateWithLifecycle()
    val settings by repo.settings.collectAsStateWithLifecycle()
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { go = true }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Your progress", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 4.dp, top = 4.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Day streak", p.streak, Icons.Rounded.LocalFireDepartment, Sefira.Flame, Modifier.weight(1f).appear(0))
            Stat("Best streak", p.longestStreak, Icons.Rounded.EmojiEvents, Sefira.Amber, Modifier.weight(1f).appear(1))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Total XP", p.totalXp, Icons.Rounded.Bolt, Sefira.Violet, Modifier.weight(1f).appear(2))
            Stat("Words learned", p.learnedCount, Icons.Rounded.School, Sefira.Green, Modifier.weight(1f).appear(3))
        }

        // ---- last 7 days
        Card("This week", Modifier.appear(4)) {
            val days = (6 downTo 0).map { p.today - it }
            val max = maxOf(settings.dailyGoal, days.maxOf { p.days[it]?.xp ?: 0 }).toFloat()
            Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                days.forEachIndexed { i, d ->
                    val xp = p.days[d]?.xp ?: 0
                    val h by animateFloatAsState(if (go) xp / max else 0f, tween(700, delayMillis = i * 70, easing = FastOutSlowInEasing), label = "bar")
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        if (xp > 0) Text("$xp", style = MaterialTheme.typography.labelSmall, color = Sefira.TextDim)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.weight(1f, fill = false).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            Box(
                                Modifier.fillMaxWidth().fillMaxHeight(h.coerceAtLeast(0.02f))
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (xp >= settings.dailyGoal) Sefira.Flame else if (xp > 0) Sefira.Flame.copy(alpha = 0.55f) else Sefira.SurfaceHighest),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (d == p.today) MaterialTheme.colorScheme.primary else Sefira.TextMuted,
                        )
                    }
                }
            }
        }

        // ---- activity calendar
        Card("Last 16 weeks", Modifier.appear(5)) {
            val weeks = 16
            val todayDate = LocalDate.ofEpochDay(p.today)
            val lastMonday = p.today - (todayDate.dayOfWeek.value - 1)
            val first = lastMonday - (weeks - 1) * 7
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                (0 until weeks).forEach { w ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        (0 until 7).forEach { dow ->
                            val d = first + w * 7 + dow
                            val xp = p.days[d]?.xp ?: 0
                            val c = when {
                                d > p.today -> Color.Transparent
                                xp == 0 -> Sefira.SurfaceHighest
                                xp < settings.dailyGoal / 2 -> Sefira.Flame.copy(alpha = 0.35f)
                                xp < settings.dailyGoal -> Sefira.Flame.copy(alpha = 0.65f)
                                else -> Sefira.Flame
                            }
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(3.dp)).background(c))
                        }
                    }
                }
            }
        }

        // ---- vocabulary stages
        Card("Vocabulary", Modifier.appear(6)) {
            val counts = p.stageCounts()
            val total = listOf(Stage.LEARNING, Stage.FAMILIAR, Stage.MASTERED).sumOf { counts[it] ?: 0 }.coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(Sefira.SurfaceHighest)) {
                listOf(Stage.LEARNING, Stage.FAMILIAR, Stage.MASTERED).forEach { s ->
                    val f by animateFloatAsState(if (go) (counts[s] ?: 0).toFloat() / total else 0f, tween(900), label = "stage")
                    if (f > 0f) Box(Modifier.weight(f).fillMaxHeight().background(stageColor(s)))
                }
                val rest = if (counts.values.sum() == 0) 1f else 0.0001f
                Box(Modifier.weight(rest).fillMaxHeight())
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(Stage.LEARNING, Stage.FAMILIAR, Stage.MASTERED).forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(stageColor(s)))
                        Spacer(Modifier.width(6.dp))
                        Text("${s.label} ${counts[s] ?: 0}", style = MaterialTheme.typography.bodySmall, color = Sefira.TextDim)
                    }
                }
            }
        }

        // ---- skills
        Card("Accuracy by skill", Modifier.appear(7)) {
            val skills = Skill.entries.mapNotNull { s -> p.skills[s.name]?.let { s to it } }
            if (skills.isEmpty()) {
                Text("Finish a lesson to see your strengths.", style = MaterialTheme.typography.bodyMedium, color = Sefira.TextMuted)
            }
            skills.forEachIndexed { i, (skill, stat) ->
                val (correct, answered) = stat
                val pct = if (answered == 0) 0f else correct.toFloat() / answered
                val f by animateFloatAsState(if (go) pct else 0f, tween(800, delayMillis = i * 80), label = "skill")
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row {
                        Text(skill.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${(pct * 100).toInt()}%  ·  $answered", style = MaterialTheme.typography.bodySmall, color = Sefira.TextDim)
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Sefira.SurfaceHighest)) {
                        Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(CircleShape).background(
                            when { pct >= 0.8f -> Sefira.Green; pct >= 0.6f -> Sefira.Amber; else -> Sefira.Rose }
                        ))
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, icon: ImageVector, color: Color, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(22.dp)).background(color.copy(alpha = 0.13f)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            CountUp(value, MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.labelMedium, color = Sefira.TextDim)
        }
    }
}

@Composable
private fun Card(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Sefira.Surface).padding(16.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(14.dp))
        content()
    }
}
