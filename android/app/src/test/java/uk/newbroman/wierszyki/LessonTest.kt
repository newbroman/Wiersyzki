package uk.newbroman.wierszyki

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Two rounds of the five minutes on the same day, step by step, as a learner without a microphone goes through them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w424dp-h1700dp-xhdpi")
class LessonTest {
    @get:Rule val rule = createComposeRule()

    private fun press(text: String) { rule.onAllNodesWithText(text).onFirst().performClick(); rule.waitForIdle() }

    /** Any of the words to choose from. */
    private fun chooseAWord() {
        val all = rule.onAllNodes(hasClickAction())
        val at = all.fetchSemanticsNodes().indexOfFirst { n -> n.config.getOrNull(SemanticsProperties.Text)?.singleOrNull()?.text?.matches(Regex("\\p{Ll}+")) == true }
        all[at].performClick(); rule.waitForIdle()
    }

    @Test fun theSecondRoundOfADayIsNew() {
        val language = Language("en", asset("en.json"))
        val content = Content(asset("content.json"), language)
        val store = Store(MapShelf()).apply { markWelcomed() }
        rule.setContent { Wierszyki(content, language, store, PicturesTest.Quietly(null), PicturesTest.Deaf, PicturesTest.Shop, PicturesTest.Hand, SnackbarHostState(), listOf("home")) }
        val lines = lessonLines(content.rhymes).map { it.second }
        for (round in 0..1) {
            press(if (round == 0) "Start" else "Once more")
            rule.onNodeWithText(lines[round].pl).assertIsDisplayed()
            press("Continue")
            rule.onNodeWithText(content.sayings[round].pl).assertIsDisplayed()
            press(content.sayings[round].meaning); press("Continue")
            repeat(3) { rule.onNodeWithText("New: listen, then say it").assertIsDisplayed(); press("Continue") }
            repeat(3) { press("Show answer"); press("Got it") }
            press("Continue")
            chooseAWord(); press("Continue")
            rule.onNodeWithText("Done for today.").assertIsDisplayed()
            press("Home")
        }
        assertEquals(2 to 2, store.lessonLine to store.lessonSaying)
        assertEquals("six words, each known once", 6, store.boxes.values.count { it.box == 1 })
    }
}
