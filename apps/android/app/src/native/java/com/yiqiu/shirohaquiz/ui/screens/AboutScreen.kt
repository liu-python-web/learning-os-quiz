package com.yiqiu.shirohaquiz.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.BuildConfig
import com.yiqiu.shirohaquiz.diagnostics.DiagnosticReport
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.components.ShirohaHeader
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ShirohaSpacing.Xl, vertical = ShirohaSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
    ) {
        ShirohaHeader(
            kicker = "About",
            title = "关于 Learning OS Quiz",
            subtitle = "版本 ${BuildConfig.VERSION_NAME}"
        )
        AppUpdateCard()

        GlassCard {
            Text(
                text = "项目地址",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Learning OS Quiz 源码",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                text = "打开 GitHub 项目页",
                primary = true,
                modifier = Modifier.height(42.dp),
                onClick = { uriHandler.openUri("https://github.com/liu-python-web/learning-os-quiz") }
            )
        }

        GlassCard {
            Text(
                text = "项目说明",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "基于 reiqr 和贡献者开发的 Shiroha Quiz，按 GNU GPL v3 开源。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            ActionPillButton(
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                text = "查看上游项目",
                primary = false,
                modifier = Modifier.height(42.dp),
                onClick = { uriHandler.openUri("https://github.com/reiqr/shiroha-quiz") }
            )
        }

        GlassCard {
            Text(
                text = "错误反馈",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "诊断报告包含版本、错误类别和应用调用栈。题库正文、文件名、接口地址和凭据不会写入报告。请用系统分享或保存报告，再将文件附给 Codex。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            ActionPillButton(
                icon = Icons.Rounded.Share,
                text = if (exporting) "正在准备报告" else "分享诊断报告",
                primary = true,
                modifier = Modifier.height(42.dp),
                onClick = {
                    if (!exporting) {
                        exporting = true
                        exportStatus = null
                        scope.launch {
                            try {
                                val share = withContext(Dispatchers.IO) {
                                    DiagnosticReport.createShareIntent(context)
                                }
                                context.startActivity(Intent.createChooser(share, "分享诊断报告"))
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                exportStatus = "暂时无法分享诊断报告，请重试。"
                            } finally {
                                exporting = false
                            }
                        }
                    }
                }
            )
            exportStatus?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }

        ActionPillButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            text = "返回设置",
            primary = false,
            modifier = Modifier.height(42.dp),
            onClick = onBack
        )
    }
}
