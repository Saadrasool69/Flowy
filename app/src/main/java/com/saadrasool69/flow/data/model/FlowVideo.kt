package com.saadrasool69.flow.data.model

/**
 * Provider-neutral video metadata. UI code must not depend on NewTube or YouTube
 * implementation classes.
 */
data class FlowVideo(
    val id: String,
    val title: String,
    val channelId: String?,
    val channelTitle: String?,
    val thumbnailUrl: String?,
    val durationMs: Long?,
    val viewCount: Long?,
    val publishedAt: String?,
    val description: String? = null,
    val isLive: Boolean = false,
    val isShort: Boolean = false
)

data class VideoPage(
    val items: List<FlowVideo>,
    val nextPageToken: String? = null
)

data class VideoQuery(
    val text: String,
    val pageToken: String? = null,
    val pageSize: Int = 20
)
