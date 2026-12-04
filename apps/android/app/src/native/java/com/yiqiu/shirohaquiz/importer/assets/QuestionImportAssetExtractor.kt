package com.yiqiu.shirohaquiz.importer.assets

import android.content.Context
import android.graphics.BitmapFactory
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.parser.EncodingPreview
import com.yiqiu.shirohaquiz.importer.parser.ExcelQuestionTableParser
import com.yiqiu.shirohaquiz.importer.parser.QuestionBlockSplitter
import com.yiqiu.shirohaquiz.importer.parser.TextImportDecoder
import com.yiqiu.shirohaquiz.state.QuizRepository
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Android-only importer helper for DOCX files that contain inline images.
 *
 * The normal parser still receives text. Images are represented in the text as stable markers,
 * then QuestionImageBinder removes those markers and attaches the extracted files to questions.
 */
object QuestionImportAssetExtractor {
    data class ImportedContent(
        val text: String,
        val images: List<ExtractedImportImage> = emptyList(),
        val warnings: List<String> = emptyList(),
        val choices: List<EncodingPreview> = emptyList()
    )

    sealed class DecodeResult {
        data class Success(val content: ImportedContent) : DecodeResult()
        data class Failure(
            val userMessage: String,
            val technicalMessage: String? = null
        ) : DecodeResult()
    }

    data class ExtractedImportImage(
        val marker: String,
        val image: QuestionImage
    )

    private data class RawZipEntry(
        val name: String,
        val bytes: ByteArray
    )

    fun decode(context: Context, bytes: ByteArray, fileName: String): ImportedContent? {
        return when (val result = decodeDetailed(context, bytes, fileName)) {
            is DecodeResult.Success -> result.content
            is DecodeResult.Failure -> null
        }
    }

    fun decodeDetailed(context: Context, bytes: ByteArray, fileName: String): DecodeResult {
        if (bytes.isEmpty()) return DecodeResult.Success(ImportedContent(""))
        val lowerName = fileName.lowercase(Locale.ROOT)
        if (lowerName.substringAfterLast('.') in setOf("png", "jpg", "jpeg", "webp")) {
            val dir = File(context.cacheDir, "quiz_import/page_${UUID.randomUUID()}")
            return try {
                check(dir.mkdirs())
                val label = "页图或区域图 · " + File(fileName).name
                val asset = saveQuestionImage(dir, File(fileName).name, 1, bytes).copy(sourceLocation = label)
                val token = "assets/page-image"
                val q = org.json.JSONObject().put("type", "short").put("question", label)
                    .put("images", org.json.JSONArray().put(org.json.JSONObject().put("localPath", token)))
                DecodeResult.Success(ImportedContent(org.json.JSONArray().put(q).toString(),
                    listOf(ExtractedImportImage(token, asset)), listOf("已保留所选图像的原始字节，请编辑题目并核对归属。")))
            } catch (e: Exception) {
                dir.deleteRecursively()
                DecodeResult.Failure("无法读取页图，支持 PNG、JPEG、WebP，单图限 10 MiB 和 6400 万像素。")
            }
        }
        if (lowerName.endsWith(".pdf")) {
            if (bytes.size < 32 || !bytes.take(5).toByteArray().contentEquals("%PDF-".toByteArray())) return DecodeResult.Failure("PDF 文件头无效。")
            return PdfPageImport.read(context, bytes)
        }
        if (lowerName.endsWith(".zip")) return readBankZip(context, bytes)
        return if (lowerName.endsWith(".docx") || (looksLikeDocx(bytes) && !lowerName.endsWith(".xlsx"))) {
            decodeDocxWithImagesDetailed(context, bytes, fileName)
        } else if (lowerName.endsWith(".xlsx")) {
            decodeXlsxWithImagesDetailed(context, bytes, fileName)
        } else {
            TextImportDecoder.decodeDetailed(bytes, fileName).toImportedContentResult()
        }
    }

