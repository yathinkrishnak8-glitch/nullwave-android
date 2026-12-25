# NULLWAVE (Android arm64-v8a) — v0.3.0

Offline-first Android (`arm64-v8a`) character & voice companion built in Kotlin + Jetpack Compose with a pure `#000000` AMOLED chat UI, Gemini-inspired inverted tonal depth sheets (`#151619` backdrop + `#0B0C0E` `26dp` cards), and bundled offline typography (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`).

## What's New in v0.3.0
- **Fixed AMOLED Header Contrast**: Explicit `TextPrimary` content color across top bar, model selector, and empty states.
- **Top-Left LLM Model Selector (`LFM2.5-1.2B ⌄`)**: Quick dropdown showing active `LFM2.5-1.2B`, disabled Experimental models (`Qwen2.5-1.5B`, `SmolLM2-1.7B`), and a shortcut to **Models & Audio Weights**.
- **Auto-Voice Replies + Quick Mute Toggle**: Every AI reply speaks automatically when enabled; tap the lit speaker toggle right beside Send to mute/stop speech immediately.
- **`/drift` Slash Command & Live Interruption**: Type `/` for the command menu (`/drift`, `/stop`, `/voice`, `/clear`) or tap the Voice/Drift orb when input is empty. Drift autonomously sends engaging character-voiced beats while letting you type and interrupt anytime.
- **Editable Character Profile Photos**: Upload a circular profile image from your gallery (auto-cropped & saved locally at `256x256`) or reset to initials in the Character Editor.
- **Voice & Sound Library**: Zero-MB procedural `AudioTrack` ambient soundbeds (`Silent`, `Soft Rain`, `Warm Brown`, `Night Hum`) + 8 Pocket TTS voice presets with one-tap preview & assignment + custom `.wav` voice samples with speaker permission confirmation.
- **Adjustable Audio Model Weights (`18M` / `100M`)**: Download, import, export, move out, or switch between pinned SHA-256-verified **Pocket TTS 18M** (`107 MB` / ~190 MB RAM) and **Pocket TTS 100M** (`225 MB` / ~419 MB RAM).
- **Multi-Harmonic AMOLED Visualizer**: Radial indigo-violet bloom, 4 layered harmonic ribbons, and center vocal cadence micro-bars reacting across Idle, Drift, Streaming, and Speaking states.

## Pinned Official Models (Downloaded Inside App)
| Model | Artifact | Size | SHA-256 |
| --- | --- | --- | --- |
| **LFM2.5-1.2B-Instruct (Q4_K_M)** | `LFM2.5-1.2B-Instruct-Q4_K_M.gguf` | 697.0 MiB | `b1b3de114215d9507409a662a501a631095a479a419584e8a2ded6304b19b4f5` |
| **Pocket TTS 18M (Fast)** | `pocket_tts_english_18m_2026-10.safetensors` + `tokenizer.model` | 106.6 MiB | `599329dcea2f2a8d17b575e1c6e11b78822453c9073040d55c26faadf4883188` |
| **Pocket TTS 100M (Studio)** | `tts_b6369a24.safetensors` + `tokenizer.model` | 224.8 MiB | `58aa704a88faad35f22c34ea1cb55c4c5629de8b8e035c6e4936e2673dc07617` |

## Build & Test
```bash
./gradlew testDebugUnitTest assembleDebug
```
GitHub Actions workflow (`.github/workflows/android-apk.yml`) is included for automated ARM64 NDK (`llama.cpp` JNI) builds once pushed to a private repository.

## Untested in Sandbox
- On-device ARM64 NDK `llama.cpp` token generation (`libnullwave_llama.so` compiles via GitHub Actions NDK build when `llama.cpp` submodule is present; sandbox APK runs full UI, Room DB, SAF model/avatar/voice import-export, `/drift` loop, procedural `AudioTrack` soundbeds, and Android TTS voice engine).
- Real-device microphone/speaker acoustics and Android 14+ gallery picker permissions.
