package com.monarchx.editor

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MonarchXApp() }
    }
}

@Composable
private fun MonarchXApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var playhead by remember { mutableFloatStateOf(0f) }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> selectedVideo = uri }

    val player = remember {
        ExoPlayer.Builder(context).build()
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    LaunchedEffect(selectedVideo) {
        player.stop()
        selectedVideo?.let {
            player.setMediaItem(MediaItem.fromUri(it))
            player.prepare()
            player.playWhenReady = false
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFB9A0FF),
            background = Color(0xFF101014),
            surface = Color(0xFF1A1A22)
        )
    ) {
        Scaffold(containerColor = Color(0xFF101014)) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("MONARCHX", style = MaterialTheme.typography.titleLarge)
                        Text("Mobile video studio · 0.1.0", color = Color.LightGray,
                            style = MaterialTheme.typography.labelSmall)
                    }
                    FilledTonalButton(onClick = { picker.launch(arrayOf("video/*")) }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Import")
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f)
                        .background(Color(0xFF08080B), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedVideo != null) {
                        AndroidView(
                            factory = { viewContext ->
                                PlayerView(viewContext).apply {
                                    this.player = player
                                    useController = true
                                }
                            },
                            update = { it.player = player },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Movie, null, tint = Color(0xFFB9A0FF),
                                modifier = Modifier.size(52.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("Your preview appears here")
                            Text("Import a video to begin", color = Color.Gray,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TIMELINE", style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f))
                    Text("00:00", color = Color.LightGray,
                        style = MaterialTheme.typography.labelMedium)
                }
                Box(
                    Modifier.fillMaxWidth().height(76.dp)
                        .background(Color(0xFF20202A), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedVideo == null) {
                        Text("Import a clip to add it to your timeline",
                            color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Movie, null, tint = Color(0xFFB9A0FF))
                            Spacer(Modifier.width(8.dp))
                            Text("Video clip loaded", modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ContentCut, null, tint = Color.LightGray)
                        }
                    }
                }
                Text(
                    "Foundation build: timeline editing and export are not wired up yet.",
                    color = Color.Gray, style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
