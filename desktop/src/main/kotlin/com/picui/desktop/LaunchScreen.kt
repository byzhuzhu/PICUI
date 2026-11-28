package com.picui.desktop

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 启动动画（2026-11-27）
 * 渐变背景 + 呼吸光晕 + 实时进度条 + 当前拉取项，避免冷启动空白期。
 */
@Composable
fun LaunchOverlay(progress: Float, label: String) {
    val p = P()
    val transition = rememberInfiniteTransition(label = "launch")
    val pulse by transition.animateFloat(
        0.97f, 1.03f,
        infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val drift by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift",
    )
    val shimmer by transition.animateFloat(
        -0.4f, 1.4f,
        infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer",
    )

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)),
        ),
        contentAlignment = Alignment.Center,
    ) {
        // 背景光斑
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(p.accent.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(w * (0.28f + 0.08f * drift), h * 0.22f),
                    radius = w * 0.38f,
                ),
                radius = w * 0.38f,
                center = Offset(w * (0.28f + 0.08f * drift), h * 0.22f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(p.accent2.copy(alpha = 0.13f), Color.Transparent),
                    center = Offset(w * (0.74f - 0.06f * drift), h * 0.82f),
                    radius = w * 0.42f,
                ),
                radius = w * 0.42f,
                center = Offset(w * (0.74f - 0.06f * drift), h * 0.82f),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = BitmapPainter(brandImage(160).toComposeImageBitmap()),
                contentDescription = "PICUI",
                modifier = Modifier
                    .size(108.dp)
                    .graphicsLayer { scaleX = pulse; scaleY = pulse },
            )
            Spacer(Modifier.height(18.dp))
            Text(
                "PICUI",
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "图片托管 · 上传即用",
                fontSize = 12.sp,
                color = p.sub,
            )
            Spacer(Modifier.height(34.dp))

            // 进度条
            Box(
                Modifier
                    .width(260.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(p.line),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Brush.horizontalGradient(listOf(p.accent, p.accent2))),
                )
                // 流光
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .graphicsLayer { translationX = shimmer * 260.dp.toPx() }
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent),
                            ),
                        ),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text(
                    label,
                    fontSize = 12.sp,
                    color = p.sub,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = p.accent,
                )
            }
            Spacer(Modifier.height(28.dp))
            Text(
                "v$DESKTOP_VERSION_NAME",
                fontSize = 10.5.sp,
                color = p.sub.copy(alpha = 0.7f),
            )
        }
    }
}
