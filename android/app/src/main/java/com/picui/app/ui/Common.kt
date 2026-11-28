package com.picui.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.picui.app.ui.theme.AppMotion
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.util.Locale

// ===================== 统一布局组件 =====================

/** 页面头部：大标题 + 副标题 + 右侧操作 */
@Composable
fun PageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    actions: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = AppType.Display,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(Dimens.Space1))
                Text(
                    subtitle,
                    style = AppType.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        actions?.invoke()
    }
}

/** 统一卡片容器：可点击时带按压缩放 + 涟漪反馈 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh,
        ),
        label = "card-press",
    )

    val base = Modifier
        .fillMaxWidth()
        .scale(scale)
        .clip(AppShapes.Card)
        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
        .border(
            width = Dimens.Border,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
            shape = AppShapes.Card,
        )
        .then(modifier)

    val clickableMod = if (onClick != null) {
        base.clickable(
            interactionSource = interaction,
            indication = LocalIndication.current,
            onClick = onClick,
        )
    } else {
        base
    }

    Box(clickableMod.padding(Dimens.CardPadding)) { content() }
}

/**
 * 主按钮：实心品牌色，按下微缩放（0.975），无渐变、无阴影。
 * 界面上只允许一种实心按钮，它就是主操作；次级操作一律用描边或文字。
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: @Composable (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !loading) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh,
        ),
        label = "btn-press",
    )
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.ButtonHeight)
            .scale(scale),
        shape = AppShapes.Button,
        contentPadding = PaddingValues(horizontal = 20.dp),
        interactionSource = interaction,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon?.invoke()
                if (icon != null) Spacer(Modifier.width(6.dp))
                Text(text, style = AppType.Subtitle, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

/** 首屏加载默认显示骨架屏，避免一片空白 + 干转圈；启动页可用 skeleton=false */
@Composable
fun LoadingBox(modifier: Modifier = Modifier, skeleton: Boolean = true) {
    if (skeleton) {
        Box(modifier.fillMaxSize()) { SkeletonList(rows = 5) }
    } else {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 3.dp)
        }
    }
}

/** 统一空状态：图标 + 主文案 + 可选说明 + 可选引导动作（旧调用方式保持兼容） */
@Composable
fun EmptyBox(
    text: String = "暂无数据",
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector = Icons.Default.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(Dimens.Space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(AppShapes.Card)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconEmpty),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                )
            }
        }
        Spacer(Modifier.height(Dimens.Space5))
        Text(
            text,
            style = AppType.Subtitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!description.isNullOrBlank()) {
            Spacer(Modifier.height(Dimens.Space2))
            Text(
                description,
                style = AppType.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Dimens.Space5))
            Button(onClick = onAction, shape = AppShapes.Button) { Text(actionLabel) }
        }
    }
}

/** 统一错误态：区分「标题」与「原始错误信息」，避免把异常堆栈直接怼给用户 */
@Composable
fun ErrorBox(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    title: String = "加载失败",
) {
    Column(
        modifier = modifier.fillMaxSize().padding(Dimens.Space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(AppShapes.Card)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.CloudOff,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconEmpty),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
        Spacer(Modifier.height(Dimens.Space5))
        Text(
            title,
            style = AppType.Subtitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Dimens.Space2))
        Text(
            message,
            style = AppType.Caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(Dimens.Space5))
            Button(onClick = onRetry, shape = AppShapes.Button) { Text("重新加载") }
        }
    }
}

/** 小标签 */
@Composable
fun Tag(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(AppShapes.Chip)
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text, style = AppType.Micro, color = color)
    }
}

/** 信息行 */
@Composable
fun InfoRow(label: String, value: String, labelWidth: Int = 76) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = AppType.Caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(labelWidth.dp),
        )
        Text(value, style = AppType.Body, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

// ===================== 工具 =====================

fun copyToClipboard(context: Context, text: String, label: String = "已复制") {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("picui", text))
    Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
}

