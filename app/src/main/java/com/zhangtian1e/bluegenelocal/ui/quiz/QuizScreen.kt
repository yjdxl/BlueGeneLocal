package com.zhangtian1e.bluegenelocal.ui.quiz

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhangtian1e.bluegenelocal.data.model.Question
import com.zhangtian1e.bluegenelocal.data.model.QuestionType
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

/** 浅色模式下加深的错误配色（与"我的"页清空按钮一致），深色模式仍用主题 errorContainer。 */
private val LightErrorContainer = Color(0xFFF2B8B5)
private val LightOnErrorContainer = Color(0xFF8C1D18)

@Composable
fun QuizScreen(vm: QuizViewModel, onExit: () -> Unit) {
    val state = vm.state
    val scope = rememberCoroutineScope()

    // 考试交卷后的成绩页
    if (state.finished && vm.mode == "exam") {
        ExamResultScreen(vm, onExit)
        return
    }

    if (state.questions.isEmpty()) {
        Scaffold(
            topBar = {
                SmallTopAppBar(
                    title = "刷题",
                    navigationIcon = {
                        IconButton(onClick = onExit) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                    },
                )
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (state.loading) "加载中…" else "没有可刷的题目（可能全部被斩，或错题/收藏为空）",
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        return
    }

    val questions = state.questions
    val pager = rememberPagerState(initialPage = state.index, pageCount = { questions.size })
    val pagerFling = PagerDefaults.flingBehavior(
        state = pager,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
    val page = pager.currentPage.coerceIn(0, questions.lastIndex)
    val q = questions[page]
    val recite = vm.mode == "recite"
    val exam = vm.mode == "exam"

    // Pager → ViewModel 同步（含刷题位置记忆）
    LaunchedEffect(pager.currentPage, questions) {
        if (pager.currentPage in questions.indices && pager.currentPage != state.index) {
            vm.setIndex(pager.currentPage)
        }
    }

    var showSheet by remember { mutableStateOf(false) }
    var showSubmit by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = "${page + 1}/${questions.size} · ${if (q.type == QuestionType.SINGLE) "单选" else "多选"}",
                subtitle = when {
                    exam && state.remainingSec >= 0 ->
                        "考试 · 剩余 ${state.remainingSec / 60}:${(state.remainingSec % 60).toString().padStart(2, '0')}"
                    exam -> "考试模式 · 交卷后统一判分"
                    recite -> "背题模式"
                    state.review -> "错题复习"
                    else -> "练习模式"
                },
                navigationIcon = {
                    IconButton(onClick = onExit) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                },
                actions = {
                    IconButton(onClick = { vm.toggleFavorite() }) {
                        Icon(
                            if (q.qid in state.favorites) Icons.Default.Star else Icons.Default.StarBorder,
                            "收藏",
                            tint = if (q.qid in state.favorites) MiuixTheme.colorScheme.primary
                            else MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { vm.toggleSlash() }) {
                        Icon(Icons.Default.Block, "斩题")
                    }
                    IconButton(onClick = { showSheet = true }) {
                        Icon(Icons.Default.GridOn, "答题卡")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            LinearProgressIndicator(
                progress = { if (questions.isEmpty()) 0f else (page + 1).toFloat() / questions.size },
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                beyondViewportPageCount = 1,
                overscrollEffect = null,
                flingBehavior = pagerFling,
            ) { p ->
                val question = questions[p]
                val judgedPage = question.qid in state.judged || recite
                val selected = state.selected[question.qid].orEmpty()
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(question.stem, fontSize = 17.sp, style = MiuixTheme.textStyles.body1)
                    Spacer(Modifier.height(16.dp))

                    question.options.forEachIndexed { i, text ->
                        val letter = ('A' + i).toString()
                        OptionCard(
                            letter = letter,
                            text = text,
                            isCorrect = letter in question.answer,
                            selected = letter in selected,
                            judged = judgedPage,
                            onClick = if (judgedPage) null else {
                                { vm.selectOption(letter) }
                            },
                        )
                    }

                    AnimatedVisibility(
                        visible = judgedPage,
                        enter = fadeIn(tween(180)) + expandVertically(
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                            expandFrom = Alignment.Top,
                        ),
                        exit = fadeOut(tween(150)) + shrinkVertically(
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                            shrinkTowards = Alignment.Top,
                        ),
                    ) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            AnswerCard(question, selected)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }

            // 底部操作栏
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    "上一题",
                    onClick = { scope.launch { pager.springAnimateToPage(page - 1) } },
                    enabled = page > 0,
                )
                if (q.type == QuestionType.MULTIPLE && q.qid !in state.judged && !recite && vm.mode == "practice") {
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { vm.confirmSelection() },
                        enabled = state.selected[q.qid].isNullOrEmpty().not(),
                        colors = ButtonDefaults.buttonColors(
                            color = MiuixTheme.colorScheme.primary,
                            contentColor = MiuixTheme.colorScheme.onPrimary,
                        ),
                    ) { Text("确定") }
                }
                Spacer(Modifier.weight(1f))
                if (exam) {
                    TextButton("交卷", onClick = { showSubmit = true })
                    Spacer(Modifier.width(4.dp))
                }
                TextButton(
                    "下一题",
                    onClick = { scope.launch { pager.springAnimateToPage(page + 1) } },
                    enabled = page < questions.lastIndex,
                )
            }
        }
    }

    // 答题卡（底部抽屉）
    WindowBottomSheet(
        show = showSheet,
        title = "答题卡（点击题号跳转）",
        onDismissRequest = { showSheet = false },
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            AnswerSheetGrid(
                questions = questions,
                current = page,
                statusOf = { vm.sheetStatus(it) },
                onJump = { index ->
                    showSheet = false
                    scope.launch { pager.springAnimateToPage(index) }
                },
            )
            if (exam) {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { showSheet = false; showSubmit = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        color = MiuixTheme.colorScheme.primary,
                        contentColor = MiuixTheme.colorScheme.onPrimary,
                    ),
                ) { Text("交卷并查看结果") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    // 交卷确认
    WindowDialog(
        show = showSubmit,
        title = "确认交卷？",
        summary = "已作答 ${state.selected.count { it.value.isNotEmpty() }}/${questions.size} 题，交卷后统一判分。",
        onDismissRequest = { showSubmit = false },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton("再检查一下", onClick = { showSubmit = false })
            Spacer(Modifier.width(8.dp))
            TextButton("交卷", onClick = {
                showSubmit = false
                vm.submitExam()
            })
        }
    }
}

@Composable
private fun OptionCard(
    letter: String,
    text: String,
    isCorrect: Boolean,
    selected: Boolean,
    judged: Boolean,
    onClick: (() -> Unit)?,
) {
    val cs = MiuixTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val targetBg = when {
        judged && isCorrect -> cs.primaryContainer
        judged && selected && !isCorrect -> if (isDark) cs.errorContainer else LightErrorContainer
        selected -> cs.secondaryContainer
        else -> cs.surfaceContainer
    }
    val targetFg = when {
        judged && isCorrect -> cs.onPrimaryContainer
        judged && selected && !isCorrect -> if (isDark) cs.onErrorContainer else LightOnErrorContainer
        else -> cs.onSurfaceContainer
    }
    // KernelSU 的交互反馈节奏：280ms、先快后慢，答案颜色不再生硬跳变。
    val bg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "optionBackground",
    )
    val fg by animateColorAsState(
        targetValue = targetFg,
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "optionContent",
    )

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        colors = CardDefaults.defaultColors(color = bg, contentColor = fg),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                "$letter.",
                fontWeight = FontWeight.Bold,
                color = fg,
                style = MiuixTheme.textStyles.body1,
            )
            Spacer(Modifier.width(8.dp))
            Text(text, color = fg, style = MiuixTheme.textStyles.body1)
        }
    }
}

