package com.yiqiu.shirohaquiz.ui.screens

import com.yiqiu.shirohaquiz.importer.model.ImportResult
import com.yiqiu.shirohaquiz.importer.model.WarningLevel
import com.yiqiu.shirohaquiz.state.QuizRepository
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream

/** A user-requested repair document for this preview, independent of diagnostics and backup. */
internal fun writeImportReport(output: OutputStream, result: ImportResult?, failure: String?) {
    val records = JSONArray()
    val audit = result?.diagnostics?.audit
    audit?.rows?.filter { it.question == null && !it.skipped }?.forEach { row ->
        records.put(JSONObject().put("location", row.location).put("number", row.sourceNumber)
            .put("reason", row.problem).put("original", row.original))
    }
    val byId = audit?.rows.orEmpty().associateBy { it.question?.id }
    result?.questions?.forEachIndexed { i, question ->
        val row = byId[question.id]
        val warnings = warningsForQuestion(question, result.warnings).filter { it.level != WarningLevel.NORMAL }
        if (hasReviewAnomaly(question, warnings) || row?.duplicateOf != null) {
            val reasons = warnings.map { displayImportWarningMessage(it.message) }.toMutableList()
            row?.duplicateOf?.let { reasons += "与 $it 重复" }
            if (reasons.isEmpty()) reasons += "请核对答案或选项"
            records.put(JSONObject().put("location", row?.location ?: "预览位置 ${i + 1}")
                .put("number", question.number).put("reasons", JSONArray(reasons))
                .put("questionFields", QuizRepository.reviewedQuestionFields(question)))
        }
    }
    val report = JSONObject().put("format", "learning-os-import-issues-v1")
        .put("records", records).put("gaps", JSONArray(audit?.gaps.orEmpty()))
        .put("skipped", audit?.skipped ?: 0)
        .put("sourceWarnings", JSONArray(result?.warnings.orEmpty().filter { it.questionNumber == null }.map { it.message }))
    if (failure != null || (result?.questions.isNullOrEmpty() && records.length() == 0)) {
        report.put("structureError", failure ?: "未识别到题目").put("recovery", "无法确定可恢复的题目边界，请核对原始文件。")
    }
    output.write(report.toString(2).toByteArray(Charsets.UTF_8))
}
