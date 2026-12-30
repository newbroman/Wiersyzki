package uk.newbroman.wierszyki

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.time.Instant
import java.time.LocalDate

/** Where the texts are kept: the phone's preferences in the app, a map in a test. */
interface Shelf {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

data class Result(val date: String, val rhyme: Int?, val quiz: String?, val score: Int, val total: Int)

enum class Look { SYSTEM, LIGHT, DARK }

/**
 * What the learner has saved. The names and the JSON are those of the web page, so that its backup files, and what the
 * app kept while it was that page in a window, open here, and the other way round.
 */
class Store(private val shelf: Shelf) {
    var rhymes by mutableStateOf(emptySet<Int>()); private set
    var sayings by mutableStateOf(emptySet<String>()); private set
    var idioms by mutableStateOf(emptySet<String>()); private set
    var results by mutableStateOf(emptyList<Result>()); private set
    var wrong by mutableStateOf(emptyMap<String, Int>()); private set
    var ownSayings by mutableStateOf(emptyList<Saying>()); private set
    var ownWords by mutableStateOf(emptyList<OwnWord>()); private set
    var boxes by mutableStateOf(emptyMap<String, Box>()); private set
    var days by mutableStateOf(emptyList<String>()); private set
    var speed by mutableStateOf(DEFAULT_SPEED); private set
    var voice by mutableStateOf(""); private set
    var look by mutableStateOf(Look.SYSTEM); private set
    var lessonDone by mutableStateOf(""); private set
    var welcomed by mutableStateOf(false); private set

    /** Which line and which saying the next daily lesson takes. */
    var lessonLine = 0; private set
    var lessonSaying = 0; private set

    init { load() }

    fun load() {
        val saved = json("bookmarks") as? JSONObject ?: JSONObject()
        rhymes = saved.optJSONArray("rhymes")?.let { a -> (0 until a.length()).map { a.optInt(it) }.toSet() }.orEmpty()
        sayings = saved.optJSONArray("sayings")?.strings()?.toSet().orEmpty()
        idioms = saved.optJSONArray("idioms")?.strings()?.toSet().orEmpty()
        results = list("history") { o ->
            Result(o.text("date"), if (o.has("rhymeId")) o.optInt("rhymeId") else null, o.text("quiz").ifEmpty { null }, o.optInt("score"), o.optInt("total"))
        }
        wrong = (json("wrongLog") as? JSONObject)?.let { o -> o.keys().asSequence().associateWith { o.optInt(it) } }.orEmpty()
        ownSayings = list("customSayings") { o ->
            Saying(
                o.text("id"), o.text("pl"), o.text("en"), o.text("meaning"), o.text("explanation"), o.text("meaning_pl"),
                o.text("explanation_pl"), o.text("theme"), "", false, true
            )
        }.filter { it.id.isNotEmpty() && it.pl.isNotEmpty() }
        ownWords = list("words") { o -> OwnWord(o.text("pl"), o.text("key"), o.text("means"), o.text("line")) }.filter { it.pl.isNotEmpty() }
        boxes = (json("srs") as? JSONObject)?.let { o ->
            o.keys().asSequence().mapNotNull { k -> o.optJSONObject(k)?.let { k to Box(it.optInt("box"), it.optLong("due")) } }.toMap()
        }.orEmpty()
        days = (json("studyDays") as? JSONArray)?.strings().orEmpty()
        speed = (json("ttsRate") as? Number)?.toFloat()?.takeIf { it in 0.2f..2f } ?: DEFAULT_SPEED
        voice = json("voice") as? String ?: ""
        look = Look.entries.firstOrNull { it.name.lowercase() == json("theme") } ?: Look.SYSTEM
        lessonDone = json("lessonDone") as? String ?: ""
        welcomed = json("welcomed") == true
        val next = json("lessonNext") as? JSONObject ?: JSONObject()
        lessonLine = next.optInt("line")
        lessonSaying = next.optInt("saying")
    }

    private fun json(key: String): Any? = try { shelf.get(key)?.let { JSONTokener(it).nextValue() } } catch (e: JSONException) { null }

    private fun <T> list(key: String, read: (JSONObject) -> T): List<T> =
        (json(key) as? JSONArray)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map(read) }.orEmpty()

    private fun put(key: String, value: Any) = shelf.put(key, if (value is String) JSONObject.quote(value) else value.toString())

    private fun <T> array(items: Collection<T>, write: (T) -> Any = { it as Any }) = JSONArray().apply { items.forEach { put(write(it)) } }

    private fun <T> Set<T>.flip(item: T) = if (item in this) this - item else this + item

    private fun putSaved() = put(
        "bookmarks",
        JSONObject().put("rhymes", array(rhymes)).put("idioms", array(idioms))
            .put("sayings", array(sayings) { it.toIntOrNull() ?: it }) // numbers on the web page, except for the learner's own
    )

    fun flipRhyme(id: Int) { rhymes = rhymes.flip(id); putSaved() }
    fun flipSaying(id: String) { sayings = sayings.flip(id); putSaved() }
    fun flipIdiom(id: String) { idioms = idioms.flip(id); putSaved() }

