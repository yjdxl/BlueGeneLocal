package com.zhangtian1e.bluegenelocal

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zhangtian1e.bluegenelocal.data.local.BankEntity
import com.zhangtian1e.bluegenelocal.data.local.QuestionEntity
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import com.zhangtian1e.bluegenelocal.ui.quiz.QuizViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PracticeRestoreTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application

    private suspend fun prepareBank(): Pair<String, BankRepository> {
        val key = "restore-test-${System.nanoTime()}"
        val repo = BankRepository(app)
        repo.deleteBank(key)
        val db = com.zhangtian1e.bluegenelocal.data.local.AppDatabase.get(app)
        db.bankDao().upsert(BankEntity(key, "恢复测试", "", 1, "", 3, 0))
        db.questionDao().insertAll((0 until 3).map { i ->
            QuestionEntity(
                bankKey = key, qid = "q${i + 1}", seq = i, type = "SINGLE",
                stem = "测试题${i + 1}", optionsJson = "[\"甲\",\"乙\"]",
                answerJson = "[\"B\"]", analysis = "",
            )
        })
        return key to repo
    }

    private fun viewModel(key: String, mode: String, source: String = "all") = QuizViewModel(app, SavedStateHandle(mapOf(
        "bankKey" to key, "mode" to mode, "source" to source,
        "count" to "-1", "order" to "seq", "limit" to "0",
    )))

    @Test
    fun practiceRestoresLatestAnswerJudgementAndSheetStatus() = runBlocking {
        val (key, repo) = prepareBank()
        repo.recordAnswer(key, "q1", "practice", false, listOf("A"))
        delay(5)
        repo.recordAnswer(key, "q1", "practice", true, listOf("B"))
        repo.recordAnswer(key, "q2", "practice", false, listOf("A"))

        val vm = viewModel(key, "practice")
        withTimeout(5000) { while (vm.state.loading) delay(25) }

        assertEquals(listOf("B"), vm.state.selected["q1"])
        assertEquals(true, vm.state.results["q1"])
        assertEquals(false, vm.state.results["q2"])
        assertTrue("q3" !in vm.state.judged)
        assertEquals(2, vm.sheetStatus(vm.state.questions[0]))
        assertEquals(3, vm.sheetStatus(vm.state.questions[1]))
        assertEquals(0, vm.sheetStatus(vm.state.questions[2]))
        repo.deleteBank(key)
    }

    @Test
    fun wrongPracticeStartsFreshAfterExitingWrongAnswer() = runBlocking {
        val (key, repo) = prepareBank()
        repo.recordAnswer(key, "q1", "wrong", false, listOf("A"))

        val vm = viewModel(key, "practice", "wrong")
        withTimeout(5000) { while (vm.state.loading) delay(25) }

        assertEquals(1, vm.state.questions.size)
        assertTrue(vm.state.selected.isEmpty())
        assertTrue(vm.state.judged.isEmpty())
        assertTrue(vm.state.results.isEmpty())
        assertEquals(0, vm.sheetStatus(vm.state.questions[0]))

        // 再次进入后必须能重新选择并判题，而不是沿用上一轮的错误答案。
        vm.selectOption("A")
        assertEquals(listOf("A"), vm.state.selected["q1"])
        assertTrue("q1" in vm.state.judged)
        assertEquals(false, vm.state.results["q1"])
        repo.deleteBank(key)
    }

    @Test
    fun examStartsFreshInsteadOfRestoringPractice() = runBlocking {
        val (key, repo) = prepareBank()
        repo.recordAnswer(key, "q1", "practice", true, listOf("B"))

        val vm = viewModel(key, "exam")
        withTimeout(5000) { while (vm.state.loading) delay(25) }

        assertTrue(vm.state.selected.isEmpty())
        assertTrue(vm.state.judged.isEmpty())
        assertTrue(vm.state.results.isEmpty())
        repo.deleteBank(key)
    }
}
