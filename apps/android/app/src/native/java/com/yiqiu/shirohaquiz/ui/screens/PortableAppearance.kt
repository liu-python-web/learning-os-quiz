package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import android.util.Base64
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.ThemeAccent
import com.yiqiu.shirohaquiz.state.normalizeThemeAccentHex
import com.yiqiu.shirohaquiz.ui.theme.FlowMotionMode
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID

/** Optional portable local appearance section. Never serialize a preferences store wholesale. */
internal object PortableAppearance {
    private const val NativePrefs = "shiroha_quiz_native"
    private const val AppearancePrefs = "learning_os_appearance"
    private const val MaxImage = 12 * 1024 * 1024
    private const val MaxImageText = (MaxImage + 2) / 3 * 4
    private const val MaxEdge = 1600
    private val acceptedMime = setOf("image/png", "image/jpeg")
    private val themeNames = ThemeAccent.entries.map { it.name }.toSet()
    private val typeNames = QuestionType.entries.map { it.name }.toSet()
    private val decimals = Regex("[0-9]{1,8}(?:\\.[0-9]{1,6})?")
    private val readingSizes = setOf("small", "standard", "large")
    private val boolDefaults = linkedMapOf(
        "startup_splash_enabled" to true,
        "dark_theme_enabled" to false,
        "card_animation_enabled" to true,
        "practice_next_requires_result" to false,
        "remember_practice_settings" to true,
        "remember_exam_settings" to true,
        "swipe_navigation_enabled" to true,
        "practice_auto_submit_enabled" to true,
        "practice_auto_next_enabled" to false,
        "practice_batch_auto_next_enabled" to false,
        "practice_inline_answer_settings_enabled" to false,
        "practice_recite_mode_enabled" to false,
        "practice_slash_enabled" to false,
        "practice_quick_edit_enabled" to false,
        "practice_option_shuffle_enabled" to false,
        "practice_prefer_unseen_enabled" to false,
        "exam_auto_next_enabled" to false,
        "exam_option_shuffle_enabled" to false,
        "wrong_book_smart_review_enabled" to false,
        "wrong_book_advanced_review_settings_enabled" to true,
        "remember_wrong_book_state" to false
    )
    private val intDefaults = linkedMapOf(
        "practice_preferred_custom_count" to (20 to 1..100_000),
        "practice_preferred_batch_custom_size" to (10 to 1..100_000),
        "exam_preferred_custom_count" to (20 to 1..100_000),
        "exam_preferred_duration_minutes" to (30 to 1..999)
    )
    private val textDefaults = linkedMapOf(
        "theme_accent" to ("BRAND" to themeNames),
        "question_font_size_mode" to ("standard" to readingSizes),
        "option_font_size_mode" to ("standard" to readingSizes),
        "wrong_book_scope_mode" to ("all_banks" to setOf("all_banks", "current_bank")),
        "practice_preferred_count_mode" to ("custom" to setOf("50", "100", "half", "all", "custom")),
        "practice_preferred_order_mode" to ("random" to setOf("random", "ordered")),
        "practice_preferred_mode" to ("instant_feedback" to setOf("instant_feedback", "batch_review")),
        "practice_preferred_batch_size_mode" to ("10" to setOf("10", "20", "custom")),
        "exam_preferred_count_mode" to ("100" to setOf("50", "100", "all", "custom")),
        "exam_preferred_group_mode" to ("random" to setOf("random", "custom"))
    )
    private val typeMaps = setOf("exam_preferred_type_counts", "exam_preferred_type_scores")
    private val stringSpecials = typeMaps + setOf("practice_preferred_type_names", "custom_theme_accent")
    private val slotNames = WallpaperSlot.entries.map { it.token }.toSet()
    private val lensOptions = linkedMapOf(
        "nightMode" to ("manual" to setOf("manual", "system")),
        "black" to ("off" to setOf("off", "on")),
        "lens" to ("1" to setOf("0", "1", "2")),
        "dock" to ("float" to setOf("float", "fixed")),
        "transition" to ("fade" to setOf("fade", "slide"))
    )
    private val styleEnums = lensOptions + linkedMapOf(
        "navigation_icon_style" to ("ORIGINAL" to IconStyle.entries.map { it.name }.toSet()),
        "flow_motion_mode" to ("STANDARD" to FlowMotionMode.entries.map { it.name }.toSet()),
        "ink_display" to ("off" to setOf("on", "off"))
    )
    private val wallpaperChoices = HomeWallpaper.entries.map { it.name }.toSet()

