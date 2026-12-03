package com.ffvpn.client.core

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches the APK of a newer release into the cache and hands it to the system
 * installer, so the home screen's update notice never sends anyone to a browser.
 * The download runs in its own scope: leaving the screen does not kill it.
 */
object UpdateDownloader {
    sealed interface Status {
        data object Idle : Status

        data class Downloading(val received: Long, val total: Long) : Status {
            /** 0..1 while the server sent a length; null when it did not. */
            val fraction: Float?
                get() = if (total > 0) (received.toFloat() / total).coerceIn(0f, 1f) else null
        }

        data object Failed : Status
    }

    var status: Status by mutableStateOf<Status>(Status.Idle)
        private set

    private const val CHUNK = 64 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Starts a download unless one is already running. */
    fun start(context: Context, release: GithubUpdates.Release) {
        if (status is Status.Downloading) return
        if (release.url.isBlank()) {
            status = Status.Failed
            return
        }
        val app = context.applicationContext
        status = Status.Downloading(0L, release.size)
        scope.launch {
            val file = try {
                fetch(app, release)
            } catch (failure: Exception) {
                AppState.log(
                    "update download failed: ${failure.message ?: failure.javaClass.simpleName}"
                )
                withContext(Dispatchers.Main) { status = Status.Failed }
                return@launch
            }
            withContext(Dispatchers.Main) {
                status = Status.Idle
                if (!install(app, file)) status = Status.Failed
            }
        }
    }

    private suspend fun fetch(context: Context, release: GithubUpdates.Release): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, release.file.ifBlank { "update.apk" })
        // A finished download from an earlier tap is reused, so a cancelled
        // install prompt does not fetch the whole APK again.
        if (file.length() > 0 && (release.size <= 0 || file.length() == release.size)) {
            return file
        }
        // No older APK stays behind in the cache.
        dir.listFiles()?.forEach { if (it != file) it.delete() }
        val part = File(dir, "${file.name}.part")
        val connection = URL(release.url).openConnection(GithubUpdates.proxy()) as HttpURLConnection
        try {
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "NiloofarVPN")
            connection.setRequestProperty("Accept", "application/octet-stream")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("GitHub HTTP ${connection.responseCode}")
            }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.size
            var received = 0L
            var shown = 0L
            part.outputStream().use { out ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(CHUNK)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        received += read
                        val now = SystemClock.elapsedRealtime()
                        if (now - shown >= 100L) {
                            shown = now
                            publish(Status.Downloading(received, total))
                        }
                    }
                }
            }
            publish(Status.Downloading(received, total))
        } finally {
            connection.disconnect()
        }
        if (!file.delete() && file.exists()) throw IOException("Could not replace ${file.name}")
        if (!part.renameTo(file)) throw IOException("Could not keep ${file.name}")
        return file
    }

    private suspend fun publish(next: Status) {
        withContext(Dispatchers.Main) { status = next }
    }

    /** Opens the system installer for [file]; false when that cannot be done. */
    private fun install(context: Context, file: File): Boolean = try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (failure: Exception) {
        AppState.log(
            "update install failed: ${failure.message ?: failure.javaClass.simpleName}"
        )
        false
    }
}
