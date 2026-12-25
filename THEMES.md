# PaceBlock Visual Theme System — Dune Edition

A standalone, cross-platform visual design and procedural rendering specification for **Desert Horizon** (Arrakis) and **Giedi Prime** (Harkonnen Colosseum). Built for PaceBlock on Android, and structured so every color token, shader formula, particle rule, SDF curve, and icon path can be dropped directly into any future Android, Web (WebGL), or iOS (Metal) application.

> **Reference Source:** Derived verbatim from the iteration 06 visual prototype (`dune_themes_v6.html` — *Velvet Dunes & Rounded Colosseum*).

---

## 1. Design Philosophy & Inspiration

- **Cinematic Worlds, Restrained Execution:** Inspired by Denis Villeneuve's *Dune* cinematography and Patrice Vermette's brutalist Giedi Prime arena — vast atmospheric scale balanced with austere, meditative stillness.
- **Radical Minimalism:** Two visual worlds, two polarities each (4 calibrated variants plus `Auto / System`). Surfaces stay calm and hairline-divided so typography and time are the sole focal points.
- **Zero Generic Clutter:**
  - **No** neon gradients, cyber-glow borders, or frosted glassmorphism.
  - **No** busy card chrome, decorative badges, or competing accent rainbows.
  - **No** white sparkles, bloated halos, or visual noise behind primary digits.
- **Contrast by Architecture:** In **Desert Horizon**, the upper sky band frames typography cleanly above sweeping horizon dunes. In **Giedi Prime**, a sunken pitch-black fighting pit protects the active clock at near-infinite contrast in *both* Dark and Infrared Light polarities.

### 1.5 Design Taste Log (What Works vs. What Was Rejected)

Record of visual decisions locked through 6 shader iterations and 4 icon iterations — reuse this filter before proposing future visuals:

| Category | Locked & Approved | Explicitly Rejected (Do Not Reintroduce) |
| :--- | :--- | :--- |
| **Overall Style** | *Dune*-inspired atmospheric minimalism, `Instrument Serif` italic headings + tabular sans numerals | Generic purple/cyan/neon "Aura" gradients, frosted glassmorphism, cluttered cards |
| **Desert Dunes** | 3 clean broad velvety morphing ranges, directional slope shading, soft haze, subtle pixel sand grain | Spiky/sharp mountain peaks, 6+ bright rim-outlined stripes (`rimCol`), repetitive sine-wave sand ripples |
| **Spice Particles** | 340 strictly `1×1px` / `1.dp` sharp squares, horizontal desert breeze, reddish-orange ramp `#6E1B06 → #B5330A → #E84A0C → #FF6B1A` | Soft glowing bokeh halos, stretched dashes/lines, white highlights |
| **Desert Sun** | Lowered arc gliding cleanly beneath the active clock (`y ≤ 0.48`), softened Home disc (`0.72`) | High sun disc colliding behind timer digits or washing out Home text |
| **Giedi Prime Ink** | 2-stage domain-warped fBM liquid smoke, bright chalky Infrared Light sky with airier ribbons, top-edge status-bar clearance | Spider/alien radiating lines, floating bubble circles, solid black ink drowning Infrared Light sky |
| **Giedi Prime Arena** | Rounded-triangle Harkonnen colosseum SDF (`5` sculpted basalt/concrete tiers, ribbed aisles, `3` corner vomitoria, pitch-black pit) | Sharp 60° equilateral triangle clipping text, 3 thin flat wireframe strokes |
| **App Icons** | Distinct world silhouettes enlarged to fill `72dp` mask: **Arrakis** circular A2×A3 hybrid (breaching Shai-Hulud + segmented worm-armor ring + maw eyelet) · **Giedi** rounded-triangle G3 colosseum (centered inverted core triangle at exact pit incenter) | Identical shapes across worlds, moons/crescents inside Giedi icons, tiny centered glyphs with excessive empty margin |
| **Footer Readability** | Dark ink (`#1C1108` / `#0B0B0C`) on Light modes + subtle translucent pill (`sheetBackground @ 76%` + `1dp` `border`) on Home footer across all 4 variants | Unbacked white footer text floating over bright sand/sun/chalk skies |

---

## 2. Complete 4-Variant Palette Specification

Every variant exposes the same 24 semantic tokens. In code, `VisualTheme` (`DESERT_HORIZON`, `GIEDI_PRIME`) pairs with `ThemeMode` (`LIGHT`, `DARK`, `SYSTEM`) to resolve a `DunePalette`.

> **Hex Format Note:** 6-digit hex values are opaque (`#RRGGBB`, Compose `0xFFRRGGBB`). 8-digit hex values follow Android ARGB order (`#AARRGGBB`), with normalized shader equivalents written as `vec4(r, g, b, a)`.

### 2.1 Desert Horizon · Light (Arrakis Day)

Warm sunlit parchment sky, deep espresso ink, subtle spice-vermilion dot and progress trace.

| Role | Hex | sRGB Normalized (`vec3` / `vec4`) | Android Compose | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `background` | `#EEDBB9` | `vec3(0.933, 0.859, 0.725)` | `Color(0xFFEEDBB9)` | Fallback window & screen backdrop |
| `sheetBackground` | `#F5E8D2` | `vec3(0.961, 0.910, 0.824)` | `Color(0xFFF5E8D2)` | Modal bottom sheets & dialogs |
| `surface` | `#EAD8BA` | `vec3(0.918, 0.847, 0.729)` | `Color(0xFFEAD8BA)` | Primary sheet/panel surface |
| `surfaceElevated` | `#DFC8A2` | `vec3(0.875, 0.784, 0.635)` | `Color(0xFFDFC8A2)` | Elevated controls & chips |
| `surfaceVariant` | `#D2B68B` | `vec3(0.824, 0.714, 0.545)` | `Color(0xFFD2B68B)` | Pressed/secondary fill & tracks |
| `border` | `#291C1108` | `vec4(0.110, 0.067, 0.031, 0.161)` | `Color(0x291C1108)` | Hairline dividers & subtle outlines |
| `borderStrong` | `#471C1108` | `vec4(0.110, 0.067, 0.031, 0.278)` | `Color(0x471C1108)` | Focused/active borders |
| `scrim` | `#991C1108` | `vec4(0.110, 0.067, 0.031, 0.600)` | `Color(0x991C1108)` | Modal backdrop scrim |
| `textPrimary` | `#1C1108` | `vec3(0.110, 0.067, 0.031)` | `Color(0xFF1C1108)` | Primary headings, list titles, icons |
| `textSecondary` | `#5E4029` | `vec3(0.369, 0.251, 0.161)` | `Color(0xFF5E4029)` | Subtitles, specs, durations |
| `textMuted` | `#7A5638` | `vec3(0.478, 0.337, 0.220)` | `Color(0xFF7A5638)` | Quiet metadata & hints |
| `homeFooterText` | `#1C1108` | `vec3(0.110, 0.067, 0.031)` | `Color(0xFF1C1108)` | Footer text inside translucent Home pill |
| `timerCenterText` | `#1C1108` | `vec3(0.110, 0.067, 0.031)` | `Color(0xFF1C1108)` | Active timer title & clock digits |
| `timerCenterMuted` | `#5E4029` | `vec3(0.369, 0.251, 0.161)` | `Color(0xFF5E4029)` | Cue note beneath clock |
| `timerFooterText` | `#F6ECDA` | `vec3(0.965, 0.925, 0.855)` | `Color(0xFFF6ECDA)` | Gesture hints & rest pill text over sand |
| `accent` | `#1C1108` | `vec3(0.110, 0.067, 0.031)` | `Color(0xFF1C1108)` | Primary action pill / Manual Done fill |
| `onAccent` | `#F5E4C8` | `vec3(0.961, 0.894, 0.784)` | `Color(0xFFF5E4C8)` | Text/icon on `accent` |
| `spiceDot` | `#E84A0C` | `vec3(0.910, 0.290, 0.047)` | `Color(0xFFE84A0C)` | Active item indicator dot |
| `danger` | `#C93514` | `vec3(0.788, 0.208, 0.078)` | `Color(0xFFC93514)` | Destructive actions & alerts |
| `iconButtonBg` | `#221C1108` | `vec4(0.110, 0.067, 0.031, 0.133)` | `Color(0x221C1108)` | Corner icon button fill |
| `iconButtonBorder` | `#2E1C1108` | `vec4(0.110, 0.067, 0.031, 0.180)` | `Color(0x2E1C1108)` | Corner icon button border |
| `iconButtonTint` | `#1C1108` | `vec3(0.110, 0.067, 0.031)` | `Color(0xFF1C1108)` | Corner icon stroke |
| `progressTrack` | `#291C1108` | `vec4(0.110, 0.067, 0.031, 0.161)` | `Color(0x291C1108)` | Unfilled progress line |
| `progressActive` | `#E84A0C` | `vec3(0.910, 0.290, 0.047)` | `Color(0xFFE84A0C)` | Active progress line |