    internal class Snapshot internal constructor(
        internal val settings: Map<String, Any?>,
        internal val style: Map<String, String>,
        internal val images: Map<String, ByteArray>
    ) {
        val wallpaperCount: Int get() = images.size
    }

    @Synchronized
    fun capture(context: Context): JSONObject {
        val settings = context.getSharedPreferences(NativePrefs, Context.MODE_PRIVATE)
        val appearance = context.getSharedPreferences(AppearancePrefs, Context.MODE_PRIVATE)
        val plain = JSONObject()
        boolDefaults.forEach { (key, fallback) -> plain.put(key, settings.getBoolean(key, fallback)) }
        intDefaults.forEach { (key, rule) -> plain.put(key, settings.getInt(key, rule.first).coerceIn(rule.second)) }
        textDefaults.forEach { (key, rule) ->
            plain.put(key, settings.getString(key, rule.first)?.takeIf { it in rule.second } ?: rule.first)
        }
        val slots = JSONObject()
        val style = JSONObject()
        styleEnums.forEach { (key, rule) ->
            style.put(key, appearance.getString(key, rule.first)?.takeIf { it in rule.second } ?: rule.first)
        }
        val hex = settings.getString("custom_theme_accent", null)?.let(::normalizeThemeAccentHex)
        if (plain.getString("theme_accent") == "CUSTOM" && hex == null) plain.put("theme_accent", "BRAND")
        plain.put("custom_theme_accent", hex ?: JSONObject.NULL)
        plain.put("practice_preferred_type_names", canonicalTypes(settings.getString("practice_preferred_type_names", "")))
        typeMaps.forEach { key -> plain.put(key, canonicalTypeMap(settings.getString(key, ""))) }
        WallpaperSlot.entries.forEach { slot ->
            val bytes = readStoredImage(context, slot.token)
            val selected = appearance.getString(slot.choiceKey, "OFF")
            require(selected != "CUSTOM" || bytes != null) { "自定义壁纸文件缺失，无法制作完整备份" }
            style.put(slot.choiceKey, selected?.takeIf { it in wallpaperChoices } ?: "OFF")
            style.put(slot.opacityKey, slot.opacity(appearance.getString(slot.opacityKey, "").orEmpty()))
            if (bytes != null) {
                // The existing private store already re-encodes these files. Parse also sanitizes
                // incoming pixels, so no source URI, metadata, or arbitrary bytes are restored.
                checkImageBounds(bytes)
                slots.put(slot.token, Base64.encodeToString(bytes, Base64.NO_WRAP))
            }
        }
        return JSONObject().put("version", 1).put("settings", plain).put("style", style).put("wallpapers", slots)
    }

