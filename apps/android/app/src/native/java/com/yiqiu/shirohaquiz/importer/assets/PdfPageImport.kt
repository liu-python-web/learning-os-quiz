package com.yiqiu.shirohaquiz.importer.assets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor.DecodeResult
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor.ExtractedImportImage
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor.ImportedContent
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

/** Each page becomes an editable review card. No text/OCR or image reconstruction. */
internal object PdfPageImport {
    fun read(context: Context, bytes: ByteArray): DecodeResult {
        val input = File.createTempFile("pages_", ".pdf", context.cacheDir)
        val dir = File(context.cacheDir, "quiz_import/pdf_${UUID.randomUUID()}")
        try {
            input.writeBytes(bytes)
            val images = mutableListOf<ExtractedImportImage>()
            val questions = JSONArray()
            var total = 0L
            ParcelFileDescriptor.open(input, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { pdf ->
                    require(pdf.pageCount in 1..24) { "请先将 PDF 拆为每份 1–24 页。" }
                    check(dir.mkdirs())
                    repeat(pdf.pageCount) { index ->
                        pdf.openPage(index).use { page ->
                            require(page.width > 0 && page.height > 0) { "PDF 页面尺寸无效。" }
                            val factor = minOf(2.0, 2200.0 / maxOf(page.width, page.height))
                            val bmp = Bitmap.createBitmap((page.width * factor).roundToInt().coerceAtLeast(1),
                                (page.height * factor).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                            val png = try {
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                ByteArrayOutputStream().also { check(bmp.compress(Bitmap.CompressFormat.PNG, 100, it)) }.toByteArray()
                            } finally { bmp.recycle() }
                            total += png.size
                            require(total <= 50L * 1024 * 1024) { "页图总量超过 50 MiB，请拆分 PDF。" }
                            val n = index + 1
                            val path = "assets/page-$n.png"
                            val label = "PDF 第 $n 页（本地栅格化）"
                            val image = QuestionImportAssetExtractor.saveQuestionImage(dir, "page-$n.png", n, png)
                                .copy(sourceLocation = label)
                            images += ExtractedImportImage(path, image)
                            questions.put(JSONObject().put("number", n.toString()).put("type", "short")
                                .put("question", label).put("images", JSONArray().put(JSONObject().put("localPath", path))))
                        }
                    }
                }
            }
            return DecodeResult.Success(ImportedContent(questions.toString(), images,
                listOf("每页已离线栅格化为 PNG，请核对题目边界，编辑文字或移动页图。")))
        } catch (e: Exception) {
            dir.deleteRecursively()
            return DecodeResult.Failure(if (e is IllegalArgumentException && e.message?.startsWith("请先将") == true) e.message!!
                else "无法读取 PDF 或页图超限。请检查加密、页面尺寸并拆分文件。", e.javaClass.simpleName)
        } finally { input.delete() }
    }
}
