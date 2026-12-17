package com.yiqiu.shirohaquiz.update

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.system.Os
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

internal class VerifiedUpdateFileProvider : FileProvider()

internal data class VerifiedUpdate(
    val file: File,
    val installedCode: Long,
    val incomingCode: Long,
    val incomingName: String?,
    val digest: String,
    val matchesProvidedDigest: Boolean
)

internal class LocalApkUpdate(context: Context) {
    private val app = context.applicationContext
    private val packages = app.packageManager
    private val readyDirectory = File(app.cacheDir, "verified_quiz_updates")
    private val stagingDirectory = File(app.cacheDir, "pending_quiz_updates")

    @Suppress("DEPRECATION")
    private val certificateFlags = if (Build.VERSION.SDK_INT >= 28) {
        PackageManager.GET_SIGNING_CERTIFICATES
    } else {
        PackageManager.GET_SIGNATURES
    }

    suspend fun verify(uri: Uri, digestText: String): VerifiedUpdate = withContext(Dispatchers.IO) {
        if (uri.scheme != "content") throw UpdateRejected(UpdateRejection.NotApk)
        val expected = ApkUpdatePolicy.expectedDigest(digestText)
        prepareDirectory(stagingDirectory, ".apk")
        prepareDirectory(readyDirectory, ".apk")
        val staging = File.createTempFile("update-", ".apk", stagingDirectory)
        try {
            val digest = app.contentResolver.openInputStream(uri)?.use { input ->
                staging.outputStream().use { output ->
                    val checked = ApkUpdatePolicy.copyAndDigest(input, output, checkpoint = { ensureActive() })
                    output.fd.sync()
                    checked
                }
            } ?: throw UpdateRejected(UpdateRejection.NotApk)
            ApkUpdatePolicy.verifyDigest(expected, digest)
            val (installed, metadata) = verifyIdentity(staging)
            ensureActive()
            val ready = File(readyDirectory, "update-${UUID.randomUUID()}.apk")
            // Only a completed, private, verified copy enters the provider's shareable subtree.
            Os.rename(staging.path, ready.path)
            VerifiedUpdate(ready, installed.versionCodeValue(), metadata.versionCodeValue(),
                metadata.versionName?.take(80), digest, expected != null)
        } finally {
            staging.delete()
        }
    }

    fun canInstallFromApp(): Boolean = packages.canRequestPackageInstalls()

    fun installPermissionIntent() =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", app.packageName, null))

    @Suppress("DEPRECATION")
    suspend fun systemInstallerIntent(update: VerifiedUpdate): Intent = withContext(Dispatchers.IO) {
        if (!update.file.isFile || update.file.parentFile != readyDirectory) {
            throw UpdateRejected(UpdateRejection.MissingVerifiedCopy)
        }
        val actual = update.file.inputStream().use { input ->
            ApkUpdatePolicy.copyAndDigest(input, checkpoint = { ensureActive() })
        }
        if (actual != update.digest) throw UpdateRejected(UpdateRejection.MissingVerifiedCopy)
        verifyIdentity(update.file)
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.verified_updates", update.file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri("Learning OS Quiz APK", uri)
        }
        val activity = packages.queryIntentActivities(
            intent, PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_SYSTEM_ONLY
        ).firstOrNull { it.activityInfo.exported }?.activityInfo ?: throw IOException("system installer unavailable")
        intent.component = ComponentName(activity.packageName, activity.name)
        intent
    }

    @Suppress("DEPRECATION")
    private fun verifyIdentity(file: File): Pair<PackageInfo, PackageInfo> {
        val metadata = packages.getPackageArchiveInfo(file.path, certificateFlags)
            ?: throw UpdateRejected(UpdateRejection.NotApk)
        val installed = packages.getPackageInfo(app.packageName, certificateFlags)
        ApkUpdatePolicy.evaluate(installed.identity(), metadata.identity(), Build.VERSION.SDK_INT)?.let {
            throw UpdateRejected(it)
        }
        return installed to metadata
    }

    private fun prepareDirectory(directory: File, suffix: String) {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("update cache unavailable")
        val expired = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        directory.listFiles()?.filter {
            it.name.startsWith("update-") && it.name.endsWith(suffix) && it.lastModified() < expired
        }?.forEach { it.delete() }
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.identity(): ApkIdentity {
        val certs = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
        return ApkIdentity(
            packageName, versionCodeValue(),
            certs.orEmpty().mapTo(mutableSetOf()) { ApkUpdatePolicy.sha256(it.toByteArray()) },
            applicationInfo?.minSdkVersion ?: 0
        )
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.versionCodeValue(): Long =
        if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()

    companion object {
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
