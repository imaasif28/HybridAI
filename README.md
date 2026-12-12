# HybridAI
 
**Your sensitive prompts never leave your phone.**
 
A privacy-aware AI assistant for Android that routes every request between **on-device AI** (Gemini Nano via ML Kit GenAI) and **cloud AI** (Firebase AI Logic), and shows you exactly where each one went.
 
## Screenshots

<p align="center">
  <img src="docs/screenshots/chat_screen.png" width="300" alt="HybridAI Chat Screen" />
  <img src="docs/screenshots/privacy_log_screen.png" width="300" alt="HybridAI Chat Screen" />
</p>
 
## Why
 
Most AI apps send everything to a server. HybridAI decides per request:
 
- Contains personal data (phone, email, Aadhaar, PAN, card numbers)? **Stays on-device. Always.**
- General or complex prompt? Goes to the cloud, **only if you allow it**.
- Cloud down or offline? Falls back to on-device when the request is safe to run there.
 
Every response carries a badge: **🔒 On-device** or **☁️ Cloud**.
 
## Features
 
- Automatic sensitivity detection (PII scan before any network call)
- Three privacy modes: `Private only`, `Auto`, `Cloud preferred`
- Per-response route badge and reason ("Contained a phone number")
- Privacy log: when, which route, why. **Prompt text is never stored.**
- Graceful handling of unsupported devices
- Firebase App Check + rate limiting on the cloud path
 
## How routing works
 
| Prompt contains PII | Mode | On-device available | Result |
|---|---|---|---|
| Yes | Any | Yes | 🔒 On-device |
| Yes | Any | No | ⛔ Blocked, never silently sent to cloud |
| No | Private only | Yes | 🔒 On-device |
| No | Private only | No | ⛔ Blocked, with explanation |
| No | Auto | Yes, and prompt is short | 🔒 On-device |
| No | Auto | No, or prompt is long | ☁️ Cloud (with consent) |
| No | Cloud preferred | Any | ☁️ Cloud, falls back to 🔒 on failure |
 
**Hard rule:** sensitive data has no path to the cloud. There is no fallback that bypasses it.
 
## Architecture
 
```
┌──────────── presentation ────────────┐
│  ChatScreen (Compose) ─ ChatViewModel │
└───────────────────┬───────────────────┘
                    │
┌───────────────────▼───────────────────┐
│ domain                                │
│  AiRouter ── SensitivityClassifier    │
│     │            PrivacyLog           │
│  AiProvider (interface)               │
└───────┬───────────────────┬───────────┘
        │                   │
┌───────▼────────┐  ┌───────▼────────────┐
│ OnDeviceProvider│  │ CloudProvider      │
│ ML Kit GenAI    │  │ Firebase AI Logic  │
└─────────────────┘  └────────────────────┘
        DataStore: privacy mode, consent
        Hilt: wires everything
```
 
Domain has no Android or SDK imports. Providers live in `data/`.
 
## Tech stack
 
Kotlin · Jetpack Compose · Hilt · DataStore · Coroutines/Flow · ML Kit GenAI · Firebase AI Logic · Firebase App Check
 
## Device support
 
| Device | Behaviour |
|---|---|
| Supports Gemini Nano via ML Kit GenAI | Full hybrid mode |
| Unsupported | Cloud-only for non-sensitive prompts; sensitive prompts are blocked with a clear message |
 
<!-- TODO: fill in tested devices matrix -->
 
## What leaves your device
 
Only prompts classified non-sensitive, only when the mode and your consent allow it, sent to Google via Firebase AI Logic. Nothing else. See Google's data handling terms for the model you configure.
 
## Setup
 
1. Clone the repo.
2. Create a Firebase project, add the Android app, and drop `google-services.json` into `app/`.
3. Enable **Firebase AI Logic** and **App Check** (Play Integrity) in the console.
4. Set a per-user quota / rate limit in the console.
5. Build and run on a device that supports ML Kit GenAI for the full hybrid experience.
 
## Roadmap
 
- [ ] ML-based sensitivity classifier (beyond regex)
- [ ] Per-category rules (health, finance)
- [ ] Export privacy log
- [ ] Benchmarks: latency and cost, on-device vs cloud
 
## Limitations (honest)
 
- Regex PII detection misses things. It reduces risk, not eliminates it.
- On-device model capability is narrower than cloud models.
- "Private only" mode on unsupported devices means no AI.
 
## License
 
TBD
 
