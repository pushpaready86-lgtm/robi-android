package com.opendive.app

/**
 * Offline Telugu & Tanglish (Roman Telugu) command normalizer, wake-word
 * matcher ("Rockey" / "రాకీ"), and instant conversational replies for
 * Earth Alexa. Zero API calls, zero cost, zero latency.
 */
object TeluguCommands {

    private val wakeWordRegex = Regex(
        "(?:hey\\s+|hi\\s+|hello\\s+|ok\\s+|okay\\s+|a\\s+|the\\s+|హే\\s+|హాయ్\\s+|ఓకే\\s+)?\\b(?:rockey|rocky|rockie|rokey|roki|rokie|rock\\s+key|rock\\s+e|raaki|raki|rookie|rakey|raky|rock|రాకీ|రాకి|రాకె|రాఖీ)\\b[,\\s:.-]*",
        RegexOption.IGNORE_CASE
    )

    private val teluguWakeRegex = Regex(
        "(?:హే\\s+|హాయ్\\s+|ఓకే\\s+)?(?:రాకీ|రాకి|రాకె|రాఖీ)[,\\s:.-]*",
        RegexOption.IGNORE_CASE
    )

    /**
     * Checks whether spoken text contains the wake word "Rockey" anywhere
     * (English, Vosk variants, or Telugu script). Returns:
     * - stripped command after the wake word
     * - "" if only the wake word was spoken
     * - null if wake word was absent
     */
    fun matchWakeWord(spoken: String): String? {
        val trimmed = spoken.trim()
        val m = wakeWordRegex.find(trimmed) ?: teluguWakeRegex.find(trimmed) ?: return null
        return trimmed.substring(m.range.last + 1).trim()
    }

    /** Telugu script & Tanglish app-name dictionary → standard Android launcher names. */
    private val appAliases = linkedMapOf(
        "ప్లే స్టోర్" to "Play Store",
        "play store" to "Play Store",
        "క్లాక్" to "Clock",
        "గడియారం" to "Clock",
        "యూట్యూబ్" to "YouTube",
        "youtube" to "YouTube",
        "వాట్సాప్" to "WhatsApp",
        "వాట్సప్" to "WhatsApp",
        "whatsapp" to "WhatsApp",
        "సెట్టింగ్స్" to "Settings",
        "సెట్టింగ్" to "Settings",
        "settings" to "Settings",
        "కెమెరా" to "Camera",
        "camera" to "Camera",
        "గూగుల్" to "Google",
        "google" to "Google",
        "క్రోమ్" to "Chrome",
        "chrome" to "Chrome",
        "మ్యాప్స్" to "Maps",
        "మ్యాప్" to "Maps",
        "maps" to "Maps",
        "క్యాలెండర్" to "Calendar",
        "calendar" to "Calendar",
        "క్యాలిక్యులేటర్" to "Calculator",
        "calculator" to "Calculator",
        "ఫోన్" to "Phone",
        "phone" to "Phone",
        "మెసేజెస్" to "Messages",
        "మెసేజ్" to "Messages",
        "messages" to "Messages",
        "ఫోటోస్" to "Photos",
        "ఫోటోలు" to "Photos",
        "photos" to "Photos",
        "గ్యాలరీ" to "Gallery",
        "gallery" to "Gallery",
        "మ్యూజిక్" to "Music",
        "music" to "Music",
        "స్పాటిఫై" to "Spotify",
        "spotify" to "Spotify",
        "ఇన్స్టాగ్రామ్" to "Instagram",
        "ఇన్\u200Cస్టాగ్రామ్" to "Instagram",
        "instagram" to "Instagram",
        "టెలిగ్రామ్" to "Telegram",
        "telegram" to "Telegram",
        "జీమెయిల్" to "Gmail",
        "gmail" to "Gmail",
        "వైఫై" to "Wi-Fi",
        "wifi" to "Wi-Fi",
        "wi-fi" to "Wi-Fi",
        "బ్లూటూత్" to "Bluetooth",
        "bluetooth" to "Bluetooth",
        "టార్చ్" to "Flashlight",
        "ఫ్లాష్\u200Cలైట్" to "Flashlight",
        "లైట్" to "Flashlight",
        "torch" to "Flashlight",
        "flashlight" to "Flashlight"
    )

