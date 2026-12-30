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
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Tab
import androidx.compose.ui.text.font.FontStyle

/* Rhymes, sayings, idioms and jokes: the lists, and one of each to read, hear and say. */

@Composable
fun RhymesScreen() {
    val app = LocalApp.current
    var level by rememberSaveable { mutableStateOf("") }
    Page {
        item { Quiet(app.t("sec.rhymes.blurb")) }
        item {
            Chips { (listOf("" to "All") + LEVELS.map { it to it }).forEach { (v, n) -> Chip(app.x(n), level == v) { level = v } } }
        }
        items(app.content.rhymes.filter { level.isEmpty() || it.difficulty == level }, { it.id }) { RhymeEntry(it) }
    }
}

private val LEVELS = listOf("Easy", "Medium", "Hard")

@Composable
fun RhymeEntry(r: Rhyme) {
    val app = LocalApp.current
    Entry(r.title, { app.nav.go("rhyme/${r.id}") }, below = "${r.titleMeans} · ${app.x(r.difficulty)}", lead = { Emoji(r.emoji) }, polish = true,
        trail = if (r.id in app.store.rhymes) ({ Sign(R.drawable.ic_star_fill, app.t("mystuff.saved"), MaterialTheme.colorScheme.primary) }) else null)
}

/** The title, the tabs, the speed, the two buttons and the hint stand above the first line. */
private const val ABOVE_LINES = 5

private val TABS = listOf("Rhyme", "Vocab", "Grammar", "Practice", "Quiz")

@Composable
fun RhymeScreen(r: Rhyme) {
    val app = LocalApp.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var translated by rememberSaveable { mutableStateOf(true) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    val whole = "r${r.id}"
    val place = rememberLazyListState()
    // While the whole rhyme is read out, the page follows it
    val lit = app.voice.spot?.tag?.takeIf { tab == 0 && app.voice.saying?.startsWith(whole) == true && app.voice.saying != it }
    LaunchedEffect(lit) {
        val i = r.lines.indexOfFirst { it.key == lit }
        if (i >= 0) place.animateScrollToItem(ABOVE_LINES + i, -place.layoutInfo.viewportSize.height / 3)
    }
    Page(place) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Emoji(r.emoji)
                    Text(r.title, Modifier.semantics { heading() }, style = PolishBig)
                }
                Text(r.titleMeans + " · " + app.x(r.difficulty), style = MaterialTheme.typography.bodyLarge)
            }
        }
        stickyHeader {
            SecondaryScrollableTabRow(tab, containerColor = MaterialTheme.colorScheme.surface, edgePadding = 0.dp) {
                TABS.forEachIndexed { i, name ->
                    Tab(tab == i, { app.voice.stop(); app.ear.cancel(); tab = i }, text = { Text(app.x(name)) })
                }
            }
        }
        when (tab) {
            0 -> {
                item { SpeedRow() }
                item {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        ListenButton(whole, r.lines.map { Say(it.key, it.pl) }, Modifier.weight(1f), app.x("Listen to all"))
                        ListenButton("$whole/slow", handsFree(r.lines), Modifier.weight(1f), app.t("auto.play"), R.drawable.ic_play)
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Quiet(app.t("word.tap"), Modifier.weight(1f))
                        QuietButton(app.x(if (translated) "Hide translation" else "Show translation"), { translated = !translated })
                    }
                }
                items(r.lines, { it.key }) { l ->
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Polish(l.pl, l.key, words = r.words, means = l.means, key = l.key)
                            if (translated) Quiet(l.means)
                        }
                        ListenIcon(l.key, l.pl)
                    }
                }
                item { Quiet(app.t("auto.play") + ": " + app.t("auto.b")) }
                if (r.verified) item {
                    Panel {
                        Text(listOf(r.author, r.era).filter { it.isNotEmpty() }.joinToString(" · "))
                        if (r.culture.isNotEmpty()) Text(r.culture)
                    }
                }
                if (r.origin.isNotEmpty()) item { Panel { Text(app.t("rhyme.origin.${r.origin}")) } }
                if (r.source.isNotEmpty() && r.verified) item { SourceLink(r.source) }
            }
            1 -> items(r.words, { it.key }) { w -> WordRow(w, r.title) }
            2 -> items(r.grammar) { g ->
                Panel {
                    Text(g.point, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Text(g.text)
                }
            }
            3 -> {
                item { Quiet(app.x("Read each part aloud and the app will score how close you are.")) }
                item { SpeedRow() }
                item { Drill("$whole/say", r.lines.map { it.pl to it.means }, r.lines.joinToString("\n") { it.pl }, app.x("Line"), app.x("Whole rhyme")) }
            }
            4 -> item {
                key(round) {
                    Quiz({ rhymeQuestions(r) }, { n, m -> app.store.addResult(r.id, null, n, m) }, { round++ })
                }
                val before = app.store.results.filter { it.rhyme == r.id }.take(5)
                if (before.isNotEmpty()) Quiet(app.x("Past attempts") + ": " + before.joinToString("  ") { "${it.score}/${it.total}" }, Modifier.padding(top = 20.dp))
            }
        }
    }
}

