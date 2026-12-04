package com.saadrasool69.flow.data.repository

import com.saadrasool69.flow.data.model.FlowVideo
import com.saadrasool69.flow.data.model.VideoPage
import com.saadrasool69.flow.data.model.VideoQuery
import com.saadrasool69.flow.data.provider.ContentCatalogProvider

/**
 * Application-facing catalogue repository. It deliberately reports an
 * unavailable provider instead of inventing sample online content.
 */
class VideoCatalogRepository(
    private val provider: ContentCatalogProvider?
) {
    val isAvailable: Boolean get() = provider != null

    suspend fun home(pageToken: String? = null): VideoPage =
        requireProvider().getHomeFeed(pageToken)

    suspend fun search(text: String, pageToken: String? = null): VideoPage =
        requireProvider().search(VideoQuery(text = text, pageToken = pageToken))

    suspend fun channel(channelId: String, pageToken: String? = null): VideoPage =
        requireProvider().getChannelVideos(channelId, pageToken)

    suspend fun related(videoId: String, pageToken: String? = null): VideoPage =
        requireProvider().getRelatedVideos(videoId, pageToken)

    suspend fun shorts(pageToken: String? = null): VideoPage =
        requireProvider().getShorts(pageToken)

    suspend fun live(pageToken: String? = null): VideoPage =
        requireProvider().getLiveVideos(pageToken)

    suspend fun music(pageToken: String? = null): VideoPage =
        requireProvider().getMusicFeed(pageToken)

    suspend fun subscriptions(pageToken: String? = null): VideoPage =
        requireProvider().getSubscriptionsFeed(pageToken)

    private fun requireProvider(): ContentCatalogProvider =
        checkNotNull(provider) { "Online catalogue provider is not configured." }
}
