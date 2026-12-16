# MonarchX

Native Android video editor built with Kotlin, Jetpack Compose and AndroidX Media3.

## Working editor features
- Import multiple video clips and audio files using Android's document picker.
- Preview video, scrub the playhead, select clips, split, trim and remove.
- Per-clip playback-speed control (0.25x–4x) in the preview.
- Multi-clip MP4 export with imported audio tracks composed alongside the video.
- Add timed text overlays and preview them over the selected clip.
- Save and restore clips, audio tracks and text overlays locally.

## Project foundations
- Keyframe interpolation and Bezier easing models.
- Project document schema for effects, transitions and export profiles.
- Timeline and animation unit tests.
- GitHub Actions debug APK build.

## Current limitations
- Speed changes are applied to preview and stored per clip; speed-ramped export is not yet wired.
- Audio tracks are mixed from the beginning of the video. Per-track placement, volume automation and fades are not yet implemented.
- Text overlays preview in the editor but are not yet burned into exported video.
- Visual filters, transitions, animated keyframes, advanced export resolution/bitrate controls, and public Downloads/gallery export remain unfinished.
- Crossfade transitions are not supported by the current Media3 Composition API.
- The app has passed a CI debug build, but still needs real-device playback/export testing before release.

## Build
Open in Android Studio with Android SDK 35 and JDK 17, or run `gradle assembleDebug`.
