package uk.newbroman.wierszyki

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/* The learning itself, without anything of Android in it: matching speech, looking words up, the cards and the quizzes. */

// ── What the learner said ────────────────────────────────────────────────

enum class Heard { EXACT, CLOSE, MISSED }
data class SpokenWord(val text: String, val heard: Heard)
data class Attempt(val words: List<SpokenWord>, val heard: String) {
    val exact = words.count { it.heard == Heard.EXACT }
    val close = words.count { it.heard == Heard.CLOSE }
    val missed = words.size - exact - close
    /** Near enough for a card: phones often mishear an ending, above all in a word said alone. */
    val right get() = score >= 80 || (words.size == 1 && missed == 0)
    val score = ((exact + close * 0.5) * 100 / words.size.coerceAtLeast(1)).roundToInt()
}

private val WORD = Regex("[\\p{L}\\p{N}_]+")

fun fold(s: String): String = s.lowercase().map {
    when (it) {
        'ą' -> 'a'; 'ć' -> 'c'; 'ę' -> 'e'; 'ł' -> 'l'; 'ń' -> 'n'; 'ó' -> 'o'; 'ś' -> 's'; 'ź', 'ż' -> 'z'; else -> it
    }
}.joinToString("")

fun editDistance(a: String, b: String): Int {
    var row = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val next = IntArray(b.length + 1)
        next[0] = i
        for (j in 1..b.length) {
            next[j] = if (a[i - 1] == b[j - 1]) row[j - 1] else 1 + min(row[j - 1], min(row[j], next[j - 1]))
        }
        row = next
    }
    return row[b.length]
}

private fun match(expected: String, heard: String): Heard {
    val e = fold(expected)
    val h = fold(heard)
    if (e == h) return Heard.EXACT
    val far = editDistance(e, h)
    val long = max(e.length, h.length)
    return if ((long >= 7 && far <= 2) || (long >= 4 && far <= 1)) Heard.CLOSE else Heard.MISSED
}

/** Compares word by word. Each expected word is looked for among the next three heard ones, so extra or lost words do no harm. */
fun compare(expected: String, heard: String): Attempt {
    val said = WORD.findAll(heard).map { it.value }.toList()
    var from = 0
    val words = WORD.findAll(expected).map { w ->
        var best = Heard.MISSED
        var at = -1
        for (j in from until min(from + 3, said.size)) {
            val m = match(w.value, said[j])
            if (m == Heard.EXACT) { best = m; at = j; break }
            if (m == Heard.CLOSE && best == Heard.MISSED) { best = m; at = j }
        }
        if (at >= 0) from = at + 1
        SpokenWord(w.value, best)
    }.toList()
    return Attempt(words, heard)
}

/** The best of the phone's guesses. */
fun bestAttempt(expected: String, guesses: List<String>): Attempt? = guesses.map { compare(expected, it) }.maxByOrNull { it.score }

/** The choice that the guesses are nearest to, or null when none of them sounds like any. */
fun spokenChoice(choices: List<String>, guesses: List<String>): String? =
    choices.associateWith { c -> bestAttempt(c, guesses)?.score ?: 0 }.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key

/** Parts short enough to repeat: clauses, and a clause of more than eight words in groups of five. */
fun parts(text: String): List<String> = text.split(Regex("(?<=[.!?…:;,—–])\\s+|\\n+")).map { it.trim() }
    .filter { p -> p.any { it.isLetter() } }
    .flatMap { p -> p.split(Regex("\\s+")).let { w -> if (w.size <= 8) listOf(p) else w.chunked(5).map { it.joinToString(" ") } } }

// ── The meaning of a word ────────────────────────────────────────────────

private val ENDINGS = listOf("ami", "ach", "ów", "om", "em", "esz", "isz", "ymy", "ycie", "ie", "ę", "ą", "y", "i", "a", "e", "o", "u", "ł")

