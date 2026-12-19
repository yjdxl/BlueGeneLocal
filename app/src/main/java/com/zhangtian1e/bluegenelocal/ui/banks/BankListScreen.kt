package com.zhangtian1e.bluegenelocal.ui.banks

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhangtian1e.bluegenelocal.data.local.BankEntity
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository.ImportResult
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun BankListScreen(repo: BankRepository, onOpenBank: (String) -> Unit) {
    val banks by repo.banks.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var answered by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingName by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }

    LaunchedEffect(banks) {
        answered = banks.associate { it.bankKey to repo.answeredCount(it.bankKey) }
    }

    fun handleResult(result: ImportResult, uri: Uri) {
        when (result) {
            is ImportResult.Success -> scope.launch {
                snackbar.showSnackbar("导入成功：${result.name}（${result.count} 题）")
            }
            is ImportResult.Duplicate -> {
                pendingUri = uri; pendingName = result.name
            }
            is ImportResult.Error -> scope.launch { snackbar.showSnackbar(result.message) }
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            importing = true
            val result = repo.importZip(uri, overwrite = false)
            importing = false
            handleResult(result, uri)
        }
    }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = "题库",
                actions = {
                    if (importing) {
                        CircularProgressIndicator(Modifier.size(22.dp))
                        Spacer(Modifier.width(16.dp))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { launcher.launch(arrayOf("application/zip", "application/octet-stream")) },
                // 抬高到液态玻璃 TabBar 之上，避免被遮挡/被玻璃采样折射
                modifier = Modifier.padding(bottom = 112.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Add, "导入题库 ZIP", tint = MiuixTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text("导入题库 ZIP", color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = 112.dp)) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (banks.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "还没有题库，点击右下角导入 ZIP",
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(banks, key = { it.bankKey }) { bank ->
                        BankCard(bank, answered[bank.bankKey] ?: 0, onOpenBank)
                    }
                }
            }
        }
    }

    WindowDialog(
        show = pendingUri != null,
        title = "题库已存在",
        summary = "「$pendingName」已导入过。覆盖将更新题目内容（保留刷题记录），跳过则取消导入。",
        onDismissRequest = { pendingUri = null },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton("跳过", onClick = { pendingUri = null })
            Spacer(Modifier.width(8.dp))
            TextButton("覆盖导入", onClick = {
                val uri = pendingUri
                pendingUri = null
                if (uri != null) {
                    scope.launch {
                        importing = true
                        val result = repo.importZip(uri, overwrite = true)
                        importing = false
                        handleResult(result, uri)
                    }
                }
            })
        }
    }
}

@Composable
private fun BankCard(bank: BankEntity, answeredCount: Int, onOpenBank: (String) -> Unit) {
    Card(
        onClick = { onOpenBank(bank.bankKey) },
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Text(bank.name, style = MiuixTheme.textStyles.title3)
        if (bank.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                bank.description,
                maxLines = 2,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "共 ${bank.questionCount} 题 · 已刷 $answeredCount 题" +
                    if (bank.lastIndex >= 0) " · 刷到第 ${bank.lastIndex + 1} 题" else "",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { if (bank.questionCount > 0) answeredCount.toFloat() / bank.questionCount else 0f },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.UploadFile, null, Modifier.size(16.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "v${bank.version}" + if (bank.author.isNotBlank()) " · ${bank.author}" else "",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (bank.lastIndex >= 0) "继续刷题 →" else "开始刷题 →",
                color = MiuixTheme.colorScheme.primary,
            )
        }
    }
}
