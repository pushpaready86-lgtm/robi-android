<p align="center">
  <img src="assets/earth_alexa_logo.png" width="140" alt="Earth Alexa Logo" />
</p>

# Earth Alexa v2.4.0 — Rockey's Offline Jarvis AI Phone Agent (Android)

**Earth Alexa (`com.rockey.earthalexa`)** is a free, fast, open-source Android voice & screen-control agent with a **Skydive-style dark OLED UI**, **custom glowing launcher logo**, **minimal auto-hiding popup pill (zero screen cursor)**, **hybrid Vosk + Google STT Telugu/Tanglish voice engine**, **Contacts calling**, **WhatsApp direct messaging**, and **auto-start on phone reboot**.

Based on [OpenDive](https://github.com/hiteshkumarnehra800-stack/opendive) (MIT License).

---

## Direct APK Download

**[Download EarthAlexa-v2.4.0.apk (74 MB)](https://github.com/pushpaready86-lgtm/robi-android/raw/main/releases/EarthAlexa-v2.4.0.apk)**

- **Version:** `v2.4.0` (`versionCode 17`)
- **Package ID:** `com.rockey.earthalexa`
- **Android Support:** Android 8.0+ (`minSdk 26`, `targetSdk 34`)
- **Offline Wake Engine:** `vosk-model-small-en-in-0.4` (bundled — zero beeps, zero cloud!)
- **Unit Tests:** **68/68 passed**

---

## What's New in v2.4.0

- **Custom Earth Alexa Logo** — launcher icon across all densities + inside the app header.
- **Crystal-Clear UI + `?` Features Guide** — tap `?` anytime to view every command in plain English/Tanglish; 4 tappable status pills (`Control`, `Popup`, `Mic`, `Contacts`).
- **Contacts Name Calling** — *"Amma ki call chey"*, *"call Ravi"*, *"రవి కి కాల్ చెయ్"* (`ACTION_DIAL`, safe).
- **WhatsApp Direct Messaging** — *"Ravi ki hi ani whatsapp pampu"*, *"send hello to 9876543210 on whatsapp"*.
- **Auto-Start on Phone Reboot (`BootReceiver`)** — restarts Jarvis automatically after reboot when enabled.
- **Native Telugu TTS Auto-Select** — switches TTS to `te-IN` automatically when speaking Telugu script.
- **Zero Cursor Dot** — minimal Dynamic-Island / Siri-style floating pill popup only.
- **Hybrid Voice (Vosk → Google STT)** — silent offline `"Hey Rockey"` wake word + high-accuracy Telugu/Tanglish command capture.
- **Instant Direct Intents** — Volume, Mute, Time, Date, Battery, YouTube search, Maps search, Alarm, Dialer.
- **1-Tap Gemini Free-Tier Preset** — tap `⚙` → Google Gemini → paste a free key from `aistudio.google.com/apikey`.

---

## Quick Phone Setup

1. Install **`EarthAlexa-v2.4.0.apk`** (allow *Install unknown apps*).
2. Tap the top status pills to enable **Control**, **Popup**, **Mic**, and **Contacts**.
3. Set **Phone Settings → Apps → Earth Alexa → Battery → Unrestricted**.
4. Tap **`⚡ Jarvis Background`** until it turns green (**`Jarvis ACTIVE`**).
5. Minimize the app and say **`"Hey Rockey"`** in any app — or tap **`?`** for all commands!

---

## License

MIT License (preserving original OpenDive attribution in [`LICENSE`](LICENSE)).
