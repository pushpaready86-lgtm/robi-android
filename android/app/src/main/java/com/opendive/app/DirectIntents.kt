package com.opendive.app

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure intent parser + Android executor for instant phone actions that
 * do NOT need slow Accessibility screen reading:
 * - Volume up / down / mute / unmute
 * - Current time, date & battery level (spoken offline!)
 * - Direct YouTube search/play
 * - Direct Google Maps search/navigation
 * - Direct Alarm setting
 * - Safe phone dialer (pre-fills number)
 */
object DirectIntents {

    sealed class Parsed {
        data class Volume(val kind: Kind) : Parsed() {
            enum class Kind { UP, DOWN, MUTE, UNMUTE }
        }
        object Time : Parsed()
        object DateInfo : Parsed()
        object Battery : Parsed()
        data class YouTube(val query: String) : Parsed()
        data class Maps(val place: String) : Parsed()
        data class Alarm(val hour24: Int, val minute: Int) : Parsed()
        data class Dial(val number: String) : Parsed()
    }

    private val ytRe = Regex(
        "^(?:youtube\\s+(?:lo|search|play)|play\\s+on\\s+youtube|యూట్యూబ్\\s+లో)\\s+(.+?)(?:\\s+(?:play\\s+chey|search\\s+chey|pettu|ప్లే\\s+చెయ్|వెతుకు))?$",
        RegexOption.IGNORE_CASE
    )
    private val ytSuffixRe = Regex(
        "^play\\s+(.+?)\\s+(?:on|in)\\s+youtube$",
        RegexOption.IGNORE_CASE
    )
    private val mapsRe = Regex(
        "^(?:maps\\s+(?:lo|search)|navigate\\s+to|directions\\s+to|మ్యాప్స్\\s+లో)\\s+(.+?)(?:\\s+(?:vethuku|search\\s+chey|వెతుకు))?$",
        RegexOption.IGNORE_CASE
    )
    private val alarmRe = Regex(
        "(?:alarm|అలారం).*?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?|(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\s*(?:ki|కి)?\\s*(?:alarm|అలారం)",
        RegexOption.IGNORE_CASE
    )
    private val callNumRe = Regex(
        "(?:call|dial|కాల్)\\s+(\\+?\\d[\\d\\s-]{5,})|(\\+?\\d[\\d\\s-]{5,})\\s*(?:ki|కి)?\\s*(?:call|కాల్)",
        RegexOption.IGNORE_CASE
    )

