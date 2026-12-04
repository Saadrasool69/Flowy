package com.saadrasool69.flow

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FlowBackground = Color(0xFF0B0D12)
private val FlowSurface = Color(0xFF171B24)
private val FlowAccent = Color(0xFF4D8DFF)

data class DeviceVideo(
    val id: Long,
    val title: String,
    val uri: Uri,
    val durationMs: Long,
    val sizeBytes: Long
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FlowApp() }
    }
}

@Composable
private fun FlowApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf("Home") }
    var videos by remember { mutableStateOf<List<DeviceVideo>>(emptyList()) }
    var permissionGranted by remember { mutableStateOf(hasVideoPermission(context)) }
    var permissionRequested by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var playingVideo by remember { mutableStateOf<DeviceVideo?>(null) }
    var loading by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        permissionRequested = true
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) {
            loading = true
            videos = withContext(Dispatchers.IO) { queryDeviceVideos(context) }
            loading = false
        }
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = FlowBackground, contentColor = Color.White) {
            if (playingVideo != null) {
                WatchLocalVideo(video = playingVideo!!, onBack = { playingVideo = null })
            } else {
                Scaffold(
                    containerColor = FlowBackground,
                    topBar = {
                        Column(Modifier.fillMaxWidth().background(FlowBackground).padding(horizontal = 18.dp, vertical = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("FLOW", fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White)
                            }
                            if (selectedTab == "Home" || selectedTab == "Library") {
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    placeholder = { Text("Search videos on this device") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                                )
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar(containerColor = FlowSurface) {
                            listOf(
                                Triple("Home", Icons.Default.Home, "Home"),
                                Triple("Downloads", Icons.Default.Download, "Downloads"),
                                Triple("Library", Icons.Default.Folder, "Library"),
                                Triple("Me", Icons.Default.Person, "Me")
                            ).forEach { (label, icon, tab) ->
                                NavigationBarItem(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                ) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding)) {
                        when (selectedTab) {
                            "Home", "Library" -> {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (selectedTab == "Home") "On your device" else "Your library", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    Text("${videos.size} videos", color = Color.LightGray, fontSize = 12.sp)
                                }
                                when {
                                    !permissionGranted -> PermissionPrompt(
                                        onGrant = { permissionLauncher.launch(videoPermission()) },
                                        requested = permissionRequested
                                    )
                                    loading -> CenterMessage("Scanning your videos…")
                                    else -> {
                                        val filtered = videos.filter { it.title.contains(searchQuery, ignoreCase = true) }
                                        if (filtered.isEmpty()) {
                                            CenterMessage(if (searchQuery.isBlank()) "No videos found on this device" else "No matching videos")
                                        } else {
                                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(filtered, key = { it.id }) { video ->
                                                    VideoRow(video = video, onClick = { playingVideo = video })
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            "Downloads" -> CenterMessage("No downloads yet. Online download support is scheduled for a later milestone.")
                            else -> CenterMessage("Flow account, subscriptions and playlists will appear here after account integration.")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionPrompt(onGrant: () -> Unit, requested: Boolean) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.Folder, contentDescription = null, tint = FlowAccent, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(14.dp))
        Text("Allow access to videos", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            if (requested) "Flow needs video access to show and play files stored on your device."
            else "Flow can show your device videos and play them directly. Your files stay on your device.",
            color = Color.LightGray
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onGrant) { Text("Allow video access") }
    }
}

@Composable
private fun VideoRow(video: DeviceVideo, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            .background(FlowSurface, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(width = 112.dp, height = 68.dp).background(Color(0xFF283449), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = "Play ${video.title}", tint = Color.White, modifier = Modifier.size(32.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(video.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            Text("${formatDuration(video.durationMs)}  •  ${formatBytes(video.sizeBytes)}", color = Color.LightGray, fontSize = 12.sp)
        }
    }
}

@Composable
private fun WatchLocalVideo(video: DeviceVideo, onBack: () -> Unit) {
    val context = LocalContext.current
    val player = remember(video.uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(video.uri))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxWidth().background(FlowBackground).clickable(onClick = onBack).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            Text("  ${video.title}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
        }
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
            update = { it.player = player },
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        Text(
            "Playing from device storage",
            color = Color.LightGray,
            modifier = Modifier.fillMaxWidth().background(FlowBackground).padding(14.dp),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun CenterMessage(message: String) {
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Text(message, color = Color.LightGray)
    }
}

private fun hasVideoPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, videoPermission()) == PackageManager.PERMISSION_GRANTED

private fun videoPermission(): String =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO
    else Manifest.permission.READ_EXTERNAL_STORAGE

private fun queryDeviceVideos(context: Context): List<DeviceVideo> {
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE
    )
    val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"
    val result = mutableListOf<DeviceVideo>()
    context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
        val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idColumn)
            result += DeviceVideo(
                id = id,
                title = cursor.getString(nameColumn) ?: "Untitled video",
                uri = ContentUris.withAppendedId(collection, id),
                durationMs = cursor.getLong(durationColumn),
                sizeBytes = cursor.getLong(sizeColumn)
            )
        }
    }
    return result
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1_000_000_000.0)
    bytes >= 1_000_000 -> "%.0f MB".format(bytes / 1_000_000.0)
    else -> "%.0f KB".format(bytes / 1_000.0)
}