    private val openSuffixRe = Regex(
        "^(.+?)\\s+(?:open\\s+cheyy?i?|open\\s+chey|open\\s+cheyandi|teruvu|teeyu|teeyi|start\\s+chey|ఓపెన్\\s+చెయ్య?ి?|ఓపెన్\\s+చేయి|తెరువు|తీయి)$",
        RegexOption.IGNORE_CASE
    )
    private val searchSuffixRe = Regex(
        "^(.+?)\\s+(?:search\\s+cheyy?i?|search\\s+chey|vethuku|vetuku|kosam\\s+vethuku|సెర్చ్\\s+చెయ్య?ి?|వెతుకు|కోసం\\s+వెతుకు)$",
        RegexOption.IGNORE_CASE
    )
    private val tapSuffixRe = Regex(
        "^(.+?)\\s+(?:tap\\s+cheyy?i?|tap\\s+chey|click\\s+cheyy?i?|click\\s+chey|nokku|ట్యాప్\\s+చెయ్య?ి?|క్లిక్\\s+చెయ్య?ి?|నొక్కు)$",
        RegexOption.IGNORE_CASE
    )
    private val typeSuffixRe = Regex(
        "^(.+?)\\s+(?:type\\s+cheyy?i?|type\\s+chey|raayi|rayi|టైప్\\s+చెయ్య?ి?|రాయి)$",
        RegexOption.IGNORE_CASE
    )
    private val turnOnSuffixRe = Regex(
        "^(.+?)\\s+(?:on\\s+cheyy?i?|on\\s+chey|on\\s+cheyandi|veliginchu|ఆన్\\s+చెయ్య?ి?|ఆన్\\s+చేయి|వెలిగించు)$",
        RegexOption.IGNORE_CASE
    )
    private val turnOffSuffixRe = Regex(
        "^(.+?)\\s+(?:off\\s+cheyy?i?|off\\s+chey|off\\s+cheyandi|aapey|ఆఫ్\\s+చెయ్య?ి?|ఆఫ్\\s+చేయి|ఆపేయి)$",
        RegexOption.IGNORE_CASE
    )
    private val timerTeRe = Regex(
        "(\\d+)\\s*(?:nimishalu|nimishala|nimisham|min|mins|minute|minutes|నిమిషాలు|నిమిషాల|నిమిషం)\\s*(?:timer|టైమర్)?",
        RegexOption.IGNORE_CASE
    )

    private fun mapAlias(raw: String): String {
        val t = raw.trim()
        val low = t.lowercase()
        return appAliases[t] ?: appAliases[low] ?: t
    }

    private val leadingFillerRe = Regex(
        "^(?:please|can\\s+you|could\\s+you|will\\s+you|ok|okay|bro|mama|hey|దయచేసి|ప్లీజ్)\\s+",
        RegexOption.IGNORE_CASE
    )
    private val trailingFillerRe = Regex(
        "\\s+(?:please|now|ok|okay|right\\s+now|app|bro|mama|ప్లీజ్|ఇప్పుడే)$",
        RegexOption.IGNORE_CASE
    )

