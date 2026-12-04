package com.saadrasool69.flow.downloads

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.ExistingWorkPolicy
import androidx.work.workDataOf
import com.saadrasool69.flow.data.model.FlowVideo
import com.saadrasool69.flow.data.provider.NewTubeRuntime
import com.saadrasool69.flow.data.provider.NewTubeStreamResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class FlowDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val videoId = inputData.getString(KEY_VIDEO_ID) ?: return Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: "Flow video"
        val video = FlowVideo(
            id = videoId,
            title = title,
            channelId = inputData.getString(KEY_CHANNEL_ID),
            channelTitle = inputData.getString(KEY_CHANNEL_TITLE),
            thumbnailUrl = inputData.getString(KEY_THUMBNAIL),
            durationMs = inputData.getLong(KEY_DURATION, 0L).takeIf { it > 0 },
            viewCount = null,
            publishedAt = null
        )

        return try {
            NewTubeRuntime.initialize(applicationContext)
            val resolver = NewTubeStreamResolver(applicationContext)
            val source = resolver.resolveDownload(video)
            val extension = if (source.mimeType?.contains("webm", ignoreCase = true) == true) "webm" else "mp4"
            val directory = applicationContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                ?: File(applicationContext.filesDir, "Movies")
            if (!directory.exists()) directory.mkdirs()
            val safeTitle = title.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').take(70).ifBlank { "FlowVideo" }
            val file = File(directory, safeTitle + "_" + videoId + "_" + source.itag + "." + extension)
            val availableBytes = StatFs(directory.absolutePath).availableBytes
            if (source.contentLength > 0 && availableBytes < source.contentLength + MIN_FREE_SPACE_BYTES) {
                error("Not enough free storage to download this video safely.")
            }

            setForeground(createForegroundInfo(title, 0))
            setProgress(workDataOf(KEY_TITLE to title, KEY_OUTPUT_PATH to file.absolutePath))
            val fetcher = FlowStreamFetcher()
            val bytes = withContext(Dispatchers.IO) {
                fetcher.fetch(
                    url = source.uri,
                    target = file,
                    expectedLength = source.contentLength,
                    userAgent = source.userAgent
                ) { downloaded, total ->
                    val percent = if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 100) else 0
                    setProgressAsync(workDataOf(KEY_TITLE to title, KEY_BYTES to downloaded, KEY_TOTAL to total))
                    setForegroundAsync(createForegroundInfo(title, percent))
                    !isStopped
                }
            }
            if (isStopped) return Result.failure()
            if (source.contentLength > 0 && bytes < source.contentLength) {
                error("The downloaded file is incomplete. Retry to continue the download.")
            }
            if (!file.exists() || file.length() <= 0L) error("The downloaded file is empty.")
            Result.success(
                workDataOf(
                    KEY_TITLE to title,
                    KEY_OUTPUT_PATH to file.absolutePath,
                    KEY_QUALITY to source.qualityHeight,
                    KEY_BYTES to bytes,
                    KEY_TOTAL to source.contentLength
                )
            )
        } catch (cancelled: FlowStreamFetcher.CancelledException) {
            Result.failure(workDataOf(KEY_TITLE to title, KEY_ERROR to "Download cancelled"))
        } catch (refused: FlowStreamFetcher.UrlRefusedException) {
            if (runAttemptCount < MAX_RETRIES) Result.retry()
            else Result.failure(workDataOf(KEY_TITLE to title, KEY_ERROR to "The stream link expired or was refused. Retry the download."))
        } catch (error: Exception) {
            if (runAttemptCount < MAX_RETRIES) Result.retry()
            else Result.failure(workDataOf(KEY_TITLE to title, KEY_ERROR to (error.message ?: "Download failed")))
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo =
        createForegroundInfo(inputData.getString(KEY_TITLE) ?: "Flow download", 0)

    private fun createForegroundInfo(title: String, progress: Int): ForegroundInfo {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Flow downloads", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText("Downloading with a 1080p maximum")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.coerceIn(0, 100), progress <= 0)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val TAG = "flow_video_download"
        const val KEY_VIDEO_ID = "video_id"
        const val KEY_TITLE = "title"
        const val KEY_CHANNEL_ID = "channel_id"
        const val KEY_CHANNEL_TITLE = "channel_title"
        const val KEY_THUMBNAIL = "thumbnail"
        const val KEY_DURATION = "duration_ms"
        const val KEY_BYTES = "downloaded_bytes"
        const val KEY_TOTAL = "total_bytes"
        const val KEY_OUTPUT_PATH = "output_path"
        const val KEY_QUALITY = "quality_height"
        const val KEY_ERROR = "error"
        private const val CHANNEL_ID = "flow_downloads"
        private const val NOTIFICATION_ID = 7402
        private const val MAX_RETRIES = 4
        private const val MIN_FREE_SPACE_BYTES = 20L * 1024L * 1024L
    }
}

