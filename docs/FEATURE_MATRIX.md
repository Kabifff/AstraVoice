# AstraVoice feature implementation matrix

This is an honest engineering tracker. **A proposed feature is not a working feature.** The initial alpha is not build/device validated.

## Core foundation
- [x] Typed per-provider wake phrases and offline Vosk recognition source (needs device testing)
- [x] One-turn Claude/OpenAI/Gemini text adapters and Android TTS source (needs API testing)
- [x] Android Keystore key encryption source (needs security testing)
- [ ] Consumer Copilot API integration (no supported equivalent confirmed)
- [ ] Reliable continuous locked-screen operation, battery benchmarking, headset routing

## Smarter conversation
- [x] In-memory bounded conversation context *data model only*
- [x] Pure Pip command parser: stop, time, ask provider, switch, roundtable *not wired to speech service*
- [ ] Continuous conversation and context injection into provider APIs
- [ ] Voice barge-in / interruption, wake sensitivity controls, multilingual model selection
- [ ] Per-provider TTS voice and whisper mode

## Multi-AI
- [x] Persona presets *data model only*
- [ ] Cross-provider context handoff, roundtable request orchestration and comparison UI
- [ ] Debate mode with cost/round limits, task-based smart routing

## Android integrations
- [ ] Lock-screen conversation UI, Bluetooth headset routing, Android Auto (policy-dependent)
- [ ] Wear OS companion, Quick Settings tile, widget, notification pause/resume
- [ ] Share sheet, clipboard integration, battery profiles

## Privacy
- [x] Privacy dashboard state model *not connected to real events*
- [x] In-memory conversation buffer with clear operation
- [x] Token cost estimate function with user-supplied rates
- [ ] Actual privacy dashboard, encrypted persistent searchable history, export/delete/incognito UX
- [ ] Offline-only command handling in service, provider usage metering and warnings

## Pip and themes
- [x] Cosmic UI colors and generated mascot asset
- [x] Theme palette definitions for Cosmic, Coffee Shop, Radio Shack, Minimal and OLED Black *not selectable yet*
- [ ] Pip state animations and theme picker

## Specialty extensions
- [x] Offline wavelength/frequency and Maidenhead grid calculations *not wired to UI*
- [x] Radio and coffee persona prompt presets *not wired to AI*
- [ ] Amateur radio study and band-plan references, phonetic practice, APRS help
- [ ] Highbridge/Meshtastic read/compose with explicit confirmation before transmitting
- [ ] Coffee roast notes, cupping, inventory and voice logging

## Quality gates
- [ ] Android CI green, instrumented tests, accessibility audit, security review
- [ ] Galaxy S26 Ultra field tests, reproducible release APK
