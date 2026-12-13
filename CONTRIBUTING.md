# Contributing to CalyStudio

Thanks for your interest in contributing to **CalyStudio**!

## Architecture Rules

CalyStudio is structured to keep core domain logic independent from Android UI so the engine can expand to desktop in future releases:

- `:core:model` and `:core:timeline` must remain pure Kotlin/JVM modules with zero Android framework imports.
- `:core:designsystem` holds Material 3 Expressive theming, motion curves, and reusable UI primitives.
- `:engine:native` contains C++20 NDK DSP routines (waveform peak extraction and beat detection).
- `:engine:shaders` contains OpenGL ES 3.0 zero-copy fragment shaders and Media3 frame effects.
- `:engine:media` wraps AndroidX Media3 (`ExoPlayer`, `Transformer`), live/export audio DSP, hardware profiling, and project persistence.
- `:app` ties everything together with Jetpack Compose navigation and adaptive portrait/landscape editor screens.

## Local Verification

Before opening a pull request, make sure core tests and the app build pass locally:

```bash
./gradlew :core:timeline:test
./gradlew :app:assembleDebug
```

## Commit Style

Please use clean, atomic [Conventional Commits](https://www.conventionalcommits.org/):

- `feat(scope): short summary`
- `fix(scope): short summary`
- `refactor(scope): short summary`
- `perf(scope): short summary`
- `docs: short summary`
- `test(scope): short summary`
