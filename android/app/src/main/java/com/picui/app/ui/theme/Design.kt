package com.picui.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 全站设计规范（App 端，与 Web 端同一套设计语言）。
 *
 * 一套间距刻度、一套圆角、一套字号、一个按钮样式、一个卡片样式；页面里不再出现
 * 写死的字号 / 圆角 / 渐变按钮。
 */
object Dimens {
    // 间距（4dp 基准网格，与 Web 端 --s-1..--s-10 对齐）
    val Space1 = 4.dp
    val Space2 = 8.dp
    val Space3 = 12.dp
    val Space4 = 16.dp
    val Space5 = 20.dp
    val Space6 = 24.dp
    val Space7 = 48.dp
    val Space8 = 32.dp
    val Space9 = 96.dp
    val Space10 = 128.dp

    // 圆角：一个圆角族（8 / 12 / 16 / 20 / 28），软件窗口统一 16
    val RadiusXs = 6.dp
    val RadiusSm = 8.dp
    val RadiusMd = 12.dp
    val RadiusLg = 16.dp
    val RadiusXl = 20.dp

    // 组件尺寸
    val ButtonHeight = 52.dp
    val ButtonHeightSm = 40.dp
    val TopBarHeight = 56.dp
    val MinTouch = 48.dp
    val PagePadding = 16.dp
    val CardPadding = 16.dp

    // 图标
    val IconXs = 16.dp
    val IconSm = 18.dp
    val IconMd = 20.dp
    val IconLg = 24.dp
    val IconXl = 34.dp
    val IconEmpty = 36.dp

    val Avatar = 64.dp
    val Border = 1.dp
    val GridGap = 10.dp
}

object AppShapes {
    val Card = RoundedCornerShape(Dimens.RadiusMd)
    val CardSmall = RoundedCornerShape(Dimens.RadiusSm)
    /** 头部/引导这类大卡片，比普通卡片更圆 */
    val Hero = RoundedCornerShape(Dimens.RadiusLg)
    val Field = RoundedCornerShape(Dimens.RadiusSm)
    val Button = RoundedCornerShape(Dimens.RadiusSm)
    val ButtonSmall = RoundedCornerShape(Dimens.RadiusXs)
    val Chip = RoundedCornerShape(Dimens.RadiusXs)
    val Sheet = RoundedCornerShape(topStart = Dimens.RadiusXl, topEnd = Dimens.RadiusXl)
}

/** 语义字号：只定义字号/行高/字重，颜色交给调用方跟随主题 */
object AppType {
    val Display = TextStyle(
        fontSize = 28.sp, lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp,
    )
    val Headline = TextStyle(
        fontSize = 22.sp, lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp,
    )
    val Title = TextStyle(
        fontSize = 17.sp, lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp,
    )
    val Subtitle = TextStyle(
        fontSize = 15.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.Medium, letterSpacing = 0.sp,
    )
    val Body = TextStyle(fontSize = 14.5.sp, lineHeight = 22.sp, letterSpacing = 0.sp)
    val BodyStrong = TextStyle(
        fontSize = 14.5.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.Medium, letterSpacing = 0.sp,
    )
    val Caption = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = 0.sp)
    val Micro = TextStyle(
        fontSize = 11.5.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.Medium, letterSpacing = 0.sp,
    )
    /** 价格、金额、容量这类「数字主角」 */
    val Stat = TextStyle(
        fontSize = 20.sp, lineHeight = 26.sp,
        fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp,
    )
}

/** 中文排版：Material 默认 letterSpacing 对汉字偏散，行高偏挤，这里统一归零并放宽 */
val AppTypography = Typography(
    displayLarge = TextStyle(fontSize = 38.sp, lineHeight = 46.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    displayMedium = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    displaySmall = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    headlineLarge = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    headlineMedium = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    headlineSmall = TextStyle(fontSize = 19.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp),
    bodyMedium = TextStyle(fontSize = 14.5.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = 0.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    labelSmall = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
)

object AppMotion {
    const val Fast = 150
    const val Normal = 250
    const val Slow = 350
}

/** Material3 没有 success / warning 语义色，统一在这里定义（与 Web 端一致） */
object AppColors {
    val Success = Color(0xFF00B42A)
    val SuccessDark = Color(0xFF23C343)
    val Warning = Color(0xFFFF7D00)
    val WarningDark = Color(0xFFFF9A2E)
    val Danger = Color(0xFFF53F3F)
}
