package com.hoangnm27.englishdaily.ai

/**
 * A few deterministic corrections for mistakes that are common at A2 level and that a rule can fix without a model.
 * Pure Kotlin, same on every platform. Precision comes first: every rule fires only on a narrow shape, and returns null
 * (not the sentence) when it does not fire. Each rule is pinned by a test that runs it over every English sentence the
 * app ships (course content, phrase bank, role-plays) and requires that it changes none of them.
 *
 * - [weekdayPreposition]: in / at + a weekday -> on ("in Friday" -> "on Friday").
 * - [clockPreposition]: in / on + a clock time -> at ("on 6 o'clock" -> "at 6 o'clock").
 * - [frontedAdverb]: "Always" or "Never" + pronoun at the start -> the adverb moves behind the subject ("Never I eat" -> "I never eat").
 *   "Sometimes", "Usually" and "Often" at the start are correct English, so they are left alone.
 * - [adverbPosition]: a pronoun + verb + always / usually / often / never + more words ("I go always to work" -> "I always go
 *   to work"), and a pronoun + always / never + am / is / are + more words
 *   ("He always is late" -> "He is always late"). "She often is late, but today ..." is correct English, so often and usually stay.
 *   The second shape also accepts a short noun subject ("Our bus never is late").
 * - [pastTime]: a present verb right after the subject in a one-clause statement that ends or starts with a finished past time
 *   ("She buys a coat yesterday" -> "She bought a coat yesterday"). Closed verb list; "this morning" and "today" never count.
 * - [sportArticle]: play + "the" + a sport ("play the tennis" -> "play tennis").
 * - [datePreposition]: in / at + a day of a month -> on ("in the third of May"), on / at + a year -> in ("at 1990"), on / at +
 *   the summer / winter / autumn -> in ("on the winter").
 * - [neverPosition]: be + adjective + never ("is free never on Monday" -> "is never free on Monday") and have + participle + never
 *   ("have tried never sushi" -> "have never tried sushi").
 * - [adverbPhrasePosition]: like / love / enjoy + "very much" + a short object, and speak + "very well" + a language: the phrase
 *   moves behind the object ("I love very much my job" -> "I love my job very much").
 * - [mealArticle]: have / eat + "the" + breakfast / lunch / dinner as an activity ("have the lunch at noon" -> "have lunch at noon").
 *
 * Whitespace in a corrected sentence is single spaces; punctuation, case and every other word are kept.
 */
object GrammarRules {
    /** The first rule that fires, then the others on its result; null when no rule changes the sentence. */
    fun fix(sentence: String): String? {
        var cur = sentence
        for (rule in RULES) cur = rule(cur) ?: cur
        return cur.takeIf { it != sentence && it.isNotBlank() }
    }

    fun weekdayPreposition(sentence: String): String? = transform(sentence, ::weekday)

    fun clockPreposition(sentence: String): String? = transform(sentence, ::clock)

    fun frontedAdverb(sentence: String): String? = transform(sentence, ::fronted)

    fun adverbPosition(sentence: String): String? = transform(sentence, ::adverbAfterVerb)

    fun mealArticle(sentence: String): String? = transform(sentence, ::meal)

    fun pastTime(sentence: String): String? = transform(sentence, ::presentWithPastTime)

    fun sportArticle(sentence: String): String? = transform(sentence, ::sport)

    fun datePreposition(sentence: String): String? = transform(sentence, ::date)

    fun neverPosition(sentence: String): String? = transform(sentence, ::never)

    fun adverbPhrasePosition(sentence: String): String? = transform(sentence, ::adverbPhrase)

    private val RULES: List<(String) -> String?> = listOf(
        ::weekdayPreposition, ::clockPreposition, ::datePreposition, ::frontedAdverb, ::adverbPosition, ::neverPosition,
        ::adverbPhrasePosition, ::pastTime, ::sportArticle, ::mealArticle,
    )

    // ---- tokens ----

    /** A whitespace-separated word split into the punctuation before it, the word and the punctuation after it. */
    private class Tok(var pre: String, var core: String, var post: String) {
        val lower: String get() = core.lowercase()
        fun text(): String = pre + core + post
    }

