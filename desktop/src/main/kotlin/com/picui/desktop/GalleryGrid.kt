package com.picui.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Cursor
import java.awt.image.BufferedImage
import java.net.HttpURLConnection
import java.net.URI
import javax.imageio.ImageIO

/**
 * 桌面端图库：缩略图网格（对标网页端）
 * - 缩略图网格 + 悬停操作（复制 / 预览 / 删除）
 * - 拖拽框选、Ctrl 点选、全选、批量复制/分享/删除
 * - 加载中显示骨架屏，滚动到底自动加载更多
 */
@Composable
fun GalleryGrid(
    images: List<ImageRow>,
    loading: Boolean,
    error: String?,
    lastPage: Int,
    keyword: String,
    onKeyword: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onDelete: (List<String>) -> Unit,
    onShare: (List<String>) -> Unit,
    onPreview: (String) -> Unit,
) {
    val p = P()
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    var containerOrigin by remember { mutableStateOf(Offset.Zero) }
    var dragRect by remember { mutableStateOf<Rect?>(null) }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    // 滚动到底自动加载
    LaunchedEffect(gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index, images.size) {
        val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (last >= images.size - 8 && images.isNotEmpty() && !loading && lastPage > 0) onLoadMore()
    }

    Column(Modifier.fillMaxSize()) {
        // 顶栏：搜索 + 刷新 + 批量操作
        Row(verticalAlignment = Alignment.CenterVertically) {
            PicuiTextField(keyword, onKeyword, placeholder = "搜索文件名", modifier = Modifier.width(260.dp))
            Spacer(Modifier.width(8.dp))
            PicuiButton(
                if (loading) "加载中…" else "刷新", onRefresh,
                kind = "ghost", kindGlyph = Glyph.Refresh, compact = true, enabled = !loading,
            )
            Spacer(Modifier.width(8.dp))
            Text("共 ${images.size} 张", fontSize = 11.5.sp, color = p.sub)
            Spacer(Modifier.weight(1f))
            if (selected.isNotEmpty()) {
                Text("已选 ${selected.size} 张", fontSize = 12.sp, color = p.accent, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(8.dp))
                PicuiButton("复制链接", {
                    val links = images.filter { selected.contains(it.key) }.map { it.url }
                    if (links.isNotEmpty()) {
                        copyToClipboard(links.joinToString("\n"))
                        ToastBus.show("已复制 ${links.size} 条链接")
                    }
                }, kind = "soft", kindGlyph = Glyph.Copy, compact = true)
                Spacer(Modifier.width(6.dp))
                PicuiButton("分享", { onShare(selected.toList()) }, kind = "soft", kindGlyph = Glyph.Share, compact = true)
                Spacer(Modifier.width(6.dp))
                PicuiButton("删除", { confirmDelete = true }, kind = "danger", kindGlyph = Glyph.Trash, compact = true)
                Spacer(Modifier.width(6.dp))
                PicuiButton("取消", { selected = emptySet() }, kind = "text", compact = true)
            } else {
                PicuiButton("全选", { selected = images.map { it.key }.toSet() }, kind = "text", compact = true)
            }
        }
        Spacer(Modifier.height(10.dp))
        ErrorBanner(error)

        when {
            images.isEmpty() && loading -> SkeletonGrid()
            images.isEmpty() && error == null ->
                EmptyState(Glyph.Gallery, "还没有图片", "去「上传」页传一张吧", "去上传", onRefresh)
            else -> Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { containerOrigin = it.localToRoot(Offset.Zero) }
                    // 拖拽框选：超过 8px 才进入选择态，避免和单击冲突
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            // Initial 阶段先拿到事件：拖动时 consume，避免被 LazyGrid 当成滚动
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial,
                            )
                            var start = down.position
                            var dragging = false
                            val base = selected
                            while (true) {
                                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    if (dragging) ch.consume()
                                    break
                                }
                                val delta = ch.position - start
                                if (!dragging && delta.getDistance() > 8f) {
                                    dragging = true
                                    start = ch.position
                                }
                                if (dragging) {
                                    ch.consume()
                                    val rect = Rect(
                                        minOf(start.x, ch.position.x), minOf(start.y, ch.position.y),
                                        maxOf(start.x, ch.position.x), maxOf(start.y, ch.position.y),
                                    )
                                    val rootRect = Rect(
                                        rect.left + containerOrigin.x, rect.top + containerOrigin.y,
                                        rect.right + containerOrigin.x, rect.bottom + containerOrigin.y,
                                    )
                                    dragRect = rect
                                    val hits = bounds.filterValues { it.overlaps(rootRect) }.keys
                                    selected = base + hits
                                }
                            }
                            dragRect = null
                        }
                    },
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(158.dp),
                    state = gridState,
                    contentPadding = PaddingValues(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(images, key = { it.key }) { img ->
                        GalleryCell(
                            img = img,
                            checked = selected.contains(img.key),
                            onBounds = { bounds[img.key] = it },
                            onToggle = {
                                selected = if (selected.contains(img.key)) selected - img.key else selected + img.key
                            },
                            onPreview = { onPreview(img.url) },
                            onCopy = { copyToClipboard(img.url); ToastBus.show("链接已复制") },
                            onDeleteOne = { confirmDelete = true; selected = setOf(img.key) },
                        )
                    }
                    if (loading && images.isNotEmpty()) {
                        item {
                            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                                Text("加载中…", fontSize = 11.5.sp, color = p.sub)
                            }
                        }
                    }
                }

                // 框选矩形
                dragRect?.let { rect ->
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        drawRect(
                            color = p.accent.copy(alpha = 0.18f),
                            topLeft = Offset(rect.left, rect.top),
                            size = androidx.compose.ui.geometry.Size(rect.width, rect.height),
                        )
                        drawRect(
                            color = p.accent.copy(alpha = 0.9f),
                            topLeft = Offset(rect.left, rect.top),
                            size = androidx.compose.ui.geometry.Size(rect.width, rect.height),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f),
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        GalleryConfirmDialog(
            title = "删除 ${selected.size} 张图片？",
            text = "删除后不可恢复，图片将从图库与 CDN 移除。",
            confirmText = "删除",
            danger = true,
            onCancel = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                onDelete(selected.toList())
                selected = emptySet()
            },
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GalleryCell(
    img: ImageRow,
    checked: Boolean,
    onBounds: (Rect) -> Unit,
    onToggle: () -> Unit,
    onPreview: () -> Unit,
    onCopy: () -> Unit,
    onDeleteOne: () -> Unit,
) {
    val p = P()
    val interaction = remember { MutableInteractionSource() }
    val hover by interaction.collectIsHoveredAsState()
    val shape = RoundedCornerShape(10.dp)

    Box(
        Modifier
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .aspectRatio(1f)
            .clip(shape)
            .background(p.surfaceAlt)
            .border(
                width = if (checked) 2.dp else 1.dp,
                color = if (checked) p.accent else p.line,
                shape = shape,
            )
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon(Cursor(Cursor.HAND_CURSOR))),
    ) {
        Thumb(url = img.url, modifier = Modifier.fillMaxSize())

        // 底部渐变 + 文件名
        if (hover || checked) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(46.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                        ),
                    ),
            )
            Text(
                img.name,
                fontSize = 10.5.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            )
        }

        // 勾选圈
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(7.dp)
                .size(20.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(if (checked) p.accent else Color.Black.copy(alpha = 0.35f))
                .border(1.2.dp, if (checked) p.accent else Color.White.copy(alpha = 0.85f), RoundedCornerShape(99.dp))
                .pointerHoverIcon(PointerIcon(Cursor(Cursor.HAND_CURSOR)))
                .clickable { onToggle() },
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Text("✓", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        // 悬停操作
        if (hover) {
            Row(
                Modifier.align(Alignment.TopEnd).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MiniIcon("⧉", "复制链接") { onCopy() }
                MiniIcon("⌕", "预览") { onPreview() }
                MiniIcon("✕", "删除") { onDeleteOne() }
            }
        }

        // 单击预览（点在勾选圈与操作按钮上会被其消费）
        Box(
            Modifier
                .fillMaxSize()
                .clickable { onPreview() },
        )
    }
}

