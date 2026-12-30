package uk.newbroman.wierszyki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LearnTest {
    @Test fun speechIsScoredWordByWord() {
        assertEquals(100, compare("Wlazł kotek na płotek i mruga,", "wlazl kotek na plotek i mruga").score)
        val a = compare("Stary niedźwiedź mocno śpi", "no stary niedzwiedzi śpi")
        assertEquals(listOf(Heard.EXACT, Heard.CLOSE, Heard.MISSED, Heard.EXACT), a.words.map { it.heard })
        assertEquals(63, a.score)
        assertEquals(0, compare("Idzie rak", "").score)
        assertEquals("rak", spokenChoice(listOf("kotek", "rak", "zima"), listOf("tak", "rak")))
        assertNull(spokenChoice(listOf("kotek"), listOf("xyz")))
    }

    @Test fun piecesKeepTheirPlace() {
        val text = "Mama widzi: — Z takimi rękami, nie!\n— Dobrze - mamo."
        for (p in pieces(text)) {
            assertFalse("a dash would be read out: ${p.text}", Regex("[—–]").containsMatchIn(p.text))
            assertEquals(text.substring(p.start, p.start + 2), p.text.take(2))
        }
        assertEquals(listOf(1000L, 750L, 1400L), pieces(text).take(3).map { it.pause })
        assertEquals("Czarno-biały kot", pieces("Czarno-biały kot").single().text)
        assertTrue(pieces("—").isEmpty())
    }

    @Test fun cardsComeBackLaterEachTime() {
        val day = 86_400_000L
        var box: Box? = null
        val gaps = (1..6).map { box = grade(box, true, 0); box!!.due / day }
        assertEquals(listOf<Long>(1, 3, 7, 21, 60, 60), gaps)
        assertEquals(Box(0, 60_000), grade(box, false, 0))
    }

    @Test fun cardsAreAskedByTheirMeaning() {
        assertEquals("climbed/crept up", cueOf("climbed/crept up (past, masc. sing., perfective 'wleźć')"))
        assertEquals("little fence", cueOf("little fence (diminutive of 'płot'); 'na płotek' = onto the fence (accusative of motion)"))
        assertEquals("(old)", cueOf("(old)"))
        assertEquals("Wlazł kotek na $GAP i mruga,", lineWithGap("płotek", listOf("x", "Wlazł kotek na płotek i mruga,")))
        assertEquals("$GAP się", lineWithGap("ogród / śpi", listOf("Śpi się")))
        assertEquals("", lineWithGap("rak", listOf("Raki")))
    }

    @Test fun theAppMarksWhatWasSaid() {
        val garden = Card("a", "ogród / ogrodzie", "garden", "", CardKind.WORD)
        assertTrue(answerTo(garden, listOf("w ogrodzie"))!!.right)
        assertTrue(answerTo(garden, listOf("las", "ogrod"))!!.right)
        assertFalse(answerTo(garden, listOf("las"))!!.right)
        val saying = Card("s", "Gość w dom, Bóg w dom.", "", "", CardKind.SAYING)
        assertTrue(answerTo(saying, listOf("gość w dom bóg w dom"))!!.right)
        assertFalse(answerTo(saying, listOf("gość w dom"))!!.right)
    }

    @Test fun aNewCardIsHeardFirstAndAMissedOneComesBackOnce() {
        val (a, b) = listOf("a", "b").map { Card(it, it, it, "", CardKind.WORD) }
        var t = turns(listOf(a, b), mapOf("b" to Box(2, 0)))
        assertEquals(listOf(Turn(a, true), Turn(b, false)), t)
        t = afterTurn(t, true); assertEquals(listOf(Turn(b, false), Turn(a, false)), t)
        t = afterTurn(t, false); assertEquals(listOf(Turn(a, false), Turn(b, false, true)), t)
        t = afterTurn(t, true); assertEquals(listOf(Turn(b, false, true)), t)
        assertTrue(afterTurn(t, false).isEmpty())
        assertEquals(Box(1, 86_400_000L), grade(Box(4, 0), true, 0, helped = true))
    }

    @Test fun everyRoundHasTheNextOne() {
        assertEquals(listOf("a", "b", "c", "a"), (0..3).map { listOf("a", "b", "c").turn(it) })
    }

    @Test fun streakWaitsForToday() {
        val t = LocalDate.of(2026, 12, 30)
        assertEquals(2, streak(listOf("2026-12-28", "2026-12-29"), t))
        assertEquals(3, streak(listOf("2026-12-28", "2026-12-29", "2026-12-30"), t))
        assertEquals(0, streak(listOf("2026-12-28"), t))
    }

    @Test fun voicesAreListedOnceEach() {
        fun f(n: String, net: Boolean) = PhoneVoice.Companion.Found(n, net, 300)
        val v = PhoneVoice.choose(
            listOf(f("pl-PL-language", false), f("pl-pl-x-oda-network", true), f("pl-pl-x-oda-local", false), f("pl-pl-x-bmg-network", true), f("pl-pl-x-afb-local", false))
        )
        assertEquals(listOf("pl-pl-x-afb-local", "pl-pl-x-oda-local", "pl-pl-x-bmg-network"), v.map { it.name })
        assertEquals(listOf(1, 2, 3), v.map { it.number })
        assertEquals(listOf(false, false, true), v.map { it.online })
    }

    @Test fun wordsAreFoundInTheirForms() {
        val words = listOf(Word("kotek", "little cat", "k"), Word("bać się", "to fear", "b"))
        val d = mapOf("zima" to Word("zima", "winter", "z"), "kot" to Word("kot", "cat", "c"))
        assertEquals("k", lookUp("Koteczku,", words, d)?.key)
        assertEquals("z", lookUp("zimą", words, d)?.key)
        assertEquals("c", lookUp("kot", words, d)?.key)
        assertNull(lookUp("xyz", words, d))
        assertNotNull(parts("Gdzie kucharek sześć, tam nie ma co jeść.").takeIf { it.size == 2 })
    }
}
