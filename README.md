# ✦ AstraVoice

**Your little cosmic companion for hands-free AI conversations.**

![AstraVoice mascot](assets/astravoice-mascot.png)

> **Experimental Android alpha.** Builds are signed and tested on an Android 15 emulator. Real-phone behavior, such as a locked screen, Bluetooth microphones and battery use, still needs testing.

## What it does
- **Hands-free questions** to CoffeeTalk, Claude, ChatGPT and Gemini, each with its own wake phrase, in **English or Spanish**. Wake phrases are recognized on the phone with Vosk; no audio is uploaded or kept.
- **Pip** answers to "Hey Pip": ask anything and Pip picks an assistant, or say "ask everyone about black holes", "compare the answers", "debate remote work", "whisper mode", "new conversation" or "stop listening".
- **AI Roundtable and debates** with a fixed number of requests, shown before they start.
- **Private when you want it:** local AI through [CoffeeTalk](https://github.com/Kabifff/CoffeeTalk), a private mode that blocks every other assistant, incognito, and optional encrypted history that never leaves the phone.
- **Costs under control:** questions and tokens per assistant, with monthly limits. You enter the prices; AstraVoice doesn't guess them.
- **Fits into Android:** Quick Settings tile, widget, pause and resume, text shared from other apps, Bluetooth headset microphone, battery saving.

**Limits:** Copilot has no supported way for other apps to talk to it, so it can't answer. Norwegian isn't available because Vosk has no Norwegian model. Android can still stop the listening service, and listening doesn't start by itself after a restart. The app's screens are in English.

## Set up
1. Install the newest APK from **Releases**. Until one is published, signed builds are under **Actions**, in the newest run on `main`.
2. On the Home tab, download the speech model for your language. It's about 40 MB and works offline.
3. On the Assistants tab, set up at least one:
   - **CoffeeTalk on this phone:** open CoffeeTalk, switch it to this phone and download a model there. In AstraVoice turn on **Speak replies here**, then **Test and find models**. No key is needed. Models on your computer are separate from those on the phone.
   - **CoffeeTalk on your computer:** use its https address from Tailscale or Cloudflare Tunnel, and a key from CoffeeTalk under Account, API keys.
   - **Claude, ChatGPT or Gemini:** save an API key, then pick a model. API use is billed separately from consumer subscriptions.
4. Tap **Start listening** and say a wake phrase followed by your question.

Never put API keys in issues or commits.

## Publish a release
Set `versionName` in `app/build.gradle.kts`, merge to `main`, then publish a release on GitHub with a matching new tag such as `v0.4.0-alpha`, or push that tag. CI builds and signs the APK and attaches it in a few minutes. Then the app's update check finds it.

## Build
JDK 17 and Android SDK 36. The Gradle wrapper isn't included; CI uses Gradle 8.13: `gradle :app:testDebugUnitTest :app:assembleDebug`. The emulator tests are in `app/src/androidTest` and run on every pull request.

To run the CoffeeTalk tests against a real server, set `ASTRAVOICE_COFFEETALK_URL` (and `ASTRAVOICE_COFFEETALK_KEY`) before the unit tests.

See the [feature matrix](docs/FEATURE_MATRIX.md) for what is finished, tested and planned.

## License
GNU GPL v3.0, see [LICENSE](LICENSE). Third-party components and Vosk model downloads retain their respective licenses. Branding art was generated with Microsoft Copilot; verify its reuse terms before distributing or licensing it separately.

Visual in this file was generated with Microsoft Copilot.