    private fun readBankZip(context: Context, bytes: ByteArray): DecodeResult {
        val dir = File(context.cacheDir, "quiz_import/zip_${UUID.randomUUID()}")
        return try {
            val entries = readZipEntries(bytes)
            val json = entries.singleOrNull {
                '/' !in it.name && it.name.endsWith(".json", true)
            } ?: return DecodeResult.Failure("ZIP 需要一个题库 JSON。完整学习备份请走数据管理。")
            val decoded = TextImportDecoder.decodeDetailed(json.bytes, "bank.json")
            require(decoded is TextImportDecoder.DecodeResult.Success && decoded.choices.isEmpty()) { "ZIP 内 JSON 请使用严格 UTF-8。" }
            val warnings = mutableListOf<String>()
            val images = entries.filter { it.name.startsWith("assets/") }.mapIndexedNotNull { i, entry ->
                dir.mkdirs()
                val image = runCatching { saveQuestionImage(dir, File(entry.name).name, i + 1, entry.bytes) }.getOrNull()
                if (image == null) warnings += "${entry.name}：图片无法读取或超限"
                image?.let { ExtractedImportImage(entry.name, it.copy(sourceLocation = entry.name)) }
            }
            DecodeResult.Success(ImportedContent(decoded.text, images, warnings))
        } catch (e: Exception) {
            dir.deleteRecursively()
            DecodeResult.Failure("题库 ZIP 损坏、路径或编码无效、条目重复或超过上限。")
        }
    }