    private fun tokenize(s: String): List<Tok> = s.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.map { w ->
        val start = w.indexOfFirst { it.isLetterOrDigit() }
        if (start < 0) {
            Tok(w, "", "")
        } else {
            val end = w.indexOfLast { it.isLetterOrDigit() }
            Tok(w.substring(0, start), w.substring(start, end + 1), w.substring(end + 1))
        }
    }

    private fun join(t: List<Tok>): String = t.joinToString(" ") { it.text() }

    /** Runs [rule] on the tokens; the new text, or null when the rule did not fire. */
    private fun transform(sentence: String, rule: (MutableList<Tok>) -> Boolean): String? {
        if (sentence.isBlank()) return null
        val toks = tokenize(sentence).toMutableList()
        if (!rule(toks)) return null
        return join(toks).takeIf { it.isNotBlank() }
    }

    private fun capitalize(w: String): String = w.replaceFirstChar { it.uppercaseChar() }

    // ---- word lists ----

    private val weekdays = setOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
    private val weekdaysPlural = weekdays.map { it + "s" }.toSet()
    private val subjects = setOf("i", "you", "we", "they", "he", "she", "it")
    private val beForms = setOf("am", "is", "are", "was", "were")
    private val presentBe = setOf("am", "is", "are")
    private val modals = setOf("can", "could", "will", "would", "should", "must", "may", "might")
    private val doForms = setOf("do", "does", "did")
    private val haveForms = setOf("have", "has", "had")

    /** Words that can follow a subject pronoun without being its main verb. */
    private val notVerbs = setOf(
        "and", "or", "but", "so", "because", "if", "when", "while", "that", "then", "than", "as", "to", "of", "in", "on", "at", "for",
        "with", "from", "by", "about", "all", "both", "also", "just", "still", "really", "only", "even", "already", "too", "not",
        "always", "usually", "often", "sometimes", "never", "ever", "also", "the", "a", "an", "my", "your", "his", "her", "our", "their",
        "who", "which", "what", "where", "how", "why", "there", "here", "now", "today", "very", "much", "more", "most", "no",
        "almost", "nearly", "quite", "rather", "seldom", "hardly", "barely", "scarcely",
    ) + beForms + modals + doForms + haveForms

    private val strongAdverbs = setOf("always", "usually", "often", "never")
    private val frontable = setOf("always", "never")
    private val clauseStarters = setOf("and", "but", "because", "when", "if", "so", "that", "then", "while", "as", "or", "although", "where", "after", "before")
    private val clockWords = setOf("am", "pm", "a.m", "p.m", "o'clock", "o\u2019clock", "oclock")
    private val oClock = setOf("o'clock", "o\u2019clock", "oclock")
    private val hourWords = setOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")
    private val months = setOf(
        "january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december",
    )
    private val ordinalDigits = Regex("^\\d{1,2}(st|nd|rd|th)$", RegexOption.IGNORE_CASE)
    private val ordinalWords = setOf(
        "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth", "eleventh", "twelfth", "thirteenth",
        "fourteenth", "fifteenth", "sixteenth", "seventeenth", "eighteenth", "nineteenth", "twentieth", "thirtieth",
    )
    private val year = Regex("^(19[5-9]\\d|20[0-3]\\d)$")
    private val seasons = setOf("summer", "winter", "autumn")
    private val likeVerbs = setOf("like", "likes", "liked", "love", "loves", "loved", "enjoy", "enjoys", "enjoyed")
    private val speakVerbs = setOf("speak", "speaks", "spoke")
    private val languages = setOf("english", "vietnamese", "japanese", "chinese", "french", "korean", "german", "spanish", "russian", "thai")
    private val participles = setOf(
        "been", "seen", "eaten", "gone", "done", "met", "had", "made", "taken", "written", "read", "drunk", "driven", "flown", "heard", "felt",
        "bought", "sold", "found", "lost", "slept", "spoken", "swum", "worn", "won",
    )

    /** Words that cannot start the object of "like very much ...". */
    private val notObjectStart = setOf(
        "to", "when", "that", "if", "how", "in", "on", "at", "for", "and", "but", "because", "so", "with", "about", "than", "as", "or",
        "indeed", "too", "today", "now", "every", "last", "since", "while", "though", "although", "by", "from",
    )

