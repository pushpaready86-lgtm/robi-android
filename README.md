# Earth Alexa v3.0 🌍🎙️

Rebuilt from scratch on top of **[PhoneDive (`tamtom/phonedive`)](https://github.com/tamtom/phonedive)** (GNU GPLv3) + phonetic Telugu app matching from **[SpaceJump (`ManiraM-1/spacejump`)](https://github.com/ManiraM-1/spacejump)** (MIT).

## Direct APK Download
- **Latest APK (41.4 MB, minified release):** [EarthAlexa-v4.5.0.apk](https://github.com/pushpaready86-lgtm/robi-android/raw/main/releases/EarthAlexa-v4.5.0.apk)

## What's New in v4.5 (Cursor Shape Fix, Earth Alexa Rebrand & Offline Shortcuts)
- **Fixed Cursor Shape & Tip Alignment (`Overlay.kt`, `ic_cursor_glider.png`):** Fixed `CURSOR_ASPECT` from squashed `228/256` to true `1:1` (`1.0f`), aligned exact pointer tip `(0.112, 0.093)`, and regenerated a balanced symmetric 8× supersampled cursor PNG (`2048 → 256`) with crisp edges and cyan glow.
- **Full User-Facing Rebrand (`strings.xml`):** Replaced 21 remaining user-facing `"PhoneDive"` labels with **`"Earth Alexa"`** while keeping the required GNU GPLv3 Section 7(b) attribution intact in About & license screens.
- **More 0ms Offline Shortcuts (`DirectActions.kt`):** Added instant local default-app shortcuts for **Camera**, **Calculator**, **Calendar**, **Contacts**, **Files**, **Gallery**, **Music**, and **Email** in English, Tanglish, and Telugu — zero internet or AI wait required.
- **Zero Changes to Working Core:** `GeminiLive.kt`, `WakeWord.kt`, `Voice.kt`, `Prefs.kt`, and `AgentService.kt` remain completely untouched so your current speed and stability stay identical.

## What's New in v4.4 (Zero-Disturbance 0ms Shortcuts & Regression Tests)
- **More 0ms Local Shortcuts (`DirectActions.kt`):** Instant Settings pages (`"wifi settings"`, `"bluetooth open cheyyi"`, `"display settings"`, `"battery saver"`, `"storage settings"`, `"gps settings"`, `"sound settings"`, `"accessibility settings"`) plus `"google lo <query> search cheyyi"`, `"maps lo <place> chupinchu"`, and `"navigate to <place>"`.
- **New Regression Tests (`EarthAlexaUnitTest.kt`):** Automated tests locking in `"Hey Rockey"` wake-word variants, Telugu phonetic skeletons, Banking/UPI Shield, and Update URL checks (**82/82 passing**).
- **Zero Changes to Working Core:** `GeminiLive.kt`, `WakeWord.kt`, `Voice.kt`, `Prefs.kt`, `Overlay.kt`, and `AgentService.kt` remain completely untouched.

## What's New in v4.3 (Volume Shortcut, Faster Calls/SMS & Smooth Cursor)
- **Always-Ready Volume-Down Shortcut (`AgentService.kt`):** Hold Volume Down (`>350 ms`) to launch & start listening even when idle; hold (`>180 ms`) while active for PTT; double-tap to stop task.
- **Faster Calls & Messaging (`DirectActions.kt`):** 60s in-memory contact cache (`0 ms` repeat lookups), exact-match early exit, punctuation stripping, **WhatsApp Business** support, and single-fire auto-send (`450 / 900 / 1400 ms`).
- **Improved Wake-Word Detection (`WakeWordMatcher.kt`):** Expanded ASR mishearing variants plus Telugu consonant-skeleton fallback.
- **Silky-Smooth Cursor Edges:** Re-rendered `ic_cursor_glider.png` with 8× supersampling (`2048 → 256`), rounded Bézier corners, anti-aliased white border, and feathered cyan glow.
- **Lower Thinking Latency (Zero Regressions):** Turn-based mode skips screenshot uploads on rich text screens (`labelled >= 10` on non-visual apps) while keeping Gemini Live's `768px Q75`, `END_SENSITIVITY_HIGH`, and `450 ms` pause untouched.

## What's New in v4.2 (Fast v3.7 Tuning Restored + Zero Regressions)
- **Sharp `768px Q75` Live Frames:** Restored sharp screenshots in `GeminiLive.kt` so text/buttons are read accurately on the first try without slow retries.
- **Exact Fast v3.7 VAD:** Restored valid **`END_SENSITIVITY_HIGH`**, **`prefixPaddingMs = 150 ms`**, **`silenceMs` floor `300 ms`**, and **`pauseMs = 450 ms`** (`Prefs.kt`).
- **All Features Kept Intact:** New glowing cursor logo & moving pointer, dynamic Update button URL (zero 404), auto-update notifications, Banking/UPI Shield, 24h auto-learn memory, 0ms calls/SMS/WhatsApp/torch/alarm, and Custom API provider.

## What's New in v4.1.1 (Gemini Live 1007 Hotfix)
- **Fixed `1007 Invalid value` error:** Restored valid `END_SENSITIVITY_LOW` enum for `end_of_speech_sensitivity` in `GeminiLive.kt` (Gemini Live API only accepts `LOW` or `HIGH`, not `MEDIUM`).

## What's New in v4.1 (WakeWord Mic Loop Fix & Stability)
- **Fixed Mic ON/OFF Loop (`WakeWord.kt`):** Removed the post-trigger 0.9s `AudioRecord` hijack from custom wake words (`"Hey Rockey"`) that caused false rejections and endless restarts; triggers cleanly in `80 ms`.
- **Fixed `ERROR_RECOGNIZER_BUSY` Flicker:** Restored safe `SpeechRecognizer` cooldowns (`450–550 ms` in `WakeWord.kt`, `350 ms` in `Voice.kt`).
- **Balanced Fast Listening (`Prefs.kt`, `GeminiLive.kt`):** Restored `pauseMs = 550 ms` and `prefixPaddingMs = 200 ms` so natural Telugu/English sentences never cut off mid-sentence.
- **Fixed Phone Unlock Auto-Start (`AgentService.kt`):** Properly starts the Wake session on `ACTION_USER_PRESENT` even when `sessionOn == false`.

## What's New in v4.0.1 (Update 404 Fix)
- **Fixed Update Button 404:** `MainActivity.kt` now uses dynamic `Updates.apkUrlFor(latest)` instead of a stale static APK URL, with permanent fallback to `github.com/pushpaready86-lgtm/robi-android/tree/main/releases`.

## What's New in v4.0 (New Cursor Logo, Moving Pointer & Even Faster Live)
- **Original Upgraded Cursor Logo:** Brand-new copyright-safe obsidian-black rounded pointer arrow with crisp white outline & electric cyan Earth glow across all app launcher icons (`mipmap-*`).
- **New Moving Cursor (`ic_cursor_glider.png`):** Replaced the rocket/paper-plane glider with the sleek 256×256 transparent glowing cursor gliding across the screen.
- **Even Faster Understanding & Listening:** Lowered Live screen frames (`768px Q75` → `640px Q60`, ~40% faster upload), `pauseMs` default (`450 → 320 ms`), `prefixPaddingMs` (`150 → 100 ms`), and `silenceMs` floor (`300 → 250 ms`).

## What's New in v3.9 (Auto Update Alerts, Unlock Auto-Arm & Custom Voice Lock)
- **Auto-Update Notifications (`Updates.kt`):** Checks `pushpaready86-lgtm/robi-android/releases` every 12h & on unlock, posting a clickable *"Earth Alexa vX.Y.Z Update Ready!"* notification on every installed phone.
- **Auto-Activate on Phone Unlock (`AgentService.kt`):** Registers `ACTION_USER_PRESENT` so once enabled, `"Hey Rockey"` (or any user's custom wake word) re-arms immediately on unlock/boot without opening the app.
- **Custom Wake Word VoicePrint Gate (`WakeWord.kt`):** Enforces the 0.9s on-device `VoicePrint` check on custom wake words too, rejecting other voices and re-arming automatically.

## What's New in v3.8 (Banking/UPI Shield & Self-Improving Memory)
- **Banking / UPI / Password App Shield (`SensitiveApps.kt`):** Automatically blocks cloud screenshots (both Turn-based and Gemini Live) when PhonePe, GPay, Paytm, BHIM, CRED, major Indian banks (SBI, HDFC, ICICI, Axis, Kotak, etc.), password managers, or 2FA authenticators are open.
- **Persistent 24h Memory (Default ON):** Conversation context persists locally across sessions on-device (`Prefs.memory24hEnabled = true`).
- **Auto-Learn From Mistakes (`Memory.recordMistake()`):** When an action gets stuck or fails in an app, Earth Alexa saves a compact local `"Avoid: ..."` lesson in `app_notes.json` and feeds it automatically on future turns in that app.

## What's New in v3.7 (Gemini Live 4 Default & Ultra-Fast VAD)
- **Default `gemini-4-live`:** Switched default Live model from slower `gemini-live-1` to faster **`gemini-4-live`** (`Prefs.kt`).
- **Faster Listening (`VAD`):** Set `endOfSpeechSensitivity` to **`END_SENSITIVITY_HIGH`**, lowered `prefixPaddingMs` (`300 → 150 ms`), and lowered `silenceMs` floor (`400 → 300 ms`) in `GeminiLive.kt`.
- **Faster Action Settle:** Lowered `awaitIdle` settle wait (`1100 → 600 ms`, retry `900 → 500 ms`) saving up to ~0.5s after every tap/action.

## What's New in v3.6 (Test Key, VoicePrint Gate, Device Controls & Presets)
- **Test API Key Button:** 1-tap **`Test API Key`** button in **Settings → Model → Custom API** pings `$baseUrl/models` and reports HTTP status immediately.
- **1-Tap Custom API Presets:** Quick chips for **Groq**, **OpenRouter**, **Together**, and **Cerebras** auto-fill Base URL & Model ID.
- **Real `"Only My Voice"` Speaker Gate (`WakeWord.kt`):** Wired 1.5s rolling 16 kHz PCM buffer + `VoicePrint` cosine similarity verification into the ONNX wake loop.
- **More 0ms Telugu/English Device Commands (`DirectActions.kt`):** Torch ON/OFF, Volume UP/DOWN/Mute/Unmute, Alarm (`"6:30 ki alarm pettu"`), Timer (`"5 min timer"`), Battery, Time, and Date.

## What's New in v3.5 (Faster Multi-Step Turns & Custom API Key)
- **~2x Faster Visual Multi-Step Turns:** Lowered screenshot capture from `960px Q78` → `720px Q65` (~55% smaller upload) and `waitForHands` from `1100 ms` → `500 ms` for faster Instagram/YouTube/Maps tasks.
- **Custom API Provider (`CustomOpenAiPlanner`):** Added **Settings → Model → Custom API (`Any Key`)** with Base URL + Model ID + encrypted API Key so any OpenAI-compatible key (Groq, Together, Cerebras, Ollama, proxy) works directly on your phone.
- **Auto-Failover Updated:** `"custom"` added to the automatic backup failover chain.
- **Claude Bridge Phone Clarification:** Updated URL hint with PC LAN/Tailscale IP example.

## What's New in v3.4.1 (Instant Listening & Clean About Layout)
- **Instant `"Listening"` State:** Emits `onListening(true)` before recognizer/STT startup in `Voice.kt` (retry delay `350 ms → 120 ms`) and immediately in `AgentService.kt` Live mode.
- **Clean About Screen (Option 1):** **Earth Alexa — Rockey (`@pushpaready86-lgtm`)** & GitHub links appear prominently at the top, with the required upstream GNU GPLv3 attribution neatly placed below.

## What's New in v3.4 (API Auto-Switch & Contributor Credits)
- **API Auto-Switch (Default ON):** `backupProvider` defaults to `"auto"` so if the active API key fails or hits a rate limit, Earth Alexa seamlessly switches to the next configured provider (OpenRouter → Gemini Flash → DeepSeek → ChatGPT).
- **Rockey GitHub Credits in About:** Added **Earth Alexa & Telugu contributor: Rockey (`@pushpaready86-lgtm`)** and clickable links to `github.com/pushpaready86-lgtm/robi-android` while keeping Omar Altamimi's GPLv3 credits intact.

## What's New in v3.3 (Auto-Send, Telugu Yes/No & VoicePrint UI)
- **No More Repeated Yes/No Popup:** `yoloMode` defaults to `true` (toggleable in Settings) so messages & commands execute directly without confirmation loops.
- **Telugu Yes/No Voice Words (`Words.kt`):** Added `avunu`, `sare`, `pampu`, `vaddu`, `అవును`, `సరే`, `పంపు`, `వద్దు`.
- **WhatsApp Auto-Send (<1s):** `DirectActions.kt` automatically taps WhatsApp's Send button via Accessibility once the pre-filled chat opens.
- **My Voice Only Training UI:** Settings now includes **Train My Voice (3x)**, **ON/OFF toggle**, and **Clear** wired to `VoicePrint.kt`.

## What's New in v3.2 (Direct Call/SMS, FastPath & Cursor-Only)
- **0ms Direct Call, SMS & WhatsApp (`DirectActions.kt`):** Added `READ_CONTACTS`, `CALL_PHONE`, and `SEND_SMS` for instant Telugu/Tanglish/English calling and messaging.
- **SpaceJump `FastPath.kt`:** Instant 0ms Telugu suffix commands (`"YouTube lo paatalu search cheyyi"`, `"Instagram open cheyyi"`).
- **Cursor-Only Mode:** Pill & speech bubble hidden by default (`outputDisplay = NOTIFICATION`, `cursorOnlyMode = true`) so only the single clean pointer appears on screen.
- **Auto Language (`Telugu + English`):** Kept default `languageMode = "auto"` so both work seamlessly.
- **On-Device Voiceprint Engine (`VoicePrint.kt`):** Added offline 18-dim Goertzel acoustic speaker similarity filter module.

## What's New in v3.1 (Speed & Telugu Upgrade)
- **Faster Voice Response:** End-of-speech pause reduced from `800 ms` → `450 ms`, wake trigger delay `140 ms` → `50 ms`, restart delay `250 ms` → `120 ms`.
- **0ms Telugu/Tanglish Instant Commands:** `venakki`, `home`, `kinda`, `paiki`, `screenshot teey`, `<app> open chey`, `యూట్యూబ్ ఓపెన్ చెయ్యి` run locally in `<50 ms` with zero AI wait.
- **Zero-Thinking Default + `en-IN,te-IN`:** `thinkingMode = "off"` by default for snappier steps, plus native Telugu (`te-IN`) preset in **Voice & AI Language**.

## Core Features (v3.0 Base)
- **Gemini Live WebSocket (`BidiGenerateContent`):** Real-time duplex voice + screen vision with a free `AIza...` Gemini API key from [Google AI Studio](https://aistudio.google.com/apikey).
- **Hardware Acoustic Echo Cancellation (AEC):** Android 13+ `NativeEchoInput` lets you talk even while YouTube or audio plays.
- **Offline Silero VAD + Wake Word:** Zero cloud audio sent until triggered. Default custom wake word set to **`"Hey Rockey"`** (with Telugu script `"రాకీ"` / `"హే రాకీ"` & ASR variant matching in `WakeWordMatcher.kt`).
- **Phonetic Telugu App Matching (`Telugu.kt`):** Transliterates Telugu script app names (e.g. `"యూట్యూబ్"`, `"వాట్సాప్"`) into consonant skeletons to match installed apps automatically.
- **Multiple Triggers:** Volume-Down Push-to-Talk, Quick Settings Tile, Home Widget, Default Assistant, and floating paper-plane pointer.
- **Custom Logo:** Glowing Earth Alexa launcher icon (`com.rockey.earthalexa`).

## Quick 3-Step Setup on Android
1. Install `EarthAlexa-v3.0.0.apk` and grant **Microphone** permission.
2. Enable **Earth Alexa Controls** in **Settings → Accessibility**.
   - On Android 13+: open **App info → ⋮ → Allow restricted settings** first if the switch is greyed out.
3. Paste a free **Gemini API key** (`AIza...`) from [aistudio.google.com/apikey](https://aistudio.google.com/apikey) inside **Settings → Model**.

## Source Code & Licenses
- **`v3-phonedive/`** contains the full Earth Alexa v3.0 source code derived from **[PhoneDive](https://github.com/tamtom/phonedive)**.
- **GNU GPLv3 (Section 7(b) Attribution):** Copyright © 2026 **Omar Altamimi** ([omartamimi.com](https://omartamimi.com)). Original repository: [github.com/tamtom/phonedive](https://github.com/tamtom/phonedive). The in-app About screen and GPLv3 license are preserved intact.
- **MIT License:** `v3-phonedive/android/app/src/main/java/app/phonedive/Telugu.kt` is adapted from [ManiraM-1/spacejump](https://github.com/ManiraM-1/spacejump).
- Legacy v1.0–v2.5 OpenDive code remains in `android/` for reference.