@Composable
private fun MiniIcon(label: String, tip: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerHoverIcon(PointerIcon(Cursor(Cursor.HAND_CURSOR)))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 10.5.sp, color = Color.White)
    }
}

/* ---------------- 缩略图加载（内存缓存 + 等比缩放） ---------------- */

private val thumbCache = object : LinkedHashMap<String, ImageBitmap>(128, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 160
}

private suspend fun loadThumb(url: String, target: Int = 360): ImageBitmap? = withContext(Dispatchers.IO) {
    synchronized(thumbCache) { thumbCache[url] }?.let { return@withContext it }
    runCatching {
        val conn = URI(url).toURL().openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 15000
        conn.instanceFollowRedirects = true
        conn.inputStream.use { stream ->
            ImageIO.read(stream)?.let { src ->
                val scale = minOf(target.toFloat() / src.width, target.toFloat() / src.height, 1f)
                val w = (src.width * scale).toInt().coerceAtLeast(1)
                val h = (src.height * scale).toInt().coerceAtLeast(1)
                val out = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
                val g = out.createGraphics()
                g.setRenderingHint(
                    java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR,
                )
                g.drawImage(src, 0, 0, w, h, null)
                g.dispose()
                out.toComposeImageBitmap().also { bmp -> synchronized(thumbCache) { thumbCache[url] = bmp } }
            }
        }
    }.getOrNull()
}

@Composable
private fun Thumb(url: String, modifier: Modifier = Modifier) {
    val p = P()
    var bmp by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) { bmp = loadThumb(url) }
    Box(modifier.background(p.surfaceAlt), contentAlignment = Alignment.Center) {
        val image = bmp
        if (image == null) {
            Text("…", fontSize = 14.sp, color = p.sub)
        } else {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}


/** 跨组件轻提示：由 Main 里的 ToastHost 消费 */
object ToastBus {
    var message by mutableStateOf<String?>(null)
    fun show(text: String) { message = text }
}

@Composable
private fun GalleryConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    danger: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onConfirm) {
                Text(confirmText, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onCancel) { Text("取消") }
        },
    )
}
