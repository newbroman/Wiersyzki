package uk.newbroman.wierszyki

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

/** What a screen asks of the phone around it. */
interface Phone {
    val version: String
    fun open(url: String)
    fun openStorePage()
    fun openVoiceSettings()
    fun saveBackup()
    fun pickBackup()
    fun chooseLanguage(code: String)
}

/** The pages open now, the last one on top. A page is named like "rhyme/102". */
class Nav(val stack: List<String>, private val set: (List<String>) -> Unit) {
    val here get() = stack.last()
    fun go(page: String) = set(stack + page)
    fun back() { if (stack.size > 1) set(stack.dropLast(1)) }
    /** One of the pages in the bar: Back goes from it to Home. */
    fun top(page: String) = set(if (page == HOME) listOf(HOME) else listOf(HOME, page))
    companion object { const val HOME = "home" }
}

/** A Polish word the learner touched, and the line it stood in. */
data class Tapped(val pl: String, val word: Word?, val line: String, val lineMeans: String, val lineKey: String)

class App(
    val content: Content, val language: Language, val store: Store, val voice: Speaker, val ear: Listener,
    val support: Supporter, val phone: Phone, val nav: Nav, val touch: (Tapped) -> Unit
) {
    fun t(key: String) = language.t(key)
    fun x(english: String, vararg vars: Pair<String, Any>) = language.x(english, *vars)
    val sayings get() = content.sayings + store.ownSayings
    val cards get() = cardPool(content, sayings, store.ownWords)
}

val LocalApp = staticCompositionLocalOf<App> { error("no app") }

// ── Layout ───────────────────────────────────────────────────────────────

/** A page that scrolls, with lines no longer than is good to read on a wide screen. */
@Composable
fun Page(state: LazyListState = rememberLazyListState(), gap: Dp = 12.dp, content: LazyListScope.() -> Unit) =
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val side = max(16.dp, (maxWidth - 640.dp) / 2)
        LazyColumn(
            Modifier.fillMaxSize(), state, PaddingValues(side, 8.dp, side, 32.dp), verticalArrangement = Arrangement.spacedBy(gap), content = content
        )
    }

@Composable
fun Sign(@DrawableRes icon: Int, says: String? = null, tint: Color = androidx.compose.material3.LocalContentColor.current, modifier: Modifier = Modifier) =
    Icon(painterResource(icon), says, modifier, tint)

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier.padding(top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary
)

@Composable
fun Quiet(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, textAlign = align)

@Composable
fun Panel(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainer, content: @Composable ColumnScope.() -> Unit) =
    Surface(modifier.fillMaxWidth(), RoundedCornerShape(20.dp), color) {
        Column(Modifier.padding(18.dp), Arrangement.spacedBy(12.dp), content = content)
    }

/** A row of a list that opens something. */
@Composable
fun Entry(
    title: String, onClick: () -> Unit, modifier: Modifier = Modifier, below: String = "", lead: (@Composable () -> Unit)? = null,
    polish: Boolean = false, trail: (@Composable () -> Unit)? = null
) = Surface(onClick, modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
    ListItem(
        headlineContent = { Text(title, style = if (polish) PolishWord else MaterialTheme.typography.titleMedium) },
        supportingContent = if (below.isEmpty()) null else ({ Text(below, style = MaterialTheme.typography.bodyMedium) }),
        leadingContent = lead, trailingContent = trail,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}

@Composable
fun Emoji(e: String) = Text(e, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall)

@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, enabled: Boolean = true) =
    Button(onClick, modifier.heightIn(min = 52.dp), enabled) { Inside(text, icon) }

@Composable
fun SideButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, enabled: Boolean = true) =
    OutlinedButton(onClick, modifier.heightIn(min = 48.dp), enabled, contentPadding = PaddingValues(16.dp, 8.dp)) { Inside(text, icon) }

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null) =
    TextButton(onClick, modifier.heightIn(min = 48.dp)) { Inside(text, icon) }

@Composable
private fun RowScope.Inside(text: String, @DrawableRes icon: Int?) {
    if (icon != null) { Sign(icon, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(ButtonDefaults.IconSpacing)) }
    Text(text, textAlign = TextAlign.Center)
}

@Composable
fun Chips(content: @Composable () -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(0.dp)) { content() }