/** The words of the rhyme or joke first, then the dictionary, then the dictionary without the usual endings. */
fun lookUp(tapped: String, words: List<Word>, dictionary: Map<String, Word>): Word? {
    val w = tapped.lowercase().filter { it.isLetter() || it == '-' }
    if (w.isEmpty()) return null
    val heads = words.map { v -> v to v.pl.lowercase().replace(Regex("[.,!?:;()]"), " ").trim() }
    heads.firstOrNull { (_, h) -> h.split(Regex("\\s*/\\s*|\\s{2,}")).any { it == w } }?.let { return it.first }
    dictionary[w]?.let { return it }
    if (w.length >= 3) heads.firstOrNull { (v, _) ->
        val h = v.pl.lowercase().split(Regex("\\s*[/,]\\s*"))[0]
        val shared = if (min(h.length, w.length) >= 6) 4 else 3
        ' ' !in h && h.length >= 3 && fold(h.take(shared)) == fold(w.take(shared)) && abs(h.length - w.length) <= 5
    }?.let { return it.first }
    for (end in ENDINGS) if (w.endsWith(end) && w.length > end.length + 2) {
        val stem = w.dropLast(end.length)
        for (last in listOf("", "y", "a", "o", "i")) dictionary[stem + last]?.let { return it }
    }
    return null
}

// ── The cards ────────────────────────────────────────────────────────────

enum class CardKind { WORD, SAYING, IDIOM, OWN }
/** [cue] is what the learner is asked with: the meaning in short. [line] helps: the line it comes from with a gap, or an idiom's literal words. */
data class Card(val key: String, val pl: String, val means: String, val from: String, val kind: CardKind, val cue: String = means, val line: String = "")
data class Box(val box: Int, val due: Long)
data class OwnWord(val pl: String, val key: String, val means: String, val inLine: String)
data class CardCount(val total: Int, val seen: Int, val learning: Int, val mastered: Int, val due: Int)

fun wordKey(pl: String) = "w:" + pl.lowercase()

/** The forms that a card such as "ogród / ogrodzie" takes. */
fun forms(pl: String): List<String> = pl.split(" / ").map { it.trim() }.filter { it.isNotEmpty() }

/** The meaning of a word without its notes on grammar, which quote the Polish and would give the answer away. */
fun cueOf(means: String): String {
    var s = means
    while (true) { val t = s.replace(Regex("\\s*[(（][^()（）]*[)）]"), ""); if (t == s) break; s = t }
    return s.split(Regex("[;；。]"))[0].trim(' ', ',', '.').ifEmpty { means }
}

/** The first of [lines] that has the word in it, with a gap in its place; "" when none has. */
fun lineWithGap(pl: String, lines: List<String>): String {
    for (form in forms(pl)) {
        val word = Regex("(?<![\\p{L}])" + Regex.escape(form) + "(?![\\p{L}])", RegexOption.IGNORE_CASE)
        lines.firstOrNull { word.containsMatchIn(it) }?.let { return word.replace(it, GAP) }
    }
    return ""
}

/** What the learner said for a card, at its best form and guess. */
fun answerTo(card: Card, guesses: List<String>): Attempt? = forms(card.pl).mapNotNull { bestAttempt(it, guesses) }.maxByOrNull { it.score }

/** One turn in a review. A [fresh] card is heard and repeated first, and asked from memory later; a missed one comes [back] once. */
data class Turn(val card: Card, val fresh: Boolean, val back: Boolean = false)

fun turns(cards: List<Card>, boxes: Map<String, Box>): List<Turn> = cards.map { Turn(it, it.key !in boxes) }

/** What is left once the first turn is over. */
fun afterTurn(turns: List<Turn>, known: Boolean): List<Turn> {
    val t = turns.first()
    return turns.drop(1) + if (t.fresh) listOf(Turn(t.card, false)) else if (!known && !t.back) listOf(t.copy(back = true)) else emptyList()
}

