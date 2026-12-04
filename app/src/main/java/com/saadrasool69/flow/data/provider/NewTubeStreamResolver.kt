package com.saadrasool69.flow.data.provider

import android.content.Context
import android.net.Uri
import com.saadrasool69.flow.data.model.FlowVideo
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Resolves NewTube playback metadata into Media3-consumable sources.
 * NewTube's generated MPD is used for adaptive DASH formats without a manifest URL.
 */
class NewTubeStreamResolver(context: Context) : StreamResolver {
    private val appContext = context.applicationContext

    companion object {
        const val MEDIA_USER_AGENT = "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/116.0.0.0 Mobile Safari/537.36"
    }

    /**
     * Warm NewTube's format cache before the user opens a video. NewTube keeps a short-lived
     * per-video cache and preconnects the signed media host; this call deliberately uses its
     * speculative path so it cannot disturb the currently playing video's routing state.
     */
    suspend fun prefetch(video: FlowVideo) = withContext(Dispatchers.IO) {
        NewTubeRuntime.serviceManager().mediaItemService.getSpeculativeFormatInfo(video.id)
    }

    /** Selects a muxed direct URL at or below 1080p for the Android system downloader. */
    suspend fun resolveDownload(video: FlowVideo): ResolvedDownload = withContext(Dispatchers.IO) {
        val info = NewTubeRuntime.serviceManager().mediaItemService.getFormatInfo(video.id)
            ?: error("No download information was returned for this video.")
        if (info.isUnplayable) error(info.playabilityReason ?: "This video is not downloadable.")
        val selected = info.urlFormats.orEmpty()
            .filter { !it.url.isNullOrBlank() && it.formatType != MediaFormat.FORMAT_TYPE_SABR && it.height in 1..1080 }
            .maxByOrNull { it.height }
            ?: error("No direct download format at or below 1080p is available for this video.")
        ResolvedDownload(
            uri = selected.url,
            title = info.title ?: video.title,
            mimeType = selected.mimeType,
            qualityHeight = selected.height,
            itag = selected.getITag(),
            contentLength = selected.getClen()?.toLongOrNull() ?: -1L,
            userAgent = MEDIA_USER_AGENT
        )
    }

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
            info.containsDashFormats() -> {
                val manifest = info.createMpdStream()
                    ?: error("NewTube could not generate the DASH manifest.")
                val file = File.createTempFile("flow-" + video.id + "-", ".mpd", appContext.cacheDir)
                try {
                    file.outputStream().use { output -> manifest.use { input -> input.copyTo(output) } }
                } catch (error: Exception) {
                    file.delete()
                    throw error
                }
                ResolvedStream(
                    uri = Uri.fromFile(file).toString(),
                    mimeType = "application/dash+xml",
                    title = info.title ?: video.title,
                    cleanupPath = file.absolutePath
                )
            }
            else -> {
                val formats = (info.urlFormats.orEmpty() + info.adaptiveFormats.orEmpty())
                val selected = formats
                    .filter { !it.url.isNullOrBlank() && it.formatType != MediaFormat.FORMAT_TYPE_SABR }
                    .filter { it.height <= 1080 || it.height <= 0 }
                    .maxWithOrNull(compareBy<com.liskovsoft.mediaserviceinterfaces.data.MediaFormat> { it.height }.thenBy { it.bitrate })
                    ?: error(if (info.containsSabrFormats()) "This video is currently available only through YouTube's SABR delivery, which this mobile player has not enabled. Try another video or retry later." else "No directly playable stream is available for this video.")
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