class FlowDownloadRepository(context: Context) {
    private val appContext = context.applicationContext
    private val workManager = WorkManager.getInstance(appContext)

    fun enqueue(video: FlowVideo): UUID {
        val request = OneTimeWorkRequestBuilder<FlowDownloadWorker>()
            .setInputData(
                workDataOf(
                    FlowDownloadWorker.KEY_VIDEO_ID to video.id,
                    FlowDownloadWorker.KEY_TITLE to video.title,
                    FlowDownloadWorker.KEY_CHANNEL_ID to video.channelId,
                    FlowDownloadWorker.KEY_CHANNEL_TITLE to video.channelTitle,
                    FlowDownloadWorker.KEY_THUMBNAIL to video.thumbnailUrl,
                    FlowDownloadWorker.KEY_DURATION to (video.durationMs ?: 0L)
                )
            )
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(FlowDownloadWorker.TAG)
            .addTag("flow_video_id:" + video.id)
            .build()
        saveInput(request.id, video)
        workManager.enqueueUniqueWork("flow-download-" + video.id, ExistingWorkPolicy.REPLACE, request)
        return request.id
    }

    suspend fun getDownloads(): List<WorkInfo> = withContext(Dispatchers.IO) {
        val current = appContext.getSharedPreferences("flow_download_current", Context.MODE_PRIVATE)
        workManager.getWorkInfosByTag(FlowDownloadWorker.TAG).get().filter { info ->
            val videoId = info.tags.firstOrNull { it.startsWith("flow_video_id:") }?.substringAfter("flow_video_id:")
            videoId.isNullOrBlank() || current.getString(videoId, null) == null ||
                current.getString(videoId, null) == info.id.toString()
        }
    }

    fun cancel(id: UUID) {
        workManager.cancelWorkById(id)
    }

    suspend fun delete(info: WorkInfo): Boolean = withContext(Dispatchers.IO) {
        workManager.cancelWorkById(info.id).result.get()
        val path = info.outputData.getString(FlowDownloadWorker.KEY_OUTPUT_PATH)
            ?: info.progress.getString(FlowDownloadWorker.KEY_OUTPUT_PATH)
        val videoId = info.tags.firstOrNull { it.startsWith("flow_video_id:") }?.substringAfter("flow_video_id:")
        val root = File(
            contextMoviesDirectory(),
            ""
        ).canonicalFile
        val file = path?.let { File(it).canonicalFile }
        val safe = file != null && file.path.startsWith(root.path + File.separator)
        val removed = if (file == null) true else if (safe && file.exists()) file.delete() else safe
        appContext.getSharedPreferences("flow_download_inputs", Context.MODE_PRIVATE)
            .edit().remove(info.id.toString()).apply()
        if (!videoId.isNullOrBlank()) {
            val current = appContext.getSharedPreferences("flow_download_current", Context.MODE_PRIVATE)
            if (current.getString(videoId, null) == info.id.toString()) current.edit().remove(videoId).apply()
        }
        workManager.pruneWork().result.get()
        removed
    }

    fun retry(info: WorkInfo): UUID {
        val input = loadInput(info)
        val videoId = input.getString(FlowDownloadWorker.KEY_VIDEO_ID)
            ?: info.tags.firstOrNull { it.startsWith("flow_video_id:") }?.substringAfter("flow_video_id:")
            ?: error("The original download details are no longer available.")
        val request = OneTimeWorkRequestBuilder<FlowDownloadWorker>()
            .setInputData(input)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(FlowDownloadWorker.TAG)
            .addTag("flow_video_id:" + videoId)
            .build()
        saveInput(request.id, input)
        workManager.enqueueUniqueWork(
            "flow-download-" + videoId,
            ExistingWorkPolicy.REPLACE,
            request
        )
        return request.id
    }

