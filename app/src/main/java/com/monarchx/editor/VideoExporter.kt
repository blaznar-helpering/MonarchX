package com.monarchx.editor

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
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

    fun export(clip: EditorClip) {
        val output = File(appContext.getExternalFilesDir(null), "MonarchX-${System.currentTimeMillis()}.mp4")
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(clip.uri))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.startMs)
                    .setEndPositionMs(clip.endMs)
                    .build()
            ).build()

        transformer = Transformer.Builder(appContext)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    transformer = null
                    onFinished(output)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    transformer = null
                    output.delete()
                    onError(exportException.message ?: "Video export failed")
                }
            }).build()
        runCatching {
            transformer?.start(EditedMediaItem.Builder(mediaItem).build(), output.absolutePath)
        }.onFailure {
            transformer = null
            output.delete()
            onError(it.message ?: "Could not start export")
        }
    }

    fun cancel() {
        transformer?.cancel()
        transformer = null
    }
}