    private fun decodeXlsxWithImagesDetailed(context: Context, bytes: ByteArray, fileName: String): DecodeResult {
        val textFallback = { TextImportDecoder.decodeDetailed(bytes, fileName).toImportedContentResult() }
        val entries = runCatching { readZipEntries(bytes) }.getOrElse { return DecodeResult.Failure("工作表损坏、条目重复或超过读取上限。") }
        val byPath = entries.associateBy { it.name }
        val markersBySheetRow = mutableMapOf<String, MutableMap<Int, MutableList<String>>>()
        val extracted = mutableListOf<ExtractedImportImage>()
        val columns = mutableMapOf<String, Int>()
        val fields = mutableMapOf<String, String>()
        val warnings = mutableListOf<String>()
        val sessionDir = File(context.cacheDir, "quiz_import/import_${UUID.randomUUID()}").apply { mkdirs() }

        val mediaFiles = mutableMapOf<String, QuestionImage>()
        entries.filter { it.name.matches(Regex("""xl/worksheets/sheet\d+\.xml""")) }.forEach { sheet ->
            val sheetXml = sheet.bytes.toString(Charsets.UTF_8)
            val sheetName = sheet.name.substringAfterLast('/')
            val sheetRelsPath = sheet.name.replaceAfterLast('/', "_rels/$sheetName.rels")
            val sheetRels = parseRelationships(byPath[sheetRelsPath]?.bytes?.toString(Charsets.UTF_8).orEmpty())
            val drawingIds = Regex("""<(?:\w+:)?drawing\b[^>]*\br:id="([^"]+)"""")
                .findAll(sheetXml).map { it.groupValues[1] }.toList()
            drawingIds.forEach drawingLoop@ { drawingId ->
                val relation = sheetRels[drawingId]?.takeIf { it.first.endsWith("/drawing") }
                val drawingPath = relation?.let { resolvePart(sheet.name, it.second) }
                val drawingXml = byPath[drawingPath]?.bytes?.toString(Charsets.UTF_8)
                if (drawingPath == null || drawingXml == null) {
                    warnings += "$sheetName：绘图关系缺失、外链或路径无效"
                    return@drawingLoop
                }
                val drawingName = drawingPath.substringAfterLast('/')
                val drawingRelsPath = drawingPath.replaceAfterLast('/', "_rels/$drawingName.rels")
                val mediaRels = parseRelationships(byPath[drawingRelsPath]?.bytes?.toString(Charsets.UTF_8).orEmpty())
                val anchors = Regex("""<(?:\w+:)?(?:oneCellAnchor|twoCellAnchor|absoluteAnchor)\b[\s\S]*?</(?:\w+:)?(?:oneCellAnchor|twoCellAnchor|absoluteAnchor)>""")
                    .findAll(drawingXml)
                anchors.forEach anchorLoop@ { match ->
                    val anchor = match.value
                    val row = Regex("""<(?:\w+:)?from>\s*[\s\S]*?<(?:\w+:)?row>(\d+)</(?:\w+:)?row>""")
                        .find(anchor)?.groupValues?.get(1)?.toIntOrNull()?.plus(1)
                    val lastRow = Regex("""<(?:\w+:)?to>\s*[\s\S]*?<(?:\w+:)?row>(\d+)</(?:\w+:)?row>""")
                        .find(anchor)?.groupValues?.get(1)?.toIntOrNull()?.plus(1)
                    fun anchorColumn(point: String) = Regex("""<(?:\w+:)?$point>.*?<(?:\w+:)?col>(\d+)</(?:\w+:)?col>.*?</(?:\w+:)?$point>""", RegexOption.DOT_MATCHES_ALL)
                        .find(anchor)?.groupValues?.get(1)?.toIntOrNull()
                    val column = anchorColumn("from")
                    val endColumn = anchorColumn("to")
                    val location = "$sheetName 第 ${row ?: "?"} 行 第 ${column?.plus(1) ?: "?"} 列"
                    val embeds = Regex("""<(?:\w+:)?blip\b[^>]*\br:embed="([^"]+)"""")
                        .findAll(anchor).map { it.groupValues[1] }.toList()
                    if (embeds.isEmpty()) {
                        warnings += "$location：图片未内嵌或使用外部链接，需人工核对"
                        return@anchorLoop
                    }
                    embeds.forEach imageLoop@ { embed ->
                        val mediaRel = mediaRels[embed]
                        val mediaPath = mediaRel?.takeIf { it.first.endsWith("/image") }
                            ?.let { resolvePart(drawingPath, it.second) }
                        val media = mediaPath?.takeIf { it.startsWith("xl/media/") }?.let(byPath::get)
                        if (media == null || !media.name.lowercase(Locale.ROOT).matches(Regex(""".*\.(png|jpe?g|webp)"""))) {
                            warnings += "$location：图片资源缺失或格式不支持"
                            return@imageLoop
                        }
                        val order = extracted.size + 1
                        require(order <= 500) { "图片引用超过上限" }
                        val marker = marker(order)
                        val image = runCatching {
                            mediaFiles.getOrPut(media.name) { saveQuestionImage(sessionDir, File(media.name).name, order, media.bytes) }
                        }.getOrNull()
                        if (image == null) {
                            warnings += "$location：图片无法读取或超过上限"
                            return@imageLoop
                        }
                        extracted += ExtractedImportImage(marker, image.copy(id = UUID.randomUUID().toString(), order = order,
                            field = "unassigned", sourceLocation = location))
                        if (embeds.size != 1 || row == null || row < 1 || column == null || column !in 0..16383 ||
                            (lastRow != null && row != lastRow) || (endColumn != null && endColumn != column)) {
                            warnings += "$location：图片成组、跨单元格或锚点无效，请指定题目与字段"
                        } else {
                            columns[marker] = column
                            markersBySheetRow.getOrPut(sheet.name) { mutableMapOf() }.getOrPut(row) { mutableListOf() }.add(marker)
                        }
                    }
                }
            }
        }
        keepUnplacedMedia(entries.filter { it.name.startsWith("xl/media/") && it.name !in mediaFiles },
            sessionDir, extracted, warnings)
        if (extracted.isEmpty()) {
            sessionDir.delete()
            return when (val fallback = textFallback()) {
                is DecodeResult.Success -> fallback.copy(content = fallback.content.copy(warnings = warnings))
                is DecodeResult.Failure -> fallback
            }
        }
        val text = TextImportDecoder.decodeXlsxWithMarkers(bytes, markersBySheetRow) { token, headers ->
            val column = columns[token]
            val field = headers[column]?.let(ExcelQuestionTableParser::imageField)
            if (field != null) fields[token] = field
            column?.takeIf { field?.startsWith("option:") == true }
        } ?: return DecodeResult.Failure("无法读取工作表内容")
        val located = extracted.map { asset ->
            val field = fields[asset.marker]
            if (field == null) warnings += "${asset.image.sourceLocation}：请手选图片归属"
            asset.copy(image = asset.image.copy(field = field ?: "unassigned"))
        }
        return DecodeResult.Success(ImportedContent(text, located, warnings.distinct()))
    }

    private fun marker(order: Int) = QuestionImageMarker.canonical("img_" + order.toString().padStart(4, '0'))

    private fun parseRelationships(xml: String): Map<String, Pair<String, String>> {
        val ids = mutableSetOf<String>()
        return Regex("""<Relationship\b[^>]*>""").findAll(xml).mapNotNull { match ->
            val attrs = Regex("""\b([A-Za-z]+)="([^"]*)"""").findAll(match.value)
                .associate { it.groupValues[1] to it.groupValues[2] }
            val id = attrs["Id"] ?: return@mapNotNull null
            require(ids.add(id)) { "文档中存在重复的关系标识。" }
            if (attrs["TargetMode"].equals("External", ignoreCase = true)) return@mapNotNull null
            id to ((attrs["Type"].orEmpty()) to (attrs["Target"].orEmpty()))
        }.toMap()
    }

    private fun resolvePart(base: String, target: String): String? {
        if (target.isBlank() || target.contains(':') || target.startsWith("//")) return null
        val raw = if (target.startsWith('/')) target.removePrefix("/") else base.substringBeforeLast('/') + "/" + target
        val parts = mutableListOf<String>()
        raw.replace('\\', '/').split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isEmpty()) return null else parts.removeAt(parts.lastIndex)
                else -> parts += part
            }
        }
        return parts.joinToString("/").takeIf { it.startsWith(base.substringBefore('/') + "/") }
    }

