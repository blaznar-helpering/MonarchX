package com.monarchx.editor

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.ImageView
import com.bumptech.glide.Glide
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
    val imageOverlays = remember { mutableStateListOf<ImageOverlay>().apply { addAll(initial.imageOverlays) } }
    val clipEffects = remember { mutableStateListOf<ClipEffect>().apply { addAll(initial.effects) } }
    var exportSettings by remember { mutableStateOf(initial.exportSettings) }
    var selectedId by remember { mutableStateOf(clips.firstOrNull()?.id) }
    val selected = clips.firstOrNull { it.id == selectedId }
    var playhead by remember { mutableLongStateOf(0L) }
    var playerDuration by remember { mutableLongStateOf(0L) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var selectedOverlayId by remember { mutableStateOf(textOverlays.lastOrNull()?.id) }
    var selectedImageOverlayId by remember { mutableStateOf(imageOverlays.lastOrNull()?.id) }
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
        ProjectDocument(clips.toList(), audioTracks.toList(), textOverlays.toList(), imageOverlays.toList(),
            clipEffects.toList(), initial.transitions, exportSettings)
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
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = uri.lastPathSegment?.substringAfterLast('/')?.take(28) ?: "Image or GIF"
            val overlay = ImageOverlay(uri = uri.toString(), name = name, startMs = playhead, endMs = playhead + 3000L)
            imageOverlays.add(overlay)
            selectedImageOverlayId = overlay.id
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
    LaunchedEffect(clips.toList(), audioTracks.toList(), textOverlays.toList(), imageOverlays.toList(), clipEffects.toList(), exportSettings) { saveProject() }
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
                BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    .background(Color.Black, RoundedCornerShape(14.dp))) {
                    if (selected != null) {
                        AndroidView(factory = { PlayerView(it).apply { setPlayer(player); useController = false } },
                            update = { it.player = player }, modifier = Modifier.fillMaxSize())
                        val density = androidx.compose.ui.platform.LocalDensity.current.density
                        imageOverlays.filter { playhead in it.startMs..it.endMs }.forEach { overlay ->
                            key(overlay.id) {
                                Box(
                                    Modifier.align(Alignment.Center)
                                        .fillMaxWidth(overlay.scale.coerceIn(0.15f, 0.95f))
                                        .heightIn(max = 240.dp)
                                        .offset(x = (overlay.x * maxWidth.value).dp, y = (overlay.y * maxHeight.value).dp)
                                        .then(if (selectedImageOverlayId == overlay.id) Modifier.background(Color(0x223B2C68), RoundedCornerShape(6.dp)) else Modifier)
                                        .pointerInput(overlay.id) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val i = imageOverlays.indexOfFirst { it.id == overlay.id }
                                                if (i >= 0) {
                                                    imageOverlays[i] = overlay.copy(
                                                        x = (overlay.x + dragAmount.x / size.width.coerceAtLeast(1)).coerceIn(-0.8f, 0.8f),
                                                        y = (overlay.y + dragAmount.y / size.height.coerceAtLeast(1)).coerceIn(-0.8f, 0.8f))
                                                    selectedImageOverlayId = overlay.id
                                                }
                                            }
                                        }
                                ) {
                                    AndroidView(factory = { ctx -> ImageView(ctx).apply {
                                        scaleType = ImageView.ScaleType.FIT_CENTER
                                        adjustViewBounds = true
                                    } }, update = { view ->
                                        Glide.with(view).load(Uri.parse(overlay.uri)).into(view)
                                    }, modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp))
                                }
                            }
                        }
                        textOverlays.filter { playhead in it.startMs..it.endMs }.forEach { overlay ->
                            val pose = KeyframeEngine.evaluate(overlay.keyframes, playhead)
                            val x = pose?.x ?: 0f
                            val y = pose?.y ?: 0f
                            val family = when (overlay.fontFamilyName) {
                                "Serif" -> FontFamily.Serif
                                "Mono" -> FontFamily.Monospace
                                "Cursive" -> FontFamily.Cursive
                                else -> FontFamily.SansSerif
                            }
                            Text(overlay.text, color = Color(overlay.colorArgb.toULong()),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = family,
                                    fontSize = (overlay.fontSizeSp * (pose?.scale ?: 1f)).coerceIn(8f, 120f).sp,
                                    fontWeight = if (overlay.bold) FontWeight.Bold else FontWeight.Normal
                                ),
                                modifier = Modifier.align(Alignment.Center)
                                    .offset(x = (x * maxWidth.value).dp, y = (y * maxHeight.value).dp)
                                    .background(if (overlay.id == selectedOverlayId) Color(0x553B2C68) else Color.Transparent,
                                        RoundedCornerShape(4.dp))
                                    .pointerInput(overlay.id, playhead, maxWidth, maxHeight) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val index = textOverlays.indexOfFirst { it.id == overlay.id }
                                            if (index >= 0) {
                                                val current = KeyframeEngine.evaluate(overlay.keyframes, playhead)
                                                val next = Keyframe(timeMs = playhead,
                                                    x = (current?.x ?: 0f) + dragAmount.x / (maxWidth.value * density).coerceAtLeast(1f),
                                                    y = (current?.y ?: 0f) + dragAmount.y / (maxHeight.value * density).coerceAtLeast(1f))
                                                val frames = overlay.keyframes.filterNot { it.timeMs == playhead } + next
                                                textOverlays[index] = overlay.copy(keyframes = frames.sortedBy { it.timeMs })
                                                selectedOverlayId = overlay.id
                                            }
                                        }
                                    })
                        }
                    } else {
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { playhead = (playhead - 33L).coerceAtLeast(0L); player.seekTo(playhead) },
                        enabled = selected != null && playhead > 0L) { Text("− 1 frame") }
                    OutlinedButton(onClick = { playhead = (playhead + 33L).coerceAtMost(playerDuration); player.seekTo(playhead) },
                        enabled = selected != null && playhead < playerDuration) { Text("+ 1 frame") }
                    Spacer(Modifier.weight(1f))
                    Text("Drag text in preview", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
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
                    Text("IMAGE / GIF OVERLAYS · ${imageOverlays.size}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { imagePicker.launch(arrayOf("image/*")) }) { Text("＋ Add image / GIF") }
                }
                imageOverlays.forEach { overlay ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = overlay.id == selectedImageOverlayId,
                            onClick = { selectedImageOverlayId = overlay.id; player.pause() },
                            label = { Text(overlay.name, maxLines = 1) })
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { imageOverlays.remove(overlay); if (selectedImageOverlayId == overlay.id) selectedImageOverlayId = null }) { Text("Remove") }
                    }
                    if (overlay.id == selectedImageOverlayId) {
                        Text("Size", style = MaterialTheme.typography.labelSmall)
                        Slider(value = overlay.scale.coerceIn(0.15f, 0.95f), onValueChange = { value ->
                            val i = imageOverlays.indexOfFirst { it.id == overlay.id }
                            if (i >= 0) imageOverlays[i] = overlay.copy(scale = value)
                        }, valueRange = 0.15f..0.95f)
                        Text("Drag this overlay directly in the video preview.", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                    }
                    Text("Duration · ${TimelineEditor.formatTime(overlay.endMs - overlay.startMs)}", style = MaterialTheme.typography.labelSmall)
                    var overlayEnd by remember(overlay.id, overlay.endMs) { mutableFloatStateOf(overlay.endMs.toFloat()) }
                    Slider(value = overlayEnd.coerceIn((overlay.startMs + 100L).toFloat(), playerDuration.coerceAtLeast(overlay.startMs + 100L).toFloat()),
                        onValueChange = { overlayEnd = it }, onValueChangeFinished = {
                            val index = imageOverlays.indexOfFirst { it.id == overlay.id }
                            if (index >= 0) imageOverlays[index] = overlay.copy(endMs = overlayEnd.toLong().coerceAtLeast(overlay.startMs + 100L))
                        }, valueRange = (overlay.startMs + 100L).toFloat()..playerDuration.coerceAtLeast(overlay.startMs + 100L).toFloat())
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("AUDIO & SOUND EFFECTS · ${audioTracks.size}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }) { Text("＋ Add sound / music") }
                }
                if (audioTracks.isNotEmpty()) {
                    audioTracks.forEach { track ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(track.name, Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { audioTracks.remove(track) }) { Text("Remove") }
                        }
                        Text("Sound starts at ${TimelineEditor.formatTime(track.startMs)}", style = MaterialTheme.typography.labelSmall)
                        var audioStart by remember(track.id, track.startMs) { mutableFloatStateOf(track.startMs.toFloat()) }
                        Slider(value = audioStart, onValueChange = { audioStart = it }, onValueChangeFinished = {
                            val index = audioTracks.indexOfFirst { it.id == track.id }
                            if (index >= 0) audioTracks[index] = track.copy(startMs = audioStart.toLong())
                        }, valueRange = 0f..playerDuration.coerceAtLeast(1L).toFloat())
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TEXT OVERLAYS · ${textOverlays.size}", Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge)
                    FilledTonalButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                        val created = TextOverlay(text = "Text", startMs = playhead,
                            endMs = (playhead + 3000L).coerceAtMost(playerDuration.coerceAtLeast(playhead + 3000L)))
                        textOverlays.add(created)
                        selectedOverlayId = created.id
                        player.pause()
                    }) { Text("＋ Add text") }
                }
                textOverlays.forEach { overlay ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = overlay.id == selectedOverlayId,
                            onClick = { selectedOverlayId = overlay.id; player.pause() },
                            label = { Text(overlay.text, maxLines = 1) })
                        Spacer(Modifier.weight(1f))
                        Text("${overlay.keyframes.size} keys", style = MaterialTheme.typography.labelSmall,
                            color = Color.LightGray)
                        TextButton(onClick = { textOverlays.remove(overlay); if (selectedOverlayId == overlay.id) selectedOverlayId = null }) { Text("Remove") }
                    }
                }
                textOverlays.firstOrNull { it.id == selectedOverlayId }?.let { overlay ->
                    Text("EDIT TEXT ON VIDEO", style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFB9A0FF))
                    OutlinedTextField(value = overlay.text, onValueChange = { value ->
                        val i = textOverlays.indexOfFirst { it.id == overlay.id }
                        if (i >= 0) textOverlays[i] = overlay.copy(text = value)
                    }, label = { Text("Text shown on video") }, modifier = Modifier.fillMaxWidth(),
                        minLines = 1, maxLines = 3)
                    Text("FONT", style = MaterialTheme.typography.labelSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Sans", "Serif", "Mono", "Cursive").forEach { font ->
                            FilterChip(selected = overlay.fontFamilyName == font, onClick = {
                                val i = textOverlays.indexOfFirst { it.id == overlay.id }
                                if (i >= 0) textOverlays[i] = overlay.copy(fontFamilyName = font)
                            }, label = { Text(font) })
                        }
                    }
                    Text("SIZE · ${overlay.fontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelSmall)
                    Slider(value = overlay.fontSizeSp.coerceIn(12f, 80f), onValueChange = { value ->
                        val i = textOverlays.indexOfFirst { it.id == overlay.id }
                        if (i >= 0) textOverlays[i] = overlay.copy(fontSizeSp = value)
                    }, valueRange = 12f..80f)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = overlay.bold, onClick = {
                            val i = textOverlays.indexOfFirst { it.id == overlay.id }
                            if (i >= 0) textOverlays[i] = overlay.copy(bold = !overlay.bold)
                        }, label = { Text("Bold") })
                        Spacer(Modifier.width(8.dp))
                        listOf(0xFFFFFFFF, 0xFFFFD54F, 0xFFFF5252, 0xFF69F0AE, 0xFF40C4FF).forEach { argb ->
                            FilterChip(selected = overlay.colorArgb == argb, onClick = {
                                val i = textOverlays.indexOfFirst { it.id == overlay.id }
                                if (i >= 0) textOverlays[i] = overlay.copy(colorArgb = argb)
                            }, label = { Text("●", color = Color(argb.toULong())) })
                        }
                    }
                    Text("Visible from ${TimelineEditor.formatTime(overlay.startMs)} to ${TimelineEditor.formatTime(overlay.endMs)}")
                    var textStart by remember(overlay.id, overlay.startMs) { mutableFloatStateOf(overlay.startMs.toFloat()) }
                    var textEnd by remember(overlay.id, overlay.endMs) { mutableFloatStateOf(overlay.endMs.toFloat()) }
                    Text("Start")
                    Slider(value = textStart.coerceIn(0f, playerDuration.coerceAtLeast(1L).toFloat()),
                        onValueChange = { textStart = it },
                        onValueChangeFinished = {
                            val i = textOverlays.indexOfFirst { it.id == overlay.id }
                            if (i >= 0) textOverlays[i] = overlay.copy(startMs = textStart.toLong().coerceAtMost(textEnd.toLong() - 100L).coerceAtLeast(0L))
                        }, valueRange = 0f..playerDuration.coerceAtLeast(1L).toFloat())
                    Text("End / extend duration")
                    Slider(value = textEnd.coerceIn(100f, playerDuration.coerceAtLeast(100L).toFloat()),
                        onValueChange = { textEnd = it },
                        onValueChangeFinished = {
                            val i = textOverlays.indexOfFirst { it.id == overlay.id }
                            if (i >= 0) textOverlays[i] = overlay.copy(endMs = textEnd.toLong().coerceAtLeast(overlay.startMs + 100L))
                        }, valueRange = 100f..playerDuration.coerceAtLeast(100L).toFloat())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            val pose = KeyframeEngine.evaluate(overlay.keyframes, playhead)
                            val key = Keyframe(timeMs = playhead, x = pose?.x ?: 0f, y = pose?.y ?: 0f,
                                scale = pose?.scale ?: 1f, rotation = pose?.rotation ?: 0f, opacity = pose?.opacity ?: 1f)
                            val i = textOverlays.indexOfFirst { it.id == overlay.id }
                            if (i >= 0) textOverlays[i] = overlay.copy(keyframes =
                                (overlay.keyframes.filterNot { it.timeMs == playhead } + key).sortedBy { it.timeMs })
                        }) { Text("＋ Add keyframe here") }
                        OutlinedButton(onClick = {
                            val i = textOverlays.indexOfFirst { it.id == overlay.id }
                            if (i >= 0) textOverlays[i] = overlay.copy(keyframes = emptyList())
                        }, enabled = overlay.keyframes.isNotEmpty()) { Text("Clear motion") }
                    }
                    Text("Move the text in the preview at different frames to create motion between keyframes.",
                        color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                }
                if (exportMessage != null) Text(exportMessage!!, color = Color(0xFFB9A0FF),
                    style = MaterialTheme.typography.bodySmall)
                Text("Text is visible in the live preview only and is not burned into the exported video.",
                    color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
