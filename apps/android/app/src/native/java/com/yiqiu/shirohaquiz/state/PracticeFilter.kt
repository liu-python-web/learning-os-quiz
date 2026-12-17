package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType

// Structured imports retain source type in tags even when the renderer represents it as short answer.
internal fun Question.practiceTypeKey(): String = when {
    type == QuestionType.SHORT && tags.any {
        it.trim() in setOf("源题型:计算题", "源题型：计算题")
    } -> "CALCULATION"
    else -> type.name
}
