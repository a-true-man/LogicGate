package iam699030.gmail.logicgate.util

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LogicLogger {

    private const val LOG_FILE = "logicgate_engine.log"
    private const val MAX_FILE_BYTES = 512 * 1024
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun d(context: Context, tag: String, message: String) {
        writeLine(context.applicationContext, "D", tag, message)
    }

    fun i(context: Context, tag: String, message: String) {
        writeLine(context.applicationContext, "I", tag, message)
    }

    fun w(context: Context, tag: String, message: String) {
        writeLine(context.applicationContext, "W", tag, message)
    }

    fun e(context: Context, tag: String, message: String, throwable: Throwable? = null) {
        val extra = throwable?.let { " ${it.javaClass.simpleName}: ${it.message}" } ?: ""
        writeLine(context.applicationContext, "E", tag, message + extra)
    }

    private fun writeLine(context: Context, level: String, tag: String, message: String) {
        val line = "${timeFormat.format(Date())} $level/$tag $message\n"
        scope.launch {
            mutex.withLock {
                withContext(Dispatchers.IO) {
                    val file = File(context.filesDir, LOG_FILE)
                    if (file.exists() && file.length() > MAX_FILE_BYTES) {
                        file.delete()
                    }
                    file.appendText(line)
                }
            }
        }
    }

    suspend fun readAllText(context: Context): String = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, LOG_FILE)
        if (!file.exists()) return@withContext ""
        file.readText()
    }

    fun logFile(context: Context): File = File(context.filesDir, LOG_FILE)
}
