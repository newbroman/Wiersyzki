package uk.newbroman.wierszyki

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

fun asset(name: String) = ApplicationProvider.getApplicationContext<Context>().assets.open(name).use { it.reader().readText() }
class MapShelf(val map: MutableMap<String, String> = mutableMapOf()) : Shelf {
    override fun get(key: String) = map[key]
    override fun put(key: String, value: String) { map[key] = value }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ContentTest {
    @Test fun everyLanguageLoadsWithItsOwnExplanations() {
        val en = Content(asset("content.json"), Language("en", asset("en.json")))
        for (code in Language.ALL.keys) {
            val c = Content(asset("content.json"), Language(code, asset("$code.json")))
            assertEquals(14, c.rhymes.size)
            assertEquals(33, c.sayings.size)
            if (code != "en" && code != "pl") {
                assertTrue(code, c.sayings.zip(en.sayings).all { (a, b) -> a.explanation != b.explanation && a.pl == b.pl })
                assertTrue(code, c.jokes.zip(en.jokes).all { (a, b) -> a.explanation != b.explanation })
            }
            val cards = cardPool(c, c.sayings, emptyList())
            assertEquals(cards.size, cards.map { it.key }.toSet().size)
            assertTrue(cards.all { it.pl.isNotBlank() && it.means.isNotBlank() && it.cue.isNotBlank() })
            val given = cards.filter { c -> c.kind == CardKind.WORD && forms(c.pl).any { it.length > 2 && Regex("(?<!\\p{L})" + Regex.escape(fold(it)) + "(?!\\p{L})").containsMatchIn(fold(c.cue)) } }
            assertEquals("$code: the question gives the answer away", emptyList<String>(), given.map { it.pl + ": " + it.cue })
        }
    }

    @Test fun everyTextTheCodeAsksForExists() {
        val ui = JSONObject(asset("en.json")).getJSONObject("ui")
        val de = JSONObject(asset("de.json")).getJSONObject("ui")
        val code = java.io.File("src/main/java").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        val keys = Regex("""\bt\("([a-zA-Z0-9.]+)"\)""").findAll(code).map { it.groupValues[1] }.toSet()
        assertTrue(keys.size > 80)
        assertEquals(emptyList<String>(), keys.filter { !ui.has(it) })
        val texts = Regex("""\bapp\.x\("([^"$]+)"[,)]""").findAll(code).map { it.groupValues[1] }.toSet()
        assertTrue(texts.size > 30)
        assertEquals(emptyList<String>(), texts.filter { !de.has("x:$it") })
    }

    @Test fun quizzesHaveOneRightAnswerAmongDifferentOnes() {
        val c = Content(asset("content.json"), Language("en", asset("en.json")))
        val all = c.rhymes.flatMap { rhymeQuestions(it) } + meaningQuestions(c.sayings) + meaningQuestions(c.idioms) + jokeQuestions(c.jokes) +
            List(20) { gapQuestions(c.rhymes) }.flatten()
        for (q in all) {
            assertEquals(q.toString(), 1, q.choices.count { it == q.answer })
            assertEquals(q.toString(), q.choices.size, q.choices.toSet().size)
            if (q.by == Ask.GAP) assertEquals(q.toString(), 2, q.polish.split(GAP).size)
        }
        assertEquals(10, gapQuestions(c.rhymes).size)
        val lines = lessonLines(c.rhymes)
        assertEquals("the first fourteen come from fourteen rhymes", 14, lines.take(14).map { it.first.id }.toSet().size)
        assertEquals(c.rhymes.sumOf { r -> r.lines.map { it.pl }.toSet().size }, lines.size)
    }

    /** What 1.14.1 kept, in its own form, is all still there, and goes into a backup that the web page can open. */
    @Test fun savedItemsOfTheWebVersionAreTakenOver() {
        val old = JSONObject()
            .put("bookmarks", """{"rhymes":[102],"sayings":[101,"c5"],"idioms":["i3"]}""").put("uiLang", "\"de\"")
            .put("history", """[{"date":"2026-12-29T20:00:00.000Z","rhymeId":102,"score":3,"total":4},{"date":"2026-12-29T21:00:00.000Z","quiz":"all","score":5,"total":24}]""")
            .put("customSayings", """[{"id":"c5","pl":"Moje","en":"Mine","theme":"","meaning":"","explanation":"","meaning_pl":"","explanation_pl":"","verified":false,"custom":true}]""")
            .put("srs", """{"v:102:0":{"box":2,"due":1767052800000}}""").put("studyDays", """["2026-12-29"]""").put("ttsRate", "0.6").put("wrongLog", """{"102-1":2}""")
        val shelf = MapShelf()
        val s = Store(shelf)
        s.takeOver(old)
        for (st in listOf(s, Store(shelf))) {
            assertEquals(setOf(102), st.rhymes); assertEquals(setOf("101", "c5"), st.sayings); assertEquals(setOf("i3"), st.idioms)
            assertEquals(2, st.results.size); assertEquals(102, st.results[0].rhyme); assertEquals("Moje", st.ownSayings.single().pl)
            assertEquals(Box(2, 1767052800000), st.boxes["v:102:0"]); assertEquals(0.6f, st.speed); assertEquals(2, st.wrong["102-1"])
            assertTrue(st.welcomed)
        }
        s.flipSaying("102"); s.gradeCard("s:102", true); s.addWord(OwnWord("kot", "d.kot", "cat", "")); s.chooseVoice("x"); s.chooseLook(Look.DARK); s.lessonReached(3, 2)
        val copy = Store(MapShelf())
        assertEquals("de", copy.restore(s.backup("2.0", "de")))
        assertEquals(s.sayings, copy.sayings); assertEquals(s.boxes, copy.boxes); assertEquals(s.ownWords, copy.ownWords); assertEquals(Look.DARK, copy.look); assertEquals(3 to 2, copy.lessonLine to copy.lessonSaying)
        assertTrue(shelf.map.getValue("bookmarks"), """[101,"c5",102]""" in shelf.map.getValue("bookmarks"))
        assertEquals(null, copy.restore("{}")); assertEquals(null, copy.restore("not json"))
    }
}