### 2.2 Desert Horizon · Dark (Arrakis Dusk)

Deep obsidian-umber nightfall, warm dune cream text, glowing melange orange accent.

| Role | Hex | sRGB Normalized (`vec3` / `vec4`) | Android Compose | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `background` | `#0D0906` | `vec3(0.051, 0.035, 0.024)` | `Color(0xFF0D0906)` | Fallback window & screen backdrop |
| `sheetBackground` | `#17100B` | `vec3(0.090, 0.063, 0.043)` | `Color(0xFF17100B)` | Modal bottom sheets & dialogs |
| `surface` | `#1E140E` | `vec3(0.118, 0.078, 0.055)` | `Color(0xFF1E140E)` | Primary sheet/panel surface |
| `surfaceElevated` | `#281B12` | `vec3(0.157, 0.106, 0.071)` | `Color(0xFF281B12)` | Elevated controls & chips |
| `surfaceVariant` | `#332318` | `vec3(0.200, 0.137, 0.094)` | `Color(0xFF332318)` | Pressed/secondary fill & tracks |
| `border` | `#29F6ECDA` | `vec4(0.965, 0.925, 0.855, 0.161)` | `Color(0x29F6ECDA)` | Hairline dividers & subtle outlines |
| `borderStrong` | `#45F6ECDA` | `vec4(0.965, 0.925, 0.855, 0.271)` | `Color(0x45F6ECDA)` | Focused/active borders |
| `scrim` | `#B8000000` | `vec4(0.000, 0.000, 0.000, 0.722)` | `Color(0xB8000000)` | Modal backdrop scrim |
| `textPrimary` | `#F6ECDA` | `vec3(0.965, 0.925, 0.855)` | `Color(0xFFF6ECDA)` | Primary headings, list titles, icons |
| `textSecondary` | `#C2A27E` | `vec3(0.761, 0.635, 0.494)` | `Color(0xFFC2A27E)` | Subtitles, specs, durations |
| `textMuted` | `#8F7254` | `vec3(0.561, 0.447, 0.329)` | `Color(0xFF8F7254)` | Quiet metadata & hints |
| `homeFooterText` | `#F6ECDA` | `vec3(0.965, 0.925, 0.855)` | `Color(0xFFF6ECDA)` | Footer text over dusk sand |
| `timerCenterText` | `#F6ECDA` | `vec3(0.965, 0.925, 0.855)` | `Color(0xFFF6ECDA)` | Active timer title & clock digits |
| `timerCenterMuted` | `#C2A27E` | `vec3(0.761, 0.635, 0.494)` | `Color(0xFFC2A27E)` | Cue note beneath clock |
| `timerFooterText` | `#F6ECDA` | `vec3(0.965, 0.925, 0.855)` | `Color(0xFFF6ECDA)` | Gesture hints & rest pill text |
| `accent` | `#E84A0C` | `vec3(0.910, 0.290, 0.047)` | `Color(0xFFE84A0C)` | Primary action pill / Manual Done fill |
| `onAccent` | `#0A0604` | `vec3(0.039, 0.024, 0.016)` | `Color(0xFF0A0604)` | Text/icon on `accent` |
| `spiceDot` | `#E84A0C` | `vec3(0.910, 0.290, 0.047)` | `Color(0xFFE84A0C)` | Active item indicator dot |
| `danger` | `#FF4D2E` | `vec3(1.000, 0.302, 0.180)` | `Color(0xFFFF4D2E)` | Destructive actions & alerts |
| `iconButtonBg` | `#550D0906` | `vec4(0.051, 0.035, 0.024, 0.333)` | `Color(0x550D0906)` | Corner icon button fill |
| `iconButtonBorder` | `#33F6ECDA` | `vec4(0.965, 0.925, 0.855, 0.200)` | `Color(0x33F6ECDA)` | Corner icon button border |
| `iconButtonTint` | `#F6ECDA` | `vec3(0.965, 0.925, 0.855)` | `Color(0xFFF6ECDA)` | Corner icon stroke |
| `progressTrack` | `#2BF6ECDA` | `vec4(0.965, 0.925, 0.855, 0.169)` | `Color(0x2BF6ECDA)` | Unfilled progress line |
| `progressActive` | `#E84A0C` | `vec3(0.910, 0.290, 0.047)` | `Color(0xFFE84A0C)` | Active progress line |

### 2.3 Giedi Prime · Dark (Black Sun)

Achromatic charcoal basalt, chalk-white bone ink, pure white colosseum perimeter trace.

| Role | Hex | sRGB Normalized (`vec3` / `vec4`) | Android Compose | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `background` | `#060607` | `vec3(0.024, 0.024, 0.027)` | `Color(0xFF060607)` | Fallback window & screen backdrop |
| `sheetBackground` | `#111114` | `vec3(0.067, 0.067, 0.078)` | `Color(0xFF111114)` | Modal bottom sheets & dialogs |
| `surface` | `#16161A` | `vec3(0.086, 0.086, 0.102)` | `Color(0xFF16161A)` | Primary sheet/panel surface |
| `surfaceElevated` | `#1F1F25` | `vec3(0.122, 0.122, 0.145)` | `Color(0xFF1F1F25)` | Elevated controls & chips |
| `surfaceVariant` | `#2A2A32` | `vec3(0.165, 0.165, 0.196)` | `Color(0xFF2A2A32)` | Pressed/secondary fill & tracks |
| `border` | `#29F2F0EB` | `vec4(0.949, 0.941, 0.922, 0.161)` | `Color(0x29F2F0EB)` | Hairline dividers & subtle outlines |
| `borderStrong` | `#45F2F0EB` | `vec4(0.949, 0.941, 0.922, 0.271)` | `Color(0x45F2F0EB)` | Focused/active borders |
| `scrim` | `#B8000000` | `vec4(0.000, 0.000, 0.000, 0.722)` | `Color(0xB8000000)` | Modal backdrop scrim |
| `textPrimary` | `#F2F0EB` | `vec3(0.949, 0.941, 0.922)` | `Color(0xFFF2F0EB)` | Primary headings, list titles, icons |
| `textSecondary` | `#9E9B94` | `vec3(0.620, 0.608, 0.580)` | `Color(0xFF9E9B94)` | Subtitles, specs, durations |
| `textMuted` | `#73706A` | `vec3(0.451, 0.439, 0.416)` | `Color(0xFF73706A)` | Quiet metadata & hints |
| `homeFooterText` | `#F2F0EB` | `vec3(0.949, 0.941, 0.922)` | `Color(0xFFF2F0EB)` | Footer text over dark ink |
| `timerCenterText` | `#F6F4EF` | `vec3(0.965, 0.957, 0.937)` | `Color(0xFFF6F4EF)` | Active timer title & clock inside pit |
| `timerCenterMuted` | `#ADF2F0EB` | `vec4(0.949, 0.941, 0.922, 0.678)` | `Color(0xADF2F0EB)` | Cue note inside pit |
| `timerFooterText` | `#E6E4DE` | `vec3(0.902, 0.894, 0.871)` | `Color(0xFFE6E4DE)` | Gesture hints & rest pill text |
| `accent` | `#F2F0EB` | `vec3(0.949, 0.941, 0.922)` | `Color(0xFFF2F0EB)` | Primary action pill / Manual Done fill |
| `onAccent` | `#060607` | `vec3(0.024, 0.024, 0.027)` | `Color(0xFF060607)` | Text/icon on `accent` |
| `spiceDot` | `#F2F0EB` | `vec3(0.949, 0.941, 0.922)` | `Color(0xFFF2F0EB)` | Active item indicator dot |
| `danger` | `#FF3B30` | `vec3(1.000, 0.231, 0.188)` | `Color(0xFFFF3B30)` | Destructive actions & alerts |
| `iconButtonBg` | `#800A0A0D` | `vec4(0.039, 0.039, 0.051, 0.502)` | `Color(0x800A0A0D)` | Corner icon button fill |
| `iconButtonBorder` | `#33F2F0EB` | `vec4(0.949, 0.941, 0.922, 0.200)` | `Color(0x33F2F0EB)` | Corner icon button border |
| `iconButtonTint` | `#F2F0EB` | `vec3(0.949, 0.941, 0.922)` | `Color(0xFFF2F0EB)` | Corner icon stroke |
| `progressTrack` | `#2BF2F0EB` | `vec4(0.949, 0.941, 0.922, 0.169)` | `Color(0x2BF2F0EB)` | Unfilled progress line |
| `progressActive` | `#FFFFFF` | `vec3(1.000, 1.000, 1.000)` | `Color(0xFFFFFFFF)` | Active colosseum trace & dot |

