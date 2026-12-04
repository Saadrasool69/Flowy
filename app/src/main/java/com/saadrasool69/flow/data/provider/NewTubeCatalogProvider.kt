package com.saadrasool69.flow.data.provider

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import java.util.concurrent.ConcurrentHashMap
import com.saadrasool69.flow.data.model.FlowVideo
import com.saadrasool69.flow.data.model.VideoPage
import com.saadrasool69.flow.data.model.VideoQuery
import io.reactivex.rxjava3.core.Observable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Adapter from NewTube's MediaServiceCore catalogue to Flow's provider-neutral models.
 * Network calls are always made on Dispatchers.IO.
 */
class NewTubeCatalogProvider : ContentCatalogProvider {
    companion object {
        private val videoItems = ConcurrentHashMap<String, MediaItem>()
    }

    private val pendingPages = ConcurrentHashMap<String, MediaGroup>()

    suspend fun setLiked(videoId: String, liked: Boolean) = withContext(Dispatchers.IO) {
        val item = videoItems[videoId] ?: error("Video details are no longer available. Reopen it from the feed and try again.")
        val service = NewTubeRuntime.serviceManager().mediaItemService
        if (liked) service.setLike(item) else service.removeLike(item)
    }

    override suspend fun getHomeFeed(pageToken: String?, pageSize: Int): VideoPage =
        withContext(Dispatchers.IO) {
            if (pageToken != null) return@withContext continuePage(pageToken)
            val groups = NewTubeRuntime.serviceManager().contentService.home.orEmpty()
            mapGroups(groups)
        }

    override suspend fun search(query: VideoQuery): VideoPage =
        withContext(Dispatchers.IO) {
            if (query.pageToken != null) return@withContext continuePage(query.pageToken)
            mapGroups(NewTubeRuntime.serviceManager().contentService.getSearch(query.text).orEmpty())
        }

    override suspend fun getChannelVideos(channelId: String, pageToken: String?): VideoPage =
        withContext(Dispatchers.IO) {
            if (pageToken != null) return@withContext continuePage(pageToken)
            val groups = NewTubeRuntime.serviceManager().contentService
                .getChannelObserve(channelId).blockingFirst().orEmpty()
            mapGroups(groups)
        }

    override suspend fun getRelatedVideos(videoId: String, pageToken: String?): VideoPage =
        withContext(Dispatchers.IO) {
            if (pageToken != null) return@withContext continuePage(pageToken)
            val metadata = NewTubeRuntime.serviceManager().mediaItemService.getMetadata(videoId)
            mapGroups(metadata?.suggestions.orEmpty())
        }

    override suspend fun getShorts(pageToken: String?): VideoPage =
        withContext(Dispatchers.IO) {
            if (pageToken != null) return@withContext continuePage(pageToken)
            val group = NewTubeRuntime.serviceManager().contentService.shortsObserve.blockingFirst()
            mapGroups(listOfNotNull(group))
        }

    override suspend fun getLiveVideos(pageToken: String?): VideoPage =
        withContext(Dispatchers.IO) {
            if (pageToken != null) return@withContext continuePage(pageToken)
            val groups = NewTubeRuntime.serviceManager().contentService.liveObserve.blockingFirst().orEmpty()
            mapGroups(groups)
        }

    override suspend fun getMusicFeed(pageToken: String?): VideoPage = withContext(Dispatchers.IO) {
        if (pageToken != null) return@withContext continuePage(pageToken)
        val groups = NewTubeRuntime.serviceManager().contentService.musicObserve.blockingFirst().orEmpty()
        mapGroups(groups)
    }

    override suspend fun getSubscriptionsFeed(pageToken: String?): VideoPage = withContext(Dispatchers.IO) {
        if (pageToken != null) return@withContext continuePage(pageToken)
        val group = NewTubeRuntime.serviceManager().contentService.subscriptions
        mapGroups(listOfNotNull(group))
    }

    private fun continuePage(token: String): VideoPage {
        val group = pendingPages.remove(token) ?: return VideoPage(emptyList())
        val next = NewTubeRuntime.serviceManager().contentService.continueGroup(group)
        return mapGroups(listOfNotNull(next))
    }

    private fun mapGroups(groups: List<MediaGroup>): VideoPage {
        val items = groups.flatMap { group ->
            group.mediaItems.orEmpty().mapNotNull(::mapItem)
        }
        val nextGroup = groups.firstOrNull { !it.nextPageKey.isNullOrBlank() }
        val token = nextGroup?.let {
            UUID.randomUUID().toString().also { key -> pendingPages[key] = it }
        }
        return VideoPage(items = items, nextPageToken = token)
    }

    private fun mapItem(item: MediaItem): FlowVideo? {
        val videoId = item.videoId ?: return null
        videoItems[videoId] = item
        return FlowVideo(
            id = videoId,
            title = item.title ?: "Untitled video",
            channelId = item.channelId,
            channelTitle = item.author,
            thumbnailUrl = item.cardImageUrl,
            durationMs = item.durationMs.takeIf { it > 0 },
            viewCount = null,
            publishedAt = item.productionDate,
            description = item.secondTitle?.toString(),
            isLive = item.isLive,
            isShort = item.isShorts
        )
    }
}