    private val clockAttached = Regex("^\\d{1,2}(:\\d{2})?(am|pm)$", RegexOption.IGNORE_CASE)
    private val clockBare = Regex("^(\\d|1\\d|2[0-3]):[0-5]\\d$")
    private val durationWords = setOf("minute", "minutes", "min", "mins", "hour", "hours", "second", "seconds", "sec", "secs")
    private val possessives = setOf("my", "your", "his", "her", "our", "their")
    private val pastUnits = setOf("night", "week", "month", "year", "weekend", "summer", "winter", "spring", "autumn") + weekdays
    private val agoUnits = setOf("day", "days", "week", "weeks", "month", "months", "year", "years", "hour", "hours", "minute", "minutes")

    /** Before a past time these words tie it to a noun ("the phone from last year"), not to the main verb. */
    private val tiesToNoun = setOf("from", "since", "until", "till", "of", "than", "like", "as", "the", "about", "before", "after", "for", "and", "or")

    /**
     * Base form to past form of common action verbs. Left out on purpose: verbs with the same past form (put, cut, read), and
     * verbs that often take a clause or are true now about the past (know, think, say, like, remember, need, want, have).
     */
    private val pastOf: Map<String, String> = (
        "go went,take took,buy bought,eat ate,drink drank,meet met,come came,see saw,make made,give gave,get got,write wrote," +
            "drive drove,fly flew,run ran,swim swam,speak spoke,sleep slept,wake woke,leave left,lose lost,find found,sell sold," +
            "send sent,spend spent,pay paid,teach taught,catch caught,bring brought,break broke,begin began,wear wore,sing sang," +
            "win won,build built,ride rode,choose chose," +
            "cook cooked,work worked,play played,watch watched,visit visited,walk walked,talk talked,call called,clean cleaned," +
            "wash washed,start started,finish finished,open opened,close closed,arrive arrived,travel travelled,stay stayed," +
            "study studied,move moved,help helped,learn learned,order ordered,book booked,cancel cancelled,fix fixed,test tested," +
            "check checked,join joined,rent rented,park parked,paint painted,plant planted,dance danced,shop shopped,stop stopped," +
            "carry carried,try tried,miss missed,wait waited,listen listened"
        ).split(",").associate { it.substringBefore(' ') to it.substringAfter(' ') }

    private fun thirdPerson(base: String): String = when {
        base.endsWith("y") && base[base.length - 2] !in "aeiou" -> base.dropLast(1) + "ies"
        base == "go" || base.endsWith("s") || base.endsWith("sh") || base.endsWith("ch") || base.endsWith("x") -> base + "es"
        else -> base + "s"
    }

    private val pastOfPresent: Map<String, String> = pastOf + pastOf.map { (b, p) -> thirdPerson(b) to p }
    private val pastForms: Set<String> = pastOf.values.toSet() + setOf("was", "were", "had", "did", "said", "told", "felt", "heard", "held", "kept", "made", "won")
    private val sports = setOf("football", "tennis", "badminton", "basketball", "volleyball", "golf", "soccer", "chess", "baseball")
    private val playVerbs = setOf("play", "plays", "played", "playing")
    private val mealWords = setOf("breakfast", "lunch", "dinner")
    private val mealVerbs = setOf("have", "has", "had", "having", "eat", "eats", "ate", "eating")

    /** After "the lunch" these words keep the phrase an activity ("have the lunch at noon"); a noun or a clause after it means a particular meal or menu. */
    private val afterMeal = setOf(
        "at", "in", "on", "with", "after", "before", "together", "today", "tomorrow", "yesterday", "every", "now", "early", "late",
        "then", "and", "but", "or", "so", "because", "when", "around", "outside", "here", "there",
    )

    private fun clauseStart(t: List<Tok>, i: Int): Boolean =
        i == 0 || t[i - 1].post.any { it == ',' || it == ';' || it == ':' } || t[i - 1].lower in clauseStarters

    // ---- rules ----

