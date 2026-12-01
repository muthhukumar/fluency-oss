package com.muthukumar.fluency

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muthukumar.fluency.design.ModuleAccent
import com.muthukumar.fluency.design.Sefira
import com.muthukumar.fluency.design.SefiraTheme
import com.muthukumar.fluency.data.ContentDb
import com.muthukumar.fluency.data.EnglishRepository
import com.muthukumar.fluency.data.PhraseKind
import com.muthukumar.fluency.domain.Lesson
import com.muthukumar.fluency.domain.LessonBuilder
import com.muthukumar.fluency.domain.LessonType
import com.muthukumar.fluency.nav.DeepLink
import com.muthukumar.fluency.speech.Voice
import com.muthukumar.fluency.ui.components.ChunkyButton
import com.muthukumar.fluency.ui.screens.HomeScreen
import com.muthukumar.fluency.ui.screens.OnboardingScreen
import com.muthukumar.fluency.ui.screens.PracticeScreen
import com.muthukumar.fluency.ui.screens.ProgressScreen
import com.muthukumar.fluency.ui.screens.SettingsScreen
import com.muthukumar.fluency.ui.screens.WordDetailScreen
import com.muthukumar.fluency.ui.screens.WordsScreen
import com.muthukumar.fluency.ui.session.SessionScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Tabs : Screen
    data class Session(val lesson: Lesson) : Screen
    data class Word(val id: Int) : Screen
    data object Settings : Screen
}

enum class Tab(val label: String) { TODAY("Today"), PRACTICE("Practice"), WORDS("Words"), PROGRESS("Progress") }

/** Navigation actions shared by every screen of the module. */
class EnglishNav(
    val openWord: (Int) -> Unit,
    val startLesson: (LessonType, String?) -> Unit,
    val openSettings: () -> Unit,
    val back: () -> Unit,
)

/** Entry point of the English module. */
@Composable
fun EnglishRoot() {
    SefiraTheme(ModuleAccent.English.color) { EnglishApp() }
}

