package com.yiqiu.shirohaquiz.knowledge

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

data class KnowledgePoint(val subject: String, val chapter: String, val title: String, val note: String) {
    internal val key: List<String> get() = listOf(subject, chapter, title).map {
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
                put(JSONObject().put("subject", it.subject).put("chapter", it.chapter)
                    .put("title", it.title).put("note", it.note))
            }
        }).toString()

    internal fun decode(text: String): List<KnowledgePoint> {
        val rows = JSONObject(text).getJSONArray("points")
        return List(rows.length()) { requireNotNull(row(rows.getJSONObject(it))) }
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
        if (next.isNotEmpty()) check(prefs.edit().putString("points", KnowledgeFormat.encode(old + next)).commit())
        next.size
    }

    companion object {
        private object Lock
    }
}
