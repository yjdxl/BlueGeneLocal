package com.zhangtian1e.bluegenelocal.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * 高对比度浅色主题：正文与主要文字组合以 WCAG AA 为基线，
 * 蓝色主按钮使用白字，浅色答案容器使用深色文字。
 */
private fun highContrastLightColors() = lightColorScheme(
    primary = Color(0xFF0066CC),
    onPrimary = Color(0xFFFFFFFF),
    primaryVariant = Color(0xFF0057B8),
    onPrimaryVariant = Color(0xFFFFFFFF),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF7F1D1D),
    disabledPrimary = Color(0xFFCBD5E1),
    disabledOnPrimary = Color(0xFF334155),
    disabledPrimaryButton = Color(0xFFCBD5E1),
    disabledOnPrimaryButton = Color(0xFF334155),
    disabledPrimarySlider = Color(0xFF94A3B8),
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF003B70),
    secondary = Color(0xFF4B5563),
    onSecondary = Color(0xFFFFFFFF),
    secondaryVariant = Color(0xFFE5E7EB),
    onSecondaryVariant = Color(0xFF1F2937),
    disabledSecondary = Color(0xFFE5E7EB),
    disabledOnSecondary = Color(0xFF4B5563),
    disabledSecondaryVariant = Color(0xFFE5E7EB),
    disabledOnSecondaryVariant = Color(0xFF4B5563),
    secondaryContainer = Color(0xFFD7E3F4),
    onSecondaryContainer = Color(0xFF1F2937),
    secondaryContainerVariant = Color(0xFFE5E7EB),
    onSecondaryContainerVariant = Color(0xFF374151),
    tertiaryContainer = Color(0xFFDCEBFF),
    onTertiaryContainer = Color(0xFF003B70),
    tertiaryContainerVariant = Color(0xFFEAF2FF),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111827),
    onBackgroundVariant = Color(0xFF4B5563),
    surface = Color(0xFFF3F4F6),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceSecondary = Color(0xFF374151),
    onSurfaceVariantSummary = Color(0xFF4B5563),
    onSurfaceVariantActions = Color(0xFF4B5563),
    disabledOnSurface = Color(0xFF4B5563),
    surfaceContainer = Color(0xFFFFFFFF),
    onSurfaceContainer = Color(0xFF111827),
    onSurfaceContainerVariant = Color(0xFF4B5563),
    surfaceContainerHigh = Color(0xFFE5E7EB),
    onSurfaceContainerHigh = Color(0xFF374151),
    surfaceContainerHighest = Color(0xFFD1D5DB),
    onSurfaceContainerHighest = Color(0xFF111827),
    outline = Color(0xFF6B7280),
    dividerLine = Color(0xFF7C8798),
    windowDimming = Color(0x73000000),
    sliderKeyPoint = Color(0xFF737F90),
    sliderKeyPointForeground = Color(0xFF005FCC),
    sliderBackground = Color(0x33000000),
)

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
 * 应用主题：Miuix（HyperOS 风格），显式使用固定高对比度色板。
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
            lightColors = highContrastLightColors(),
            darkColors = highContrastDarkColors(),
        )
    }
    MiuixTheme(controller = controller, content = content)
}
