# MonarchX

A native Android video-editor project built with Kotlin, Jetpack Compose and AndroidX Media3.

## Implemented foundation
- Android-native Compose editor workspace
- Multi-video import through Android's document picker
- Media3 preview playback and playhead scrubbing
- Clip selection, split, trim and removal
- Local project autosave for clip timelines
- Multi-clip concatenation export using Media3 Transformer
- Project document schema for audio tracks, text overlays, keyframes, effects, transitions and export settings
- Keyframe interpolation engine and cubic-Bezier-style easing model
- Unit tests for timeline splitting and keyframe interpolation
- GitHub Actions debug-build workflow

## In progress / model foundations only
The following data structures are present, but their full editing UI and rendering pipeline are not yet complete:
- Audio tracks, volume and fade metadata
- Text overlays, font URI, fill/outline/shadow properties
- Per-clip effects and transition metadata
- Export profile metadata (resolution, frame rate, bitrate)
- Keyframe tracks for position, scale, rotation and opacity

## Build
Open in Android Studio with Android SDK 35 and JDK 17, or run:
`gradle assembleDebug`

## Important limitations
- Multi-clip export currently concatenates trimmed video clips; it does not yet composite audio layers, animated text, transitions, or effects.
- Export profile fields are project metadata and are not all applied to the encoder yet.
- No APK is considered release-ready until the CI build succeeds and the app is tested on real Android devices.