    /** in / at + weekday -> on. "at Monday's meeting" and "in Sunday School" (a capitalised word follows) are left alone. */
    private fun weekday(t: MutableList<Tok>): Boolean {
        var changed = false
        for (i in 0 until t.size - 1) {
            val p = t[i]
            if (p.lower != "in" && p.lower != "at") continue
            val d = t[i + 1]
            if (d.lower !in weekdays && d.lower !in weekdaysPlural) continue
            if (d.post.isNotEmpty() && d.post.startsWith("'")) continue
            val next = t.getOrNull(i + 2)
            if (next != null && d.post.isEmpty() && next.core.firstOrNull()?.isUpperCase() == true) continue
            p.core = if (p.core.first().isUpperCase()) "On" else "on"
            changed = true
        }
        return changed
    }

    /** in / on + clock time (9 am, 6 o'clock, 9am, 9:30) -> at. A bare 9:30 followed by a unit ("in 2:30 minutes") is a duration. */
    private fun clock(t: MutableList<Tok>): Boolean {
        var changed = false
        for (i in 0 until t.size - 1) {
            val p = t[i]
            if (p.lower != "in" && p.lower != "on") continue
            val n = t[i + 1]
            val after = t.getOrNull(i + 2)
            val hit = when {
                n.core.length in 1..2 && n.core.all { it.isDigit() } && n.core.toInt() in 0..24 && n.post.isEmpty() ->
                    after != null && after.lower in clockWords
                n.lower in hourWords && n.post.isEmpty() -> after != null && after.lower in oClock
                clockAttached.matches(n.core) -> true
                clockBare.matches(n.core) -> after == null || n.post.isNotEmpty() || after.lower !in durationWords
                else -> false
            }
            if (!hit) continue
            p.core = if (p.core.first().isUpperCase()) "At" else "at"
            changed = true
        }
        return changed
    }

    /** "Always I go ..." -> "I always go ..."; "Never he is late" -> "He is never late". No comma after the adverb. */
    private fun fronted(t: MutableList<Tok>): Boolean {
        if (t.size < 4) return false
        val adv = t[0]
        val subj = t[1]
        val verb = t[2]
        if (adv.lower !in frontable || adv.pre.isNotEmpty() || adv.post.isNotEmpty()) return false
        if (subj.lower !in subjects || subj.pre.isNotEmpty() || subj.post.isNotEmpty()) return false
        if (verb.pre.isNotEmpty() || verb.core.isEmpty()) return false
        val v = verb.lower
        if (v.endsWith("n't") || v.endsWith("n\u2019t") || v in notVerbs && v !in beForms && v !in modals && v !in doForms) return false
        val advText = adv.lower
        val subjText = if (subj.lower == "i") "I" else capitalize(subj.core)
        val rest = t.drop(3)
        val moved = when {
            v in beForms || v in modals -> listOf(subjText, verb.core, advText)
            else -> listOf(subjText, advText, verb.core)
        }
        // The old verb token keeps the punctuation that followed it.
        val out = moved.mapIndexed { k, w -> Tok("", w, if (k == moved.size - 1) verb.post else "") }
        t.clear()
        t += out
        t += rest
        return true
    }

    /**
     * Subject pronoun + verb + always / usually / often / never + more words -> adverb before the verb, and subject pronoun +
     * always / never + am / is / are + more words -> adverb after "be". The adverb must not end the sentence
     * ("He always is." answers "Is he late?").
     */
    private fun adverbAfterVerb(t: MutableList<Tok>): Boolean {
        // Our bus never is late -> Our bus is never late
        if (t.size > 4 && t[0].lower in possessives && t[1].lower !in strongAdverbs && t[1].lower !in notVerbs &&
            t[2].lower in frontable && t[3].lower in presentBe && (0..3).all { t[it].post.isEmpty() && t[it].pre.isEmpty() }
        ) {
            val adv = t[2]
            t[2] = t[3]
            t[3] = adv
            return true
        }
        for (i in 0 until t.size) {
            val s = t[i]
            if (s.lower !in subjects || s.post.isNotEmpty() || !clauseStart(t, i)) continue
            // He always is late -> He is always late
            val a1 = t.getOrNull(i + 1)
            val b1 = t.getOrNull(i + 2)
            if (a1 != null && b1 != null && a1.lower in frontable && a1.pre.isEmpty() && a1.post.isEmpty() &&
                b1.lower in presentBe && b1.pre.isEmpty() && t.size > i + 3
            ) {
                t[i + 1] = b1
                t[i + 2] = a1
                a1.core = a1.core.lowercase()
                return true
            }
            // I go always to work -> I always go to work
            val v = t.getOrNull(i + 1)
            val a2 = t.getOrNull(i + 2)
            if (v != null && a2 != null && v.core.isNotEmpty() && v.pre.isEmpty() && v.post.isEmpty() && v.core.all { it.isLetter() } &&
                v.lower !in notVerbs && !v.lower.endsWith("ly") && a2.lower in strongAdverbs && a2.pre.isEmpty() && a2.post.isEmpty() && t.size > i + 3
            ) {
                t[i + 1] = a2
                t[i + 2] = v
                a2.core = a2.core.lowercase()
                return true
            }
        }
        return false
    }

