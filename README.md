# MonarchX

[![Android build](https://github.com/blaznar-helpering/MonarchX/actions/workflows/android.yml/badge.svg)](https://github.com/blaznar-helpering/MonarchX/actions/workflows/android.yml)

[![Download APK](https://img.shields.io/badge/Download-monarchX.apk-6C4CE6?style=for-the-badge&logo=android)](https://github.com/blaznar-helpering/MonarchX/releases/download/latest-debug/monarchX.apk)

**[⬇ Download monarchX.apk](https://github.com/blaznar-helpering/MonarchX/releases/download/latest-debug/monarchX.apk)**

The link above downloads the APK file directly. GitHub Actions also keeps a ZIP artifact for 30 days. These are debug builds for testing, not signed Play Store releases.

Native Android video editor built with Kotlin, Jetpack Compose and AndroidX Media3.

## Implemented
- Import multiple video clips and audio files through Android's document picker.
- Video preview, scrubbing, clip selection, split, trim and remove.
- Per-clip playback speed control in preview.
- Multi-clip MP4 export.
- Imported audio sequences mixed with the video composition, including timeline start offsets.
- Per-clip monochrome filter in preview and export.
- Export canvas size selection infrastructure (current default 1920×1080).
- Timed text overlays preview in the editor.
- Save and restore clips, audio tracks, text overlays, clip effects and export profile metadata.

## Still in progress
- Text overlays remain preview-only and are not included in exported videos.
- Audio gain, fade automation and preview mixing controls are not yet complete.
- Per-clip speed is previewed but not yet applied to export.
- Sepia, vintage, blur and contrast are model options but are not all implemented as render effects.
- Transitions and crossfades are not implemented.
- Frame-rate and bitrate options are stored but not yet applied to the encoder.
- Gallery publishing is implemented in the exporter; verify it on a real Android device.

## Build and verification
Open the project in Android Studio with Android SDK 35 and JDK 17, or run `gradle assembleDebug`.
GitHub Actions builds the APK as `monarchX.apk`, uploads a ZIP artifact, and publishes the APK as a downloadable asset at the direct link above after successful builds on `main`. Real-device export/playback tests are still required.
