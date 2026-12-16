package com.yiqiu.shirohaquiz.ui.theme

import androidx.compose.ui.unit.dp

internal object FlowTokens {
    val Inset = 20.dp
    val Guide = 8.dp
    val Container = 20.dp
    val NestedControl = Container - Guide
    val Entry = 16.dp
    val TouchMin = 48.dp
    const val WallpaperRowOpacity = 0.56f
    const val NavigationOpacity = 0.72f
}

internal enum class FlowMotionMode(
    val label: String, val entryMs: Int, val shiftDp: Int,
    val fadeDepth: Float, val pressScale: Float, val disclosureMs: Int
) {
    SIMPLE("简洁", 0, 0, 0f, 1f, 0),
    STANDARD("标准", 160, 4, .08f, .985f, 160),
    IMMERSIVE("沉浸", 210, 6, .12f, .975f, 190);

    companion object {
        fun stored(value: String): FlowMotionMode = entries.firstOrNull { it.name == value } ?: STANDARD
    }
}