    /** The index range of a finished past time in [t] ("yesterday", "last Friday", "two weeks ago"), or null. */
    private fun pastTimeAt(t: List<Tok>, i: Int): IntRange? {
        val w = t[i].lower
        return when {
            w == "yesterday" -> if (t.getOrNull(i + 1)?.lower in setOf("morning", "afternoon", "evening")) i..i + 1 else i..i
            w == "last" && t.getOrNull(i + 1)?.lower in pastUnits -> i..i + 1
            t.getOrNull(i + 2)?.lower == "ago" && t[i + 1].lower in agoUnits -> i..i + 2
            else -> null
        }
    }

    /**
     * One clause only: [My + noun | pronoun] + present verb + ... + past time at the end, or the past time first. Any sign of a
     * second clause (another subject pronoun, a clause word, a comma inside, another past form, an -ed word) stops the rule,
     * because there the present verb can be right ("I use the phone I bought last year").
     */
    private fun presentWithPastTime(t: MutableList<Tok>): Boolean {
        if (t.last().post.contains('?')) return false
        val lead = pastTimeAt(t, 0)
        val start = if (lead != null) lead.last + 1 else 0
        val verbAt = when (t.getOrNull(start)?.lower) {
            in subjects -> start + 1
            in possessives -> start + 2
            else -> return false
        }
        val verb = t.getOrNull(verbAt) ?: return false
        val past = pastOfPresent[verb.lower] ?: return false
        if ((start until verbAt).any { t[it].post.isNotEmpty() || t[it].pre.isNotEmpty() } || verb.pre.isNotEmpty()) return false
        var restEnd = t.size
        if (lead == null) {
            val tail = (verbAt + 1 until t.size).firstOrNull { i -> pastTimeAt(t, i)?.last == t.size - 1 } ?: return false
            if (t[tail - 1].lower in tiesToNoun || t[tail].pre.isNotEmpty()) return false
            restEnd = tail
        }
        if (t.last().core.contains('\'') || t.last().core.contains('\u2019')) return false
        for (i in verbAt until restEnd) {
            val k = t[i]
            if (i < t.size - 1 && k.post.isNotEmpty()) return false
            if (i == verbAt) continue
            val w = k.lower
            if (w == "you" || w == "it") { if (i < restEnd - 1 && t[i + 1].lower in pastOfPresent) return false; continue }
            if (w in subjects || w in clauseStarters && w !in setOf("and", "as", "after", "before") || w in pastForms ||
                w in beForms || w in modals || w in doForms || w in haveForms || w in setOf("who", "which", "what", "how", "why") ||
                w.endsWith("ed") && w.length > 4
            ) {
                return false
            }
        }
        verb.core = if (verb.core.first().isUpperCase()) capitalize(past) else past
        return true
    }

    /** play + the + sport, when nothing but a time or place word follows ("play the football game" is left alone). */
    private fun sport(t: MutableList<Tok>): Boolean {
        for (i in 0 until t.size - 2) {
            val the = t[i + 1]
            val s = t[i + 2]
            if (t[i].lower !in playVerbs || t[i].post.isNotEmpty() || the.lower != "the" || the.pre.isNotEmpty() || the.post.isNotEmpty()) continue
            if (s.lower !in sports) continue
            val next = t.getOrNull(i + 3)
            if (next != null && s.post.isEmpty() && next.lower !in afterMeal) continue
            t.removeAt(i + 1)
            return true
        }
        return false
    }

