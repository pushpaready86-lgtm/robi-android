# Earth Alexa — Rockey's Offline Jarvis AI Phone Agent (Android)

**Earth Alexa (`com.rockey.earthalexa`)** is a free, fast, open-source Android voice & screen-control agent with a **Skydive-style dark OLED UI**, **offline Telugu/Tanglish commands**, **Android TTS voice replies**, and an **always-on background Jarvis wake-word service** powered by **Vosk** (`"Hey Rockey"`).

Based on [OpenDive](https://github.com/hiteshkumarnehra800-stack/opendive) (MIT License).

---

## Direct APK Download

**[Download EarthAlexa-v1.3.0.apk (73.5 MB)](https://github.com/pushpaready86-lgtm/robi-android/raw/main/releases/EarthAlexa-v1.3.0.apk)**

- **Version:** `v1.3.0` (`versionCode 14`)
- **Package ID:** `com.rockey.earthalexa`
- **Android Support:** Android 8.0+ (`minSdk 26`, `targetSdk 34`)
- **Offline Voice Model:** `vosk-model-small-en-in-0.4` (Indian English — bundled inside APK, zero beeps, zero cloud!)

---

## Features

- **Always-On Background Jarvis Mode (`JarvisWakeService`):** Say **`"Hey Rockey"`** while using WhatsApp, YouTube, Instagram, or the Home screen without opening Earth Alexa.
- **Skydive-Style Dark OLED UI:** Glowing animated mic orb, 3 tappable live status pills (`Control`, `Pearl`, `Mic`), one-tap quick action chips, and collapsible `⚙` AI settings.
- **100% Free Offline Telugu + Tanglish + English Commands (`TeluguCommands.kt`):**
  - Open apps: `clock open chey`, `youtube teruvu`, `క్లాక్ ఓపెన్ చెయ్`, `యూట్యూబ్ తెరువు`
  - Navigation: `venakki vellu` / `వెనక్కి వెళ్ళు`, `home ki vellu` / `హోమ్ కి వెళ్ళు`, `kindaki scroll chey`, `paiki scroll chey`, `aapu` / `ఆపు`
  - Quick recipes: `torch on chey`, `wifi on chey`, `selfie teeyu`, `5 నిమిషాల టైమర్`
  - Instant offline replies: `namaskaram`, `nuvvu evaru`, `how are you`, `thanks`
- **Built-in Android TTS Voice Replies:** Speaks `"Yes Rockey!"`, `"Okay Rockey!"`, and task results offline.
- **Optional Cloud AI (BYO Key):** Tap `⚙` to connect any OpenAI-compatible free-tier API key (Gemini, OpenRouter, Arena) or local Ollama / `llama.cpp` server for complex open-ended tasks.
- **Safety Built-In:** Refuses to tap payment buttons (`Pay`, `Buy`, `Transfer`, `Subscribe`) and keeps a Stop button in the notification shade & floating pearl.

---

## Quick Phone Setup

1. Install **`EarthAlexa-v1.3.0.apk`** (allow *Install unknown apps*).
2. Tap the top pills to enable **Control ON** (Accessibility) and **Mic ON**.
3. Set **Phone Settings → Apps → Earth Alexa → Battery → Unrestricted** so Android does not kill the background listener.
4. Tap **`⚡ Jarvis Background`** until it turns green (**`Jarvis ACTIVE`**).
5. Minimize the app and say **`"Hey Rockey"`** in any app!

---

## License

MIT License (preserving original OpenDive attribution in [`LICENSE`](LICENSE)).
