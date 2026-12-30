package com.opendive.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.telephony.SmsManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure intent parser + Android executor for instant phone actions that
 * do NOT need slow Accessibility screen reading:
 * - Hardware Flashlight / Torch ON & OFF (instant 50ms!)
 * - Volume up / down / mute / unmute
 * - Phone Status Briefing (time + date + battery)
 * - Current time, date & battery level (spoken offline!)
 * - Direct YouTube search/play
 * - Direct Google Maps search/navigation
 * - Direct Alarm setting
 * - Direct numeric dialer AND contact-name calling (READ_CONTACTS)
 * - Direct WhatsApp message launcher (number or contact name)
 */
object DirectIntents {

    sealed class Parsed {
        data class Volume(val kind: Kind) : Parsed() {
            enum class Kind { UP, DOWN, MUTE, UNMUTE }
        }
        data class Torch(val on: Boolean) : Parsed()
        object Briefing : Parsed()
        object Time : Parsed()
        object DateInfo : Parsed()
        object Battery : Parsed()
        data class YouTube(val query: String) : Parsed()
        data class Maps(val place: String) : Parsed()
        data class Alarm(val hour24: Int, val minute: Int) : Parsed()
        data class Dial(val number: String) : Parsed()
        data class CallContact(val name: String) : Parsed()
        data class WhatsApp(val target: String, val message: String) : Parsed()
        data class Sms(val target: String, val message: String) : Parsed()
        data class Research(val query: String) : Parsed()
    }

    /** True when text contains Telugu script characters (U+0C00..U+0C7F). */
    fun isTeluguText(text: String): Boolean = text.any { it in '\u0C00'..'\u0C7F' }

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
    private val callNamePrefixRe = Regex(
        "^(?:call|dial|phone)\\s+([\\p{L}\\p{M}][\\p{L}\\p{M}\\s.]{1,30})$",
        RegexOption.IGNORE_CASE
    )
    private val callNameTeluguRe = Regex(
        "^([\\p{L}\\p{M}][\\p{L}\\p{M}\\s.]{1,30}?)\\s+(?:ki|కి)\\s+(?:call|phone|కాల్)(?:\\s+(?:chey|cheyyi|cheyandi|చెయ్|చేయి))?$",
        RegexOption.IGNORE_CASE
    )
    private val waTanglishRe = Regex(
        "^([\\p{L}\\p{M}\\d+][\\p{L}\\p{M}\\d+\\s-]{1,30}?)\\s+(?:ki|కి)\\s+(.+?)\\s+(?:ani\\s+|అని\\s+)?(?:whatsapp|వాట్సాప్)(?:\\s+(?:message|msg|మెసేజ్))?(?:\\s+(?:pampu|send|chey|పంపు))?$",
        RegexOption.IGNORE_CASE
    )
    private val waSendRe = Regex(
        "^send\\s+(.+?)\\s+to\\s+([\\p{L}\\p{M}\\d+][\\p{L}\\p{M}\\d+\\s-]{1,30}?)\\s+on\\s+whatsapp$",
        RegexOption.IGNORE_CASE
    )
    private val waShortRe = Regex(
        "^whatsapp\\s+([\\p{L}\\p{M}\\d+]+)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val smsTanglishRe = Regex(
        "^([\\p{L}\\p{M}\\d+][\\p{L}\\p{M}\\d+\\s-]{1,30}?)\\s+(?:ki|కి)\\s+(.+?)\\s+(?:ani\\s+|అని\\s+)?(?:sms|message|msg|మెసేజ్)(?:\\s+(?:pampu|send|chey|పంపు))?$",
        RegexOption.IGNORE_CASE
    )
    private val smsSendRe = Regex(
        "^(?:send\\s+(?:sms|message|msg)\\s+|(?:sms|message|text)\\s+)(?:to\\s+)?([\\p{L}\\p{M}\\d+]+)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val researchPrefixRe = Regex(
        "^(?:research|search\\s+about|tell\\s+me\\s+about|who\\s+is|what\\s+is|explain|google)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val researchTeluguRe = Regex(
        "^(.+?)\\s+(?:gurinchi|గురించి)\\s+(?:cheppu|cheppandi|research\\s+chey|చెప్పు|చెప్పండి)$",
        RegexOption.IGNORE_CASE
    )

