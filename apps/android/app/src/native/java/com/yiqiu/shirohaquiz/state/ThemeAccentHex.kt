package com.yiqiu.shirohaquiz.state

import java.util.Locale

private val rgbHex = Regex("[0-9a-fA-F]{6}")

internal fun normalizeThemeAccentHex(input: String): String? {
    val hex = input.trim().removePrefix("#")
    return if (rgbHex.matches(hex)) "#" + hex.uppercase(Locale.ROOT) else null
}
