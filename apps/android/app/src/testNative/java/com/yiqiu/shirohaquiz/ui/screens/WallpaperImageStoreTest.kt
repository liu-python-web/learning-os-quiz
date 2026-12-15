package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WallpaperImageStoreTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun selection(image: File): Uri {
        val uri = Uri.parse("content://test.wallpaper/" + image.name)
        // Register the resolver's input stream directly. An unattached mock provider
        // has no real ContentProvider transport or authority on the IO dispatcher.
        org.robolectric.Shadows.shadowOf(context.contentResolver).registerInputStream(
            uri, image.readBytes().inputStream()
        )
        return uri
    }

    private fun sample(): File = File(context.cacheDir, "sample.png").apply {
        // A 12×8 PNG, produced independently of Android's bitmap encoder.
        writeBytes(Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAwAAAAICAIAAABChommAAAAFUlEQVR4nGNMWlLIQAgwEVQx7BUBALkSAYekOjhhAAAAAElFTkSuQmCC"))
    }

    @Test fun importPersistsAnOfflineCopyOnlyInSelectedSlot() = runBlocking {
        val source = sample()
        assertTrue(WallpaperImageStore.importImage(context, selection(source), "home"))
        assertTrue(source.delete())
        val path = WallpaperImageStore.file(context, "home")
        assertTrue(path.canonicalPath.startsWith(context.noBackupFilesDir.canonicalPath + File.separator))
        val decoded = checkNotNull(BitmapFactory.decodeFile(path.path))
        try { assertEquals(12, decoded.width); assertEquals(8, decoded.height) }
        finally { decoded.recycle() }
        assertFalse(WallpaperImageStore.file(context, "practice").exists())
    }

    @Test fun badReplacementPreservesOriginalBytesAndLeavesNoSourceCopy() = runBlocking {
        val target = WallpaperImageStore.file(context, "home")
        assertTrue(WallpaperImageStore.importImage(context, selection(sample()), "home"))
        val original = target.readBytes()
        val invalid = File(context.cacheDir, "fake.jpg").apply { writeText("not an image") }
        assertFalse(WallpaperImageStore.importImage(context, selection(invalid), "home"))
        assertArrayEquals(original, target.readBytes())
        assertEquals(listOf(target.name), target.parentFile?.list()?.toList())
    }

    @Test fun refusesInvalidSlotAndNonContentUris() = runBlocking {
        assertFalse(WallpaperImageStore.importImage(context, selection(sample()), "../secret"))
        assertFalse(WallpaperImageStore.importImage(context, Uri.parse("file:///unused"), "home"))
        assertThrows(IllegalArgumentException::class.java) { WallpaperImageStore.file(context, "../secret") }
        Unit
    }
}
