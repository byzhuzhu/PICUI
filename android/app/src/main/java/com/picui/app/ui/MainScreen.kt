package com.picui.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.picui.app.ui.gallery.GalleryScreen
import com.picui.app.ui.upload.UploadScreen
import com.picui.app.ui.more.PlansScreen
import com.picui.app.ui.more.SubPage
import com.picui.app.ui.more.SubPageHost
import com.picui.app.ui.profile.ProfileScreen
import com.picui.app.ui.theme.AppMotion
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens

private data class Tab(
    val label: String,
    val icon: ImageVector,
)

private val tabs = listOf(
    Tab("上传", Icons.Default.CloudUpload),
    Tab("图库", Icons.Default.PhotoLibrary),
    Tab("套餐", Icons.Default.ShoppingCart),
    Tab("我的", Icons.Default.Person),
)

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun MainScreen(onLoggedOut: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    // 子页面用 rememberSaveable：旋转屏幕后仍停留在原页面
    var subPage by rememberSaveable { mutableStateOf<SubPage?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var lastBackAt by remember { mutableStateOf(0L) }
    // 提到壳层：二级页往返时「我的」不会回到顶部
    val profileScroll = rememberScrollState()

    // 二级页面：返回键回到主界面，而不是直接退出 App
    BackHandler(enabled = subPage != null) {
        subPage = null
    }

    // 主界面：连按两次返回键退出，避免误触
    BackHandler(enabled = subPage == null) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBackAt < 2000) {
            activity?.finish()
        } else {
            lastBackAt = now
            Toast.makeText(context, "再按一次退出 PICUI", Toast.LENGTH_SHORT).show()
        }
    }

    AnimatedContent(
        targetState = subPage,
        transitionSpec = {
            // 只用 opacity + scale（transform），不做位移，避免布局抖动
            if (targetState != null) {
                (fadeIn(tween(AppMotion.Fast)) +
                    scaleIn(tween(AppMotion.Fast), initialScale = 0.98f))
                    .togetherWith(fadeOut(tween(AppMotion.Fast)))
            } else {
                fadeIn(tween(AppMotion.Fast)).togetherWith(fadeOut(tween(AppMotion.Fast)))
            }
        },
        label = "sub-page",
    ) { page ->
        if (page != null) {
            SubPageHost(page, onBack = { subPage = null })
        } else {
            MainTabs(
                tab = tab,
                onTabChange = { tab = it },
                onLoggedOut = onLoggedOut,
                onOpenSub = { subPage = it },
                profileScroll = profileScroll,
            )
        }
    }
}

@Composable
private fun MainTabs(
    tab: Int,
    onTabChange: (Int) -> Unit,
    onLoggedOut: () -> Unit,
    onOpenSub: (SubPage) -> Unit,
    profileScroll: androidx.compose.foundation.ScrollState,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AppBottomBar(
                current = tab,
                onSelect = onTabChange,
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // 顶部品牌晕染：给「液态玻璃」底栏一个可透的层次
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                            0.35f to MaterialTheme.colorScheme.background.copy(alpha = 0f),
                            1f to MaterialTheme.colorScheme.background,
                        ),
                    ),
            )
            // Tab 切换只做淡入淡出，不加位移动画
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    fadeIn(tween(AppMotion.Fast)).togetherWith(fadeOut(tween(AppMotion.Fast)))
                },
                label = "tab-content",
            ) { targetTab ->
                when (targetTab) {
                    0 -> UploadScreen()
                    1 -> GalleryScreen()
                    2 -> PlansScreen(embedded = true)
                    else -> ProfileScreen(
                        scrollState = profileScroll,
                        onLoggedOut = onLoggedOut,
                        onOpenSub = onOpenSub,
                    )
                }
            }
        }
    }
}

/**
 * 底部导航：固定高度 + surface 底 + 1px 发丝边，与网站控制台的卡片体系一致。
 * 选中态只用品牌蓝，未选中用 onSurfaceVariant，不引入第二种强调色。
 */
@Composable
private fun AppBottomBar(
    current: Int,
    onSelect: (Int) -> Unit,
) {
    Surface(
        // 液态玻璃：更透的底 + 顶部镜面高光 + 投影，浮在内容之上
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
        tonalElevation = 0.dp,
        shadowElevation = 18.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            androidx.compose.foundation.layout.Box(
                Modifier
                    .fillMaxWidth()
                    .height(Dimens.Border)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                            ),
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // 底部手势条 / 导航栏安全区，内容不被系统栏遮挡
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    // 固定高度：不随内容、字号变化
                    .height(Dimens.TopBarHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, item ->
                    BottomBarItem(
                        item = item,
                        selected = current == index,
                        onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomBarItem(
    item: Tab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    // 选中态指示块只做透明度过渡（opacity），≤200ms
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(AppMotion.Fast),
        label = "nav-indicator",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(AppShapes.Chip)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f * indicatorAlpha))
                .padding(horizontal = Dimens.Space3, vertical = Dimens.Space1),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                item.icon,
                contentDescription = item.label,
                tint = tint,
                modifier = Modifier.size(Dimens.IconLg),
            )
        }
        Spacer(Modifier.height(Dimens.Space1))
        Text(
            item.label,
            style = AppType.Micro,
            color = tint,
            maxLines = 1,
            // 文字与图标重复描述同一含义，读屏时只保留图标的无障碍标签
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}
