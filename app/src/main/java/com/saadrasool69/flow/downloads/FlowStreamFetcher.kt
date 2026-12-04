package com.saadrasool69.flow.downloads

import com.liskovsoft.sharedutils.okhttp.OkHttpManager
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Resumable range downloader adapted from NewTube's StreamFetcher.
 * It writes bounded 10 MiB chunks, trusts the on-disk length on retry, and
 * never logs signed stream URLs or request headers.
 */
class FlowStreamFetcher {
    class UrlRefusedException(val statusCode: Int) : IOException("Stream URL refused: HTTP $statusCode")
    class CancelledException : IOException("Download cancelled")

    private val client: OkHttpClient by lazy {
        val shared = OkHttpManager.instance().getClient()
        OkHttpClient.Builder()
            .connectionPool(shared.connectionPool())
            .proxy(shared.proxy())
            .proxySelector(shared.proxySelector())
            .proxyAuthenticator(shared.proxyAuthenticator())
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(4, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.MILLISECONDS)
            .build()
    }

    @Throws(IOException::class)
    fun fetch(
        url: String,
        target: File,
        expectedLength: Long,
        userAgent: String,
        progress: (downloaded: Long, total: Long) -> Boolean
    ): Long {
        target.parentFile?.mkdirs()
        var total = expectedLength
        var position = if (target.exists()) target.length() else 0L
        var attempts = 0
        if (total > 0 && position >= total) return position

        while (true) {
            if (!progress(position, total)) throw CancelledException()
            val end = if (total > 0) minOf(position + CHUNK_BYTES, total) - 1 else position + CHUNK_BYTES - 1
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Range", "bytes=$position-$end")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val code = response.code
                    if (code == 403 || code == 404 || code == 410) throw UrlRefusedException(code)
                    if (code == 416) return position
                    if (code != 200 && code != 206) throw IOException("Download HTTP $code")
                    if (code == 200 && position > 0) {
                        if (target.exists() && !target.delete()) throw IOException("Cannot restart partial file")
                        position = 0
                    }

                    val announcedTotal = parseContentRangeTotal(response.header("Content-Range"))
                    if (announcedTotal > 0) total = announcedTotal
                    val body = response.body ?: throw IOException("Empty download response")
                    if (code == 200 && body.contentLength() > 0) total = body.contentLength()

                    var chunkBytes = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(target, position > 0).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var lastReport = System.currentTimeMillis()
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                                position += count
                                chunkBytes += count
                                val now = System.currentTimeMillis()
                                if (now - lastReport >= 250) {
                                    lastReport = now
                                    if (!progress(position, total)) throw CancelledException()
                                }
                            }
                            output.fd.sync()
                        }
                    }

                    attempts = 0
                    progress(position, total)
                    if (total > 0 && position >= total) return position
                    if (total <= 0 && chunkBytes < CHUNK_BYTES) return position
                    if (code == 200) return position
                }
            } catch (error: UrlRefusedException) {
                throw error
            } catch (error: CancelledException) {
                throw error
            } catch (error: IOException) {
                attempts++
                if (attempts >= MAX_ATTEMPTS) throw error
                position = if (target.exists()) target.length() else 0L
                val backoff = minOf(15_000L, 1_000L shl minOf(attempts, 4))
                try {
                    Thread.sleep(backoff)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw CancelledException()
                }
            }
        }
    }

    private fun parseContentRangeTotal(header: String?): Long {
        if (header == null) return -1L
        val slash = header.lastIndexOf('/')
        if (slash < 0) return -1L
        return header.substring(slash + 1).trim().toLongOrNull() ?: -1L
    }

    companion object {
        private const val CHUNK_BYTES = 10L * 1024 * 1024
        private const val MAX_ATTEMPTS = 8
    }
}
