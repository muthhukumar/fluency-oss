package com.muthukumar.fluency.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.muthukumar.fluency.design.Sefira
import com.muthukumar.fluency.design.readableOn
import com.muthukumar.fluency.speech.Voice
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Squishes slightly while pressed — makes every tappable card feel alive. */
fun Modifier.pressable(
    onClick: () -> Unit,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** Fades and slides content up the first time it appears; [index] staggers lists. */
fun Modifier.appear(index: Int = 0): Modifier = composed {
    var shown by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        if (shown) 1f else 0f,
        tween(420, delayMillis = (index * 60).coerceAtMost(480), easing = FastOutSlowInEasing),
        label = "appear",
    )
    LaunchedEffect(Unit) { shown = true }
    graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 28.dp.toPx()
    }
}

/**
 * The big friendly button: a solid pill with a darker "ledge" underneath that it sinks
 * into when pressed.
 */
@Composable
fun ChunkyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ledge = 4.dp
    val sink by animateFloatAsState(if (pressed && enabled) 1f else 0f, spring(stiffness = Spring.StiffnessHigh), label = "sink")
    val fill = if (enabled) color else Sefira.SurfaceHighest
    val content = if (enabled) readableOn(color) else Sefira.TextMuted
    Box(
        modifier
            .heightIn(min = 56.dp)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(top = ledge)
                .clip(RoundedCornerShape(18.dp))
                .background(darken(fill, 0.28f)),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, (sink * ledge.toPx()).roundToInt()) }
                .padding(bottom = ledge)
                .clip(RoundedCornerShape(18.dp))
                .background(fill)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = content, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text.uppercase(), color = content, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

fun darken(c: Color, by: Float) = Color(c.red * (1 - by), c.green * (1 - by), c.blue * (1 - by), c.alpha)

/** A soft, rounded card with a tinted gradient wash. */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    tint: Color = Sefira.Primary,
    onClick: (() -> Unit)? = null,
    padding: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .then(if (onClick != null) Modifier.pressable(onClick) else Modifier)
            .clip(shape)
            .background(Sefira.Surface)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.20f), tint.copy(alpha = 0.04f))))
            .drawBehind {
                drawRoundRect(
                    color = tint.copy(alpha = 0.28f),
                    cornerRadius = CornerRadius(24.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
            }
            .padding(padding),
        content = content,
    )
}

/** Small rounded label. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Speaker button that pulses while its text is being spoken. */
@Composable
fun SpeakButton(
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    slow: Boolean = false,
    icon: ImageVector = Icons.AutoMirrored.Rounded.VolumeUp,
) {
    val context = LocalContext.current
    val voice = remember { Voice.get(context) }
    val speaking by voice.speaking.collectAsState()
    val active = speaking == text
    val pulse = rememberInfiniteTransition(label = "speak")
    val ring by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "ring")
    Box(
        modifier
            .size(size)
            .drawBehind {
                if (active) {
                    drawCircle(color.copy(alpha = 0.35f * (1 - ring)), radius = this.size.minDimension / 2 * (1f + ring * 0.6f))
                }
            }
            .clip(CircleShape)
            .background(color.copy(alpha = if (active) 0.32f else 0.18f))
            .pressable({ voice.speak(text, slow) }, pressedScale = 0.88f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = "Listen", tint = color, modifier = Modifier.size(size * 0.5f))
    }
}

