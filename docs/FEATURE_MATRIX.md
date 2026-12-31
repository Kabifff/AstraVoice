# AstraVoice feature implementation matrix

A proposed feature is not a working feature. Android is the only target until it is stable. Do not merge experimental code without CI and device checks.

## Working source / requires device validation
- [x] Typed wake phrases, Vosk offline recognizer, microphone diagnostics and sounds
- [x] Claude, ChatGPT and Gemini one-turn adapters; Android text-to-speech
- [x] CoffeeTalk local authenticated client, model discovery and voice routing (device integration remains experimental)
- [x] Encrypted API key storage, signed CI APK artifacts and GitHub Releases update checker source
- [x] Local radio wavelength and Maidenhead calculations
- [x] Local roast notes and privacy preference UI component (not wired into main screen yet)
- [x] Theme palette selection preference component (full runtime theme switching not wired yet)

## Conversation and AI
- [ ] Multi-turn context injection and encrypted searchable history
- [ ] Voice interruption, multilingual models, per-provider TTS voices and whisper mode
- [ ] AI Roundtable, debate, task-based routing, cost warnings and personas in live requests
- [ ] Supported Copilot integration (consumer voice API not established)

## Android experiences
- [ ] Bluetooth headset routing, reliable lock-screen listening and battery profiles
- [ ] Quick Settings tile, widget, share sheet, clipboard and notification pause/resume
- [ ] Wear OS and Android Auto integrations where platform rules permit
- [ ] Pip animations and complete runtime theme picker

## Specialty tools
- [ ] Wire radio calculators into the main UI, study aids and phonetic practice
- [ ] Highbridge/Meshtastic integration with explicit confirmation before transmitting
- [ ] Coffee roast timers, cupping, inventory and voice logging

## Quality gates
- [ ] CI green on each new pull request and instrumented tests
- [ ] Security and accessibility review, device field tests on Galaxy S26 Ultra
- [ ] Fix any remaining 16 KB native library alignment warnings
- [ ] Signed release APK validated for in-place upgrades
