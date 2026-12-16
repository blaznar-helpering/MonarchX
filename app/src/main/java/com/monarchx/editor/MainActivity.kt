package com.monarchx.editor

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MonarchXApp() }
    }
}

@Composable
private fun MonarchXApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { ProjectStore(context) }
    val clips = remember { mutableStateListOf<EditorClip>().apply { addAll(store.load()) } }
    var selectedId by remember { mutableStateOf(clips.firstOrNull()?.id) }
    val selected = clips.firstOrNull { it.id == selectedId }
    var playhead by remember { mutableLongStateOf(0L) }
    var playerDuration by remember { mutableLongStateOf(0L) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    val player = remember { ExoPlayer.Builder(context).build() }
    val exporter = remember {
        VideoExporter(context, { file ->
            exporting = false
            exportMessage = "Export saved: ${file.name} (app storage)"
        }, { error ->
            exporting = false
            exportMessage = "Export failed: $error"
        })
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val metadata = MediaMetadataRetriever()
            val duration = runCatching {
                metadata.setDataSource(context, uri)
                metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            }.getOrDefault(0L)
            runCatching { metadata.release() }
            if (duration > 0L) {
                val clip = EditorClip(
                    uri = uri.toString(),
                    name = uri.lastPathSegment?.substringAfterLast('/')?.take(24) ?: "Video clip",
                    sourceDurationMs = duration
                )
                clips.add(clip)
                selectedId = clip.id
            }
        }
        store.save(clips)
    }

    DisposableEffect(player) {
        onDispose { exporter.cancel(); player.release() }
    }
    LaunchedEffect(selectedId) {
        val clip = selected ?: return@LaunchedEffect
        player.stop()
        player.setMediaItem(
            MediaItem.Builder().setUri(Uri.parse(clip.uri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.startMs)
                        .setEndPositionMs(clip.endMs)
                        .build()
                ).build()
        )
        player.prepare()
        player.seekTo(0L)
        playerDuration = clip.durationMs
        playhead = 0L
    }
    LaunchedEffect(player, selectedId) {
        while (true) {
            if (player.isPlaying || player.playbackState == Player.STATE_READY) {
                playhead = player.currentPosition
                if (player.duration > 0L) playerDuration = player.duration
            }
            kotlinx.coroutines.delay(150)
        }
    }
    LaunchedEffect(clips.toList()) { store.save(clips) }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFFB9A0FF), background = Color(0xFF101014),
        surface = Color(0xFF1A1A22)
    )) {
        Scaffold(containerColor = Color(0xFF101014)) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("MONARCHX", style = MaterialTheme.typography.titleLarge)
                        Text("Mobile editing studio · 0.3.0", color = Color.LightGray,
                            style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { store.save(clips) }) {
                        Icon(Icons.Default.Save, "Save project")
                    }
                    IconButton(onClick = { picker.launch(arrayOf("video/*")) }) {
                        Icon(Icons.Default.Add, "Import videos")
                    }
                }
                Box(
                    Modifier.fillMaxWidth().weight(1f)
                        .background(Color.Black, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected != null) {
                        AndroidView(
                            factory = { PlayerView(it).apply { this.player = player; useController = true } },
                            update = { it.player = player },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Movie, null, tint = Color(0xFFB9A0FF),
                                modifier = Modifier.size(48.dp))
                            Text("Import videos to start editing")
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("PLAYHEAD  ${TimelineEditor.formatTime(playhead)}",
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    Text(TimelineEditor.formatTime(playerDuration),
                        color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = playhead.coerceAtMost(playerDuration.coerceAtLeast(1L)).toFloat(),
                    onValueChange = { playhead = it.toLong(); player.seekTo(playhead) },
                    valueRange = 0f..playerDuration.coerceAtLeast(1L).toFloat(),
                    enabled = selected != null && playerDuration > 0L
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            val clip = selected ?: return@FilledTonalButton
                            val cutSource = clip.startMs + (playhead * clip.speed).toLong()
                            val pieces = TimelineEditor.split(clip, cutSource) ?: return@FilledTonalButton
                            val index = clips.indexOfFirst { it.id == clip.id }
                            if (index >= 0) {
                                clips.removeAt(index)
                                clips.addAll(index, pieces)
                                selectedId = pieces.first().id
                            }
                        }, enabled = selected != null && playhead > 0L && playhead < playerDuration
                    ) {
                        Icon(Icons.Default.ContentCut, null)
                        Spacer(Modifier.width(4.dp)); Text("Split")
                    }
                    OutlinedButton(
                        onClick = {
                            selected?.let { clip ->
                                clips.removeAll { it.id == clip.id }
                                selectedId = clips.firstOrNull()?.id
                            }
                        }, enabled = selected != null
                    ) {
                        Icon(Icons.Default.Delete, null)
                        Spacer(Modifier.width(4.dp)); Text("Remove")
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            selected?.let {
                                exporting = true
                                exportMessage = "Exporting selected clip…"
                                exporter.export(clips.toList())
                            }
                        }, enabled = selected != null && !exporting
                    ) {
                        Icon(Icons.Default.FileDownload, null)
                        Spacer(Modifier.width(4.dp)); Text("Export")
                    }
                }
                Text("CLIPS · ${clips.size}", style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    clips.forEach { clip ->
                        FilterChip(
                            selected = clip.id == selectedId,
                            onClick = { selectedId = clip.id },
                            label = { Text(clip.name, maxLines = 1) }
                        )
                    }
                    if (clips.isEmpty()) Text("No clips yet", color = Color.Gray)
                }
                selected?.let { clip ->
                    Text("TRIM · in ${TimelineEditor.formatTime(clip.startMs)} · out ${TimelineEditor.formatTime(clip.endMs)}",
                        style = MaterialTheme.typography.labelSmall)
                    var trimStart by remember(clip.id, clip.startMs) { mutableFloatStateOf(clip.startMs.toFloat()) }
                    var trimEnd by remember(clip.id, clip.endMs) { mutableFloatStateOf(clip.endMs.toFloat()) }
                    Slider(
                        value = trimStart.coerceAtMost(trimEnd - 100f),
                        onValueChange = { trimStart = it },
                        valueRange = 0f..clip.sourceDurationMs.toFloat().coerceAtLeast(100f)
                    )
                    Slider(
                        value = trimEnd.coerceAtLeast(trimStart + 100f),
                        onValueChange = { trimEnd = it },
                        valueRange = 0f..clip.sourceDurationMs.toFloat().coerceAtLeast(100f)
                    )
                    OutlinedButton(onClick = {
                        TimelineEditor.trim(clip, trimStart.toLong(), trimEnd.toLong())?.let { updated ->
                            val index = clips.indexOfFirst { it.id == clip.id }
                            if (index >= 0) clips[index] = updated
                        }
                    }) { Text("Apply trim") }
                }
                if (exportMessage != null) {
                    Text(exportMessage!!, color = Color(0xFFB9A0FF),
                        style = MaterialTheme.typography.bodySmall)
                }
                Text("Projects auto-save locally. Export concatenates clips in timeline order. Advanced overlays and audio mixing are being integrated.",
                    color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
