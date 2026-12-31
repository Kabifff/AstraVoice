# AstraVoice feature implementation matrix

A proposed feature is not a working feature. Android is the only target until it is stable. CI compilation does not establish device functionality.

## Implemented in source; device validation still required
- [x] Typed per-provider wake phrases, Vosk offline recognition, microphone diagnostics and sound cues
- [x] Claude, ChatGPT and Gemini one-turn adapters; Android text-to-speech
- [x] CoffeeTalk authenticated on-phone AI client, model discovery and voice routing (experimental)
- [x] Android Keystore API key storage and signed CI APK artifact workflow
- [x] GitHub Releases update checker endpoint correction (release behavior unverified)
- [x] Dashboard radio wavelength and Maidenhead calculations
- [x] Local coffee roast notes and delete controls
- [x] Runtime theme palette selection and saved preference (device accessibility validation pending)
- [x] Privacy disclosure panel (full privacy dashboard not implemented)

## Voice and conversations
- [ ] Multi-turn context injection and encrypted searchable conversation history
- [ ] Voice barge-in/interruption, wake sensitivity and multilingual offline models
- [ ] Per-provider TTS voice selection and whisper mode
- [ ] Reliable locked-screen operation and battery profiles

## AI orchestration
- [ ] AI Roundtable and cross-provider context handoff
- [ ] Debate mode with limits, comparison interface and task-based smart routing
- [ ] Personas in live requests and usage/cost metering with warnings
- [ ] Supported consumer Copilot API integration if available

## Android experiences
- [ ] Bluetooth headset/microphone routing
- [ ] Lock-screen conversation UI and notification pause/resume
- [ ] Quick Settings tile, widget, share sheet and clipboard integration
- [ ] Wear OS companion and Android Auto where platform rules permit
- [ ] Pip state animations and polished full-app theme coverage

## Privacy
- [ ] Actual privacy dashboard linked to events
- [ ] Encrypted persistent history, search, export, deletion and real incognito mode
- [ ] Offline-only command handling and provider data disclosures

## Specialty tools
- [ ] Amateur radio study aids, current band-plan references and APRS help (excluding phonetic alphabet practice)
- [ ] Highbridge/Meshtastic read/compose with explicit confirmation before transmitting
- [ ] Coffee cupping, inventory and voice logging (excluding roast timer)

## Quality gates
- [ ] Android CI and instrumented tests, accessibility and security audit
- [ ] Galaxy S26 Ultra field tests, including Bluetooth and battery behavior
- [ ] Resolve any 16 KB native-library alignment issues
- [ ] Signed release APK and in-place upgrade validation

## Removed at user request
- [x] Phonetic alphabet feature removed
- [x] Coffee roast timer removed