    /** Pure JVM-testable command parser. Returns null if not a direct intent. */
    fun parse(rawInput: String): Parsed? {
        val g = TeluguCommands.cleanSpeech(rawInput)
        if (g.isEmpty()) return null
        val lower = g.lowercase()

        // Hardware Flashlight / Torch ON & OFF
        val mentionsTorch = lower.contains("torch") || lower.contains("flashlight") ||
            lower.contains("టార్చ్") || lower.contains("ఫ్లాష్")
        if (mentionsTorch) {
            if (lower.contains("off") || lower.contains("aapey") || lower.contains("ఆఫ్") || lower.contains("ఆపే")) {
                return Parsed.Torch(on = false)
            }
            if (lower.contains("on") || lower.contains("veliginchu") || lower.contains("turn on") ||
                lower.contains("open") || lower.contains("ఆన్") || lower.contains("వెలిగించు")
            ) {
                return Parsed.Torch(on = true)
            }
        }

        // Morning Briefing / Phone Status Summary
        if (lower in setOf("status", "phone status", "briefing", "morning briefing", "update", "report")) {
            return Parsed.Briefing
        }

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

        // WhatsApp direct message (check before generic rules)
        waSendRe.matchEntire(g)?.let { m ->
            val msg = m.groupValues[1].trim()
            val target = m.groupValues[2].trim()
            if (msg.isNotBlank() && target.isNotBlank()) return Parsed.WhatsApp(target, msg)
        }
        waTanglishRe.matchEntire(g)?.let { m ->
            val target = m.groupValues[1].trim()
            val msg = m.groupValues[2].trim()
            if (msg.isNotBlank() && target.isNotBlank()) return Parsed.WhatsApp(target, msg)
        }
        waShortRe.matchEntire(g)?.let { m ->
            val target = m.groupValues[1].trim()
            val msg = m.groupValues[2].trim()
            if (target.lowercase() !in setOf("open", "teruvu", "chey") && msg.isNotBlank()) {
                return Parsed.WhatsApp(target, msg)
            }
        }

        // Automatic SMS sending
        smsTanglishRe.matchEntire(g)?.let { m ->
            val target = m.groupValues[1].trim()
            val msg = m.groupValues[2].trim()
            if (msg.isNotBlank() && target.isNotBlank()) return Parsed.Sms(target, msg)
        }
        smsSendRe.matchEntire(g)?.let { m ->
            val target = m.groupValues[1].trim()
            val msg = m.groupValues[2].trim()
            if (msg.isNotBlank() && target.isNotBlank()) return Parsed.Sms(target, msg)
        }

        // Live Web Research (Wikipedia summary + Google Search fallback)
        researchTeluguRe.matchEntire(g)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotBlank()) return Parsed.Research(q)
        }
        researchPrefixRe.matchEntire(g)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotBlank()) return Parsed.Research(q)
        }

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

        // Safe contact-name dialer
        callNameTeluguRe.matchEntire(g)?.let { m ->
            val name = m.groupValues[1].trim()
            if (name.isNotBlank()) return Parsed.CallContact(name)
        }
        callNamePrefixRe.matchEntire(g)?.let { m ->
            val name = m.groupValues[1].trim()
            if (name.isNotBlank() && name.lowercase() !in setOf("back", "home", "me")) {
                return Parsed.CallContact(name)
            }
        }

        return null
    }

    /** Looks up a contact phone number by partial display name (requires READ_CONTACTS). */
    private fun lookupContactPhone(context: Context, nameQuery: String): Pair<String, String>? {
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val sel = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%$nameQuery%")
        context.contentResolver.query(uri, projection, sel, args, null)?.use { cur ->
            if (cur.moveToFirst()) {
                val foundName = cur.getString(0) ?: nameQuery
                val foundNum = cur.getString(1)?.replace(Regex("[\\s-]"), "") ?: return null
                return foundName to foundNum
            }
        }
        return null
    }

    private fun normalizeWhatsAppNumber(raw: String): String {
        val digits = raw.replace(Regex("[^0-9]"), "")
        return when {
            digits.length == 10 -> "91$digits"
            else -> digits
        }
    }

    private fun setTorch(context: Context, on: Boolean): String {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val camId = cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "No flashlight found on this phone."
        cm.setTorchMode(camId, on)
        return if (on) "Torch ON." else "Torch OFF."
    }

    private fun placeCall(context: Context, number: String, label: String): String {
        val hasCallPerm = context.checkSelfPermission(Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        return if (hasCallPerm) {
            context.startActivity(
                Intent(Intent.ACTION_CALL, Uri.parse("tel:$number"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            "Calling $label now."
        } else {
            context.startActivity(
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            "Opened dialer for $label. Enable Phone Call permission in Setup to call directly."
        }
    }

    /** Executes the direct intent and returns a short spoken reply, or null if not matched. */
    fun tryExecute(context: Context, rawInput: String): String? {
        val parsed = parse(rawInput) ?: return null
        return try {
            when (parsed) {
                is Parsed.Torch -> setTorch(context, parsed.on)
                Parsed.Briefing -> {
                    val t = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                    val d = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
                    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    val ch = if (bm.isCharging) "and charging" else ""
                    "Hello Rockey. It is $t on $d. Battery is $pct percent $ch.".trim()
                }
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
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "Opening YouTube for ${parsed.query}"
                }
                is Parsed.Maps -> {
                    val uri = Uri.parse("geo:0,0?q=" + Uri.encode(parsed.place))
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
                is Parsed.Dial -> placeCall(context, parsed.number, parsed.number)
                is Parsed.CallContact -> {
                    if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                        return "Please allow Contacts permission in Setup to call ${parsed.name}."
                    }
                    val match = lookupContactPhone(context, parsed.name)
                        ?: return "Contact ${parsed.name} not found."
                    placeCall(context, match.second, match.first)
                }
                is Parsed.Sms -> {
                    val isDigits = parsed.target.replace(Regex("[\\s+-]"), "").all { it.isDigit() }
                    val numInfo = if (isDigits) {
                        parsed.target to parsed.target.replace(Regex("[\\s-]"), "")
                    } else {
                        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                            return "Please allow Contacts permission in Setup to message ${parsed.target}."
                        }
                        lookupContactPhone(context, parsed.target)
                            ?: return "Contact ${parsed.target} not found."
                    }
                    if (context.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
                        @Suppress("DEPRECATION")
                        val sm = SmsManager.getDefault()
                        sm.sendTextMessage(numInfo.second, null, parsed.message, null, null)
                        "Message sent to ${numInfo.first}."
                    } else {
                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${numInfo.second}")).apply {
                            putExtra("sms_body", parsed.message)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        "Opened SMS for ${numInfo.first}. Enable Send SMS in Setup to send automatically."
                    }
                }
                is Parsed.Research -> {
                    ResearchHelper.researchAsync(context, parsed.query) { answer ->
                        AgentBus.log("🔎 $answer")
                        AgentBus.showAnswer(answer)
                    }
                    "Researching ${parsed.query}…"
                }
                is Parsed.WhatsApp -> {
                    val isDigits = parsed.target.replace(Regex("[\\s+-]"), "").all { it.isDigit() }
                    val numInfo = if (isDigits) {
                        parsed.target to normalizeWhatsAppNumber(parsed.target)
                    } else {
                        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                            return "Please allow Contacts permission first to message ${parsed.target} on WhatsApp."
                        }
                        val found = lookupContactPhone(context, parsed.target)
                            ?: return "Contact ${parsed.target} not found."
                        found.first to normalizeWhatsAppNumber(found.second)
                    }
                    val url = "https://api.whatsapp.com/send?phone=${numInfo.second}&text=${Uri.encode(parsed.message)}"
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    // If Accessibility is active, automatically try tapping WhatsApp's Send button!
                    val driver = DiveAccessibilityService.instance
                    if (driver != null) {
                        Thread {
                            try {
                                Thread.sleep(2200L)
                                val snap = driver.snapshot()
                                val sendNode = snap.nodes.firstOrNull { n ->
                                    val l = n.label().lowercase()
                                    val d = n.desc.lowercase()
                                    (l == "send" || d == "send" || d.contains("send")) && n.clickable
                                }
                                if (sendNode != null) {
                                    driver.perform(Action(Action.Kind.TAP_XY, x = sendNode.x, y = sendNode.y))
                                    AgentBus.log("✓ WhatsApp message sent to ${numInfo.first}!")
                                    AgentBus.showAnswer("WhatsApp sent to ${numInfo.first}!")
                                }
                            } catch (_: Exception) {}
                        }.start()
                        "Sending WhatsApp to ${numInfo.first}…"
                    } else {
                        "Opening WhatsApp for ${numInfo.first}"
                    }
                }
            }
        } catch (e: Exception) {
            "Could not complete that action: ${e.message}"
        }
    }
}
