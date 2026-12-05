package com.yiqiu.shirohaquiz.importer.parser

import com.yiqiu.shirohaquiz.importer.assets.QuestionImageBinder
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor.ExtractedImportImage
import com.yiqiu.shirohaquiz.importer.model.ImportDiagnostics
import com.yiqiu.shirohaquiz.importer.model.ImportResult
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.importer.model.SourceAudit
import com.yiqiu.shirohaquiz.importer.model.SourceRow
import com.yiqiu.shirohaquiz.importer.validate.ImportValidator
import com.yiqiu.shirohaquiz.state.QuizRepository
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.UUID

/** The import page and its JVM acceptance tests use this same, read-only preview. */
internal object NativeImportPreview {
    data class Preview(val result: ImportResult, val name: String = "", val group: String = "")

    fun read(raw: String, fileName: String, answers: String? = null, images: List<ExtractedImportImage> = emptyList()): Preview {
        val text = raw.removePrefix("\uFEFF")
        require('\uFFFD' !in text && '\uFFFD' !in answers.orEmpty()) { "原文含替换字符，无法还原。请从原始文件重新导出。" }
        val ext = fileName.substringAfterLast('.').lowercase()
        val start = text.trimStart()
        val json = ext == "json" || start.startsWith("{") || Regex("""^\[\s*(?:\{|\]|null|")""").containsMatchIn(start)
        if (json) {
            require(answers == null) { "JSON 题库含独立答案字段，请使用单文件模式。" }
            return jsonPreview(text, images)
        }
        val csv = ext == "csv" || ExcelQuestionTableParser.hasCsvHeader(text.lineSequence().firstOrNull().orEmpty())
        val table = csv || (ext == "xlsx" && ExcelQuestionTableParser.hasTabHeader(text))
        if (table) {
            val rows = ExcelQuestionTableParser.importRows(text, csv)
            val preview = structured(rows, if (csv) "CSV 题库" else "Excel 题库", images, exact = csv)
            if (answers == null) return Preview(preview)
            val merged = DualFileMerger.mergeAuto(preview.questions, AnswerParser.parse(QuestionTextNormalizer.normalize(answers)))
            return Preview(preview.copy(questions = merged.questions, strategyName = "${preview.strategyName} + ${merged.name}",
                warnings = merged.warnings + ImportValidator.validate(merged.questions)))
        }
        val parsed = if (answers == null) QuizImportParser.parseStandardText(text) else QuizImportParser.parseDualText(text, answers)
        val bound = if (images.isEmpty()) parsed else QuestionImageBinder.attach(parsed, images)
        // Numbered cloze option groups are children of a single question, not dropped standalone rows.
        val ranges = if (bound.questions.any { it.type == QuestionType.CLOZE })
            ClozeQuestionParser.extract(text, answers.orEmpty()).sourceRanges else emptyList()
        val lines = text.lines()
        val blockText = if (ranges.isEmpty()) text else {
            val masked = lines.toMutableList()
            ranges.forEach { range -> range.forEach { masked[it] = "" } }
            masked.joinToString("\n")
        }
        val blocks = QuestionBlockSplitter.split(blockText)
        val seenText = mutableMapOf<Triple<String, String, List<String>>, String>()
        val byNumber = bound.questions.groupBy { it.number }.mapValues { ArrayDeque(it.value) }
        val mapped = mutableSetOf<String>()
        val rows = blocks.mapIndexed { index, block ->
            val q = byNumber[block.number]?.removeFirstOrNull()
            if (q != null) mapped += q.id
            val number = block.number.takeUnless { block.numberGenerated }.orEmpty()
            val location = "文本第 ${block.startLine} 行" + if (number.isBlank()) "（无源题号）" else "（题号 $number）"
            val end = blocks.getOrNull(index + 1)?.startLine?.minus(1) ?: lines.size
            val original = lines.subList(block.startLine - 1, end).dropLastWhile { it.isBlank() }
            val duplicate = seenText.putIfAbsent(Triple(block.category, number, original), location)
            SourceRow(location, q, if (q == null) "检测到候选题块，未能对应预览题，请核对原文" else "",
                duplicateOf = duplicate, sourceNumber = number, scope = block.category,
                original = if (q == null) original.joinToString("\n") else null)
        } + bound.questions.mapIndexedNotNull { index, q ->
            if (q.id in mapped) null else SourceRow("解析位置 ${index + 1}（${q.number.ifBlank { "无题号" }}）", q)
        }
        val audit = SourceAudit(rows, false, gaps(rows))
        return Preview(bound.copy(diagnostics = bound.diagnostics.copy(audit = audit)))
    }