    fun addResult(rhyme: Int?, quiz: String?, score: Int, total: Int) {
        results = (listOf(Result(Instant.now().toString(), rhyme, quiz, score, total)) + results).take(100)
        put("history", array(results) { r ->
            JSONObject().put("date", r.date).put("score", r.score).put("total", r.total).apply {
                r.rhyme?.let { put("rhymeId", it) }; r.quiz?.let { put("quiz", it) }
            }
        })
        studied()
    }

    fun addWrong(question: String) { wrong = wrong + (question to (wrong[question] ?: 0) + 1); put("wrongLog", JSONObject(wrong)) }
    fun clearWrong() { wrong = emptyMap(); put("wrongLog", JSONObject()) }

    fun addSaying(s: Saying) { ownSayings = ownSayings + s; putOwnSayings() }
    fun removeSaying(id: String) {
        ownSayings = ownSayings.filter { it.id != id }; putOwnSayings()
        if (id in sayings) flipSaying(id)
        forget("s:$id")
    }
    private fun putOwnSayings() = put("customSayings", array(ownSayings) { s ->
        JSONObject().put("id", s.id).put("pl", s.pl).put("en", s.literal).put("theme", s.theme).put("meaning", s.meaning)
            .put("explanation", s.explanation).put("meaning_pl", s.meaningPl).put("explanation_pl", s.explanationPl)
            .put("verified", false).put("custom", true)
    })

    fun hasWord(pl: String) = ownWords.any { wordKey(it.pl) == wordKey(pl) }
    fun addWord(w: OwnWord) { if (!hasWord(w.pl)) { ownWords = listOf(w) + ownWords; putWords() } }
    fun removeWord(pl: String) { ownWords = ownWords.filter { wordKey(it.pl) != wordKey(pl) }; putWords(); forget(wordKey(pl)) }
    private fun putWords() = put("words", array(ownWords) { w ->
        JSONObject().put("pl", w.pl).put("key", w.key).put("means", w.means).put("line", w.inLine)
    })

    fun gradeCard(key: String, known: Boolean, helped: Boolean = false) { boxes = boxes + (key to grade(boxes[key], known, System.currentTimeMillis(), helped)); putBoxes(); studied() }
    private fun forget(key: String) { if (key in boxes) { boxes = boxes - key; putBoxes() } }
    private fun putBoxes() = put("srs", JSONObject().apply { boxes.forEach { (k, b) -> put(k, JSONObject().put("box", b.box).put("due", b.due)) } })

    fun studied() {
        val today = LocalDate.now().toString()
        if (today !in days) { days = (days + today).takeLast(400); put("studyDays", array(days)) }
    }
    fun lessonReached(line: Int, saying: Int) {
        lessonLine = line; lessonSaying = saying
        put("lessonNext", JSONObject().put("line", line).put("saying", saying))
    }
    fun finishLesson() { lessonDone = LocalDate.now().toString(); put("lessonDone", lessonDone); studied() }

    fun chooseSpeed(rate: Float) { speed = rate; put("ttsRate", rate.toString().toDouble()) }
    fun chooseVoice(name: String) { voice = name; put("voice", name) }
    fun chooseLook(l: Look) { look = l; put("theme", l.name.lowercase()) }
    fun markWelcomed() { welcomed = true; put("welcomed", true) }

    fun backup(version: String, language: String): String {
        val data = JSONObject().put("uiLang", JSONObject.quote(language))
        BACKUP.forEach { k -> shelf.get(k)?.let { data.put(k, it) } }
        return JSONObject().put("app", "Wierszyki").put("version", version).put("exported", Instant.now().toString()).put("data", data).toString(2)
    }

    /** Puts a backup back. Gives the language it was made in, or null when the file is not a backup of this app. */
    fun restore(file: String): String? = try {
        val o = JSONObject(file)
        val data = o.optJSONObject("data")
        if (o.optString("app") != "Wierszyki" || data == null) null else {
            BACKUP.forEach { k -> if (data.has(k) && readable(data.getString(k))) shelf.put(k, data.getString(k)) }
            load()
            data.optString("uiLang").trim('"')
        }
    } catch (e: JSONException) { null }

    /** Takes over what the app had saved as a web page. What is already here stays. */
    fun takeOver(old: JSONObject) {
        for (k in BACKUP) if (old.has(k) && shelf.get(k) == null && readable(old.getString(k))) shelf.put(k, old.getString(k))
        load()
        if (old.length() > 0) markWelcomed()
    }

    private fun readable(json: String) = try { JSONTokener(json).nextValue(); true } catch (e: JSONException) { false }

    companion object {
        const val DEFAULT_SPEED = 0.8f
        /** Slowest first, and what each is called: 0.8 of the engine's speed is the app's usual one. */
        val SPEEDS = listOf(0.4f to "0.5×", 0.6f to "0.75×", 0.8f to "1×", 1.0f to "1.25×")
        private val BACKUP = listOf(
            "bookmarks", "history", "wrongLog", "customSayings", "words", "srs", "studyDays", "ttsRate", "voice", "theme", "lessonDone", "lessonNext"
        )
    }
}
