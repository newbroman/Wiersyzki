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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp


/* Every quiz: one question at a time, by touch or, where the answers are Polish, by voice. */

/**
 * [ask] makes the questions once. [finished] is told the score, [again] starts a new round; without [again] this is one step of
 * today's lesson, and [finished] comes when the learner goes on.
 */
@Composable
fun Quiz(ask: () -> List<Question>, finished: (Int, Int) -> Unit, again: (() -> Unit)?) {
    val app = LocalApp.current
    val questions = remember { ask() }
    var at by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var right by remember { mutableIntStateOf(0) }
    if (questions.isEmpty()) return
    if (at == questions.size) { Score(right, questions.size, again); return }
    val q = questions[at]
    val name = "quiz/$at"
    val answered = chosen != null
    fun choose(c: String) {
        if (answered) return
        app.ear.cancel()
        chosen = c
        if (c == q.answer) right++ else if (q.log.isNotEmpty()) app.store.addWrong(q.log)
    }
    if (q.byEar) LaunchedEffect(at) { app.voice.stop(); app.voice.say(name, q.listen) }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        if (questions.size > 1) {
            LinearProgressIndicator({ at / questions.size.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {})
            Quiet(listOf(app.x("Question {n} of {m}", "n" to at + 1, "m" to questions.size), q.source).filter { it.isNotEmpty() }.joinToString(" · "))
        }
        Text(
            app.t(when (q.by) { Ask.GAP -> "gap.q"; Ask.MEANING -> "mq.mean"; Ask.PUNCHLINE -> "mq.punch" }),
            Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium
        )
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                if (q.before.isNotEmpty()) Text(q.before, style = PolishWord.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (q.by == Ask.GAP && !answered) Text(q.polish, style = PolishBig)
                else Polish(if (q.by == Ask.GAP) q.polish.replace(GAP, q.answer) else q.polish, name, style = if (q.polish.length > 90) PolishLine else PolishBig)
                if (q.after.isNotEmpty()) Text(q.after, style = PolishWord.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Before the answer a rhyme question reads out the whole rhyme, and nothing lights up
            val shown = if (q.by == Ask.GAP) q.polish.replace(GAP, q.answer) else q.polish
            ListenIcon(name, listOf(if (answered || q.by != Ask.GAP) Say(name, shown) else Say("", q.listen)))
        }
        if (q.byEar) SpeedRow()
        q.choices.forEach { c ->
            Choice(c, if (!answered) null else if (c == q.answer) true else if (c == chosen) false else null, q.polishChoices, !answered) { choose(c) }
        }
        if (!answered && q.polishChoices) Microphone(name, app.x("or speak your answer").replaceFirstChar { it.uppercase() }) { heard ->
            spokenChoice(q.choices, heard)?.let { choose(it) }
        }
        if (answered) {
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(4.dp)) {
                Text(
                    if (chosen == q.answer) "Dobrze!" else "Nie całkiem. " + app.x("The answer was:") + " " + q.answer,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (chosen == q.answer) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                )
                if (q.note.isNotEmpty()) Text(q.note)
            }
            val last = at == questions.lastIndex
            BigButton(if (last && again != null) app.x("See results") else if (last) app.t("go.on") else app.x("Next"), {
                app.voice.stop()
                if (last) finished(right, questions.size)
                if (!last || again != null) { at++; chosen = null }
            }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Score(n: Int, of: Int, again: (() -> Unit)?) {
    val app = LocalApp.current
    val share = n / of.toFloat()
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally
    ) {
        Text("$n/$of", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
        Text(if (share == 1f) "Doskonale!" else if (share >= 0.6f) "Dobrze!" else "Dobry początek!", style = MaterialTheme.typography.headlineSmall)
        Quiet(app.x(if (share == 1f) "Every answer was right." else if (share >= 0.6f) "Great work." else "Keep practising."))
        if (again != null) BigButton(app.x("Try again"), again, icon = R.drawable.ic_review)
    }
}

@Composable
fun QuizzesScreen() {
    val app = LocalApp.current
    Page {
        item { Quiet(app.t("sec.quiz.blurb")) }
        item { Entry(app.t("gap"), { app.nav.go("quiz/gap") }, below = app.t("gap.b"), lead = { Sign(R.drawable.ic_ear) }) }
        item { Entry(app.t("qp.rhymes"), { app.nav.go("quiz/rhymes") }, below = app.t("qp.rhymesBlurb"), lead = { Sign(R.drawable.ic_book) }) }
        item { Entry(app.x("Sayings quiz"), { app.nav.go("quiz/sayings") }, below = app.x("What does this saying mean?"), lead = { Sign(R.drawable.ic_quote) }) }
        item { Entry(app.t("iq.title"), { app.nav.go("quiz/idioms") }, below = app.t("iq.pick"), lead = { Sign(R.drawable.ic_idea) }) }
        item { Entry(app.t("sec.jokes"), { app.nav.go("quiz/jokes") }, below = app.t("mq.punch"), lead = { Sign(R.drawable.ic_laugh) }) }
        item { Entry(app.t("qp.mixed"), { app.nav.go("quiz/mixed") }, below = app.t("qp.mixedBlurb"), lead = { Sign(R.drawable.ic_shuffle) }) }
    }
}

const val ROUND = 10

@Composable
fun QuizScreen(which: String) {
    val app = LocalApp.current
    var round by rememberSaveable { mutableIntStateOf(0) }
    val wrong = app.store.wrong.values.sum()
    val meanings = { list: List<Saying> -> meaningQuestions(list).take(ROUND) }
    Page {
        item {
            key(round) {
                Quiz({
                    when (which) {
                        "gap" -> gapQuestions(app.content.rhymes, ROUND)
                        "rhymes" -> allRhymeQuestions(app.content.rhymes, app.store.wrong, ROUND)
                        "sayings" -> meanings(app.sayings)
                        "idioms" -> meanings(app.content.idioms)
                        "jokes" -> jokeQuestions(app.content.jokes).take(ROUND)
                        else -> (meaningQuestions(app.content.sayings).take(4) + meaningQuestions(app.content.idioms).take(3) +
                            jokeQuestions(app.content.jokes).take(3)).shuffled()
                    }
                }, { n, m -> app.store.addResult(null, if (which == "rhymes") "all" else which, n, m) }, { round++ })
            }
        }
        if (which == "rhymes" && wrong > 0) item {
            Quiet(app.x("Wrong answers so far: {n}. These questions will come up more often.", "n" to wrong), Modifier.padding(top = 24.dp))
            QuietButton(app.x("Clear wrong-answer log"), { app.store.clearWrong() }, icon = R.drawable.ic_delete)
        }
    }
}
