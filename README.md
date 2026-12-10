# VIRALCUT AI (Android)

Native Kotlin + Jetpack Compose + Material 3 short-form video clipping workspace for Android (API 26–35+, optimized for 12 GB RAM devices such as iQOO Z10 Turbo Pro running Android 16).

## Current Implementation Status — Phase 1 (Foundation)

### Implemented
- **Modular Gradle Architecture (`libs.versions.toml`)**:
  - `:app` — Hilt entry point, adaptive Compose shell (`NavigationBar` on phones, `NavigationRail` on >=600dp screens)
  - `:core:common` — Domain models, `YouTubeUrlValidator`, `ClipTimeMath`, formatters, Hilt dispatchers
  - `:core:designsystem` — Dark navy/charcoal theme with violet & electric-purple accents
  - `:core:database` — Room database (`projects`, `clip_candidates`, `export_history`, `processing_jobs`, `ai_models`) and `ProjectRepository`
  - `:core:storage` — `StatFs` storage monitor, SAF URI permission validation, cache cleanup, DataStore `UserPreferencesRepository`
  - `:core:network` — HTTPS `OkHttpClient` + `YouTubeMetadataClient` (permitted public oEmbed + optional user-configured YouTube Data API v3 key)
  - `:core:media` — `MediaSourceProvider` abstraction + `LocalVideoSourceProvider` using `MediaMetadataRetriever` & `MediaExtractor` without copying large source files
  - `:core:ai` — `HighlightDetectionEngine`, `SpeechTranscriptionEngine`, `ModelRuntime` interfaces
  - `:core:modelmanager` — `ModelCatalogRepository`, `ModelIntegrityVerifier` (SHA-256), device RAM & storage readiness checks
  - `:core:permissions` — Android 8–16 runtime media/notification permission helpers
  - `:feature:home`, `:feature:create`, `:feature:projects`, `:feature:editor`, `:feature:captions`, `:feature:models`, `:feature:settings`
- **Unit Tests**:
  - `YouTubeUrlValidatorTest`, `ClipTimeMathTest` (`:core:common`)
  - `ViralCutDatabaseTest` (`:core:database` via Robolectric)
  - `YouTubeMetadataClientTest` (`:core:network` via `MockWebServer`)
  - `ModelIntegrityVerifierTest` (`:core:modelmanager`)
- **CI/CD**:
  - `.github/workflows/android-build.yml` (push to `main`, PRs, manual dispatch -> unit tests + `assembleDebug` + APK artifact)
  - `.github/workflows/android-release.yml` (optional signed release build using GitHub Secrets)

### Planned in Upcoming Phases (Not Yet Integrated)
- **Phase 2 — Real Video Editing**: AndroidX Media3 Transformer trimming, 9:16 / 16:9 / 1:1 cropping, split-screen/facecam layouts, real MP4 export to `MediaStore`, cancellation & progress.
- **Phase 3 — Local AI**: Resumable model downloads with SHA-256 verification, `whisper.cpp` JNI speech transcription, sequential on-device LLM/heuristic highlight analysis.
- **Phase 4 — Creator Features**: Auto-rendered caption overlays, hook title rendering, batch clip export.
- **Phase 5 — Optimization & Release**: End-to-end device profiling on Android 16 (12 GB RAM), crash reporting, release verification.

## Media Access & Privacy Policy
- YouTube URLs are validated and inspected for official metadata only (`oEmbed` / optional user-provided Data API v3 key). A YouTube URL does **not** grant downloadable MP4 stream access; the app never bypasses DRM or platform access controls.
- Users import their own local videos (`MP4`, `MOV`, `MKV`) via Android Storage Access Framework or Photo Picker without copying multi-GB videos unnecessarily.
- No API keys or signing credentials are hardcoded or committed.

## Build Instructions

### Prerequisites
- JDK 17 (Temurin or Android Studio JBR)
- Android SDK Platform 35 & Build Tools 35.0.0
- Gradle 8.11.1 (if `gradle/wrapper/gradle-wrapper.jar` is not yet generated, run `gradle wrapper --gradle-version 8.11.1` once)

### Build & Test Commands
```bash
# Run all JVM unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```
Expected debug APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Optional API Key Configuration
1. Do **not** add API keys to source control.
2. Inside the app, open **Settings -> Optional YouTube Data API v3 Key** to store your personal key in app-private DataStore preferences for video duration lookup.

## Signed Release Secrets (GitHub Actions)
Configure these repository secrets in GitHub before running `android-release.yml`:
- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

## Troubleshooting
- **`gradle-wrapper.jar` missing**: Run `gradle wrapper --gradle-version 8.11.1` with Gradle installed locally, or run the included GitHub Actions workflow which bootstraps the wrapper automatically.
- **Source file missing in My Projects**: Android temporary Photo Picker URI grants can expire across reboots; use **Files (SAF)** or open the project to re-link the local file.