### 2.4 Giedi Prime · Light (Infrared Light)

Stark infrared bone-chalk sky invaded by obsidian ink plumes. The sunken pit floor remains pitch black so `timerCenterText` stays bright bone-white.

| Role | Hex | sRGB Normalized (`vec3` / `vec4`) | Android Compose | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `background` | `#EAE8E0` | `vec3(0.918, 0.910, 0.878)` | `Color(0xFFEAE8E0)` | Fallback window & screen backdrop |
| `sheetBackground` | `#EFECE5` | `vec3(0.937, 0.925, 0.898)` | `Color(0xFFEFECE5)` | Modal bottom sheets & dialogs |
| `surface` | `#E3DFD6` | `vec3(0.890, 0.875, 0.839)` | `Color(0xFFE3DFD6)` | Primary sheet/panel surface |
| `surfaceElevated` | `#D7D2C8` | `vec3(0.843, 0.824, 0.784)` | `Color(0xFFD7D2C8)` | Elevated controls & chips |
| `surfaceVariant` | `#C9C3B8` | `vec3(0.788, 0.765, 0.722)` | `Color(0xFFC9C3B8)` | Pressed/secondary fill & tracks |
| `border` | `#290B0B0C` | `vec4(0.043, 0.043, 0.047, 0.161)` | `Color(0x290B0B0C)` | Hairline dividers & subtle outlines |
| `borderStrong` | `#450B0B0C` | `vec4(0.043, 0.043, 0.047, 0.271)` | `Color(0x450B0B0C)` | Focused/active borders |
| `scrim` | `#99000000` | `vec4(0.000, 0.000, 0.000, 0.600)` | `Color(0x99000000)` | Modal backdrop scrim |
| `textPrimary` | `#0B0B0C` | `vec3(0.043, 0.043, 0.047)` | `Color(0xFF0B0B0C)` | Primary headings, list titles, icons |
| `textSecondary` | `#4F4D48` | `vec3(0.310, 0.302, 0.282)` | `Color(0xFF4F4D48)` | Subtitles, specs, durations |
| `textMuted` | `#6B6861` | `vec3(0.420, 0.408, 0.380)` | `Color(0xFF6B6861)` | Quiet metadata & hints |
| `homeFooterText` | `#0B0B0C` | `vec3(0.043, 0.043, 0.047)` | `Color(0xFF0B0B0C)` | Footer text inside translucent Home pill |
| `timerCenterText` | `#F6F4EF` | `vec3(0.965, 0.957, 0.937)` | `Color(0xFFF6F4EF)` | Active timer title & clock inside dark pit |
| `timerCenterMuted` | `#ADF2F0EB` | `vec4(0.949, 0.941, 0.922, 0.678)` | `Color(0xADF2F0EB)` | Cue note inside dark pit |
| `timerFooterText` | `#0B0B0C` | `vec3(0.043, 0.043, 0.047)` | `Color(0xFF0B0B0C)` | Gesture hints & rest pill text on chalk sky |
| `accent` | `#0B0B0C` | `vec3(0.043, 0.043, 0.047)` | `Color(0xFF0B0B0C)` | Primary action pill / Manual Done fill |
| `onAccent` | `#ECEAE4` | `vec3(0.925, 0.918, 0.894)` | `Color(0xFFECEAE4)` | Text/icon on `accent` |
| `spiceDot` | `#0B0B0C` | `vec3(0.043, 0.043, 0.047)` | `Color(0xFF0B0B0C)` | Active item indicator dot |
| `danger` | `#C92A2A` | `vec3(0.788, 0.165, 0.165)` | `Color(0xFFC92A2A)` | Destructive actions & alerts |
| `iconButtonBg` | `#44FFFFFF` | `vec4(1.000, 1.000, 1.000, 0.267)` | `Color(0x44FFFFFF)` | Corner icon button fill |
| `iconButtonBorder` | `#2E0B0B0C` | `vec4(0.043, 0.043, 0.047, 0.180)` | `Color(0x2E0B0B0C)` | Corner icon button border |
| `iconButtonTint` | `#0B0B0C` | `vec3(0.043, 0.043, 0.047)` | `Color(0xFF0B0B0C)` | Corner icon stroke |
| `progressTrack` | `#290B0B0C` | `vec4(0.043, 0.043, 0.047, 0.161)` | `Color(0x290B0B0C)` | Unfilled progress line |
| `progressActive` | `#0B0B0C` | `vec3(0.043, 0.043, 0.047)` | `Color(0xFF0B0B0C)` | Active UI progress line (arena trace stays `#FFFFFF`) |

---

## 3. Typography & Custom Dune Line Icons

### 3.1 Type Families & Feature Settings

- **Display / Editorial Serif (`AuraSerif` / `AuraSerifFamily`):** `Instrument Serif`, **Italic**, weight `400`. Used for the Home wordmark (`PaceBlock`), modal sheet titles (`Appearance`), and active timer phase titles (`Push-Ups`, `Rest`, `Working Set`).
- **UI & Numerals:** Platform sans-serif (`SansSerif` / system UI font) with **tabular lining figures** (`font-variant-numeric: tabular-nums` on Web; `fontFeatureSettings = "tnum"` on Android Compose; `.monospacedDigit()` on iOS SwiftUI) on *all* clocks, durations, specs, and nudge buttons so digits never jitter horizontally.
- **Micro Labels (`dune-label`):** Uppercase with generous tracking (`letter-spacing: 0.18em` on Web; proportional `sp` tracking on mobile).

### 3.2 Scale Reference

| Surface / Element | Font | Weight | Size (Web / Baseline) | Line Height | Tracking |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Home Wordmark (`PaceBlock`) | `Instrument Serif` Italic | `400` | `30px` | `1.0` | `-0.01em` |
| Home List Row Title | Sans | `500` | `14px` | `1.3` | normal |
| Home List Row Spec & Duration | Sans (`tnum`) | `400` | `12px` | `1.35` | normal |
| Home Footer Hint / `GUIDE` | Sans (label uppercase) | `400` | `12px` | `1.7` | `0.18em` (link) |
| Timer Phase Title — **Desert** | `Instrument Serif` Italic | `400` | `32px` | `1.05` | normal |
| Timer Phase Title — **Giedi** | `Instrument Serif` Italic | `400` | `25px` | `1.05` | normal |
| Timer Clock Digits — **Desert** | Sans (`tnum`) | `600` | `64px` | `1.0` | `-0.03em` |
| Timer Clock Digits — **Giedi** | Sans (`tnum`) | `600` | `46px` | `1.0` | `-0.03em` |
| Timer Quiet Cue Note | Sans | `400` | `12px` | `1.35` | normal |
| Rest Nudge Pills (`−15s` / `+15s`) | Sans (`tnum`) | `500` | `12px` | `1.2` | normal |
| Manual `Done` Primary Block | Sans | `600` | `17px` | `1.2` | `0.02em` |
| Timer Footer Gesture Hint | Sans | `400` | `12px` | `1.4` | normal |

