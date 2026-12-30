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
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.shape.RoundedCornerShape

/* The cards: a review that brings each one back when it is due, and a pack to leaf through. */

/** The card itself. Its back is shown by a touch. */
@Composable
private fun CardFace(card: Card, open: Boolean, onOpen: () -> Unit) {
    val app = LocalApp.current
    Surface(
        onOpen, Modifier.fillMaxWidth().heightIn(min = 240.dp), shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Text(card.pl, style = PolishBig, textAlign = TextAlign.Center)
            if (card.from.isNotEmpty()) Text(card.from, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            AnimatedContent(open, label = "back of the card") { shown ->
                Text(
                    if (shown) card.means else app.t("fc.flip"), Modifier.fillMaxWidth().semantics { if (shown) liveRegion = LiveRegionMode.Polite },
                    style = if (shown) MaterialTheme.typography.titleLarge.copy(fontFamily = null) else MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** What is asked: the meaning, and the line with a gap or an idiom's literal words. [open] shows the Polish and the whole meaning. */
@Composable
private fun Asked(card: Card, open: Boolean) {
    val app = LocalApp.current
    Surface(
        Modifier.fillMaxWidth().heightIn(min = 200.dp), RoundedCornerShape(24.dp),
        MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Column(
            Modifier.padding(24.dp).semantics { if (open) liveRegion = LiveRegionMode.Polite },
            Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally
        ) {
            if (open) {
                Text(card.pl, style = PolishBig, textAlign = TextAlign.Center)
                Text(card.means, textAlign = TextAlign.Center)
                ListenIcon(card.key, card.pl)
            } else {
                Text(app.t("say.ask"), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                Text(card.cue, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = null), textAlign = TextAlign.Center)
                if (card.line.isNotEmpty()) Text(card.line, style = if (card.kind == CardKind.IDIOM) MaterialTheme.typography.bodyLarge else PolishLine, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * Words and sayings to say from memory. A new one is heard and repeated first, and asked for once the others have had their turn.
 * The app listens and marks; without a microphone the learner looks at the answer and says whether it was known.
 * [again] is null within today's lesson.
 */
@Composable
fun Review(cards: () -> List<Card>, finished: () -> Unit, again: (() -> Unit)?) {
    val app = LocalApp.current
    var left by remember { mutableStateOf(turns(cards(), app.store.boxes)) }
    var done by remember { mutableIntStateOf(0) }
    val turn = left.firstOrNull()
    if (turn == null) {
        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
            Text(
                app.t(if (done == 0) "review.none" else "review.done"), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center
            )
            if (done > 0) Quiet("$done " + app.t("review.reviewed"))
            if (again != null) SideButton(app.t("review.again"), again, icon = R.drawable.ic_review)
            else BigButton(app.t("go.on"), finished, Modifier.fillMaxWidth())
        }
        return
    }
    fun next(known: Boolean, helped: Boolean = false) {
        app.voice.stop(); app.ear.cancel()
        if (!turn.fresh) { app.store.gradeCard(turn.card.key, known, helped); done++ }
        left = afterTurn(left, known)
    }
    key(turn) { if (turn.fresh) Meet(turn.card, left.size) { next(true) } else Recall(turn.card, left.size, ::next) }
}

/** A new card: hear it, say it after the voice. Nothing is marked. */
@Composable
private fun Meet(card: Card, left: Int, next: () -> Unit) {
    val app = LocalApp.current
    var said by remember { mutableStateOf<Attempt?>(null) }
    LaunchedEffect(card.key) { app.voice.stop(); app.voice.say(card.key, card.pl) }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        Quiet("$left " + app.t("review.left"))
        Text(app.t("say.new"), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Asked(card, true)
        Microphone(card.key, app.t(if (said == null) "say.it" else "say.again"), said?.right != true) { heard -> answerTo(card, heard)?.let { said = it } }
        said?.takeIf { app.ear.listening != card.key }?.let { Marked(it) }
        if (said?.right == true) BigButton(app.t("go.on"), next, Modifier.fillMaxWidth()) else SideButton(app.t("go.on"), next, Modifier.fillMaxWidth())
    }
}

/** A card from memory. The first answer counts; one said right only after hearing it comes back tomorrow. */
@Composable
private fun Recall(card: Card, left: Int, next: (Boolean, Boolean) -> Unit) {
    val app = LocalApp.current
    var said by remember { mutableStateOf<Attempt?>(null) }
    var helped by remember { mutableStateOf(false) }
    var looked by remember { mutableStateOf(false) }
    val open = said != null || looked
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        Quiet("$left " + app.t("review.left"))
        Asked(card, open)
        if (looked) {
            Text(app.t("say.knew"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                SideButton(app.t("review.missed"), { next(false, false) }, Modifier.weight(1f), R.drawable.ic_close)
                BigButton(app.t("review.got"), { next(true, helped) }, Modifier.weight(1f), R.drawable.ic_check)
            }
            return@Column
        }
        val right = said?.right == true
        said?.takeIf { app.ear.listening != card.key }?.let { Marked(it) }
        if (!right) Microphone(card.key, app.t(if (said == null) "say.it" else "say.again"), said?.right != true) { heard ->
            answerTo(card, heard)?.let {
                if (said != null) helped = true // it has been shown and heard by now
                said = it
                app.voice.stop(); app.voice.say(card.key, card.pl)
            }
        }
        if (open) {
            if (right) BigButton(app.t("go.on"), { next(true, helped) }, Modifier.fillMaxWidth())
            else SideButton(app.t("go.on"), { next(false, false) }, Modifier.fillMaxWidth())
        } else Beside(
            { ListenButton("hint", listOf(Say("", card.pl)), it, app.t("say.hint")) { helped = true } },
            { SideButton(app.t("review.reveal"), { app.ear.cancel(); looked = true; app.voice.stop(); app.voice.say(card.key, card.pl) }, it) }
        )
    }
}

/** Right or not, and what the phone heard. */
@Composable
private fun Marked(a: Attempt) {
    val app = LocalApp.current
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Text(
            if (a.right) "Dobrze!" else "Nie całkiem.", style = MaterialTheme.typography.titleLarge,
            color = if (a.right) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
        )
        if (a.score < 100) Quiet(app.x("You said:") + " " + a.heard, align = TextAlign.Center)
    }
}

@Composable
fun CardsScreen() {
    val app = LocalApp.current
    var reviewing by rememberSaveable { mutableStateOf(true) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    var kind by rememberSaveable { mutableStateOf<CardKind?>(null) }
    Page(gap = 16.dp) {
        item { OneOf(listOf(true to app.t("menu.review"), false to app.t("fc.all")), reviewing) { app.voice.stop(); reviewing = it } }
        if (reviewing) {
            item { Quiet(app.t("say.why")) }
            item { key(round) { Review({ dueCards(app.cards, app.store.boxes, System.currentTimeMillis(), 6) }, {}, { round++ }) } }
        } else {
            item {
                Chips {
                    val names = listOf(
                        null to app.t("fc.all"), CardKind.OWN to app.t("word.mine"), CardKind.WORD to app.t("fc.vocab"),
                        CardKind.SAYING to app.t("fc.sayings"), CardKind.IDIOM to app.t("sec.idioms")
                    )
                    names.forEach { (k, n) -> if (k != CardKind.OWN || app.store.ownWords.isNotEmpty()) Chip(n, kind == k) { kind = k } }
                }
            }
            item { key(kind) { Pack(app.cards.filter { kind == null || it.kind == kind }) } }
        }
        item { SpeedRow() }
    }
}

@Composable
private fun Pack(cards: List<Card>) {
    val app = LocalApp.current
    var order by remember { mutableStateOf(cards) }
    var at by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf(false) }
    val card = order.getOrNull(at) ?: run { Quiet(app.t("fc.empty")); return }
    fun move(to: Int) { app.voice.stop(); at = (to + order.size) % order.size; open = false }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Quiet("${at + 1} ${app.t("fc.of")} ${order.size}")
            ListenIcon(card.key, card.pl)
        }
        key(card.key) { CardFace(card, open) { open = !open } }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            SideButton(app.t("fc.prev"), { move(at - 1) }, Modifier.weight(1f))
            SideButton(app.t("fc.next"), { move(at + 1) }, Modifier.weight(1f))
        }
        QuietButton(app.t("fc.shuffle"), { order = order.shuffled(); move(0) }, icon = R.drawable.ic_shuffle)
    }
}
