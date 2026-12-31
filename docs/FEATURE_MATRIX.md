# AstraVoice feature implementation matrix

A proposed feature is not a working feature. Android is the only target until it is stable. CI compilation does not establish device functionality.

## Implemented in source; device validation still required
- [x] Typed wake phrases, Vosk offline recognizer, microphone diagnostics and sounds
- [x] Claude, ChatGPT and Gemini one-turn adapters; Android text-to-speech
- [x] CoffeeTalk local authenticated client, model discovery and voice routing (device integration remains experimental)
- [x] Encrypted API key storage and signed CI APK artifact workflow
- [x] GitHub Releases update checker endpoint correction (published release behavior not yet tested)
- [x] FeatureHub accessible from main dashboard: radio wavelength and Maidenhead calculations, local roast notes, deletion and privacy preference controls
- [x] Saved theme palette selection applied to dashboard at runtime (visual and accessibility validation pending)

## Conversation and AI
- [ ] Multi-turn context injection and encrypted searchable history
- [ ] Voice interruption, multilingual models, per-provider TTS voices and whisper mode
- [ ] AI Roundtable, debate, task-based routing, cost warnings and personas in live requests
- [ ] Supported Copilot integration (consumer voice API not established)

## Android experiences
- [ ] Bluetooth headset routing, reliable lock-screen listening and battery profiles
- [ ] Quick Settings tile, widget, share sheet, clipboard and notification pause/resume
- [ ] Wear OS and Android Auto integrations where platform rules permit
- [ ] Pip animations and polished full-app theme coverage

## Specialty tools
- [ ] Radio study aids and phonetic practice
- [ ] Highbridge/Meshtastic integration with explicit confirmation before transmitting
- [ ] Coffee roast timers, cupping, inventory and voice logging

## Quality gates
- [ ] CI green on this pull request and instrumented tests
- [ ] Security and accessibility review, device field tests on Galaxy S26 Ultra
- [ ] Fix any remaining 16 KB native library alignment warnings
- [ ] Signed release APK validated for in-place upgrades