> **Footer Readability Shadow:**
> - Desert Horizon (Light & Dark): `0 1px 8px rgba(0, 0, 0, 0.58)` (Home: `0 1px 6px rgba(0, 0, 0, 0.48)`).
> - Giedi Prime Dark: `0 1px 8px rgba(0, 0, 0, 0.75)`.
> - Giedi Prime Light (Infrared): `0 1px 8px rgba(255, 255, 255, 0.65)`.

### 3.3 Custom Dune Line Icons (`24×24` Coordinate Space)

All three icons use a crisp `1.45` stroke weight inside a `24×24` viewBox, zero fill (except indicated dots/moons), and tint via `textPrimary` / `iconButtonTint`.

#### `DuneStarAddIcon` — Add / New Timer (Default `19dp` / `19px`)
A 4-pointed compass/starburst glyph inspired by Arrakis star navigation.
```xml
<svg width="19" height="19" viewBox="0 0 24 24" fill="none"
     stroke="currentColor" stroke-width="1.45" stroke-linecap="square">
  <path d="M12 3 L13.8 10.2 L21 12 L13.8 13.8 L12 21 L10.2 13.8 L3 12 L10.2 10.2 Z"/>
</svg>
```

#### `DuneCloseIcon` — Exit / Dismiss (Default `18dp` / `18px`)
Crossed crysknife lines intersecting at a single solid center point (`r = 1.15`).
```xml
<svg width="18" height="18" viewBox="0 0 24 24" fill="none"
     stroke="currentColor" stroke-width="1.45" stroke-linecap="square">
  <path d="M6 6 L18 18"/>
  <path d="M18 6 L6 18"/>
  <circle cx="12" cy="12" r="1.15" fill="currentColor" stroke="none"/>
</svg>
```

#### `DuneTwoMoonsIcon` — Appearance / Options (Default `20dp` / `20px`)
Arrakis's twin moons: a larger hollow orbital disc paired with a smaller solid eclipse disc.
```xml
<svg width="20" height="20" viewBox="0 0 24 24" fill="none"
     stroke="currentColor" stroke-width="1.45">
  <circle cx="8" cy="12" r="3.4"/>
  <circle cx="16.5" cy="12" r="2.2" fill="currentColor"/>
</svg>
```

---

## 4. Desert Horizon — Full Procedural Spec (Shader + Spice Particles)

> [!CAUTION]
> **Anti-Regression Rule — Zero Crest Lines & Zero Sand Ripples:**
> Desert Horizon MUST contain **NO bright crest outline lines (`rimCol`)** and **NO repetitive sine-wave sand ripple stripes**. Earlier iterations looked artificial and noisy in daylight. Every dune silhouette is shaded **exclusively** by soft directional slope lighting, atmospheric haze falloff, trough darkening, and subtle multi-scale silica sand grain.

### 4.1 Shared Noise Primitives (GLSL, y-up UV `[0..1]`)

```glsl
float hash21(vec2 p) {
  p = fract(p * vec2(127.1, 311.7));
  p += dot(p, p + 34.23);
  return fract(p.x * p.y);
}

float vnoise(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  vec2 u = f * f * (3.0 - 2.0 * f);
  float a = hash21(i);
  float b = hash21(i + vec2(1.0, 0.0));
  float c = hash21(i + vec2(0.0, 1.0));
  float d = hash21(i + vec2(1.0, 1.0));
  return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}
```

### 4.2 Time & Rising Sun Trajectory

Uniforms: `uRes` (px), `uTime` (seconds), `uProgress` (`0..1` elapsed fraction of current phase), `uIsLight` (`0.0` Dark Dusk / `1.0` Arrakis Day), `uState` (`0=home, 1=work, 2=rest, 3=manual`), `uMotion` (`0.52 / 1.0 / 1.48`).

```glsl
float isHome   = step(uState, 0.5);
float isRest   = step(1.5, uState) * step(uState, 2.5);
float isManual = step(2.5, uState);

float speedMult = mix(1.0, 0.42, isRest);
speedMult = mix(speedMult, 0.62, isHome);
speedMult = mix(speedMult, 0.55, isManual);
float t = uTime * 0.13 * speedMult * uMotion;

// Sun position (UV y-up) — kept gracefully below the clock (y = 0.69) so typography stays crisp
float sunX = mix(0.20 + uProgress * 0.60, 0.50 + sin(uTime * 0.18) * 0.05, isHome);
float sunY = mix(0.34 + sin(uProgress * 3.14159) * 0.14, 0.28 + sin(uTime * 0.32) * 0.018, isHome);
sunY = mix(sunY, 0.33 + sin(uProgress * 3.14159) * 0.06, isRest);
sunY = mix(sunY, 0.35 + sin(uTime * 0.85) * 0.014, isManual);
vec2  sunPos = vec2(sunX, sunY);
float sunDir = clamp((sunX - 0.5) * 2.0, -1.0, 1.0);
```

### 4.3 Sky Palettes, Atmospheric Glow & Solar Disc

| Stop | Dark Dusk (`uIsLight = 0`) | Light Arrakis Day (`uIsLight = 1`) |
| :--- | :--- | :--- |
| `skyTop` (Work/Manual/Home) | `vec3(0.05, 0.035, 0.025)` | `vec3(0.93, 0.86, 0.74)` |
| `skyMid` | `vec3(0.16, 0.08, 0.035)` | `vec3(0.90, 0.74, 0.53)` |
| `skyBot` (Horizon) | `vec3(0.38, 0.17, 0.065)` | `vec3(0.84, 0.62, 0.38)` |
| `restSkyTop` (Rest override) | `vec3(0.04, 0.045, 0.06)` | `vec3(0.88, 0.85, 0.80)` |
| `restSkyBot` (Rest override) | `vec3(0.18, 0.14, 0.11)` | `vec3(0.75, 0.67, 0.58)` |
| `sunGlowCol` | `vec3(0.96, 0.50, 0.16)` | `vec3(1.00, 0.83, 0.52)` |
| `sunCoreCol` | `vec3(1.00, 0.86, 0.64)` | `vec3(1.00, 0.98, 0.91)` |

```glsl
vec3 col = mix(skyBot, skyMid, smoothstep(0.20, 0.58, uv.y));
col = mix(col, skyTop, smoothstep(0.52, 1.0, uv.y));

vec2 dp = (uv - sunPos) * vec2(aspect, 1.0);
float d = length(dp);
float glowAmt = exp(-d * (isRest > 0.5 ? 4.4 : 3.2)) * (isRest > 0.5 ? 0.36 : 0.60);
col += sunGlowCol * glowAmt;

float disc = smoothstep(0.086, 0.070, d);
float discOpacity = isHome > 0.5 ? 0.72 : (isRest > 0.5 ? 0.65 : 0.94);
col = mix(col, sunCoreCol, disc * discOpacity);
```

> **Contrast Note:** Keeping `sunY` lower (`0.28–0.48`), softening the Home sun disc to `0.72` opacity (vs `0.94` active), and warm-tinting the Dusk core to `vec3(1.0, 0.86, 0.64)` prevents solar washout behind the clock (`y = 0.69` in y-up UV / `top 31%` y-down).

### 4.4 Three Broad Panoramic Dunes (`morphDune` + `sandGrain`)

```glsl
// Broad natural erg dune curve with gentle slow organic morphing
float morphDune(float x, float t, float seedOff, float baseY, float amp, float freq) {
  float morphA    = 1.0 + 0.16 * sin(t * 0.68 + seedOff * 1.9);
  float morphSkew = 0.16 + 0.10 * cos(t * 0.50 + seedOff * 1.3);
  float u  = x * freq + t * 0.52 + seedOff;
  float w1 = sin(u);
  float w2 = sin(u * 2.0 - 0.65 + t * 0.18) * morphSkew;
  float w3 = cos(u * 0.55 + seedOff * 1.3) * 0.34;
  return baseY + (w1 + w2 + w3) * amp * morphA;
}

// Subtle tactile silica sand grain (NO striped ripple lines!)
float sandGrain(vec2 uv, float layerSeed, float t) {
  vec2  px   = uv * uRes;
  float fine = hash21(floor(px * 0.90) + layerSeed * 19.0) - 0.5;
  float med  = vnoise(vec2(uv.x * 48.0 + t * 0.16, uv.y * 62.0) + layerSeed * 7.1) - 0.5;
  return fine * 0.055 + med * 0.045;
}
```