@Composable
private fun EnglishApp() {
    val context = LocalContext.current
    val repo = remember { EnglishRepository.get(context) }
    val content by repo.content.collectAsStateWithLifecycle()
    val contentError by repo.contentError.collectAsStateWithLifecycle()
    val settings by repo.settings.collectAsStateWithLifecycle()
    val openToday by DeepLink.openToday.collectAsStateWithLifecycle()
    val ttsReady by Voice.get(context).ready.collectAsStateWithLifecycle()
    val stack = remember { mutableStateListOf<Screen>(Screen.Tabs) }
    var tab by remember { mutableStateOf(Tab.TODAY) }
    var starting by remember { mutableStateOf(false) }
    var ttsWarned by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    // Warm up text-to-speech early so the first word speaks instantly.
    LaunchedEffect(settings.accent, settings.speechRate) { Voice.get(context).configure(settings.accent, settings.speechRate) }
    LaunchedEffect(settings.autoSpeak) { Voice.get(context).autoSpeak = settings.autoSpeak }
    // The day may roll over while the app sits in the background.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) repo.reload() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    fun push(s: Screen) = stack.add(s)
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    // A notification tap should return to Today, even if the app was left mid-lesson.
    LaunchedEffect(openToday, settings.onboarded, content != null) {
        if (openToday && settings.onboarded && content != null) {
            while (stack.size > 1) pop()
            tab = Tab.TODAY
            DeepLink.consume()
        }
    }

    // On a phone with no TTS engine, speaker buttons would silently do nothing.
    LaunchedEffect(ttsReady, settings.onboarded, content != null) {
        if (settings.onboarded && content != null && !ttsReady && !ttsWarned) {
            delay(2500)
            if (!Voice.get(context).ready.value) {
                ttsWarned = true
                snackbar.showSnackbar("Text-to-speech isn't installed — check Settings › Accessibility")
            }
        }
    }

    val nav = remember {
        EnglishNav(
            openWord = { push(Screen.Word(it)) },
            startLesson = { type, topic ->
                if (!starting) {
                    starting = true
                    scope.launch {
                        val lesson = runCatching { buildLesson(context, repo, type, topic) }.getOrNull()
                        starting = false
                        if (lesson == null || lesson.steps.isEmpty()) {
                            snackbar.showSnackbar(
                                if (type == LessonType.REVIEW) "Nothing to review right now — learn some new words!"
                                else "Couldn't prepare that lesson. Try again."
                            )
                        } else {
                            push(Screen.Session(lesson))
                        }
                    }
                }
            },
            openSettings = { push(Screen.Settings) },
            back = { pop() },
        )
    }

    BackHandler(enabled = stack.size > 1 && stack.last() !is Screen.Session) { pop() }
    BackHandler(enabled = stack.size == 1 && tab != Tab.TODAY) { tab = Tab.TODAY }

    Surface(Modifier.fillMaxSize(), color = Sefira.Bg, contentColor = Sefira.Text) {
        when {
            content == null && contentError -> ContentError { repo.retryContent() }
            content == null -> Loading()
            !settings.onboarded -> Box(Modifier.safeDrawingPadding()) {
                OnboardingScreen { level, goal ->
                    repo.updateSettings { it.copy(onboarded = true, level = level, dailyGoal = goal) }
                }
            }
            else -> {
                var depth by remember { mutableStateOf(stack.size) }
                val current = stack.last()
                AnimatedContent(
                    targetState = current,
                    transitionSpec = {
                        val forward = stack.size >= depth
                        depth = stack.size
                        if (forward) {
                            (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(260))) togetherWith
                                (slideOutHorizontally(tween(320)) { -it / 6 } + fadeOut(tween(200)))
                        } else {
                            (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(260))) togetherWith
                                (slideOutHorizontally(tween(320)) { it / 3 } + fadeOut(tween(200)))
                        }
                    },
                    contentKey = { s -> if (s is Screen.Session) "session-${System.identityHashCode(s.lesson)}" else s },
                    label = "nav",
                ) { screen ->
                    when (screen) {
                        Screen.Tabs -> Tabs(tab, { tab = it }, nav, snackbar)
                        is Screen.Session -> Box(Modifier.safeDrawingPadding()) {
                            SessionScreen(screen.lesson, onClose = { pop() })
                        }
                        is Screen.Word -> Box(Modifier.safeDrawingPadding()) { WordDetailScreen(screen.id, nav) }
                        Screen.Settings -> Box(Modifier.safeDrawingPadding()) { SettingsScreen(nav) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tabs(tab: Tab, onTab: (Tab) -> Unit, nav: EnglishNav, snackbar: SnackbarHostState) {
    Scaffold(
        containerColor = Sefira.Bg,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = Sefira.Surface) {
                Tab.entries.forEach { t ->
                    val icon = when (t) {
                        Tab.TODAY -> Icons.Rounded.WbSunny
                        Tab.PRACTICE -> Icons.Rounded.FitnessCenter
                        Tab.WORDS -> Icons.Rounded.Book
                        Tab.PROGRESS -> Icons.Rounded.BarChart
                    }
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { onTab(t) },
                        icon = { Icon(icon, t.label) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            AnimatedContent(
                tab,
                transitionSpec = { (fadeIn(tween(220)) + scaleIn(initialScale = 0.98f)) togetherWith fadeOut(tween(120)) },
                label = "tab",
            ) { t ->
                when (t) {
                    Tab.TODAY -> HomeScreen(nav, onTab)
                    Tab.PRACTICE -> PracticeScreen(nav)
                    Tab.WORDS -> WordsScreen(nav)
                    Tab.PROGRESS -> ProgressScreen()
                }
            }
        }
    }
}

@Composable
private fun Loading() {
    val t = rememberInfiniteTransition(label = "loading")
    val s by t.animateFloat(0.9f, 1.08f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulse")
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
        Box(
            Modifier.size(96.dp).scale(s).clip(RoundedCornerShape(30.dp)).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text("Aa", style = MaterialTheme.typography.headlineLarge.copy(fontSize = 40.sp), color = Sefira.Bg)
        }
        Spacer(Modifier.height(20.dp))
        Text("Preparing your lessons…", style = MaterialTheme.typography.bodyLarge, color = Sefira.TextDim)
    }
}

@Composable
private fun ContentError(retry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Text("Couldn't unpack the dictionary", style = MaterialTheme.typography.headlineSmall, color = Sefira.Text)
        Spacer(Modifier.height(10.dp))
        Text(
            "There isn't enough free storage, or the bundled data is damaged. Try again.",
            style = MaterialTheme.typography.bodyMedium,
            color = Sefira.TextDim,
        )
        Spacer(Modifier.height(24.dp))
        ChunkyButton("Retry", retry, Modifier.fillMaxWidth())
    }
}

/** Builds a lesson off the main thread. Returns null when there's nothing to practise. */
private suspend fun buildLesson(context: android.content.Context, repo: EnglishRepository, type: LessonType, topic: String?): Lesson? =
    withContext(Dispatchers.IO) {
        val db = ContentDb.get(context)
        val settings = repo.settings.value
        val b = LessonBuilder(db, settings.level)
        suspend fun learnedPool(n: Int) = db.words(repo.progress.value.cards.filterValues { it.box > 0 }.keys.shuffled().take(n))
        when (type) {
            LessonType.DAILY -> b.daily(repo.lessonWords(settings.newPerLesson), repo.dueWords(10))
            LessonType.REVIEW -> repo.dueWords(20).takeIf { it.isNotEmpty() }?.let { b.review(it) }
            LessonType.VOCAB -> {
                val pool = learnedPool(30)
                b.vocab(if (pool.size >= 10) pool else pool + db.randomWords(settings.level, 20 - pool.size))
            }
            LessonType.GRAMMAR -> b.grammar(topic)
            LessonType.CONFUSABLES -> b.confusables()
            LessonType.IDIOMS -> b.phrases(PhraseKind.IDIOM)
            LessonType.PHRASAL -> b.phrases(PhraseKind.PHRASAL)
            LessonType.SPELL -> b.spell(learnedPool(20))
            LessonType.BUILD -> b.build()
            LessonType.SPEAK -> b.speak()
        }
    }