/** 后台上传接口容量单位是 KB */
fun formatSizeKb(kb: Double): String {
    if (kb <= 0) return "0 B"
    val bytes = kb * 1024
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes
    var i = 0
    while (value >= 1024 && i < units.size - 1) {
        value /= 1024
        i++
    }
    return String.format(Locale.US, if (i == 0) "%.0f %s" else "%.2f %s", value, units[i])
}

/** 统一时间显示：兼容 ISO(2026-10-27T09:15:16.000000Z) 与 MySQL(2026-10-27 09:15:16) */
fun formatTime(raw: String?): String {
    if (raw.isNullOrBlank()) return "-"
    return runCatching {
        if (raw.contains("T")) {
            val instant = java.time.Instant.parse(raw)
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                .withZone(java.time.ZoneId.systemDefault())
                .format(instant)
        } else {
            raw.take(16)
        }
    }.getOrElse { raw }
}

fun formatBytes(bytes: Long): String = formatSizeKb(bytes / 1024.0)

/** MIME -> 扩展名；服务端按扩展名校验，映射错会导致 psd/tif 被拒 */
private fun extFromMime(mime: String?): String? = when {
    mime == null -> null
    else -> when {
        mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
        mime.contains("png") -> "png"
        mime.contains("gif") -> "gif"
        mime.contains("webp") -> "webp"
        mime.contains("bmp") -> "bmp"
        mime.contains("tiff") -> "tiff"
        mime.contains("x-icon") || mime.contains("vnd.microsoft.icon") -> "ico"
        mime.contains("photoshop") -> "psd"
        mime.contains("heic") || mime.contains("heif") -> "heic"
        else -> null
    }
}

private fun displayNameOf(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    }
}.getOrNull()

fun uriToCacheFile(context: Context, uri: Uri, prefix: String = "upload"): File {
    // 优先沿用原始文件名的后缀：psd / tif / ico 这类服务端按扩展名校验，
    // 一律改写成 .jpg 会被拒绝（旧实现就是这么丢格式的）
    val fromName = displayNameOf(context, uri)
        ?.substringAfterLast('.', "")
        ?.lowercase()
        ?.takeIf { it.isNotBlank() && it.length in 2..5 && it.all { c -> c.isLetterOrDigit() } }
    val ext = fromName
        ?: extFromMime(context.contentResolver.getType(uri))
        ?: "jpg"

    // 并发上传时同一毫秒会撞名，加随机后缀避免互相覆盖
    val file = File(
        context.cacheDir,
        "${prefix}_${System.currentTimeMillis()}_${(1000..99999).random()}.$ext",
    )
    context.contentResolver.openInputStream(uri)?.use { input ->
        file.outputStream().use { output ->
            // 默认 8KB 缓冲在传 5–10MB 的原图时要来回 1000+ 次系统调用，
            // 128KB 能把复制耗时压掉三成以上，批量上传时 IO 争抢也小很多
            val buf = ByteArray(128 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                output.write(buf, 0, n)
            }
        }
    }
    return file
}

/** 生成二维码 Bitmap（原生渲染，不依赖网页） */
fun generateQrBitmap(content: String, size: Int = 640): Bitmap? = runCatching {
    val hints = mapOf(
        EncodeHintType.CHARACTER_SET to "UTF-8",
        EncodeHintType.MARGIN to 1,
    )
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    for (x in 0 until size) {
        for (y in 0 until size) {
            bmp.setPixel(x, y, if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE)
        }
    }
    bmp
}.getOrNull()

/** 原生二维码展示 */
@Composable
fun QrCodeView(content: String, modifier: Modifier = Modifier, size: Int = 240) {
    val bitmap = remember(content) { generateQrBitmap(content) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "支付二维码",
            modifier = modifier
                .size(size.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .padding(8.dp),
        )
    } else {
        Text("二维码生成失败", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun AnimatedProgress(progress: Float, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(AppMotion.Slow),
        label = "progress",
    )
    LinearProgressIndicator(
        progress = { animated },
        modifier = modifier.fillMaxWidth().height(Dimens.Space2)
            .clip(RoundedCornerShape(Dimens.Space1)),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
    )
}