Finite-difference step: `eps = 0.008`, `lift = isHome * -0.055` (lowers the horizon on Home to keep the list legible).

| Layer | `baseY` | `amp` | `freq` | `speed` (× `t`) | `seedOff` | `lift` Offset | Slope Light Formula | Dark Lit / Shadow `vec3` | Light Lit / Shadow `vec3` | Grain Weight (Dark / Light) | Special Attenuation |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :--- | :--- | :--- | :---: | :--- |
| **1. Distant Haze** | `0.35` | `0.036` | `3.80` | `0.42` | `0.40` | `+1.0 * lift` | `smoothstep(-0.28, 0.30, -slope1 * (sunDir >= 0 ? -1 : 1) + 0.10)` | `(0.46, 0.22, 0.09)` / `(0.18, 0.085, 0.038)` | `(0.84, 0.63, 0.40)` / `(0.66, 0.44, 0.25)` | `0.45` / `0.45` | Horizon haze `mix(skyBot, sunGlowCol, 0.16)` at `0.34 * smoothstep(h1 - 0.14, h1, uv.y)` |
| **2. Hero Midground** | `0.25` | `0.048` | `3.15` | `0.72` | `2.35` | `+1.0 * lift` | `smoothstep(-0.32, 0.28, slope2 * (sunDir * 0.6 + 0.4) * -1.0 + 0.08)` | `(0.56, 0.26, 0.095)` / `(0.12, 0.052, 0.022)` | `(0.79, 0.49, 0.23)` / `(0.47, 0.24, 0.11)` | `0.65` / `0.85` | Trough darkening `*= smoothstep(-0.08, h2 + 0.02, uv.y) * 0.42 + 0.58` |
| **3. Foreground Swell** | `0.135` | `0.038` | `2.55` | `1.05` | `4.60` | `+0.7 * lift` | `smoothstep(-0.34, 0.26, slope3 * -0.9 + 0.02)` | `(0.36, 0.15, 0.055)` / `(0.05, 0.022, 0.010)` | `(0.56, 0.28, 0.12)` / `(0.24, 0.11, 0.05)` | `0.85` / `1.15` | Trough darkening `*= smoothstep(-0.04, h3 + 0.04, uv.y) * 0.45 + 0.55` |

Anti-aliased ridge masks (strictly soft edges, **zero rim stroke**):
- Layer 1: `m1 = smoothstep(h1 + 0.0028, h1 - 0.0028, uv.y)`
- Layer 2: `m2 = smoothstep(h2 + 0.0024, h2 - 0.0024, uv.y)`
- Layer 3: `m3 = smoothstep(h3 + 0.0024, h3 - 0.0024, uv.y)`
- Anti-banding sky grain: `col += (hash21(fragCoord + fract(uTime) * 60.0) - 0.5) * 0.020`

### 4.5 340 Strictly `1×1px` Reddish-Orange Spice Breeze Particles

Drawn on a crisp 2D overlay canvas above the shader (`fillRect(round(x * w), round(y * h), 1, 1)` on Web; `drawRect` sized `1.dp` square in Compose, **zero blur, zero circles, zero white**).

#### Color Ramps (Zero White!)

| Stop | Dark Dusk Ramp (`SPICE_RAMP`) | Arrakis Day Ramp (`SPICE_LIGHT_RAMP`) | `cyc` Breakpoint |
| :--- | :--- | :--- | :---: |
| 0 — Deep Ember | `#6E1B06` · `rgb(110, 27, 6)` · `vec3(0.431, 0.106, 0.024)` | `#701A04` · `rgb(112, 26, 4)` · `vec3(0.439, 0.102, 0.016)` | `0.00` |
| 1 — Burnt Cinnamon | `#B5330A` · `rgb(181, 51, 10)` · `vec3(0.710, 0.200, 0.039)` | `#B02C06` · `rgb(176, 44, 6)` · `vec3(0.690, 0.173, 0.024)` | `0.34` |
| 2 — Reddish-Orange | `#E84A0C` · `rgb(232, 74, 12)` · `vec3(0.910, 0.290, 0.047)` | `#E24208` · `rgb(226, 66, 8)` · `vec3(0.886, 0.259, 0.031)` | `0.72` |
| 3 — Vermilion Glint | `#FF6B1A` · `rgb(255, 107, 26)` · `vec3(1.000, 0.420, 0.102)` | `#FF6212` · `rgb(255, 98, 18)` · `vec3(1.000, 0.384, 0.071)` | `1.00` |

#### Deterministic Particle Initialization (`SPICE_COUNT = 340`, Lehmer PRNG `seed = 7331`, `seed = (seed * 16807) % 2147483647`)

| Field | Range / Distribution | Purpose |
| :--- | :--- | :--- |
| `layer` | `[0, 1)` | Depth weight for speed & opacity |
| `x`, `y` | `[0, 1)` | Normalized viewport coordinates |
| `vx` | `0.04 + layer * 0.14 + rand() * 0.055` | Left-to-right desert breeze |
| `vyBase` | `-0.006 + rand() * 0.012` | Gentle vertical drift |
| `waveAmp` | `0.005 + rand() * 0.016` | Sinusoidal wind ripple amplitude |
| `waveFreq` | `1.4 + rand() * 2.5` | Wave frequency (rad/s) |
| `phase` | `[0, 2π)` | Spatial wave phase |
| `colorPhase` | `[0, 2π)` | Initial ramp phase |
| `colorSpeed` | `0.8 + rand() * 2.0` | Shimmer cycle speed |

#### Per-Frame Motion & Alpha

```text
speed = (state == rest ? 0.38 : state == home ? 0.62 : 1.0) * motionScale
s.x  += s.vx * dt * speed;  if (s.x > 1.02) s.x = -0.02;
wave  = sin(t * s.waveFreq + s.phase + s.x * 5.0) * s.waveAmp;
s.y   = wrap01(s.y + s.vyBase * dt * speed);
py    = wrap01(s.y + wave);

cyc   = 0.5 + 0.5 * sin(t * s.colorSpeed + s.colorPhase);
rgb   = pieceLerp(ramp, cyc, breakpoints=[0.0, 0.34, 0.72, 1.0]);
alpha = (0.34 + 0.66 * cyc) * (0.45 + 0.55 * s.layer) * (rest ? 0.62 : home ? 0.80 : 1.0);
```

---

## 5. Giedi Prime — Full Procedural Spec (Fluid Ink + Rounded-Triangle Colosseum)

### 5.1 Domain-Warped fBM Liquid Ink

Uses the same `hash21` and `vnoise` primitives from §4.1, plus 4-octave rotated fBM:

```glsl
float fbm(vec2 p) {
  float v = 0.0;
  float a = 0.5;
  mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);
  for (int i = 0; i < 4; i++) {
    v += a * vnoise(p);
    p = rot * p * 2.03;
    a *= 0.5;
  }
  return v;
}
```

Two-stage domain warp driving velvety marbling:

```glsl
float speedMult = mix(1.0, 0.34, isRest);
speedMult = mix(speedMult, 0.65, isHome);
float t = uTime * 0.14 * speedMult * uMotion;

vec2 p = (uv - 0.5) * vec2(aspect * 2.4, 2.4);

vec2 q = vec2(
  fbm(p + vec2(0.0, t * 0.65)),
  fbm(p + vec2(4.2, -t * 0.48))
);
vec2 r = vec2(
  fbm(p + 2.35 * q + vec2(1.7, 9.2) + 0.32 * t),
  fbm(p + 2.15 * q + vec2(8.3, 2.8) - 0.26 * t)
);
float fluid = fbm(p + 2.1 * r);
```

### 5.2 Three-Slot Interactive Ink Surge Burst Pool

Each burst slot is a `vec4(x, y, age, strength)` in UV y-up coordinates:

```glsl
float burstInfluence(vec2 uv, float aspect, vec4 burst) {
  if (burst.w <= 0.001) return 0.0;
  vec2 d = (uv - burst.xy) * vec2(aspect, 1.0);
  float r = length(d);
  float age = burst.z;
  float radius = 0.06 + age * 0.42;
  float env = smoothstep(0.0, 0.14, age) * pow(max(0.0, 1.0 - age), 1.35);
  return exp(-pow((r - radius * 0.45) / (0.14 + age * 0.22), 2.0)) * env * burst.w;
}
```

