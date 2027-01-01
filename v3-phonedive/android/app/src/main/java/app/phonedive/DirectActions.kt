package app.phonedive

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.SmsManager

/**
 * 0ms direct phone call, SMS, and WhatsApp actions for English, Tanglish, and Telugu commands.
 * Avoids multi-second LLM round-trips when the user asks to call or message a contact/number.
 */
object DirectActions {
    private val callEnRx = Regex("""^(?:call|dial|phone|ring)\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val callTeRx = Regex("""^(.+?)\s*(?:ki|ku|కి|కు)?\s*(?:call|phone|kal|కాల్|ఫోన్)\s*(?:chey|cheyyi|cheyandi|chai|chei|chye|కొట్టు|చెయ్యి|చేయి|చేయండి)?$""", RegexOption.IGNORE_CASE)

    private val waEnRx = Regex("""^(?:whatsapp|wp)\s+(?:to\s+)?(\S+)\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val waTeRx = Regex("""^(.+?)\s*(?:ki|ku|కి|కు)\s+whatsapp\s+(?:lo|లో)?\s*(.+?)\s*(?:send|message|msg|pampu|pampandi|pampi|పంపు|పంపండి)$""", RegexOption.IGNORE_CASE)

    private val smsEnRx = Regex("""^(?:send\s+)?(?:sms|text|message|msg)\s+(?:to\s+)?(\S+)\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val smsTeRx = Regex("""^(.+?)\s*(?:ki|ku|కి|కు)\s+(.+?)\s+(?:ani\s+)?(?:sms|message|msg|మెసేజ్)\s*(?:send|pampu|pampandi|pampi|పంపు|పంపండి)$""", RegexOption.IGNORE_CASE)

    fun tryHandle(ctx: Context, raw: String): String? {
        val text = raw.trim()
        if (text.length < 3) return null

        // 0. 0ms Device Controls (Torch, Volume, Alarm, Timer, Battery, Time, Date)
        tryDeviceControl(ctx, text)?.let { return it }

        // 1. WhatsApp direct message
        waEnRx.matchEntire(text)?.let { m ->
            val target = m.groupValues[1].trim()
            val body = m.groupValues[2].trim()
            return sendWhatsApp(ctx, target, body)
        }
        waTeRx.matchEntire(text)?.let { m ->
            val target = m.groupValues[1].trim()
            val body = m.groupValues[2].trim()
            return sendWhatsApp(ctx, target, body)
        }

        // 2. SMS direct message
        smsEnRx.matchEntire(text)?.let { m ->
            val target = m.groupValues[1].trim()
            val body = m.groupValues[2].trim()
            return sendSms(ctx, target, body)
        }
        smsTeRx.matchEntire(text)?.let { m ->
            val target = m.groupValues[1].trim()
            val body = m.groupValues[2].trim()
            return sendSms(ctx, target, body)
        }

        // 3. Direct Call
        callEnRx.matchEntire(text)?.let { m ->
            val target = m.groupValues[1].trim()
            if (target.isNotEmpty() && !target.contains(" on ", ignoreCase = true)) {
                return placeCall(ctx, target)
            }
        }
        callTeRx.matchEntire(text)?.let { m ->
            val target = m.groupValues[1].trim()
            if (target.isNotEmpty() && target.split(Regex("\\s+")).size <= 3) {
                return placeCall(ctx, target)
            }
        }

        return null
    }

    private fun tryDeviceControl(ctx: Context, text: String): String? {
        val low = text.lowercase()

        // Torch / Flashlight ON & OFF
        if (low.contains("torch on") || low.contains("flash on") || low.contains("flashlight on") ||
            low.contains("torch veyi") || low.contains("light veyi") || low.contains("టార్చ్ ఆన్") || low.contains("ఫ్లాష్ ఆన్")) {
            return setTorch(ctx, true)
        }
        if (low.contains("torch off") || low.contains("flash off") || low.contains("flashlight off") ||
            low.contains("torch aapu") || low.contains("light aapu") || low.contains("టార్చ్ ఆఫ్") || low.contains("ఫ్లాష్ ఆఫ్")) {
            return setTorch(ctx, false)
        }

        // Volume controls
        when {
            low in setOf("volume up", "sound penchu", "volume penchu", "sound up", "సౌండ్ పెంచు", "వాల్యూమ్ పెంచు") ->
                return Teleport.adjustVolume(ctx, "up").note
            low in setOf("volume down", "sound tagginchu", "volume tagginchu", "sound down", "సౌండ్ తగ్గించు", "వాల్యూమ్ తగ్గించు") ->
                return Teleport.adjustVolume(ctx, "down").note
            low in setOf("mute", "mute chey", "sound mute", "silent", "మ్యూట్", "సైలెంట్") ->
                return Teleport.adjustVolume(ctx, "mute").note
            low in setOf("unmute", "unmute chey", "sound on", "అన్‌మ్యూట్") ->
                return Teleport.adjustVolume(ctx, "unmute").note
        }

        // Alarm (e.g. "6:30 ki alarm pettu", "set alarm 7:15")
        if (low.contains("alarm") || low.contains("అలారం")) {
            Regex("""(\d{1,2})(?::(\d{2}))?""").find(low)?.let { m ->
                var h = m.groupValues[1].toIntOrNull() ?: return@let
                val min = m.groupValues[2].toIntOrNull() ?: 0
                if (low.contains("pm") && h in 1..11) h += 12
                if (low.contains("am") && h == 12) h = 0
                if (h in 0..23 && min in 0..59) return Teleport.setAlarm(ctx, h, min, "Earth Alexa").note
            }
        }

        // Timer (e.g. "5 min timer", "timer 2 minutes", "30 sec timer")
        if (low.contains("timer") || low.contains("టైమర్")) {
            Regex("""(\d+)\s*(sec|second|seconds|min|minute|minutes|hr|hour|hours|నిమిష|సెకన్)?""").find(low)?.let { m ->
                val v = m.groupValues[1].toIntOrNull() ?: return@let
                val u = m.groupValues[2]
                val secs = when {
                    u.startsWith("hr") || u.startsWith("hour") -> v * 3600
                    u.startsWith("sec") || u.startsWith("సెకన్") -> v
                    else -> v * 60
                }
                return Teleport.setTimer(ctx, secs, "Earth Alexa").note
            }
        }

        // Battery / Time / Date quick Telugu & Tanglish answers
        if (low.contains("battery") || low.contains("బ్యాటరీ")) {
            if (low.contains("entha") || low.contains("how") || low.contains("percent") || low.contains("ఎంత") || low == "battery") {
                val bm = ctx.getSystemService(android.os.BatteryManager::class.java)
                val pct = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
                if (pct in 0..100) return "Battery $pct% undhi"
            }
        }
        if ((low.contains("time") || low.contains("టైమ్") || low.contains("సమయం")) &&
            (low.contains("entha") || low.contains("what") || low.contains("enti") || low.contains("ఎంత") || low == "time")) {
            val t = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US))
            return "Time ippudu $t"
        }
        if ((low.contains("date") || low.contains("తేదీ")) &&
            (low.contains("enti") || low.contains("what") || low.contains("today") || low.contains("ఏంటి") || low == "date")) {
            val d = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", java.util.Locale.US))
            return "Today $d"
        }

        // Quick Settings pages (0ms Teleport — saves API calls)
        when {
            low in setOf("wifi settings", "open wifi", "wifi open chey", "wifi open cheyyi", "వైఫై సెట్టింగ్స్") ->
                return Teleport.openSettings(ctx, "wifi").note
            low in setOf("bluetooth settings", "open bluetooth", "bluetooth open chey", "bluetooth open cheyyi", "బ్లూటూత్ సెట్టింగ్స్") ->
                return Teleport.openSettings(ctx, "bluetooth").note
            low in setOf("display settings", "brightness settings", "open display") ->
                return Teleport.openSettings(ctx, "display").note
            low in setOf("battery settings", "battery saver", "open battery settings") ->
                return Teleport.openSettings(ctx, "battery").note
            low in setOf("storage settings", "open storage") ->
                return Teleport.openSettings(ctx, "storage").note
            low in setOf("location settings", "gps settings", "open location", "open gps") ->
                return Teleport.openSettings(ctx, "location").note
            low in setOf("sound settings", "open sound settings") ->
                return Teleport.openSettings(ctx, "sound").note
            low in setOf("accessibility settings", "open accessibility") ->
                return Teleport.openSettings(ctx, "accessibility").note
            // 0ms Offline Default Apps (works with zero internet & zero API quota)
            low in setOf("open camera", "camera open chey", "camera open cheyyi", "కెమెరా ఓపెన్ చెయ్యి", "కెమెరా") ->
                return Teleport.openDefaultApp(ctx, "camera").note
            low in setOf("open calculator", "calculator open chey", "calculator open cheyyi", "కాలిక్యులేటర్") ->
                return Teleport.openDefaultApp(ctx, "calculator").note
            low in setOf("open calendar", "calendar open chey", "calendar open cheyyi", "క్యాలెండర్") ->
                return Teleport.openDefaultApp(ctx, "calendar").note
            low in setOf("open contacts", "contacts open chey", "contacts open cheyyi", "కాంటాక్ట్స్") ->
                return Teleport.openDefaultApp(ctx, "contacts").note
            low in setOf("open files", "file manager", "files open chey", "ఫైల్స్") ->
                return Teleport.openDefaultApp(ctx, "files").note
            low in setOf("open gallery", "open photos", "gallery open chey", "గ్యాలరీ") ->
                return Teleport.openDefaultApp(ctx, "gallery").note
            low in setOf("open music", "play music", "music open chey", "మ్యూజిక్") ->
                return Teleport.openDefaultApp(ctx, "music").note
            low in setOf("open email", "open mail", "email open chey", "ఈమెయిల్") ->
                return Teleport.openDefaultApp(ctx, "email").note
        }

        // Quick Google / Maps Navigation shortcuts (0ms)
        Regex("""^(?:google\s+lo\s+(.+?)\s+(?:search|vetuku|find)(?:\s+chey|\s+cheyyi)?|search\s+google\s+for\s+(.+))$""").matchEntire(low)?.let { m ->
            val q = (m.groupValues[1].ifBlank { m.groupValues[2] }).trim()
            if (q.isNotEmpty()) return Teleport.webSearch(ctx, q).note
        }
        Regex("""^(?:navigate\s+to\s+(.+)|directions\s+to\s+(.+)|maps\s+lo\s+(.+?)\s+(?:chupinchu|open|search)(?:\s+chey|\s+cheyyi)?)$""").matchEntire(low)?.let { m ->
            val place = m.groupValues[1].ifBlank { m.groupValues[2] }.ifBlank { m.groupValues[3] }.trim()
            if (place.isNotEmpty()) return Teleport.mapsSearch(ctx, place, navigate = m.groupValues[1].isNotBlank() || m.groupValues[2].isNotBlank()).note
        }

        return null
    }

    private fun setTorch(ctx: Context, on: Boolean): String = runCatching {
        val cm = ctx.getSystemService(android.hardware.camera2.CameraManager::class.java)
            ?: return "Camera service unavailable"
        val camId = cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "No flashlight found"
        cm.setTorchMode(camId, on)
        if (on) "Torch ON chesanu" else "Torch OFF chesanu"
    }.getOrElse { "Torch error: ${it.message}" }

    private fun placeCall(ctx: Context, target: String): String? {
        val (name, number) = resolveContact(ctx, target) ?: return null
        val clean = number.filter { it.isDigit() || it == '+' }
        if (clean.length < 3) return null

        val hasCallPerm = ctx.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$clean")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val ok = runCatching { ctx.startActivity(intent); true }.getOrDefault(false)
        if (!ok) return null
        return if (hasCallPerm) "Calling $name ($clean)..." else "Opened dialer for $name ($clean)"
    }

    private fun sendSms(ctx: Context, target: String, body: String): String? {
        if (body.isBlank()) return null
        val (name, number) = resolveContact(ctx, target) ?: return null
        val clean = number.filter { it.isDigit() || it == '+' }
        if (clean.length < 3) return null

        val hasSmsPerm = ctx.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        if (hasSmsPerm) {
            val sent = runCatching {
                val mgr = ctx.getSystemService(SmsManager::class.java) ?: @Suppress("DEPRECATION") SmsManager.getDefault()
                val parts = mgr.divideMessage(body)
                if (parts.size > 1) mgr.sendMultipartTextMessage(clean, null, parts, null, null)
                else mgr.sendTextMessage(clean, null, body, null, null)
                true
            }.getOrDefault(false)
            if (sent) return "SMS sent to $name: \"$body\""
        }
        val out = Teleport.smsDraft(ctx, clean, body)
        return if (out.ok) "Opened SMS to $name: \"$body\"" else null
    }

    private fun sendWhatsApp(ctx: Context, target: String, body: String): String? {
        val (name, number) = resolveContact(ctx, target) ?: return null
        var digits = number.filter { it.isDigit() }
        if (digits.length == 10) digits = "91$digits" // India default country code when omitted
        if (digits.length < 7) return null
        val out = Teleport.whatsappNumber(ctx, digits, body)
        if (!out.ok) return null
        if (body.isNotBlank()) scheduleWhatsAppAutoSend()
        return "WhatsApp sending to $name: \"$body\""
    }

    /** Automatically taps WhatsApp / WhatsApp Business Send button once via AccessibilityService. */
    private fun scheduleWhatsAppAutoSend() {
        val h = android.os.Handler(android.os.Looper.getMainLooper())
        val clicked = java.util.concurrent.atomic.AtomicBoolean(false)
        val delays = longArrayOf(450L, 900L, 1400L)
        for (d in delays) {
            h.postDelayed({
                if (clicked.get()) return@postDelayed
                val svc = AgentService.instance ?: return@postDelayed
                val root = svc.rootInActiveWindow ?: return@postDelayed
                val pkg = root.packageName?.toString().orEmpty()
                if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return@postDelayed
                val byId = root.findAccessibilityNodeInfosByViewId("$pkg:id/send").orEmpty()
                val target = byId.firstOrNull { it.isClickable } ?: findByDesc(root, "Send")
                if (target != null && target.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) {
                    clicked.set(true)
                }
            }, d)
        }
    }

    private fun findByDesc(node: android.view.accessibility.AccessibilityNodeInfo, desc: String): android.view.accessibility.AccessibilityNodeInfo? {
        if (node.contentDescription?.toString()?.equals(desc, ignoreCase = true) == true && node.isClickable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findByDesc(child, desc)?.let { return it }
        }
        return null
    }

    @Volatile private var cachedContacts: List<Pair<String, String>> = emptyList()
    @Volatile private var contactsLoadedAt = 0L

    private fun loadContacts(ctx: Context): List<Pair<String, String>> {
        val now = android.os.SystemClock.uptimeMillis()
        if (cachedContacts.isNotEmpty() && now - contactsLoadedAt < 60_000L) return cachedContacts
        val list = ArrayList<Pair<String, String>>(128)
        runCatching {
            ctx.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                ),
                null, null, null
            )?.use { c ->
                val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (c.moveToNext()) {
                    val display = c.getString(nameIdx)?.trim().orEmpty()
                    val num = c.getString(numIdx)?.trim().orEmpty()
                    if (display.isNotEmpty() && num.isNotEmpty()) list += display to num
                }
            }
        }
        if (list.isNotEmpty()) {
            cachedContacts = list
            contactsLoadedAt = now
        }
        return list
    }

    /** Resolves a phone number or fuzzy contact name (English or Telugu script) using a 60s memory cache. */
    fun resolveContact(ctx: Context, rawTarget: String): Pair<String, String>? {
        val cleaned = rawTarget.trim().trimEnd('.', ',', '!', '?')
        val onlyDigits = cleaned.filter { it.isDigit() || it == '+' }
        if (onlyDigits.count { it.isDigit() } >= 7 && cleaned.all { it.isDigit() || it == '+' || it == ' ' || it == '-' }) {
            return onlyDigits to onlyDigits
        }
        if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val queryLatin = if (Telugu.has(cleaned)) Telugu.toLatin(cleaned).lowercase().trim() else cleaned.lowercase()
        val querySkel = Telugu.skeleton(cleaned)
        var best: Triple<Int, String, String>? = null // score, name, number

        for ((display, num) in loadContacts(ctx)) {
            val dLower = display.lowercase()
            val dSkel = Telugu.skeleton(display)
            val score = when {
                dLower == cleaned.lowercase() || dLower == queryLatin -> 0
                dLower.startsWith(queryLatin) -> 1
                dLower.contains(queryLatin) || queryLatin.contains(dLower) -> 2
                querySkel.length >= 3 && dSkel == querySkel -> 3
                else -> continue
            }
            if (best == null || score < best!!.first) {
                best = Triple(score, display, num)
                if (score == 0) break
            }
        }
        return best?.let { it.second to it.third }
    }
}
