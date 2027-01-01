# AstraVoice feature matrix

"Emulator" means an automated test runs it on Android 15 in CI. "Unit" means the logic is tested without Android. Nothing here has been confirmed on a physical phone since version 0.3.0.

## Implemented

| Feature | Tested |
|---|---|
| English and Spanish wake phrases with real Vosk recognition, three sensitivity levels, clash warnings | Unit, emulator |
| Speech model download with a pinned checksum, per-language storage | Unit, emulator with the real site |
| Listening service: start, stop, restart, pause, recovery after a failed request | Emulator |
| Reopening a lost microphone | Unit for timing only |
| Battery saving by skipping silence | Unit, recordings, emulator. Battery use not measured |
| Reply modes: out loud, whisper, headphones only, on screen only | Unit for the rules |
| Interrupting a reply by voice, with headphones | Unit, emulator with simulated headphones |
| Bluetooth headset microphone | Not tested |
| CoffeeTalk on the phone: connection test, model list, chat | Unit, real server, emulator with a stand-in |
| CoffeeTalk on a computer over https | Unit for address and key rules only |
| Claude, ChatGPT and Gemini: conversation roles, key test, model list, token reports | Unit for formats; not against the live services |
| Conversation memory, encrypted history, search, export, retention, incognito | Unit, emulator |
| Private mode and monthly limits | Unit, emulator |
| AI Roundtable, comparison, debate | Unit; roundtable on the emulator with one assistant |
| Choosing an assistant for Pip's questions | Unit, emulator |
| Styles per assistant | Unit |
| Quick Settings tile, widget | Emulator for starting and layout; not placed on a home screen |
| Typed, shared and selected text | Emulator |
| Pip's moods, with reduced motion and screen reader text | Emulator |
| Update check, checksum, signing key and redirect checks | Unit, emulator; not against a published release |
| Signed release APK | CI on `main` |
| Publishing a release from a tag | Not run yet |
| 16 KB memory-page support in every native library | Checked in the APK |

## Needs a real phone
- [ ] Galaxy S26 Ultra: locked screen, battery use, calls and other apps taking the microphone
- [ ] Bluetooth headsets
- [ ] Installing an update over an existing version
- [ ] TalkBack, large text and contrast by a person

## Planned
- [ ] Screens and error messages in Spanish
- [ ] Choosing a voice for each assistant
- [ ] Wear OS

## Not possible for now
- **Norwegian:** no Norwegian Vosk model has been published.
- **Copilot:** no supported API for other apps.
- **Android Auto:** its app categories don't include general voice assistants.
- **Interrupting through the loudspeaker:** the reply drowns out the command. Measured with real recognition at echo levels from 12 dB below the voice to 6 dB above.

## Excluded at the owner's request
- Amateur radio calculators, study aids, band plans, APRS and phonetic practice
- Highbridge and Meshtastic integrations
- Coffee roast notes, timer, cupping, inventory and voice logging
