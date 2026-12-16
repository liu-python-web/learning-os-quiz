package com.yiqiu.shirohaquiz

import android.content.Intent

// This is an untrusted, text-only entry point. It never opens shared URIs or saves a draft
// until the user confirms the editor, and never sends the shared content elsewhere.
internal sealed interface SharedNote {
    data object Ignore : SharedNote
    data object Invalid : SharedNote
    data class Text(val body: String) : SharedNote
}

internal const val SHARED_NOTE_MAX_CHARS = 120_000

internal fun readSharedNote(intent: Intent): SharedNote {
    if (intent.action != Intent.ACTION_SEND) return SharedNote.Ignore
    if (intent.type !in setOf("text/plain", "text/markdown")) return SharedNote.Invalid
    val text = try {
        intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
    } catch (_: RuntimeException) {
        null
    }
    if (text == null || text.length > SHARED_NOTE_MAX_CHARS || text.isBlank()) return SharedNote.Invalid
    return SharedNote.Text(text.toString())
}
