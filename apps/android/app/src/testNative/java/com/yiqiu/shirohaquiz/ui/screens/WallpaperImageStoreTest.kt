package com.yiqiu.shirohaquiz.ui.screens

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowContentResolver
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WallpaperImageStoreTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun selection(image: File): Uri {
        ShadowContentResolver.registerProviderInternal("test.wallpaper", object : ContentProvider() {
            override fun onCreate() = true
            override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
            override fun getType(uri: Uri): String? = null
            override fun insert(uri: Uri, values: ContentValues?): Uri? = null
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
            override fun update(uri: Uri, values: ContentValues?, selection: String?,
                selectionArgs: Array<out String>?): Int = 0
            override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
                ParcelFileDescriptor.open(image, ParcelFileDescriptor.MODE_READ_ONLY)
        })
        return Uri.parse("content://test.wallpaper/selection")
    }

    private fun sample(): File = File(context.cacheDir, "sample.png").also { path ->
        val bitmap = Bitmap.createBitmap(12, 8, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(0xff62a471.toInt())
            path.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            bitmap.recycle()
        }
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
