package uk.newbroman.wierszyki

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.widthIn
import java.time.LocalDate

@Composable
fun HomeScreen() {
    val app = LocalApp.current
    val days = streak(app.store.days, LocalDate.now())
    val done = app.store.lessonDone == LocalDate.now().toString()
    val due = remember(app.store.boxes) { dueCards(app.cards, app.store.boxes, System.currentTimeMillis(), 0).size }
    Page {
        item { Quiet(app.t("app.sub")) }
        item {
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(app.t("today"), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(app.t(if (done) "today.done" else "today.b"), color = MaterialTheme.colorScheme.onPrimaryContainer)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    BigButton(app.t(if (done) "today.again" else "today.start"), { app.nav.go("today") }, icon = if (done) R.drawable.ic_review else R.drawable.ic_play)
                    if (days > 1) Text("$days ${app.t("prog.streak")}", Modifier.weight(1f), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
        if (due > 0) item { QuietButton("$due ${app.t("mystuff.dueLink")}", { app.nav.top("cards") }, icon = R.drawable.ic_cards) }
        items(SECTIONS) { (page, icon) ->
            Entry(app.t("sec.$page"), { if (page == "quiz") app.nav.top(page) else app.nav.go(page) }, below = app.t("sec.$page.blurb"),
                lead = { Sign(icon, tint = MaterialTheme.colorScheme.primary) })
        }
        if (app.support.fromPlay) item { QuietButton(app.t("support.title"), { app.nav.go("support") }, icon = R.drawable.ic_heart) }
    }
}

private val SECTIONS = listOf(
    "rhymes" to R.drawable.ic_book, "sayings" to R.drawable.ic_quote, "idioms" to R.drawable.ic_idea,
    "jokes" to R.drawable.ic_laugh, "quiz" to R.drawable.ic_quiz
)

/** Five minutes: a line to hear and say, what a saying means, the cards that are due, and a word by ear. */
@Composable
fun TodayScreen() {
    val app = LocalApp.current
    val day = LocalDate.now()
    var step by rememberSaveable { mutableIntStateOf(0) }
    // Every round has a new line and saying, also on the same day. A round that was left goes on; a finished one starts anew
    var lineAt by rememberSaveable { mutableIntStateOf(app.store.lessonLine) }
    var sayingAt by rememberSaveable { mutableIntStateOf(app.store.lessonSaying) }
    remember { if (step >= STEPS) { step = 0; lineAt = app.store.lessonLine; sayingAt = app.store.lessonSaying } }
    val (rhyme, line) = remember { lessonLines(app.content.rhymes).turn(lineAt) }
    val saying = remember { app.content.sayings.turn(sayingAt) }
    fun next() {
        app.voice.stop(); app.ear.cancel()
        when (step) { 0 -> app.store.lessonReached(lineAt + 1, sayingAt); 1 -> app.store.lessonReached(lineAt + 1, sayingAt + 1) }
        step++
        if (step == STEPS) app.store.finishLesson()
    }
    Page(gap = 16.dp) {
        item { LinearProgressIndicator({ step / STEPS.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {}) }
        when (step) {
            0 -> item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    var attempt by remember { mutableStateOf<Attempt?>(null) }
                    Text(app.t("today.say"), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Polish(line.pl, line.key, words = rhyme.words, means = line.means, key = line.key, style = PolishBig)
                            Quiet(line.means)
                        }
                        ListenIcon(line.key, line.pl)
                    }
                    SpeedRow()
                    SayIt("today", line.pl, attempt) { attempt = it }
                    Quiet("${rhyme.emoji} ${rhyme.title}")
                    if (attempt == null) SideButton(app.t("go.on"), { next() }, Modifier.fillMaxWidth())
                    else BigButton(app.t("go.on"), { next() }, Modifier.fillMaxWidth())
                }
            }
            1 -> item(key = "saying") { Quiz({ listOf(meaningQuestion(saying, app.content.sayings)) }, { _, _ -> next() }, null) }
            2 -> item(key = "cards") {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Quiet(app.t("say.why"))
                    Review({ dueCards(app.cards, app.store.boxes, System.currentTimeMillis(), 3).take(6) }, { next() }, null)
                    SpeedRow()
                }
            }
            3 -> item(key = "gap") { Quiz({ gapQuestions(app.content.rhymes, 1) }, { _, _ -> next() }, null) }
            else -> item {
                Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                    Text(app.t("today.done"), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    if (streak(app.store.days, day) > 1) Text("${streak(app.store.days, day)} ${app.t("prog.streak")}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    BigButton(app.t("menu.home"), { app.nav.top(Nav.HOME) }, Modifier.widthIn(min = 200.dp))
                }
            }
        }
    }
}

private const val STEPS = 4
