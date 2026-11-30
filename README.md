# JARVIS Assistant

An advanced Android AI assistant with voice control, powered by **Google Gemini** and **ElevenLabs** multilingual TTS.

## Features

- **Voice command** in Bangla, Hindi, and English via Android SpeechRecognizer
- **Gemini AI brain** with auto-model discovery and 503/429 fallback across models
- **ElevenLabs multilingual TTS** (`eleven_multilingual_v2`) with Android TTS fallback
- **Phone control** via AccessibilityService — open apps, make calls, flashlight, scroll, click, home/back
- **Cinematic Arc-Reactor UI** — Jetpack Compose dark glassmorphism with animated 3-ring HUD orb and audio-reactive waveforms

## Getting Started

### Prerequisites

- Android Studio Ladybug+ (or IntelliJ with Android plugin)
- JDK 17
- Gradle 8.9+

### Build locally

```bash
# Clone the repo
git clone https://github.com/zeehadhaque/jarvis-assistant.git
cd jarvis-assistant

# Build debug APK (uses system Gradle or Android Studio)
gradle assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

### Build via GitHub Actions

1. Push to `main` branch (or use **Actions → Build Jarvis APK → Run workflow**)
2. After the build completes, download `JarvisAssistant-APK` from the workflow's **Artifacts** section

### Setup on device

1. Install the APK
2. Open JARVIS → **Settings** → paste your **Google AI Studio API Key**
3. *(Optional)* Paste your **ElevenLabs API Key** for premium multilingual voice
4. Grant **Microphone** and **Phone** permissions when prompted
5. Enable **JARVIS Phone Control** in **Settings → Accessibility**
6. Tap the Arc Core or mic button and speak!

## Project Structure

```
app/src/main/java/com/jarvis/assistant/
├── ai/                  # Gemini brain + auto-model resolver
├── data/                # SharedPreferences storage
├── service/             # AccessibilityService + phone action executor
├── ui/                  # Compose screens, ViewModel, theme
│   ├── components/      # JarvisOrb, GlassCards, animated chips
│   └── theme/           # Dark glassmorphism color palette
├── voice/               # VoiceInputManager, ElevenLabsTTS, SpeechOutputManager
└── MainActivity.kt
```

## Tech Stack

| Component | Library |
|---|---|
| UI | Jetpack Compose + Material 3 |
| AI | Google Generative Language API (Gemini) |
| Voice TTS | ElevenLabs REST API + Android TextToSpeech |
| Voice STT | Android SpeechRecognizer |
| Audio playback | Media3 ExoPlayer |
| Networking | OkHttp 4 |
| Phone control | Android AccessibilityService |

## License

This project is provided as-is for personal and educational use.
