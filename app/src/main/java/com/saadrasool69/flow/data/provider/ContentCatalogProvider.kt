package com.saadrasool69.flow.data.provider

import com.saadrasool69.flow.data.model.FlowVideo
import com.saadrasool69.flow.data.model.VideoPage
import com.saadrasool69.flow.data.model.VideoQuery

/**
 * Read-only catalogue boundary. Implementations may use an official API or
 * another explicitly supported provider. UI and repositories stay provider-neutral.
 */
interface ContentCatalogProvider {
    suspend fun getHomeFeed(pageToken: String? = null, pageSize: Int = 20): VideoPage
    suspend fun search(query: VideoQuery): VideoPage
    suspend fun getChannelVideos(channelId: String, pageToken: String? = null): VideoPage
    suspend fun getRelatedVideos(videoId: String, pageToken: String? = null): VideoPage
    suspend fun getShorts(pageToken: String? = null): VideoPage
    suspend fun getLiveVideos(pageToken: String? = null): VideoPage
    suspend fun getMusicFeed(pageToken: String? = null): VideoPage
    suspend fun getSubscriptionsFeed(pageToken: String? = null): VideoPage
}

/** Resolves a playable source separately from catalogue metadata. */
interface StreamResolver {
    suspend fun resolve(video: FlowVideo): ResolvedStream
}

data class ResolvedDownload(
    val uri: String,
    val title: String,
    val mimeType: String?,
    val qualityHeight: Int,
    val itag: String,
    val contentLength: Long,
    val userAgent: String
)

data class ResolvedStream(
    val uri: String,
    val mimeType: String? = null,
    val title: String = "",
    val headers: Map<String, String> = emptyMap(),
    val expiresAtEpochSeconds: Long? = null,
    val availableQualities: List<Int> = emptyList(),
    val cleanupPath: String? = null
)

/** Account operations are isolated from public catalogue access. */
interface FlowAccountProvider {
    suspend fun signIn()
    suspend fun signOut()
    suspend fun getCurrentAccount(): FlowAccount?
    suspend fun getSubscriptions(pageToken: String? = null): AccountPage<FlowChannel>
    suspend fun getPlaylists(pageToken: String? = null): AccountPage<FlowPlaylist>
    suspend fun subscribe(channelId: String)
    suspend fun unsubscribe(channelId: String)
}

data class FlowAccount(val id: String, val displayName: String, val avatarUrl: String?)
data class FlowChannel(val id: String, val title: String, val thumbnailUrl: String?)
data class FlowPlaylist(val id: String, val title: String, val itemCount: Int)
data class AccountPage<T>(val items: List<T>, val nextPageToken: String? = null)
