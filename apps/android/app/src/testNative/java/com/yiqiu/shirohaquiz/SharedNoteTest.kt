package com.yiqiu.shirohaquiz

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SharedNoteTest {
    @Test fun preservesFormattingWithoutParsingExternalLinks() {
        val markdown = "# 标题\n\n**推导**\n\n\$x^2\$\n\n| a | b |\n| --- | --- |\n| 1 | 2 |\n\n```kotlin\nval x = 1\n```"
        for (type in listOf("text/plain", "text/markdown")) {
            val intent = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_TEXT, markdown)
            assertEquals(SharedNote.Text(markdown), readSharedNote(intent))
        }
    }

    @Test fun rejectsOnlyUriBlankInvalidMimeOrOversize() {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
        intent.putExtra(Intent.EXTRA_STREAM, Uri.parse("content://sample/file"))
        assertEquals(SharedNote.Invalid, readSharedNote(intent))
        assertEquals(SharedNote.Invalid, readSharedNote(intent.putExtra(Intent.EXTRA_TEXT, "   ")))
        assertEquals(SharedNote.Invalid, readSharedNote(intent.putExtra(Intent.EXTRA_TEXT, "中".repeat(SHARED_NOTE_MAX_CHARS + 1))))
        assertEquals(SharedNote.Invalid, readSharedNote(intent.setType("image/png").putExtra(Intent.EXTRA_TEXT, "a")))
        assertEquals(SharedNote.Ignore, readSharedNote(Intent(Intent.ACTION_VIEW)))
    }
}
