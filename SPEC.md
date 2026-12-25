# PaceBlock — Product & Technical Specification

> **Name:** PaceBlock  
> **Type:** Zero-Bloat, Offline-First Programmable Sequence & Interval Timer (Native Android)  
> **Status:** v1.0 (Scope Locked)

---

## 1. Vision & Product Identity

**PaceBlock** is strictly a **general-purpose programmable sequence and interval timer** — **only a timer**, never a fitness tracker or workout logger. It works for anything paced in blocks: bodyweight AMRAPs, conditioning circuits, study and Pomodoro sprints, focus blocks, habits, or self-paced tasks followed by fixed breaks.

### Core Promise
- Pre-program a sequence once, tap once, and run the entire plan **hands-free with zero micromanagement**.
- Zero accounts, zero cloud sync, zero ads, and full offline reliability.
- Readable from across a yoga mat or desk (2–3 meters away) and operable without breaking focus.

### General-Purpose Terminology
Core data models and UI labels stay domain-neutral so every feature works for any paced activity:
- **Sequence** — a saved, runnable plan containing one or more ordered blocks.
- **Block** — a group of timed or manual intervals inside a sequence (mixable within one session).
- **Work / Active** — the action phase of a step.
- **Rest / Pause** — the fixed break countdown following a step or round.
- **Cue Note** — a short optional hint shown during the preceding break and active step (e.g., *"Switch legs at 30s"*, *"Stand up and stretch"*).

---

## 2. Unified Sequence Engine & Block Types

A **Sequence** is an ordered list of **Blocks** plus top-level settings:
- `Prep` countdown (optional, e.g., `5–10s` `"Get Ready"` buffer before auto-timed phases start)
- Default `TTS` voice toggle (on/off)
- `Section` placement (`Primary` or `Focus / Custom`)
- `Pinned to Home` flag

### Mixable Block Types
A single Sequence can freely combine all three block types in one continuous session:

| Block Type | Trigger Behavior | Behavior & Options |
| :--- | :--- | :--- |
| **1. Timed Interval / Multi-Step Loop** | 100% hands-free auto-advance | Repeats either a single `Work / Rest` pair (e.g., `1m / 30s × 10`) or an ordered list of named steps (each with `Work`, `Rest`, optional `Cue Note`, and optional `Halfway Chime`) across `N` rounds with an optional between-round rest. Supports optional selectable progression variants (e.g., `W1–W4`, remembered per sequence). |
| **2. Descending Circuit** | 100% hands-free auto-advance | Cycles an ordered list of `N` named steps across decreasing round durations (e.g., `60s → 45s → 30s`) with a `5–10s` transition buffer (`UP NEXT: <Step>`) and per-step optional halfway chime (e.g., `30s / 22s / 15s` for unilateral switches). |
| **3. Manual → Timed Rest** | Self-paced work, hands-free rest | Runs `N` sets where the active phase has no fixed countdown (displays step name, `Set X of Y`, optional cue note, and subtle count-up elapsed time). Tapping the giant bottom-half `"DONE"` zone ends the set and immediately starts the fixed rest countdown. When rest hits `0:00`, it chimes and **auto-advances** straight into the next set or block with zero extra taps. |

### Rule of Zero Micromanagement
- **Every timed phase auto-advances at `0:00`.** You never have to tap `"Start"` for the next interval or round.
- Even after a **Manual → Timed Rest** block's rest hits `0:00`, it immediately enters the next set or block without requiring an extra tap.
- **Cue Notes** appear during the preceding rest/transition buffer (so you can prepare during the break) and remain visible as a subtle subtitle during the active step.

---

## 3. In-Session UX, Controls & Visual Design

### Dark-First, Distance-Readable States (Portrait + Landscape)
Full-screen background state washes eliminate squinting from across a room:
- **Active / Work:** Deep Charcoal with Crimson accent/wash
- **Rest / Pause:** Deep Emerald wash
- **Prep / Transition / Halfway Pulse:** Warm Amber wash

Typography uses giant tabular monospace countdown digits (`tnum`) legible from 2–3 meters. Layouts adapt cleanly to both **Portrait** (handheld / desk) and **Landscape** (propped across a mat or under a monitor).

### Controls & Ergonomics
- **Primary Zone (Bottom Half):**
  - During **Manual** phases: giant `"SET DONE"` / `"NEXT"` tap zone covering the bottom half of the screen for fat-finger, no-look taps.
  - During **Rest** phases: prominent `+15s` and `−15s` nudge buttons. Nudges apply to the **current rest only** and never modify the saved sequence. `−15s` clamps cleanly to `0:00` and advances immediately.
