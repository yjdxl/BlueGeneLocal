package com.zhangtian1e.bluegenelocal.ui.quiz

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.zhangtian1e.bluegenelocal.data.model.Judge
import com.zhangtian1e.bluegenelocal.data.model.Question
import com.zhangtian1e.bluegenelocal.data.model.QuestionType
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class QuizState(
    val loading: Boolean = true,
    val bankName: String = "",
    val questions: List<Question> = emptyList(),
    val index: Int = 0,
    /** qid -> 选中的选项字母列表 */
    val selected: Map<String, List<String>> = emptyMap(),
    val judged: Set<String> = emptySet(),
    val results: Map<String, Boolean> = emptyMap(),
    val favorites: Set<String> = emptySet(),
    val finished: Boolean = false,
    val review: Boolean = false,
    val remainingSec: Int = -1,
    val usedSec: Int = 0,
)

class QuizViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val repo = BankRepository(app)

    val bankKey: String = handle.get<String>("bankKey").orEmpty()
    val mode: String = handle.get<String>("mode") ?: "practice"   // practice / exam / recite
    val source: String = handle.get<String>("source") ?: "all"     // all / wrong / fav
    private val count: Int = handle.get<String>("count")?.toIntOrNull() ?: -1
    private val order: String = handle.get<String>("order") ?: "seq"
    private val limitMinutes: Int = handle.get<String>("limit")?.toIntOrNull() ?: 0

    var state by mutableStateOf(QuizState())
        private set

    private var timerJob: Job? = null

    val currentQuestion: Question? get() = state.questions.getOrNull(state.index)

    init {
        viewModelScope.launch {
            val bank = repo.bank(bankKey)
            var questions = repo.loadQuestions(bankKey)
            val favs = repo.favIds(bankKey)
            questions = when (source) {
                "wrong" -> questions.filter { it.qid in repo.activeWrongIds(bankKey) }
                "fav" -> questions.filter { it.qid in favs }
                else -> questions.filter { it.qid !in repo.slashedIds(bankKey) }
            }
            if (order == "random") questions = questions.shuffled()
            if (count > 0) questions = questions.take(count)

            // 普通练习与收藏练习恢复最新作答，保留答题卡和判分状态。
            // 错题重练则每次开始新一轮：历史答错记录只用于错题统计，不能恢复为
            // 本轮的已判题状态，否则答错退出后再次进入会被锁定，无法重新作答。
            val savedAnswers = if (mode == "practice" && source != "wrong") {
                repo.latestAnswers(bankKey, recordMode())
            } else emptyMap()
            val restoredSelected = questions.mapNotNull { q ->
                savedAnswers[q.qid]?.let { q.qid to it.selected }
            }.toMap()
            val restoredResults = questions.mapNotNull { q ->
                savedAnswers[q.qid]?.let { q.qid to it.isCorrect }
            }.toMap()
            val startIndex = if (mode == "practice" && source == "all" && order == "seq" && bank != null) {
                (bank.lastIndex + 1).coerceIn(0, (questions.size - 1).coerceAtLeast(0))
            } else 0
            state = QuizState(
                loading = false,
                bankName = bank?.name.orEmpty(),
                questions = questions,
                index = startIndex,
                selected = restoredSelected,
                judged = restoredResults.keys,
                results = restoredResults,
                favorites = favs,
                remainingSec = if (mode == "exam" && limitMinutes > 0) limitMinutes * 60 else -1,
            )
            if (mode == "exam") startTimer()
        }
    }

    private fun startTimer() {
        timerJob = viewModelScope.launch {
            while (!state.finished) {
                delay(1000)
                val remain = if (state.remainingSec > 0) state.remainingSec - 1 else state.remainingSec
                state = state.copy(usedSec = state.usedSec + 1, remainingSec = remain)
                if (remain == 0) {
                    submitExam()
                    break
                }
            }
        }
    }

    fun setIndex(i: Int) {
        if (i !in state.questions.indices) return
        state = state.copy(index = i)
        if (mode == "practice" && source == "all" && order == "seq") {
            viewModelScope.launch { repo.saveLastIndex(bankKey, state.questions[i].seq) }
        }
    }

    fun selectOption(letter: String) {
        val q = currentQuestion ?: return
        if (mode == "recite" || state.finished) return
        if (mode == "practice" && q.qid in state.judged) return
        val cur = state.selected[q.qid].orEmpty()
        val next = when (q.type) {
            QuestionType.MULTIPLE -> if (letter in cur) cur - letter else (cur + letter).sorted()
            else -> listOf(letter)
        }
        state = state.copy(selected = state.selected + (q.qid to next))
        // 练习模式：单选选中即判并锁定
        if (mode == "practice" && q.type != QuestionType.MULTIPLE) applyJudge(q)
    }

    fun confirmSelection() {
        val q = currentQuestion ?: return
        if (mode != "practice" || q.qid in state.judged) return
        if (state.selected[q.qid].isNullOrEmpty()) return
        applyJudge(q)
    }

    private fun recordMode(): String = when {
        mode == "exam" -> "exam"
        source == "wrong" -> "wrong"
        else -> "practice"
    }

    private fun applyJudge(q: Question) {
        val user = state.selected[q.qid].orEmpty()
        val correct = Judge.judgeOptions(q.type, user, q.answer)
        state = state.copy(
            judged = state.judged + q.qid,
            results = state.results + (q.qid to correct),
        )
        viewModelScope.launch { repo.recordAnswer(bankKey, q.qid, recordMode(), correct, user) }
    }

    fun toggleFavorite() {
        val q = currentQuestion ?: return
        viewModelScope.launch {
            val now = repo.toggleFavorite(bankKey, q.qid)
            state = state.copy(favorites = if (now) state.favorites + q.qid else state.favorites - q.qid)
        }
    }

    fun toggleSlash() {
        val q = currentQuestion ?: return
        viewModelScope.launch {
            val slashed = repo.toggleSlash(bankKey, q.qid)
            if (slashed && source == "all") {
                val remaining = state.questions.filter { it.qid != q.qid }
                state = state.copy(
                    questions = remaining,
                    index = state.index.coerceIn(0, (remaining.size - 1).coerceAtLeast(0)),
                )
            }
        }
    }

    /** 考试交卷：全部题目统一判分 */
    fun submitExam() {
        if (mode != "exam" || state.finished) return
        timerJob?.cancel()
        viewModelScope.launch {
            val newJudged = state.judged.toMutableSet()
            val newResults = state.results.toMutableMap()
            state.questions.forEach { q ->
                val user = state.selected[q.qid].orEmpty()
                val correct = Judge.judgeOptions(q.type, user, q.answer)
                newJudged += q.qid
                newResults[q.qid] = correct
                repo.recordAnswer(bankKey, q.qid, "exam", correct, user)
            }
            state = state.copy(finished = true, judged = newJudged, results = newResults)
        }
    }

    fun startReview() {
        state = state.copy(finished = false, review = true)
    }

    /** 答题卡中某题状态：0 未答 1 已答 2 答对 3 答错 */
    fun sheetStatus(q: Question): Int {
        if (mode == "recite") return 1
        val answered = state.selected[q.qid]?.isNotEmpty() == true || q.qid in state.judged
        if (state.review || mode == "practice" || state.finished) {
            state.results[q.qid]?.let { return if (it) 2 else 3 }
        }
        return if (answered) 1 else 0
    }

    fun examStats(): Triple<Int, Int, Int> {
        val correct = state.questions.count { state.results[it.qid] == true }
        val unanswered = state.questions.count { q -> state.selected[q.qid].isNullOrEmpty() }
        return Triple(correct, state.questions.size - correct, unanswered)
    }
}
