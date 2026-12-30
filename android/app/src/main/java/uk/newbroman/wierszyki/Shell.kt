package uk.newbroman.wierszyki

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private class Place(val page: String, val name: String, val icon: Int, val iconOn: Int)

/** Pages with the search at the top. The others leave the room to their titles. */
private val SEARCHED = setOf(Nav.HOME, "rhymes", "sayings", "idioms", "jokes", "cards", "quiz", "mine")

private val PLACES = listOf(
    Place(Nav.HOME, "menu.home", R.drawable.ic_home, R.drawable.ic_home_fill),
    Place("cards", "menu.flashcards", R.drawable.ic_cards, R.drawable.ic_cards_fill),
    Place("quiz", "sec.quiz", R.drawable.ic_quiz, R.drawable.ic_quiz_fill),
    Place("mine", "menu.mystuff", R.drawable.ic_mine, R.drawable.ic_mine_fill)
)

/** The place in the bar that the open page belongs to. */
private fun placeOf(nav: Nav) = nav.stack.getOrNull(1)?.takeIf { page -> PLACES.any { it.page == page } } ?: Nav.HOME

/** The whole app: the bars around the page, and the sheet for a word that was touched. */
@Composable
fun Wierszyki(
    content: Content, language: Language, store: Store, voice: Speaker, ear: Listener, support: Supporter, phone: Phone,
    messages: SnackbarHostState, start: List<String> = listOf(Nav.HOME)
) {
    var stack by rememberSaveable { mutableStateOf(start) }
    var tapped by remember { mutableStateOf<Tapped?>(null) }
    val nav = Nav(stack) { voice.stop(); ear.cancel(); stack = it }
    val app = remember(content, language, stack) { App(content, language, store, voice, ear, support, phone, nav) { tapped = it } }
    WierszykiTheme(isDark(store.look)) {
        CompositionLocalProvider(LocalApp provides app) {
            BackHandler(stack.size > 1) { nav.back() }
            if (!store.welcomed) Scaffold(
                topBar = { TopAppBar({ Text("Wierszyki", Modifier.semantics { heading() }) }) }, contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(messages) }
            ) { Box(Modifier.padding(it).consumeWindowInsets(it)) { GuideScreen(true) } }
            else BoxWithConstraints(Modifier.fillMaxSize()) { if (maxWidth >= 600.dp) Wide(messages) else Narrow(messages) }
            tapped?.let { WordSheet(it) { tapped = null } }
        }
    }
}