    private fun jsonPreview(text: String, images: List<ExtractedImportImage>): Preview {
        val tokener = JSONTokener(text)
        val root = tokener.nextValue()
        require(tokener.nextClean() == '\u0000') { "JSON 后有额外内容，请检查文件。" }
        require((root as? JSONObject)?.optString("kind") != "shiroha_quiz_full_backup") {
            "完整学习备份请从「我的 → 数据管理 → 从本地完整备份恢复」读取。"
        }
        val bankList = (root as? JSONObject)?.optJSONArray("banks")
            ?: (root as? JSONArray)?.takeIf { arr -> (0 until arr.length()).any { arr.optJSONObject(it)?.has("questions") == true } }
        require(bankList == null || bankList.length() == 1) { "多题库 JSON 请从「我的 → 数据管理 → 导入题库」读取。" }
        val bank = bankList?.optJSONObject(0) ?: root as? JSONObject
        val items = bank?.optJSONArray("questions") ?: (root as? JSONArray)?.takeIf { bankList == null }
        require(items != null) { "JSON 需要题目数组或 questions 字段。" }
        val assets = images.associateBy { it.marker }
        val imageIds = mutableSetOf<String>()
        val seen = mutableMapOf<String, String>()
        val ids = mutableSetOf<String>()
        val rows = (0 until items.length()).map { i ->
            val item = items.optJSONObject(i)
            val number = item?.optString("number").orEmpty()
            val location = "questions[${i}]" + number.takeIf { it.isNotBlank() }?.let { "（题号 $it）" }.orEmpty()
            val problem = when {
                item == null -> "题目项不是对象"
                item.opt("question") !is String || item.optString("question").isBlank() -> "题干缺失或类型错误"
                item.has("analysis") && item.opt("analysis") !is String -> "解析字段应为文本"
                item.has("images") && item.optJSONArray("images") == null -> "图片字段应为数组"
                item.has("options") && item.optJSONArray("options") == null && item.optJSONObject("options") == null -> "选项字段应为数组或键值对象"
                listOf("answer", "answers", "correctAnswer", "correctAnswers").any { key ->
                    item.has(key) && item.opt(key) !is String && item.opt(key) !is JSONArray &&
                        !(item.opt(key) is Boolean && QuizRepository.parseQuestionType(item.optString("type")) == QuestionType.JUDGE)
                } -> "答案字段应为文本或数组"
                else -> ""
            }
            val parsed = if (item != null && problem.isEmpty()) QuizRepository.parseQuestion(item) else null
            val q = parsed?.let { if (it.id.isBlank() || !ids.add(it.id)) it.copy(id = UUID.randomUUID().toString().also(ids::add)) else it }
            val invalidImage = q?.images.orEmpty().firstNotNullOfOrNull { image ->
                val path = image.localPath
                when {
                    path in assets -> null
                    path.startsWith("data:image/", true) -> if (QuizRepository.reviewedDataImageIsReadable(path)) null else "内嵌图片损坏或超过尺寸上限"
                    path.startsWith("assets/") && com.yiqiu.shirohaquiz.util.SafeZipReader.isSafeEntryName(path) -> null
                    else -> "外部、绝对或越界图片路径，请使用 assets/ 相对引用与素材 ZIP"
                }
            }
            val resolved = q?.copy(images = q.images.mapIndexed { index, ref ->
                val asset = assets[ref.localPath]?.image
                (asset?.copy(field = ref.field, order = ref.order, sourceName = ref.sourceName.ifBlank { asset.sourceName },
                    sourceLocation = ref.sourceLocation.ifBlank { asset.sourceLocation }) ?: ref).copy(
                        id = ref.id.takeIf { it.isNotBlank() && imageIds.add(it) } ?: UUID.randomUUID().toString().also(imageIds::add),
                        sourceLocation = ref.sourceLocation.ifBlank { asset?.sourceLocation ?: "$location.images[$index]" })
            })
            val duplicate = item?.let { seen.putIfAbsent(it.toString(), location) }
            val lostImage = q != null && q.images.size != (item?.optJSONArray("images")?.length() ?: 0)
            SourceRow(location, resolved.takeUnless { lostImage || invalidImage != null }, invalidImage ?: if (lostImage) "图片引用为空或无效" else problem,
                duplicateOf = duplicate, sourceNumber = number, scope = item?.optString("category").orEmpty(),
                original = if (q == null || lostImage || invalidImage != null) items.opt(i).toString() else null)
        }
        fun name(vararg keys: String) = keys.map { bank?.optString(it).orEmpty() }.firstOrNull { it.isNotBlank() }.orEmpty()
        return Preview(structured(rows, "JSON 题库", emptyList(), true), name("name", "bankName", "title"), name("groupName", "group", "category"))
    }

    private fun structured(rows: List<SourceRow>, strategy: String, images: List<ExtractedImportImage>, exact: Boolean): ImportResult {
        val questions = rows.mapNotNull { it.question }
        val result = ImportResult(questions, strategy, ImportValidator.validate(questions), ImportDiagnostics(
            blockCount = rows.size, candidateCount = 1, answeredCount = questions.count { it.answer.isNotEmpty() },
            audit = SourceAudit(rows, exact, gaps(rows))))
        return if (images.isEmpty()) result else QuestionImageBinder.attach(result, images)
    }

    private fun gaps(rows: List<SourceRow>): List<String> {
        val gaps = mutableListOf<String>()
        for (scope in rows.groupBy { it.scope }.values) {
            val positions = sortedMapOf<Long, String>()
            for (row in scope) {
                row.sourceNumber.toLongOrNull()?.takeIf { it >= 0 }?.let { positions[it] = row.location }
            }
            positions.keys.zipWithNext().forEach { (last, next) ->
                if (next - last > 1) gaps += "${positions[next]} 所在分组的源编号缺口 ${last + 1}–${next - 1}（不计为解析漏题）"
            }
        }
        return gaps
    }
}
