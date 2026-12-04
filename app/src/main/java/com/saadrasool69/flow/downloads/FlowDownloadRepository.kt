package com.saadrasool69.flow.downloads

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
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

            setForeground(createForegroundInfo(title, 0))
            setProgress(workDataOf(KEY_TITLE to title))
            val fetcher = FlowStreamFetcher()
            val bytes = withContext(Dispatchers.IO) {
                fetcher.fetch(
                    url = source.uri,
                    target = file,
                    expectedLength = source.contentLength,
                    userAgent = source.userAgent
                ) { downloaded, total ->
                    setProgressAsync(workDataOf(KEY_TITLE to title, KEY_BYTES to downloaded, KEY_TOTAL to total))
                    !isStopped
                }
            }
            if (isStopped) return Result.failure()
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
            .build()
        workManager.enqueueUniqueWork("flow-download-" + video.id, ExistingWorkPolicy.KEEP, request)
        return request.id
    }

    suspend fun getDownloads(): List<WorkInfo> =
        withContext(Dispatchers.IO) { workManager.getWorkInfosByTag(FlowDownloadWorker.TAG).get() }

    fun cancel(id: UUID) {
        workManager.cancelWorkById(id)
    }

    suspend fun delete(info: WorkInfo): Boolean = withContext(Dispatchers.IO) {
        workManager.cancelWorkById(info.id).result.get()
        val path = info.outputData.getString(FlowDownloadWorker.KEY_OUTPUT_PATH)
        val root = File(
            contextMoviesDirectory(),
            ""
        ).canonicalFile
        val file = path?.let { File(it).canonicalFile }
        val safe = file != null && file.path.startsWith(root.path + File.separator)
        val removed = if (safe && file!!.exists()) file.delete() else safe
        workManager.pruneWork().result.get()
        removed
    }

    fun retry(info: WorkInfo): UUID {
        val input = info.progress.takeIf { it.keyValueMap.isNotEmpty() } ?: info.tags.let { info.inputData }
        val request = OneTimeWorkRequestBuilder<FlowDownloadWorker>()
            .setInputData(info.inputData)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(FlowDownloadWorker.TAG)
            .build()
        workManager.enqueueUniqueWork(
            "flow-download-" + info.inputData.getString(FlowDownloadWorker.KEY_VIDEO_ID),
            ExistingWorkPolicy.REPLACE,
            request
        )
        return request.id
    }

    private fun contextMoviesDirectory(): File =
        File(appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: File(appContext.filesDir, "Movies"), "")
}
