package com.quewan.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * quewan 设计 token：颜色。
 * 浅色基底 #F7F7FA / 深色基底 #0E0E12；强调色 iOS 蓝 #0A84FF。
 * 内容区一律纯色（不透玻璃），玻璃只出现在悬浮层（底栏等）。
 */
@Immutable
data class QuewanColors(
    /** 页面基底色（浅 #F7F7FA / 深 #0E0E12）。 */
    val background: Color,
    /** 卡片 / 降级玻璃面板底色。 */
    val surface: Color,
    /** 次级容器色。 */
    val surfaceContainer: Color,
    /** 主文本色。 */
    val onSurface: Color,
    /** 次级文本 / 未选中图标色。 */
    val onSurfaceVariant: Color,
    /** 强调色 #0A84FF。 */
    val accent: Color,
    /** 强调色之上的文本/图标色。 */
    val onAccent: Color,
    /** 玻璃表面可读性 tint（onDrawSurface 半透明基底）。 */
    val glassTint: Color,
    /** 玻璃层前景主色（玻璃件上的主要图标/文本，如搜索件常态图标）。 */
    val onGlassPrimary: Color,
    /** 玻璃层前景次级色（玻璃件上的未选中项）。 */
    val onGlassSecondary: Color,
    /** 玻璃关闭降级时实色件的描边色（1dp）。 */
    val outlineVariant: Color,
    /** 分割线色。 */
    val divider: Color,
)

/** 圆角阶梯：8 / 12 / 16 / 24。 */
@Immutable
data class QuewanShapes(
    val small: Dp = 8.dp,
    val medium: Dp = 12.dp,
    val large: Dp = 16.dp,
    val extraLarge: Dp = 24.dp,
)

val LightColors = QuewanColors(
    background = Color(0xFFF7F7FA),
    surface = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF0F0F4),
    onSurface = Color(0xFF1A1A1E),
    onSurfaceVariant = Color(0xFF8A8A93),
    accent = Color(0xFF0A84FF),
    onAccent = Color(0xFFFFFFFF),
    glassTint = Color(0x59FFFFFF),
    onGlassPrimary = Color(0xFF1A1A1E),
    onGlassSecondary = Color(0x991A1A1E),
    outlineVariant = Color(0xFFDBDBE1),
    divider = Color(0x1F000000),
)

val DarkColors = QuewanColors(
    background = Color(0xFF0E0E12),
    surface = Color(0xFF1C1C22),
    surfaceContainer = Color(0xFF232329),
    onSurface = Color(0xFFF2F2F6),
    onSurfaceVariant = Color(0xFF8A8A93),
    accent = Color(0xFF0A84FF),
    onAccent = Color(0xFFFFFFFF),
    glassTint = Color(0x730E0E12),
    onGlassPrimary = Color(0xFFF2F2F6),
    onGlassSecondary = Color(0x99F2F2F6),
    outlineVariant = Color(0xFF34343C),
    divider = Color(0x1FFFFFFF),
)

val LocalQuewanColors = staticCompositionLocalOf { LightColors }
val LocalQuewanShapes = staticCompositionLocalOf { QuewanShapes() }

/** quewan 主题入口：跟随系统深浅色，同时桥接 Material3 以便直接使用其组件。 */
@Composable
fun QuewanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val shapes = QuewanShapes()
    CompositionLocalProvider(
        LocalQuewanColors provides colors,
        LocalQuewanShapes provides shapes,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) {
                darkColorScheme(
                    primary = colors.accent,
                    background = colors.background,
                    surface = colors.surface,
                    onSurface = colors.onSurface,
                )
            } else {
                lightColorScheme(
                    primary = colors.accent,
                    background = colors.background,
                    surface = colors.surface,
                    onSurface = colors.onSurface,
                )
            },
            content = content,
        )
    }
}

/** 设计 token 统一访问入口：QuewanTheme.colors / QuewanTheme.shapes。 */
object QuewanTheme {
    val colors: QuewanColors
        @Composable get() = LocalQuewanColors.current

    val shapes: QuewanShapes
        @Composable get() = LocalQuewanShapes.current
}
