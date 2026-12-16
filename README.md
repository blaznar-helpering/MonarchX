# MonarchX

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
- Text overlays are not yet burned into the exported video.
- Audio gain, fade automation and preview mixing controls are not yet complete.
- Per-clip speed is previewed but not yet applied to export.
- Sepia, vintage, blur and contrast are model options but are not all implemented as render effects.
- Transitions and crossfades are not implemented.
- Frame-rate and bitrate options are stored but not yet applied to the encoder.
- Export currently saves into app-specific storage; public Downloads/gallery sharing is not wired yet.

## Build and verification
Open the project in Android Studio with Android SDK 35 and JDK 17, or run `gradle assembleDebug`.
The GitHub Actions debug build must pass after the latest changes; real-device export/playback tests are still required.
