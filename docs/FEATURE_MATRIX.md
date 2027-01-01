# AstraVoice feature matrix

"Emulator" means an automated test runs it on Android 15 in CI. "Unit" means the logic is tested without Android. Nothing here has been confirmed on a physical phone since version 0.3.0.

## Working

| Feature | Tested |
|---|---|
| Wake phrases with real Vosk recognition, three sensitivity levels, clash warnings | Unit, emulator |
| Listening service: start, stop, restart, recovery after a failed request | Emulator |
| Reopening a lost microphone | Unit for timing only |
| Spoken replies that always return to listening, Skip and Cancel | Emulator |
| CoffeeTalk on the phone: connection test, model list, chat | Unit, real server, emulator with a stand-in |
| CoffeeTalk on a computer over https | Unit for address and key rules only |
| Claude, ChatGPT and Gemini with separate conversation roles, key test, model list | Unit for formats; not against the live services |
| Conversation memory per assistant, adjustable or off | Unit, emulator |
| Encrypted saved conversations, search, export, retention, incognito | Unit, emulator |
| AI Roundtable by voice and on screen | Unit, emulator with one assistant |
| Pip commands | Unit with real Vosk output, emulator |
| Encrypted API keys | Emulator |
| Signed release APK | CI on `main` |
| 16 KB memory-page support in every native library | Checked in the APK |

## Needs a real phone
- [ ] Galaxy S26 Ultra: locked screen, battery use, calls and other apps taking the microphone
- [ ] Bluetooth headset microphones
- [ ] Installing an update over an existing version

## Planned
- [ ] Interrupting a reply by voice
- [ ] Choosing a voice for each assistant, whisper mode, other languages
- [ ] Debate mode and choosing an assistant by task
- [ ] Usage and cost totals
- [ ] Quick Settings tile, widget, share sheet
- [ ] Pip animations
- [ ] Wear OS, and Android Auto where its rules allow
- [ ] Published GitHub releases, which the in-app update check needs
- [ ] Copilot, if Microsoft offers a supported API

## Excluded at the owner's request
- Amateur radio calculators, study aids, band plans, APRS and phonetic practice
- Highbridge and Meshtastic integrations
- Coffee roast notes, timer, cupping, inventory and voice logging