@Composable
private fun AnswerCard(question: Question, userAnswer: List<String>) {
    val cs = MiuixTheme.colorScheme
    val answered = userAnswer.isNotEmpty()
    val correct = answered && userAnswer.sorted() == question.answer.sorted()
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Text(
            "正确答案：${question.answer.joinToString("、")}",
            fontWeight = FontWeight.Bold,
            color = cs.primary,
            fontSize = 16.sp,
        )
        if (answered) {
            Spacer(Modifier.height(4.dp))
            Text(
                "你的答案：${userAnswer.sorted().joinToString("、")}" + if (correct) "（回答正确）" else "（回答错误）",
                color = if (correct) cs.primary else cs.error,
                style = MiuixTheme.textStyles.body2,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("解析", style = MiuixTheme.textStyles.subtitle, color = cs.onSurfaceContainerVariant)
        Spacer(Modifier.height(4.dp))
        Text(
            question.analysis.ifBlank { "本题暂无解析" },
            style = MiuixTheme.textStyles.body2,
            color = cs.onSurfaceContainerVariant,
        )
    }
}

@Composable
private fun AnswerSheetGrid(
    questions: List<Question>,
    current: Int,
    statusOf: (Question) -> Int,
    onJump: (Int) -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("■ 当前", color = cs.primary, fontSize = 12.sp)
        Text("■ 已答", color = cs.secondary, fontSize = 12.sp)
        Text("■ 答对", color = cs.primaryVariant, fontSize = 12.sp)
        Text("■ 答错", color = cs.error, fontSize = 12.sp)
        Text("■ 未答", color = cs.onSurfaceVariantSummary, fontSize = 12.sp)
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(6),
        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
    ) {
        itemsIndexed(questions) { index, q ->
            val status = statusOf(q)
            val bg = when {
                index == current -> cs.primary
                status == 2 -> cs.primaryContainer
                status == 3 -> if (isDark) cs.errorContainer else LightErrorContainer
                status == 1 -> cs.secondaryContainer
                else -> cs.surfaceContainerHigh
            }
            val fg = when {
                index == current -> cs.onPrimary
                status == 2 -> cs.onPrimaryContainer
                status == 3 -> if (isDark) cs.onErrorContainer else LightOnErrorContainer
                else -> cs.onSurfaceContainer
            }
            Card(
                onClick = { onJump(index) },
                modifier = Modifier.padding(4.dp).aspectRatio(1f),
                cornerRadius = 10.dp,
                insideMargin = PaddingValues(0.dp),
                colors = CardDefaults.defaultColors(color = bg, contentColor = fg),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("${index + 1}", color = fg, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun ExamResultScreen(vm: QuizViewModel, onExit: () -> Unit) {
    val cs = MiuixTheme.colorScheme
    val state = vm.state
    val total = state.questions.size
    val (correct, wrong, unanswered) = vm.examStats()
    val score = if (total > 0) correct * 100 / total else 0
    val wrongQuestions = state.questions.filter { state.results[it.qid] == false }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = "考试结果",
                navigationIcon = {
                    IconButton(onClick = onExit) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Text("$score", fontSize = 64.sp, fontWeight = FontWeight.Bold, color = cs.primary)
            Text("分（满分 100） · 用时 ${state.usedSec / 60} 分 ${state.usedSec % 60} 秒", color = cs.onSurfaceVariantSummary)
            Spacer(Modifier.height(20.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                Text("共 $total 题 · 未答 $unanswered 题", style = MiuixTheme.textStyles.body1)
                Spacer(Modifier.height(6.dp))
                Text("答对 $correct 题 · 答错 $wrong 题", style = MiuixTheme.textStyles.body1)
                Spacer(Modifier.height(6.dp))
                Text(
                    "答错的题目已自动加入错题本",
                    style = MiuixTheme.textStyles.footnote1,
                    color = cs.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { vm.startReview() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(color = cs.primary, contentColor = cs.onPrimary),
            ) { Text("查看全部题目解析") }
            Spacer(Modifier.height(10.dp))
            Button(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("返回题库") }

            if (wrongQuestions.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(
                    "错题回顾（${wrongQuestions.size}）",
                    style = MiuixTheme.textStyles.title3,
                    modifier = Modifier.align(Alignment.Start),
                )
                Spacer(Modifier.height(8.dp))
                wrongQuestions.forEach { q ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        insideMargin = PaddingValues(14.dp),
                    ) {
                        Text(q.stem, style = MiuixTheme.textStyles.body2, maxLines = 3)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "正确答案：${q.answer.joinToString("、")} · 你的答案：" +
                                    (state.selected[q.qid]?.sorted()?.joinToString("、")?.ifBlank { "未作答" } ?: "未作答"),
                            color = cs.error,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                    }
                }
            }
        }
    }
}
