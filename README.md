# ✦ AstraVoice

**Your little cosmic companion for hands-free AI conversations.**

![AstraVoice mascot](assets/astravoice-mascot.png)

> **Experimental Android alpha. Not yet compiled or device-tested.** Do not treat this as a production release.

## Features in source
- Native Android, Kotlin and Jetpack Compose with midnight-indigo, cosmic-violet and cyan theme.
- Four editable wake phrases for Claude, Copilot, Gemini and ChatGPT.
- Vosk offline streaming recognition, using a separately imported language model.
- Microphone foreground service with a persistent notification and Stop action.
- One-turn text API requests to Claude, OpenAI and Gemini, with Android Text-to-Speech playback.
- API keys encrypted at rest using Android Keystore AES-GCM; no secrets checked into Git.

**Limitations:** Copilot is wake-phrase configuration only, without a supported consumer API integration. No multi-turn history, robust low-power keyword spotting, tested lock-screen reliability, automatic reboot start, or production-grade credential architecture. Speech recognition accuracy for arbitrary phrases varies. The Android service may be stopped by the OS. Voice questions leave the device when sent to the selected provider.

## Build and run
1. Open this repository in Android Studio with JDK 17 and Android SDK 36. Sync Gradle. The Gradle wrapper is not included; CI uses Gradle 8.13.
2. Download a compatible small Vosk model ZIP, such as `vosk-model-small-en-us-0.15.zip`, from https://alphacephei.com/vosk/models . Do not extract it.
3. Run the app on an Android phone. Tap **Import Vosk model ZIP** and select the downloaded ZIP. Wait for the status message.
4. Configure a wake phrase and a supported model ID and API key for Claude, ChatGPT, or Gemini. Tap **Save key**.
5. Tap **Start listening** while the app is visible, grant microphone access, and say the wake phrase followed by a question. Use **Stop listening** or the notification Stop action to end the session.

API access may be billed separately from consumer subscriptions. Never submit API keys in issues or commits.

See [the detailed feature matrix](docs/FEATURE_MATRIX.md) for implemented source, scaffolds, and unfinished features.

## Roadmap
- [ ] Compile and fix CI/build errors, verify Galaxy S26 Ultra operation
- [ ] Test microphone lifecycle, locked screen, battery consumption and audio focus
- [ ] Improve arbitrary-phrase detection and false-positive controls
- [ ] Add conversational context, interruption and streaming responses
- [ ] Investigate supported Microsoft integration without misrepresenting consumer Copilot
- [ ] Add tests, accessibility and release signing

## License
GNU GPL v3.0, see [LICENSE](LICENSE). Third-party components and Vosk model downloads retain their respective licenses. Branding art was generated with Microsoft Copilot; verify its reuse terms before distributing or licensing it separately.

Visual in this file was generated with Microsoft Copilot.