    private fun decodeDocxWithImagesDetailed(context: Context, bytes: ByteArray, fileName: String): DecodeResult {
        val entries = runCatching { readZipEntries(bytes) }.getOrElse { error ->
            return DecodeResult.Failure(
                userMessage = "文件无法读取，可能已损坏。请重新导出或另存为 docx 后再试。",
                technicalMessage = error.message
            )
        }
        val documentXml = entries.firstOrNull { it.name == "word/document.xml" }?.bytes?.toString(Charsets.UTF_8)
            ?: return TextImportDecoder.decodeDetailed(bytes, fileName).toImportedContentResult()
        val relationshipsXml = entries.firstOrNull { it.name == "word/_rels/document.xml.rels" }?.bytes?.toString(Charsets.UTF_8).orEmpty()
        val relations = parseRelationships(relationshipsXml)
        val media = entries.filter { it.name.startsWith("word/media/") }.associateBy { it.name }
        val paragraphs = Regex("""<w:p\b[\s\S]*?</w:p>""").findAll(documentXml).map { it.value }.toList()
        val lines = mutableListOf<String>()
        val starts = paragraphs.map { paragraph ->
            val line = lines.size
            lines.addAll(TextImportDecoder.extractTextFromWordParagraphXml(paragraph).lines())
            line
        }
        val blocks = QuestionBlockSplitter.split(lines.joinToString("\n"))
        val warnings = mutableListOf<String>()
        val sessionDir = File(context.cacheDir, "quiz_import/import_${UUID.randomUUID()}")
        val files = mutableMapOf<String, QuestionImage>()
        val images = mutableListOf<ExtractedImportImage>()
        paragraphs.forEachIndexed { i, paragraph ->
            val location = "word/document.xml 第 ${i + 1} 段"
            if ("r:link=" in paragraph || "<v:imagedata" in paragraph) warnings += "$location：外链或旧式图片请从原文件核对"
            val original = TextImportDecoder.extractTextFromWordParagraphXml(paragraph).trim()
            val firstLine = starts[i]
            val block = blocks.lastOrNull { it.startLine - 1 <= firstLine }
            val mixed = Regex("""(?:^|\s)(?:[A-Ha-h][.、．)）]|(?:参考答案|正确答案|答案解析|答案|解析)[:：])""")
                .findAll(original).any { it.range.first > 0 }
            val field = when {
                mixed || "<wp:anchor" in paragraph || block?.numberGenerated == true -> "unassigned"
                original.isEmpty() || original.lines().size != 1 || block == null -> "unassigned"
                block.startLine - 1 == firstLine -> "stem"
                Regex("""^(?:参考答案|正确答案|答案)[:：]""").containsMatchIn(original) -> "answer"
                Regex("""^(?:答案解析|解析|分析)[:：]""").containsMatchIn(original) -> "analysis"
                else -> Regex("""^([A-Ha-h])[.、．)）:：]""").find(original)?.let { "option:" + it.groupValues[1].uppercase() } ?: "unassigned"
            }
            Regex("""\br:embed="([^"]+)"""").findAll(paragraph).forEach { match ->
                val relation = relations[match.groupValues[1]]
                val path = relation?.takeIf { it.first.endsWith("/image") }?.let { resolvePart("word/document.xml", it.second) }
                val entry = media[path]
                if (entry == null) {
                    warnings += "$location：图片资源或内嵌关系缺失"
                } else {
                    val order = images.size + 1
                    require(order <= 500) { "图片引用超过上限" }
                    val image = runCatching {
                        files.getOrPut(entry.name) {
                            sessionDir.mkdirs()
                            saveQuestionImage(sessionDir, File(entry.name).name, order, entry.bytes)
                        }
                    }.getOrNull()
                    if (image == null) warnings += "$location：图片格式或尺寸不支持"
                    else {
                        val token = marker(order)
                        images += ExtractedImportImage(token, image.copy(id = UUID.randomUUID().toString(), field = field,
                            sourceLocation = location, order = order))
                        if (field == "unassigned" || block == null) warnings += "$location：图片需要手选题目与字段"
                        else {
                            lines[block.startLine - 1] += " $token"
                            if (field.startsWith("option:") && original.matches(Regex("""[A-Ha-h][.、．)）:：]"""))) {
                                lines[firstLine] += "（见选项图）"
                            }
                        }
                    }
                }
            }
        }
        keepUnplacedMedia(media.values.filter { it.name !in files }, sessionDir, images, warnings)
        val text = lines.joinToString("\n").trim()
        if (text.isBlank()) return DecodeResult.Failure("文档没有可识别的正文，请提供带题号的文本。")
        return DecodeResult.Success(ImportedContent(text, images, warnings.distinct()))
    }