/** Choices in one line that moves sideways, where there are many. */
@Composable
fun ChipLine(content: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { content() }

@Composable
fun Buttons(content: @Composable () -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { content() }

/** Two things side by side, or one above the other where very large letters would squeeze them. */
@Composable
fun Beside(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) =
    if (LocalDensity.current.fontScale > 1.5f) Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        first(Modifier.fillMaxWidth()); second(Modifier.fillMaxWidth())
    } else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { first(Modifier.weight(1f)); second(Modifier.weight(1f)) }

@Composable
fun Chip(text: String, on: Boolean, onClick: () -> Unit) =
    FilterChip(on, onClick, { Text(text) }, leadingIcon = if (on) ({ Sign(R.drawable.ic_check, modifier = Modifier.size(18.dp)) }) else null)

/** One of a few ways, side by side; as separate chips where very large letters would not fit. */
@Composable
fun <T> OneOf(options: List<Pair<T, String>>, chosen: T, modifier: Modifier = Modifier, choose: (T) -> Unit) =
    if (LocalDensity.current.fontScale > 1.5f) Chips { options.forEach { (value, name) -> Chip(name, value == chosen) { choose(value) } } }
    else SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (value, name) ->
            SegmentedButton(value == chosen, { choose(value) }, SegmentedButtonDefaults.itemShape(i, options.size), icon = {}, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(name, textAlign = TextAlign.Center)
            }
        }
    }

/** How fast the Polish is said. It stands on every page that speaks at length (Martin, 30 Dec 2026). */
@Composable
fun SpeedRow() {
    val app = LocalApp.current
    val label = app.t("set.speed")
    Row(Modifier.fillMaxWidth().semantics { contentDescription = label }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Sign(R.drawable.ic_speed, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        OneOf(Store.SPEEDS, app.store.speed) { app.store.chooseSpeed(it) }
    }
}

// ── Sound ────────────────────────────────────────────────────────────────

@Composable
fun ListenIcon(name: String, items: List<Say>, about: String = "") {
    val app = LocalApp.current
    val on = app.voice.saying == name
    val says = if (on) app.t("auto.stop") else listOf(app.x("Listen"), about).filter { it.isNotEmpty() }.joinToString(": ")
    FilledTonalIconButton({ app.ear.cancel(); app.voice.play(name, items) }, Modifier.size(48.dp)) {
        Sign(if (on) R.drawable.ic_stop else R.drawable.ic_listen, says)
    }
}

@Composable
fun ListenIcon(tag: String, text: String) = ListenIcon(tag, listOf(Say(tag, text)), text)

@Composable
fun ListenButton(name: String, items: List<Say>, modifier: Modifier = Modifier, text: String = LocalApp.current.x("Listen"), icon: Int = R.drawable.ic_listen, also: () -> Unit = {}) {
    val app = LocalApp.current
    val on = app.voice.saying == name
    val go = { also(); app.ear.cancel(); app.voice.play(name, items) }
    if (on) BigButton(app.t("auto.stop"), go, modifier, R.drawable.ic_stop) else SideButton(text, go, modifier, icon)
}

private val WORDS = Regex("[\\p{L}\\p{N}]+(?:-[\\p{L}]+)*")

/**
 * A Polish text whose words can each be touched for their meaning, and light up as they are said. [tag] is the name the voice
 * knows it by.
 */
@Composable
fun Polish(text: String, tag: String, modifier: Modifier = Modifier, words: List<Word> = emptyList(), means: String = "", key: String = "", style: TextStyle = PolishLine) {
    val app = LocalApp.current
    val spot = app.voice.spot?.takeIf { it.tag == tag }
    val lit = SpanStyle(background = MaterialTheme.colorScheme.primary, color = MaterialTheme.colorScheme.onPrimary)
    val shown = remember(text, spot, lit) {
        buildAnnotatedString {
            var from = 0
            for (w in WORDS.findAll(text)) {
                append(text.substring(from, w.range.first))
                withLink(LinkAnnotation.Clickable("word", TextLinkStyles()) {
                    app.touch(Tapped(w.value, lookUp(w.value, words, app.content.dictionary), text, means, key))
                }) {
                    if (spot != null && w.range.first < spot.end && w.range.last >= spot.start) withStyle(lit) { append(w.value) } else append(w.value)
                }
                from = w.range.last + 1
            }
            append(text.substring(from))
        }
    }
    Text(shown, modifier, style = style)
}

// ── Saying it aloud ──────────────────────────────────────────────────────

/** The microphone, and how near the learner came, word by word. */
@Composable
fun SayIt(name: String, expected: String, attempt: Attempt?, onAttempt: (Attempt) -> Unit) {
    val app = LocalApp.current
    val on = app.ear.listening == name
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Microphone(name, app.x("Tap and read this line aloud")) { heard -> bestAttempt(expected, heard)?.let(onAttempt) }
        if (attempt != null && !on) Verdict(attempt)
    }
}

