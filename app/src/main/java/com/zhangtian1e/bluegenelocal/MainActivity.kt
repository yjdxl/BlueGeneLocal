package com.zhangtian1e.bluegenelocal

import android.app.Application
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import com.zhangtian1e.bluegenelocal.data.startup.AppStartup
import com.zhangtian1e.bluegenelocal.ui.banks.BankDetailScreen
import com.zhangtian1e.bluegenelocal.ui.home.HomeScreen
import com.zhangtian1e.bluegenelocal.ui.quiz.QuizScreen
import com.zhangtian1e.bluegenelocal.ui.quiz.QuizViewModel
import com.zhangtian1e.bluegenelocal.ui.theme.BlueGeneLocalTheme
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 与 KernelSU 管理器一致的 Miuix 类型安全导航键。 */
@Serializable
sealed interface AppRoute : NavKey {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data class Bank(val bankKey: String) : AppRoute

    @Serializable
    data class Quiz(
        val bankKey: String,
        val mode: String,
        val source: String,
        val count: Int,
        val order: String,
        val limit: Int,
    ) : AppRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val repo = remember { BankRepository(applicationContext) }
            var startupReady by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                // 冷启动任务（内置题库初始化 + 全局选项乱序）每个应用进程只执行一次。
                AppStartup.await(applicationContext)
                startupReady = true
            }

            BlueGeneLocalTheme {
                if (!startupReady) {
                    // 乱序完成前只显示纯色背景，避免页面读到乱序一半的数据。
                    Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background))
                } else {
                    val backStack = rememberNavBackStack<AppRoute>(AppRoute.Home)
                    val swipeDismiss = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
                        NavSwipeDirection.RightToLeft
                    } else {
                        NavSwipeDirection.LeftToRight
                    }

                    fun push(route: AppRoute) {
                        // 与 KernelSU Navigator.push 一致，避免连点产生重复页面。
                        if (route !in backStack) backStack.add(route)
                    }

                    NavDisplay(
                        backStack = backStack,
                        effects = NavDisplayEffects(cornerClipRadius = rememberNavSystemCornerRadius()),
                        onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                    ) {
                        entry<AppRoute.Home>(swipeDismiss = swipeDismiss) {
                            HomeScreen(
                                repo = repo,
                                onOpenBank = { push(AppRoute.Bank(it)) },
                                onQuiz = { push(parseQuizRoute(it)) },
                            )
                        }
                        entry<AppRoute.Bank>(swipeDismiss = swipeDismiss) { route ->
                            BankDetailScreen(
                                repo = repo,
                                bankKey = route.bankKey,
                                onQuiz = { push(parseQuizRoute(it)) },
                                onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                            )
                        }
                        entry<AppRoute.Quiz>(swipeDismiss = swipeDismiss) { route ->
                            val app = LocalContext.current.applicationContext as Application
                            val vm: QuizViewModel = viewModel(key = route.toString()) {
                                QuizViewModel(app, SavedStateHandle(mapOf(
                                    "bankKey" to route.bankKey,
                                    "mode" to route.mode,
                                    "source" to route.source,
                                    "count" to route.count.toString(),
                                    "order" to route.order,
                                    "limit" to route.limit.toString(),
                                )))
                            }
                            QuizScreen(
                                vm = vm,
                                onExit = { if (backStack.size > 1) backStack.removeLastOrNull() },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseQuizRoute(value: String): AppRoute.Quiz {
    val parts = value.split('/')
    require(parts.size == 7 && parts[0] == "quiz") { "无效的刷题路由：$value" }
    return AppRoute.Quiz(
        bankKey = parts[1],
        mode = parts[2],
        source = parts[3],
        count = parts[4].toIntOrNull() ?: -1,
        order = parts[5],
        limit = parts[6].toIntOrNull() ?: 0,
    )
}