Combined density & ridge:
```glsl
float bSum = burstInfluence(uv, aspect, uBurst0)
           + burstInfluence(uv, aspect, uBurst1)
           + burstInfluence(uv, aspect, uBurst2);
float inkDensity = smoothstep(0.28, 0.78, fluid + bSum * 0.38);
float ridge = smoothstep(0.42, 0.62, length(r)) * 0.35;
```

Burst pool lifecycle:
- **Recycle anchor spots:** `[[0.22, 0.20], [0.78, 0.22], [0.28, 0.82], [0.74, 0.78], [0.50, 0.14], [0.52, 0.86]]` (inverted vertically for y-up UV).
- **Advance rate per second:** `rest = 0.07`, `home = 0.14`, `work / manual = 0.22` (× `motionScale`).
- **Auto-respawn:** When `age > 1.05` (disabled in `rest`), recycle to next anchor with `strength = home ? 0.95 : 1.10`.
- **Tap/click surge:** Pick oldest slot, set `x = nx`, `y = 1.0 - ny`, `age = 0.0`, `strength = 1.25`.

### 5.3 Home Reading-Zone Mask & Light/Dark Ink Shading

On `Home`, the **upper ~64%** stays calm so the hairline timer list reads effortlessly:

```glsl
float homeMask = smoothstep(0.50, 0.04, uv.y);
homeMask = max(homeMask, smoothstep(0.76, 1.0, uv.y) * 0.18);
float compMask = mix(1.0, homeMask, isHome);
```

- **Infrared Light (`uIsLight > 0.5`):**
  - `sky = mix(vec3(0.94, 0.93, 0.90), vec3(0.84, 0.82, 0.78), uv.y * 0.6)`
  - `inkCol = vec3(0.035, 0.035, 0.04)`, `midSmoke = vec3(0.32, 0.31, 0.29)`
  - `plume = mix(midSmoke, inkCol, smoothstep(0.35, 0.90, inkDensity + ridge * 0.4))`
  - Airier ink plumes with top-edge status-bar protection:
    - `lightPlumeMask = smoothstep(0.46, 0.84, fluid + bSum * 0.22)`
    - `topClean = 1.0 - smoothstep(0.82, 0.98, uv.y) * 0.68`
    - `alpha = clamp((lightPlumeMask * (isRest > 0.5 ? 0.36 : 0.66) + bSum * 0.22) * compMask * topClean, 0.0, 0.82)`
  - `col = mix(sky, plume, alpha)`
- **Black Sun Dark (`uIsLight <= 0.5`):**
  - `baseVoid = vec3(0.024, 0.024, 0.028)`
  - `softHalo = exp(-length(pPx - cPx) * (isHome > 0.5 ? 1.9 : 1.65)) * (isRest > 0.5 ? 0.16 : 0.28)`
  - `brightMist = vec3(0.86, 0.85, 0.82)`, `deepInk = vec3(0.02, 0.02, 0.025)`
  - `vein = smoothstep(0.32, 0.72, inkDensity) * smoothstep(0.98, 0.58, inkDensity + 0.08 * ridge)`
  - `flare = clamp(bSum * 0.72, 0.0, 1.0)`
  - `col = baseVoid + vec3(softHalo * (1.0 - isHome * 0.65))`
  - `col = mix(col, brightMist, clamp((vein * 0.64 + flare * 0.65) * compMask, 0.0, 1.0) * (isRest > 0.5 ? 0.45 : 0.80))`
  - `col = mix(col, deepInk, smoothstep(0.56, 0.86, fluid) * compMask * (isRest > 0.5 ? 0.4 : 0.88))`

### 5.4 Rounded Equilateral Triangle Colosseum SDF (Active Timer Only)

```glsl
float sdTriangle(vec2 p, vec2 p0, vec2 p1, vec2 p2) {
  vec2 e0 = p1 - p0, e1 = p2 - p1, e2 = p0 - p2;
  vec2 v0 = p - p0,  v1 = p - p1,  v2 = p - p2;
  vec2 pq0 = v0 - e0 * clamp(dot(v0, e0) / dot(e0, e0), 0.0, 1.0);
  vec2 pq1 = v1 - e1 * clamp(dot(v1, e1) / dot(e1, e1), 0.0, 1.0);
  vec2 pq2 = v2 - e2 * clamp(dot(v2, e2) / dot(e2, e2), 0.0, 1.0);
  float s = sign(e0.x * e2.y - e0.y * e2.x);
  vec2 d = min(
    min(vec2(dot(pq0, pq0), s * (v0.x * e0.y - v0.y * e0.x)),
        vec2(dot(pq1, pq1), s * (v1.x * e1.y - v1.y * e1.x))),
    vec2(dot(pq2, pq2), s * (v2.x * e2.y - v2.y * e2.x))
  );
  return -sqrt(d.x) * sign(d.y);
}
```

#### Responsive Colosseum Geometry (Portrait + Landscape Safe)

To match the portrait phone frame (`294 / 608 ≈ 0.483`) while never overflowing in landscape or wide tablets, clamp the scale factor with `min(aspect, 0.56)`:

```glsl
vec2  pPx      = uv * vec2(aspect, 1.0);
vec2  cPx      = vec2(0.5 * aspect, 1.0 - 0.505); // center y-down = 0.505
float scaleDim = min(aspect, 0.56);
float Rc       = 0.305 * scaleDim;                // skeleton circumradius
float Cr       = 0.145 * scaleDim;                // generous rounded corner radius
float tierSpan = 0.115 * scaleDim;                // 5-tier bleacher bowl thickness

vec2 v0 = cPx + vec2(0.0, Rc);
vec2 v1 = cPx + vec2( 0.8660254 * Rc, -0.5 * Rc);
vec2 v2 = cPx + vec2(-0.8660254 * Rc, -0.5 * Rc);
float dArena = sdTriangle(pPx, v0, v1, v2) - Cr;
```

Equivalent 2D overlay pixel coordinates (y-down, width `w`, height `h`):
```text
baseDim = min(w, h * 0.56)
cx = w * 0.5
cy = h * 0.505
Rc = 0.305 * baseDim
Cr = 0.145 * baseDim
```

### 5.5 Five Stepped Brutalist Basalt Tiers & Sunken Pit Floor

Rendered when `isHome < 0.5`:

1. **Outer Infrared Corona:** `outGlow = exp(-max(0.0, dArena) * 14.0) * (uIsLight > 0.5 ? 0.14 : 0.34)` (darkens toward `vec3(0.03)` in light mode; brightens by `vec3(0.93, 0.92, 0.89)` in dark mode).
2. **5 Stepped Concentric Bleachers:**
   - `tierCoord = dArena / (tierSpan / 5.0)`, `stepIdx = floor(tierCoord)`, `stepFrac = fract(tierCoord)`.
   - `treadLit = smoothstep(0.04, 0.28, stepFrac) * (1.0 - smoothstep(0.68, 0.96, stepFrac))`
   - `riserShd = smoothstep(0.76, 1.0, stepFrac)`
   - `lipCatch = smoothstep(0.14, 0.0, stepFrac)`
   - Elevation darkening outward: `tierLift = 1.0 - clamp(stepIdx / 5.0, 0.0, 1.0) * 0.42`
   - Stone tones (pale concrete bleachers on Infrared Light vs dark basalt on Black Sun):
     - `basaltBase`: Light `(0.72, 0.71, 0.68)` / Dark `(0.095, 0.095, 0.105)`
     - `basaltTread`: Light `(0.86, 0.85, 0.82)` / Dark `(0.24, 0.235, 0.225)`
     - `basaltRiser`: Light `(0.14, 0.14, 0.15)` / Dark `(0.016, 0.016, 0.020)`
     - `lipCol`: Light `(0.96, 0.95, 0.92)` / Dark `(0.74, 0.72, 0.68)`
   - Blend: `stone = mix(basaltBase, basaltTread, treadLit * tierLift)` → `mix(..., basaltRiser, riserShd * 0.92)` → `mix(..., lipCol, lipCatch * (0.42 * tierLift + 0.12))`.
