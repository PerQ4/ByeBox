package com.perqa.byebox.core

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

internal suspend fun saveVerifiedApk(
    input: InputStream,
    directory: File,
    total: Long,
    expectedSha: String,
    onVerifying: suspend () -> Unit = {},
    onProgress: suspend (Long, Long) -> Unit,
): File {
    val context = currentCoroutineContext()
    val digest = MessageDigest.getInstance("SHA-256")
    val partial = File.createTempFile("byebox-", ".part", directory)
    try {
        var read = 0L
        partial.outputStream().use { output ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                context.ensureActive()
                val n = input.read(buffer)
                context.ensureActive()
                if (n < 0) break
                read += n
                check(total <= 0 || read <= total) { "download exceeds expected size ($read/$total)" }
                output.write(buffer, 0, n)
                digest.update(buffer, 0, n)
                onProgress(read, total)
            }
        }
        check(total <= 0 || read == total) { "incomplete download ($read/$total)" }
        onVerifying()
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        check(actual.equals(expectedSha, ignoreCase = true)) { "checksum mismatch" }
        context.ensureActive()
        val apk = File(directory, partial.nameWithoutExtension + ".apk")
        check(partial.renameTo(apk)) { "cannot save verified APK" }
        return apk
    } finally {
        partial.delete()
    }
}