    private fun keepUnplacedMedia(entries: List<RawZipEntry>, dir: File, images: MutableList<ExtractedImportImage>,
                                  warnings: MutableList<String>) {
        entries.forEach { entry ->
            val order = images.size + 1
            require(order <= 500) { "图片引用超过上限" }
            dir.mkdirs()
            val image = runCatching { saveQuestionImage(dir, File(entry.name).name, order, entry.bytes) }.getOrNull()
            if (image != null) {
                images += ExtractedImportImage(marker(order), image.copy(field = "unassigned", sourceLocation = entry.name))
                warnings += "${entry.name}：未找到唯一正文位置，请核对后手选归属"
            } else warnings += "${entry.name}：媒体格式或尺寸不支持"
        }
    }

    private fun TextImportDecoder.DecodeResult.toImportedContentResult(): DecodeResult {
        return when (this) {
            is TextImportDecoder.DecodeResult.Success -> DecodeResult.Success(ImportedContent(text, choices = choices))
            is TextImportDecoder.DecodeResult.Failure -> DecodeResult.Failure(userMessage, technicalMessage)
        }
    }

    private fun readZipEntries(bytes: ByteArray): List<RawZipEntry> =
        QuizRepository.validatedZipEntries(bytes, countLimit = 500, assetLimit = 10 * 1024 * 1024,
            jsonLimit = 10 * 1024 * 1024, totalLimit = 50 * 1024 * 1024).map { RawZipEntry(it.key, it.value) }

    private fun looksLikeDocx(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 'P'.code.toByte() &&
            bytes[1] == 'K'.code.toByte() &&
            bytes[2] == 3.toByte() &&
            bytes[3] == 4.toByte()
    }

    internal fun originalImageExtension(bytes: ByteArray): String? = when {
        bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)) -> "png"
        bytes.size >= 3 && bytes[0] == (-1).toByte() && bytes[1] == (-40).toByte() && bytes[2] == (-1).toByte() -> "jpg"
        bytes.size >= 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP" -> "webp"
        else -> null
    }

    fun saveQuestionImage(
        dir: File,
        sourceName: String,
        order: Int,
        bytes: ByteArray
    ): QuestionImage {
        require(bytes.size in 1..10 * 1024 * 1024) { "图片文件超过上限或为空" }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0 &&
            bounds.outWidth.toLong() * bounds.outHeight <= 64_000_000L) { "图片无效或像素数超过上限" }
        val ext = requireNotNull(originalImageExtension(bytes)) { "仅支持 PNG、JPEG 和 WebP 题图" }
        val outFile = File.createTempFile("image_", ".$ext", dir)
        try {
            outFile.writeBytes(bytes)
        } catch (e: Exception) {
            outFile.delete()
            throw e
        }
        return QuestionImage(localPath = outFile.absolutePath, sourceName = sourceName, order = order,
            width = bounds.outWidth, height = bounds.outHeight, sizeBytes = bytes.size.toLong())
    }
}
