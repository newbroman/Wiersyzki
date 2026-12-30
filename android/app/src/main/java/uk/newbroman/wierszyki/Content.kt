package uk.newbroman.wierszyki

import org.json.JSONArray
import org.json.JSONObject

/*
 * What the app teaches, from assets/content.json, with the explanations and the interface in one of the 14 languages
 * (assets/<language>.json). Both are written by tools/app-page/build.mjs from the web page and android/texts/.
 */

data class Line(val pl: String, val means: String, val key: String)
data class Word(val pl: String, val means: String, val key: String)
data class Note(val point: String, val text: String)
data class Gap(val line: Int, val hint: String, val answer: String, val choices: List<String>)

data class Rhyme(
    val id: Int, val emoji: String, val difficulty: String, val verified: Boolean, val source: String,
    val author: String, val era: String, val culture: String, val origin: String,
    val title: String, val titleMeans: String,
    val lines: List<Line>, val words: List<Word>, val grammar: List<Note>, val questions: List<Gap>
)

/** A proverb, an idiom, or a saying of the learner's own ([own]; its id then begins with c). */
data class Saying(
    val id: String, val pl: String, val literal: String, val meaning: String, val explanation: String,
    val meaningPl: String, val explanationPl: String, val theme: String, val source: String,
    val verified: Boolean, val own: Boolean
)

data class Joke(
    val id: Int, val kind: String, val pun: Boolean, val setup: String, val punchline: String,
    val setupMeans: String, val punchlineMeans: String, val explanation: String, val source: String,
    val verified: Boolean, val words: List<Word>
)

data class Theme(val key: String, val emoji: String, val en: String)

class Content(json: String, private val language: Language) {
    private val all = JSONObject(json)

    private fun say(key: String, english: String) = language.explain(key) ?: english

    val rhymes: List<Rhyme> = all.getJSONArray("rhymes").objects().map { r ->
        val id = r.getInt("id")
        val k = "r$id."
        Rhyme(
            id, r.text("emoji"), r.text("difficulty"), r.optBoolean("verified"), r.text("source_url"),
            say("${k}a", r.text("author")), say("${k}e", r.text("era")), say("${k}n", r.text("cultural_note")), r.text("origin"),
            r.text("title"), say("${k}t", r.text("english_title")),
            r.getJSONArray("lines").objects().mapIndexed { i, l -> Line(l.text("pl"), say("${k}l$i", l.text("en")), "${k}l$i") },
            r.getJSONArray("vocab").objects().mapIndexed { i, v -> Word(v.text("word"), say("${k}v$i", v.text("meaning")), "${k}v$i") },
            r.getJSONArray("grammar").objects().mapIndexed { i, g -> Note(say("${k}g${i}p", g.text("point")), say("${k}g${i}n", g.text("note"))) },
            r.getJSONArray("questions").objects().map { q -> Gap(q.getInt("lineIndex"), q.text("hint"), q.text("answer"), q.getJSONArray("choices").strings()) }
        )
    }

    val sayings: List<Saying> = all.getJSONArray("sayings").objects().map { saying(it, "s${it.getInt("id")}", it.getInt("id").toString()) }
    val idioms: List<Saying> = all.getJSONArray("idioms").objects().map { saying(it, it.text("id"), it.text("id")) }

    private fun saying(s: JSONObject, k: String, id: String) = Saying(
        id, s.text("pl"), say("$k.e", s.text("en")), say("$k.m", s.text("meaning")), say("$k.x", s.text("explanation")),
        s.text("meaning_pl"), s.text("explanation_pl"), s.text("theme"), s.text("source_url"), s.optBoolean("verified"), false
    )

    val jokes: List<Joke> = all.getJSONArray("jokes").objects().map { j ->
        val id = j.getInt("id")
        val k = "j$id."
        Joke(
            id, j.text("category"), j.text("type") == "pun", j.text("setup"), j.text("punchline"),
            say("${k}s", j.text("literal_setup")), say("${k}p", j.text("literal_punchline")), say("${k}x", j.text("explanation")),
            j.text("source_url"), j.optBoolean("verified"),
            j.getJSONArray("vocab").objects().mapIndexed { i, v -> Word(v.text("word"), say("${k}v$i", v.text("meaning")), "${k}v$i") }
        )
    }

    /** Joke kinds in their order, with an emoji in front of the Polish name. */
    val jokeKinds: Map<String, String> = all.getJSONObject("jokeKinds").let { o -> o.keys().asSequence().associateWith { o.getString(it) } }
    val idiomThemes: List<Theme> = all.getJSONArray("idiomThemes").objects().map { Theme(it.text("key"), it.text("emoji"), it.text("en")) }

    val dictionary: Map<String, Word> = all.getJSONObject("dictionary").let { o ->
        o.keys().asSequence().associateWith { Word(it, say("d.$it", o.getString(it)), "d.$it") }
    }

    /** Every explanation of a word or a line by its key, so that a word the learner kept follows the language of the app. */
    private val byKey: Map<String, String> by lazy {
        buildMap {
            rhymes.forEach { r -> r.words.forEach { put(it.key, it.means) }; r.lines.forEach { put(it.key, it.means) } }
            jokes.forEach { j -> j.words.forEach { put(it.key, it.means) } }
            dictionary.values.forEach { put(it.key, it.means) }
        }
    }

    fun meaningOf(key: String): String? = byKey[key]
}

class Language(val code: String, json: String) {
    private val ui: Map<String, String>
    private val content: Map<String, String>

    init {
        val o = JSONObject(json)
        ui = o.getJSONObject("ui").texts()
        content = o.getJSONObject("content").texts()
    }

    fun explain(key: String): String? = content[key]

    /** An interface text by its key. The app draws its own icons, so the signs that the web page puts around some are dropped. */
    fun t(key: String): String = (ui[key] ?: key).replace(SIGNS, "")

    /** An interface text that the web page names by its English words, with its {gaps} filled. */
    fun x(english: String, vararg vars: Pair<String, Any>): String =
        vars.fold(ui["x:$english"] ?: english) { s, (k, v) -> s.replace("{$k}", v.toString()) }

    companion object {
        private val SIGNS = Regex("^[‹▶■✨⬇⬆↻🔀✓←\\s]+(?=\\S)|\\s*[›→]$")
        val ALL = linkedMapOf(
            "en" to "English", "pl" to "Polski", "bg" to "Български", "cy" to "Cymraeg", "de" to "Deutsch", "es" to "Español",
            "fr" to "Français", "it" to "Italiano", "ja" to "日本語", "nb" to "Norsk bokmål", "nn" to "Norsk nynorsk",
            "pt-BR" to "Português (Brasil)", "vi" to "Tiếng Việt", "zh-Hans" to "简体中文"
        )

        /** The app's language for a phone's language tag, or null when the app does not have it. */
        fun match(tag: String): String? = when (val main = tag.substringBefore('-').lowercase()) {
            "pt" -> "pt-BR"
            "zh" -> "zh-Hans"
            "no" -> "nb"
            else -> main.takeIf { it in ALL }
        }
    }
}

fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key)
fun JSONObject.texts(): Map<String, String> = keys().asSequence().associateWith { getString(it) }
fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
