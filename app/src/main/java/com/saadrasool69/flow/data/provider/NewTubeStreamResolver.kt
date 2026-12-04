package com.saadrasool69.flow.data.provider

import com.saadrasool69.flow.data.model.FlowVideo
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolves only stream types the current Media3 player can consume directly.
 * SABR-only streams require NewTube's dedicated SABR Media3 data-source integration
 * and are deliberately not misreported as ordinary DASH/HLS URLs.
 */
class NewTubeStreamResolver : StreamResolver {
    override suspend fun resolve(video: FlowVideo): ResolvedStream = withContext(Dispatchers.IO) {
        val info = NewTubeRuntime.serviceManager().mediaItemService.getFormatInfo(video.id)
            ?: error("No playback information was returned for this video.")
        if (info.isUnplayable || !info.containsMedia()) {
            error(info.playabilityReason ?: "This video is not playable.")
        }

        when {
            info.containsHlsUrl() -> ResolvedStream(
                uri = info.hlsManifestUrl,
                mimeType = "application/x-mpegURL",
                title = info.title ?: video.title
            )
            info.containsDashUrl() -> ResolvedStream(
                uri = info.dashManifestUrl,
                mimeType = "application/dash+xml",
                title = info.title ?: video.title
            )
            else -> {
                val formats = (info.urlFormats.orEmpty() + info.adaptiveFormats.orEmpty())
                val selected = formats.firstOrNull { !it.url.isNullOrBlank() && it.formatType != MediaFormat.FORMAT_TYPE_SABR }
                    ?: error("No directly playable stream is available. This video may require SABR playback.")
                ResolvedStream(
                    uri = selected.url,
                    mimeType = selected.mimeType,
                    title = info.title ?: video.title,
                    availableQualities = formats.mapNotNull { it.height.takeIf { h -> h > 0 } }.distinct().sorted()
                )
            }
        }
    }
}
