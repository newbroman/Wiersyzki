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

/** Goes through [cards]; a missed one comes again at the end. [again] is null within today's lesson. */
@Composable
fun Review(cards: () -> List<Card>, finished: () -> Unit, again: (() -> Unit)?) {
    val app = LocalApp.current
    var queue by remember { mutableStateOf(cards()) }
    var done by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf(false) }
    val card = queue.firstOrNull()
    if (card == null) {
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
    fun grade(known: Boolean) {
        app.voice.stop()
        app.store.gradeCard(card.key, known)
        queue = queue.drop(1) + if (known) emptyList() else listOf(card)
        done++
        open = false
    }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Quiet("${queue.size} " + app.t("review.left"))
            ListenIcon(card.key, card.pl)
        }
        key(card.key, done) { CardFace(card, open) { open = true } }
        if (open) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            SideButton(app.t("review.missed"), { grade(false) }, Modifier.weight(1f), R.drawable.ic_close)
            BigButton(app.t("review.got"), { grade(true) }, Modifier.weight(1f), R.drawable.ic_check)
        } else BigButton(app.t("review.reveal"), { open = true }, Modifier.fillMaxWidth())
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
            item { Quiet(app.t("review.intro")) }
            item { key(round) { Review({ dueCards(app.cards, app.store.boxes, System.currentTimeMillis(), 12) }, {}, { round++ }) } }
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
