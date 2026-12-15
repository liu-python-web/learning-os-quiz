package com.yiqiu.shirohaquiz.ui.screens

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.AtomicFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Re-encodes selected rasters in private storage; never retains the source URI. */
internal object WallpaperImageStore {
    private const val MaxBytes = 20L * 1024 * 1024
    private const val MaxEdge = 1600
    private const val MaxSourcePixels = 64_000_000L
    private val writeLock = Mutex()
    private val supportedTypes = setOf("image/jpeg", "image/png", "image/webp", "image/heif", "image/heic")

    fun file(context: Context, slot: String): File {
        require(slot == "home" || slot == "practice") { "Unsupported wallpaper slot" }
        return File(File(context.noBackupFilesDir, "custom_wallpapers"), "$slot.image")
    }

    suspend fun importImage(context: Context, uri: Uri, slot: String): Boolean = withContext(Dispatchers.IO) {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT || (slot != "home" && slot != "practice")) {
            return@withContext false
        }
        val target = file(context, slot)
        writeLock.withLock {
            var source: File? = null
            var bitmap: Bitmap? = null
            var oriented: Bitmap? = null
            try {
                val directory = checkNotNull(target.parentFile)
                if (!directory.isDirectory && !directory.mkdirs()) return@withLock false
                val temporary = File.createTempFile("wallpaper-", ".tmp", directory)
                source = temporary
                context.contentResolver.openInputStream(uri)?.use { input ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var total = 0L
                        while (true) {
                            ensureActive()
                            val size = input.read(buffer)
                            if (size < 0) break
                            if (size == 0) throw IOException("Empty read")
                            total += size
                            if (total > MaxBytes) throw IOException("Input too large")
                            output.write(buffer, 0, size)
                        }
                    }
                } ?: return@withLock false
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(temporary.path, bounds)
                val width = bounds.outWidth
                val height = bounds.outHeight
                if (width <= 0 || height <= 0 || width.toLong() * height > MaxSourcePixels ||
                    bounds.outMimeType !in supportedTypes) return@withLock false
                var sample = 1
                while (maxOf(width, height).toLong() > MaxEdge.toLong() * sample) sample *= 2
                val decoded = BitmapFactory.decodeFile(temporary.path, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }) ?: return@withLock false
                bitmap = decoded
                if (decoded.width > MaxEdge || decoded.height > MaxEdge) return@withLock false
                val orientation = try {
                    ExifInterface(temporary.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
                } catch (_: IOException) {
                    1
                }
                val matrix = orientationMatrix(orientation)
                val result = if (matrix.isIdentity) decoded
                    else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                oriented = result
                ensureActive()
                val atomic = AtomicFile(target)
                val output = atomic.startWrite()
                var committed = false
                try {
                    val format = if (result.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                    if (!result.compress(format, 88, output)) throw IOException("Image encoding failed")
                    output.fd.sync()
                    ensureActive()
                    atomic.finishWrite(output)
                    committed = true
                } finally {
                    if (!committed) atomic.failWrite(output)
                }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                false
            } catch (_: RuntimeException) {
                false
            } finally {
                if (oriented !== bitmap) oriented?.recycle()
                bitmap?.recycle()
                source?.delete()
            }
        }
    }

    private fun orientationMatrix(orientation: Int): Matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
        }
    }
}
