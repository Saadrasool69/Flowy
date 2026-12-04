package com.saadrasool69.flow.data.repository

import android.content.Context
import com.saadrasool69.flow.data.model.FlowVideo
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small private on-device history and saved-video store.
 * Only public video metadata is persisted; signed stream URLs and account tokens are never stored.
 */
class FlowLibraryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("flow_library_v1", Context.MODE_PRIVATE)

    @Synchronized
    fun addToHistory(video: FlowVideo) {
        val items = read(KEY_HISTORY).filterNot { it.id == video.id }.toMutableList()
        items.add(0, video)
        write(KEY_HISTORY, items.take(MAX_HISTORY))
    }

    @Synchronized
    fun getHistory(): List<FlowVideo> = read(KEY_HISTORY)

    @Synchronized
    fun getSaved(): List<FlowVideo> = read(KEY_SAVED)

    @Synchronized
    fun isSaved(videoId: String): Boolean = getSaved().any { it.id == videoId }

    @Synchronized
    fun toggleSaved(video: FlowVideo): Boolean {
        val items = getSaved().toMutableList()
        val existing = items.indexOfFirst { it.id == video.id }
        val saved = existing < 0
        if (saved) items.add(0, video) else items.removeAt(existing)
        write(KEY_SAVED, items.take(MAX_SAVED))
        return saved
    }

    @Synchronized
    fun removeSaved(videoId: String) {
        write(KEY_SAVED, getSaved().filterNot { it.id == videoId })
    }

    private fun read(key: String): List<FlowVideo> {
        val array = try { JSONArray(prefs.getString(key, "[]")) } catch (_: Exception) { JSONArray() }
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                add(
                    FlowVideo(
                        id = id,
                        title = item.optString("title", "Untitled video"),
                        channelId = item.optString("channelId").takeIf { it.isNotBlank() },
                        channelTitle = item.optString("channelTitle").takeIf { it.isNotBlank() },
                        thumbnailUrl = item.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                        durationMs = item.optLong("durationMs", -1L).takeIf { it >= 0 },
                        viewCount = null,
                        publishedAt = item.optString("publishedAt").takeIf { it.isNotBlank() },
                        description = item.optString("description").takeIf { it.isNotBlank() },
                        isLive = item.optBoolean("isLive", false),
                        isShort = item.optBoolean("isShort", false)
                    )
                )
            }
        }
    }

    private fun write(key: String, videos: List<FlowVideo>) {
        val array = JSONArray()
        videos.forEach { video ->
            array.put(
                JSONObject()
                    .put("id", video.id)
                    .put("title", video.title)
                    .put("channelId", video.channelId ?: "")
                    .put("channelTitle", video.channelTitle ?: "")
                    .put("thumbnailUrl", video.thumbnailUrl ?: "")
                    .put("durationMs", video.durationMs ?: -1L)
                    .put("publishedAt", video.publishedAt ?: "")
                    .put("description", video.description ?: "")
                    .put("isLive", video.isLive)
                    .put("isShort", video.isShort)
            )
        }
        prefs.edit().putString(key, array.toString()).apply()
    }

    companion object {
        private const val KEY_HISTORY = "watch_history"
        private const val KEY_SAVED = "saved_videos"
        private const val MAX_HISTORY = 100
        private const val MAX_SAVED = 500
    }
}
