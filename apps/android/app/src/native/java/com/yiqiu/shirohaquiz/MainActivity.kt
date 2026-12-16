package com.yiqiu.shirohaquiz

import android.content.ComponentCallbacks2
import android.os.Bundle
import android.os.Trace
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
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
import com.yiqiu.shirohaquiz.util.LauncherIconSwitcher

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The OS owns the launch splash. Never hold a second timed overlay over a ready screen.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        Trace.beginSection("Flow:restoreLocalData")
        try {
            QuizRepository.init(applicationContext)
        } finally {
            Trace.endSection()
        }
        DocumentRecognitionManager.init(applicationContext)
        com.yiqiu.shirohaquiz.sync.webdav.WebDavAutoBackup.schedule(applicationContext)
        LauncherIconSwitcher.applyShirohaMode(applicationContext, QuizRepository.shirohaModeEnabled)
        applyStatusBarTheme(QuizRepository.darkThemeEnabled)
        val shellState = ViewModelProvider(this)[AppShellState::class.java]
        setContent {
            val darkTheme = QuizRepository.darkThemeEnabled
            SideEffect { applyStatusBarTheme(darkTheme) }
            ShirohaQuizTheme(darkTheme = darkTheme) {
                ShirohaAppShell(shellState.importDraft, shellState.practiceUi)
            }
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
