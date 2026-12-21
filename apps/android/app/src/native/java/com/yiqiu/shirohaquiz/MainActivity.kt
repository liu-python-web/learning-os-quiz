package com.yiqiu.shirohaquiz

import android.content.ComponentCallbacks2
import android.content.Intent
import android.os.Bundle
import android.os.Trace
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModelProvider
import com.yiqiu.shirohaquiz.document.DocumentRecognitionManager
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.app.AppShellState
import com.yiqiu.shirohaquiz.ui.app.ShirohaAppShell
import com.yiqiu.shirohaquiz.ui.components.clearMathRenderCaches
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import com.yiqiu.shirohaquiz.ui.screens.KnowledgePanel
import com.yiqiu.shirohaquiz.ui.screens.rememberInkDisplayEnabled
import com.yiqiu.shirohaquiz.util.LauncherIconSwitcher

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The OS owns the launch splash. Never hold a second timed overlay over a ready screen.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        Trace.beginSection("Flow:restoreLocalData")
        try {
            QuizRepository.init(applicationContext)
        } catch (failure: Exception) {
            android.app.AlertDialog.Builder(this)
                .setTitle("暂时无法载入学习数据")
                .setMessage("为避免覆盖原记录，已停止启动。请勿卸载或清除数据。检查可用空间后重新启动，若仍失败请保留原备份。")
                .setCancelable(false)
                .setPositiveButton("退出") { _, _ -> finishAndRemoveTask() }.show()
            return
        } finally {
            Trace.endSection()
        }
        DocumentRecognitionManager.init(applicationContext)
        com.yiqiu.shirohaquiz.sync.webdav.WebDavAutoBackup.schedule(applicationContext)
        LauncherIconSwitcher.applyShirohaMode(applicationContext, QuizRepository.shirohaModeEnabled)
        applyStatusBarTheme(QuizRepository.darkThemeEnabled)
        val shellState = ViewModelProvider(this)[AppShellState::class.java]
        if (savedInstanceState == null) offerSharedNote(intent, shellState)
        setContent {
            val darkTheme = com.yiqiu.shirohaquiz.ui.screens.effectiveNight()
            val ink = rememberInkDisplayEnabled()
            SideEffect { applyStatusBarTheme(darkTheme && !ink) }
            ShirohaQuizTheme(darkTheme = darkTheme) {
                ShirohaAppShell(shellState.importDraft, shellState.practiceUi)
                shellState.sharedNoteText?.let { shared ->
                    Dialog(
                        onDismissRequest = { shellState.sharedNoteText = null },
                        properties = DialogProperties(
                            dismissOnClickOutside = false,
                            usePlatformDefaultWidth = false
                        )
                    ) {
                        Surface(Modifier.fillMaxSize()) {
                            KnowledgePanel(onClose = { shellState.sharedNoteText = null }, sharedText = shared)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        offerSharedNote(intent, ViewModelProvider(this)[AppShellState::class.java])
    }

    private fun offerSharedNote(intent: Intent, shell: AppShellState) {
        when (val result = readSharedNote(intent)) {
            is SharedNote.Text -> if (shell.sharedNoteText == null) {
                shell.sharedNoteText = result.body
            } else {
                Toast.makeText(this, "请先保存或关闭正在编辑的分享笔记", Toast.LENGTH_SHORT).show()
            }
            SharedNote.Invalid -> Toast.makeText(this, "文字为空、过长或格式不受支持，请复制后分段粘贴", Toast.LENGTH_LONG).show()
            SharedNote.Ignore -> Unit
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        clearMathRenderCaches()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) clearMathRenderCaches()
    }

    private fun applyStatusBarTheme(darkTheme: Boolean) {
        val clear = Color.Transparent.toArgb()
        val bars = if (darkTheme) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
    }
}
