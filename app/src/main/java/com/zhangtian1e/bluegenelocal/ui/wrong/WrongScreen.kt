package com.zhangtian1e.bluegenelocal.ui.wrong

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhangtian1e.bluegenelocal.data.model.Question
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun WrongScreen(repo: BankRepository, onQuiz: (String) -> Unit) {
    val wrongs by repo.wrongs.collectAsStateWithLifecycle(initialValue = emptyList())
    val banks by repo.banks.collectAsStateWithLifecycle(initialValue = emptyList())
    var questionMap by remember { mutableStateOf<Map<String, Question>>(emptyMap()) }

    LaunchedEffect(wrongs) {
        val map = mutableMapOf<String, Question>()
        wrongs.map { it.bankKey }.distinct().forEach { key ->
            repo.loadQuestions(key).forEach { q -> map["$key/${q.qid}"] = q }
        }
        questionMap = map
    }

    Scaffold(
        topBar = { SmallTopAppBar(title = "错题本", subtitle = "答错自动收录 · 连对 2 次移出") },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (wrongs.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("暂无错题，继续保持！", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    wrongs.groupBy { it.bankKey }.forEach { (bankKey, list) ->
                        item(key = "header-$bankKey") {
                            Row(
                                Modifier.fillMaxWidth().padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    banks.firstOrNull { it.bankKey == bankKey }?.name ?: bankKey,
                                    style = MiuixTheme.textStyles.title3,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(onClick = { onQuiz("quiz/$bankKey/practice/wrong/-1/seq/0") }) {
                                    Text("重练（${list.size} 题）")
                                }
                            }
                        }
                        items(list, key = { "${it.bankKey}/${it.qid}" }) { w ->
                            val q = questionMap["${w.bankKey}/${w.qid}"]
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(14.dp),
                            ) {
                                Text(
                                    q?.stem ?: w.qid,
                                    maxLines = 2,
                                    style = MiuixTheme.textStyles.body2,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "错 ${w.wrongCount} 次 · 连对 ${w.correctStreak}/2",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
