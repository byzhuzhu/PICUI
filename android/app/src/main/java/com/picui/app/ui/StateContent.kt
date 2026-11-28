package com.picui.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import kotlinx.coroutines.delay

/**
 * 下拉刷新容器。
 *
 * 之前所有列表只能点右上角刷新按钮，这里是全站统一的刷新入口。
 * 内容必须是可滚动的（LazyColumn / LazyVerticalGrid / verticalScroll），
 * 否则手势不会被消费；空态/错误态下仍可用页面上的刷新按钮。
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun RefreshableBox(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = rememberPullRefreshState(refreshing = refreshing, onRefresh = onRefresh)
    Box(modifier = modifier.pullRefresh(state)) {
        content()
        PullRefreshIndicator(
            refreshing = refreshing,
            state = state,
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            scale = true,
        )
    }
}

/** 微光扫过骨架，深浅色主题都可读 */
@Composable
private fun shimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val offset by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer-offset",
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(offset - 340f, 0f),
        end = Offset(offset, 0f),
    )
}

@Composable
private fun ShimmerBar(
    fraction: Float,
    height: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth(fraction)
            .height(height)
            .clip(RoundedCornerShape(Dimens.Space1))
            .background(shimmerBrush()),
    )
}

/** 列表型骨架屏 */
@Composable
fun SkeletonList(rows: Int = 4, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(Dimens.PagePadding)) {
        repeat(rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.Space2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(AppShapes.CardSmall)
                        .background(shimmerBrush()),
                )
                Spacer(Modifier.width(Dimens.Space3))
                Column(Modifier.weight(1f)) {
                    ShimmerBar(0.62f, 14.dp)
                    Spacer(Modifier.height(Dimens.Space2))
                    ShimmerBar(0.38f, 11.dp)
                }
            }
            Spacer(Modifier.height(Dimens.Space2))
        }
    }
}

/** 网格型骨架屏（图库），列数跟随用户设置的每行张数 */
@Composable
fun SkeletonGrid(
    cells: Int = 6,
    columns: Int = 2,
    modifier: Modifier = Modifier,
) {
    val cols = columns.coerceIn(1, 6)
    val tileHeight = when (cols) {
        2 -> 140.dp
        3 -> 100.dp
        4 -> 76.dp
        5 -> 62.dp
        else -> 52.dp
    }
    Column(modifier = modifier.padding(Dimens.PagePadding)) {
        repeat((cells + cols - 1) / cols) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.GridGap),
            ) {
                repeat(cols) {
                    Column(Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(tileHeight)
                                .clip(AppShapes.CardSmall)
                                .background(shimmerBrush()),
                        )
                        Spacer(Modifier.height(Dimens.Space2))
                        ShimmerBar(0.8f, 12.dp)
                    }
                }
            }
            Spacer(Modifier.height(Dimens.GridGap))
        }
    }
}

/**
 * 统一的加载 / 错误 / 空 / 内容四态容器。
 * 各页面只需要传状态，不再重复写 when 分支。
 */
@Composable
fun <T> StateContent(
    loading: Boolean,
    error: String?,
    items: List<T>,
    emptyText: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    emptyDescription: String? = null,
    emptyIcon: ImageVector = Icons.Default.Inbox,
    emptyActionLabel: String? = null,
    onEmptyAction: (() -> Unit)? = null,
    skeleton: @Composable () -> Unit = { SkeletonList() },
    content: @Composable (List<T>) -> Unit,
) {
    // 超过 8 秒还没回来，明确告诉用户是网络慢，而不是「页面卡死」
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(loading) {
        slow = false
        if (loading) {
            delay(8000)
            slow = true
        }
    }

    when {
        loading && items.isEmpty() -> Box(modifier.fillMaxSize()) {
            skeleton()
            if (slow) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(Dimens.Space4)
                        .clip(AppShapes.Chip)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
                ) {
                    Text(
                        "网络较慢，仍在加载…",
                        style = AppType.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        error != null && items.isEmpty() -> ErrorBox(
            message = error,
            onRetry = onRetry,
            modifier = modifier,
        )
        items.isEmpty() -> EmptyBox(
            text = emptyText,
            modifier = modifier,
            description = emptyDescription,
            icon = emptyIcon,
            actionLabel = emptyActionLabel,
            onAction = onEmptyAction,
        )
        else -> content(items)
    }
}

/** 统一的分页底部：加载中转圈，否则给「加载更多」 */
@Composable
fun LoadMoreFooter(
    hasMore: Boolean,
    loadingMore: Boolean,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!hasMore) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(Dimens.Space3),
        contentAlignment = Alignment.Center,
    ) {
        if (loadingMore) {
            CircularProgressIndicator(
                modifier = Modifier.size(Dimens.IconLg),
                strokeWidth = 2.dp,
            )
        } else {
            TextButton(onClick = onLoadMore) {
                Text("加载更多", style = AppType.Body)
            }
        }
    }
}

/** 分组小标题 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.Space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = AppType.Title, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}
