package com.perqa.byebox.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

object AppLogger {
    private const val TAG = "AppLogger"
    private const val FLUSH_INTERVAL_SECONDS = 1L
    private const val FLUSH_THRESHOLD = 50
    private const val MAX_VISIBLE_LINES = 500

    private val logBuffer = ArrayDeque<String>()
    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val logExecutor = Executors.newSingleThreadScheduledExecutor()

    private var appContext: Context? = null
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    @Volatile private var initialized = false

    private val pendingWrites = ConcurrentLinkedQueue<String>()
    private val pendingWriteCount = AtomicInteger(0)
    private val fileLock = Any()

    private val flushQueued = AtomicBoolean()
    private val publishQueued = AtomicBoolean()

    fun init(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        initialized = true

        runCatching {
            appContext?.let { ctx ->
                val internalFile = File(ctx.filesDir, "box_log.txt")
                if (!internalFile.exists()) internalFile.createNewFile()
            }
        }
        info("SYSTEM", "ByeBox инициализирован. Готов к подключению.")
    }

    fun info(tag: String, message: String) {
        log("[INFO] [$tag] $message")
        Log.i(tag, message)
    }

    fun warn(tag: String, message: String) {
        log("[WARNING] [$tag] $message")
        Log.w(tag, message)
    }

    fun error(tag: String, message: String, tr: Throwable? = null) {
        val fullMsg = if (tr != null) "$message: ${tr.localizedMessage}" else message
        log("[ERROR] [$tag] $fullMsg")
        if (tr != null) Log.e(tag, message, tr) else Log.e(tag, message)
    }

    fun core(message: String) {
        log("[CORE] $message")
        Log.i("xray-core", message)
    }

    fun xray(message: String) {
        Log.d("xray", message)
        log("[xray] $message")
    }

    fun clearLogs() {
        synchronized(logBuffer) { logBuffer.clear() }
        flushPendingWrites()
        runCatching {
            appContext?.let { ctx ->
                val internalFile = File(ctx.filesDir, "box_log.txt")
                if (internalFile.exists()) internalFile.delete()
                internalFile.createNewFile()
            }
        }
        log("[SYSTEM] Логи очищены.")
    }

    /**
     * Маскирует секреты в URL подписки для безопасного логирования.
     *
     * Скрывает user-info (логин/пароль), все query-параметры (в них обычно
     * передаётся токен подписки) и fragment. Если URL не удалось разобрать,
     * возвращается "***", чтобы не допустить утечки исходной строки.
     */
    fun maskUrl(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return try {
            val uri = java.net.URI(url)
            val scheme = uri.scheme ?: return "***"
            val host = uri.host ?: return "***"
            val userInfo = if (uri.userInfo.isNullOrEmpty()) "" else "***@"
            val port = if (uri.port > 0) ":${uri.port}" else ""
            val path = uri.path.orEmpty().takeUnless { it == "/" }.orEmpty()
            val query = if (uri.query.isNullOrEmpty()) "" else "?***"
            val fragment = if (uri.fragment.isNullOrEmpty()) "" else "#***"
            buildString {
                append(scheme).append("://").append(userInfo).append(host).append(port)
                append(path)
                append(query)
                append(fragment)
            }
        } catch (e: Exception) {
            "***"
        }
    }

    private fun log(formattedMessage: String) {
        val timestamp = try { synchronized(timeFormat) { timeFormat.format(Date()) } } catch (e: Exception) { "??:??:??.???" }
        val logLine = "[$timestamp] $formattedMessage"

        synchronized(logBuffer) {
            logBuffer.addLast(logLine)
            if (logBuffer.size > MAX_VISIBLE_LINES) logBuffer.removeFirst()
        }
        if (publishQueued.compareAndSet(false, true)) {
            mainHandler.postDelayed({
                publishQueued.set(false)
                _logs.value = synchronized(logBuffer) { logBuffer.toList() }
            }, 150L)
        }

        pendingWrites.add(logLine + "\n")
        if (flushQueued.compareAndSet(false, true)) {
            logExecutor.schedule({
                flushQueued.set(false)
                flushPendingWrites()
            }, FLUSH_INTERVAL_SECONDS, TimeUnit.SECONDS)
        }
        if (pendingWriteCount.incrementAndGet() == FLUSH_THRESHOLD) {
            logExecutor.execute { flushPendingWrites() }
        }
    }

    private fun flushPendingWrites() {
        val lines = mutableListOf<String>()
        while (true) {
            val line = pendingWrites.poll() ?: break
            lines.add(line)
        }
        if (lines.isEmpty()) return
        pendingWriteCount.addAndGet(-lines.size)

        synchronized(fileLock) {
            runCatching {
                appContext?.let { ctx ->
                    val content = lines.joinToString("")
                    // Логи пишутся только во внутреннее хранилище: они могут
                    // содержать ссылки подписок/токены. Экспорт выполняется
                    // отдельным явным действием пользователя.
                    val internalFile = File(ctx.filesDir, "box_log.txt")
                    FileWriter(internalFile, true).use { it.write(content) }
                }
            }
        }
    }
}