/** The learner's own words come first, so that they are the first new ones in a review. */
fun cardPool(content: Content, sayings: List<Saying>, words: List<OwnWord>): List<Card> =
    words.map { Card(wordKey(it.pl), it.pl, content.meaningOf(it.key) ?: it.means, it.inLine, CardKind.OWN) }.map { it.copy(cue = cueOf(it.means), line = lineWithGap(it.pl, listOf(it.from))) } +
        content.rhymes.flatMap { r -> r.words.mapIndexed { i, v -> Card("v:${r.id}:$i", v.pl, v.means, r.title, CardKind.WORD, cueOf(v.means), lineWithGap(v.pl, r.lines.map { it.pl })) } } +
        sayings.map { Card("s:${it.id}", it.pl, it.literal.ifEmpty { it.meaning }, "", CardKind.SAYING) } +
        content.idioms.map { Card("i:${it.id}", it.pl, it.meaning.ifEmpty { it.literal }, "", CardKind.IDIOM, line = if (it.meaning.isEmpty()) "" else it.literal) }

private val DAYS = listOf(0, 1, 3, 7, 21, 60)
private const val DAY = 86_400_000L

/**
 * A card that was known moves up a box and comes back later; one that was missed starts again and comes back in a minute.
 * One said right only after hearing it ([helped]) comes back tomorrow, however well it was known before.
 */
fun grade(old: Box?, known: Boolean, now: Long, helped: Boolean = false): Box {
    if (!known) return Box(0, now + 60_000)
    if (helped) return Box(1, now + DAY)
    val box = min((old?.box ?: 0) + 1, DAYS.size - 1)
    return Box(box, now + DAYS[box] * DAY)
}

fun dueCards(pool: List<Card>, boxes: Map<String, Box>, now: Long, fresh: Int): List<Card> =
    pool.filter { c -> boxes[c.key]?.let { it.due <= now } ?: false } + pool.filter { it.key !in boxes }.take(fresh)

fun countCards(pool: List<Card>, boxes: Map<String, Box>, now: Long): CardCount {
    val seen = pool.mapNotNull { boxes[it.key] }
    val mastered = seen.count { it.box >= 4 }
    return CardCount(pool.size, seen.size, seen.size - mastered, mastered, seen.count { it.due <= now })
}

/** Days in a row up to today, or up to yesterday while today's study is still to come. */
fun streak(days: Collection<String>, today: LocalDate): Int {
    var day = if (today.toString() in days) today else today.minusDays(1)
    var n = 0
    while (day.toString() in days) { n++; day = day.minusDays(1) }
    return n
}

// ── The quizzes ──────────────────────────────────────────────────────────

/**
 * One question. [polish] is what stands on the page, with [GAP] where a word is missing; [listen] is what the loudspeaker says.
 * [by] says what is asked. Choices in Polish can also be spoken. [log] names a rhyme question in the log of wrong answers.
 */
data class Question(
    val by: Ask, val polish: String, val listen: String, val choices: List<String>, val answer: String,
    val polishChoices: Boolean, val note: String = "", val source: String = "",
    val before: String = "", val after: String = "", val log: String = "", val byEar: Boolean = false
)

enum class Ask { GAP, MEANING, PUNCHLINE }

const val GAP = "_____"

fun rhymeQuestions(r: Rhyme): List<Question> = r.questions.mapIndexed { i, q ->
    Question(
        Ask.GAP, q.hint, r.lines.joinToString("\n") { it.pl }, q.choices.shuffled(), q.answer, true,
        note = r.words.firstOrNull { it.pl.equals(q.answer, true) }?.means ?: r.lines[q.line].means,
        source = "${r.emoji} ${r.title}",
        before = r.lines.getOrNull(q.line - 1)?.pl.orEmpty(), after = r.lines.getOrNull(q.line + 1)?.pl.orEmpty(), log = "${r.id}-$i"
    )
}

/** Questions on every rhyme. One that was answered wrongly before goes into the draw once more for each time. */
fun allRhymeQuestions(rhymes: List<Rhyme>, wrong: Map<String, Int>, most: Int = 24): List<Question> =
    rhymes.flatMap { rhymeQuestions(it) }.flatMap { q -> List(1 + (wrong[q.log] ?: 0)) { q } }.shuffled().take(most)

