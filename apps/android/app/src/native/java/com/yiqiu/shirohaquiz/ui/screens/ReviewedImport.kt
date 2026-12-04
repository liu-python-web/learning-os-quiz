package com.yiqiu.shirohaquiz.ui.screens

import android.content.Context
import com.yiqiu.shirohaquiz.importer.model.ImportResult
import com.yiqiu.shirohaquiz.importer.model.WarningLevel
import com.yiqiu.shirohaquiz.importer.validate.ImportValidator
import com.yiqiu.shirohaquiz.state.QuizRepository

internal data class ReviewedImport(val name: String, val group: String, val targetId: String?, val preview: ImportResult) {
    fun confirm(context: Context) {
        require((preview.diagnostics.audit?.failed ?: 0) == 0) { "请先修正未成功解析的源记录，再重新解析。" }
        require(ImportValidator.validate(preview.questions).none { it.level == WarningLevel.ERROR }) { "请先修正题目硬错误。" }
        require(preview.questions.flatMap { it.images }.all {
            it.localPath.startsWith("data:image/", true) || java.io.File(it.localPath).isFile
        }) { "有图片文件缺失，请补齐素材重新导入或在核对题图中移除缺失引用。" }
        QuizRepository.saveReviewedBank(context, name, group, targetId, preview.questions)
    }
}