- **Safe Top Utility Bar** (physically separated from the primary tap zone to prevent accidental presses):
  - `Pause / Resume`
  - `Previous / Undo` (recovers accidental tap or skips back a step)
  - `Skip / End Rest Early`
  - `Audio / TTS / Mute` toggle
  - `Keep Screen On` toggle
  - `Exit`
- **Safety Guards:** Active sessions guard both the Android system Back gesture/button and the `Exit` control with a confirmation dialog (`End session?`).
- **Optional Prep Countdown:** Configurable `5–10s` `"Get Ready"` countdown before auto-timed sequences so you can set the phone down before round 1 starts.
- **Session Complete Screen:** Clean summary showing the Sequence name, total elapsed time, blocks/rounds completed, and a single `"Done"` button returning to Home.

---

## 4. Home Launcher, Built-In Starter Presets & Custom Editor

### Home Layout
- **Primary Launcher (1–2 taps):** Pinned quick-start sequences (built-in movement presets plus any user-pinned custom sequences).
- **Focus & Custom Section** (separate tab or section below so the primary launcher stays clean): Starter focus/study presets, all saved custom sequences, plus **`Quick Interval`** and **`+ New Sequence`** entry points.

### Built-In Starter Presets
All built-in presets are **editable in place**, with **`Duplicate`** and **`Reset to Default`** actions.

#### Primary Launcher
1. **Full-Body Bodyweight AMRAP** *(No-Equipment, Timed Multi-Step Loop)* — `5s` prep, 3 rounds (`1:00` work to failure / `0:30` rest per step, `1:00` rest between rounds):
   - `Push-Ups` (`1:00` / `0:30`) — *"Chest to floor; drop to knees to keep moving"*
   - `Bodyweight Squats` (`1:00` / `0:30`) — *"Full depth, steady pace"*
   - `Reverse Lunges` (`1:00` / `0:30`, halfway chime ON) — *"Switch legs at 30s"*
   - `Plank / Shoulder Taps` (`1:00` / `0:30`) — *"Brace core, keep hips square"*
   - `Mountain Climbers / Burpees` (`1:00` / `0:30`) — *"Empty the tank"*
2. **Descending Bodyweight Circuit** *(No-Equipment, Descending Circuit)* — `5s` prep, 3 rounds (`60s → 45s → 30s`, `10s` transition buffer):
   - `Air Squats`
   - `Push-Ups`
   - `Split Squats / Lunges` *(halfway chime ON)*
   - `Hollow Hold / Plank`
3. **Cardio Interval Ramp** *(Interval Ramp with W1–W4 Selector, remembers last selected week)* — `5s` prep:
   - `W1`: `30s` work / `30s` rest × `10`
   - `W2`: `45s` work / `30s` rest × `10`
   - `W3`: `60s` work / `30s` rest × `10`
   - `W4`: `2:30` continuous (configurable `2–3m`) × `3` / `1:00` rest
4. **Self-Paced Sets + Fixed Rest** *(Manual → Timed Rest Template)* — 3 starter blocks (`3 × 3:00` rest, `3 × 1:30` rest, `3 × 1:00` rest), ready to edit or duplicate for any self-paced task.

#### Focus & Custom Section
5. **Focus Sprint (`1m / 30s`)** — `1:00` work / `0:30` pause × `10` rounds.
6. **Pomodoro Classic (`25m / 5m`)** — `25:00` work / `5:00` break × `4` rounds.
7. **Deep Work (`50m / 10m`)** — `50:00` work / `10:00` break × `2` rounds.

### Custom Sequence Creation & Editing
- **Quick Interval Creator:** 5-second setup (`Work`, `Rest`, `Rounds`, optional `Prep`) with immediate **`Start Now`** or **`Save`** (name + pin toggle).
- **Full Block Sequence Builder:**
  - Create or edit any Sequence (`name`, `section`, `pin-to-Home`, `prep duration`, default `TTS` toggle).
  - Add, edit, duplicate, reorder, and delete blocks of any of the three block types.
  - Configure per-step names, work/rest durations, cue notes, and halfway chime toggles.
  - Deleting a sequence requires a confirmation dialog.

---

## 5. Technical Blueprint (Native Android)

- **Stack:** Kotlin + Jetpack Compose + Material 3 (dark-first), `minSdk = 26` (Android 8.0+), `targetSdk = 35`.
- **Drift-Proof Timing Engine:** Pure-Kotlin immutable state machine anchored to `SystemClock.elapsedRealtime()` deltas (never accumulated `delay()` ticks). Immune to CPU throttling, screen rotation, and wall-clock changes.

