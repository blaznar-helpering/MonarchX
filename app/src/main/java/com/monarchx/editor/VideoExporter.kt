package com.monarchx.editor

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File

class VideoExporter(
    context: Context,
    private val onFinished: (File) -> Unit,
    private val onError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private var transformer: Transformer? = null
    private var activeOutput: File? = null

    fun export(clip: EditorClip) = export(listOf(clip), emptyList())

    /** Exports the video sequence with any imported audio tracks mixed over it. */
    fun export(clips: List<EditorClip>, audioTracks: List<AudioTrack> = emptyList()) {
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

        val videoItems = clips.map { clip ->
            val item = MediaItem.Builder().setUri(Uri.parse(clip.uri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.startMs)
                        .setEndPositionMs(clip.endMs)
                        .build()
                ).build()
            EditedMediaItem.Builder(item).build()
        }
        val videoSequence = EditedMediaItemSequence.withAudioAndVideoFrom(videoItems)
        val sequences = mutableListOf(videoSequence)

        audioTracks.filter { it.durationMs > 0L }.forEach { track ->
            val audioItem = MediaItem.Builder().setUri(Uri.parse(track.uri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(track.sourceOffsetMs)
                        .setEndPositionMs(track.sourceOffsetMs + track.durationMs)
                        .build()
                ).build()
            val editedAudio = EditedMediaItem.Builder(audioItem).build()
            sequences += EditedMediaItemSequence.withAudioFrom(listOf(editedAudio))
                .buildUpon().setIsLooping(false).build()
        }
        val composition = Composition.Builder(sequences).build()

        transformer = Transformer.Builder(appContext)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    transformer = null
                    activeOutput = null
                    onFinished(output)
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

    fun cancel() {
        transformer?.cancel()
        transformer = null
        activeOutput?.delete()
        activeOutput = null
    }
}