@Composable
fun Microphone(name: String, text: String, main: Boolean = false, onHeard: (List<String>) -> Unit) {
    val app = LocalApp.current
    val on = app.ear.listening == name
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        if (on) BigButton(app.x("Listening… Tap here when you have finished."), { app.ear.finish() }, icon = R.drawable.ic_stop)
        else {
            val go = { app.voice.stop(); app.ear.listen(name, onHeard) }
            if (main) BigButton(text, go, Modifier.fillMaxWidth(), R.drawable.ic_mic) else SideButton(text, go, icon = R.drawable.ic_mic)
        }
        app.ear.trouble?.takeIf { it.first == name && !on }?.let {
            Text(app.x(it.second), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun Verdict(a: Attempt) {
    val app = LocalApp.current
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally
    ) {
        Text("${a.score}%", style = MaterialTheme.typography.headlineMedium, color = if (a.score >= 80) scheme.tertiary else scheme.primary)
        // Not by colour alone: a word that was close is underlined, one that was missed is struck through
        Text(buildAnnotatedString {
            a.words.forEachIndexed { i, w ->
                if (i > 0) append(" ")
                withStyle(
                    when (w.heard) {
                        Heard.EXACT -> SpanStyle(color = scheme.tertiary)
                        Heard.CLOSE -> SpanStyle(color = scheme.primary, textDecoration = TextDecoration.Underline)
                        Heard.MISSED -> SpanStyle(color = scheme.error, textDecoration = TextDecoration.LineThrough)
                    }
                ) { append(w.text) }
            }
        }, style = PolishWord, textAlign = TextAlign.Center)
        Quiet(app.x("{a} exact · {b} close · {c} missed", "a" to a.exact, "b" to a.close, "c" to a.missed), align = TextAlign.Center)
        if (a.missed + a.close > 0) Quiet(app.x("You said:") + " " + a.heard, align = TextAlign.Center)
    }
}

/** A text in short parts to say one after another, or as a whole. */
@Composable
fun Drill(name: String, parts: List<Pair<String, String>>, whole: String, partName: String, wholeName: String) {
    val app = LocalApp.current
    var asWhole by rememberSaveable(name) { mutableStateOf(false) }
    var at by rememberSaveable(name) { mutableIntStateOf(0) }
    var attempts by remember(name) { mutableStateOf(emptyMap<Int, Attempt>()) }
    val many = parts.size > 1
    val i = if (asWhole || !many) WHOLE else at
    val (text, means) = if (i == WHOLE) whole to "" else parts[i]
    val tag = "$name/$i"
    fun move(to: Int) { app.voice.stop(); app.ear.cancel(); at = to }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
        if (many) OneOf(listOf(false to app.x("Part by part"), true to wholeName), asWhole) { app.voice.stop(); app.ear.cancel(); asWhole = it }
        if (i != WHOLE) Quiet("$partName " + app.x("{n} of {m}", "n" to i + 1, "m" to parts.size))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Polish(text, tag, means = means, style = if (i == WHOLE) PolishLine else PolishBig)
                if (means.isNotEmpty()) Quiet(means)
            }
            ListenIcon(tag, text)
        }
        SayIt(tag, text, attempts[i]) { attempts = attempts + (i to it) }
        if (i != WHOLE) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            SideButton(app.x("Prev"), { move(at - 1) }, Modifier.weight(1f), enabled = at > 0)
            SideButton(app.x("Next"), { move(at + 1) }, Modifier.weight(1f), enabled = at < parts.lastIndex)
        }
        val done = attempts.filterKeys { it != WHOLE }.values
        if (many && done.isNotEmpty()) Quiet(
            app.x("Your scores ({n} of {m}, average {p}%)", "n" to done.size, "m" to parts.size, "p" to done.map { it.score }.average().toInt())
        )
    }
}

private const val WHOLE = -1

/** A bordered place for something chosen, right or wrong; used by the quizzes. */
@Composable
fun Choice(text: String, state: Boolean?, polish: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (back, front) = when (state) {
        true -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        false -> scheme.errorContainer to scheme.onErrorContainer
        null -> scheme.surfaceContainerHigh to scheme.onSurface
    }
    Surface(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        RoundedCornerShape(14.dp), back, front, border = if (state == null) BorderStroke(1.dp, scheme.outlineVariant) else null
    ) {
        Row(Modifier.padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = if (polish) PolishWord.copy(fontWeight = FontWeight.Normal) else MaterialTheme.typography.bodyLarge)
            if (state != null) Sign(if (state) R.drawable.ic_check else R.drawable.ic_close)
        }
    }
}
