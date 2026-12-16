package com.monarchx.editor

import android.content.Context
import android.net.Uri
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Effects
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbFilter
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File

@OptIn(UnstableApi::class)
class VideoExporter(
    context: Context,
    private val onFinished: (File, Uri?) -> Unit,
    private val onError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private var transformer: Transformer? = null
    private var activeOutput: File? = null

    fun export(clip: EditorClip) = export(listOf(clip))

    fun export(
        clips: List<EditorClip>,
        audioTracks: List<AudioTrack> = emptyList(),
        clipEffects: List<ClipEffect> = emptyList(),
        settings: ExportSettings = ExportSettings()
    ) {
        if (clips.isEmpty()) {
            onError("Add at least one clip before exporting")
            return
        }
        cancel()
        val output = File(
            appContext.getExternalFilesDir(null) ?: appContext.filesDir,
            "MonarchX-${System.currentTimeMillis()}.mp4"
        )
        activeOutput = output
        val profile = settings.validated()

        val editedVideos = clips.map { clip ->
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(clip.uri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.startMs)
                        .setEndPositionMs(clip.endMs)
                        .build()
                ).build()
            val visualEffects = mutableListOf<androidx.media3.common.Effect>()
            when (clipEffects.firstOrNull { it.clipId == clip.id }?.effect ?: VideoEffect.NONE) {
                VideoEffect.MONOCHROME -> visualEffects += RgbFilter.createGrayscaleFilter()
                else -> Unit
            }
            EditedMediaItem.Builder(mediaItem)
                .setEffects(Effects(emptyList(), visualEffects))
                .build()
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        // Media3 infers the tracks present in each edited item.
        sequences += EditedMediaItemSequence.Builder(editedVideos).build()

        if (profile.includeAudio) {
            audioTracks.filter { it.durationMs > 0L }.forEach { track ->
                val audioItem = MediaItem.Builder().setUri(Uri.parse(track.uri))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(track.sourceOffsetMs.coerceAtLeast(0L))
                            .setEndPositionMs((track.sourceOffsetMs + track.durationMs).coerceAtLeast(track.sourceOffsetMs + 1L))
                            .build()
                    ).build()
                val audioSequenceBuilder = EditedMediaItemSequence.Builder(listOf(EditedMediaItem.Builder(audioItem).build()))
                if (track.startMs > 0L) audioSequenceBuilder.addGap(track.startMs * 1000L)
                sequences += audioSequenceBuilder.build()
            }
        }

        val outputPresentation = Presentation.createForWidthAndHeight(
            profile.width, profile.height, Presentation.LAYOUT_SCALE_TO_FIT
        )
        val composition = Composition.Builder(sequences)
            .setEffects(Effects(emptyList(), listOf(outputPresentation)))
            .build()

        transformer = Transformer.Builder(appContext)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    transformer = null
                    activeOutput = null
                    onFinished(output, publishToGallery(output))
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    transformer = null
                    activeOutput?.delete()
                    activeOutput = null
                    onError(exportException.message ?: "Video export failed")
                }
            }).build()

        runCatching { transformer?.start(composition, output.absolutePath) }
            .onFailure {
                transformer = null
                output.delete()
                activeOutput = null
                onError(it.message ?: "Could not start export")
            }
    }


    private fun publishToGallery(file: File): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/MonarchX")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = appContext.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return runCatching {
            resolver.openOutputStream(uri)?.use { destination ->
                file.inputStream().use { source -> source.copyTo(destination) }
            } ?: error("Could not open Gallery destination")
            val ready = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            resolver.update(uri, ready, null, null)
            uri
        }.getOrElse {
            resolver.delete(uri, null, null)
            null
        }
    }

    fun cancel() {
        transformer?.cancel()
        transformer = null
        activeOutput?.delete()
        activeOutput = null
    }
}