/** Ring that fills toward the daily goal. */
@Composable
fun GoalRing(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    stroke: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit = {},
) {
    var start by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { start = true }
    val p by animateFloatAsState(
        if (start) progress.coerceIn(0f, 1f) else 0f,
        tween(1100, easing = FastOutSlowInEasing),
        label = "ring",
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val arcSize = Size(size.width - s, size.height - s)
            val tl = Offset(s / 2, s / 2)
            drawArc(Sefira.SurfaceHighest, -90f, 360f, false, tl, arcSize, style = Stroke(s, cap = StrokeCap.Round))
            if (p > 0f) {
                drawArc(
                    Brush.sweepGradient(listOf(color.copy(alpha = 0.6f), color, color.copy(alpha = 0.6f))),
                    -90f, 360f * p, false, tl, arcSize, style = Stroke(s, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

/** Flame that flickers when the streak is alive today. */
@Composable
fun StreakFlame(lit: Boolean, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    val t = rememberInfiniteTransition(label = "flame")
    val flicker by t.animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "flicker")
    Icon(
        Icons.Rounded.LocalFireDepartment,
        contentDescription = null,
        tint = if (lit) Sefira.Flame else Sefira.TextMuted,
        modifier = modifier.size(size).scale(if (lit) flicker else 1f),
    )
}

/** Number that counts up/down smoothly. */
@Composable
fun CountUp(value: Int, style: androidx.compose.ui.text.TextStyle, color: Color = Color.Unspecified, prefix: String = "", suffix: String = "") {
    var target by remember { mutableStateOf(0) }
    LaunchedEffect(value) { target = value }
    val shown by animateIntAsState(target, tween(900, easing = FastOutSlowInEasing), label = "count")
    Text("$prefix$shown$suffix", style = style, color = color)
}

/** Lesson progress bar with a soft highlight stripe. */
@Composable
fun LessonProgress(progress: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), label = "progress")
    Box(
        modifier
            .height(16.dp)
            .clip(CircleShape)
            .background(Sefira.SurfaceHighest),
    ) {
        Box(
            Modifier
                .fillMaxWidth(p)
                .fillMaxSize()
                .clip(CircleShape)
                .background(color),
        ) {
            Box(
                Modifier
                    .padding(start = 8.dp, end = 8.dp, top = 4.dp)
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.3f)),
            )
        }
    }
}

/** Shake offset for wrong answers: call [ShakeState.shake] and apply [ShakeState.offset]. */
class ShakeState {
    val anim = Animatable(0f)
    suspend fun shake() {
        for (x in listOf(14f, -12f, 9f, -6f, 3f, 0f)) anim.animateTo(x, tween(55))
    }
}

fun Modifier.shake(state: ShakeState) = graphicsLayer { translationX = state.anim.value * density }

/** Burst of confetti — plays once when [play] turns true. */
@Composable
fun Confetti(play: Boolean, modifier: Modifier = Modifier) {
    val colors = listOf(Sefira.Flame, Sefira.Amber, Sefira.Teal, Sefira.Sky, Sefira.Pink, Sefira.Green, Sefira.Violet)
    val pieces = remember {
        List(90) {
            val angle = Random.nextDouble(-Math.PI * 0.95, -Math.PI * 0.05)
            val speed = Random.nextDouble(0.6, 1.4).toFloat()
            Piece(
                vx = (cos(angle) * speed).toFloat(), vy = (sin(angle) * speed).toFloat(),
                color = colors[it % colors.size], spin = Random.nextFloat() * 720f - 360f,
                w = Random.nextInt(6, 12).toFloat(), h = Random.nextInt(10, 18).toFloat(),
            )
        }
    }
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(play) {
        if (!play) return@LaunchedEffect
        val a = Animatable(0f)
        a.animateTo(1f, tween(2600, easing = LinearEasing)) { t = value }
    }
    if (!play || t >= 1f) return
    Canvas(modifier.fillMaxSize()) {
        val origin = Offset(size.width / 2, size.height * 0.42f)
        val dist = size.minDimension * 0.9f
        pieces.forEach { p ->
            val x = origin.x + p.vx * dist * t
            val y = origin.y + p.vy * dist * t + 1.4f * size.height * t * t
            val alpha = (1f - t).coerceIn(0f, 1f)
            rotate(p.spin * t, Offset(x, y)) {
                drawRect(p.color.copy(alpha = alpha), Offset(x - p.w / 2, y - p.h / 2), Size(p.w * density / 2, p.h * density / 2))
            }
        }
    }
}

private class Piece(val vx: Float, val vy: Float, val color: Color, val spin: Float, val w: Float, val h: Float)

/** Row of evenly sized stat blocks. */
@Composable
fun StatRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
}
