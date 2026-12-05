package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import org.json.JSONArray
import org.json.JSONObject

internal const val QUESTION_REVISION_MAX_BYTES = 2 * 1024 * 1024

internal enum class RevisionField(val key: String, val label: String) {
    QUESTION("question", "题干"),
    ANALYSIS("analysis", "解析");

    fun read(question: Question): String = when (this) {
        QUESTION -> question.question
        ANALYSIS -> question.analysis
    }
}

internal data class QuestionRevision(
    val bankId: String,
    val questionId: String,
    val expected: Map<RevisionField, String>,
    val fields: Map<RevisionField, String>
) {
    fun replaceIn(question: Question): Question = question.copy(
        question = fields[RevisionField.QUESTION] ?: question.question,
        analysis = fields[RevisionField.ANALYSIS] ?: question.analysis
    )
}

internal data class RevisionRow(
    val change: QuestionRevision,
    val bankName: String,
    val number: String,
    val current: Map<RevisionField, String>,
    val conflict: String? = null
) {
    val pendingFields: Set<RevisionField>
        get() = change.fields.keys.filterTo(mutableSetOf()) { current[it] != change.fields[it] }
}

internal data class RevisionPreview(val rows: List<RevisionRow>) {
    val conflicts get() = rows.count { it.conflict != null }
    val pending get() = rows.count { it.conflict == null && it.pendingFields.isNotEmpty() }
    val skipped get() = rows.size - pending - conflicts
}

internal fun parseQuestionRevisions(root: Any): List<QuestionRevision> {
    require(root is JSONObject && root.keys().asSequence().toSet() == setOf("format", "version", "changes") &&
        root.opt("format") == "learning-os-quiz-changes" && root.opt("version") == 1) {
        "需要 learning-os-quiz-changes 第 1 版 JSON。"
    }
    val changes = root.optJSONArray("changes")
    require(changes is JSONArray && changes.length() in 1..1000) { "每份修订需包含 1 至 1000 条记录。" }
    val targets = mutableSetOf<Pair<String, String>>()
    return (0 until changes.length()).map { index ->
        val row = changes.optJSONObject(index) ?: throw IllegalArgumentException("修订记录必须是对象。")
        require(row.keys().asSequence().toSet() == setOf("op", "bankId", "questionId", "expected", "fields") &&
            row.opt("op") == "replace_fields") { "修订只接受 replace_fields 和已定义的字段。" }
        val bankId = row.opt("bankId") as? String
        val questionId = row.opt("questionId") as? String
        require(!bankId.isNullOrBlank() && !questionId.isNullOrBlank() && targets.add(bankId to questionId)) {
            "题库与题目 ID 必须有效，同一题只能出现一次。"
        }
        fun readFields(name: String): Map<RevisionField, String> {
            val obj = row.optJSONObject(name) ?: throw IllegalArgumentException("expected 与 fields 必须是对象。")
            val allowed = RevisionField.entries.associateBy(RevisionField::key)
            require(obj.length() > 0 && obj.keys().asSequence().all(allowed::containsKey)) { "只允许修改题干或解析。" }
            return obj.keys().asSequence().associate { key ->
                val value = obj.opt(key)
                require(value is String && value.length <= 32_000 && '\u0000' !in value &&
                    Charsets.UTF_8.newEncoder().canEncode(value)) { "字段必须是有效文本，长度上限为 32000。" }
                allowed.getValue(key) to value
            }
        }
        val expected = readFields("expected")
        val fields = readFields("fields")
        require(fields.keys == expected.keys) { "expected 与 fields 必须列出相同字段。" }
        require(fields[RevisionField.QUESTION]?.isBlank() != true) { "题干不能留空。" }
        QuestionRevision(bankId, questionId, expected, fields)
    }
}
