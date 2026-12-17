package com.yiqiu.shirohaquiz.importer.model

import java.util.UUID

data class Question(
    val id: String = UUID.randomUUID().toString(),
    val number: String = "",
    val type: QuestionType,
    val question: String,
    val options: List<Option> = emptyList(),
    val answer: List<String> = emptyList(),
    val blankAnswers: List<List<String>> = emptyList(),
    val clozeItems: List<ClozeItem> = emptyList(),
    val analysis: String = "",
    val category: String = "",
    val images: List<QuestionImage> = emptyList(),
    val score: Double? = null,
    val subject: String = "",
    val grade: String = "",
    val difficulty: String = "",
    val knowledgePoints: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val source: String = "",
    val sourceFileId: String = "",
    val version: Int = 1,
    val reviewStatus: String = "approved",
    val aiConfidence: Double? = null,
    val warnings: List<String> = emptyList(),
    val inkStrokes: List<InkStroke> = emptyList(),
    val preserveEditedStem: Boolean = false
)

/** 每个完形填空空位拥有独立的选项、答案和可选解析。 */
data class ClozeItem(
    val number: Int,
    val options: List<Option>,
    val answer: String = "",
    val analysis: String = ""
)

data class Option(
    val key: String,
    val text: String
)

data class QuestionImage(
    val id: String = UUID.randomUUID().toString(),
    val localPath: String,
    val sourceName: String = "",
    val order: Int = 0,
    val width: Int? = null,
    val height: Int? = null,
    val sizeBytes: Long = 0L,
    val field: String = "stem",
    val sourceLocation: String = ""
) {
    val fieldLabel get() = when (field) {
        "stem" -> "题干"
        "answer" -> "答案"
        "analysis" -> "解析"
        else -> if (field.startsWith("option:")) "选项 " + field.removePrefix("option:") else "待核对"
    }
}

fun Question.imagesAt(field: String) = images.filter { it.field == field }.sortedBy { it.order }

fun Question.imageFields() = listOf("stem") + options.map { "option:" + it.key } + listOf("answer", "analysis")

private val defaultJudgeOptions = listOf(Option("A", "对"), Option("B", "错"))

internal fun Question.withJudgeOptions(): Question =
    if (type == QuestionType.JUDGE && options.isEmpty()) copy(options = defaultJudgeOptions) else this

internal fun judgeAnswerKey(answer: String): String? = when (answer.trim().uppercase()) {
    "A", "正确", "对", "是", "√", "✓", "✔", "☑", "TRUE", "T" -> "A"
    "B", "错误", "错", "否", "×", "✗", "✖", "X", "FALSE", "F" -> "B"
    else -> null
}

internal fun Question.judgeOptionKey(answer: String): String? {
    val choices = withJudgeOptions().options
    choices.firstOrNull { it.key.equals(answer.trim(), ignoreCase = true) }?.let { return it.key }
    val key = judgeAnswerKey(answer) ?: return null
    return choices.singleOrNull { judgeAnswerKey(it.key) == key }?.key
}

enum class QuestionType {
    SINGLE,
    MULTIPLE,
    JUDGE,
    CLOZE,
    BLANK,
    SHORT
}

data class ImportResult(
    val questions: List<Question>,
    val strategyName: String,
    val warnings: List<ImportWarning>,
    val diagnostics: ImportDiagnostics
)

data class ImportWarning(
    val level: WarningLevel,
    val questionNumber: String? = null,
    val message: String
)

enum class WarningLevel {
    NORMAL,
    WARNING,
    ERROR
}

data class ImportDiagnostics(
    val normalizedLength: Int = 0,
    val blockCount: Int = 0,
    val answeredCount: Int = 0,
    val candidateCount: Int = 0,
    val notes: List<String> = emptyList(),
    val audit: SourceAudit? = null
)

data class SourceRow(
    val location: String,
    val question: Question? = null,
    val problem: String = "",
    val skipped: Boolean = false,
    val duplicateOf: String? = null,
    val sourceNumber: String = question?.number.orEmpty(),
    val scope: String = question?.category.orEmpty(),
    val original: String? = null
)

data class SourceAudit(val rows: List<SourceRow>, val exact: Boolean, val gaps: List<String>) {
    val failed = rows.count { it.question == null && !it.skipped }
    val skipped = rows.count { it.skipped }
    val duplicates = rows.count { it.duplicateOf != null }
    val recognized = rows.size - skipped
}
