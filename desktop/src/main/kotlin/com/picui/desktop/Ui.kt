package com.picui.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import java.util.Properties
import kotlin.math.min

// ---------------------------------------------------------------------------
// 主题：统一的色板、圆角、间距与控件风格
// ---------------------------------------------------------------------------

@androidx.compose.runtime.Immutable
data class PicuiColors(
    val dark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val surfaceHover: Color,
    val ink: Color,
    val inkSoft: Color,
    val sub: Color,
    val line: Color,
    val lineSoft: Color,
    val accent: Color,
    val accent2: Color,
    val accentSoft: Color,
    val success: Color,
    val successSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val shadow: Color,
)

private val LightColors = PicuiColors(
    dark = false,
    // 2026-11-26：对齐 Semi Design 令牌（#0064FF / #F7F8FA / #E5E6EB）
    bgTop = Color(0xFFF7F8FA),
    bgBottom = Color(0xFFF2F3F5),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFF7F8FA),
    surfaceHover = Color(0xFFF2F3F5),
    ink = Color(0xFF1D2129),
    inkSoft = Color(0xFF4E5969),
    sub = Color(0xFF86909C),
    line = Color(0xFFE5E6EB),
    lineSoft = Color(0xFFF2F3F5),
    accent = Color(0xFF0064FF),
    accent2 = Color(0xFF3C7BFF),
    accentSoft = Color(0xFFE8F3FF),
    success = Color(0xFF00B42A),
    successSoft = Color(0xFFE8FFEA),
    danger = Color(0xFFF53F3F),
    dangerSoft = Color(0xFFFFECE8),
    warn = Color(0xFFFF7D00),
    warnSoft = Color(0xFFFFF7E8),
    shadow = Color(0x140E1A26),
)

private val DarkColors = PicuiColors(
    dark = true,
    bgTop = Color(0xFF17171A),
    bgBottom = Color(0xFF1D1D20),
    surface = Color(0xFF1D1D20),
    surfaceAlt = Color(0xFF232324),
    surfaceHover = Color(0xFF2E2E30),
    ink = Color(0xFFF7F8FA),
    inkSoft = Color(0xFFC9CDD4),
    sub = Color(0xFFA9AEB8),
    line = Color(0xFF333335),
    lineSoft = Color(0xFF2E2E30),
    accent = Color(0xFF3C7EFF),
    accent2 = Color(0xFF5A93FF),
    accentSoft = Color(0xFF16305E),
    success = Color(0xFF23C343),
    successSoft = Color(0xFF1A2C1E),
    danger = Color(0xFFF76560),
    dangerSoft = Color(0xFF331A1C),
    warn = Color(0xFFFF9A2E),
    warnSoft = Color(0xFF332810),
    shadow = Color(0x66000000),
)

val LocalPicuiColors = staticCompositionLocalOf { LightColors }

@Composable
fun P(): PicuiColors = LocalPicuiColors.current

