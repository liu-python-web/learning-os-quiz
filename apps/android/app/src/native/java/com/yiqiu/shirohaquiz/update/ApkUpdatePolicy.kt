package com.yiqiu.shirohaquiz.update

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

internal data class ApkIdentity(
    val packageName: String,
    val versionCode: Long,
    val certificateDigests: Set<String>,
    val minSdkVersion: Int = 0
)

internal enum class UpdateRejection(val label: String) {
    BadExpectedDigest("请核对 SHA-256：应为 64 个十六进制字符。"),
    DigestMismatch("文件的 SHA-256 与所填写的校验值不符。未安装。"),
    NotApk("无法读取或验证这个 APK。请选择完整的单文件安装包。"),
    DifferentPackage("这个安装包不是当前应用的同包名版本。未安装。"),
    NotNewer("这个安装包的版本代码没有高于当前版本。未安装。"),
    DifferentSignature("安装包签名与当前应用不一致。请勿卸载旧版；请找同签名的更新包。"),
    UnsupportedAndroid("当前 Android 版本不满足新安装包要求。"),
    TooLarge("更新文件超过 150 MiB，未继续读取。"),
    MissingVerifiedCopy("已核验的文件不再可用或有变化，请重新选择。")
}

internal class UpdateRejected(val reason: UpdateRejection) : Exception()

internal object ApkUpdatePolicy {
    const val maxApkSize = 150L * 1024 * 1024
    private val digestPattern = Regex("[0-9a-fA-F]{64}")
    private val hex = "0123456789abcdef"

    fun expectedDigest(text: String): String? {
        val value = text.trim()
        if (value.isEmpty()) return null
        if (!value.matches(digestPattern)) throw UpdateRejected(UpdateRejection.BadExpectedDigest)
        return value.lowercase(java.util.Locale.ROOT)
    }

    fun evaluate(installed: ApkIdentity, incoming: ApkIdentity, deviceSdk: Int): UpdateRejection? =
        when {
            incoming.packageName != installed.packageName -> UpdateRejection.DifferentPackage
            incoming.versionCode <= installed.versionCode -> UpdateRejection.NotNewer
            installed.certificateDigests.isEmpty() ||
                incoming.certificateDigests != installed.certificateDigests -> UpdateRejection.DifferentSignature
            incoming.minSdkVersion > deviceSdk -> UpdateRejection.UnsupportedAndroid
            else -> null
        }

    fun verifyDigest(expected: String?, actual: String) {
        if (expected != null && !MessageDigest.isEqual(expected.toByteArray(), actual.toByteArray())) {
            throw UpdateRejected(UpdateRejection.DigestMismatch)
        }
    }

    fun sha256(bytes: ByteArray): String =
        toHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun copyAndDigest(
        input: InputStream,
        output: OutputStream? = null,
        limit: Long = maxApkSize,
        checkpoint: () -> Unit = {}
    ): String {
        val hash = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            checkpoint()
            val amount = input.read(buffer)
            if (amount == -1) break
            if (amount == 0) throw UpdateRejected(UpdateRejection.NotApk)
            total += amount.toLong()
            if (total > limit) throw UpdateRejected(UpdateRejection.TooLarge)
            hash.update(buffer, 0, amount)
            output?.write(buffer, 0, amount)
        }
        if (total == 0L) throw UpdateRejected(UpdateRejection.NotApk)
        return toHex(hash.digest())
    }

    private fun toHex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (byte in bytes) {
            val value = byte.toInt() and 255
            append(hex[value ushr 4])
            append(hex[value and 15])
        }
    }
}
