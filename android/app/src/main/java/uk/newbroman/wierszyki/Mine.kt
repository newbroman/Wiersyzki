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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import java.time.LocalDate

/* What belongs to the learner: saved items, own words and sayings, progress; and the search. */

@Composable
fun MineScreen() {
    val app = LocalApp.current
    val st = app.store
    val saved = app.content.rhymes.filter { it.id in st.rhymes }
    val said = app.content.sayings.filter { it.id in st.sayings } + app.content.idioms.filter { it.id in st.idioms }
    Page {
        item {
            Buttons {
                SideButton(app.t("menu.progress"), { app.nav.go("progress") }, icon = R.drawable.ic_progress)
                SideButton(app.t("add.title"), { app.nav.go("add") }, icon = R.drawable.ic_add)
            }
        }
        if (saved.isEmpty() && said.isEmpty() && st.ownWords.isEmpty() && st.ownSayings.isEmpty()) item { Quiet(app.t("mystuff.empty")) }
        if (saved.isNotEmpty() || said.isNotEmpty()) item { Heading(app.t("mystuff.saved")) }
        items(saved, { "r${it.id}" }) { RhymeEntry(it) }
        items(said, { it.id }) { SayingEntry(it) }
        if (st.ownSayings.isNotEmpty()) item { Heading(app.t("mystuff.custom")) }
        items(st.ownSayings, { "own${it.id}" }) { SayingEntry(it) }
        if (st.ownWords.isNotEmpty()) item { Heading(app.t("word.mine")) }
        items(st.ownWords, { wordKey(it.pl) }) { w ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(w.pl, style = PolishWord)
                    Quiet(app.content.meaningOf(w.key) ?: w.means)
                }
                ListenIcon(wordKey(w.pl), w.pl)
                androidx.compose.material3.IconButton({ st.removeWord(w.pl) }, Modifier.size(48.dp)) { Sign(R.drawable.ic_delete, "${app.t("word.remove")}: ${w.pl}") }
            }
        }
    }
}

@Composable
fun AddScreen() {
    val app = LocalApp.current
    val fields = listOf("add.fpl", "add.fen", "add.fmeaning", "add.fexpl", "add.fmeaningpl", "add.fexplpl", "add.ftheme")
    var texts by rememberSaveable { mutableStateOf(List(fields.size) { "" }) }
    Page {
        item { Quiet(app.t("add.manual")) }
        itemsIndexed(fields) { i, name ->
            OutlinedTextField(
                texts[i], { new -> texts = texts.toMutableList().also { it[i] = new } }, Modifier.fillMaxWidth(), label = { Text(app.t(name)) },
                minLines = if (name.contains("expl")) 3 else 1,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = if (name.contains("expl")) ImeAction.Default else ImeAction.Next)
            )
        }
        item {
            BigButton(app.t("add.save"), {
                val (pl, en, meaning, explanation, meaningPl) = texts.map { it.trim() }
                app.store.addSaying(
                    Saying("c${System.currentTimeMillis()}", pl, en, meaning, explanation, meaningPl, texts[5].trim(), texts[6].trim(), "", false, true)
                )
                app.nav.back()
            }, Modifier.fillMaxWidth(), R.drawable.ic_save, texts[0].isNotBlank())
        }
    }
}

@Composable
fun ProgressScreen() {
    val app = LocalApp.current
    val st = app.store
    val count = remember(st.boxes, st.ownWords, st.ownSayings) { countCards(app.cards, st.boxes, System.currentTimeMillis()) }
    val quizzes = st.results.filter { it.total > 0 }
    Page {
        if (count.seen == 0 && quizzes.isEmpty()) item { Quiet(app.t("prog.empty")) }
        item {
            Text("${streak(st.days, LocalDate.now())}", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
            Text(app.t("prog.streak"))
        }
        item { Heading(app.t("menu.flashcards")) }
        item { Bar(app.t("prog.mastered"), count.mastered, count.total) }
        item { Bar(app.t("prog.learning"), count.learning, count.total) }
        item { Bar(app.t("prog.new"), count.total - count.seen, count.total) }
        if (count.due > 0) item { BigButton("${app.t("prog.reviewBtn")} (${count.due})", { app.nav.top("cards") }, icon = R.drawable.ic_cards) }
        item { Heading(app.t("sec.quiz")) }
        item { Figure(app.t("prog.quizzes"), "${quizzes.size}") }
        if (quizzes.isNotEmpty()) item { Figure(app.t("prog.avg"), "${quizzes.map { it.score * 100.0 / it.total }.average().toInt()}%") }
        item { Figure(app.t("prog.saved"), "${st.rhymes.size + st.sayings.size + st.idioms.size}") }
    }
}

@Composable
private fun Figure(name: String, value: String) = Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.SpaceBetween) {
    Text(name, Modifier.weight(1f)); Text(value, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Bar(name: String, n: Int, of: Int) = Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(6.dp)) {
    Figure(name, "$n")
    LinearProgressIndicator({ if (of == 0) 0f else n / of.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {})
}

@Composable
fun SearchScreen() {
    val app = LocalApp.current
    var asked by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val q = fold(asked.trim())
    fun hit(vararg texts: String) = texts.any { q in fold(it) }
    val on = q.length >= 2
    val rhymes = if (!on) emptyList() else app.content.rhymes.filter { r -> hit(r.title, r.titleMeans) || r.lines.any { hit(it.pl, it.means) } || r.words.any { hit(it.pl) } }
    val sayings = if (!on) emptyList() else (app.sayings + app.content.idioms).filter { hit(it.pl, it.literal, it.meaning) }
    val jokes = if (!on) emptyList() else app.content.jokes.filter { hit(it.setup, it.punchline, it.setupMeans, it.punchlineMeans) }
    Page {
        item {
            LaunchedEffect(Unit) { if (asked.isEmpty()) focus.requestFocus() }
            OutlinedTextField(
                asked, { asked = it }, Modifier.fillMaxWidth().focusRequester(focus), label = { Text(app.t("search.ph")) }, singleLine = true,
                leadingIcon = { Sign(R.drawable.ic_search) }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
            )
        }
        if (!on) item { Quiet(app.t("search.hint")) }
        else if (rhymes.isEmpty() && sayings.isEmpty() && jokes.isEmpty()) item { Quiet(app.t("search.none"), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        items(rhymes, { "r${it.id}" }) { RhymeEntry(it) }
        items(sayings, { "s${it.id}" }) { SayingEntry(it) }
        items(jokes, { "j${it.id}" }) { JokeEntry(it) }
    }
}