@Composable
fun PicuiTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    val p = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.accent,
            onPrimary = Color(0xFF04121C),
            primaryContainer = p.accentSoft,
            onPrimaryContainer = p.ink,
            background = p.bgBottom,
            onBackground = p.ink,
            surface = p.surface,
            onSurface = p.ink,
            surfaceVariant = p.surfaceAlt,
            onSurfaceVariant = p.sub,
            outline = p.line,
            error = p.danger,
        )
    } else {
        lightColorScheme(
            primary = p.accent,
            onPrimary = Color.White,
            primaryContainer = p.accentSoft,
            onPrimaryContainer = p.ink,
            background = p.bgBottom,
            onBackground = p.ink,
            surface = p.surface,
            onSurface = p.ink,
            surfaceVariant = p.surfaceAlt,
            onSurfaceVariant = p.sub,
            outline = p.line,
            error = p.danger,
        )
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalPicuiColors provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

// ---------------------------------------------------------------------------
// 本地偏好
// ---------------------------------------------------------------------------

data class Prefs(
    val dark: Boolean = false,
    val closeToTray: Boolean = true,
    val autoCopy: Boolean = true,
    val autoCheckUpdate: Boolean = true,
    val notifyUpload: Boolean = true,
    val notifyPayment: Boolean = true,
    val defaultPermission: Int = 0,
    val defaultAlbumId: Long? = null,
    val defaultStrategyId: Int? = null,
) {
    companion object {
        private fun file(): File {
            val base = System.getenv("APPDATA") ?: System.getProperty("user.home")
            return File(base, "PICUI").apply { mkdirs() }.resolve("prefs.properties")
        }

        fun load(): Prefs = runCatching {
            val f = file()
            if (!f.exists()) return Prefs()
            val p = Properties().apply { f.inputStream().use { load(it) } }
            Prefs(
                dark = p.getProperty("dark", "0") == "1",
                closeToTray = p.getProperty("closeToTray", "1") == "1",
                autoCopy = p.getProperty("autoCopy", "1") == "1",
                autoCheckUpdate = p.getProperty("autoCheckUpdate", "1") == "1",
                notifyUpload = p.getProperty("notifyUpload", "1") == "1",
                notifyPayment = p.getProperty("notifyPayment", "1") == "1",
                defaultPermission = p.getProperty("defaultPermission", "0").toIntOrNull() ?: 0,
                defaultAlbumId = p.getProperty("defaultAlbumId")?.toLongOrNull(),
                defaultStrategyId = p.getProperty("defaultStrategyId")?.toIntOrNull(),
            )
        }.getOrDefault(Prefs())

        fun save(prefs: Prefs) {
            runCatching {
                val p = Properties()
                p.setProperty("dark", if (prefs.dark) "1" else "0")
                p.setProperty("closeToTray", if (prefs.closeToTray) "1" else "0")
                p.setProperty("autoCopy", if (prefs.autoCopy) "1" else "0")
                p.setProperty("autoCheckUpdate", if (prefs.autoCheckUpdate) "1" else "0")
                p.setProperty("notifyUpload", if (prefs.notifyUpload) "1" else "0")
                p.setProperty("notifyPayment", if (prefs.notifyPayment) "1" else "0")
                p.setProperty("defaultPermission", prefs.defaultPermission.toString())
                p.setProperty("defaultAlbumId", prefs.defaultAlbumId?.toString() ?: "")
                p.setProperty("defaultStrategyId", prefs.defaultStrategyId?.toString() ?: "")
                file().outputStream().use { p.store(it, "PICUI desktop preferences") }
            }
        }

        fun dataDir(): File {
            val base = System.getenv("APPDATA") ?: System.getProperty("user.home")
            return File(base, "PICUI").apply { mkdirs() }
        }
    }
}

// ---------------------------------------------------------------------------
// 线性图标（自绘，统一 1.7dp 线宽，避免引入几十 MB 的图标包）
// ---------------------------------------------------------------------------

enum class Glyph {
    Upload, Gallery, Album, Share, Crown, Order, Ticket, Shield, User, Settings,
    Bell, Palette, Info, Logout, Search, Check, Copy, Qr, Close, ChevronRight,
    Refresh, Cloud, Spark, Download, Sun, Moon, Warning, Plus, Minus, Trash, Link, Wallet,
}

@Composable
fun GlyphIcon(
    kind: Glyph,
    tint: Color,
    size: Dp = 18.dp,
    stroke: Dp = 1.7.dp,
) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val w = stroke.toPx()
        fun o(x: Float, y: Float) = Offset(x * s, y * s)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, o(x1, y1), o(x2, y2), strokeWidth = w, cap = StrokeCap.Round)

        fun path(block: Path.() -> Unit, close: Boolean = false) {
            val p = Path().apply(block)
            if (close) p.close()
            drawPath(p, tint, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        val st = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            Glyph.Upload -> {
                line(12f, 16f, 12f, 4.5f)
                line(7.8f, 8.6f, 12f, 4.5f)
                line(16.2f, 8.6f, 12f, 4.5f)
                path({ moveTo(4.5f * s, 15f * s); lineTo(4.5f * s, 18.4f * s); lineTo(19.5f * s, 18.4f * s); lineTo(19.5f * s, 15f * s) })
            }
            Glyph.Gallery -> {
                drawRoundRect(tint, o(3.2f, 4.6f), androidx.compose.ui.geometry.Size(17.6f * s, 14.8f * s), CornerRadius(3f * s), style = st)
                drawCircle(tint, radius = 1.5f * s, center = o(8.6f, 9.4f), style = st)
                path({
                    moveTo(4.8f * s, 17.6f * s); lineTo(9.6f * s, 12.4f * s); lineTo(12.6f * s, 15.2f * s)
                    lineTo(15.2f * s, 12.2f * s); lineTo(19.2f * s, 16.6f * s)
                })
            }
            Glyph.Album -> {
                drawRoundRect(tint, o(6.4f, 3.2f), androidx.compose.ui.geometry.Size(11.2f * s, 15.4f * s), CornerRadius(2.4f * s), style = st)
                path({ moveTo(4.2f * s, 6.4f * s); lineTo(3.4f * s, 6.8f * s); lineTo(3.4f * s, 19.2f * s); lineTo(15.6f * s, 19.2f * s); lineTo(16.6f * s, 18.2f * s) })
                line(9.4f, 8.2f, 14.6f, 8.2f)
                line(9.4f, 11.4f, 14.6f, 11.4f)
            }
            Glyph.Share -> {
                drawCircle(tint, 2.4f * s, o(17.4f, 5.6f), style = st)
                drawCircle(tint, 2.4f * s, o(6.6f, 12f), style = st)
                drawCircle(tint, 2.4f * s, o(17.4f, 18.4f), style = st)
                line(8.7f, 10.8f, 15.3f, 6.8f)
                line(8.7f, 13.2f, 15.3f, 17.2f)
            }
            Glyph.Crown -> {
                path({
                    moveTo(5f * s, 18f * s); lineTo(19f * s, 18f * s)
                    moveTo(5f * s, 18f * s); lineTo(4f * s, 8.4f * s); lineTo(9f * s, 11.8f * s)
                    lineTo(12f * s, 6.2f * s); lineTo(15f * s, 11.8f * s); lineTo(20f * s, 8.4f * s)
                    lineTo(19f * s, 18f * s)
                })
            }
            Glyph.Order -> {
                drawRoundRect(tint, o(5f, 3.4f), androidx.compose.ui.geometry.Size(14f * s, 17.2f * s), CornerRadius(2.2f * s), style = st)
                line(8.2f, 8.2f, 15.8f, 8.2f)
                line(8.2f, 12f, 15.8f, 12f)
                line(8.2f, 15.8f, 13.2f, 15.8f)
            }
            Glyph.Ticket -> {
                drawRoundRect(tint, o(3.4f, 6f), androidx.compose.ui.geometry.Size(17.2f * s, 12f * s), CornerRadius(2.4f * s), style = st)
                line(9.4f, 6.2f, 9.4f, 17.8f)
                line(13.2f, 9.4f, 17.4f, 9.4f)
                line(13.2f, 13.2f, 17.4f, 13.2f)
            }
            Glyph.Shield -> {
                path({
                    moveTo(12f * s, 3.6f * s); lineTo(19f * s, 6.2f * s); lineTo(19f * s, 11.8f * s)
                    cubicTo(19f * s, 16.4f * s, 15.8f * s, 19.2f * s, 12f * s, 20.4f * s)
                    cubicTo(8.2f * s, 19.2f * s, 5f * s, 16.4f * s, 5f * s, 11.8f * s)
                    lineTo(5f * s, 6.2f * s); lineTo(12f * s, 3.6f * s)
                }, close = true)
                line(8.8f, 11.8f, 11.2f, 14.2f)
                line(11.2f, 14.2f, 15.4f, 9.4f)
            }
            Glyph.User -> {
                drawCircle(tint, 3.6f * s, o(12f, 8f), style = st)
                path({
                    moveTo(5.2f * s, 20f * s)
                    cubicTo(5.6f * s, 15.8f * s, 8.4f * s, 13.6f * s, 12f * s, 13.6f * s)
                    cubicTo(15.6f * s, 13.6f * s, 18.4f * s, 15.8f * s, 18.8f * s, 20f * s)
                })
            }
            Glyph.Settings -> {
                drawCircle(tint, 3.2f * s, o(12f, 12f), style = st)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val cx = 12f + 8.1f * kotlin.math.cos(a).toFloat()
                    val cy = 12f + 8.1f * kotlin.math.sin(a).toFloat()
                    drawCircle(tint, 1.25f * s, o(cx, cy), style = st)
                }
            }
            Glyph.Bell -> {
                path({
                    moveTo(6.4f * s, 16.4f * s)
                    cubicTo(7.4f * s, 15.2f * s, 7.6f * s, 13.8f * s, 7.6f * s, 11.6f * s)
                    cubicTo(7.6f * s, 8.4f * s, 9.4f * s, 6.2f * s, 12f * s, 6.2f * s)
                    cubicTo(14.6f * s, 6.2f * s, 16.4f * s, 8.4f * s, 16.4f * s, 11.6f * s)
                    cubicTo(16.4f * s, 13.8f * s, 16.6f * s, 15.2f * s, 17.6f * s, 16.4f * s)
                    lineTo(6.4f * s, 16.4f * s)
                }, close = true)
                line(12f, 3.8f, 12f, 5.8f)
                path({ moveTo(10.2f * s, 19f * s); cubicTo(10.6f * s, 20.4f * s, 13.4f * s, 20.4f * s, 13.8f * s, 19f * s) })
            }
            Glyph.Palette -> {
                path({
                    moveTo(12f * s, 3.8f * s)
                    cubicTo(7f * s, 3.8f * s, 3.8f * s, 7.2f * s, 3.8f * s, 12f * s)
                    cubicTo(3.8f * s, 16.8f * s, 7.2f * s, 20.2f * s, 12f * s, 20.2f * s)
                    cubicTo(13.6f * s, 20.2f * s, 14.4f * s, 19.2f * s, 14.4f * s, 18f * s)
                    cubicTo(14.4f * s, 17.2f * s, 14f * s, 16.6f * s, 14f * s, 15.8f * s)
                    cubicTo(14f * s, 14.8f * s, 14.8f * s, 14f * s, 15.8f * s, 14f * s)
                    lineTo(18f * s, 14f * s)
                    cubicTo(19.4f * s, 14f * s, 20.2f * s, 13f * s, 20.2f * s, 11.6f * s)
                    cubicTo(20.2f * s, 7.2f * s, 16.6f * s, 3.8f * s, 12f * s, 3.8f * s)
                }, close = true)
                drawCircle(tint, 1.15f * s, o(8.2f, 9.2f))
                drawCircle(tint, 1.15f * s, o(12f, 7.2f))
                drawCircle(tint, 1.15f * s, o(15.8f, 9.2f))
            }
            Glyph.Info -> {
                drawCircle(tint, 8.2f * s, o(12f, 12f), style = st)
                line(12f, 11f, 12f, 16.4f)
                drawCircle(tint, 1.05f * s, o(12f, 7.8f))
            }
            Glyph.Logout -> {
                path({
                    moveTo(10f * s, 4.8f * s); lineTo(5.4f * s, 4.8f * s); lineTo(5.4f * s, 19.2f * s); lineTo(10f * s, 19.2f * s)
                })
                line(10.6f, 12f, 19.4f, 12f)
                line(16.2f, 8.8f, 19.4f, 12f)
                line(16.2f, 15.2f, 19.4f, 12f)
            }
            Glyph.Search -> {
                drawCircle(tint, 6f * s, o(10.8f, 10.8f), style = st)
                line(15.2f, 15.2f, 20f, 20f)
            }
            Glyph.Check -> {
                line(5.2f, 12.6f, 9.8f, 17.2f)
                line(9.8f, 17.2f, 18.8f, 6.8f)
            }
            Glyph.Copy -> {
                drawRoundRect(tint, o(8.4f, 8.4f), androidx.compose.ui.geometry.Size(11.6f * s, 11.6f * s), CornerRadius(2.2f * s), style = st)
                path({ moveTo(15.6f * s, 6.2f * s); lineTo(15.6f * s, 4.6f * s); lineTo(4.6f * s, 4.6f * s); lineTo(4.6f * s, 15.6f * s); lineTo(6.4f * s, 15.6f * s) })
            }
            Glyph.Qr -> {
                drawRoundRect(tint, o(3.6f, 3.6f), androidx.compose.ui.geometry.Size(6f * s, 6f * s), CornerRadius(1.2f * s), style = st)
                drawRoundRect(tint, o(14.4f, 3.6f), androidx.compose.ui.geometry.Size(6f * s, 6f * s), CornerRadius(1.2f * s), style = st)
                drawRoundRect(tint, o(3.6f, 14.4f), androidx.compose.ui.geometry.Size(6f * s, 6f * s), CornerRadius(1.2f * s), style = st)
                line(14.4f, 14.6f, 17.4f, 14.6f)
                line(20.4f, 14.6f, 20.4f, 20.4f)
                line(14.4f, 17.8f, 14.4f, 20.4f)
                line(17.6f, 20.4f, 20.4f, 20.4f)
                line(17.6f, 17.6f, 17.6f, 17.6f)
            }
            Glyph.Close -> {
                line(6f, 6f, 18f, 18f)
                line(18f, 6f, 6f, 18f)
            }
            Glyph.ChevronRight -> {
                line(9.6f, 6f, 15.6f, 12f)
                line(15.6f, 12f, 9.6f, 18f)
            }
            Glyph.Refresh -> {
                drawArc(
                    tint, startAngle = -60f, sweepAngle = 280f, useCenter = false,
                    topLeft = o(4.2f, 4.2f), size = androidx.compose.ui.geometry.Size(15.6f * s, 15.6f * s),
                    style = Stroke(width = w, cap = StrokeCap.Round),
                )
                line(18.2f, 4.2f, 18.2f, 8.6f)
                line(18.2f, 8.6f, 13.8f, 8.6f)
            }
            Glyph.Cloud -> {
                path({
                    moveTo(7.4f * s, 18f * s)
                    cubicTo(4.6f * s, 18f * s, 3.2f * s, 15.8f * s, 3.6f * s, 13.4f * s)
                    cubicTo(4f * s, 11f * s, 6f * s, 9.8f * s, 8f * s, 10f * s)
                    cubicTo(8.8f * s, 6.8f * s, 11.4f * s, 5.2f * s, 14f * s, 6f * s)
                    cubicTo(16.2f * s, 6.6f * s, 17.6f * s, 8.4f * s, 17.8f * s, 10.4f * s)
                    cubicTo(19.8f * s, 10.6f * s, 20.8f * s, 12.4f * s, 20.4f * s, 14.4f * s)
                    cubicTo(20f * s, 16.6f * s, 18f * s, 18f * s, 16f * s, 18f * s)
                })
            }
            Glyph.Spark -> {
                path({
                    moveTo(12f * s, 3.4f * s); lineTo(13.8f * s, 9.4f * s); lineTo(20f * s, 11.2f * s)
                    lineTo(13.8f * s, 13f * s); lineTo(12f * s, 19.2f * s); lineTo(10.2f * s, 13f * s)
                    lineTo(4f * s, 11.2f * s); lineTo(10.2f * s, 9.4f * s); lineTo(12f * s, 3.4f * s)
                }, close = true)
            }
            Glyph.Download -> {
                line(12f, 4.2f, 12f, 15f)
                line(7.8f, 10.8f, 12f, 15f)
                line(16.2f, 10.8f, 12f, 15f)
                path({ moveTo(4.6f * s, 16.2f * s); lineTo(4.6f * s, 19.4f * s); lineTo(19.4f * s, 19.4f * s); lineTo(19.4f * s, 16.2f * s) })
            }
            Glyph.Sun -> {
                drawCircle(tint, 4.2f * s, o(12f, 12f), style = st)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val c = kotlin.math.cos(a).toFloat()
                    val sn = kotlin.math.sin(a).toFloat()
                    line(12f + 6.6f * c, 12f + 6.6f * sn, 12f + 8.4f * c, 12f + 8.4f * sn)
                }
            }
            Glyph.Moon -> {
                path({
                    moveTo(15.2f * s, 4.2f * s)
                    cubicTo(10.6f * s, 5.2f * s, 7.4f * s, 9.4f * s, 8.4f * s, 14f * s)
                    cubicTo(9.2f * s, 17.8f * s, 12.4f * s, 20.2f * s, 16.4f * s, 20.2f * s)
                    cubicTo(17.4f * s, 20.2f * s, 18.2f * s, 20f * s, 19f * s, 19.6f * s)
                    cubicTo(14.6f * s, 18.4f * s, 12.2f * s, 14.2f * s, 13.4f * s, 9.8f * s)
                    cubicTo(13.8f * s, 8f * s, 14.6f * s, 6.4f * s, 15.6f * s, 5.2f * s)
                    lineTo(15.2f * s, 4.2f * s)
                }, close = true)
            }
            Glyph.Warning -> {
                path({
                    moveTo(12f * s, 4.2f * s); lineTo(20.4f * s, 19.2f * s); lineTo(3.6f * s, 19.2f * s)
                    lineTo(12f * s, 4.2f * s)
                }, close = true)
                line(12f, 9.4f, 12f, 13.8f)
                drawCircle(tint, 1f * s, o(12f, 16.4f))
            }
            Glyph.Plus -> {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }
            Glyph.Minus -> line(5f, 12f, 19f, 12f)
            Glyph.Trash -> {
                line(4.6f, 6.8f, 19.4f, 6.8f)
                path({ moveTo(9f * s, 6.8f * s); lineTo(9.6f * s, 4.4f * s); lineTo(14.4f * s, 4.4f * s); lineTo(15f * s, 6.8f * s) })
                path({
                    moveTo(6.6f * s, 6.8f * s); lineTo(7.4f * s, 19.6f * s); lineTo(16.6f * s, 19.6f * s); lineTo(17.4f * s, 6.8f * s)
                })
                line(10.4f, 10.2f, 10.6f, 16.2f)
                line(13.6f, 10.2f, 13.4f, 16.2f)
            }
            Glyph.Link -> {
                path({
                    moveTo(9.4f * s, 14.6f * s); lineTo(14.6f * s, 9.4f * s)
                    moveTo(8.2f * s, 12.8f * s); lineTo(6.6f * s, 14.4f * s)
                    cubicTo(5f * s, 16f * s, 5f * s, 18.4f * s, 6.6f * s, 20f * s)
                    cubicTo(8.2f * s, 21.6f * s, 10.6f * s, 21.6f * s, 12.2f * s, 20f * s)
                    lineTo(13.8f * s, 18.4f * s)
                    moveTo(15.8f * s, 11.2f * s); lineTo(17.4f * s, 9.6f * s)
                    cubicTo(19f * s, 8f * s, 19f * s, 5.6f * s, 17.4f * s, 4f * s)
                    cubicTo(15.8f * s, 2.4f * s, 13.4f * s, 2.4f * s, 11.8f * s, 4f * s)
                    lineTo(10.2f * s, 5.6f * s)
                })
            }
            Glyph.Wallet -> {
                drawRoundRect(tint, o(3.6f, 6.2f), androidx.compose.ui.geometry.Size(16.8f * s, 12.8f * s), CornerRadius(2.8f * s), style = st)
                line(3.8f, 9.6f, 20.2f, 9.6f)
                drawCircle(tint, 1.2f * s, o(16.2f, 13.6f))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 基础控件
// ---------------------------------------------------------------------------

@Composable
fun PicuiButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: String = "primary",
    kindGlyph: Glyph? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = false,
) {
    val p = P()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val (bg, fg, border) = when (kind) {
        "ghost" -> Triple(if (hovered) p.surfaceHover else p.surface, p.inkSoft, p.line)
        "soft" -> Triple(if (hovered) p.accentSoft.copy(alpha = 0.85f) else p.accentSoft, p.accent, Color.Transparent)
        "danger" -> Triple(if (hovered) p.dangerSoft.copy(alpha = 0.9f) else p.dangerSoft, p.danger, Color.Transparent)
        "text" -> Triple(Color.Transparent, if (hovered) p.accent else p.sub, Color.Transparent)
        else -> Triple(if (hovered) p.accent2 else p.accent, Color.White, Color.Transparent)
    }
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .height(if (compact) 32.dp else 38.dp)
            .clip(shape)
            .background(if (enabled) bg else bg.copy(alpha = 0.45f))
            .then(if (border != Color.Transparent) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled && !loading) { onClick() }
            .padding(horizontal = if (compact) 11.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                Modifier.size(14.dp),
                color = if (kind == "primary") Color.White else p.accent,
                strokeWidth = 1.8.dp,
            )
            Spacer(Modifier.width(7.dp))
        } else if (kindGlyph != null) {
            GlyphIcon(kindGlyph, if (enabled) fg else fg.copy(alpha = 0.5f), 15.dp, 1.8.dp)
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text,
            fontSize = if (compact) 12.5.sp else 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) fg else fg.copy(alpha = 0.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun IconAction(
    kind: Glyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = P().sub,
    size: Dp = 34.dp,
    tooltip: String? = null,
) {
    val p = P()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(9.dp))
            .background(if (hovered) p.surfaceHover else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(kind, if (hovered) p.accent else tint, size * 0.52f, 1.8.dp)
    }
}

