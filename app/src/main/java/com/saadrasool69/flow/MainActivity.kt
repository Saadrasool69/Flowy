package com.saadrasool69.flow

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import android.content.ComponentName
import com.saadrasool69.flow.playback.FlowPlaybackService
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.ui.PlayerView
import androidx.media3.ui.TrackSelectionDialogBuilder
import coil.compose.AsyncImage
import com.saadrasool69.flow.downloads.FlowDownloadRepository
import com.saadrasool69.flow.downloads.FlowDownloadWorker
import androidx.work.WorkInfo
import java.util.UUID
import com.saadrasool69.flow.data.model.FlowVideo
import com.saadrasool69.flow.data.provider.NewTubeAccountProvider
import com.saadrasool69.flow.data.provider.FlowPlaylist
import com.saadrasool69.flow.data.provider.NewTubeCatalogProvider
import com.saadrasool69.flow.data.provider.NewTubeRuntime
import com.saadrasool69.flow.data.provider.NewTubeStreamResolver
import com.saadrasool69.flow.data.provider.ResolvedStream
import com.saadrasool69.flow.data.repository.VideoCatalogRepository
import com.saadrasool69.flow.data.repository.FlowLibraryStore
import io.reactivex.rxjava3.disposables.Disposable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val FlowBackground = Color(0xFF0B0D12)
private val FlowSurface = Color(0xFF171B24)
private val FlowAccent = Color(0xFF4D8DFF)

data class DeviceVideo(val id: Long, val title: String, val uri: Uri, val durationMs: Long, val sizeBytes: Long)
data class FlowWatchDetails(val description: String?, val author: String?, val viewCount: String?, val likeCount: String?, val isSubscribed: Boolean, val commentsCount: String?, val likeStatus: Int = 0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NewTubeRuntime.initialize(applicationContext)
        setContent { FlowApp() }
    }
}

