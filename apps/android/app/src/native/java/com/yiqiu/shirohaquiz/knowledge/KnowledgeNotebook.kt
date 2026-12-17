package com.yiqiu.shirohaquiz.knowledge

import android.content.Context
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.state.DEFAULT_BANK_GROUP_NAME
import com.yiqiu.shirohaquiz.state.QuizBank
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

/** Never infer a question link from a number, chapter or text search. */
data class PracticeSource(
    val bankId: String, val questionId: String, val bankName: String,
    val group: String, val number: String, val stemPreview: String
) {
    fun resolve(banks: List<QuizBank>): Question? {
        if (bankId.isBlank() || questionId.isBlank()) return null
        return banks.singleOrNull { it.id == bankId }?.questions?.singleOrNull { it.id == questionId }
    }
    val identity get() = bankId to questionId
    val label: String get() = listOf(group, bankName, number.takeIf { it.isNotBlank() }?.let { "题号 $it" })
        .filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
}

private fun legacyId(fields: List<String>): String =
    UUID.nameUUIDFromBytes(fields.joinToString("") { "${it.length}:$it" }.toByteArray()).toString()

data class KnowledgePoint(
    val subject: String, val chapter: String, val title: String, val note: String,
    val source: PracticeSource? = null,
    val extraSources: List<PracticeSource> = emptyList(),
    val tags: List<String> = emptyList(), val origin: String = "",
    val favorite: Boolean = false, val isAi: Boolean = false,
    val bankId: String = source?.bankId.orEmpty(),
    // Legacy records have no id or timestamp. Stable IDs support editing before the first write.
    val id: String = legacyId(listOf(subject, chapter, title, note, source?.bankId.orEmpty(),
        source?.questionId.orEmpty(), source?.stemPreview.orEmpty())),
    val createdAt: Long = 0L, val updatedAt: Long = 0L
) {
    val sources get() = listOfNotNull(source) + extraSources
    fun linkedTo(bankId: String, questionId: String): Boolean =
        bankId.isNotBlank() && questionId.isNotBlank() &&
            sources.any { it.bankId == bankId && it.questionId == questionId }
    fun withLinks(links: List<PracticeSource>): KnowledgePoint {
        val distinct = links.distinctBy { it.identity }
        return copy(source = distinct.firstOrNull(), extraSources = distinct.drop(1))
    }
    // Schema 1 AI suggestions historically deduplicate by normalized subject/chapter/title.
    internal val key: List<String> get() = if (source != null) {
        listOf("practice", source.bankId, source.questionId, note,
            if (source.questionId.isBlank() || source.bankId.isBlank()) source.stemPreview else "")
    } else listOf(subject, chapter, title).map {
        Normalizer.normalize(it, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
    }

    internal fun duplicateOf(other: KnowledgePoint): Boolean {
        if (id == other.id) return true
        if (note.trim() != other.note.trim()) return false
        if (source == null && other.source == null) return key == other.key && bankId == other.bankId
        return sources.any { other.linkedTo(it.bankId, it.questionId) }
    }

    fun matches(term: String): Boolean = term.isBlank() ||
        (listOf(title, subject, chapter, origin, note) + tags + sources.map { it.label }).any {
            it.contains(term.trim(), ignoreCase = true)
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
    const val MaxNote = 120_000
    const val MaxFileBytes = 16 * 1024 * 1024
    const val MaxPoints = 2000
    const val Prompt = """根据我提供的当天刷题统计，总结值得补习的知识点。不编造错题或掌握程度。只输出 JSON 对象 {"schema":1,"points":[{"subject":"学科","chapter":"章节","title":"知识点","note":"易错原因和独立练习建议"}]}。最多 100 条，不要包含账号、密钥或其它隐私信息。"""

    private fun labelValid(s: String): Boolean =
        s.isNotBlank() && s.length <= 80 && s.none(Char::isISOControl)

    fun point(subject: String, chapter: String, title: String, note: String): KnowledgePoint? {
        val names = listOf(subject, chapter, title).map(String::trim)
        if (!names.all(::labelValid) || note.length > 2000) return null
        val now = System.currentTimeMillis()
        return KnowledgePoint(names[0], names[1], names[2], note.trim(),
            id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now)
    }

    private fun caption(value: String, length: Int = 80): String =
        value.take(length + 4).map { if (it.isISOControl()) ' ' else it }.joinToString("").trim()
            .take(length).dropLastWhile { it.isHighSurrogate() }.trimEnd()

    // Rendering may reuse the app title as the first heading. Do not mutate the
    // note itself: Markdown export, editing and portable backup retain all source.
    private val openingHeading = Regex("""\A(?:[ \t]*\r?\n)* {0,3}#[ \t]+([^\r\n]+)(?:\r?\n|\z)""")

    fun readingBody(title: String, markdown: String): String {
        val first = openingHeading.find(markdown) ?: return markdown
        val heading = first.groupValues[1].trim().replace(Regex("[ \\t]+#+$"), "").trimEnd()
        if (heading != title) return markdown
        return markdown.substring(first.range.last + 1).trimStart('\r', '\n')
    }

    fun suggestedTitle(input: String): String = caption(
        input.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().trimStart(' ', '#', '*', '>'), 42)

    fun source(bank: QuizBank?, question: Question): PracticeSource {
        val group = caption(bank?.groupName.orEmpty()).takeUnless { it == DEFAULT_BANK_GROUP_NAME }.orEmpty()
        val name = caption(bank?.name.orEmpty()).ifBlank { "未关联题库" }
        return PracticeSource(bank?.id.orEmpty(), question.id, name, group,
            caption(question.number), caption(question.question, 160))
    }

    fun fromPractice(bank: QuizBank?, question: Question, input: String): KnowledgePoint? {
        val note = input.trim()
        if (note.isBlank() || input.length > 2000) return null
        val source = source(bank, question)
        val subject = caption(question.subject).ifBlank { source.group.ifBlank { source.bankName } }
        val chapter = caption(question.category).ifBlank { "未分类" }
        val title = suggestedTitle(note).ifBlank { "本题笔记" }
        return point(subject, chapter, title, note)?.copy(source = source, bankId = source.bankId)
    }

    fun draft(bank: QuizBank?, question: Question?, body: String, ai: Boolean): KnowledgePoint {
        val from = question?.let { source(bank, it) }
        val now = System.currentTimeMillis()
        return KnowledgePoint(caption(question?.subject.orEmpty()).ifBlank {
            from?.group.orEmpty().ifBlank { from?.bankName.orEmpty() }
        }, caption(question?.category.orEmpty()), suggestedTitle(body), body, source = from,
            isAi = ai, id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now)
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


    fun validate(point: KnowledgePoint) {
        require(listOf(point.subject, point.chapter, point.title).all(::labelValid))
        require(point.note.length <= MaxNote && point.note.none { it == '\u0000' })
        require(point.tags.size <= 20 && point.tags.all(::labelValid))
        require(point.origin.isEmpty() || labelValid(point.origin))
        require(point.id.length <= 64 && UUID.fromString(point.id).toString() == point.id)
        require(point.createdAt >= 0 && point.updatedAt >= 0)
        require(point.sources.distinctBy { it.identity }.size == point.sources.size)
        require(point.extraSources.isEmpty() || point.source != null)
    }

    private fun refJson(s: PracticeSource): JSONObject = JSONObject()
        .put("bankId", s.bankId).put("questionId", s.questionId).put("bankName", s.bankName)
        .put("group", s.group).put("number", s.number).put("stemPreview", s.stemPreview)

    private fun readRef(ref: JSONObject) = PracticeSource(ref.getString("bankId"),
        ref.getString("questionId"), ref.getString("bankName"), ref.getString("group"),
        ref.getString("number"), ref.getString("stemPreview"))

    /** Retain the schema-1 public suggestion path (never trust foreign source/ID metadata there).
     *  The local storage extension is opt-in for the separate full backup/restore path. */
    fun encode(points: List<KnowledgePoint>): String = JSONObject().put("schema", 1)
        .put("notebook", 2).put("points", JSONArray().apply {
            points.forEach { p ->
                validate(p)
                val item = JSONObject().put("subject", p.subject).put("chapter", p.chapter)
                    .put("title", p.title).put("note", p.note).put("id", p.id)
                    .put("createdAt", p.createdAt).put("updatedAt", p.updatedAt)
                    .put("favorite", p.favorite).put("isAi", p.isAi).put("origin", p.origin)
                    .put("tags", JSONArray(p.tags)).put("bankId", p.bankId)
                    .put("extraSources", JSONArray(p.extraSources.map(::refJson)))
                p.source?.let { item.put("source", refJson(it)) }
                put(item)
            }
        }).toString()

    internal fun decode(text: String): List<KnowledgePoint> {
        val root = JSONObject(text)
        require(root.getInt("schema") == 1)
        val modern = root.has("notebook")
        if (modern) require(root.getInt("notebook") == 2)
        val rows = root.getJSONArray("points")
        require(rows.length() <= MaxPoints)
        val ids = mutableSetOf<String>()
        return List(rows.length()) {
            val item = rows.getJSONObject(it)
            val source = if (item.has("source")) readRef(item.getJSONObject("source")) else null
            val base = KnowledgePoint(item.getString("subject"), item.getString("chapter"),
                item.getString("title"), item.getString("note"), source)
            val result = if (!modern) base else {
                val extra = item.getJSONArray("extraSources")
                val tags = item.getJSONArray("tags")
                require(tags.length() <= 20)
                base.copy(id = item.getString("id"), bankId = item.getString("bankId"),
                    tags = List(tags.length()) { i -> tags.getString(i) },
                    extraSources = List(extra.length()) { i -> readRef(extra.getJSONObject(i)) },
                    origin = item.getString("origin"), favorite = item.getBoolean("favorite"),
                    isAi = item.getBoolean("isAi"), createdAt = item.getLong("createdAt"),
                    updatedAt = item.getLong("updatedAt"))
            }
            require(ids.add(result.id))
            validate(result)
            result
        }
    }

    fun backupPreview(text: String, existing: List<KnowledgePoint>): KnowledgePreview {
        require(text.toByteArray().size <= MaxFileBytes)
        require(JSONObject(text).getInt("notebook") == 2)
        val old = existing.associateBy { it.id }
        val additions = mutableListOf<KnowledgePoint>()
        var conflicts = 0
        var duplicates = 0
        decode(text).forEach { point ->
            val before = old[point.id]
            when {
                before != null && before != point -> conflicts++
                before != null || existing.any(point::duplicateOf) || additions.any(point::duplicateOf) -> duplicates++
                else -> additions.add(point)
            }
        }
        return KnowledgePreview(additions, duplicates, conflicts)
    }
}

class KnowledgeConflict : IllegalStateException()
class KnowledgeDuplicate : IllegalStateException()

class KnowledgeNotebook(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("learning_os_knowledge_v1", Context.MODE_PRIVATE)

    fun read(): List<KnowledgePoint> = synchronized(Lock) {
        prefs.getString("points", null)?.let(KnowledgeFormat::decode).orEmpty()
    }

    /** The revision and rows are captured under the same lock, including during writes. */
    fun readSnapshot(): Pair<Long, List<KnowledgePoint>> = synchronized(Lock) {
        changes.value to read()
    }

    private fun write(points: List<KnowledgePoint>) {
        require(points.size <= KnowledgeFormat.MaxPoints)
        val previous = prefs.getString("points", null)
        val encoded = KnowledgeFormat.encode(points)
        require(encoded.toByteArray().size <= KnowledgeFormat.MaxFileBytes)
        if (!prefs.edit().putString("points", encoded).commit()) {
            // SharedPreferences updates its in-memory map before a failed disk commit.
            prefs.edit().putString("points", previous).commit()
            error("本机笔记未能写入")
        }
        changes.value += 1
    }

    // Called only by the confirmed local full-restore transaction, after journal creation.
    internal fun backupStorageValue(): String? = synchronized(Lock) {
        prefs.getString("points", null)
    }

    internal fun replaceBackupStorageValue(encoded: String?): Boolean = synchronized(Lock) {
        if (encoded != null) {
            require(encoded.toByteArray(Charsets.UTF_8).size <= KnowledgeFormat.MaxFileBytes)
            KnowledgeFormat.decode(encoded)
        }
        val previous = prefs.getString("points", null)
        val editor = prefs.edit()
        if (encoded == null) editor.remove("points") else editor.putString("points", encoded)
        if (!editor.commit()) {
            val rollback = prefs.edit()
            if (previous == null) rollback.remove("points") else rollback.putString("points", previous)
            rollback.commit()
            return@synchronized false
        }
        changes.value += 1
        true
    }

    /** Historical AI suggestions use normalized subject/section/title keys. */
    fun add(points: List<KnowledgePoint>): Int = synchronized(Lock) {
        val old = read()
        val keys = old.mapTo(mutableSetOf()) { it.key }
        val ids = old.mapTo(mutableSetOf()) { it.id }
        val next = points.filter { ids.add(it.id) && keys.add(it.key) }
        if (next.isNotEmpty()) write(old + next)
        next.size
    }

    /** Compare before writing; never silently overwrite another editor or resurrect a deletion. */
    fun save(before: KnowledgePoint?, value: KnowledgePoint): KnowledgePoint = synchronized(Lock) {
        val all = read().toMutableList()
        val index = all.indexOfFirst { it.id == value.id }
        if (before == null && index >= 0) throw KnowledgeDuplicate()
        if (before != null && (index < 0 || all[index] != before)) throw KnowledgeConflict()
        if (before != null && before == value) return@synchronized before
        val now = System.currentTimeMillis()
        val next = value.copy(updatedAt = now, createdAt = before?.createdAt ?: now)
        if (all.any { it.id != next.id && it.duplicateOf(next) }) throw KnowledgeDuplicate()
        if (before == null) all.add(next) else all[index] = next
        write(all)
        next
    }

    fun delete(before: KnowledgePoint) = synchronized(Lock) {
        val all = read().toMutableList()
        if (!all.remove(before)) throw KnowledgeConflict()
        write(all)
    }

    fun restore(additions: List<KnowledgePoint>): Int = synchronized(Lock) {
        val all = read().toMutableList()
        val initial = all.size
        additions.forEach { p -> if (all.none(p::duplicateOf)) all.add(p) }
        if (all.size > initial) write(all)
        all.size - initial
    }

    companion object {
        private object Lock
        private val changes = MutableStateFlow(0L)
        val revision: StateFlow<Long> get() = changes
    }
}
