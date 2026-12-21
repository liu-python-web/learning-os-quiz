package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.ThemeAccent
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PortableAppearanceTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val appearance get() = context.getSharedPreferences("learning_os_appearance", Context.MODE_PRIVATE)
    private val settings get() = context.getSharedPreferences("shiroha_quiz_native", Context.MODE_PRIVATE)
    private fun sample() = Base64.decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAwAAAAICAIAAABChommAAAAFUlEQVR4nGNMWlLIQAgwEVQx7BUBALkSAYekOjhhAAAAAElFTkSuQmCC",
        Base64.NO_WRAP
    )

    @Test fun glassPreferencesRoundTripAndOldBackupsReceiveDefaults() {
        val options = mapOf("lens" to "2", "dock" to "fixed", "transition" to "slide",
            "black" to "on", "nightMode" to "system")
        val editor = appearance.edit().clear()
        options.forEach { (key, value) -> editor.putString(key, value) }
        editor.commit()
        val data = PortableAppearance.capture(context)
        appearance.edit().clear().commit()
        PortableAppearance.apply(context, PortableAppearance.parse(JSONObject(data.toString())))
        options.forEach { (key, value) -> assertEquals(value, appearance.getString(key, null)) }
        val style = data.getJSONObject("style")
        style.put("lens", "9")
        assertThrows(IllegalArgumentException::class.java) { PortableAppearance.parse(data) }
        options.keys.forEach { style.remove(it) }
        val old = PortableAppearance.parse(data)
        assertEquals("1", old.style["lens"])
        assertEquals("float", old.style["dock"])
        assertEquals("fade", old.style["transition"])
        assertEquals("manual", old.style["nightMode"])
        assertEquals("off", old.style["black"])
    }

    @Test fun bothWallpapersAndPreferenceValuesRoundTripWithoutExportingSecrets() {
        val home = WallpaperImageStore.file(context, "home")
        val practice = WallpaperImageStore.file(context, "practice")
        home.parentFile?.mkdirs()
        home.writeBytes(sample())
        practice.writeBytes(sample())
        check(appearance.edit().putString("home_wallpaper", "CUSTOM")
            .putString("home_wallpaper_opacity", "42")
            .putString("practice_wallpaper", "CUSTOM")
            .putString("ink_display", "on")
            .putString("flow_motion_mode", "IMMERSIVE")
            .putString("navigation_icon_style", "WARM")
            .putString("home_wallpaper_revision", "device-only-cache-id").commit())
        check(settings.edit().putBoolean("dark_theme_enabled", true)
            .putBoolean("practice_auto_submit_enabled", false)
            .putString("theme_accent", "CUSTOM")
            .putString("custom_theme_accent", "#008826")
            .putString("question_font_size_mode", "large")
            .putString("ai_api_base_url", "https://example.invalid/private")
            .putString("ai_api_key", "never-export-this").commit())
        val payload = PortableAppearance.capture(context).toString()
        assertFalse(payload.contains("never-export-this"))
        assertFalse(payload.contains("example.invalid"))
        assertFalse(payload.contains("device-only-cache-id"))
        assertFalse(payload.contains(home.path))
        val restored = PortableAppearance.parse(JSONObject(payload))
        assertEquals(2, restored.wallpaperCount)

        assertTrue(home.delete())
        assertTrue(practice.delete())
        check(appearance.edit().clear().commit())
        check(settings.edit().putString("ai_api_key", "recipient-keeps-own")
            .putBoolean("dark_theme_enabled", false).commit())
        PortableAppearance.apply(context, restored)
        QuizRepository.publishPortablePreferences(context)

        assertEquals("42", appearance.getString("home_wallpaper_opacity", ""))
        assertEquals("on", appearance.getString("ink_display", ""))
        assertEquals("IMMERSIVE", appearance.getString("flow_motion_mode", ""))
        assertEquals("WARM", appearance.getString("navigation_icon_style", ""))
        assertNotEquals("device-only-cache-id", appearance.getString("home_wallpaper_revision", ""))
        assertEquals("recipient-keeps-own", settings.getString("ai_api_key", ""))
        assertEquals(ThemeAccent.CUSTOM, QuizRepository.themeAccent)
        assertEquals("#008826", QuizRepository.customThemeAccentHex)
        assertTrue(QuizRepository.darkThemeEnabled)
        assertFalse(QuizRepository.practiceAutoSubmitEnabled)
        assertEquals("large", QuizRepository.questionFontSizeMode)
        listOf(home, practice).forEach { file ->
            val bitmap = checkNotNull(BitmapFactory.decodeFile(file.path))
            try {
                assertEquals(12, bitmap.width)
                assertEquals(8, bitmap.height)
            } finally {
                bitmap.recycle()
            }
        }
    }

    @Test fun invalidSettingsAndWallpaperPathsAreRejectedBeforeWritingAnything() {
        fun original() = JSONObject(PortableAppearance.capture(context).toString())
        val badValues = listOf(
            original().also { it.getJSONObject("settings").put("ai_api_key", "not-a-portable-field") },
            original().also { it.getJSONObject("style").put("home_wallpaper_opacity", 51) },
            original().also { it.getJSONObject("style").put("ink_display", "unknown") },
            original().also { it.getJSONObject("style").put("home_wallpaper", "CUSTOM") },
            original().also { it.getJSONObject("wallpapers").put("../private", "AAAA") },
            original().also { it.getJSONObject("wallpapers").put("home", "AAAA") }
        )
        for (bad in badValues) {
            assertThrows(IllegalArgumentException::class.java) { PortableAppearance.parse(bad) }
        }
        assertFalse(WallpaperImageStore.file(context, "home").exists())
        assertFalse(appearance.contains("home_wallpaper"))
        assertFalse(settings.contains("ai_api_key"))
    }
}