    fun parse(section: JSONObject): Snapshot {
        require(section.keys().asSequence().toSet() == setOf("version", "settings", "style", "wallpapers") &&
            section.opt("version") == 1) { "外观设置备份格式不受支持" }
        val plain = requireNotNull(section.optJSONObject("settings")) { "备份缺少普通设置" }
        val appearance = requireNotNull(section.optJSONObject("style")) { "备份缺少外观设置" }
        val slots = requireNotNull(section.optJSONObject("wallpapers")) { "备份壁纸格式错误" }
        require(plain.keys().asSequence().toSet() == boolDefaults.keys + intDefaults.keys +
            textDefaults.keys + stringSpecials) { "备份存在未支持的普通设置" }
        // Earlier v1 archives did not store lens preferences.
        if (lensOptions.keys.none { appearance.has(it) }) {
            lensOptions.forEach { (key, rule) -> appearance.put(key, rule.first) }
        }
        require(appearance.keys().asSequence().toSet() == styleEnums.keys +
            WallpaperSlot.entries.flatMap { listOf(it.choiceKey, it.opacityKey) }) { "备份存在未支持的外观设置" }
        require(slots.keys().asSequence().all { it in slotNames }) { "壁纸位置不受支持" }

        val normal = linkedMapOf<String, Any?>()
        boolDefaults.keys.forEach { key ->
            normal[key] = plain.opt(key) as? Boolean ?: throw IllegalArgumentException("普通开关格式错误")
        }
        intDefaults.forEach { (key, rule) ->
            val value = plain.opt(key) as? Int ?: throw IllegalArgumentException("普通数值格式错误")
            require(value in rule.second) { "普通数值超出范围" }
            normal[key] = value
        }
        textDefaults.forEach { (key, rule) ->
            val value = plain.opt(key) as? String
            require(value != null && value in rule.second) { "普通选项格式错误" }
            normal[key] = value
        }
        val hex = if (plain.isNull("custom_theme_accent")) null
            else (plain.opt("custom_theme_accent") as? String)?.let(::normalizeThemeAccentHex)
                ?: throw IllegalArgumentException("自定义主题色格式错误")
        require(normal["theme_accent"] != "CUSTOM" || hex != null) { "备份缺少自定义主题色" }
        normal["custom_theme_accent"] = hex
        val selectedTypes = plain.opt("practice_preferred_type_names") as? String
        require(selectedTypes != null && selectedTypes.length <= 512 && selectedTypes == canonicalTypes(selectedTypes)) {
            "题型偏好格式错误"
        }
        normal["practice_preferred_type_names"] = selectedTypes
        typeMaps.forEach { key ->
            val value = plain.opt(key) as? String
            require(value != null && value.length <= 512 && value == canonicalTypeMap(value)) { "试卷设置格式错误" }
            normal[key] = value
        }
        val style = linkedMapOf<String, String>()
        styleEnums.forEach { (key, rule) ->
            val value = appearance.opt(key) as? String
            require(value != null && value in rule.second) { "外观选项格式错误" }
            style[key] = value
        }
        val images = linkedMapOf<String, ByteArray>()
        WallpaperSlot.entries.forEach { slot ->
            val choice = appearance.opt(slot.choiceKey) as? String
            val opacity = appearance.opt(slot.opacityKey) as? Int
            require(choice != null && choice in wallpaperChoices && opacity != null &&
                opacity in 0..slot.maxOpacity) { "壁纸样式或不透明度错误" }
            style[slot.choiceKey] = choice
            style[slot.opacityKey] = opacity.toString()
            if (slots.has(slot.token)) {
                val encoded = slots.opt(slot.token) as? String
                require(encoded != null && encoded.length in 4..MaxImageText && encoded.length % 4 == 0) {
                    "壁纸文件太大或编码无效"
                }
                val bytes = Base64.decode(encoded, Base64.NO_WRAP)
                require(bytes.size in 1..MaxImage && Base64.encodeToString(bytes, Base64.NO_WRAP) == encoded) {
                    "壁纸编码无效"
                }
                images[slot.token] = sanitizeImage(bytes)
            }
            require(choice != "CUSTOM" || images.containsKey(slot.token)) { "自定义壁纸缺少图像" }
        }
        return Snapshot(normal, style, images)
    }

    @Synchronized
    fun apply(context: Context, snapshot: Snapshot) {
        val native = context.getSharedPreferences(NativePrefs, Context.MODE_PRIVATE)
        val appearance = context.getSharedPreferences(AppearancePrefs, Context.MODE_PRIVATE)
        val style = snapshot.style.toMutableMap()
        val oldImages = snapshot.images.keys.associateWith { readStoredImage(context, it) }
        WallpaperSlot.entries.filter { it.token in snapshot.images }.forEach {
            // Locally generated cache-busting value is never read from a package.
            style[it.revisionKey] = UUID.randomUUID().toString()
        }
        val oldSettings = native.all.let { data -> snapshot.settings.keys.associateWith { data[it] } }
        val oldStyle = appearance.all.let { data -> style.keys.associateWith { data[it] } }
        try {
            snapshot.images.forEach { (slot, bytes) -> writeImage(context, slot, bytes) }
            check(commit(native, snapshot.settings) && commit(appearance, style)) { "外观设置写入失败" }
        } catch (error: Exception) {
            val restoredImages = oldImages.map { (slot, bytes) ->
                runCatching { writeImage(context, slot, bytes) }.isSuccess
            }.all { it }
            val restoredNative = runCatching { commit(native, oldSettings) }.getOrDefault(false)
            val restoredStyle = runCatching { commit(appearance, oldStyle) }.getOrDefault(false)
            if (!restoredImages || !restoredNative || !restoredStyle) {
                throw IOException("外观回滚未完成，请重启恢复", error)
            }
            throw error
        }
    }