    private fun saveInput(id: UUID, video: FlowVideo) {
        val json = JSONObject()
            .put(FlowDownloadWorker.KEY_VIDEO_ID, video.id)
            .put(FlowDownloadWorker.KEY_TITLE, video.title)
            .put(FlowDownloadWorker.KEY_CHANNEL_ID, video.channelId ?: "")
            .put(FlowDownloadWorker.KEY_CHANNEL_TITLE, video.channelTitle ?: "")
            .put(FlowDownloadWorker.KEY_THUMBNAIL, video.thumbnailUrl ?: "")
            .put(FlowDownloadWorker.KEY_DURATION, video.durationMs ?: 0L)
        appContext.getSharedPreferences("flow_download_inputs", Context.MODE_PRIVATE)
            .edit().putString(id.toString(), json.toString()).apply()
        appContext.getSharedPreferences("flow_download_current", Context.MODE_PRIVATE)
            .edit().putString(video.id, id.toString()).apply()
    }

    private fun saveInput(id: UUID, data: Data) {
        val json = JSONObject()
            .put(FlowDownloadWorker.KEY_VIDEO_ID, data.getString(FlowDownloadWorker.KEY_VIDEO_ID) ?: "")
            .put(FlowDownloadWorker.KEY_TITLE, data.getString(FlowDownloadWorker.KEY_TITLE) ?: "Flow video")
            .put(FlowDownloadWorker.KEY_CHANNEL_ID, data.getString(FlowDownloadWorker.KEY_CHANNEL_ID) ?: "")
            .put(FlowDownloadWorker.KEY_CHANNEL_TITLE, data.getString(FlowDownloadWorker.KEY_CHANNEL_TITLE) ?: "")
            .put(FlowDownloadWorker.KEY_THUMBNAIL, data.getString(FlowDownloadWorker.KEY_THUMBNAIL) ?: "")
            .put(FlowDownloadWorker.KEY_DURATION, data.getLong(FlowDownloadWorker.KEY_DURATION, 0L))
        appContext.getSharedPreferences("flow_download_inputs", Context.MODE_PRIVATE)
            .edit().putString(id.toString(), json.toString()).apply()
        val videoId = data.getString(FlowDownloadWorker.KEY_VIDEO_ID)
        if (!videoId.isNullOrBlank()) {
            appContext.getSharedPreferences("flow_download_current", Context.MODE_PRIVATE)
                .edit().putString(videoId, id.toString()).apply()
        }
    }

    private fun loadInput(info: WorkInfo): Data {
        val json = try {
            JSONObject(appContext.getSharedPreferences("flow_download_inputs", Context.MODE_PRIVATE)
                .getString(info.id.toString(), "{}"))
        } catch (_: Exception) { JSONObject() }
        val videoId = info.tags.firstOrNull { it.startsWith("flow_video_id:") }?.substringAfter("flow_video_id:")
            ?: json.optString(FlowDownloadWorker.KEY_VIDEO_ID)
        return workDataOf(
            FlowDownloadWorker.KEY_VIDEO_ID to videoId,
            FlowDownloadWorker.KEY_TITLE to json.optString(FlowDownloadWorker.KEY_TITLE, "Flow video"),
            FlowDownloadWorker.KEY_CHANNEL_ID to json.optString(FlowDownloadWorker.KEY_CHANNEL_ID).ifBlank { null },
            FlowDownloadWorker.KEY_CHANNEL_TITLE to json.optString(FlowDownloadWorker.KEY_CHANNEL_TITLE).ifBlank { null },
            FlowDownloadWorker.KEY_THUMBNAIL to json.optString(FlowDownloadWorker.KEY_THUMBNAIL).ifBlank { null },
            FlowDownloadWorker.KEY_DURATION to json.optLong(FlowDownloadWorker.KEY_DURATION, 0L)
        )
    }

    private fun contextMoviesDirectory(): File =
        File(appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: File(appContext.filesDir, "Movies"), "")
}
