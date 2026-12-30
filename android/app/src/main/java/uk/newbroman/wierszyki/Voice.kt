package uk.newbroman.wierszyki

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** One of the phone's Polish voices. [online] ones need the internet. */
data class PolishVoice(val name: String, val number: Int, val online: Boolean)

/** Where the speech is: in the text shown under [tag], from [start] to [end]. */
data class Spot(val tag: String, val start: Int, val end: Int)

/** A text to say. [tag] names it on the page, so that its words light up there. [means] is said in the learner's language. */
data class Say(val tag: String, val text: String, val means: Boolean = false, val slower: Float = 1f)

/** What a screen needs from the voice; a picture of the screen in a test has a silent one. */
interface Speaker {
    /** The words being said now, and the name of what is being said. */
    val spot: Spot?
    val saying: String?
    /** Null while the engine is starting. */
    val hasPolish: Boolean?
    val voices: List<PolishVoice>
    /** Says the items one after another. Asked again for what it is saying, it stops. */
    fun play(name: String, items: List<Say>, voice: String? = null)
    fun stop()
    /** Starts the engine again: a voice that was just installed is found only then. */
    fun refresh()
    /** Asks the engine again which voices it has. Just after its first start it does not know them all. */
    fun look()
}

fun Speaker.say(tag: String, text: String) = play(tag, listOf(Say(tag, text)))

class PhoneVoice(
    context: Context, private val store: Store, private val learner: () -> String, private val problem: (NoVoice) -> Unit
) : Speaker {
    enum class NoVoice { NO_POLISH }

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var known = emptyMap<String, Voice>()
    private var turn = 0
    private var marksWords = false // whether this engine says which word it is at

    override var spot by mutableStateOf<Spot?>(null); private set
    override var saying by mutableStateOf<String?>(null); private set
    override var hasPolish by mutableStateOf<Boolean?>(null); private set
    override var voices by mutableStateOf(emptyList<PolishVoice>()); private set

    private class Step(val say: Say, val piece: Piece, val voice: String?)
    private var steps = emptyList<Step>()
    private var at = 0
    private var now = ""             // the piece being said, as the engine names it back
    private var usualVoice = false   // whether that piece had to go to the phone's usual voice

    init { refresh() }

    override fun refresh() {
        stop()
        engine?.shutdown()
        engine = TextToSpeech(app) { status -> main.post { ready(status == TextToSpeech.SUCCESS) } }
    }

    private fun ready(ok: Boolean) {
        val tts = engine
        if (!ok || tts == null) { hasPolish = false; return }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) { on(id) { if (!marksWords) light(it, 0, it.piece.text.length) } }
            override fun onRangeStart(id: String, start: Int, end: Int, frame: Int) { on(id) { marksWords = true; light(it, start, end) } }
            override fun onDone(id: String) { on(id) { after(it.piece.pause) } }
            @Deprecated("Deprecated in Java") override fun onError(id: String) { on(id) { failed(it) } }
            override fun onError(id: String, code: Int) { on(id) { failed(it) } }
        })
        hasPolish = try { tts.isLanguageAvailable(POLISH) >= TextToSpeech.LANG_AVAILABLE } catch (e: Exception) { false }
        look()
    }

    override fun look() {
        val tts = engine ?: return
        known = try { tts.voices.orEmpty().filter { isPolish(it) }.associateBy { it.name } } catch (e: Exception) { emptyMap() }
        voices = choose(known.values.map { Found(it.name, it.isNetworkConnectionRequired, it.quality) })
    }

    private fun isPolish(v: Voice) = (v.locale.language == "pl" || v.locale.language == "pol") &&
        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features.orEmpty()

    override fun play(name: String, items: List<Say>, voice: String?) {
        val again = saying == name
        stop()
        if (again) return
        if (hasPolish == false) { problem(NoVoice.NO_POLISH); return }
        if (hasPolish == null) return
        steps = items.flatMap { s -> pieces(s.text).map { Step(s, it, voice) } }
        at = 0
        if (steps.isEmpty()) return
        saying = name
        next()
    }

    override fun stop() {
        turn++
        main.removeCallbacksAndMessages(WAIT)
        engine?.stop()
        spot = null
        saying = null
        steps = emptyList()
    }

    fun close() { stop(); engine?.shutdown(); engine = null }

    private fun next(usual: Boolean = false) {
        now = "$turn/$at/$usual"
        usualVoice = usual
        val step = steps.getOrNull(at) ?: run { stop(); return }
        val tts = engine ?: return
        val say = step.say
        if (say.means) {
            val lang = learner()
            // Android has no voices for Nynorsk; the Bokmål one is the nearest
            val locale = Locale.forLanguageTag(if (lang == "nn") "nb-NO" else if (lang == "en") "en-GB" else lang)
            if (tts.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) { at++; next(); return }
        } else {
            tts.setLanguage(POLISH)
            if (!usual) known[step.voice ?: store.voice]?.let { tts.voice = it }
        }
        tts.setSpeechRate(if (say.means) 0.95f else (store.speed * say.slower).coerceAtLeast(0.3f))
        if (tts.speak(step.piece.text, TextToSpeech.QUEUE_FLUSH, Bundle(), now) != TextToSpeech.SUCCESS) failed(step)
    }

    private fun light(step: Step, start: Int, end: Int) {
        if (step.say.tag.isEmpty() || step.say.means) return
        spot = Spot(step.say.tag, step.piece.start + start, step.piece.start + end)
    }

    private fun after(pause: Long) {
        at++
        if (at >= steps.size) { stop(); return }
        spot = null
        val mine = turn
        main.postAtTime({ if (mine == turn) next() }, WAIT, android.os.SystemClock.uptimeMillis() + pause)
    }

    /** A voice that needs the internet may fail without it: say the piece with the phone's usual voice instead. */
    private fun failed(step: Step) {
        if (!usualVoice && !step.say.means && (step.voice ?: store.voice).isNotEmpty()) next(usual = true) else after(200)
    }

    /** The engine answers on its own thread, and sometimes about something that was stopped meanwhile. */
    private fun on(id: String, act: (Step) -> Unit) {
        main.post {
            if (id != now) return@post
            steps.getOrNull(at)?.let(act)
        }
    }

    companion object {
        val POLISH: Locale = Locale.forLanguageTag("pl-PL")
        private val WAIT = Any()

        data class Found(val name: String, val online: Boolean, val quality: Int)

        /**
         * One entry for each speaker. Google's engine lists most twice, as ...-local and ...-network, and one of them a third
         * time as pl-PL-language: the one on the phone is kept. The numbers follow the names, so they stay the same.
         */
        fun choose(found: List<Found>): List<PolishVoice> {
            val people = found.groupBy { it.name.removeSuffix("-local").removeSuffix("-network") }
            val named = people.filterKeys { !it.endsWith("-language") }.ifEmpty { people }
            return named.toSortedMap().values.mapIndexed { i, same ->
                val best = same.sortedWith(compareBy<Found> { it.online }.thenByDescending { it.quality }).first()
                PolishVoice(best.name, i + 1, best.online)
            }.sortedBy { it.online }.mapIndexed { i, v -> v.copy(number = i + 1) }
        }
    }
}
