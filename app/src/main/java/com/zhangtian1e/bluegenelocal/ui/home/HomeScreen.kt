package com.zhangtian1e.bluegenelocal.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AssignmentLate
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhangtian1e.bluegenelocal.data.local.SettingsStore
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import com.zhangtian1e.bluegenelocal.ui.banks.BankListScreen
import com.zhangtian1e.bluegenelocal.ui.component.FloatingBottomBar
import com.zhangtian1e.bluegenelocal.ui.component.FloatingBottomBarItem
import com.zhangtian1e.bluegenelocal.ui.fav.FavScreen
import com.zhangtian1e.bluegenelocal.ui.mine.MineScreen
import com.zhangtian1e.bluegenelocal.ui.wrong.WrongScreen
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 主界面：4 个 Tab + KernelSU 管理器同款 FloatingBottomBar（iOS 液态玻璃导航）。
 * 背景由 layerBackdrop 采样（不包含导航栏自身），导航栏悬浮于内容之上。
 * 不支持 RuntimeShader 的设备回退为 GlassNavigationBar 平面样式。
 */
@Composable
fun HomeScreen(
    repo: BankRepository,
    settings: SettingsStore,
    onOpenBank: (String) -> Unit,
    onQuiz: (String) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val backdrop = rememberLayerBackdrop()
    val items = remember {
        listOf(
            GlassNavigationItem(Icons.AutoMirrored.Filled.MenuBook, "题库"),
            GlassNavigationItem(Icons.Default.AssignmentLate, "错题本"),
            GlassNavigationItem(Icons.Default.Star, "收藏"),
            GlassNavigationItem(Icons.Default.Person, "我的"),
        )
    }

    Box(Modifier.fillMaxSize()) {
        // 背景采样层：不透明背景 + 页面内容，不含玻璃导航栏，避免自采样
        Box(
            Modifier
                .matchParentSize()
                .layerBackdrop(backdrop)
                .background(MiuixTheme.colorScheme.background),
        ) {
            when (tab) {
                0 -> BankListScreen(repo, onOpenBank)
                1 -> WrongScreen(repo, onQuiz)
                2 -> FavScreen(repo, onQuiz)
                3 -> MineScreen(repo, settings)
            }
        }

        if (isRuntimeShaderSupported()) {
            val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                .let { inset -> if (inset != 0.dp) 8.dp + inset else 28.dp }
            FloatingBottomBar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 28.dp, end = 28.dp, bottom = bottomPadding),
                selectedIndex = tab,
                onSelected = { tab = it },
                backdrop = backdrop,
                tabsCount = items.size,
                isBlurEnabled = true,
            ) { activateTab ->
                items.forEachIndexed { index, item ->
                    FloatingBottomBarItem(
                        selected = tab == index,
                        onClick = { activateTab(index) },
                        modifier = Modifier.defaultMinSize(minWidth = 64.dp),
                    ) {
                        // 图标与文字颜色取自 LocalContentColor，透镜内的副本会自动变为主题色
                        Icon(imageVector = item.icon, contentDescription = item.label)
                        Text(
                            text = item.label ?: "",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        } else {
            GlassNavigationBar(
                items = items,
                selectedIndex = tab,
                onSelect = { tab = it },
                backdrop = null,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }
}
