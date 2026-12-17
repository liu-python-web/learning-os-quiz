package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeQuestionEditTest {
    private val single = Question(id = "edit", type = QuestionType.SINGLE, question = "题目",
        options = listOf(Option("A", "甲"), Option("B", "乙"), Option("C", "")),
        answer = listOf("A"), images = listOf(QuestionImage(localPath = "diagram.png", field = "option:C")))
    @Test fun rejectsUnknownOrDeletedAnswersAndProtectsImageOptions() {
        for (input in listOf("B/Z", "AB", "错误", "")) {
            val proposed = single.copy(answer = parsePracticeEditKeys(input, single))
            assertNotNull(validatePracticeQuestionEdit(single, proposed))
        }
        assertNull(validatePracticeQuestionEdit(single, single.copy(answer = listOf("C"))))
        assertNotNull(validatePracticeQuestionEdit(single, single.copy(options = single.options.dropLast(1))))
        val noImages = single.copy(images = emptyList(), answer = listOf("C"))
        assertNotNull(validatePracticeQuestionEdit(noImages, noImages.copy(options = noImages.options.dropLast(1))))
    }

    @Test fun preservesImagesIdAndMetadataOutsideEditableFields() {
        val edited = mergePracticeQuestionEdit(single.copy(category = "第一章", tags = listOf("保留")),
            single.copy(question = "答案列 $ (A) ", answer = listOf("B"), images = emptyList()))
        assertEquals("edit", edited.id)
        assertEquals(single.images, edited.images)
        assertEquals("第一章", edited.category)
        assertEquals(listOf("保留"), edited.tags)
        assertTrue(edited.preserveEditedStem)
    }

    @Test fun judgmentAliasesCannotRemoveAnOption() {
        val judge = Question(id = "truefalse", type = QuestionType.JUDGE, question = "判断题", answer = listOf("A"))
        val proposed = judge.copy(options = listOf(Option("A", "对"), Option("B", "错")))
        assertEquals(listOf("B"), parsePracticeEditKeys("错", proposed))
        assertNull(validatePracticeQuestionEdit(judge, proposed))
        assertNotNull(validatePracticeQuestionEdit(judge, proposed.copy(options = proposed.options.take(1))))
    }
}
