# PaceBlock

An offline-first, zero-bloat programmable sequence and interval timer for Android. Built with **Kotlin**, **Jetpack Compose**, and **Material 3** (`minSdk = 26`, `targetSdk = 35`).

Pre-program a sequence once, tap to start, and run the entire session hands-free — no accounts, no cloud sync, no ads, and no fitness-tracking bloat.

> **Standalone Theme & Design System Reference:** Want to reuse the *Dune* palettes, shaders, taste decisions, and icon geometry in another app? See **[THEMES.md](THEMES.md)**.

---

## Core Features

- **Auto & Manual Timers:** Combine hands-free timed intervals, multi-step loops, descending circuits, and self-paced manual sets followed by fixed rest countdowns.
- **Radically Minimal UI:** Hairline-divided home list, distraction-free active timer with giant tabular numerals (`tnum`), tap-clock to pause, swipe to skip, and contextual rest nudges (`−15s` / `+15s`).
- **Foreground Service Only When Away:** Keeps sessions drift-free across rotation and backgrounding via `SystemClock.elapsedRealtime()`. No persistent notification while the app is open; promotes to a foreground service notification only when you leave the app or lock the screen, and clears automatically on return.
- **Synthesized Audio, Ducking & Optional TTS:** Zero-asset PCM tones generated in Kotlin (`AudioTrack`, `USAGE_MEDIA`) with transient audio focus ducking so background music lowers briefly without pausing, distinct haptic patterns, and optional on-device `TextToSpeech` cues.
- **Keep Screen On Toggle:** Automatically keeps the display awake during active sessions with a one-tap toggle when you prefer to lock or pocket the phone.
- **Fully Offline Persistence:** Custom timers, edits to built-in presets, reset-to-default templates, progression variants, and theme preferences are stored locally via Jetpack DataStore and Kotlinx Serialization.
- **Diagnostics Tab:** Built-in telemetry view with live FPS, shader mode, tick drift, battery, and memory stats, a persistent local event & crash log, recent run summaries, and one-tap Copy/Share JSON export.

---

## Visual Themes

PaceBlock features two cinematic, restrained visual worlds inspired by *Dune*, each calibrated for both Light and Dark polarities (plus `Auto` to follow the system setting):

| Theme | Polarity | Look & Atmosphere |
| :--- | :--- | :--- |
| **Desert Horizon** | Light (*Arrakis Day*) | Warm sunlit parchment sky, 3 velvety morphing dune ranges, rising sun, 340 `1×1px` spice specks |
| **Desert Horizon** | Dark (*Arrakis Dusk*) | Deep umber dusk sky, amber horizon glow, cream typography, vermilion spice accent |
| **Giedi Prime** | Dark (*Black Sun*) | Liquid-ink fluid marbling, 5-tier brutalist rounded-triangle colosseum, sunken pitch-black clock pit |
| **Giedi Prime** | Light (*Infrared Light*) | Bone-chalk sky swept by obsidian ink plumes, sculpted basalt arena, high-contrast dark pit |

Procedural shaders run via Android 13+ AGSL (`RuntimeShader`) with lightweight Compose `Canvas` fallbacks on API 26–32.

- Full reusable design, palette, shader, particle, SDF, and porting spec: **[THEMES.md](THEMES.md)**
- Complete product & engine architecture spec: **[SPEC.md](SPEC.md)**

---

## Build & Test

Run all pure-Kotlin unit tests and assemble the debug APK:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows PowerShell:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

---

## Project Layout

```text
app/src/main/java/com/paceblock/app/
├── data/       # Presets, DataStore repository, serialization store logic
├── engine/     # Pure-Kotlin drift-proof TimerEngine & TimelineFlattener
├── model/      # Immutable sequence, block, timer state & theme models
├── platform/   # TimerService, session holder, PCM ToneSynthesizer, audio/TTS
└── ui/
    ├── aura/   # Minimal reusable UI controls
    ├── dune/   # AGSL/Canvas theme backgrounds, spice & colosseum overlays, icons
    ├── editor/ # Unified Auto/Manual timer editor sheet
    ├── home/   # Hairline-divided home launcher & guide sheet
    ├── theme/  # DunePalette, Typography (Instrument Serif + tnum), formatters
    └── timer/  # Active session screen & options sheet
```
