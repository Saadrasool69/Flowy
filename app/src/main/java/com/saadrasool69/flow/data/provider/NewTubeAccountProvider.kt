package com.saadrasool69.flow.data.provider

import com.saadrasool69.flow.data.provider.AccountPage
import com.saadrasool69.flow.data.provider.FlowAccount
import com.saadrasool69.flow.data.provider.FlowChannel
import com.saadrasool69.flow.data.provider.FlowPlaylist
import com.saadrasool69.flow.data.provider.FlowAccountProvider
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.saadrasool69.flow.data.model.FlowVideo
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * NewTube account adapter. Authentication uses NewTube's device-code flow;
 * no OAuth credentials or refresh tokens are stored in Flow source code.
 */
class NewTubeAccountProvider : FlowAccountProvider {
    companion object {
        private val playlistItems = ConcurrentHashMap<String, MediaItem>()
    }

    suspend fun getPlaylistVideos(playlistId: String): List<FlowVideo> = withContext(Dispatchers.IO) {
        val item = playlistItems[playlistId] ?: error("Playlist details are no longer available. Refresh your playlists.")
        val group = NewTubeRuntime.serviceManager().contentService.getGroup(item)
            ?: return@withContext emptyList()
        group.mediaItems.orEmpty().mapNotNull { media ->
            val id = media.videoId ?: return@mapNotNull null
            FlowVideo(
                id = id,
                title = media.title ?: "Untitled video",
                channelId = media.channelId,
                channelTitle = media.author,
                thumbnailUrl = media.cardImageUrl,
                durationMs = media.durationMs.takeIf { it > 0 },
                viewCount = null,
                publishedAt = media.productionDate,
                description = media.secondTitle?.toString(),
                isLive = media.isLive,
                isShort = media.isShorts
            )
        }
    }
    override suspend fun signIn() = withContext(Dispatchers.IO) {
        NewTubeRuntime.serviceManager().signInService.signInObserve().blockingSubscribe()
    }

    override suspend fun signOut(): Unit = withContext(Dispatchers.IO) {
        val service = NewTubeRuntime.serviceManager().signInService
        service.selectedAccount?.let(service::removeAccount)
        Unit
    }

    override suspend fun getCurrentAccount(): FlowAccount? = withContext(Dispatchers.IO) {
        val account = NewTubeRuntime.serviceManager().signInService.selectedAccount
            ?: return@withContext null
        FlowAccount(
            id = account.id.toString(),
            displayName = account.name ?: "YouTube account",
            avatarUrl = account.avatarImageUrl
        )
    }

    override suspend fun getSubscriptions(pageToken: String?): AccountPage<FlowChannel> =
        withContext(Dispatchers.IO) {
            val group = NewTubeRuntime.serviceManager().contentService.subscribedChannels
            AccountPage(
                items = group?.mediaItems.orEmpty().mapNotNull { item ->
                    val id = item.channelId ?: item.videoId ?: return@mapNotNull null
                    FlowChannel(id, item.title ?: "Channel", item.cardImageUrl)
                },
                nextPageToken = null
            )
        }

    override suspend fun getPlaylists(pageToken: String?): AccountPage<FlowPlaylist> =
        withContext(Dispatchers.IO) {
            val group = NewTubeRuntime.serviceManager().contentService.playlistsObserve.blockingFirst()
            AccountPage(
                items = group?.mediaItems.orEmpty().map { item ->
                    val playlistId = item.playlistId ?: item.videoId ?: item.id.toString()
                    playlistItems[playlistId] = item
                    FlowPlaylist(
                        id = playlistId,
                        title = item.title ?: "Playlist",
                        itemCount = 0
                    )
                },
                nextPageToken = group?.nextPageKey
            )
        }

    override suspend fun subscribe(channelId: String) = withContext(Dispatchers.IO) {
        NewTubeRuntime.serviceManager().mediaItemService.subscribe(channelId)
    }

    override suspend fun unsubscribe(channelId: String) = withContext(Dispatchers.IO) {
        NewTubeRuntime.serviceManager().mediaItemService.unsubscribe(channelId)
    }
}
