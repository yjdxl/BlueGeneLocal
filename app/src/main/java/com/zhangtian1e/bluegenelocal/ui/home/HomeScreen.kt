package com.zhangtian1e.bluegenelocal.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AssignmentLate
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import com.zhangtian1e.bluegenelocal.ui.banks.BankListScreen
import com.zhangtian1e.bluegenelocal.ui.component.FloatingBottomBar
import com.zhangtian1e.bluegenelocal.ui.component.FloatingBottomBarItem
import com.zhangtian1e.bluegenelocal.ui.fav.FavScreen
import com.zhangtian1e.bluegenelocal.ui.mine.MineScreen
import com.zhangtian1e.bluegenelocal.ui.wrong.WrongScreen
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

/**
 * 主界面：4 个一级页面 + KernelSU 管理器同款 FloatingBottomBar。
 * 一级页面禁用左右滑动，只能通过底部 Tab 栏切换；切换与“返回首个 Tab”统一使用 Miuix 弹簧曲线。
 */
@Composable
fun HomeScreen(
    repo: BankRepository,
    onOpenBank: (String) -> Unit,
    onQuiz: (String) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val backdrop = rememberLayerBackdrop()
    val items = remember {
        listOf(
            GlassNavigationItem(Icons.AutoMirrored.Filled.MenuBook, "题库"),
            GlassNavigationItem(Icons.Default.AssignmentLate, "错题本"),
            GlassNavigationItem(Icons.Default.Star, "收藏"),
            GlassNavigationItem(Icons.Default.Person, "我的"),
        )
    }
    val pager = rememberPagerState(initialPage = tab, pageCount = { items.size })

    fun selectTab(index: Int) {
        if (index !in items.indices) return
        if (tab != index) tab = index
        scope.launch { pager.springAnimateToPage(index) }
    }

    // 点击跨多个 Tab 时，currentPage 会依次经过中间页；若同步给底部导航，
    // 玻璃球会被反复改目标并出现抽搐。只在 Pager 稳定后回写切换结果。
    LaunchedEffect(pager.settledPage) {
        if (tab != pager.settledPage) tab = pager.settledPage
    }

    // KernelSU：不在首个主 Tab 时，系统返回先带动画回到首页，而不是直接退出应用。
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = tab != 0,
        onBackCompleted = { selectTab(0) },
    )

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pager,
            modifier = Modifier
                .matchParentSize()
                .layerBackdrop(backdrop)
                .background(MiuixTheme.colorScheme.background),
            beyondViewportPageCount = items.size - 1,
            // 一级页面禁止左右滑动切换，只允许底部 Tab 栏（点击/拖动）和系统返回触发切换。
            userScrollEnabled = false,
            overscrollEffect = null,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pager,
                snapAnimationSpec = PagerNavigationSpringSpec,
            ),
        ) { page ->
            when (page) {
                0 -> BankListScreen(repo, onOpenBank)
                1 -> WrongScreen(repo, onQuiz)
                2 -> FavScreen(repo, onQuiz)
                3 -> MineScreen(repo)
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
                onSelected = ::selectTab,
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
                onSelect = ::selectTab,
                backdrop = null,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }
}
