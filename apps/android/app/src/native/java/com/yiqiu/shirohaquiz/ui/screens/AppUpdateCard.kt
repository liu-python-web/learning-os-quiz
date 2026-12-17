package com.yiqiu.shirohaquiz.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.BuildConfig
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing
import com.yiqiu.shirohaquiz.update.LocalApkUpdate
import com.yiqiu.shirohaquiz.update.UpdateRejected
import com.yiqiu.shirohaquiz.update.VerifiedUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun AppUpdateCard() {
    val context = LocalContext.current
    val updater = remember(context) { LocalApkUpdate(context) }
    val scope = rememberCoroutineScope()
    var show by remember { mutableStateOf(false) }
    var digest by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var verified by remember { mutableStateOf<VerifiedUpdate?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null && !busy) {
            val expected = digest
            busy = true
            status = null
            verified = null
            scope.launch {
                try {
                    verified = updater.verify(picked, expected)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (rejected: UpdateRejected) {
                    status = rejected.reason.label
                } catch (_: Exception) {
                    status = "无法读取或验证更新文件。请重新选择已下载的 APK。"
                } finally {
                    busy = false
                }
            }
        }
    }
    GlassCard {
        Text("应用更新", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "从本机验证并安装同签名的新版本。不自动下载或安装。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        ActionPillButton(
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            text = "检查更新",
            primary = false,
            modifier = Modifier.height(42.dp),
            onClick = { show = true }
        )
    }
    if (!show) return
    fun close() {
        show = false
        verified = null
        status = null
        digest = ""
    }
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text("检查更新") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)
            ) {
                Text("当前版本：${BuildConfig.VERSION_NAME}")
                val candidate = verified
                if (candidate == null) {
                    Text("尚未配置在线更新源。请选择你从可信渠道下载的单文件 APK。")
                    OutlinedTextField(
                        value = digest,
                        onValueChange = { if (it.length <= 80) digest = it },
                        singleLine = true,
                        enabled = !busy,
                        label = { Text("官方 SHA-256（可选）") },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text("有发布方提供的校验值时，粘贴后再选文件。签名无论是否填写都必须一致。") }
                    )
                } else {
                    Text("待安装：${candidate.incomingName?.filterNot(Char::isISOControl)?.ifBlank { null } ?: "新版本"}")
                    Text("版本代码：${candidate.installedCode} → ${candidate.incomingCode}")
                    Text(
                        "包名和签名一致。" +
                            if (candidate.matchesProvidedDigest) "SHA-256 与录入值一致。" else "未提供发布方 SHA-256，以下为本机计算值。"
                    )
                    Text(candidate.digest, style = MaterialTheme.typography.bodySmall)
                    Text("下一步将打开 Android 安装确认。未确认前不会更新。")
                }
                status?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    val candidate = verified
                    if (candidate == null) {
                        try {
                            picker.launch(arrayOf(LocalApkUpdate.APK_MIME_TYPE, "application/octet-stream", "application/zip"))
                        } catch (_: Exception) {
                            status = "系统文件选择器不可用。"
                        }
                    } else if (!updater.canInstallFromApp()) {
                        try {
                            context.startActivity(updater.installPermissionIntent())
                            status = "请在系统设置中允许本应用请求安装，再返回重新点「前往安装」。"
                        } catch (_: Exception) {
                            status = "系统禁止从本应用安装，请保留旧版。"
                        }
                    } else {
                        busy = true
                        status = null
                        scope.launch {
                            try {
                                context.startActivity(updater.systemInstallerIntent(candidate))
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (rejected: UpdateRejected) {
                                verified = null
                                status = rejected.reason.label
                            } catch (_: Exception) {
                                status = "无法打开系统安装器。没有更改本应用或学习数据。"
                            } finally {
                                busy = false
                            }
                        }
                    }
                }
            ) { Text(if (busy) "验证中…" else if (verified != null) "前往安装" else "选择 APK") }
        },
        dismissButton = {
            TextButton(onClick = { close() }, enabled = !busy) { Text("关闭") }
        }
    )
}
