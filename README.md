<div align="center">

# CalyStudio

**Hardware-accelerated, open-source Android video editor built with Material 3 Expressive, AndroidX Media3, OpenGL ES 3.0, and C++20 NDK.**

Zero subscriptions. Zero watermarks. Zero telemetry. Pure local performance.

[![Core CI](https://github.com/BruxinCore/CalyStudio/actions/workflows/ci.yml/badge.svg)](https://github.com/BruxinCore/CalyStudio/actions/workflows/ci.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Material 3 Expressive](https://img.shields.io/badge/Material%203-Expressive%201.5-6750A4?logo=materialdesign&logoColor=white)](https://m3.material.io)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

</div>

---

## Why CalyStudio?

Most mobile video editors lock essential tools behind recurring paywalls, inject watermarks, ship bloated binaries, and drop frames on everyday devices. **CalyStudio** is engineered from the ground up to deliver a fast, tactile, professional editing workflow in a compact ~5.5 MB release APK:

- **Zero-Copy Hardware Pipeline:** Built on AndroidX Media3 (`ExoPlayer` + `Transformer`), `MediaCodec` hardware encoders (H.264 / HEVC), and OpenGL ES 3.0 fragment shaders.
- **Native C++20 NDK Audio DSP:** Real-time waveform peak extraction and local beat detection compiled for `arm64-v8a`, `armeabi-v7a`, and `x86_64`.
- **Customizable Material 3 Expressive UI:** Dynamic Color (Material You), manual hue seed picker, AMOLED Pure Black / Dark / Light themes, spring motion tuning, and adaptive Portrait + Landscape layouts.
- **Desktop-Ready Architecture:** Core timeline engine, keyframe Bezier evaluator, and `.caly` JSON project format live in pure Kotlin/JVM modules ready for a future PC edition.

---

## Highlights

### Editing & Timeline
- **PowerDirector-Style Centered Playhead:** Smooth 60/120 Hz VSYNC clock synchronization with instant scrubbing and zero ghost tail past the end of your video.
- **Multi-Track Editing:** Dedicated Video (`V1`), Overlay / PiP (`O1+`), and Audio (`A1+`) tracks with free-placement and Ripple mode toggle, magnetic snapping (including audio beat markers), pinch-to-zoom, and velocity-ramped edge auto-scroll during clip drag.
- **Direct Preview Manipulation:** Tap any video or PiP overlay directly in the preview to select and open Transform controls; pinch, drag, rotate, or resize with tight corner handles that match the real media aspect ratio, plus optional gentle center snapping.
- **Expressive GPU Micro-Animations:** Scissor split effect, particle implode on clip deletion, smooth auto-scroll to newly added media, and drag-video-to-audio-track conversion with animated morph sweep.

### Color, Transform & Pro Audio Suite
- **Live 120 FPS Preview + OpenGL ES 3.0 Export:** Exposure, Contrast, Saturation, Temperature, Vignette, Fit/Fill framing, scale, rotation, opacity, and speed ramp (`0.25x` to `4.0x`).
- **Context-Aware Audio Inspector:** Dedicated controls when an audio clip is selected:
  - Sample-accurate **Fade In / Fade Out** with `Smooth`, `Linear`, and `Exponential` curves rendered directly over the clip waveform.
  - Live + export **3-Band Biquad EQ** (`Bass`, `Mid`, `Treble`) with 6 presets (`Flat`, `Bass Boost`, `Voice Clarity`, `Lo-Fi`, `Radio`, `Cinema`), Stereo Pan (`L/R`), and soft-clipped `200%` volume boost (`CalyAudioDspProcessor`).
  - Independent **Pitch** shifting in semitones (`-12` to `+12`).
  - Local **C++20 Beat Detection** that places magnetic beat markers directly on the timeline.

### Full-Screen Material 3 Expressive Export Studio
- Real project cover preview with animated estimated size counter.
- 1-tap presets (`Social`, `Fluido`, `Cinema`) plus granular Resolution (`720p`, `1080p`, `4K`), FPS (`24`, `30`, `60`), Bitrate (`4-50 Mbps`), and Codec (`H.264`, `H.265`) controls.
- Background **Foreground Service** export with a live rotating scalloped portal, GPU wavy circular progress ring, `LinearWavyProgressIndicator`, real-time ETA, and celebration view with direct playback and system Share integration.

---

## Architecture

```mermaid
flowchart TD
    APP[":app<br/>Jetpack Compose UI, Adaptive Editor, Export Studio"]
    DS[":core:designsystem<br/>Material 3 Expressive, Motion Tokens, DataStore"]
    MEDIA[":engine:media<br/>Media3 ExoPlayer/Transformer, Audio DSP, Export Service"]
    SHADERS[":engine:shaders<br/>OpenGL ES 3.0 Color Grading & Transform Shaders"]
    NATIVE[":engine:native<br/>C++20 NDK Waveform & Beat Detection"]
    TIMELINE[":core:timeline<br/>Pure JVM Multi-Track Engine & Undo History"]
    MODEL[":core:model<br/>Pure JVM Project Schema, Bezier & .caly JSON Codec"]

    APP --> DS
    APP --> MEDIA
    APP --> TIMELINE
    APP --> MODEL
    MEDIA --> SHADERS
    MEDIA --> NATIVE
    MEDIA --> MODEL
    SHADERS --> MODEL
    TIMELINE --> MODEL
```

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| Language | Kotlin `2.2.10` + C++20 (NDK `28.2`, CMake `3.22.1`) |
| Build System | Gradle `9.8.2` + Android Gradle Plugin `9.5.3` |
| UI & Motion | Jetpack Compose (`2026.12.00`) + Material 3 Expressive `1.5.0` |
| Media Engine | AndroidX Media3 `1.11.1` (`ExoPlayer` + `Transformer` + `Effect`) |
| Shaders | OpenGL ES 3.0 GLSL fragment shaders |
| Serialization | `kotlinx.serialization` JSON (`.caly` open project format) |
| Persistence | Jetpack DataStore + Android `MediaStore` Gallery output |

---

## Building from Source

### Prerequisites
- **JDK 21** (Temurin / OpenJDK)
- **Android SDK** with NDK `28.2.13676358` and CMake `3.22.1`

### Commands

```bash
# Run pure JVM timeline engine unit tests
./gradlew :core:timeline:test

# Build debug APK
./gradlew :app:assembleDebug

# Build R8-minified release APK (~5.5 MB)
./gradlew :app:assembleRelease
```

---

## Roadmap

| Phase | Scope | Status |
| :--- | :--- | :--- |
| **Phase 1** | Multi-module engine, Material 3 Expressive editor, live multi-track preview, PiP overlays, C++20 audio DSP/beats, hardware Export Studio | Completed |
| **Phase 2** | Keyframe Graph Editor (Bezier), Speed Ramp curves, local `.ttf/.otf` kinetic typography, GLSL scene transitions, multi-layer GL overlay export | Planned |
| **Phase 3** | `.cube` LUTs, RGB/Luma curves, HSL, masks, Chroma Key, adjustment layers, compound clips, automatic 4K proxies | Planned |
| **Phase 4** | On-demand offline AI plugins (`whisper.cpp` captions, local background cutout, audio denoise) & Desktop (PC) port | Planned |

---

## Localization

- Portuguese (Brazil) (`pt-BR`)
- English (`en`)

---

## Contributing & License

Contributions are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

Released under the [MIT License](LICENSE).
