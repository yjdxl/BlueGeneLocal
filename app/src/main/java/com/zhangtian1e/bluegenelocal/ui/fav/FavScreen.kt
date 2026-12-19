package com.zhangtian1e.bluegenelocal.ui.fav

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
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun FavScreen(repo: BankRepository, onQuiz: (String) -> Unit) {
    val favorites by repo.favorites.collectAsStateWithLifecycle(initialValue = emptyList())
    val banks by repo.banks.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var questionMap by remember { mutableStateOf<Map<String, Question>>(emptyMap()) }

    LaunchedEffect(favorites) {
        val map = mutableMapOf<String, Question>()
        favorites.map { it.bankKey }.distinct().forEach { key ->
            repo.loadQuestions(key).forEach { q -> map["$key/${q.qid}"] = q }
        }
        questionMap = map
    }

    Scaffold(
        topBar = { SmallTopAppBar(title = "收藏") },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (favorites.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("刷题时点击右上角 ☆ 即可收藏题目", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    favorites.groupBy { it.bankKey }.forEach { (bankKey, list) ->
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
                                Button(onClick = { onQuiz("quiz/$bankKey/recite/fav/-1/seq/0") }) {
                                    Text("背题模式查看")
                                }
                            }
                        }
                        items(list, key = { "${it.bankKey}/${it.qid}" }) { f ->
                            val q = questionMap["${f.bankKey}/${f.qid}"]
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(14.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        q?.stem ?: f.qid,
                                        maxLines = 2,
                                        style = MiuixTheme.textStyles.body2,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton("取消", onClick = {
                                        scope.launch { repo.toggleFavorite(f.bankKey, f.qid) }
                                    })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
