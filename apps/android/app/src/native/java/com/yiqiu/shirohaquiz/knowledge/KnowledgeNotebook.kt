package com.yiqiu.shirohaquiz.knowledge

import android.content.Context
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.state.DEFAULT_BANK_GROUP_NAME
import com.yiqiu.shirohaquiz.state.QuizBank
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

/** Only local practice can attach a source. Never infer a link from a number or search text. */
data class PracticeSource(
    val bankId: String, val questionId: String, val bankName: String,
    val group: String, val number: String, val stemPreview: String
) {
    fun resolve(banks: List<QuizBank>): Question? {
        if (bankId.isBlank() || questionId.isBlank()) return null
        return banks.singleOrNull { it.id == bankId }?.questions?.singleOrNull { it.id == questionId }
    }

    val label: String get() = listOf(group, bankName, number.takeIf { it.isNotBlank() }?.let { "题号 $it" })
        .filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
}

data class KnowledgePoint(
    val subject: String, val chapter: String, val title: String, val note: String,
    val source: PracticeSource? = null
) {
    internal val key: List<String> get() = if (source != null) {
        // Preserve different insights (including case-sensitive formulae) on the same question.
        listOf("practice", source.bankId, source.questionId, note,
            if (source.questionId.isBlank() || source.bankId.isBlank()) source.stemPreview else "")
    } else listOf(subject, chapter, title).map {
        Normalizer.normalize(it, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
    }
}

data class KnowledgePreview(
    val additions: List<KnowledgePoint>,
    val duplicates: Int,
    val invalid: Int,
    val error: String? = null
)

object KnowledgeFormat {
    const val MaxInput = 64_000
    const val MaxRows = 100
    const val Prompt = """根据我提供的当天刷题统计，总结值得补习的知识点。不编造错题或掌握程度。只输出 JSON 对象 {"schema":1,"points":[{"subject":"学科","chapter":"章节","title":"知识点","note":"易错原因和独立练习建议"}]}。最多 100 条，不要包含账号、密钥或其它隐私信息。"""

    fun point(subject: String, chapter: String, title: String, note: String): KnowledgePoint? {
        val names = listOf(subject, chapter, title).map(String::trim)
        if (names.any { it.isEmpty() || it.length > 80 || it.any(Char::isISOControl) } || note.length > 2000) return null
        return KnowledgePoint(names[0], names[1], names[2], note.trim())
    }

    private fun caption(value: String, length: Int = 80): String =
        value.map { if (it.isISOControl()) ' ' else it }.joinToString("").trim()
            .take(length).dropLastWhile { it.isHighSurrogate() }.trimEnd()

    fun fromPractice(bank: QuizBank?, question: Question, input: String): KnowledgePoint? {
        val note = input.trim()
        if (note.isBlank() || input.length > 2000) return null
        val group = caption(bank?.groupName.orEmpty()).takeUnless { it == DEFAULT_BANK_GROUP_NAME }.orEmpty()
        val bankName = caption(bank?.name.orEmpty()).ifBlank { "未关联题库" }
        val subject = caption(question.subject).ifBlank { group.ifBlank { bankName } }
        val chapter = caption(question.category).ifBlank { "未分类" }
        val title = caption(note.lineSequence().first(), 42).ifBlank { "本题笔记" }
        val source = PracticeSource(bank?.id.orEmpty(), question.id, bankName, group,
            caption(question.number), caption(question.question.take(300), 160))
        return point(subject, chapter, title, note)?.copy(source = source)
    }

    private fun row(o: JSONObject): KnowledgePoint? {
        val subject = o.opt("subject") as? String ?: return null
        val chapter = o.opt("chapter") as? String ?: return null
        val title = o.opt("title") as? String ?: return null
        val note = o.opt("note") as? String ?: return null
        return point(subject, chapter, title, note)
    }

    fun preview(text: String, existing: List<KnowledgePoint>): KnowledgePreview {
        if (text.length > MaxInput) return KnowledgePreview(emptyList(), 0, 0, "文本超过长度上限")
        val source = text.trim().let {
            if (it.startsWith("```json\n") && it.endsWith("```")) it.substring(8, it.length - 3).trim()
            else if (it.startsWith("```\n") && it.endsWith("```")) it.substring(4, it.length - 3).trim()
            else it
        }
        val root = runCatching { JSONObject(source) }.getOrNull()
        val rows = root?.optJSONArray("points")
        if (root?.opt("schema") != 1 || rows == null) return KnowledgePreview(emptyList(), 0, 0, "需要 schema 为 1 的知识点 JSON")
        if (rows.length() > MaxRows) return KnowledgePreview(emptyList(), 0, 0, "每次最多导入 100 条")
        val keys = existing.mapTo(mutableSetOf()) { it.key }
        val additions = mutableListOf<KnowledgePoint>()
        var duplicates = 0
        var invalid = 0
        for (i in 0 until rows.length()) {
            val item = rows.optJSONObject(i)?.let(::row)
            if (item == null) invalid++
            else if (!keys.add(item.key)) duplicates++
            else additions.add(item)
        }
        return KnowledgePreview(additions, duplicates, invalid)
    }

    fun encode(points: List<KnowledgePoint>): String = JSONObject().put("schema", 1)
        .put("points", JSONArray().apply {
            points.forEach {
                val item = JSONObject().put("subject", it.subject).put("chapter", it.chapter)
                    .put("title", it.title).put("note", it.note)
                it.source?.let { source ->
                    item.put("source", JSONObject().put("bankId", source.bankId)
                        .put("questionId", source.questionId).put("bankName", source.bankName)
                        .put("group", source.group).put("number", source.number)
                        .put("stemPreview", source.stemPreview))
                }
                put(item)
            }
        }).toString()

    internal fun decode(text: String): List<KnowledgePoint> {
        val rows = JSONObject(text).getJSONArray("points")
        return List(rows.length()) {
            val item = rows.getJSONObject(it)
            val source = item.optJSONObject("source")?.let { ref ->
                PracticeSource(ref.getString("bankId"), ref.getString("questionId"),
                    ref.getString("bankName"), ref.getString("group"), ref.getString("number"),
                    ref.getString("stemPreview"))
            }
            requireNotNull(row(item)).copy(source = source)
        }
    }
}

class KnowledgeNotebook(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("learning_os_knowledge_v1", Context.MODE_PRIVATE)

    fun read(): List<KnowledgePoint> = prefs.getString("points", null)?.let(KnowledgeFormat::decode).orEmpty()

    /** Load again before a write; conflicting drafts never replace existing notes. */
    fun add(points: List<KnowledgePoint>): Int = synchronized(Lock) {
        val old = read()
        val keys = old.mapTo(mutableSetOf()) { it.key }
        val next = points.filter { keys.add(it.key) }
        require(old.size + next.size <= 2000) { "知识点已达 2000 条上限" }
        if (next.isNotEmpty()) {
            val previous = prefs.getString("points", null)
            if (!prefs.edit().putString("points", KnowledgeFormat.encode(old + next)).commit()) {
                // SharedPreferences can update its in-memory map before a failed disk commit.
                prefs.edit().putString("points", previous).commit()
                error("本机笔记未能写入")
            }
        }
        next.size
    }

    companion object {
        private object Lock
    }
}
