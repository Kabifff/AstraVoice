# ✦ AstraVoice

**Your little cosmic companion for hands-free AI conversations.**

![AstraVoice mascot](assets/astravoice-mascot.png)

> **Experimental Android alpha.** Builds are signed and tested on an Android 15 emulator. Real-phone behavior, such as a locked screen, Bluetooth microphones and battery use, still needs testing.

## What it does
- **Hands-free questions** to CoffeeTalk, Claude, ChatGPT and Gemini, each with its own wake phrase. Wake phrases are recognized on the phone with Vosk; no audio is uploaded or kept.
- **Spoken replies**, with Skip and Stop in the notification.
- **Conversations** that each assistant can follow, kept apart from one another. Saving them is optional and encrypted, with search, export, automatic deletion and incognito.
- **AI Roundtable**: one question to every assistant, with the answers side by side.
- **Pip** takes commands: "Hey Pip, ask everyone about black holes", "what time is it", "new conversation", "stop listening".
- **Private local AI** through [CoffeeTalk](https://github.com/Kabifff/CoffeeTalk), on the phone or on your computer over https.

**Limits:** Copilot has no supported way for other apps to talk to it, so it can't answer. Wake phrases need the listening notification to stay on, and Android can still stop the service. Listening doesn't start by itself after a restart.

## Set up
1. Install the APK. Signed builds are under **Actions**, in the newest run on `main`.
2. Download [vosk-model-small-en-us-0.15.zip](https://alphacephei.com/vosk/models) and import it on the Home tab. Don't unzip it.
3. On the Assistants tab, set up at least one:
   - **CoffeeTalk on this phone:** open CoffeeTalk, switch it to this phone and download a model there. In AstraVoice turn on **Speak replies here**, then **Test and find models**. No key is needed. Models on your computer are separate from those on the phone.
   - **CoffeeTalk on your computer:** use its https address from Tailscale or Cloudflare Tunnel, and a key from CoffeeTalk under Account, API keys.
   - **Claude, ChatGPT or Gemini:** save an API key, then pick a model. API use is billed separately from consumer subscriptions.
4. Tap **Start listening** and say a wake phrase followed by your question.

Never put API keys in issues or commits.

## Build
JDK 17 and Android SDK 36. The Gradle wrapper isn't included; CI uses Gradle 8.13: `gradle :app:testDebugUnitTest :app:assembleDebug`. The emulator tests are in `app/src/androidTest` and run on every pull request.

To run the CoffeeTalk tests against a real server, set `ASTRAVOICE_COFFEETALK_URL` (and `ASTRAVOICE_COFFEETALK_KEY`) before the unit tests.

See the [feature matrix](docs/FEATURE_MATRIX.md) for what is finished, tested and planned.

## License
GNU GPL v3.0, see [LICENSE](LICENSE). Third-party components and Vosk model downloads retain their respective licenses. Branding art was generated with Microsoft Copilot; verify its reuse terms before distributing or licensing it separately.

Visual in this file was generated with Microsoft Copilot.
