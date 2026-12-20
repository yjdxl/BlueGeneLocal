package com.zhangtian1e.bluegenelocal

import android.app.Application
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zhangtian1e.bluegenelocal.data.local.AppDatabase
import com.zhangtian1e.bluegenelocal.data.local.BankEntity
import com.zhangtian1e.bluegenelocal.data.local.QuestionEntity
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import com.zhangtian1e.bluegenelocal.data.startup.AppStartup
import com.zhangtian1e.bluegenelocal.ui.quiz.QuizViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class OptionShuffleTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val repo = BankRepository(app)
    private val json = Json { ignoreUnknownKeys = true }

    private data class QSpec(
        val qid: String,
        val type: String,
        val options: List<String>,
        val answer: List<String>,
    )

    private suspend fun prepareBank(key: String, specs: List<QSpec>) {
        val db = AppDatabase.get(app)
        repo.deleteBank(key)
        db.bankDao().upsert(BankEntity(
            bankKey = key, name = "乱序测试", description = "", version = 1,
            author = "", questionCount = specs.size, importedAt = System.currentTimeMillis(),
        ))
        db.questionDao().insertAll(specs.mapIndexed { i, q ->
            QuestionEntity(
                bankKey = key, qid = q.qid, seq = i, type = q.type,
                stem = "测试题干 ${q.qid}", optionsJson = json.encodeToString(q.options),
                answerJson = json.encodeToString(q.answer), analysis = "测试解析",
            )
        })
    }

    private fun letterIndex(letter: String): Int = letter[0] - 'A'

    private fun viewModel(key: String, mode: String, source: String = "all") =
        QuizViewModel(app, SavedStateHandle(mapOf(
            "bankKey" to key, "mode" to mode, "source" to source,
            "count" to "-1", "order" to "seq", "limit" to "0",
        )))

    @Test
    fun shuffleReordersEverySingleAndMultipleChoiceAndRemapsAnswersAndRecords() = runBlocking {
        val keyA = "shuffle-a-${System.nanoTime()}"
        val keyB = "shuffle-b-${System.nanoTime()}"
        val qA1 = QSpec("q1", "SINGLE", listOf("甲", "乙", "丙", "丁"), listOf("A"))
        val qA2 = QSpec("q2", "MULTIPLE", listOf("a", "b", "c", "d"), listOf("A", "C"))
        val qA3 = QSpec("q3", "SINGLE", listOf("对", "错"), listOf("B"))
        val qB1 = QSpec("b1", "SINGLE", listOf("一", "二", "三", "四"), listOf("D"))
        val qB2 = QSpec("b2", "MULTIPLE", listOf("甲", "乙", "丙", "丁"), listOf("B", "D"))
        val qB3 = QSpec("b3", "SINGLE", listOf("唯一选项"), listOf("A"))
        try {
            prepareBank(keyA, listOf(qA1, qA2, qA3))
            prepareBank(keyB, listOf(qB1, qB2, qB3))
            repo.recordAnswer(keyA, "q1", "practice", false, listOf("B"))      // 选了“乙”
            repo.recordAnswer(keyA, "q2", "practice", true, listOf("A", "C"))  // 选了 a、c
            repo.recordAnswer(keyA, "q3", "practice", false, listOf("A"))      // 选了“对”

            val before = mapOf(
                keyA to repo.loadQuestions(keyA).associateBy { it.qid },
                keyB to repo.loadQuestions(keyB).associateBy { it.qid },
            )

            // 模拟一次冷启动：全部题库一起乱序
            val shuffledCount = repo.shuffleAllOptions(Random(20261220))
            assertTrue("应至少重排两个测试题库中的 5 道题", shuffledCount >= 5)

            val after = mapOf(
                keyA to repo.loadQuestions(keyA).associateBy { it.qid },
                keyB to repo.loadQuestions(keyB).associateBy { it.qid },
            )
            for ((key, specs) in listOf(keyA to listOf(qA1, qA2, qA3), keyB to listOf(qB1, qB2, qB3))) {
                for (spec in specs) {
                    val oldQ = before.getValue(key).getValue(spec.qid)
                    val newQ = after.getValue(key).getValue(spec.qid)
                    assertEquals("${spec.qid} 选项内容不应变化", spec.options.toSet(), newQ.options.toSet())
                    if (spec.options.size >= 2) {
                        assertNotEquals("${spec.qid} 选项顺序应发生变化", spec.options, newQ.options)
                    } else {
                        assertEquals("单选项题保持原样", spec.options, newQ.options)
                    }
                    val oldCorrectTexts = oldQ.answer.map { oldQ.options[letterIndex(it)] }.toSet()
                    val newCorrectTexts = newQ.answer.map { newQ.options[letterIndex(it)] }.toSet()
                    assertEquals("${spec.qid} 正确答案文本应保持一致", oldCorrectTexts, newCorrectTexts)
                    assertEquals(spec.answer.size, newQ.answer.size)
                    assertEquals("${spec.qid} 答案字母应升序", newQ.answer.sorted(), newQ.answer)
                }
            }
            // 只有 2 个选项时必然交换
            val q3 = after.getValue(keyA).getValue("q3")
            assertEquals(listOf("错", "对"), q3.options)
            assertEquals(listOf("A"), q3.answer)

            // 历史答题记录按位置同步重映射，仍指向原来选中的选项文本
            val saved = repo.latestAnswers(keyA, "practice")
            val newQ1 = after.getValue(keyA).getValue("q1")
            val selectedText1 = newQ1.options[letterIndex(saved.getValue("q1").selected.single())]
            assertEquals("乙", selectedText1)
            assertFalse(saved.getValue("q1").isCorrect)

            val newQ2 = after.getValue(keyA).getValue("q2")
            val selectedTexts2 = saved.getValue("q2").selected.map { newQ2.options[letterIndex(it)] }.toSet()
            assertEquals(setOf("a", "c"), selectedTexts2)
            assertTrue(saved.getValue("q2").isCorrect)

            val newQ3 = after.getValue(keyA).getValue("q3")
            assertEquals("对", newQ3.options[letterIndex(saved.getValue("q3").selected.single())])

            // 第二次冷启动：再次乱序，已保存记录仍指向原来的选项文本
            val secondCount = repo.shuffleAllOptions(Random(42))
            assertTrue(secondCount >= 5)
            val afterSecond = repo.loadQuestions(keyA).associateBy { it.qid }
            assertNotEquals(
                "再次乱序应产生新顺序",
                after.getValue(keyA).getValue("q1").options,
                afterSecond.getValue("q1").options,
            )
            val savedAgain = repo.latestAnswers(keyA, "practice")
            val q1Again = afterSecond.getValue("q1")
            assertEquals("乙", q1Again.options[letterIndex(savedAgain.getValue("q1").selected.single())])
            val q2Again = afterSecond.getValue("q2")
            assertEquals(
                setOf("a", "c"),
                savedAgain.getValue("q2").selected.map { q2Again.options[letterIndex(it)] }.toSet(),
            )
        } finally {
            repo.deleteBank(keyA)
            repo.deleteBank(keyB)
        }
    }

    @Test
    fun shuffleKeepsWrongBookFavoritesSlashProgressAndPracticeRestoreWorking() = runBlocking {
        val key = "shuffle-state-${System.nanoTime()}"
        val specs = listOf(
            QSpec("q1", "SINGLE", listOf("甲", "乙", "丙", "丁"), listOf("C")),
            QSpec("q2", "SINGLE", listOf("一", "二", "三", "四"), listOf("B")),
            QSpec("q3", "MULTIPLE", listOf("子", "丑", "寅", "卯"), listOf("A", "D")),
            QSpec("q4", "SINGLE", listOf("春", "夏", "秋", "冬"), listOf("D")),
        )
        try {
            prepareBank(key, specs)
            repo.recordAnswer(key, "q1", "practice", true, listOf("C"))        // 正确：丙
            repo.recordAnswer(key, "q2", "practice", false, listOf("A"))       // 错选：一
            repo.recordAnswer(key, "q3", "practice", true, listOf("A", "D"))   // 正确：子、卯
            repo.toggleFavorite(key, "q1")
            repo.toggleSlash(key, "q4")
            repo.saveLastIndex(key, 1)

            repo.shuffleAllOptions(Random(7))

            // 错题本 / 收藏 / 斩题 / 进度 / 已答数都不受选项乱序影响
            assertEquals(setOf("q2"), repo.activeWrongIds(key))
            assertEquals(setOf("q1"), repo.favIds(key))
            assertEquals(setOf("q4"), repo.slashedIds(key))
            assertEquals(1, repo.bank(key)?.lastIndex)
            assertEquals(3, repo.answeredCount(key))

            // 顺序练习重进：恢复作答、判分与答题卡状态，且恢复出的字母落在新选项顺序的正确位置
            val vm = viewModel(key, "practice")
            withTimeout(5000) { while (vm.state.loading) delay(25) }
            assertEquals(listOf("q1", "q2", "q3"), vm.state.questions.map { it.qid })

            val q1 = vm.state.questions.first { it.qid == "q1" }
            val q2 = vm.state.questions.first { it.qid == "q2" }
            val q3 = vm.state.questions.first { it.qid == "q3" }
            assertEquals("丙", q1.options[letterIndex(vm.state.selected.getValue("q1").single())])
            assertEquals("一", q2.options[letterIndex(vm.state.selected.getValue("q2").single())])
            assertEquals(
                setOf("子", "卯"),
                vm.state.selected.getValue("q3").map { q3.options[letterIndex(it)] }.toSet(),
            )
            assertEquals(true, vm.state.results["q1"])
            assertEquals(false, vm.state.results["q2"])
            assertEquals(true, vm.state.results["q3"])
            assertEquals(2, vm.sheetStatus(q1))
            assertEquals(3, vm.sheetStatus(q2))
            assertEquals(2, vm.sheetStatus(q3))

            // 错题重练：答对 1 次仍按原规则移出错题本
            val wrongVm = viewModel(key, "practice", "wrong")
            withTimeout(5000) { while (wrongVm.state.loading) delay(25) }
            assertEquals(listOf("q2"), wrongVm.state.questions.map { it.qid })
            val wrongQ2 = wrongVm.state.questions.single()
            wrongVm.selectOption(wrongQ2.answer.single())
            assertTrue("q2" in wrongVm.state.judged)
            assertEquals(true, wrongVm.state.results["q2"])
            // recordAnswer 在 viewModelScope 中异步落库，等待其完成后再断言错题本状态
            withTimeout(5000) {
                while ("q2" in repo.activeWrongIds(key)) delay(25)
            }
            assertTrue("答对 1 次后应从错题本移出", "q2" !in repo.activeWrongIds(key))
        } finally {
            repo.deleteBank(key)
        }
    }

    @Test
    fun backupRestoreStillPointsToSameSelectedOptionsAfterShuffle() = runBlocking {
        val key = "shuffle-backup-${System.nanoTime()}"
        val specs = listOf(
            QSpec("q1", "SINGLE", listOf("甲", "乙", "丙", "丁"), listOf("C")),
            QSpec("q2", "MULTIPLE", listOf("子", "丑", "寅", "卯"), listOf("B", "D")),
        )
        val backupFile = File(app.cacheDir, "shared/shuffle-backup-test.json")
        backupFile.parentFile?.mkdirs()
        try {
            prepareBank(key, specs)
            repo.recordAnswer(key, "q1", "practice", false, listOf("B"))        // 选了乙（错）
            repo.recordAnswer(key, "q2", "practice", true, listOf("A", "B"))    // 选了子、丑（对）
            repo.toggleFavorite(key, "q1")

            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", backupFile)
            val exported = repo.exportBackup(uri)
            assertTrue("导出备份应成功：${exported.exceptionOrNull()}", exported.isSuccess)
            assertTrue("备份应记录所选选项文本", backupFile.readText().contains("\"selectedTexts\""))

            // 模拟冷启动后选项已乱序
            repo.shuffleAllOptions(Random(99))
            val afterShuffle = repo.loadQuestions(key).associateBy { it.qid }
            assertNotEquals(specs[0].options, afterShuffle.getValue("q1").options)

            // 导入旧顺序下导出的备份：作答应按选项文本重新定位到当前选项
            val imported = repo.importBackup(uri)
            assertTrue("导入备份应成功：${imported.exceptionOrNull()}", imported.isSuccess)
            val restored = repo.latestAnswers(key, "practice")
            val q1 = afterShuffle.getValue("q1")
            val q2 = afterShuffle.getValue("q2")
            assertEquals("乙", q1.options[letterIndex(restored.getValue("q1").selected.single())])
            assertFalse(restored.getValue("q1").isCorrect)
            assertEquals(
                setOf("子", "丑"),
                restored.getValue("q2").selected.map { q2.options[letterIndex(it)] }.toSet(),
            )
            assertTrue(restored.getValue("q2").isCorrect)
            assertTrue("q1" in repo.favIds(key))
        } finally {
            repo.deleteBank(key)
            backupFile.delete()
        }
    }

    @Test
    fun legacyBackupWithoutSelectedTextsStillImports() = runBlocking {
        val key = "shuffle-legacy-backup-${System.nanoTime()}"
        val backupFile = File(app.cacheDir, "shared/shuffle-legacy-backup-test.json")
        backupFile.parentFile?.mkdirs()
        try {
            prepareBank(key, listOf(QSpec("q1", "SINGLE", listOf("甲", "乙", "丙", "丁"), listOf("C"))))
            // v1.1.0 及更早导出的备份没有 selectedTexts 字段
            backupFile.writeText(
                """{"app":"BlueGeneLocal","version":1,"records":[{"bankKey":"$key","qid":"q1",""" +
                    """"mode":"practice","isCorrect":true,"userAnswerJson":"[\"C\"]","ts":1}],""" +
                    """"wrongs":[],"favorites":[],"slashed":[],"progress":{}}"""
            )
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", backupFile)
            val imported = repo.importBackup(uri)
            assertTrue("旧版备份应仍可导入：${imported.exceptionOrNull()}", imported.isSuccess)
            val restored = repo.latestAnswers(key, "practice")
            assertEquals(listOf("C"), restored.getValue("q1").selected)
            assertTrue(restored.getValue("q1").isCorrect)
        } finally {
            repo.deleteBank(key)
            backupFile.delete()
        }
    }

    @Test
    fun coldStartTaskIsProcessScopedAndEnsuresSampleBank() = runBlocking {
        val first = AppStartup.ensureStarted(app)
        val second = AppStartup.ensureStarted(app)
        assertSame("同一进程内冷启动任务只应创建一次", first, second)
        withTimeout(15000) { first.await() }
        // 再次等待应直接复用已完成任务
        AppStartup.await(app)
        assertSame(first, AppStartup.ensureStarted(app))
        assertNotNull("冷启动任务应同时确保内置示例题库存在", repo.bank("demo-mayuan"))
    }
}