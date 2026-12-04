package com.saadrasool69.flow.data.provider

import com.saadrasool69.flow.data.provider.AccountPage
import com.saadrasool69.flow.data.provider.FlowAccount
import com.saadrasool69.flow.data.provider.FlowChannel
import com.saadrasool69.flow.data.provider.FlowPlaylist
import com.saadrasool69.flow.data.provider.FlowAccountProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * NewTube account adapter. Authentication uses NewTube's device-code flow;
 * no OAuth credentials or refresh tokens are stored in Flow source code.
 */
class NewTubeAccountProvider : FlowAccountProvider {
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
                    FlowPlaylist(
                        id = item.playlistId ?: item.videoId ?: item.id.toString(),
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
