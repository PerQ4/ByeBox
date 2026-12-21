package com.perqa.byebox.core

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Progress of the in-app APK download. */
sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : UpdateDownloadState {
        val percent: Int
            get() = if (totalBytes > 0) ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
            else 0
    }

    data object Verifying : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

object UpdateDownloader {

    /**
     * Streams the APK to app-private external storage, reporting progress, then
     * verifies size and the mandatory SHA-256 digest.
     *
     * @throws IllegalStateException on HTTP, size or checksum failure, or when
     *   the release metadata does not provide a SHA-256 digest.
     */
    suspend fun download(
        context: Context,
        info: UpdateInfo,
        onVerifying: suspend () -> Unit,
        onProgress: suspend (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val expectedSha = info.apkSha256.trim()
        check(expectedSha.matches(Regex("[a-fA-F0-9]{64}"))) {
            "В метаданных релиза отсутствует корректный SHA-256"
        }
        val conn = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("User-Agent", "ByeBox-Android")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")

            val total = info.apkSizeBytes.takeIf { it > 0 } ?: conn.contentLengthLong
            val dir = File(checkNotNull(context.getExternalFilesDir(null)), "updates")
            check(dir.mkdirs() || dir.isDirectory) { "cannot create updates directory" }
            // Keep recent files until the system installer has had time to open them.
            val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            dir.listFiles()?.filter {
                it.name.startsWith("byebox-") && it.extension in setOf("apk", "part") &&
                    it.lastModified() < cutoff
            }?.forEach { it.delete() }
            conn.inputStream.use { input ->
                saveVerifiedApk(input, dir, total, expectedSha, onVerifying, onProgress)
            }
        } finally {
            conn.disconnect()
        }
    }

    /** Launches the system package installer for a downloaded APK. */
    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
