# MonarchX

[![Android build](https://github.com/blaznar-helpering/MonarchX/actions/workflows/android.yml/badge.svg)](https://github.com/blaznar-helpering/MonarchX/actions/workflows/android.yml)

[![Download APK](https://img.shields.io/badge/Download-Latest%20APK-6C4CE6?style=for-the-badge&logo=android)](https://github.com/blaznar-helpering/MonarchX/actions/workflows/android.yml)

**Download:** Open the latest successful **Android build** run above and download the `MonarchX-debug-apk` artifact. GitHub Actions builds are debug APKs for testing, not a signed Play Store release. The workflow keeps each APK artifact for 30 days.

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
- Text overlays are not yet burned into the exported video and never will be.
- Audio gain, fade automation and preview mixing controls are not yet complete.
- Per-clip speed is previewed but not yet applied to export.
- Sepia, vintage, blur and contrast are model options but are not all implemented as render effects.
- Transitions and crossfades are not implemented.
- Frame-rate and bitrate options are stored but not yet applied to the encoder.
- Text overlays intentionally remain preview-only and are not burned into exports.
- Audio gain/fade automation, exported speed changes, additional filters, transitions, and encoder frame-rate/bitrate controls are still in progress.
- Gallery publishing is implemented in the exporter; verify it on a real Android device.

## Build and verification
Open the project in Android Studio with Android SDK 35 and JDK 17, or run `gradle assembleDebug`.
GitHub Actions builds `app-debug.apk` and uploads it as the `MonarchX-debug-apk` artifact. Real-device export/playback tests are still required.
