package com.zhangtian1e.bluegenelocal.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme

/**
 * 高对比度深色主题：主按钮采用亮蓝底深色字，
 * 同时提高摘要、次级操作、禁用文字与容器边界的亮度。
 */
private fun highContrastDarkColors() = darkColorScheme(
    primary = Color(0xFF4DA3FF),
    onPrimary = Color(0xFF061421),
    primaryVariant = Color(0xFF79BCFF),
    onPrimaryVariant = Color(0xFF071A2B),
    error = Color(0xFFFF6B61),
    onError = Color(0xFF3A0805),
    errorContainer = Color(0xFF5A1717),
    onErrorContainer = Color(0xFFFFE1DE),
    disabledPrimary = Color(0xFF334155),
    disabledOnPrimary = Color(0xFFAAB6C6),
    disabledPrimaryButton = Color(0xFF334155),
    disabledOnPrimaryButton = Color(0xFFAAB6C6),
    disabledPrimarySlider = Color(0xFF64748B),
    primaryContainer = Color(0xFF9BCFFF),
    onPrimaryContainer = Color(0xFF06233F),
    secondary = Color(0xFF4B5563),
    onSecondary = Color(0xFFFFFFFF),
    secondaryVariant = Color(0xFF3B4656),
    onSecondaryVariant = Color(0xFFF3F4F6),
    disabledSecondary = Color(0xFF343B47),
    disabledOnSecondary = Color(0xFFB6C0CF),
    disabledSecondaryVariant = Color(0xFF343B47),
    disabledOnSecondaryVariant = Color(0xFFAAB4C5),
    secondaryContainer = Color(0xFF34465E),
    onSecondaryContainer = Color(0xFFE6EEF8),
    secondaryContainerVariant = Color(0xFF3B4656),
    onSecondaryContainerVariant = Color(0xFFD7DEE8),
    tertiaryContainer = Color(0xFF17365E),
    onTertiaryContainer = Color(0xFFB9DCFF),
    tertiaryContainerVariant = Color(0xFF263A53),
    background = Color(0xFF121212),
    onBackground = Color(0xFFF8FAFC),
    onBackgroundVariant = Color(0xFFAAB4C5),
    surface = Color(0xFF181A1F),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1F232B),
    onSurfaceSecondary = Color(0xFFD1D5DB),
    onSurfaceVariantSummary = Color(0xFFB6C0CF),
    onSurfaceVariantActions = Color(0xFFB6C0CF),
    disabledOnSurface = Color(0xFF8F9BAE),
    surfaceContainer = Color(0xFF1F232B),
    onSurfaceContainer = Color(0xFFF8FAFC),
    onSurfaceContainerVariant = Color(0xFFC3CBD8),
    surfaceContainerHigh = Color(0xFF2A303A),
    onSurfaceContainerHigh = Color(0xFFC3CBD8),
    surfaceContainerHighest = Color(0xFF343C48),
    onSurfaceContainerHighest = Color(0xFFFFFFFF),
    outline = Color(0xFF8A96A8),
    dividerLine = Color(0xFF64748B),
    windowDimming = Color(0xB3000000),
    sliderKeyPoint = Color(0x99AAB4C5),
    sliderKeyPointForeground = Color(0xFF8CC8FF),
    sliderBackground = Color(0x4DFFFFFF),
)

/**
 * 应用唯一主题：固定使用高对比度深色色板，不读取系统或用户主题偏好。
 */
@Composable
fun BlueGeneLocalTheme(content: @Composable () -> Unit) {
    val controller = remember {
        ThemeController(
            colorSchemeMode = ColorSchemeMode.Dark,
            darkColors = highContrastDarkColors(),
        )
    }
    MiuixTheme(controller = controller, content = content)
}