@Composable
fun PicuiCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    hoverable: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = P()
    val shape = RoundedCornerShape(16.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val effectiveHover = hoverable && hovered
    Column(
        modifier
            .fillMaxWidth()
            .shadow(if (effectiveHover) 10.dp else 2.dp, shape, ambientColor = p.shadow, spotColor = p.shadow)
            .clip(shape)
            .background(if (effectiveHover) p.surfaceHover else p.surface)
            .border(1.dp, if (effectiveHover) p.accent.copy(alpha = 0.28f) else p.line, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null) { onClick() }
                } else Modifier
            )
            .padding(padding),
        content = content,
    )
}

@Composable
fun PicuiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    label: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    password: Boolean = false,
    enabled: Boolean = true,
    onDone: (() -> Unit)? = null,
) {
    val p = P()
    val shape = RoundedCornerShape(10.dp)
    Column(modifier) {
        if (label != null) {
            Text(label, fontSize = 11.5.sp, color = p.sub, modifier = Modifier.padding(bottom = 6.dp))
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = if (placeholder.isBlank()) null else {
                { Text(placeholder, fontSize = 13.sp, color = p.sub.copy(alpha = 0.75f)) }
            },
            singleLine = singleLine,
            minLines = minLines,
            enabled = enabled,
            shape = shape,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = p.ink),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Done else ImeAction.Default),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = p.surface,
                unfocusedContainerColor = p.surface,
                disabledContainerColor = p.surfaceAlt,
                focusedBorderColor = p.accent,
                unfocusedBorderColor = p.line,
                disabledBorderColor = p.lineSoft,
                cursorColor = p.accent,
                focusedTextColor = p.ink,
                unfocusedTextColor = p.ink,
            ),
        )
    }
}

