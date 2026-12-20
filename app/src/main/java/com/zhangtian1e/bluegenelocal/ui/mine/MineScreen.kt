package com.zhangtian1e.bluegenelocal.ui.mine

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhangtian1e.bluegenelocal.BuildConfig
import com.zhangtian1e.bluegenelocal.data.local.SettingsStore
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun MineScreen(repo: BankRepository, settings: SettingsStore) {
    val context = LocalContext.current
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val banks by repo.banks.collectAsStateWithLifecycle(initialValue = emptyList())
    val themeMode by settings.themeMode.collectAsStateWithLifecycle(initialValue = "system")
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var answered by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var showClear by remember { mutableStateOf(false) }
    var deleteKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(banks) {
        answered = banks.associate { it.bankKey to repo.answeredCount(it.bankKey) }
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            scope.launch {
                repo.exportBackup(it)
                    .onSuccess { n -> snackbar.showSnackbar("备份成功，共 $n 条答题记录") }
                    .onFailure { e -> snackbar.showSnackbar("备份失败：${e.message}") }
            }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                repo.importBackup(it)
                    .onSuccess { n -> snackbar.showSnackbar("恢复成功，共 $n 条答题记录") }
                    .onFailure { e -> snackbar.showSnackbar("恢复失败：${e.message}") }
            }
        }
    }

    Scaffold(
        topBar = { SmallTopAppBar(title = "我的") },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = 112.dp)) },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { SmallTitle(text = "题库进度") }
            if (banks.isEmpty()) {
                item { Text("暂无题库", color = MiuixTheme.colorScheme.onSurfaceVariantSummary) }
            }
            items(banks, key = { it.bankKey }) { bank ->
                val done = answered[bank.bankKey] ?: 0
                Card(insideMargin = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bank.name, Modifier.weight(1f), style = MiuixTheme.textStyles.body2)
                        IconButton(onClick = { deleteKey = bank.bankKey }, Modifier.size(28.dp)) {
                            Icon(
                                Icons.Default.Delete, "删除题库", Modifier.size(18.dp),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { if (bank.questionCount > 0) done.toFloat() / bank.questionCount else 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "$done / ${bank.questionCount} 题" +
                                if (bank.questionCount > 0) "（${done * 100 / bank.questionCount}%）" else "",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            item { HorizontalDivider(); SmallTitle(text = "主题") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "跟随系统", "light" to "浅色", "dark" to "深色").forEach { (mode, label) ->
                        val selected = themeMode == mode
                        Button(
                            onClick = { scope.launch { settings.setThemeMode(mode) } },
                            colors = if (selected) ButtonDefaults.buttonColors(
                                color = MiuixTheme.colorScheme.primary,
                                contentColor = MiuixTheme.colorScheme.onPrimary,
                            ) else ButtonDefaults.buttonColors(),
                        ) { Text(label) }
                    }
                }
            }

            item { HorizontalDivider(); SmallTitle(text = "数据管理") }
            item {
                Button(onClick = { backupLauncher.launch("BlueGeneLocal_备份.json") }, Modifier.fillMaxWidth()) {
                    Text("备份答题数据（JSON）")
                }
            }
            item {
                Button(
                    onClick = { restoreLauncher.launch(arrayOf("application/json", "application/octet-stream")) },
                    Modifier.fillMaxWidth(),
                ) { Text("从备份恢复") }
            }
            item {
                Button(
                    onClick = { shareQuestionBankSpec(context) },
                    Modifier.fillMaxWidth(),
                ) { Text("分享题库 ZIP 制作规范（MD）") }
            }
            item {
                Button(
                    onClick = { showClear = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = if (isDark) {
                        ButtonDefaults.buttonColors(
                            color = MiuixTheme.colorScheme.errorContainer,
                            contentColor = MiuixTheme.colorScheme.onErrorContainer,
                        )
                    } else {
                        // 浅色模式下默认 errorContainer 偏浅，加深为更醒目的粉红底 + 深红字
                        ButtonDefaults.buttonColors(
                            color = Color(0xFFF2B8B5),
                            contentColor = Color(0xFF701616),
                        )
                    },
                ) { Text("清空全部刷题记录（保留题库/收藏/斩题）") }
            }

            item { HorizontalDivider(); SmallTitle(text = "关于") }
            item {
                Text(
                    "BlueGeneLocal ${BuildConfig.VERSION_NAME}\n开源免费的本地刷题应用 · 完全离线 · 支持自定义题库 ZIP 导入\n支持纯文字单选题与多选题 · Miuix 界面",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    WindowDialog(
        show = showClear,
        title = "清空刷题记录？",
        summary = "将删除全部答题记录、错题本与刷题进度，题库、收藏和斩题标记保留。建议先备份。",
        onDismissRequest = { showClear = false },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton("取消", onClick = { showClear = false })
            Spacer(Modifier.width(8.dp))
            TextButton("清空", onClick = {
                showClear = false
                scope.launch { repo.clearRecords(); snackbar.showSnackbar("已清空") }
            }, colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error))
        }
    }

    WindowDialog(
        show = deleteKey != null,
        title = "删除题库？",
        summary = "将删除该题库全部题目。",
        onDismissRequest = { deleteKey = null },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton("取消", onClick = { deleteKey = null })
            Spacer(Modifier.width(8.dp))
            TextButton("删除", onClick = {
                val key = deleteKey
                deleteKey = null
                if (key != null) scope.launch { repo.deleteBank(key) }
            }, colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error))
        }
    }
}