@Composable
private fun FlowApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val catalogProvider = remember { NewTubeCatalogProvider() }
    val repository = remember { VideoCatalogRepository(catalogProvider) }
    val streamResolver = remember { NewTubeStreamResolver(context) }
    val downloadRepository = remember { FlowDownloadRepository(context) }
    val libraryStore = remember { FlowLibraryStore(context) }

    var selectedTab by remember { mutableStateOf("Home") }
    var librarySection by remember { mutableStateOf("Videos") }
    var downloadWorkInfos by remember { mutableStateOf<List<WorkInfo>>(emptyList()) }
    var downloadMessage by remember { mutableStateOf<String?>(null) }
    var playlists by remember { mutableStateOf<List<FlowPlaylist>>(emptyList()) }
    var watchHistory by remember { mutableStateOf(libraryStore.getHistory()) }
    var savedVideos by remember { mutableStateOf(libraryStore.getSaved()) }
    var playlistsLoading by remember { mutableStateOf(false) }
    var playlistsError by remember { mutableStateOf<String?>(null) }
    var selectedPlaylist by remember { mutableStateOf<FlowPlaylist?>(null) }
    var playlistVideos by remember { mutableStateOf<List<FlowVideo>>(emptyList()) }
    var playlistVideosLoading by remember { mutableStateOf(false) }
    var playlistVideosError by remember { mutableStateOf<String?>(null) }
    var videos by remember { mutableStateOf<List<DeviceVideo>>(emptyList()) }
    var permissionGranted by remember { mutableStateOf(hasVideoPermission(context)) }
    var permissionRequested by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeSearch by remember { mutableStateOf("") }
    var localVideo by remember { mutableStateOf<DeviceVideo?>(null) }
    var onlineVideo by remember { mutableStateOf<FlowVideo?>(null) }
    var miniVideo by remember { mutableStateOf<FlowVideo?>(null) }
    var stream by remember { mutableStateOf<ResolvedStream?>(null) }
    var streamLoading by remember { mutableStateOf(false) }
    var streamError by remember { mutableStateOf<String?>(null) }
    var shortsMode by remember { mutableStateOf(false) }
    var shortsQueue by remember { mutableStateOf<List<FlowVideo>>(emptyList()) }
    var shortsIndex by remember { mutableIntStateOf(0) }
    var feed by remember { mutableStateOf<List<FlowVideo>>(emptyList()) }
    var relatedVideos by remember { mutableStateOf<List<FlowVideo>>(emptyList()) }
    var selectedChannelId by remember { mutableStateOf<String?>(null) }
    var selectedChannelTitle by remember { mutableStateOf("Channel") }
    var channelVideos by remember { mutableStateOf<List<FlowVideo>>(emptyList()) }
    var channelLoading by remember { mutableStateOf(false) }
    var channelRefresh by remember { mutableIntStateOf(0) }
    var channelError by remember { mutableStateOf<String?>(null) }
    var watchDetails by remember { mutableStateOf<FlowWatchDetails?>(null) }
    var feedLoading by remember { mutableStateOf(false) }
    var feedLoadingMore by remember { mutableStateOf(false) }
    var feedNextPageToken by remember { mutableStateOf<String?>(null) }
    var feedError by remember { mutableStateOf<String?>(null) }
    var signedIn by remember { mutableStateOf(NewTubeRuntime.isSignedIn()) }
    var signInCode by remember { mutableStateOf<String?>(null) }
    var signInMessage by remember { mutableStateOf<String?>(null) }
    var signInDisposable by remember { mutableStateOf<Disposable?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permissionGranted = result.values.any { it } || hasVideoPermission(context)
        permissionRequested = true
    }

    LaunchedEffect(selectedTab, librarySection) {
        if (selectedTab == "Library" && librarySection == "Downloads") {
            while (true) {
                downloadWorkInfos = downloadRepository.getDownloads()
                delay(1000)
            }
        }
    }

    LaunchedEffect(selectedTab, librarySection, signedIn) {
        if (selectedTab == "Library" && librarySection == "Playlists") {
            if (!signedIn) {
                playlists = emptyList()
                playlistsError = "Connect your account to view your playlists."
            } else {
                playlistsLoading = true
                playlistsError = null
                try {
                    playlists = withContext(Dispatchers.IO) { NewTubeAccountProvider().getPlaylists().items }
                } catch (error: Exception) {
                    playlistsError = error.message ?: "Could not load playlists."
                    playlists = emptyList()
                } finally {
                    playlistsLoading = false
                }
            }
        }
    }

    LaunchedEffect(selectedChannelId, channelRefresh) {
        val channelId = selectedChannelId ?: return@LaunchedEffect
        channelLoading = true
        channelError = null
        try {
            channelVideos = repository.channel(channelId).items
        } catch (error: Exception) {
            channelError = error.message ?: "Could not load this channel."
            channelVideos = emptyList()
        } finally {
            channelLoading = false
        }
    }

    LaunchedEffect(selectedPlaylist?.id) {
        val playlist = selectedPlaylist ?: return@LaunchedEffect
        playlistVideosLoading = true
        playlistVideosError = null
        try {
            playlistVideos = NewTubeAccountProvider().getPlaylistVideos(playlist.id)
        } catch (error: Exception) {
            playlistVideosError = error.message ?: "Could not load playlist videos."
            playlistVideos = emptyList()
        } finally {
            playlistVideosLoading = false
        }
    }

    LaunchedEffect(Unit) {
        // NewTube restores persisted accounts asynchronously after GlobalPreferences initializes.
        delay(500)
        signedIn = NewTubeRuntime.isSignedIn()
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) {
            videos = withContext(Dispatchers.IO) { queryDeviceVideos(context) }
        }
    }

    LaunchedEffect(onlineVideo?.id) {
        val selected = onlineVideo
        if (selected == null) {
            relatedVideos = emptyList()
            watchDetails = null
        } else {
            relatedVideos = emptyList()
            watchDetails = null
            try {
                val metadata = withContext(Dispatchers.IO) {
                    NewTubeRuntime.serviceManager().mediaItemService.getMetadata(selected.id)
                }
                watchDetails = metadata?.let {
                    FlowWatchDetails(it.description, it.author, it.viewCount, it.likeCount, it.isSubscribed, it.commentsCount, it.likeStatus)
                }
                relatedVideos = repository.related(selected.id).items
            } catch (_: Exception) {
                // The video itself can still play when optional watch metadata is unavailable.
            }
        }
    }

    LaunchedEffect(signedIn, selectedTab, activeSearch) {
        val onlineTabs = listOf("Home", "Shorts", "Subscriptions", "Music", "Live")
        if (!signedIn || selectedTab !in onlineTabs) {
            feed = emptyList()
            feedNextPageToken = null
            return@LaunchedEffect
        }
        feedLoading = true
        feedError = null
        try {
            val page = when {
                activeSearch.isNotBlank() && selectedTab == "Home" -> repository.search(activeSearch)
                selectedTab == "Shorts" -> repository.shorts()
                selectedTab == "Subscriptions" -> repository.subscriptions()
                selectedTab == "Music" -> repository.music()
                selectedTab == "Live" -> repository.live()
                else -> repository.home()
            }
            feed = page.items
            feedNextPageToken = page.nextPageToken
            // Warm the first few visible items before a tap. NewTube's speculative path
            // populates its short-lived format cache without disturbing active playback.
            val warmCount = if (selectedTab == "Shorts") 5 else 2
            page.items.take(warmCount).forEach { item ->
                launch {
                    try { streamResolver.prefetch(item) } catch (_: Exception) { /* retry on tap */ }
                }
            }
        } catch (error: Exception) {
            feedError = error.message ?: "Unable to load online videos."
            feed = emptyList()
        } finally {
            feedLoading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { signInDisposable?.dispose() }
    }

    fun loadMoreFeed() {
        val token = feedNextPageToken ?: return
        if (feedLoadingMore || feedLoading) return
        scope.launch {
            feedLoadingMore = true
            try {
                val page = when {
                    activeSearch.isNotBlank() && selectedTab == "Home" -> repository.search(activeSearch, token)
                    selectedTab == "Shorts" -> repository.shorts(token)
                    selectedTab == "Subscriptions" -> repository.subscriptions(token)
                    selectedTab == "Music" -> repository.music(token)
                    selectedTab == "Live" -> repository.live(token)
                    else -> repository.home(token)
                }
                feed = (feed + page.items).distinctBy { it.id }
                feedNextPageToken = page.nextPageToken
            } catch (error: Exception) {
                feedError = error.message ?: "Could not load more videos."
            } finally {
                feedLoadingMore = false
            }
        }
    }

    fun openOnlineVideo(video: FlowVideo) {
        miniVideo = video
        shortsMode = selectedTab == "Shorts" || video.isShort
        if (shortsMode) {
            val queue = if (selectedTab == "Shorts") feed else feed.filter { it.isShort }
            shortsQueue = queue.ifEmpty { listOf(video) }
            shortsIndex = shortsQueue.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
        }
        onlineVideo = video
        relatedVideos = emptyList()
        watchDetails = null
        stream = null
        streamError = null
        streamLoading = true
        scope.launch {
            try {
                val resolved = streamResolver.resolve(video)
                if (onlineVideo?.id == video.id) {
                    stream = resolved
                    libraryStore.addToHistory(video)
                    watchHistory = libraryStore.getHistory()
                } else resolved.cleanupPath?.let { File(it).delete() }
            } catch (error: Exception) {
                if (onlineVideo?.id == video.id) {
                    streamError = error.message ?: "Could not resolve this video."
                }
            } finally {
                if (onlineVideo?.id == video.id) streamLoading = false
            }
        }
    }

    fun moveShorts(delta: Int) {
        if (shortsQueue.isEmpty()) return
        val nextIndex = (shortsIndex + delta).coerceIn(0, shortsQueue.lastIndex)
        if (nextIndex != shortsIndex) {
            shortsIndex = nextIndex
            openOnlineVideo(shortsQueue[nextIndex])
        }
    }

    fun openChannel(channelId: String, title: String) {
        selectedChannelId = channelId
        selectedChannelTitle = title
        onlineVideo = null
        stream = null
        shortsMode = false
    }

    fun startDownload(video: FlowVideo) {
        try {
            downloadRepository.enqueue(video)
            downloadMessage = "Download queued. Maximum selected quality is 1080p."
        } catch (error: Exception) {
            downloadMessage = error.message ?: "Could not queue this download."
        }
    }

    fun beginSignIn() {
        if (signInDisposable != null) return
        signInMessage = "Waiting for the sign-in code…"
        signInDisposable = NewTubeRuntime.beginSignIn(
            onUserCode = { code ->
                signInCode = code
                signInMessage = "Enter this code on YouTube's device activation page."
            },
            onComplete = {
                signedIn = NewTubeRuntime.isSignedIn()
                signInMessage = if (signedIn) "YouTube account connected." else "Sign-in completed. Refresh the account state."
                signInDisposable = null
                signInCode = null
            },
            onError = { error ->
                signInMessage = error.message ?: "Sign-in failed. Please try again."
                signInDisposable = null
            }
        )
    }

    fun openActivationPage() {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://yt.be/activate")))
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = FlowBackground, contentColor = Color.White) {
            when {
                selectedChannelId != null -> ChannelScreen(
                    title = selectedChannelTitle,
                    videos = channelVideos,
                    loading = channelLoading,
                    error = channelError,
                    onBack = { selectedChannelId = null },
                    onVideoClick = ::openOnlineVideo,
                    onRefresh = { channelRefresh++ }
                )
                localVideo != null -> WatchVideo(
                    title = localVideo!!.title,
                    uri = localVideo!!.uri,
                    footer = "Playing from device storage",
                    onBack = { localVideo = null }
                )
                onlineVideo != null && stream != null && shortsMode -> WatchShortsVideo(
                    video = onlineVideo!!,
                    stream = stream!!,
                    onBack = { onlineVideo = null; stream = null; shortsMode = false },
                    onNext = { moveShorts(1) },
                    onPrevious = { moveShorts(-1) }
                )
                onlineVideo != null && stream != null -> WatchOnlineVideo(
                    video = onlineVideo!!,
                    stream = stream!!,
                    details = watchDetails,
                    related = relatedVideos,
                    onBack = { onlineVideo = null; stream = null },
                    onVideoClick = ::openOnlineVideo,
                    onDownload = ::startDownload,
                    downloadMessage = downloadMessage,
                    onOpenChannel = ::openChannel,
                    onLike = { id, liked -> withContext(Dispatchers.IO) { catalogProvider.setLiked(id, liked) } },
                    isSaved = savedVideos.any { it.id == onlineVideo!!.id },
                    onToggleSaved = {
                        libraryStore.toggleSaved(onlineVideo!!)
                        savedVideos = libraryStore.getSaved()
                    }
                )
                onlineVideo != null && streamLoading && shortsMode -> ShortsPreparingScreen(
                    video = onlineVideo!!,
                    onBack = { onlineVideo = null; shortsMode = false }
                )
                onlineVideo != null && streamLoading -> PlaybackPreparingScreen(
                    video = onlineVideo!!,
                    onBack = { onlineVideo = null }
                )
                onlineVideo != null && streamError != null -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(streamError!!, color = Color.LightGray)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { onlineVideo?.let(::openOnlineVideo) }) { Text("Try again") }
                    OutlinedButton(onClick = { onlineVideo = null; streamError = null }) { Text("Back") }
                }
                else -> Scaffold(
                    containerColor = FlowBackground,
                    topBar = {
                        Column(Modifier.fillMaxWidth().background(FlowBackground).padding(horizontal = 18.dp, vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("FLOW", fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                                Spacer(Modifier.weight(1f))
                                Text(
                                    if (signedIn) "CONNECTED" else "NOT CONNECTED",
                                    color = if (signedIn) Color(0xFF7AD9A4) else Color.LightGray,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (selectedTab == "Home") {
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    placeholder = { Text("Search videos") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { activeSearch = searchQuery.trim() })
                                )
                            }
                        }
                    },
                    bottomBar = {
                        Column {
                            if (onlineVideo == null && miniVideo != null) {
                                MiniPlayerBar(
                                    video = miniVideo!!,
                                    onOpen = { openOnlineVideo(miniVideo!!) },
                                    onClose = { miniVideo = null }
                                )
                            }
                            NavigationBar(containerColor = FlowSurface) {
                            listOf(
                                Triple("Home", Icons.Default.Home, "Home"),
                                Triple("Shorts", Icons.Default.PlayArrow, "Shorts"),
                                Triple("Subscriptions", Icons.Default.Subscriptions, "Subscriptions"),
                                Triple("Library", Icons.Default.Folder, "Library"),
                                Triple("Me", Icons.Default.Person, "Me")
                            ).forEach { (label, icon, tab) ->
                                NavigationBarItem(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab; activeSearch = "" },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                            }
                        }
                    }
                ) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding)) {
                        when (selectedTab) {
                            "Home" -> {
                                CategoryStrip { category -> selectedTab = category; activeSearch = "" }
                                if (!signedIn) {
                                    OnlineSignInPanel(signInCode, signInMessage, ::beginSignIn, ::openActivationPage)
                                } else {
                                    OnlineFeed(
                                        videos = feed,
                                        loading = feedLoading,
                                        error = feedError,
                                        emptyMessage = "No videos were returned.",
                                        onVideoClick = ::openOnlineVideo,
                                        onRefresh = { activeSearch = searchQuery.trim() },
                                        hasMore = feedNextPageToken != null,
                                        loadingMore = feedLoadingMore,
                                        onLoadMore = ::loadMoreFeed
                                    )
                                }
                            }
                            "Shorts", "Subscriptions", "Music", "Live" -> {
                                if (!signedIn) {
                                    OnlineSignInPanel(signInCode, signInMessage, ::beginSignIn, ::openActivationPage)
                                } else {
                                    OnlineFeed(
                                        videos = feed,
                                        loading = feedLoading,
                                        error = feedError,
                                        emptyMessage = "No items are available in this section.",
                                        onVideoClick = ::openOnlineVideo,
                                        onRefresh = { activeSearch = "" },
                                        hasMore = feedNextPageToken != null,
                                        loadingMore = feedLoadingMore,
                                        onLoadMore = ::loadMoreFeed
                                    )
                                }
                            }
                            "Library" -> {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Your library", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        when (librarySection) {
                                            "Videos" -> videos.size.toString() + " videos"
                                            "Downloads" -> downloadWorkInfos.size.toString() + " downloads"
                                            "History" -> watchHistory.size.toString() + " watched"
                                            "Saved" -> savedVideos.size.toString() + " saved"
                                            else -> playlists.size.toString() + " playlists"
                                        },
                                        color = Color.LightGray,
                                        fontSize = 12.sp
                                    )
                                }
                                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Videos", "Downloads", "History", "Saved", "Playlists").forEach { section ->
                                        Text(
                                            section,
                                            modifier = Modifier.background(if (librarySection == section) FlowAccent else FlowSurface, RoundedCornerShape(18.dp))
                                                .clickable { librarySection = section; downloadMessage = null }
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (selectedPlaylist != null) {
                                    Column(Modifier.fillMaxSize()) {
                                        Row(
                                            Modifier.fillMaxWidth().clickable { selectedPlaylist = null }.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                                            Text("  " + selectedPlaylist!!.title, fontWeight = FontWeight.Bold)
                                        }
                                        when {
                                            playlistVideosLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(color = FlowAccent)
                                            }
                                            playlistVideosError != null -> CenterMessage(playlistVideosError!!)
                                            playlistVideos.isEmpty() -> CenterMessage("This playlist has no visible videos.")
                                            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(playlistVideos, key = { it.id }) { item ->
                                                    OnlineVideoRow(item) { openOnlineVideo(item) }
                                                }
                                            }
                                        }
                                    }
                                } else if (librarySection == "History" || librarySection == "Saved") {
                                    val collection = if (librarySection == "History") watchHistory else savedVideos
                                    if (collection.isEmpty()) {
                                        CenterMessage(if (librarySection == "History") "Videos you watch will appear here." else "Save videos from the watch screen to find them here.")
                                    } else {
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(collection, key = { it.id }) { item ->
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(Modifier.weight(1f)) {
                                                        OnlineVideoRow(item) { openOnlineVideo(item) }
                                                    }
                                                    if (librarySection == "Saved") {
                                                        Text(
                                                            "Remove",
                                                            modifier = Modifier.clickable {
                                                                libraryStore.removeSaved(item.id)
                                                                savedVideos = libraryStore.getSaved()
                                                            }.padding(10.dp),
                                                            color = Color(0xFFFF8A80),
                                                            fontSize = 12.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else if (librarySection == "Playlists") {
                                    when {
                                        playlistsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = FlowAccent)
                                        }
                                        playlistsError != null -> Column(
                                            Modifier.fillMaxSize().padding(24.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(playlistsError!!, color = Color.LightGray)
                                            if (signedIn) OutlinedButton(onClick = {
                                                scope.launch {
                                                    playlistsLoading = true
                                                    try {
                                                        playlists = withContext(Dispatchers.IO) { NewTubeAccountProvider().getPlaylists().items }
                                                        playlistsError = null
                                                    } catch (error: Exception) {
                                                        playlistsError = error.message ?: "Could not load playlists."
                                                    } finally { playlistsLoading = false }
                                                }
                                            }) { Text("Retry") }
                                        }
                                        playlists.isEmpty() -> CenterMessage("No playlists were returned by the connected account.")
                                        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(playlists, key = { it.id }) { playlist ->
                                                Row(
                                                    Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                                                        .background(FlowSurface, RoundedCornerShape(12.dp)).clickable { selectedPlaylist = playlist }.padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Default.Folder, contentDescription = null, tint = FlowAccent)
                                                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                                        Text(playlist.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                        Text("Playlist", color = Color.LightGray, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else if (librarySection == "Downloads") {
                                    DownloadList(
                                        workInfos = downloadWorkInfos,
                                        message = downloadMessage,
                                        onCancel = { id -> downloadRepository.cancel(id) },
                                        onRetry = { info -> downloadRepository.retry(info) },
                                        onDelete = { info ->
                                            scope.launch {
                                                val deleted = downloadRepository.delete(info)
                                                downloadMessage = if (deleted) "Download removed." else "Could not safely remove the downloaded file."
                                                downloadWorkInfos = downloadRepository.getDownloads()
                                            }
                                        },
                                        onOpen = { path, title ->
                                            val file = File(path)
                                            if (file.exists()) {
                                                localVideo = DeviceVideo(
                                                    id = path.hashCode().toLong(),
                                                    title = title,
                                                    uri = Uri.fromFile(file),
                                                    durationMs = 0L,
                                                    sizeBytes = file.length()
                                                )
                                            }
                                        }
                                    )
                                } else if (!permissionGranted) {
                                    PermissionPrompt({ permissionLauncher.launch(videoPermissions()) }, permissionRequested)
                                } else if (videos.isEmpty()) {
                                    CenterMessage("No videos found on this device.")
                                } else {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(videos, key = { it.id }) { video ->
                                            LocalVideoRow(video) { localVideo = video }
                                        }
                                    }
                                }
                            }
                            "Me" -> AccountScreen(
                                signedIn = signedIn,
                                signInMessage = signInMessage,
                                onConnect = ::beginSignIn,
                                onOpenActivation = ::openActivationPage,
                                onSignOut = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { NewTubeAccountProvider().signOut() }
                                        signedIn = false
                                        feed = emptyList()
                                        signInMessage = "Account disconnected."
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerBar(
    video: FlowVideo,
    onOpen: () -> Unit,
    onClose: () -> Unit
) {
    val player = rememberFlowMediaController()
    var playing by remember { mutableStateOf(player?.isPlaying == true) }
    DisposableEffect(player) {
        playing = player?.isPlaying == true
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
        }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF202A3A)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
            Text(video.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(video.channelTitle ?: "Now playing", color = Color.LightGray, fontSize = 11.sp)
        }
        Text(
            if (playing) "Pause" else "Play",
            modifier = Modifier.clickable { player?.playWhenReady = !(player?.playWhenReady ?: false) }.padding(10.dp),
            color = FlowAccent,
            fontWeight = FontWeight.Bold
        )
        Text("×", modifier = Modifier.clickable { player?.stop(); onClose() }.padding(8.dp), color = Color.LightGray)
    }
}

@Composable
private fun ChannelScreen(
    title: String,
    videos: List<FlowVideo>,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onVideoClick: (FlowVideo) -> Unit,
    onRefresh: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(FlowBackground)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onBack).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            Text("  " + title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FlowAccent)
            }
            error != null -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(error, color = Color.LightGray)
                OutlinedButton(onClick = onRefresh) { Text("Retry") }
            }
            videos.isEmpty() -> CenterMessage("No public videos were returned for this channel.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(videos, key = { it.id }) { video -> OnlineVideoRow(video) { onVideoClick(video) } }
            }
        }
    }
}

@Composable
private fun CategoryStrip(onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Music", "Live").forEach { label ->
            Text(
                label,
                modifier = Modifier.background(FlowSurface, RoundedCornerShape(18.dp))
                    .clickable { onSelect(label) }.padding(horizontal = 16.dp, vertical = 8.dp),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun OnlineSignInPanel(code: String?, message: String?, onConnect: () -> Unit, onOpenActivation: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(26.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.Subscriptions, contentDescription = null, tint = FlowAccent, modifier = Modifier.size(52.dp))
        Spacer(Modifier.height(14.dp))
        Text("Connect your YouTube account", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Connect to load your real home feed, search, Shorts, music and subscriptions through NewTube's service core.",
            color = Color.LightGray
        )
        Spacer(Modifier.height(18.dp))
        Button(onClick = onConnect) { Text("Connect account") }
        if (code != null) {
            Spacer(Modifier.height(18.dp))
            Text("YOUR CODE", color = Color.LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(code, fontSize = 28.sp, fontWeight = FontWeight.Black, color = FlowAccent)
            OutlinedButton(onClick = onOpenActivation) { Text("Open yt.be/activate") }
        }
        if (!message.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(message, color = Color.LightGray)
        }
    }
}

@Composable
private fun OnlineFeed(
    videos: List<FlowVideo>,
    loading: Boolean,
    error: String?,
    emptyMessage: String,
    onVideoClick: (FlowVideo) -> Unit,
    onRefresh: () -> Unit,
    hasMore: Boolean,
    loadingMore: Boolean,
    onLoadMore: () -> Unit
) {
    when {
        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = FlowAccent)
        }
        error != null -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(error, color = Color.LightGray)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRefresh) { Text("Retry") }
        }
        videos.isEmpty() -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(emptyMessage, color = Color.LightGray)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onRefresh) { Text("Refresh") }
        }
        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(
                    "Explore",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            items(videos, key = { it.id }) { video ->
                OnlineVideoRow(video) { onVideoClick(video) }
            }
            if (hasMore) {
                item {
                    OutlinedButton(
                        onClick = onLoadMore,
                        enabled = !loadingMore,
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    ) {
                        if (loadingMore) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Text("Load more")
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineVideoRow(video: FlowVideo, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            .background(FlowSurface, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(width = 112.dp, height = 68.dp).background(Color(0xFF283449), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            if (!video.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                )
            }
            Icon(Icons.Default.PlayArrow, contentDescription = "Play " + video.title, tint = Color.White, modifier = Modifier.size(32.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(video.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            Text(
                listOfNotNull(video.channelTitle, video.durationMs?.let(::formatDuration)).joinToString(" • "),
                color = Color.LightGray,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (video.isLive || video.isShort) {
                Text(if (video.isLive) "LIVE" else "SHORT", color = FlowAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AccountScreen(
    signedIn: Boolean,
    signInMessage: String?,
    onConnect: () -> Unit,
    onOpenActivation: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(22.dp)) {
        Text("Me", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Text(if (signedIn) "YouTube account connected" else "Not connected", color = Color.LightGray)
        Spacer(Modifier.height(14.dp))
        if (signedIn) {
            Button(onClick = onSignOut) { Text("Disconnect account") }
        } else {
            Button(onClick = onConnect) { Text("Connect YouTube") }
            OutlinedButton(onClick = onOpenActivation) { Text("Open activation page") }
        }
        if (!signInMessage.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(signInMessage, color = Color.LightGray)
        }
        Spacer(Modifier.height(24.dp))
        Text("Flow settings", fontWeight = FontWeight.Bold)
        Text("Playback engine: Media3", color = Color.LightGray, modifier = Modifier.padding(top = 8.dp))
        Text("Online services: NewTube MediaServiceCore", color = Color.LightGray, modifier = Modifier.padding(top = 4.dp))
        Text("Downloads: background queue, progress, cancel and offline playback.", color = Color.LightGray, modifier = Modifier.padding(top = 4.dp))
        Text("Audio and subtitle track selectors are available when the stream provides those tracks.", color = Color.LightGray, modifier = Modifier.padding(top = 4.dp))
        Text("Background playback uses MediaSession with notification, lock-screen and headset controls.", color = Color.LightGray, modifier = Modifier.padding(top = 4.dp))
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
private fun LocalVideoRow(video: DeviceVideo, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            .background(FlowSurface, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(width = 112.dp, height = 68.dp).background(Color(0xFF283449), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.PlayArrow, contentDescription = "Play " + video.title, tint = Color.White, modifier = Modifier.size(32.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(video.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            Text(formatDuration(video.durationMs) + " • " + formatBytes(video.sizeBytes), color = Color.LightGray, fontSize = 12.sp)
        }
    }
}

@Composable
private fun WatchVideo(title: String, uri: Uri, footer: String, onBack: () -> Unit, mimeType: String? = null, cleanupPath: String? = null) {
    val player = rememberFlowMediaController()
    LaunchedEffect(player, uri, mimeType) {
        player?.let {
            val item = MediaItem.Builder().setUri(uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
                .apply { if (!mimeType.isNullOrBlank()) setMimeType(mimeType) }
                .build()
            it.setMediaItem(item)
            it.prepare()
            it.playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { cleanupPath?.let { File(it).delete() } } }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().background(FlowBackground).clickable(onClick = onBack).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            Text("  " + title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
        }
        if (player != null) {
            AndroidView(
                factory = { viewContext -> PlayerView(viewContext).apply {
                    this.player = player
                    useController = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                } },
                update = { it.player = player },
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            TrackPickerControls(player, Modifier.fillMaxWidth().background(FlowSurface).padding(horizontal = 12.dp, vertical = 6.dp))
        } else {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = FlowAccent) }
        }
        Text(footer, color = Color.LightGray, modifier = Modifier.fillMaxWidth().background(FlowBackground).padding(14.dp), fontSize = 12.sp)
    }
}

@Composable
private fun WatchOnlineVideo(
    video: FlowVideo,
    stream: ResolvedStream,
    details: FlowWatchDetails?,
    related: List<FlowVideo>,
    onBack: () -> Unit,
    onVideoClick: (FlowVideo) -> Unit,
    onDownload: (FlowVideo) -> Unit,
    downloadMessage: String?,
    onOpenChannel: (String, String) -> Unit,
    onLike: suspend (String, Boolean) -> Unit,
    isSaved: Boolean,
    onToggleSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var subscribed by remember(video.id) { mutableStateOf(details?.isSubscribed ?: false) }
    var subscribeBusy by remember { mutableStateOf(false) }
    var subscribeError by remember { mutableStateOf<String?>(null) }
    var liked by remember(video.id) { mutableStateOf(details?.likeStatus == 1) }
    var likeBusy by remember { mutableStateOf(false) }
    var likeError by remember { mutableStateOf<String?>(null) }
    val player = rememberFlowMediaController()
    LaunchedEffect(player, stream.uri, stream.mimeType) {
        player?.let {
            val builder = MediaItem.Builder().setUri(stream.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(video.title)
                        .setArtist(video.channelTitle)
                        .setArtworkUri(video.thumbnailUrl?.let(Uri::parse))
                        .build()
                )
            if (!stream.mimeType.isNullOrBlank()) builder.setMimeType(stream.mimeType)
            it.setMediaItem(builder.build())
            it.prepare()
            it.playWhenReady = true
        }
    }
    LaunchedEffect(details?.isSubscribed) {
        if (details != null) subscribed = details.isSubscribed
    }
    LaunchedEffect(details?.likeStatus) {
        if (details != null) liked = details.likeStatus == 1
    }
    DisposableEffect(player) {
        onDispose { stream.cleanupPath?.let { File(it).delete() } }
    }
    Column(Modifier.fillMaxSize().background(FlowBackground)) {
        Row(
            Modifier.fillMaxWidth().background(FlowBackground).clickable(onClick = onBack).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            Text("  Flow", fontWeight = FontWeight.Bold)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                if (player != null) {
                    AndroidView(
                        factory = { viewContext -> PlayerView(viewContext).apply {
                            this.player = player
                            useController = true
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        } },
                        update = { it.player = player },
                        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    )
                } else {
                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = FlowAccent)
                    }
                }
            }
            item {
                if (player != null) TrackPickerControls(player, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp))
            }
            item {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(video.title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        listOfNotNull(details?.viewCount, video.publishedAt).joinToString(" • "),
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(details?.author ?: video.channelTitle ?: "Channel", fontWeight = FontWeight.SemiBold)
                            Text(video.channelTitle ?: "", color = Color.LightGray, fontSize = 11.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                enabled = !likeBusy,
                                onClick = {
                                    likeBusy = true
                                    likeError = null
                                    scope.launch {
                                        try {
                                            onLike(video.id, !liked)
                                            liked = !liked
                                        } catch (error: Exception) {
                                            likeError = error.message ?: "Like action failed."
                                        } finally {
                                            likeBusy = false
                                        }
                                    }
                                }
                            ) { Text(if (liked) "Liked" else "Like") }
                            OutlinedButton(onClick = onToggleSaved) { Text(if (isSaved) "Saved" else "Save") }
                            OutlinedButton(onClick = { onDownload(video) }) {
                                Icon(Icons.Default.Download, contentDescription = null)
                                Text("Download")
                            }
                        }
                        if (video.channelId != null) {
                            Button(
                                enabled = !subscribeBusy,
                                onClick = {
                                    subscribeBusy = true
                                    subscribeError = null
                                    scope.launch {
                                        try {
                                            val account = NewTubeAccountProvider()
                                            if (subscribed) account.unsubscribe(video.channelId)
                                            else account.subscribe(video.channelId)
                                            subscribed = !subscribed
                                        } catch (error: Exception) {
                                            subscribeError = error.message ?: "Subscription update failed."
                                        } finally {
                                            subscribeBusy = false
                                        }
                                    }
                                }
                            ) { Text(if (subscribed) "Subscribed" else "Subscribe") }
                        }
                    }
                    if (!downloadMessage.isNullOrBlank()) {
                        Text(downloadMessage, color = Color(0xFF9CC3FF), fontSize = 12.sp)
                    }
                    if (!subscribeError.isNullOrBlank()) {
                        Text(subscribeError!!, color = Color(0xFFFF8A80), fontSize = 12.sp)
                    }
                    if (!likeError.isNullOrBlank()) {
                        Text(likeError!!, color = Color(0xFFFF8A80), fontSize = 12.sp)
                    }
                    if (!details?.description.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            details?.description ?: "",
                            modifier = Modifier.fillMaxWidth().background(FlowSurface, RoundedCornerShape(12.dp)).padding(12.dp),
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            if (related.isNotEmpty()) {
                item {
                    Text(
                        "Up next",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
                items(related, key = { it.id }) { item ->
                    OnlineVideoRow(item) { onVideoClick(item) }
                }
            }
        }
    }
}

@Composable
private fun PlaybackPreparingScreen(video: FlowVideo, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(FlowBackground)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onBack).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            Text("  ${video.title}", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!video.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            )
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = FlowAccent)
                Spacer(Modifier.height(12.dp))
                Text("Starting playback…", color = Color.LightGray)
            }
        }
    }
}

@Composable
private fun ShortsPreparingScreen(video: FlowVideo, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (!video.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(color = Color.White)
            Spacer(Modifier.height(12.dp))
            Text("Loading Short…", color = Color.White)
        }
        Row(
            Modifier.align(Alignment.TopStart).fillMaxWidth().clickable(onClick = onBack).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
            Text("  Shorts", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Text(
            video.title,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(20.dp),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WatchShortsVideo(
    video: FlowVideo,
    stream: ResolvedStream,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit
) {
    val player = rememberFlowMediaController()
    LaunchedEffect(player, stream.uri, stream.mimeType) {
        player?.let {
            val item = MediaItem.Builder().setUri(stream.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(video.title)
                        .setArtist(video.channelTitle)
                        .setArtworkUri(video.thumbnailUrl?.let(Uri::parse))
                        .build()
                )
                .apply { stream.mimeType?.let(::setMimeType) }
                .build()
            it.setMediaItem(item)
            it.prepare()
            it.playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { stream.cleanupPath?.let { File(it).delete() } }
    }
    var dragDistance by remember(video.id) { mutableFloatStateOf(0f) }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(video.id) {
                detectVerticalDragGestures(
                    onDragStart = { dragDistance = 0f },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        dragDistance += amount
                    },
                    onDragEnd = {
                        when {
                            dragDistance < -80f -> onNext()
                            dragDistance > 80f -> onPrevious()
                        }
                        dragDistance = 0f
                    }
                )
            }
    ) {
        if (player != null) {
            AndroidView(
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = player
                        useController = true
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    }
                },
                update = { it.player = player },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }
        Row(
            Modifier.align(Alignment.TopStart).fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.28f))
                .clickable(onClick = onBack).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
            Text("  Shorts", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.35f)).padding(18.dp)
        ) {
            if (player != null) TrackPickerControls(player, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text(video.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 3)
            Spacer(Modifier.height(4.dp))
            Text(video.channelTitle ?: "", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Text("Swipe up for next • Swipe down for previous", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun DownloadList(
    workInfos: List<WorkInfo>,
    message: String?,
    onCancel: (UUID) -> Unit,
    onRetry: (WorkInfo) -> Unit,
    onDelete: (WorkInfo) -> Unit,
    onOpen: (path: String, title: String) -> Unit
) {
    if (!message.isNullOrBlank()) {
        Text(message, color = Color.LightGray, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp))
    }
    if (workInfos.isEmpty()) {
        CenterMessage("No downloads yet. Open a video and tap Download.")
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(workInfos, key = { it.id }) { info ->
            val title = info.progress.getString(FlowDownloadWorker.KEY_TITLE)
                ?: info.outputData.getString(FlowDownloadWorker.KEY_TITLE)
                ?: "Flow video"
            val bytes = info.progress.getLong(FlowDownloadWorker.KEY_BYTES, 0L)
            val total = info.progress.getLong(FlowDownloadWorker.KEY_TOTAL, -1L)
            val quality = info.outputData.getInt(FlowDownloadWorker.KEY_QUALITY, 0)
            val error = info.outputData.getString(FlowDownloadWorker.KEY_ERROR)
            val outputPath = info.outputData.getString(FlowDownloadWorker.KEY_OUTPUT_PATH)
                ?: info.progress.getString(FlowDownloadWorker.KEY_OUTPUT_PATH)
            val percent = if (total > 0) ((bytes * 100) / total).toInt().coerceIn(0, 100) else 0
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                    .background(FlowSurface, RoundedCornerShape(12.dp))
                    .clickable(enabled = info.state == WorkInfo.State.SUCCEEDED && outputPath != null) {
                        outputPath?.let { onOpen(it, title) }
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Download, contentDescription = null, tint = FlowAccent, modifier = Modifier.size(30.dp))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        when (info.state) {
                            WorkInfo.State.SUCCEEDED -> "Completed" + if (quality > 0) " • " + quality + "p" else ""
                            WorkInfo.State.RUNNING -> "Downloading • " + if (total > 0) percent.toString() + "%" else formatBytes(bytes)
                            WorkInfo.State.ENQUEUED -> "Queued"
                            WorkInfo.State.BLOCKED -> "Waiting"
                            WorkInfo.State.CANCELLED -> "Cancelled"
                            WorkInfo.State.FAILED -> error ?: "Failed"
                        },
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )
                    if (info.state == WorkInfo.State.RUNNING && total > 0) {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                    if (info.state == WorkInfo.State.SUCCEEDED) {
                        if (!outputPath.isNullOrBlank()) Text(File(outputPath).name + " • Tap to play offline", color = Color.Gray, fontSize = 10.sp)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (info.state == WorkInfo.State.RUNNING || info.state == WorkInfo.State.ENQUEUED || info.state == WorkInfo.State.BLOCKED) {
                        Text(
                            "Pause",
                            modifier = Modifier.clickable { onCancel(info.id) }.padding(8.dp),
                            color = Color(0xFFFF8A80),
                            fontSize = 12.sp
                        )
                    }
                    if (info.state == WorkInfo.State.FAILED || info.state == WorkInfo.State.CANCELLED) {
                        Text(
                            if (info.state == WorkInfo.State.CANCELLED) "Resume" else "Retry",
                            modifier = Modifier.clickable { onRetry(info) }.padding(8.dp),
                            color = FlowAccent,
                            fontSize = 12.sp
                        )
                    }
                    if (info.state == WorkInfo.State.SUCCEEDED || info.state == WorkInfo.State.FAILED || info.state == WorkInfo.State.CANCELLED) {
                        Text(
                            "Delete",
                            modifier = Modifier.clickable { onDelete(info) }.padding(8.dp),
                            color = Color(0xFFFF8A80),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}



@Composable
private fun rememberFlowMediaController(): MediaController? {
    val context = LocalContext.current
    var controller by remember { mutableStateOf<MediaController?>(null) }
    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, FlowPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                try { controller = future.get() } catch (_: Exception) { controller = null }
            },
            ContextCompat.getMainExecutor(context)
        )
        onDispose {
            MediaController.releaseFuture(future)
            controller = null
        }
    }
    return controller
}

@Composable
private fun TrackPickerControls(player: Player, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = {
            TrackSelectionDialogBuilder(context, "Audio track", player, C.TRACK_TYPE_AUDIO).build().show()
        }) { Text("Audio") }
        OutlinedButton(onClick = {
            TrackSelectionDialogBuilder(context, "Subtitles", player, C.TRACK_TYPE_TEXT).build().show()
        }) { Text("Subtitles") }
    }
}

@Composable
private fun CenterMessage(message: String) {
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Text(message, color = Color.LightGray)
    }
}

private fun hasVideoPermission(context: Context): Boolean {
    val full = ContextCompat.checkSelfPermission(context, videoPermission()) == PackageManager.PERMISSION_GRANTED
    val selected = Build.VERSION.SDK_INT >= 34 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
    return full || selected
}

private fun videoPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun videoPermission(): String =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE

private fun queryDeviceVideos(context: Context): List<DeviceVideo> {
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.DURATION, MediaStore.Video.Media.SIZE)
    val sortOrder = MediaStore.Video.Media.DATE_ADDED + " DESC"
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
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1_000_000_000.0)
    bytes >= 1_000_000 -> "%.0f MB".format(bytes / 1_000_000.0)
    else -> "%.0f KB".format(bytes / 1_000.0)
}