/** Each line in Polish, then what it means, then slowly in Polish. Brackets in the translation are for reading only. */
private fun handsFree(lines: List<Line>): List<Say> = lines.flatMap { l ->
    listOf(
        Say(l.key, l.pl), Say(l.key, l.means.replace(Regex("\\s*[(\\[（][^)\\]）]*[)\\]）]"), "").replace('/', ','), means = true), Say(l.key, l.pl, slower = 0.72f)
    )
}

@Composable
fun SourceLink(url: String) {
    val app = LocalApp.current
    QuietButton(app.x("Verified") + ": " + url.substringAfter("://").substringBefore('/'), { app.phone.open(url) }, icon = R.drawable.ic_open)
}

@Composable
fun WordRow(w: Word, from: String) {
    val app = LocalApp.current
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Polish(w.pl, w.key, words = listOf(w), means = w.means, key = w.key, style = PolishWord)
            Quiet(w.means)
        }
        ListenIcon(w.key, w.pl)
    }
}

// ── Sayings and idioms ───────────────────────────────────────────────────

@Composable
fun SayingsScreen() {
    val app = LocalApp.current
    Page {
        item { Quiet(app.t("sec.sayings.blurb")) }
        item {
            Buttons {
                SideButton(app.x("Sayings quiz"), { app.nav.go("quiz/sayings") }, icon = R.drawable.ic_quiz)
                SideButton(app.t("add.title"), { app.nav.go("add") }, icon = R.drawable.ic_add)
            }
        }
        items(app.store.ownSayings + app.content.sayings, { it.id }) { SayingEntry(it) }
    }
}

@Composable
fun SayingEntry(s: Saying) {
    val app = LocalApp.current
    val idiom = s.id.startsWith("i")
    val saved = s.id in (if (idiom) app.store.idioms else app.store.sayings)
    Entry(
        s.pl, { app.nav.go((if (idiom) "idiom/" else "saying/") + s.id) },
        below = if (s.own) listOf(s.literal, app.t("yours")).filter { it.isNotEmpty() }.joinToString(" · ") else if (idiom) s.meaning else s.literal, polish = true,
        trail = if (saved) ({ Sign(R.drawable.ic_star_fill, app.t("mystuff.saved"), MaterialTheme.colorScheme.primary) }) else null
    )
}

@Composable
fun IdiomsScreen() {
    val app = LocalApp.current
    var theme by rememberSaveable { mutableStateOf("") }
    Page {
        item { Quiet(app.t("sec.idioms.blurb")) }
        item {
            ChipLine {
                Chip(app.x("All"), theme.isEmpty()) { theme = "" }
                app.content.idiomThemes.forEach { th -> Chip(app.x(th.en), theme == th.key) { theme = th.key } }
            }
        }
        item { SideButton(app.t("iq.title"), { app.nav.go("quiz/idioms") }, icon = R.drawable.ic_quiz) }
        items(app.content.idioms.filter { theme.isEmpty() || it.theme == theme }, { it.id }) { SayingEntry(it) }
    }
}

@Composable
fun SayingScreen(s: Saying) {
    val app = LocalApp.current
    val idiom = s.id.startsWith("i")
    val tag = "s${s.id}"
    Page(gap = 16.dp) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Polish(s.pl, tag, Modifier.weight(1f), means = s.literal, key = if (s.own) "" else "$tag.e", style = PolishBig)
                ListenIcon(tag, s.pl)
            }
            Quiet(app.t("word.tap"))
        }
        item { SpeedRow() }
        if (s.literal.isNotEmpty()) item {
            Heading(app.t("idiom.literally"))
            Text(s.literal, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
        }
        item { Meaning(s) }
        if (s.theme.isNotEmpty() && !idiom) item { Quiet(app.x(s.theme)) }
        item {
            Heading(app.x("Practise saying it"))
            Quiet(app.x("Read each part aloud and the app will score how close you are."), Modifier.padding(bottom = 12.dp))
            Drill("$tag/say", parts(s.pl).map { it to "" }, s.pl, app.x("Part"), app.x(if (idiom) "Whole idiom" else "Whole saying"))
        }
        if (s.source.isNotEmpty() && s.verified) item { SourceLink(s.source) }
        if (s.own) item {
            var sure by remember { mutableStateOf(false) }
            QuietButton(app.t("common.delete"), { sure = true }, icon = R.drawable.ic_delete)
            if (sure) AlertDialog(
                { sure = false }, { QuietButton(app.t("common.delete"), { sure = false; app.nav.back(); app.store.removeSaying(s.id) }) },
                dismissButton = { QuietButton(app.t("common.cancel"), { sure = false }) }, title = { Text(s.pl) }
            )
        }
    }
}

