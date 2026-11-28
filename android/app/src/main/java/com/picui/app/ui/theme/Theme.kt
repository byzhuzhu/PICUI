package com.picui.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 配色与 Web 端共用一套 tokens（见 public/css/design.css 与首页 design.css）：
 * 亮色 bg #f5f7fa / surface #ffffff / accent #0284c7，暗色 bg #070b11 / surface #0d1520 / accent #38bdf8。
 * 界面 90% 保持中性，只用品牌蓝做主按钮、焦点与链接；不出现紫色。
 */
private val LightColors = lightColorScheme(
    // 2026-11-26：对齐网站 pc-* 令牌（品牌蓝 #165DFF / 画布 #F7F8FA / 发丝边 #E5E6EB）
    primary = Color(0xFF165DFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8F3FF),
    onPrimaryContainer = Color(0xFF0E42D2),
    secondary = Color(0xFF4080FF),
    onSecondary = Color.White,
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF1D2129),
    surface = Color.White,
    onSurface = Color(0xFF1D2129),
    surfaceVariant = Color(0xFFF2F3F5),
    onSurfaceVariant = Color(0xFF4E5969),
    outline = Color(0xFFE5E6EB),
    outlineVariant = Color(0xFFF2F3F5),
    error = Color(0xFFF53F3F),
    errorContainer = Color(0xFFFFECE8),
    onErrorContainer = Color(0xFFCB2634),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3C7EFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF16305E),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFF5A93FF),
    onSecondary = Color(0xFF08202F),
    background = Color(0xFF17171A),
    onBackground = Color(0xFFF7F8FA),
    surface = Color(0xFF1D1D20),
    onSurface = Color(0xFFF7F8FA),
    surfaceVariant = Color(0xFF2E2E30),
    onSurfaceVariant = Color(0xFFA9AEB8),
    outline = Color(0xFF343436),
    outlineVariant = Color(0xFF2E2E30),
    error = Color(0xFFF76560),
    errorContainer = Color(0xFF3B1E1E),
    onErrorContainer = Color(0xFFFFD6D6),
)

@Composable
fun PicuiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