    /** True when nothing or only a new phrase follows position [i], so the time expression ends there. */
    private fun phraseEnds(t: List<Tok>, i: Int): Boolean =
        i == t.size - 1 || t[i].post.isNotEmpty() || t[i + 1].lower in afterMeal

    private fun date(t: MutableList<Tok>): Boolean {
        var changed = false
        for (i in 0 until t.size - 1) {
            val p = t[i]
            if (p.post.isNotEmpty() || p.lower !in setOf("in", "on", "at")) continue
            val next = t[i + 1]
            val k = if (next.lower == "the") i + 2 else i + 1
            val word = t.getOrNull(k) ?: continue
            val to = when {
                p.lower != "on" && (ordinalDigits.matches(word.core) || word.lower in ordinalWords) &&
                    t.getOrNull(k + 1)?.lower == "of" && t.getOrNull(k + 2)?.lower in months -> "on"
                p.lower != "in" && k == i + 1 && year.matches(word.core) && phraseEnds(t, k) -> "in"
                p.lower != "in" && k == i + 2 && word.lower in seasons && phraseEnds(t, k) -> "in"
                else -> continue
            }
            p.core = if (p.core.first().isUpperCase()) capitalize(to) else to
            changed = true
        }
        return changed
    }

    private fun never(t: MutableList<Tok>): Boolean {
        for (i in 1 until t.size - 3) {
            val aux = t[i]
            val w = t[i + 1]
            val n = t[i + 2]
            if (n.lower != "never" || listOf(aux, w, n).any { it.post.isNotEmpty() || it.pre.isNotEmpty() }) continue
            val be = aux.lower in beForms && w.core.all { it.isLetter() } && w.lower !in notVerbs && t[i + 3].lower in setOf("for", "at", "in", "on", "with", "to")
            val have = aux.lower in setOf("have", "has") && (w.lower in participles || w.lower.endsWith("ed"))
            if (!be && !have) continue
            t[i + 1] = n
            t[i + 2] = w
            return true
        }
        return false
    }

    private fun adverbPhrase(t: MutableList<Tok>): Boolean {
        for (i in 0 until t.size - 3) {
            if (t[i + 1].lower != "very" || (0..2).any { t[i + it].post.isNotEmpty() } || (1..2).any { t[i + it].pre.isNotEmpty() }) continue
            val from = i + 3
            val end = when {
                // The object runs to the end of the sentence: one to four words with no phrase or clause word in them.
                t[i].lower in likeVerbs && t[i + 2].lower == "much" ->
                    if (t.size - from in 1..4 && (from until t.size).none { t[it].lower in notObjectStart } && (from until t.size - 1).all { t[it].post.isEmpty() }) t.size - 1 else continue
                t[i].lower in speakVerbs && t[i + 2].lower == "well" && t[from].lower in languages -> from
                else -> continue
            }
            val post = t[end].post
            t[end].post = ""
            t[i + 2].post = post
            val moved = listOf(t[i + 1], t[i + 2])
            t.removeAt(i + 1)
            t.removeAt(i + 1)
            t.addAll(end - 1, moved)
            return true
        }
        return false
    }

    /** have / eat + the + breakfast / lunch / dinner, when the meal is the activity (what follows is nothing, punctuation or a time or place word). */
    private fun meal(t: MutableList<Tok>): Boolean {
        for (i in 0 until t.size - 2) {
            val verb = t[i]
            val the = t[i + 1]
            val m = t[i + 2]
            if (verb.lower !in mealVerbs || verb.post.isNotEmpty()) continue
            if (the.lower != "the" || the.pre.isNotEmpty() || the.post.isNotEmpty()) continue
            if (m.lower !in mealWords) continue
            val next = t.getOrNull(i + 3)
            if (next != null && m.post.isEmpty() && next.lower !in afterMeal) continue
            t.removeAt(i + 1)
            return true
        }
        return false
    }
}