3. **Radial Ribbed Stair Aisles & 3 Monumental Corner Vomitoria:**
   - `ang = atan(pPx.y - cPx.y, pPx.x - cPx.x)`
   - `aisles = pow(abs(sin(ang * 18.0)), 6.0)` → `stone *= mix(1.0, 0.62, aisles * 0.55)`
   - `vomitoria = smoothstep(0.90, 0.97, cos(3.0 * (ang - 1.5707963)))` → `stone = mix(stone, uIsLight > 0.5 ? vec3(0.10, 0.10, 0.11) : vec3(0.012, 0.012, 0.015), vomitoria * 0.88)`
4. **Terrace Grain & Organic Outer Smoke Fade:**
   - Architectural grain: `stone += (hash21(floor(pPx * uRes.y * 0.65)) - 0.5) * 0.032`
   - `outFrac = clamp(dArena / tierSpan, 0.0, 1.0)`
   - `bowlMask = smoothstep(tierSpan, 0.004, dArena) * smoothstep(0.0, 0.004, dArena)`
   - `smokeDrift = 1.0 - smoothstep(0.55, 0.92, fluid) * 0.45 * outFrac`
   - `col = mix(col, stone, bowlMask * smokeDrift * (isRest > 0.5 ? 0.82 : 0.96))`
5. **Sunken Pitch-Black Fighting Floor (`dArena <= 0.0`):**
   - `innerMask = smoothstep(0.0022, -0.0022, dArena)`
   - `pitFloor = vec3(0.019, 0.019, 0.023)`
   - Retaining-wall shadow: `wallShadow = smoothstep(-0.022, 0.0, dArena)` → `mix(pitFloor, vec3(0.008, 0.008, 0.010), wallShadow * 0.75)`
   - Inner bevel highlight: `innerBevel = smoothstep(0.0018, 0.0, abs(dArena + 0.015))` → `pitFloor += vec3(0.90, 0.89, 0.86) * innerBevel * 0.07`
   - `col = mix(col, pitFloor, innerMask)`
6. **35mm Infrared Film Grain (Full Frame):**
   - `col += (hash21(fragCoord + fract(uTime * 12.0) * 120.0) - 0.5) * 0.055`

### 5.6 Exact 7-Segment Rounded-Triangle Perimeter Trace

Samples clockwise starting at top-center `(cx, cy - Rc - Cr)` in **2D y-down** screen coordinates, matching GLSL `dArena == 0.0` (`sdTriangle(p, v0, v1, v2) - Cr == 0.0`) **1:1**.

Constants:
- `S3_2 = 0.86602540378` (`√3 / 2`)
- `v0 = (cx, cy - Rc)` (top vertex)
- `v1 = (cx + S3_2 * Rc, cy + 0.5 * Rc)` (bottom-right vertex)
- `v2 = (cx - S3_2 * Rc, cy + 0.5 * Rc)` (bottom-left vertex)
- Straight wall length: `L = √3 * Rc`
- Full `120°` corner arc length: `A = (2π / 3) * Cr` (`halfA = A * 0.5`)
- Total perimeter: `total = 3 * L + 3 * A`
- Wrapped distance: `d = (((u % 1) + 1) % 1) * total`

| Seg | Element | Distance Span | Geometry Formula (`f` or `a`) |
| :---: | :--- | :---: | :--- |
| 1 | Right half of top arc (`v0`) | `halfA` | `a = -π/2 + (d / halfA) * (π/3)`; `v0 + (cos(a), sin(a)) * Cr` |
| 2 | Right straight wall (`v0 → v1`) | `L` | `f = d / L`; `lerp(v0, v1, f) + (S3_2, -0.5) * Cr` |
| 3 | Bottom-right arc (`v1`) | `A` | `a = -π/6 + (d / A) * (2π/3)`; `v1 + (cos(a), sin(a)) * Cr` |
| 4 | Bottom straight wall (`v1 → v2`) | `L` | `f = d / L`; `lerp(v1, v2, f) + (0, 1) * Cr` |
| 5 | Bottom-left arc (`v2`) | `A` | `a = π/2 + (d / A) * (2π/3)`; `v2 + (cos(a), sin(a)) * Cr` |
| 6 | Left straight wall (`v2 → v0`) | `L` | `f = d / L`; `lerp(v2, v0, f) + (-S3_2, -0.5) * Cr` |
| 7 | Left half of top arc (`v0`) | `halfA` | `a = 7π/6 + min(1, d / halfA) * (π/3)`; `v0 + (cos(a), sin(a)) * Cr` |

Overlay stroke spec (skipped on `Home`):
- **Track:** 144 segments, `rgba(242, 240, 235, 0.20)`, `1.2dp` / `1.2px`, round cap/join.
- **Active Trace (Work / Rest):** Draining arc from `0 → (1 - progress)` (120 segments), `#FFFFFF`, stroke width `2.4dp` (Work) / `1.8dp` (Rest), round cap/join, plus leading dot (`r = 2.8dp`, `#FFFFFF`) at `u = 1 - progress`.
- **Active Trace (Manual):** Gliding `0.22`-length arc (40 segments) starting at `(t * 0.14 * motionScale) % 1.0`, `#FFFFFF`, `2.4dp`.

---

## 6. State, Motion & Safe-Zone Matrix

### 6.1 Motion Intensity Presets

| Level | `uMotion` / `motionScale` | Feel |
| :--- | :---: | :--- |
| `subtle` | `0.52` | Quiet ambient drift (recommended for deep focus) |
| `balanced` | `1.00` | Default cinematic pace |
| `cinematic` | `1.48` | Expressive wind, ink swirls, and fast glide |

### 6.2 Phase / Screen State Matrix

| State (`uState`) | Desert Speed Mult | Desert Sun Trajectory (`sunY`) | Desert Sun Glow | Spice Speed & Alpha Mult | Giedi Speed Mult | Giedi Ink Density / Burst Rate | Giedi Colosseum & Perimeter Trace | Typography Center Anchor |
| :--- | :---: | :--- | :---: | :---: | :---: | :---: | :--- | :--- |
| **`Home`** (`0`) | `0.62` | `0.28 + 0.018 sin(0.32t)` (lowered dunes `lift = -0.055`, disc `0.72`) | `0.60` (`exp(-3.2d)`) | `0.62` speed · `0.80` alpha | `0.65` | Upper 64% masked calm; burst rate `0.14/s` | Hidden | Top-aligned list (`padding-top: 44px`) |
| **`Work`** (`1`) | `1.00` | `0.34 + 0.14 sin(π·progress)` (stays below clock, disc `0.94`) | `0.60` (`exp(-3.2d)`) | `1.00` speed · `1.00` alpha | `1.00` | Full swirl; burst rate `0.22/s` | Visible (`0.96` opacity), `2.4dp` draining trace + dot | Desert: `top 31%` · Giedi: `top 50.5%` (pit) |
| **`Rest`** (`2`) | `0.42` | `0.33 + 0.06 sin(π·progress)` (overcast sky, disc `0.65`) | `0.36` (`exp(-4.4d)`) | `0.38` speed · `0.62` alpha | `0.34` | Calmed (`0.36` light / `0.45` dark); burst rate `0.07/s` (no auto-respawn) | Visible (`0.82` opacity), `1.8dp` draining trace + dot | Desert: `top 31%` · Giedi: `top 50.5%` (pit) |
| **`Manual`** (`3`) | `0.55` | `0.35 + 0.014 sin(0.85t)` (gentle breathing, disc `0.94`) | `0.60` (`exp(-3.2d)`) | `1.00` speed · `1.00` alpha | `1.00` | Full swirl; burst rate `0.22/s` | Visible (`0.96` opacity), gliding `0.22` arc | Desert: `top 31%` · Giedi: `top 50.5%` (pit) |
| **`Paused`** | `0.00` (`dt = 0`) | Frozen at current `progress` | Frozen | Frozen in place | `0.00` (`dt = 0`) | Frozen in place (manual tap surge optional) | Frozen at current remaining arc | Same anchor; clock dims subtly |

---

## 7. Cross-Platform Porting Checklist

### 7.1 Shading Language Mapping

