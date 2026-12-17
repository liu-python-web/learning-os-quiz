package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.importer.model.judgeOptionKey
import com.yiqiu.shirohaquiz.importer.model.withJudgeOptions
import java.util.Locale

internal fun parsePracticeEditKeys(raw: String, question: Question): List<String> {
    if (question.type == QuestionType.JUDGE) {
        return listOf(question.judgeOptionKey(raw.trim()) ?: raw.trim())
    }
    val keys = question.options.map { it.key.uppercase(Locale.ROOT) }.toSet()
    return raw.trim().uppercase(Locale.ROOT).split(Regex("[\\s,，、/|;；]+"))
        .filter { it.isNotEmpty() }
        .flatMap { token ->
            if (token !in keys && token.length > 1 && token.all { it in 'A'..'Z' }) {
                token.map(Char::toString)
            } else listOf(token)
        }.distinct()
}

internal fun validatePracticeQuestionEdit(original: Question, proposed: Question): String? {
    if (original.id != proposed.id || original.type != proposed.type) return "题目已变化，请退出后重新打开编辑。"
    if (proposed.question.isBlank() && original.images.none { it.field == "stem" }) return "请填写题干。"
    if (original.type == QuestionType.CLOZE) {
        if (proposed.clozeItems.isEmpty() || proposed.clozeItems.map { it.number } != original.clozeItems.map { it.number }) {
            return "请保留原有的完形填空结构。"
        }
        if (proposed.clozeItems.any { item -> item.answer.isBlank() ||
                item.options.none { it.key.equals(item.answer, ignoreCase = true) } }) {
            return "请为每一空填写有效的正确选项。"
        }
        return null
    }
    if (original.type !in listOf(QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.JUDGE)) return null
    val options = proposed.options
    val keys = options.map { it.key.uppercase(Locale.ROOT) }
    if (keys.size < 2 || keys.any(String::isBlank) || keys.distinct().size != keys.size) return "请保留至少两个不同的选项。"
    if (original.type == QuestionType.JUDGE) {
        val expected = original.withJudgeOptions().options.map { it.key.uppercase(Locale.ROOT) }
        if (keys != expected || keys.size != 2) return "判断题须保留「对」「错」两个原有选项。"
    }
    if (original.images.any { it.field.startsWith("option:") &&
            original.options.any { option -> option.key.equals(it.field.removePrefix("option:"), ignoreCase = true) } &&
            it.field.removePrefix("option:").uppercase(Locale.ROOT) !in keys }) {
        return "不能删除带原图的选项，可编辑它的文字。"
    }
    if (options.any { o -> o.text.isBlank() && original.images.none { it.field.equals("option:${o.key}", ignoreCase = true) } }) {
        return "请填写空白选项，或移除没有图片的空白选项。"
    }
    val chosen = proposed.answer.map { it.uppercase(Locale.ROOT) }
    if (chosen.isEmpty() || chosen.any { it !in keys } ||
        (original.type != QuestionType.JUDGE && chosen.any { it.length != 1 || it.single() !in 'A'..'H' }) ||
        (original.type != QuestionType.MULTIPLE && chosen.size != 1)) {
        return "请重新填写有效的正确选项。"
    }
    return null
}

/** Only editable text fields come from the form. Stable IDs and other data stay in the source. */
internal fun mergePracticeQuestionEdit(original: Question, proposed: Question): Question = original.copy(
    question = proposed.question,
    options = proposed.options,
    answer = proposed.answer,
    blankAnswers = proposed.blankAnswers,
    clozeItems = proposed.clozeItems,
    analysis = proposed.analysis,
    preserveEditedStem = true
)