    private fun commit(prefs: SharedPreferences, values: Map<String, Any?>): Boolean =
        prefs.edit().also { edit ->
            values.forEach { (key, value) ->
                when (value) {
                    null -> edit.remove(key)
                    is String -> edit.putString(key, value)
                    is Boolean -> edit.putBoolean(key, value)
                    is Int -> edit.putInt(key, value)
                    else -> throw IOException("不支持的设置类型")
                }
            }
        }.commit()

    private fun canonicalTypes(text: String?): String = text.orEmpty().split(',')
        .filter { it in typeNames }.distinct().sorted().joinToString(",")

    private fun canonicalTypeMap(text: String?): String = text.orEmpty().split(';').mapNotNull { entry ->
        val key = entry.substringBefore('=')
        val value = entry.substringAfter('=', "")
        (key to value).takeIf { key in typeNames && ('=' in entry) &&
            (value.isEmpty() || decimals.matches(value)) }
    }.toMap().toSortedMap().entries.joinToString(";") { (key, value) -> "$key=$value" }

    private fun readStoredImage(context: Context, slot: String): ByteArray? {
        val file = WallpaperImageStore.file(context, slot)
        return try {
            AtomicFile(file).openRead().use { input ->
                val buffer = ByteArray(32 * 1024)
                val content = ByteArrayOutputStream()
                while (true) {
                    val size = input.read(buffer)
                    if (size == -1) break
                    require(size > 0 && content.size() + size <= MaxImage) { "本机壁纸超过备份大小限制" }
                    content.write(buffer, 0, size)
                }
                content.toByteArray().also { require(it.isNotEmpty()) { "本机壁纸为空" } }
            }
        } catch (error: java.io.FileNotFoundException) {
            if (file.exists()) throw error else null
        }
    }

    private fun writeImage(context: Context, slot: String, bytes: ByteArray?) {
        val destination = WallpaperImageStore.file(context, slot)
        val atomic = AtomicFile(destination)
        if (bytes == null) {
            atomic.delete()
            check(!atomic.baseFile.exists()) { "无法移除本次未提交的壁纸" }
            return
        }
        val directory = requireNotNull(destination.parentFile)
        check(directory.isDirectory || directory.mkdirs()) { "无法创建壁纸目录" }
        val stream = atomic.startWrite()
        try {
            stream.write(bytes)
            stream.fd.sync()
            atomic.finishWrite(stream)
            // AtomicFile may log (rather than throw) on a failed final rename.
            check(destination.isFile && destination.length() == bytes.size.toLong()) { "壁纸写入失败" }
        } catch (error: Exception) {
            atomic.failWrite(stream)
            throw error
        }
    }

    private fun checkImageBounds(bytes: ByteArray): BitmapFactory.Options {
        val info = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, info)
        require(info.outWidth in 1..MaxEdge && info.outHeight in 1..MaxEdge &&
            info.outMimeType in acceptedMime) { "壁纸必须是 1600 像素以内的 PNG 或 JPEG" }
        return info
    }

    private fun sanitizeImage(bytes: ByteArray): ByteArray {
        val info = checkImageBounds(bytes)
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "壁纸图片损坏" }
        return try {
            require(bitmap.width == info.outWidth && bitmap.height == info.outHeight) { "壁纸尺寸不一致" }
            val buffer = ByteArrayOutputStream()
            // Preserve decoded pixels, including alpha; strip EXIF, hidden chunks and trailing bytes.
            require(bitmap.compress(Bitmap.CompressFormat.PNG, 100, buffer) && buffer.size() in 1..MaxImage) {
                "壁纸无法安全保存"
            }
            buffer.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }
}