/** What it means, in the learner's language or, for a stretch, in Polish. */
@Composable
private fun Meaning(s: Saying) {
    val app = LocalApp.current
    val here = app.language.code
    val other = if (here == "pl") "en" else "pl"
    var inOther by rememberSaveable { mutableStateOf(false) }
    val polish = (here == "pl") != inOther && s.meaningPl.isNotEmpty() || s.meaning.isEmpty()
    val meaning = if (polish) s.meaningPl else s.meaning
    val more = if (polish) s.explanationPl else s.explanation
    if (meaning.isEmpty() && more.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(app.x("What it means"))
        if (s.meaning.isNotEmpty() && s.meaningPl.isNotEmpty())
            OneOf(listOf(false to Language.ALL.getValue(here), true to Language.ALL.getValue(other)), inOther) { inOther = it }
        if (meaning.isNotEmpty()) Text(meaning, style = MaterialTheme.typography.titleMedium)
        if (more.isNotEmpty()) Text(more, style = MaterialTheme.typography.bodyLarge)
    }
}

// ── Jokes ────────────────────────────────────────────────────────────────

@Composable
fun JokesScreen() {
    val app = LocalApp.current
    var kind by rememberSaveable { mutableStateOf("") }
    Page {
        item { Quiet(app.t("sec.jokes.blurb")) }
        item {
            ChipLine {
                Chip(app.x("All"), kind.isEmpty()) { kind = "" }
                app.content.jokeKinds.forEach { (k, name) -> Chip(name, kind == k) { kind = k } }
            }
        }
        items(app.content.jokes.filter { kind.isEmpty() || it.kind == kind }, { it.id }) { JokeEntry(it) }
    }
}

@Composable
fun JokeEntry(j: Joke) {
    val app = LocalApp.current
    Entry(
        j.setup.let { if (it.length > 90) it.take(90).substringBeforeLast(' ') + "…" else it }, { app.nav.go("joke/${j.id}") },
        below = app.x(if (j.pun) "Pun" else "Story"), polish = true
    )
}

@Composable
fun JokeScreen(j: Joke) {
    val app = LocalApp.current
    var told by rememberSaveable { mutableStateOf(false) }
    var translated by rememberSaveable { mutableStateOf(false) }
    val tag = "j${j.id}"
    Page(gap = 16.dp) {
        item { Quiet(app.content.jokeKinds[j.kind].orEmpty() + " · " + app.x(if (j.pun) "Pun" else "Story")) }
        item { JokePart("$tag.s", j.setup, j.setupMeans, j.words, translated) }
        if (told) item { JokePart("$tag.p", j.punchline, j.punchlineMeans, j.words, translated) }
        else item { BigButton(app.x("Show punchline"), { told = true; app.voice.stop(); app.voice.say("$tag.p", j.punchline) }, Modifier.fillMaxWidth()) }
        item {
            Quiet(app.t("word.tap"))
            QuietButton(app.x(if (translated) "Hide translation" else "Show translation"), { translated = !translated })
        }
        item { SpeedRow() }
        if (told) {
            item { Panel { Text(j.explanation) } }
            items(j.words, { it.key }) { WordRow(it, "") }
            item {
                Heading(app.x("Practise saying it"))
                Drill(
                    "$tag/say", (parts(j.setup) + parts(j.punchline)).map { it to "" }, j.setup + "\n" + j.punchline, app.x("Part"), app.x("Whole text")
                )
            }
        }
        if (j.source.isNotEmpty() && j.verified) item { SourceLink(j.source) }
    }
}

@Composable
private fun JokePart(tag: String, text: String, means: String, words: List<Word>, translated: Boolean) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Polish(text, tag, words = words, means = means, key = tag)
            if (translated) Quiet(means)
        }
        ListenIcon(tag, text)
    }