fun meaningQuestion(s: Saying, all: List<Saying>, asked: Ask = Ask.MEANING): Question {
    val others = all.map { it.meaning }.filter { it.isNotEmpty() && it != s.meaning }.distinct().shuffled().take(3)
    return Question(asked, s.pl, s.pl, (others + s.meaning).shuffled(), s.meaning, false, note = s.explanation)
}

fun meaningQuestions(all: List<Saying>): List<Question> = all.filter { it.meaning.isNotEmpty() }.let { l -> l.shuffled().map { meaningQuestion(it, l) } }

fun jokeQuestions(jokes: List<Joke>): List<Question> = jokes.shuffled().map { j ->
    val others = jokes.map { it.punchline }.filter { it != j.punchline }.distinct().shuffled().take(3)
    Question(Ask.PUNCHLINE, j.setup, j.setup, (others + j.punchline).shuffled(), j.punchline, true, note = j.explanation)
}

/** A line to hear with one of its words missing. The other choices are words of the same rhyme, as near in length as there are. */
fun gapQuestion(r: Rhyme, line: Int): Question? {
    val text = r.lines[line].pl
    val target = WORD.findAll(text).filter { it.value.length >= 4 }.toList().ifEmpty { return null }.random()
    val word = target.value
    val here = WORD.findAll(text).map { fold(it.value) }.toSet()
    val others = r.lines.flatMap { l -> WORD.findAll(l.pl).map { it.value.lowercase() } }
        .filter { it.length >= 3 && fold(it) !in here }.distinctBy { fold(it) }
        .shuffled().sortedBy { abs(it.length - word.length) }.take(3)
    if (others.size < 3 || WORD.findAll(text).count() < 3) return null
    return Question(
        Ask.GAP, text.replaceRange(target.range, GAP), text, (others + word.lowercase()).shuffled(), word.lowercase(), true,
        note = r.lines[line].means, source = "${r.emoji} ${r.title}", byEar = true
    )
}

fun gapQuestions(rhymes: List<Rhyme>, most: Int = 10): List<Question> =
    rhymes.flatMap { r -> r.lines.indices.map { r to it } }.shuffled().asSequence()
        .distinctBy { (r, i) -> r.lines[i].pl }.mapNotNull { (r, i) -> gapQuestion(r, i) }.take(most).toList()

/** The lines in the order the daily lesson takes them: one from each rhyme in turn, each line once. */
fun lessonLines(rhymes: List<Rhyme>): List<Pair<Rhyme, Line>> {
    val lines = rhymes.map { r -> r.lines.distinctBy { it.pl }.map { r to it } }
    return (0 until (lines.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lines.mapNotNull { it.getOrNull(i) } }
}

/** The next one each time, starting again after the last. */
fun <T> List<T>.turn(n: Int): T = this[Math.floorMod(n, size)]

// ── Speech in pieces ─────────────────────────────────────────────────────

/** A piece for the speech engine: [start] is where it stands in the whole text, [pause] the silence after it. */
data class Piece(val text: String, val start: Int, val pause: Long)

/** Cut at punctuation, with silence after each piece to think in. Dashes become spaces, or some voices read them out. */
fun pieces(whole: String): List<Piece> {
    val text = whole.replace(Regex("[—–]|(?<=\\s|^)-(?=\\s|$)"), " ")
    val out = mutableListOf<Piece>()
    var from = 0
    for (cut in Regex("(?<=[.!?…:;,—–-])\\s+|\\n+").findAll(whole).map { it.range.last + 1 } + whole.length) {
        val end = whole.substring(from, cut).trimEnd().lastOrNull()
        val said = text.substring(from, cut)
        val lead = said.length - said.trimStart().length
        if (said.any { it.isLetterOrDigit() }) {
            val pause = when (end) { '.', '!', '?', '…' -> 1400L; ':', ';' -> 1000L; '—', '–', '-' -> 850L; ',' -> 750L; else -> 600L }
            out += Piece(said.trim(), from + lead, pause)
        }
        from = cut
    }
    return out
}
