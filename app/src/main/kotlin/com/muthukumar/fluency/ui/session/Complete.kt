package com.muthukumar.fluency.ui.session

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.muthukumar.fluency.design.Sefira
import com.muthukumar.fluency.domain.Lesson
import com.muthukumar.fluency.ui.components.ChunkyButton
import com.muthukumar.fluency.ui.components.Confetti
import com.muthukumar.fluency.ui.components.CountUp
import com.muthukumar.fluency.ui.components.appear

/** Celebration screen at the end of a lesson. */
@Composable
fun LessonComplete(lesson: Lesson, xp: Int, accuracy: Float, learned: Int, questions: Int, onDone: () -> Unit) {
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { go = true }
    val trophy by animateFloatAsState(if (go) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow), label = "trophy")
    val pct = (accuracy * 100).toInt()
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(24.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(140.dp).graphicsLayer { scaleX = trophy; scaleY = trophy; rotationZ = (1 - trophy) * -30f }
                    .clip(CircleShape).background(Sefira.Amber.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.EmojiEvents, null, tint = Sefira.Amber, modifier = Modifier.size(84.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(
                if (pct >= 100) "Flawless!" else "${lesson.type.title} complete!",
                style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.appear(1),
            )
            Text(
                when {
                    pct >= 90 -> "You're on fire. Keep it up!"
                    pct >= 60 -> "Solid work — mistakes are how we learn."
                    else -> "Every lesson makes you better. See you tomorrow!"
                },
                style = MaterialTheme.typography.bodyLarge, color = Sefira.TextDim, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp).appear(2),
            )
            Spacer(Modifier.height(28.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ResultTile("XP", xp, "+", "", Sefira.Amber, Modifier.weight(1f).appear(3))
                ResultTile("Accuracy", pct, "", "%", Sefira.Green, Modifier.weight(1f).appear(4))
                if (learned > 0) ResultTile("New words", learned, "", "", Sefira.Sky, Modifier.weight(1f).appear(5))
                else ResultTile("Questions", questions, "", "", Sefira.Sky, Modifier.weight(1f).appear(5))
            }
            Spacer(Modifier.height(36.dp))
            ChunkyButton("Continue", onDone, Modifier.fillMaxWidth())
        }
        Confetti(go)
    }
}

@Composable
private fun ResultTile(label: String, value: Int, prefix: String, suffix: String, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(color.copy(alpha = 0.14f)).padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = color)
        Spacer(Modifier.height(4.dp))
        CountUp(value, MaterialTheme.typography.headlineSmall, Sefira.Text, prefix, suffix)
    }
}

/** Microphone permission helpers for the speaking exercise. */
object MicPermission {
    fun check(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    @Composable
    fun rememberRequest(onResult: (Boolean) -> Unit): () -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onResult)
        return { launcher.launch(Manifest.permission.RECORD_AUDIO) }
    }
}
