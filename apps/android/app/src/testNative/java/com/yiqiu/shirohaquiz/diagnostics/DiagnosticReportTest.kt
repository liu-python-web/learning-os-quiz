package com.yiqiu.shirohaquiz.diagnostics

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DiagnosticReportTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        DiagnosticReport.initialize(context)
    }

    @Test
    fun shareExposesOnlyTheSanitizedReport() {
        val token = "secret-example-token"
        val question = "私人题干和答案"
        val fileName = "私人题库.docx"
        val failure = IOException("Authorization: Bearer $token", IllegalArgumentException(question))
        failure.stackTrace = arrayOf(
            StackTraceElement("com.yiqiu.shirohaquiz.importer.Parser", "read", fileName, 42),
            StackTraceElement("third.party.Reader", "read", fileName, 10)
        )
        DiagnosticReport.record(
            DiagnosticEvent.IMPORT_PARSE_FAILED,
            DiagnosticFileType.fromName(fileName),
            failure
        )
        DiagnosticReport.record(DiagnosticEvent.AI_HTTP_ERROR, httpStatus = 401)

        val send = DiagnosticReport.createShareIntent(context)
        val uri = requireNotNull(send.clipData).getItemAt(0).uri
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        assertEquals("${context.packageName}.diagnostics", uri.authority)
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, send.flags)
        val report = checkNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use { it.readText() }
        assertTrue(report.contains("Learning OS Quiz"))
        assertTrue(report.contains("Android "))
        assertTrue(report.contains("IMPORT_PARSE_FAILED type=DOCX"))
        assertTrue(report.contains("java.io.IOException"))
        assertTrue(report.contains("Parser.read:42"))
        assertTrue(report.contains("AI_HTTP_ERROR HTTP 401"))
        listOf(token, question, fileName, "third.party.Reader", "Authorization").forEach {
            assertFalse(report.contains(it))
        }
        assertThrows(IllegalArgumentException::class.java) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.diagnostics",
                File(context.filesDir, "private-bank.json")
            )
        }
    }

    @Test
    fun historySurvivesInitializationAndRetainsOnlyLatestFortyEvents() {
        DiagnosticReport.record(DiagnosticEvent.AI_TIMEOUT)
        repeat(40) { DiagnosticReport.record(DiagnosticEvent.AI_HTTP_ERROR, httpStatus = 429) }
        DiagnosticReport.record(DiagnosticEvent.AI_REQUEST_FAILED, failure = CancellationException())

        DiagnosticReport.initialize(context)
        val report = DiagnosticReport.render()
        assertFalse(report.contains("AI_TIMEOUT"))
        assertFalse(report.contains("AI_REQUEST_FAILED"))
        assertEquals(40, report.lineSequence().count { it.contains("AI_HTTP_ERROR") })
    }

    @Test
    fun suppliedFileNamesNeverBecomeReportFields() {
        assertEquals(DiagnosticFileType.OTHER, DiagnosticFileType.fromName("File.ApiToken123"))
        assertEquals(DiagnosticFileType.OTHER, DiagnosticFileType.fromName("Private file name"))
        assertEquals(DiagnosticFileType.TEXT_INPUT, DiagnosticFileType.fromName(""))
        assertEquals(DiagnosticFileType.JPEG, DiagnosticFileType.fromName("private.JpG"))
    }
}