@Composable
private fun Narrow(messages: SnackbarHostState) {
    val app = LocalApp.current
    Frame(messages) {
        NavigationBar {
            PLACES.forEach { p ->
                val on = p.page == placeOf(app.nav)
                NavigationBarItem(on, { app.nav.top(p.page) }, { Sign(if (on) p.iconOn else p.icon) }, label = {
                    Text(app.t(p.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                })
            }
        }
    }
}

@Composable
private fun Wide(messages: SnackbarHostState) {
    val app = LocalApp.current
    val side = WindowInsets.safeDrawing.only(WindowInsetsSides.Start)
    Row {
        NavigationRail(windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.widthIn(max = 104.dp).weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                PLACES.forEach { p ->
                    val on = p.page == placeOf(app.nav)
                    NavigationRailItem(on, { app.nav.top(p.page) }, { Sign(if (on) p.iconOn else p.icon) }, label = {
                        Text(app.t(p.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    })
                }
            }
        }
        Box(Modifier.weight(1f).consumeWindowInsets(side)) { Frame(messages) {} }
    }
}

@Composable
private fun Frame(messages: SnackbarHostState, bottom: @Composable () -> Unit) {
    val app = LocalApp.current
    val nav = app.nav
    val pages = rememberSaveableStateHolder()
    Scaffold(
        topBar = { Top() }, bottomBar = bottom, snackbarHost = { SnackbarHost(messages) }, contentWindowInsets = WindowInsets.safeDrawing
    ) { inside ->
        AnimatedContent(
            nav.stack.size to nav.here, Modifier.padding(inside).consumeWindowInsets(inside),
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(90)) }, label = "page"
        ) { (depth, page) -> pages.SaveableStateProvider("$depth/$page") { Show(page) } }
    }
}

@Composable
private fun Top() {
    val app = LocalApp.current
    val nav = app.nav
    var menu by remember { mutableStateOf(false) }
    val saved = star(nav.here)
    TopAppBar(
        title = { Text(titleOf(nav.here), Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { if (PLACES.none { it.page == nav.here }) IconButton({ nav.back() }) { Sign(R.drawable.ic_back, app.x("Back")) } },
        actions = {
            if (saved != null) IconButton(saved.second) {
                if (saved.first) Sign(R.drawable.ic_star_fill, app.x("Remove from saved"), MaterialTheme.colorScheme.primary) else Sign(R.drawable.ic_star, app.x("Save"))
            }
            if (nav.here in SEARCHED) IconButton({ nav.go("search") }) { Sign(R.drawable.ic_search, app.t("menu.search")) }
            Box {
                IconButton({ menu = true }) { Sign(R.drawable.ic_more, app.t("more")) }
                DropdownMenu(menu, { menu = false }) {
                    val entries = listOf(
                        "progress" to R.drawable.ic_progress, "settings" to R.drawable.ic_settings, "help" to R.drawable.ic_help,
                        "guide" to R.drawable.ic_info
                    ) + if (app.support.fromPlay) listOf("support" to R.drawable.ic_heart) else emptyList()
                    entries.forEach { (page, icon) ->
                        DropdownMenuItem({ Text(titleOf(page)) }, { menu = false; if (nav.here != page) nav.go(page) }, leadingIcon = { Sign(icon) })
                    }
                }
            }
        },
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surface)
    )
}

/** Whether what is open is saved, and how to change that; null for a page that can't be saved. */
@Composable
private fun star(page: String): Pair<Boolean, () -> Unit>? {
    val store = LocalApp.current.store
    val id = page.substringAfter('/')
    return when (page.substringBefore('/')) {
        "rhyme" -> (id.toInt() in store.rhymes) to { store.flipRhyme(id.toInt()) }
        "saying" -> (id in store.sayings) to { store.flipSaying(id) }
        "idiom" -> (id in store.idioms) to { store.flipIdiom(id) }
        else -> null
    }
}

@Composable
private fun titleOf(page: String): String {
    val app = LocalApp.current
    return when (page) {
        Nav.HOME -> "Wierszyki"
        "cards" -> app.t("menu.flashcards")
        "mine" -> app.t("menu.mystuff")
        "add" -> app.t("add.title")
        "progress", "search", "settings", "help" -> app.t("menu.$page")
        "support" -> app.t("support.title")
        "guide" -> app.t("menu.welcome")
        "today" -> app.t("today")
        "quiz/gap" -> app.t("gap")
        "quiz/rhymes" -> app.t("qp.rhymes")
        "quiz/sayings" -> app.x("Sayings quiz")
        "quiz/idioms" -> app.t("iq.title")
        "quiz/jokes" -> app.t("sec.jokes")
        "quiz/mixed" -> app.t("qp.mixed")
        else -> when (page.substringBefore('/')) {
            "rhyme" -> app.t("sec.rhymes")
            "saying" -> app.t("sec.sayings")
            "idiom" -> app.t("sec.idioms")
            "joke" -> app.t("sec.jokes")
            else -> app.t("sec.$page")
        }
    }
}

@Composable
private fun Show(page: String) {
    val app = LocalApp.current
    val id = page.substringAfter('/', "")
    when (page.substringBefore('/')) {
        Nav.HOME -> HomeScreen()
        "today" -> TodayScreen()
        "rhymes" -> RhymesScreen()
        "rhyme" -> app.content.rhymes.firstOrNull { "${it.id}" == id }?.let { RhymeScreen(it) }
        "sayings" -> SayingsScreen()
        "saying" -> app.sayings.firstOrNull { it.id == id }?.let { SayingScreen(it) }
        "idioms" -> IdiomsScreen()
        "idiom" -> app.content.idioms.firstOrNull { it.id == id }?.let { SayingScreen(it) }
        "jokes" -> JokesScreen()
        "joke" -> app.content.jokes.firstOrNull { "${it.id}" == id }?.let { JokeScreen(it) }
        "quiz" -> if (id.isEmpty()) QuizzesScreen() else QuizScreen(id)
        "cards" -> CardsScreen()
        "mine" -> MineScreen()
        "add" -> AddScreen()
        "progress" -> ProgressScreen()
        "search" -> SearchScreen()
        "settings" -> SettingsScreen()
        "help" -> HelpScreen()
        "support" -> SupportScreen()
        "guide" -> GuideScreen(false)
    }
}

/** What a touched word means, to hear and to keep on a card. */
@Composable
private fun WordSheet(tap: Tapped, close: () -> Unit) = ModalBottomSheet(close) { WordCard(tap) }

@Composable
fun WordCard(tap: Tapped) {
    val app = LocalApp.current
    val word = tap.word
    val kept = app.store.hasWord(tap.pl)
    Column(Modifier.fillMaxWidth().padding(24.dp, 0.dp, 24.dp, 24.dp), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tap.pl, Modifier.semantics { heading() }, style = PolishBig)
                if (word != null && !word.pl.equals(tap.pl, true)) Quiet("${app.x("from")} ${word.pl}")
            }
            ListenIcon("word/${tap.pl}", tap.pl)
        }
        if (word != null) Text(word.means, style = MaterialTheme.typography.titleMedium)
        else if (tap.lineMeans.isNotEmpty()) { Quiet(app.t("word.line")); Text(tap.lineMeans, style = MaterialTheme.typography.titleMedium) }
        else Text(app.x("Not in dictionary. Try tapping a nearby key word."))
        if (word != null || tap.lineMeans.isNotEmpty()) {
            if (kept) SideButton(app.t("word.remove"), { app.store.removeWord(tap.pl) }, Modifier.fillMaxWidth(), R.drawable.ic_delete)
            else BigButton(app.t("word.add"), {
                app.store.addWord(OwnWord(tap.pl.lowercase(), word?.key ?: tap.lineKey, word?.means ?: tap.lineMeans, tap.line.lineSequence().first()))
            }, Modifier.fillMaxWidth(), R.drawable.ic_add)
        }
    }
}
