package com.zhangtian1e.bluegenelocal.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * 应用主题：Miuix（HyperOS 风格）。
 * themeMode: system / light / dark，由设置页持久化。
 */
@Composable
fun BlueGeneLocalTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit,
) {
    val controller = remember(themeMode) {
        ThemeController(
            colorSchemeMode = when (themeMode) {
                "light" -> ColorSchemeMode.Light
                "dark" -> ColorSchemeMode.Dark
                else -> ColorSchemeMode.System
            },
        )
    }
    MiuixTheme(controller = controller, content = content)
}