### Service & Notification Lifecycle ("Show Only When Away")
- Active timer state lives in an app-scoped engine / bound `TimerService` so configuration changes (Portrait ↔ Landscape) never interrupt a running session.
- **App visible in foreground:** No persistent notification is shown.
- **User leaves the app or locks the screen during an active session:** Promotes cleanly to an Android **Foreground Service** (initiated safely before background execution restrictions take effect on Android 12–15+), displaying the current phase, live countdown, and quick actions (`Pause / Resume`, plus `Done` during manual phases).
- **User returns to PaceBlock:** Automatically demotes and removes the notification (`stopForeground(STOP_FOREGROUND_REMOVE)`).
- **Notification Permission (Android 13+):** Handles `POST_NOTIFICATIONS` denial gracefully — the in-app timer remains fully functional.

### Screen Awake Control
- `FLAG_KEEP_SCREEN_ON` is enabled automatically while a session is active.
- A 1-tap toggle in the top utility bar lets the screen sleep (e.g., for study sprints or pocketed sessions) while the Foreground Service keeps firing audio and haptic cues.

### Audio, TTS, Music Ducking & Haptics
- **Synthesized PCM Tones:** Generated directly in Kotlin and played via `AudioTrack` (`USAGE_MEDIA`, `CONTENT_TYPE_SONIFICATION`) — zero external audio files, zero buffering lag, full offline support. Distinct cues for `3-2-1` countdown pips, halfway double-chirp, Go chime, Rest chime, and Complete fanfare.
- **Optional On-Device Voice (Android `TextToSpeech`):** Toggleable per sequence and in-session (off by default). Announces `"Go"`, `"Rest"`, `"Halfway"`, step names, and cue notes.
- **Media Stream + Transient Ducking:** Plays on `STREAM_MUSIC` (`USAGE_MEDIA`) so cues still fire when the phone ringer is on silent or vibrate. Requests transient ducking focus (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`) per cue so background music apps (e.g., Spotify, YouTube Music) briefly lower volume and **never pause**, abandoning audio focus immediately after each cue finishes.
- **Haptics:** Distinct `VibrationEffect` patterns paired with phase transitions so cues are noticeable even when muted or pocketed.

### Local Persistence
- Offline-first on-device storage (Room or Kotlinx Serialization JSON + Jetpack DataStore Preferences) persisting:
  - Custom sequences and user edits to built-in presets
  - Immutable default preset templates (supporting `Reset to Default`)
  - Last-selected progression variant per sequence (e.g., `W1–W4`)
  - Audio, TTS, and wake-lock preferences

---

## 6. Delivery Scope, Non-Goals & Verification

### V1 (Ship First)
Everything specified in Sections 1–5: unified sequence engine with all 3 mixable block types, distance-readable Portrait/Landscape active UI, Foreground Service ("show only when away"), Wake Lock toggle, synthesized PCM tones + optional TTS + music ducking + haptics, 7 starter presets (editable with duplicate/reset), Quick Interval creator, Full Block Sequence Builder, and local persistence.

### V2 (Optional Future — Pure-Timer Utilities Only)
- JSON export/import to back up or share sequences
- Android Home Screen quick-launch widgets
- Custom tone packs

### Explicit Non-Goals (Out of Scope)
- Weight, rep, or set logging
- Progressive overload recommendations or tracking
- Workout history or streak calendars
- User accounts, login, or cloud sync
- Analytics or advertisements

### V1 Verification Criteria
1. **Pure-Kotlin Unit Tests:** Cover monotonic drift-proof timing (`elapsedRealtime` deltas), automatic phase advancement across all 3 block types and mixed sequences, `+15s / −15s` rest nudges with `0:00` clamping, `Pause / Resume`, `Previous / Undo`, `Skip`, and halfway chime triggers.
2. **Real Android Emulator / Device Verification (`adb`):**
   - Install APK and run sequences in both **Portrait** and **Landscape** without timer resets.
   - Verify the **Foreground Service notification** stays hidden while in-app, appears when backgrounded or screen-locked with working `Pause / Resume` and `Done` actions, and clears on return.
   - Verify **synthesized tones**, **optional TTS**, **music ducking** (background audio lowers briefly without pausing), and **haptics**.
   - Verify the **Keep Screen On** toggle works in both states.
   - Verify **custom sequences**, **in-place preset edits**, **`Duplicate`**, and **`Reset to Default`** persist accurately across full app restarts.
