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
import androidx.compose.foundation.verticalScroll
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
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.RgbFilter
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MonarchXApp() }
    }
}

@Composable
@OptIn(UnstableApi::class)
private fun MonarchXApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { ProjectStore(context) }
    val initial = remember { store.loadProject() }
    val clips = remember { mutableStateListOf<EditorClip>().apply { addAll(initial.clips) } }
    val audioTracks = remember { mutableStateListOf<AudioTrack>().apply { addAll(initial.audioTracks) } }
    val textOverlays = remember { mutableStateListOf<TextOverlay>().apply { addAll(initial.textOverlays) } }
    val clipEffects = remember { mutableStateListOf<ClipEffect>().apply { addAll(initial.effects) } }
    var exportSettings by remember { mutableStateOf(initial.exportSettings) }
    var selectedId by remember { mutableStateOf(clips.firstOrNull()?.id) }
    val selected = clips.firstOrNull { it.id == selectedId }
    var playhead by remember { mutableLongStateOf(0L) }
    var playerDuration by remember { mutableLongStateOf(0L) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var showTextDialog by remember { mutableStateOf(false) }
    var overlayDraft by remember { mutableStateOf("") }
    var selectedSpeed by remember(selectedId) { mutableFloatStateOf(selected?.speed ?: 1f) }
    val player = remember { ExoPlayer.Builder(context).build() }
    val exporter = remember {
        VideoExporter(context, { file, galleryUri ->
            exporting = false
            exportMessage = if (galleryUri != null) "Saved to Gallery · Movies/MonarchX" else "Export saved in app storage · ${file.name}"
        }, { error ->
            exporting = false
            exportMessage = "Export failed: $error"
        })
    }

    fun saveProject() = store.saveProject(
        ProjectDocument(clips.toList(), audioTracks.toList(), textOverlays.toList(), clipEffects.toList(),
            initial.transitions, exportSettings)
    )

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val retriever = MediaMetadataRetriever()
            val duration = runCatching {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            }.getOrDefault(0L)
            runCatching { retriever.release() }
            if (duration > 0L) {
                val clip = EditorClip(uri = uri.toString(),
                    name = uri.lastPathSegment?.substringAfterLast('/')?.take(24) ?: "Video",
                    sourceDurationMs = duration)
                clips.add(clip)
                selectedId = clip.id
            }
        }
        saveProject()
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val retriever = MediaMetadataRetriever()
            val duration = runCatching {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            }.getOrDefault(0L)
            runCatching { retriever.release() }
            if (duration > 0L) audioTracks.add(AudioTrack(uri = uri.toString(),
                name = uri.lastPathSegment?.substringAfterLast('/')?.take(24) ?: "Audio",
                durationMs = duration))
        }
        saveProject()
    }

    DisposableEffect(player) {
        onDispose { exporter.cancel(); player.release() }
    }
    LaunchedEffect(selectedId) {
        val clip = selected ?: return@LaunchedEffect
        player.stop()
        player.setMediaItem(MediaItem.Builder().setUri(Uri.parse(clip.uri))
            .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(clip.startMs).setEndPositionMs(clip.endMs).build()).build())
        player.setPlaybackSpeed(clip.speed.coerceIn(0.25f, 4f))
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
            delay(150)
        }
    }
    LaunchedEffect(clips.toList(), audioTracks.toList(), textOverlays.toList(), clipEffects.toList(), exportSettings) { saveProject() }
    LaunchedEffect(selectedId, clipEffects.toList()) {
        val active = clipEffects.firstOrNull { it.clipId == selectedId }?.effect ?: VideoEffect.NONE
        player.setVideoEffects(if (active == VideoEffect.MONOCHROME) listOf(RgbFilter.createGrayscaleFilter()) else emptyList())
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFB9A0FF),
        background = Color(0xFF101014), surface = Color(0xFF1A1A22))) {
        Scaffold(containerColor = Color(0xFF101014)) { padding ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("MONARCHX", style = MaterialTheme.typography.titleLarge)
                        Text("Native editing studio · 0.5.1", color = Color.LightGray,
                            style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { saveProject(); exportMessage = "Project saved" }) {
                        Icon(Icons.Default.Save, "Save project")
                    }
                    IconButton(onClick = { videoPicker.launch(arrayOf("video/*")) }) {
                        Icon(Icons.Default.Add, "Import videos")
                    }
                }
                Text("LIVE VIDEO PREVIEW", style = MaterialTheme.typography.labelLarge, color = Color(0xFFB9A0FF))
                Box(Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 320.dp)
                    .aspectRatio(16f / 9f).background(Color.Black, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center) {
                    if (selected != null) {
                        AndroidView(factory = { PlayerView(it).apply { setPlayer(player); useController = true } },
                            update = { it.player = player }, modifier = Modifier.fillMaxSize())
                        val activeOverlay = textOverlays.lastOrNull { playhead in it.startMs..it.endMs }
                        if (activeOverlay != null) {
                            Text(activeOverlay.text, color = Color(activeOverlay.colorArgb.toULong()),
                                style = MaterialTheme.typography.headlineMedium,
                                modifier = Modifier.align(Alignment.Center))
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Movie, null, tint = Color(0xFFB9A0FF), modifier = Modifier.size(48.dp))
                            Text("Import videos to start editing")
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("PLAYHEAD  ${TimelineEditor.formatTime(playhead)}", Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium)
                    Text(TimelineEditor.formatTime(playerDuration), color = Color.LightGray,
                        style = MaterialTheme.typography.labelSmall)
                }
                Slider(value = playhead.coerceAtMost(playerDuration.coerceAtLeast(1L)).toFloat(),
                    onValueChange = { playhead = it.toLong(); player.seekTo(playhead) },
                    valueRange = 0f..playerDuration.coerceAtLeast(1L).toFloat(),
                    enabled = selected != null && playerDuration > 0L)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                        val clip = selected ?: return@FilledTonalButton
                        val cut = clip.startMs + (playhead * clip.speed).toLong()
                        val pieces = TimelineEditor.split(clip, cut) ?: return@FilledTonalButton
                        val index = clips.indexOfFirst { it.id == clip.id }
                        if (index >= 0) { clips.removeAt(index); clips.addAll(index, pieces); selectedId = pieces.first().id }
                    }, enabled = selected != null && playhead > 0L && playhead < playerDuration) {
                        Icon(Icons.Default.ContentCut, null); Text("Split")
                    }
                    OutlinedButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                        selected?.let { clips.removeAll { c -> c.id == it.id }; selectedId = clips.firstOrNull()?.id }
                    }, enabled = selected != null) {
                        Icon(Icons.Default.Delete, null); Text("Remove")
                    }
                    Spacer(Modifier.weight(1f))
                    Button(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                        exporting = true; exportMessage = "Rendering video and audio…"
                        exporter.export(clips.toList(), audioTracks.toList(), clipEffects.toList(), exportSettings)
                    }, enabled = clips.isNotEmpty() && !exporting) {
                        Icon(Icons.Default.FileDownload, null); Text("Export")
                    }
                }
                Text("VIDEO TRACK · ${clips.size}", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    clips.forEach { clip ->
                        FilterChip(selected = clip.id == selectedId, onClick = { selectedId = clip.id },
                            label = { Text(clip.name, maxLines = 1) })
                    }
                    if (clips.isEmpty()) Text("No clips yet", color = Color.Gray)
                }
                selected?.let { clip ->
                    Text("TRIM · ${TimelineEditor.formatTime(clip.startMs)} – ${TimelineEditor.formatTime(clip.endMs)}",
                        style = MaterialTheme.typography.labelSmall)
                    var trimStart by remember(clip.id, clip.startMs) { mutableFloatStateOf(clip.startMs.toFloat()) }
                    var trimEnd by remember(clip.id, clip.endMs) { mutableFloatStateOf(clip.endMs.toFloat()) }
                    Slider(value = trimStart.coerceAtMost(trimEnd - 100f),
                        onValueChange = { trimStart = it },
                        valueRange = 0f..clip.sourceDurationMs.toFloat().coerceAtLeast(100f))
                    Slider(value = trimEnd.coerceAtLeast(trimStart + 100f),
                        onValueChange = { trimEnd = it },
                        valueRange = 0f..clip.sourceDurationMs.toFloat().coerceAtLeast(100f))
                    OutlinedButton(onClick = {
                        TimelineEditor.trim(clip, trimStart.toLong(), trimEnd.toLong())?.let { updated ->
                            val i = clips.indexOfFirst { it.id == clip.id }; if (i >= 0) clips[i] = updated
                        }
                    }) { Text("Apply trim") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("FILTER", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                        val monochrome = clipEffects.any { it.clipId == clip.id && it.effect == VideoEffect.MONOCHROME }
                        FilterChip(selected = monochrome, onClick = {
                            clipEffects.removeAll { it.clipId == clip.id }
                            if (!monochrome) clipEffects.add(ClipEffect(clip.id, VideoEffect.MONOCHROME))
                        }, label = { Text("Monochrome") })
                    }
                    Text("PLAYBACK SPEED · ${"%.2f".format(selectedSpeed)}×",
                        style = MaterialTheme.typography.labelSmall)
                    Slider(value = selectedSpeed, onValueChange = {
                        selectedSpeed = it; player.setPlaybackSpeed(it)
                    }, onValueChangeFinished = {
                        val i = clips.indexOfFirst { it.id == clip.id }
                        if (i >= 0) clips[i] = clips[i].copy(speed = selectedSpeed)
                    }, valueRange = 0.25f..4f)
                }
                Text("EXPORT SIZE", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("720p" to (1280 to 720), "1080p" to (1920 to 1080), "1440p" to (2560 to 1440)).forEach { preset ->
                        FilterChip(
                            selected = exportSettings.width == preset.second.first && exportSettings.height == preset.second.second,
                            onClick = { exportSettings = exportSettings.copy(width = preset.second.first, height = preset.second.second) },
                            label = { Text(preset.first) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("AUDIO TRACKS · ${audioTracks.size}", Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }) { Text("＋ Add audio") }
                }
                if (audioTracks.isNotEmpty()) {
                    audioTracks.forEach { track ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(track.name, Modifier.weight(1f), maxLines = 1,
                                style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { audioTracks.remove(track) }) { Text("Remove") }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TEXT OVERLAYS · ${textOverlays.size}", Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge)
                    FilledTonalButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { showTextDialog = true }) { Text("＋ Add text") }
                }
                textOverlays.forEach { overlay ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${overlay.text} · ${overlay.startMs}–${overlay.endMs} ms",
                            Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { textOverlays.remove(overlay) }) { Text("Remove") }
                    }
                }
                if (exportMessage != null) Text(exportMessage!!, color = Color(0xFFB9A0FF),
                    style = MaterialTheme.typography.bodySmall)
                Text("Text is visible in the live preview only and is not burned into the exported video.",
                    color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    if (showTextDialog) {
        AlertDialog(onDismissRequest = { showTextDialog = false },
            title = { Text("Add text overlay") },
            text = { OutlinedTextField(value = overlayDraft, onValueChange = { overlayDraft = it },
                label = { Text("Text") }, placeholder = { Text("Type your overlay…") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp), singleLine = false) },
            confirmButton = {
                FilledTonalButton(onClick = {
                    if (overlayDraft.isNotBlank()) textOverlays.add(TextOverlay(text = overlayDraft,
                        startMs = playhead, endMs = playhead + 3000L))
                    overlayDraft = ""; showTextDialog = false
                }) { Text("Add to preview") }
            },
            dismissButton = { TextButton(onClick = { showTextDialog = false }) { Text("Cancel") } })
    }
}