    /** Pure JVM-testable command parser. Returns null if not a direct intent. */
    fun parse(rawInput: String): Parsed? {
        val g = rawInput.trim().replace(Regex("\\s+"), " ")
        if (g.isEmpty()) return null
        val lower = g.lowercase()

        // Volume controls
        if (lower in setOf("volume up", "increase volume", "sound up", "volume penchu", "sound penchu", "వాల్యూమ్ పెంచు", "సౌండ్ పెంచు") ||
            lower.contains("volume pench") || lower.contains("వాల్యూమ్ పెంచ")
        ) return Parsed.Volume(Parsed.Volume.Kind.UP)

        if (lower in setOf("volume down", "decrease volume", "sound down", "volume tagginchu", "sound tagginchu", "వాల్యూమ్ తగ్గించు", "సౌండ్ తగ్గించు") ||
            lower.contains("volume tagg") || lower.contains("వాల్యూమ్ తగ్గ")
        ) return Parsed.Volume(Parsed.Volume.Kind.DOWN)

        if (lower in setOf("unmute", "sound on", "unmute chey", "అన్మ్యూట్", "సౌండ్ ఆన్")) {
            return Parsed.Volume(Parsed.Volume.Kind.UNMUTE)
        }
        if (lower in setOf("mute", "mute chey", "silent", "silent chey", "మ్యూట్", "మ్యూట్ చెయ్", "సైలెంట్")) {
            return Parsed.Volume(Parsed.Volume.Kind.MUTE)
        }

        // Offline Time / Date / Battery
        if (lower in setOf("time", "what time is it", "current time", "time enti", "time entha", "టైమ్ ఎంత", "సమయం ఎంత")) {
            return Parsed.Time
        }
        if (lower in setOf("date", "today date", "what is the date", "ee roju date", "ee roju date enti", "ఈరోజు తేదీ")) {
            return Parsed.DateInfo
        }
        if (lower.contains("battery") && (lower.contains("level") || lower.contains("percent") || lower.contains("entha") || lower == "battery") ||
            lower.contains("బ్యాటరీ ఎంత")
        ) return Parsed.Battery

        // YouTube direct search/play
        ytSuffixRe.matchEntire(g)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotBlank()) return Parsed.YouTube(q)
        }
        ytRe.matchEntire(g)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotBlank()) return Parsed.YouTube(q)
        }

        // Google Maps direct search/navigation
        mapsRe.matchEntire(g)?.let { m ->
            val place = m.groupValues[1].trim()
            if (place.isNotBlank()) return Parsed.Maps(place)
        }

        // Alarm direct intent
        alarmRe.find(g)?.let { m ->
            val hStr = m.groupValues[1].ifBlank { m.groupValues[4] }
            val minStr = m.groupValues[2].ifBlank { m.groupValues[5] }
            val ampm = m.groupValues[3].ifBlank { m.groupValues[6] }.lowercase()
            var hour = hStr.toIntOrNull() ?: return@let
            val minute = minStr.toIntOrNull() ?: 0
            if (ampm == "pm" && hour in 1..11) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
            if (hour in 0..23 && minute in 0..59) {
                return Parsed.Alarm(hour, minute)
            }
        }

        // Safe dialer (numeric phone number)
        callNumRe.find(g)?.let { m ->
            val num = m.groupValues[1].ifBlank { m.groupValues[2] }.replace(Regex("[\\s-]"), "")
            if (num.length >= 6) return Parsed.Dial(num)
        }

        return null
    }

    /** Executes the direct intent and returns a short spoken reply, or null if not matched. */
    fun tryExecute(context: Context, rawInput: String): String? {
        val parsed = parse(rawInput) ?: return null
        return try {
            when (parsed) {
                is Parsed.Volume -> {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    when (parsed.kind) {
                        Parsed.Volume.Kind.UP -> {
                            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                            "Volume increased."
                        }
                        Parsed.Volume.Kind.DOWN -> {
                            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                            "Volume decreased."
                        }
                        Parsed.Volume.Kind.MUTE -> {
                            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                            "Muted."
                        }
                        Parsed.Volume.Kind.UNMUTE -> {
                            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                            "Unmuted."
                        }
                    }
                }
                Parsed.Time -> {
                    val t = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                    "Time is $t"
                }
                Parsed.DateInfo -> {
                    val d = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date())
                    "Today is $d"
                }
                Parsed.Battery -> {
                    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    val charging = bm.isCharging
                    if (charging) "Battery is $pct percent and charging." else "Battery is $pct percent."
                }
                is Parsed.YouTube -> {
                    val uri = Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(parsed.query))
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Opening YouTube for ${parsed.query}"
                }
                is Parsed.Maps -> {
                    val uri = Uri.parse("geo:0,0?q=" + Uri.encode(parsed.place))
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Opening Maps for ${parsed.place}"
                }
                is Parsed.Alarm -> {
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, parsed.hour24)
                        putExtra(AlarmClock.EXTRA_MINUTES, parsed.minute)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    val hh = parsed.hour24.toString().padStart(2, '0')
                    val mm = parsed.minute.toString().padStart(2, '0')
                    "Setting alarm for $hh:$mm"
                }
                is Parsed.Dial -> {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${parsed.number}")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Opening dialer for ${parsed.number}"
                }
            }
        } catch (e: Exception) {
            "Could not complete that action: ${e.message}"
        }
    }
}