    /**
     * Cleans Android/Google STT transcripts so spoken commands match rules
     * just as reliably as typed commands: strips punctuation, collapses
     * whitespace, and removes polite filler prefixes/suffixes.
     */
    fun cleanSpeech(raw: String): String {
        var s = raw.trim()
            .replace(Regex("[.,!?;'\"“”‘’]+"), " ")
            .replace(Regex("(?<!\\d):|:(?!\\d)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        repeat(2) { s = leadingFillerRe.replace(s, "").trim() }
        repeat(2) { s = trailingFillerRe.replace(s, "").trim() }
        return s
    }

    /** Returns true for Telugu/Tanglish stop commands. */
    fun isStopCommand(goal: String): Boolean {
        val g = cleanSpeech(goal).lowercase()
        return g == "aapu" || g == "aagu" || g == "stop chey" || g == "aapey" ||
            g == "ఆపు" || g == "ఆగు" || g == "ఆపేయి" || g == "స్టాప్"
    }

    /** Instant offline conversational replies (no API key needed). */
    fun instantReply(goal: String): String? {
        val g = cleanSpeech(goal).lowercase()
        return when (g) {
            "hi", "hello", "hey", "namaskaram", "namaste", "నమస్కారం", "హలో", "హాయ్" ->
                "Yes Rockey! Nenu ready, cheppu em cheyali?"
            "who are you", "what is your name", "nuvvu evaru", "nee peru enti", "నువ్వు ఎవరు", "నీ పేరు ఏంటి" ->
                "Nenu Earth Alexa, Rockey personal AI phone agent!"
            "thank you", "thanks", "dhanyavadalu", "ధన్యవాదాలు", "థాంక్స్" ->
                "Welcome Rockey! Eppudaina cheppu."
            "how are you", "ela unnav", "ఎలా ఉన్నావు" ->
                "Nenu super ga unnanu Rockey! Cheppu em open cheyali?"
            else -> null
        }
    }

    /**
     * Translates Telugu script or Tanglish commands into canonical English
     * so RulePlanner handles them offline with zero latency.
     * Leaves ordinary English commands untouched.
     */
    fun normalize(raw: String): String {
        val g = cleanSpeech(raw)
        if (g.isEmpty()) return g
        val lower = g.lowercase()

        // --- Stop ---
        if (isStopCommand(lower)) return "stop"

        // --- Global navigation ---
        if (lower in setOf("venakki", "venakki vellu", "back vellu", "వెనక్కి", "వెనక్కి వెళ్ళు", "వెనక్కి వెళ్లు", "బ్యాక్")) {
            return "go back"
        }
        if (lower in setOf("home ki vellu", "home vellu", "హోమ్ కి వెళ్ళు", "హోమ్ కి వెళ్లు", "హోమ్")) {
            return "go home"
        }
        if (lower in setOf("kindaki scroll chey", "kindaki scroll", "kinda scroll", "kindaki", "కిందకి స్క్రోల్ చెయ్", "కిందకి స్క్రోల్", "కిందకి")) {
            return "scroll down"
        }
        if (lower in setOf("paiki scroll chey", "paiki scroll", "pai scroll", "paiki", "పైకి స్క్రోల్ చెయ్", "పైకి స్క్రోల్", "పైకి")) {
            return "scroll up"
        }

        // --- Photo / Selfie ---
        if (lower.contains("photo teey") || lower.contains("selfie teey") ||
            lower.contains("ఫోటో తీ") || lower.contains("సెల్ఫీ తీ")
        ) {
            return "take a selfie"
        }

        // --- Timer ---
        if (lower.contains("timer") || lower.contains("టైమర్") ||
            lower.contains("nimishal") || lower.contains("నిమిషా")
        ) {
            timerTeRe.find(g)?.let { m ->
                val mins = m.groupValues[1].toIntOrNull()
                if (mins != null && mins > 0) return "set a timer for $mins minutes"
            }
        }

        // --- Turn on / off ---
        turnOnSuffixRe.matchEntire(g)?.let { m ->
            return "turn on ${mapAlias(m.groupValues[1])}"
        }
        turnOffSuffixRe.matchEntire(g)?.let { m ->
            return "turn off ${mapAlias(m.groupValues[1])}"
        }

        // --- Search / Type / Tap / Open ---
        searchSuffixRe.matchEntire(g)?.let { m ->
            return "search for ${m.groupValues[1].trim()}"
        }
        typeSuffixRe.matchEntire(g)?.let { m ->
            return "type ${m.groupValues[1].trim()}"
        }
        tapSuffixRe.matchEntire(g)?.let { m ->
            return "tap ${mapAlias(m.groupValues[1])}"
        }
        openSuffixRe.matchEntire(g)?.let { m ->
            return "open ${mapAlias(m.groupValues[1])}"
        }

        return g
    }
}
