package uk.newbroman.wierszyki

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Pictures of the screens, with the phone's voice, ear and shop imitated: build/pictures/. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PicturesTest(private val shot: Shot) {
    data class Shot(val name: String, val pages: List<String>, val size: String = SMALL, val lang: String = "en", val dark: Boolean = false, val fresh: Boolean = false, val font: Float = 1.15f, val press: String = "", val said: String? = null) {
        override fun toString() = name
    }

    companion object {
        const val SMALL = "w360dp-h800dp-xhdpi"
        const val DOOGEE = "w424dp-h944dp-xhdpi"
        const val STORE = "w360dp-h640dp-xxhdpi" // for the store page, which takes nothing longer than two to one
        const val LAND = "w800dp-h360dp-land-xhdpi"
        const val TABLET = "w900dp-h1200dp-mdpi"
        private val ALL = listOf(
            "home", "today", "rhymes", "rhyme/102", "sayings", "saying/101", "idioms", "idiom/i2", "jokes", "joke/100", "quiz", "quiz/gap", "quiz/rhymes",
            "quiz/sayings", "quiz/jokes", "cards", "mine", "add", "progress", "search", "settings", "help", "support", "guide"
        )
        private fun stack(p: String) = if (p == "home") listOf("home") else listOf("home", p)

        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots(): List<Shot> = ALL.map { Shot("light-" + it.replace('/', '-'), stack(it)) } +
            ALL.map { Shot("dark-" + it.replace('/', '-'), stack(it), DOOGEE, dark = true) } +
            Language.ALL.keys.flatMap { l -> listOf("home", "rhyme/102", "saying/101", "settings", "cards").map { Shot("lang-$l-" + it.replace('/', '-'), stack(it), lang = l) } } +
            listOf("home", "rhyme/102", "cards", "settings").flatMap { listOf(Shot("land-" + it.replace('/', '-'), stack(it), LAND), Shot("tablet-" + it.replace('/', '-'), stack(it), TABLET, font = 1f)) } +
            listOf("home", "rhyme/102", "quiz/gap", "cards").map { Shot("big-" + it.replace('/', '-'), stack(it), font = 2f) } +
            listOf("Vocab", "Grammar", "Practice", "Quiz").map { Shot("tab-$it", stack("rhyme/102"), press = it) } +
            listOf("home", "rhyme/102", "saying/101", "quiz/gap", "cards").mapIndexed { i, it -> Shot("store-${i + 1}", stack(it), STORE, font = 1f) } +
            listOf(Shot("store-6", stack("rhyme/102"), STORE, dark = true, font = 1f), Shot("store-7", stack("joke/100"), STORE, dark = true, font = 1f, press = "Show punchline")) +
            listOf(Shot("welcome", listOf("home"), fresh = true), Shot("welcome-dark-ja", listOf("home"), DOOGEE, "ja", true, true), Shot("card-open", stack("cards"), press = "Show answer"),
                Shot("card-right", stack("cards"), press = "Say it in Polish", said = "rak"), Shot("card-wrong", stack("cards"), press = "Say it in Polish", said = "tak jest"),
                Shot("card-wrong-dark-de", stack("cards"), DOOGEE, "de", true, press = "Auf Polnisch sagen", said = "tak jest"), Shot("card-new", stack("cards"), fresh = true, press = "new"),
                Shot("joke-told", stack("joke/100"), press = "Show punchline"), Shot("word", emptyList()), Shot("word-dark", emptyList(), DOOGEE, "de", true), Shot("verdict", emptyList(), press = "verdict"))
    }

    @get:Rule val rule = createComposeRule()

    private class Quietly(override val spot: Spot?) : Speaker {
        override val saying: String? = spot?.tag
        override val hasPolish = true
        override val voices = listOf(PolishVoice("a", 1, false), PolishVoice("b", 2, false), PolishVoice("c", 3, true))
        override fun play(name: String, items: List<Say>, voice: String?) {}
        override fun stop() {}
        override fun refresh() {}
        override fun look() {}
    }
    private class Hears(val said: String) : Listener by Deaf {
        override fun listen(name: String, heard: (List<String>) -> Unit) = heard(listOf(said))
    }
    private object Deaf : Listener {
        override val listening: String? = null
        override val trouble: Pair<String, String>? = null
        override fun listen(name: String, heard: (List<String>) -> Unit) {}
        override fun finish() {}
        override fun cancel() {}
    }
    private object Shop : Supporter {
        override val fromPlay = true
        override val levels = listOf(Level("a", "Supporter", "£1.99"), Level("b", "Good friend", "£4.99"), Level("c", "Patron", "£9.99"))
        override val said = "thanks"
        override fun refresh() {}
        override fun buy(id: String) {}
    }
    private object Hand : Phone {
        override val version = "2.0 (4)"
        override fun open(url: String) {}
        override fun openStorePage() {}
        override fun openVoiceSettings() {}
        override fun saveBackup() {}
        override fun pickBackup() {}
        override fun chooseLanguage(code: String) {}
    }

    @Test fun picture() {
        RuntimeEnvironment.setQualifiers("+" + shot.size)
        RuntimeEnvironment.setFontScale(shot.font)
        val language = Language(shot.lang, asset("${shot.lang}.json"))
        val content = Content(asset("content.json"), language)
        val new = shot.press == "new"
        val store = Store(MapShelf(if (new) mutableMapOf() else mutableMapOf("srs" to """{"v:102:1":{"box":1,"due":0}}""")))
        if (new) store.markWelcomed()
        store.chooseLook(if (shot.dark) Look.DARK else Look.LIGHT)
        if (!shot.fresh) {
            store.markWelcomed()
            store.flipRhyme(102); store.flipSaying("101"); store.flipIdiom("i2"); store.gradeCard("v:102:0", true); store.gradeCard("s:101", false)
            store.addWord(OwnWord("rak", "d.rak", "crayfish", "Idzie rak nieborak,")); store.addResult(102, null, 3, 4)
        }
        val voice = Quietly(Spot("r102.l0", 6, 9))
        rule.setContent {
            if (shot.pages.isNotEmpty()) Wierszyki(content, language, store, voice, shot.said?.let { Hears(it) } ?: Deaf, Shop, Hand, SnackbarHostState(), shot.pages)
            else WierszykiTheme(shot.dark) {
                CompositionLocalProvider(LocalApp provides App(content, language, store, voice, Deaf, Shop, Hand, Nav(listOf("home")) {}) {}) {
                    Surface {
                        if (shot.press == "verdict") Verdict(compare("Stary niedźwiedź mocno śpi", "stary niedzwiedzi śpi"))
                        else WordCard(Tapped("niedźwiedzia", Word("niedźwiedź", content.meaningOf("r101.v0")!!, "r101.v0"), "", "", ""))
                    }
                }
            }
        }
        if (shot.press.isNotEmpty() && shot.press !in setOf("verdict", "new")) { rule.onAllNodesWithText(shot.press)[0].performScrollTo().performClick(); rule.waitForIdle() }
        rule.onRoot().captureRoboImage("build/pictures/${shot.name}.png")
    }
}
