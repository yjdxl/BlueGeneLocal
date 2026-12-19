package com.zhangtian1e.bluegenelocal.ui.banks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhangtian1e.bluegenelocal.data.local.BankEntity
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun BankDetailScreen(
    repo: BankRepository,
    bankKey: String,
    onQuiz: (String) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var bank by remember { mutableStateOf<BankEntity?>(null) }
    val slashes by repo.slashesOf(bankKey).collectAsStateWithLifecycle(initialValue = emptyList())
    var showExamSetup by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    LaunchedEffect(bankKey) { bank = repo.bank(bankKey) }
    val b = bank

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = b?.name ?: "题库详情",
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showDelete = true }) {
                        Icon(Icons.Default.Delete, "删除题库")
                    }
                },
            )
        },
    ) { padding ->
        if (b == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                if (b.description.isNotBlank()) {
                    Text(
                        b.description,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Text(
                    "共 ${b.questionCount} 题" + if (b.lastIndex >= 0) " · 上次刷到第 ${b.lastIndex + 1} 题" else "",
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = { onQuiz("quiz/$bankKey/practice/all/-1/seq/0") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        color = MiuixTheme.colorScheme.primary,
                        contentColor = MiuixTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text(if (b.lastIndex >= 0) "顺序练习（继续上次）" else "顺序练习")
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = { onQuiz("quiz/$bankKey/practice/all/-1/random/0") }, Modifier.fillMaxWidth()) {
                    Text("随机练习")
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = { onQuiz("quiz/$bankKey/recite/all/-1/seq/0") }, Modifier.fillMaxWidth()) {
                    Text("背题模式（直接看答案）")
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showExamSetup = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        color = MiuixTheme.colorScheme.primaryVariant,
                        contentColor = MiuixTheme.colorScheme.onPrimaryVariant,
                    ),
                ) {
                    Text("模拟考试")
                }

                Spacer(Modifier.height(28.dp))
                SmallTitle(text = "已斩题目（${slashes.size}）")
                Text(
                    "斩掉的题不会出现在顺序/随机练习中",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                if (slashes.isEmpty()) {
                    Text("暂无", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                } else {
                    Card(insideMargin = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                        slashes.forEach { s ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    s.qid,
                                    modifier = Modifier.weight(1f),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                                TextButton("恢复", onClick = { scope.launch { repo.unslash(bankKey, s.qid) } })
                            }
                        }
                    }
                }
            }
        }
    }

    if (b != null) {
        ExamSetupDialog(
            show = showExamSetup,
            total = b.questionCount,
            onDismiss = { showExamSetup = false },
            onStart = { count, order, limit ->
                showExamSetup = false
                onQuiz("quiz/$bankKey/exam/all/$count/$order/$limit")
            },
        )
    }

    WindowDialog(
        show = showDelete,
        title = "删除题库？",
        summary = "将删除「${b?.name}」及其全部题目，刷题记录会保留但不再显示。",
        onDismissRequest = { showDelete = false },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton("取消", onClick = { showDelete = false })
            Spacer(Modifier.width(8.dp))
            TextButton("删除", onClick = {
                showDelete = false
                scope.launch { repo.deleteBank(bankKey); onBack() }
            }, colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error))
        }
    }
}

@Composable
private fun ExamSetupDialog(show: Boolean, total: Int, onDismiss: () -> Unit, onStart: (Int, String, Int) -> Unit) {
    val countOptions = listOf(20, 50, 100, -1).filter { it == -1 || it < total }.plus(-1).distinct()
    var count by remember { mutableStateOf(countOptions.first()) }
    var order by remember { mutableStateOf("random") }
    var timed by remember { mutableStateOf(false) }
    var minutes by remember { mutableStateOf("30") }

    WindowDialog(
        show = show,
        title = "模拟考试组卷",
        onDismissRequest = onDismiss,
    ) {
        Column {
            Text("题量", style = MiuixTheme.textStyles.subtitle)
            countOptions.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = count == c, onClick = { count = c })
                    Text(if (c == -1) "全部（$total 题）" else "$c 题")
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("抽题方式", style = MiuixTheme.textStyles.subtitle)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = order == "random", onClick = { order = "random" })
                Text("随机抽题")
                Spacer(Modifier.width(12.dp))
                RadioButton(selected = order == "seq", onClick = { order = "seq" })
                Text("顺序出题")
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = timed, onCheckedChange = { timed = it })
                Spacer(Modifier.width(8.dp))
                Text("限时")
                if (timed) {
                    Spacer(Modifier.width(8.dp))
                    TextField(
                        value = minutes,
                        onValueChange = { minutes = it.filter(Char::isDigit) },
                        modifier = Modifier.width(90.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("分钟")
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton("取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                TextButton("开始考试", onClick = {
                    onStart(count, order, if (timed) minutes.toIntOrNull() ?: 0 else 0)
                })
            }
        }
    }
}
