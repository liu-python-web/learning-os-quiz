package com.yiqiu.shirohaquiz.diagnostics

import android.app.Application
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.AtomicFile
import androidx.core.content.FileProvider
import com.yiqiu.shirohaquiz.BuildConfig
import java.io.File
import java.time.Instant
import java.util.Locale
import java.util.concurrent.CancellationException

internal class QuizApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DiagnosticReport.initialize(this)
    }
}

internal class DiagnosticFileProvider : FileProvider()

internal enum class DiagnosticEvent {
    IMPORT_SIZE_LIMIT,
    IMPORT_SOURCE_UNREADABLE,
    IMPORT_SOURCE_REJECTED,
    IMPORT_NO_QUESTIONS,
    IMPORT_PARSE_FAILED,
    BACKUP_IMPORT_FAILED,
    BACKUP_ZIP_INVALID,
    BACKUP_MANIFEST_MISSING,
    BACKUP_JSON_INVALID,
    BACKUP_NO_BANKS,
    IMAGE_LOAD_FAILED,
    LOCAL_DATA_READ_FAILED,
    LOCAL_DATA_WRITE_FAILED,
    LOCAL_DATA_RECOVERY_FAILED,
    AI_HTTP_ERROR,
    AI_EMPTY_RESPONSE,
    AI_TIMEOUT,
    AI_HOST_ERROR,
    AI_NETWORK_ERROR,
    AI_RESPONSE_INVALID,
    AI_REQUEST_FAILED
}

internal enum class DiagnosticFileType {
    TXT, MD, JSON, ZIP, DOC, DOCX, XLS, XLSX, CSV, TSV, PDF, PNG, JPEG, WEBP, GIF, TEXT_INPUT, OTHER;

    companion object {
        fun fromName(name: String): DiagnosticFileType {
            if (name.isBlank()) return TEXT_INPUT
            val extension = name.substringAfterLast('.', "").uppercase(Locale.ROOT)
            return when (extension) {
                "JPG" -> JPEG
                "MARKDOWN" -> MD
                else -> entries.firstOrNull {
                    it != TEXT_INPUT && it != OTHER && it.name == extension
                } ?: OTHER
            }
        }
    }
}

/** Only diagnostic metadata enters the report. Throwable messages and raw logcat are never read. */
internal object DiagnosticReport {
    private const val MAX_EVENTS = 40
    private const val MAX_FRAMES = 12
    private const val SOURCE_PACKAGE = "com.yiqiu.shirohaquiz."
    private const val SHARE_DIRECTORY = "diagnostic-share"
    private const val SHARE_LIFETIME_MILLIS = 24 * 60 * 60 * 1000L
    private const val REPORT_FILE = "learning-os-quiz-diagnostics.txt"
    private val stackIdentifier = Regex("[A-Za-z0-9_.\$<>-]+")
    private val eventSeparator = "\n\n"
    private var storage: AtomicFile? = null

    @Synchronized
    fun initialize(context: Context) {
        storage = AtomicFile(File(context.noBackupFilesDir, REPORT_FILE))
    }

    @Synchronized
    fun record(
        event: DiagnosticEvent,
        fileType: DiagnosticFileType? = null,
        failure: Throwable? = null,
        httpStatus: Int? = null
    ) {
        if (failure is CancellationException) return
        val file = storage ?: return
        // A diagnostic recording failure must not mask the original application error.
        runCatching {
            val recent = readEvents(file).takeLast(MAX_EVENTS - 1)
            val entries = recent + formatEvent(event, fileType, failure, httpStatus)
            val bytes = entries.joinToString(eventSeparator).toByteArray(Charsets.UTF_8)
            val output = file.startWrite()
            try {
                output.write(bytes)
                file.finishWrite(output)
            } catch (error: Exception) {
                file.failWrite(output)
                throw error
            }
        }
    }

    @Synchronized
    fun render(): String = buildString {
        appendLine("Learning OS Quiz · 诊断报告")
        appendLine("版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("导出时间 ${Instant.now()}")
        appendLine()
        val events = storage?.let(::readEvents).orEmpty()
        append(events.joinToString(eventSeparator).ifEmpty { "暂无已记录的错误。" })
    }

    @Synchronized
    fun createShareIntent(context: Context): Intent {
        val report = render()
        val directory = File(context.cacheDir, SHARE_DIRECTORY)
        check(directory.isDirectory || directory.mkdirs()) { "无法创建诊断报告缓存目录" }
        val cutoff = System.currentTimeMillis() - SHARE_LIFETIME_MILLIS
        directory.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
        val file = File.createTempFile("learning-os-quiz-diagnostics-", ".txt", directory)
        try {
            file.writeText(report)
        } catch (error: Exception) {
            file.delete()
            throw error
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.diagnostics", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Learning OS Quiz 诊断报告", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    internal fun formatEvent(
        event: DiagnosticEvent,
        fileType: DiagnosticFileType? = null,
        failure: Throwable? = null,
        httpStatus: Int? = null
    ): String = buildString {
        append("${Instant.now()} ${event.name}")
        fileType?.let { append(" type=${it.name}") }
        httpStatus?.takeIf { it in 100..599 }?.let { append(" HTTP ${it}") }
        generateSequence(failure) { it.cause }.take(3).forEach { cause ->
            cause.javaClass.name.takeIf(stackIdentifier::matches)?.let { append("\n  ${it}") }
            cause.stackTrace.asSequence()
                .filter { frame ->
                    frame.className.startsWith(SOURCE_PACKAGE) &&
                        stackIdentifier.matches(frame.className) && stackIdentifier.matches(frame.methodName)
                }
                .take(MAX_FRAMES)
                .forEach { frame ->
                    append("\n    ${frame.className}.${frame.methodName}:${frame.lineNumber}")
                }
        }
    }

    private fun readEvents(file: AtomicFile): List<String> =
        try {
            file.readFully().toString(Charsets.UTF_8)
                .split(eventSeparator)
                .filter(String::isNotBlank)
        } catch (_: java.io.FileNotFoundException) {
            if (file.baseFile.exists()) throw java.io.IOException("无法读取诊断记录")
            emptyList()
        }
}