| Concern | GLSL (WebGL 1.0) | AGSL (Android 13+ / API 33 `RuntimeShader`) | Metal (iOS / MSL) |
| :--- | :--- | :--- | :--- |
| Entry point | `void main() { gl_FragColor = ...; }` | `half4 main(float2 fragCoord) { return half4(...); }` | `fragment half4 fragMain(VertexOut in [[stage_in]])` |
| Vector / Matrix types | `vec2/3/4`, `mat2` | `float2/3/4`, `float2x2` | `float2/3/4`, `float2x2` |
| UV Origin (`y = 0`) | **Bottom-left** (y-up natively) | **Top-left** → flip: `uv.y = 1.0 - fragCoord.y / max(uRes.y, 1.0)` | **Top-left** (`[[position]]`) → flip `uv.y = 1.0 - pos.y / uRes.y` |
| Pixel coord | `gl_FragCoord.xy` | `fragCoord` | `in.position.xy` |
| Precision qualifier | `precision highp float;` | Not used (remove) | Not used (`float` / `half`) |
| Loop constraints | Constant bounds | Constant bounds; **no uniforms inside loop condition** | Constant bounds preferred |
| `atan(y, x)` | `atan(y, x)` | `atan(y, x)` | `atan2(y, x)` |
| `mix` / `fract` | `mix`, `fract` | `mix`, `fract` | `mix`, `fract` |
| Alpha output | Straight RGBA | **Premultiplied** `half4(clamp(col, 0.0, 1.0), 1.0)` | Match drawable pixel format |
| Uniform binding | `gl.uniformXf(...)` | `shader.setFloatUniform("name", ...)` | Constant buffer struct (`[[buffer(0)]]`) |
| Runtime compile safety | Check `COMPILE_STATUS` | Wrap `RuntimeShader(...)` in `try/catch` + fallback | Precompiled `.metallib` |

### 7.2 Android API 26–32 Fallback Guidelines

When `Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU` (or if `RuntimeShader` compilation fails):
- **Desert Horizon:** Draw a vertical 3-stop `Brush.verticalGradient` sky (`skyTop → skyMid → skyBot`), a soft radial-gradient sun at `(sunX, sunY)`, and 3 smooth filled cubic Bézier dune paths matching the layer heights (`0.35`, `0.25`, `0.135` + `lift`). Still draw the exact 340 `1.dp` square spice overlay on top.
- **Giedi Prime:** Fill with obsidian (`#060607`) or infrared chalk (`#EAE8E0`), draw 5 subtle concentric rounded-triangle filled tiers (`dArena` equivalents stepping outward by `tierSpan / 5`), and fill the inner sunken pit `#050506`. Still draw the exact 7-segment perimeter trace on top.

### 7.3 General Porting Checklist

- [ ] Cap shader backing resolution (`dpr <= 1.5` on Web; native `Canvas` size on mobile is fine when thermal headroom permits, or downscale shader buffer for low-power mode).
- [ ] Clamp `dt <= 0.05s` per frame so tab-switches or app resumes never teleport spice particles or burst ages.
- [ ] Keep `scaleDim = min(aspect, 0.56)` synchronized between the Giedi shader and the 2D perimeter overlay so `dArena == 0.0` aligns pixel-for-pixel across Portrait, Landscape, and tablets.
- [ ] Pause animation (`dt = 0`) when the app is backgrounded or the timer is paused to minimize battery draw.
- [ ] Ensure `spice` particles remain strictly square `1×1px` (`1.dp`) with **no white** and **no soft blur**.
- [ ] Verify Desert Horizon renders with **zero crest outline strokes** and **zero striped sand ripples** on both Light and Dark variants.
- [ ] Verify `tnum` / `monospacedDigit` is applied to every clock, duration, and nudge control.


---

## 8. Adaptive Launcher Icons & Live In-App Emblems (4 Dynamic Variants)

All four launcher variants use exact `108dp × 108dp` Android `AdaptiveIconDrawable` vector layers enlarged to fill the visible `72dp` launcher mask (`[18..90]`) without clipping on Pixel Circle or Samsung Squircle, plus single-color `<monochrome>` silhouettes for Android 13+ Material You themed icons.

| Variant | `<activity-alias>` | Motif | Background | Foreground Key Geometry |
| :--- | :--- | :--- | :--- | :--- |
| **Arrakis Day** | `.LauncherArrakisDay` *(default)* | A2 × A3 Hybrid (Breaching Shai-Hulud + Segmented Ring) | `#EFE0C6 → #CC8F4F` linear | `r = 30.8` 270° worm-armor arc + 16 radial ticks + 9 o'clock maw eyelet (`x = 18.9` safe), `r = 26.2` inner solar/worm/dune scene + 18 baked spice specks |
| **Arrakis Dusk** | `.LauncherArrakisDusk` | A2 × A3 Hybrid (Dusk Palette) | `#0E0704 → #291207` linear | Same maximized geometry, ember `#E86A22`/`#FF6B1A` accents + deep dusk dune |
| **Giedi Dark** | `.LauncherGiediDark` | Centered G3 Colosseum | `#060607 → #09090B` + radial `#54534E` | Rounded triangle `tOut` (`Rc = 22.6, Cr = 11.0`, incenter `(54, 56.8)`, max corner radius `35.08 < 36`), 2 basalt tiers, 3 vomitoria notches, pitch-black pit + `270°` white trace + centered inverted core triangle + 16 baked B/W dots |
| **Giedi Light** | `.LauncherGiediLight` | Centered G3 Colosseum (Infrared Light) | `#EAE8E0 → #D6D3C9` + radial `#FFFFFF` | Same maximized geometry with pale concrete tiers, `#141416` dark shadow risers/vomitoria, pitch-black pit + `#F6F4EF` centered inverted triangle |

- **Switching behavior:** `LauncherIconManager.syncLauncherIcon(context, visualTheme, isLight)` runs in `MainActivity.onStop()` (when `!isChangingConfigurations`) using `PackageManager.DONT_KILL_APP`, enabling the target alias **first** before disabling the other three so there is never a window with zero launcher icons.
- **Static Launcher vs. Live In-App Animation:** Android OS launchers render static `AdaptiveIconDrawable` layers only — home-screen icons cannot execute live 60fps particle shaders. To get the best of both worlds, spice specks and B/W infrared dots are baked crisp into the static launcher vectors, while **`DuneAnimatedEmblem`** (inside `AppearanceSheet`) renders live 60fps animated flowing spice and drifting monochrome dots in-app (updating instantly as you switch Light/Dark/Auto).

---

## 9. Quick-Start Reuse Checklist (Drop Into Another App)

To replicate this exact Dune visual system in a new project:

1. **Copy this file:** `THEMES.md` (single source of truth for palettes, taste guardrails, shaders, SDF math, and icons).
2. **Copy font assets:** `app/src/main/res/font/instrument_serif_regular.ttf` and `instrument_serif_italic.ttf`.
3. **Copy theme tokens & UI primitives:** `Theme.kt` (`DunePalette`, `resolveDunePalette`, `LocalDunePalette`, `PaceBlockTheme`, `AuraSerifFamily`, `tabular()`).
4. **Copy live shader backgrounds:** `DuneBackground.kt` (API 33+ AGSL `RuntimeShader` + API 26–32 `Canvas` fallback + 340 `1.dp` spice specks + 7-segment rounded-triangle perimeter trace).
5. **Copy Dune icons, animated emblems & switcher:** `DuneIcons.kt` (`DuneStarAddIcon`, `DuneCloseIcon`, `DuneTwoMoonsIcon`, `DuneAnimatedEmblem`, `AppearanceSheet`).
6. **Copy dynamic launcher icon suite:** `res/drawable/ic_launcher_arrakis_*`, `res/drawable/ic_launcher_giedi_*`, `res/mipmap-anydpi-v26/ic_launcher_*`, `LauncherIconManager.kt`, and the 4 `<activity-alias>` entries from `AndroidManifest.xml`.
7. **Keep Home footer readable:** Wrap bottom hints over full-bleed animated shaders inside a translucent `sheetBackground @ 76%` pill (`1dp` `border`) with `homeFooterText` (`#1C1108` / `#0B0B0C` on Light, `#F6ECDA` / `#F2F0EB` on Dark).