@Composable
fun SectionTitle(title: String, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null) {
    val p = P()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 11.5.sp, color = p.sub)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun Pill(text: String, tone: String = "accent", modifier: Modifier = Modifier) {
    val p = P()
    val (bg, fg) = when (tone) {
        "success" -> p.successSoft to p.success
        "danger" -> p.dangerSoft to p.danger
        "warn" -> p.warnSoft to p.warn
        "muted" -> p.surfaceAlt to p.sub
        else -> p.accentSoft to p.accent
    }
    Box(
        modifier.clip(RoundedCornerShape(999.dp)).background(bg).padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(text, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = fg, maxLines = 1)
    }
}

@Composable
fun EmptyState(
    kind: Glyph,
    title: String,
    hint: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val p = P()
    Column(
        modifier.fillMaxWidth().padding(vertical = 42.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(p.surfaceAlt),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(kind, p.sub, 24.dp, 1.6.dp) }
        Spacer(Modifier.height(14.dp))
        Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = p.ink)
        if (hint != null) {
            Spacer(Modifier.height(5.dp))
            Text(hint, fontSize = 11.5.sp, color = p.sub, maxLines = 2)
        }
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(14.dp))
            PicuiButton(actionText, onAction, kind = "soft", compact = true)
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    hint: String? = null,
    kind: Glyph,
    tone: String = "accent",
    modifier: Modifier = Modifier,
) {
    val p = P()
    val (bg, fg) = when (tone) {
        "success" -> p.successSoft to p.success
        "warn" -> p.warnSoft to p.warn
        "danger" -> p.dangerSoft to p.danger
        else -> p.accentSoft to p.accent
    }
    PicuiCard(modifier, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(bg),
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(kind, fg, 17.dp, 1.7.dp) }
            Spacer(Modifier.width(10.dp))
            Text(label, fontSize = 12.sp, color = p.sub)
        }
        Spacer(Modifier.height(12.dp))
        Text(value, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (hint != null) {
            Spacer(Modifier.height(3.dp))
            Text(hint, fontSize = 11.sp, color = p.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ToggleRow(
    title: String,
    desc: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    kind: Glyph? = null,
) {
    val p = P()
    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        if (kind != null) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(p.surfaceAlt),
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(kind, p.sub, 16.dp, 1.7.dp) }
            Spacer(Modifier.width(11.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, color = p.ink)
            if (desc != null) {
                Spacer(Modifier.height(2.dp))
                Text(desc, fontSize = 11.sp, color = p.sub)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = p.accent,
                uncheckedThumbColor = p.sub,
                uncheckedTrackColor = p.surfaceAlt,
                uncheckedBorderColor = p.line,
            ),
        )
    }
}

@Composable
fun Segmented(
    options: List<Pair<String, String>>,
    selected: String,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit,
) {
    val p = P()
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(p.surfaceAlt).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) p.surface else Color.Transparent)
                    .then(if (active) Modifier.border(1.dp, p.line, RoundedCornerShape(8.dp)) else Modifier)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    label,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color = if (active) p.ink else p.sub,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 弹层 / 提示
