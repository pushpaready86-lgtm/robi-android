package app.phonedive

import java.util.Locale
import kotlin.math.abs

/**
 * Normalizes and matches custom wake words across English and Arabic speech transcripts.
 * When empty or equal to [DEFAULT_WAKE_WORD], [WakeWord] uses the bundled offline ONNX model.
 */
object WakeWordMatcher {
    const val DEFAULT_WAKE_WORD = "Hey Jarvis"

    fun normalize(text: String): String {
        val sb = StringBuilder(text.length)
        var lastWasSpace = true
        for (raw in text.lowercase(Locale.ROOT)) {
            // Strip Arabic tashkeel/diacritics and tatweel.
            if (raw in '\u064B'..'\u065F' || raw == '\u0670' || raw == '\u0640') continue
            val ch = when (raw) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ة' -> 'ه'
                'ى', 'ئ' -> 'ي'
                'ؤ' -> 'و'
                else -> raw
            }
            if (ch.isLetterOrDigit()) {
                sb.append(ch)
                lastWasSpace = false
            } else if (!lastWasSpace) {
                sb.append(' ')
                lastWasSpace = true
            }
        }
        return sb.toString().trim()
    }

    fun isCustom(phrase: String?): Boolean {
        val norm = normalize(phrase.orEmpty())
        return norm.isNotEmpty() && norm != normalize(DEFAULT_WAKE_WORD)
    }

    fun effectivePhrase(custom: String?): String =
        custom?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_WAKE_WORD

    fun matches(heard: String, wakePhrase: String): Boolean {
        val h = normalize(heard)
        val w = normalize(wakePhrase)
        if (h.isEmpty() || w.isEmpty()) return false

        // 0. If Telugu script is present, also test transliterated Latin form.
        val hLatin = if (Telugu.has(heard)) normalize(Telugu.toLatin(heard)) else h
        val wLatin = if (Telugu.has(wakePhrase)) normalize(Telugu.toLatin(wakePhrase)) else w

        val candidates = if (wLatin.contains("rockey") || wLatin.contains("rocky") || wLatin.contains("raaki") || wLatin.contains("raki")) {
            listOf(
                w, "hey rockey", "hey rocky", "hey rockie", "hey rokey", "hey roki", "hey raaki",
                "hey raki", "hey racky", "hey rakhi", "hey rochi", "hey lucky",
                "rockey", "rocky", "rockie", "rokey", "roki", "raaki", "raakee", "raki", "racky", "rakhi",
                "రాకీ", "రాకి", "రాకె", "హే రాకీ", "హే రాకి", "హే రాకే",
            )
        } else {
            listOf(w, wLatin).distinct()
        }

        for (target in candidates) {
            val t = normalize(target)
            if (t.isEmpty()) continue
            if (" $h ".contains(" $t ") || " $hLatin ".contains(" $t ")) return true
            val tCompact = t.replace(" ", "")
            if (tCompact.length >= 5) {
                if (h.replace(" ", "").contains(tCompact) || hLatin.replace(" ", "").contains(tCompact)) return true
            }
            if (!t.contains(' ') && t.length >= 4) {
                for (token in (h.split(' ') + hLatin.split(' ')).distinct()) {
                    if (abs(token.length - t.length) <= 1 && editDistanceAtMostOne(token, t)) {
                        return true
                    }
                }
            }
        }
        // Final phonetic consonant skeleton fallback for slight ASR vowel drift
        val wSkel = Telugu.skeleton(wLatin)
        if (wSkel.length >= 3) {
            for (token in hLatin.split(' ')) {
                if (token.length >= 3 && Telugu.skeleton(token) == wSkel) return true
            }
        }
        return false
    }

    private fun editDistanceAtMostOne(a: String, b: String): Boolean {
        if (a == b) return true
        val la = a.length
        val lb = b.length
        if (abs(la - lb) > 1) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < la && j < lb) {
            if (a[i] == b[j]) {
                i++; j++
            } else {
                if (++edits > 1) return false
                when {
                    la > lb -> i++
                    lb > la -> j++
                    else -> { i++; j++ }
                }
            }
        }
        if (i < la || j < lb) edits++
        return edits <= 1
    }
}