// ---------------------------------------------------------------------------

@Composable
fun ModalOverlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val p = P()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (p.dark) 0.55f else 0.28f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }) {
                content()
            }
        }
    }
}

@Composable
fun DialogCard(
    width: Dp = 520.dp,
    padding: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = P()
    Column(
        Modifier
            .widthIn(min = 360.dp, max = width)
            .shadow(24.dp, RoundedCornerShape(18.dp), ambientColor = p.shadow, spotColor = p.shadow)
            .clip(RoundedCornerShape(18.dp))
            .background(p.surface)
            .border(1.dp, p.line, RoundedCornerShape(18.dp))
            .padding(padding),
        content = content,
    )
}

@Composable
fun DialogHeader(title: String, subtitle: String? = null, onClose: (() -> Unit)? = null) {
    val p = P()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(subtitle, fontSize = 11.5.sp, color = p.sub)
            }
        }
        if (onClose != null) IconAction(Glyph.Close, onClose, tint = p.sub, size = 30.dp)
    }
}

data class ToastData(val text: String, val ok: Boolean = true, val id: Long = System.nanoTime())

@Composable
fun ToastHost(toast: ToastData?, onDismiss: () -> Unit) {
    val p = P()
    LaunchedEffect(toast?.id) {
        if (toast != null) {
            kotlinx.coroutines.delay(2600)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut(),
    ) {
        if (toast != null) {
            Row(
                Modifier.padding(bottom = 26.dp)
                    .shadow(16.dp, RoundedCornerShape(12.dp), ambientColor = p.shadow, spotColor = p.shadow)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (p.dark) p.surfaceAlt else Color(0xFF15212E))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(20.dp).clip(CircleShape)
                        .background(if (toast.ok) p.success.copy(alpha = 0.18f) else p.danger.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphIcon(if (toast.ok) Glyph.Check else Glyph.Warning, if (toast.ok) p.success else p.danger, 12.dp, 2.dp)
                }
                Spacer(Modifier.width(9.dp))
                Text(toast.text, fontSize = 12.5.sp, color = Color(0xFFECF3FA), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun ProgressBar(ratio: Float, modifier: Modifier = Modifier, height: Dp = 6.dp, tone: String = "accent") {
    val p = P()
    val safe = ratio.coerceIn(0f, 1f)
    val animated by animateFloatAsState(safe, tween(400), label = "progress")
    val color = when (tone) {
        "warn" -> p.warn
        "danger" -> p.danger
        "success" -> p.success
        else -> p.accent
    }
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(999.dp)).background(p.lineSoft)) {
        Box(
            Modifier.fillMaxWidth(min(animated, 1f)).height(height).clip(RoundedCornerShape(999.dp)).background(color),
        )
    }
}

@Composable
fun DividerLine(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(P().lineSoft))
}
