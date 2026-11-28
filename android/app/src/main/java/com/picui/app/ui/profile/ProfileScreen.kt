package com.picui.app.ui.profile

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.picui.app.BuildConfig
import com.picui.app.PicuiApplication
import com.picui.app.data.ClientCache
import com.picui.app.data.UserProfile
import com.picui.app.ui.AnimatedProgress
import com.picui.app.ui.CapacityBar
import com.picui.app.ui.PromoCard
import com.picui.app.ui.RowDivider
import com.picui.app.ui.SectionTitle
import com.picui.app.ui.SettingsGroup
import com.picui.app.ui.SettingsRow
import com.picui.app.ui.StatTile
import com.picui.app.ui.PageHeader
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.LoadingBox
import com.picui.app.ui.formatSizeKb
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import com.picui.app.ui.more.SubPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 缓存键带版本号：升级后旧快照（没有 group_id 字段）自动失效，避免 SVIP 误显示「解锁」
private val CACHE_KEY_PROFILE = "profile_snapshot_v" + BuildConfig.APP_VERSION_CODE

class ProfileViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository
    private val cacheCtx = app.applicationContext

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var profile by mutableStateOf<UserProfile?>(null)
        private set
    var loggingOut by mutableStateOf(false)
        private set

    init {
        loadCached()
        refresh()
    }

    /** 上次的账户信息先铺出来，头像/容量不用等接口 */
    private fun loadCached() {
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) {
                ClientCache.get<UserProfile>(cacheCtx, CACHE_KEY_PROFILE, UserProfile::class.java)
            } ?: return@launch
            if (profile == null) profile = cached
        }
    }

    fun refresh() {
        viewModelScope.launch {
            if (profile == null) loading = true
            error = null
            try {
                val fresh = repo.profile()
                profile = fresh
                withContext(Dispatchers.IO) { ClientCache.put(cacheCtx, CACHE_KEY_PROFILE, fresh) }
            } catch (e: Exception) {
                error = e.message ?: "获取账户信息失败"
            } finally {
                loading = false
            }
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            loggingOut = true
            runCatching { repo.logout() }
            // 换账号不能看到上一个人的图库/套餐/资料缓存
            withContext(Dispatchers.IO) { ClientCache.clear(cacheCtx) }
            loggingOut = false
            onDone()
        }
    }
}

@Composable
fun ProfileScreen(
    onLoggedOut: () -> Unit,
    onOpenSub: (SubPage) -> Unit,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
) {
    val vm: ProfileViewModel = viewModel()
    var confirmLogout by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (vm.profile == null && !vm.loading) vm.refresh()
    }

    RefreshableBox(
        refreshing = vm.loading && vm.profile != null,
        onRefresh = { vm.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(Dimens.PagePadding),
        ) {
            PageHeader(
            title = "我的",
            subtitle = "账号与功能",
            actions = {
                IconButton(onClick = { vm.refresh() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新")
                }
            },
        )

        Spacer(Modifier.height(12.dp))

        when {
            vm.loading && vm.profile == null -> Box(Modifier.fillMaxWidth().height(240.dp)) { LoadingBox() }
            vm.error != null && vm.profile == null -> Box(Modifier.fillMaxWidth().height(240.dp)) {
                ErrorBox(vm.error!!, onRetry = { vm.refresh() })
            }
            vm.profile == null -> Box(Modifier.fillMaxWidth().height(200.dp)) { LoadingBox() }
            else -> {
                val p = vm.profile!!

                val usedPercent = if (p.capacityKb <= 0) 0 else ((p.sizeKb / p.capacityKb) * 100).toInt()

                // ---------- 账号头部：品牌浅底卡（头像 + 容量），不再用白字压浅灰底 ----------
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.Hero)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                        .border(
                            Dimens.Border,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            AppShapes.Hero,
                        )
                        .padding(Dimens.Space4),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserAvatar(
                                name = p.name ?: p.username ?: p.email,
                                avatar = p.avatar,
                            )
                            Spacer(Modifier.width(Dimens.Space4))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    p.name ?: p.username ?: "用户",
                                    style = AppType.Headline,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    p.email ?: p.username ?: "",
                                    style = AppType.Caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.height(Dimens.Space4))
                        CapacityBar(usedKb = p.sizeKb, totalKb = p.capacityKb)
                    }
                }

                Spacer(Modifier.height(Dimens.Space3))

                // ---------- 三个数字块 ----------
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
                    StatTile(
                        icon = Icons.Default.PhotoLibrary,
                        value = "${p.imageNum}",
                        label = "图片",
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        icon = Icons.Default.PhotoAlbum,
                        value = "${p.albumNum}",
                        label = "相册",
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        icon = Icons.Default.Storage,
                        value = formatSizeKb((p.capacityKb - p.sizeKb).coerceAtLeast(0.0)),
                        label = "剩余容量",
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(Dimens.Space3))

                // SVIP 已是最高等级，不再提示「解锁」；只按容量情况给建议
                val isSvip = p.isSvip || p.groupId == 3
                if (usedPercent >= 85) {
                    PromoCard(
                        title = "容量快用完了",
                        description = "已用 $usedPercent%，加购存储套餐可继续上传",
                        action = "去加购",
                        onClick = { onOpenSub(SubPage.PLANS) },
                    )
                } else if (!isSvip) {
                    PromoCard(
                        title = "解锁 CDN-OS 加速",
                        description = "SVIP 专属国内加速线路，图片打开更快",
                        action = "去看看",
                        onClick = { onOpenSub(SubPage.PLANS) },
                    )
                }

                // ---------- 功能分组 ----------
                SectionTitle("内容")
                SettingsGroup {
                    SettingsRow(Icons.Default.PhotoAlbum, "我的相册") { onOpenSub(SubPage.ALBUMS) }
                    RowDivider()
                    SettingsRow(Icons.Default.Share, "我的分享") { onOpenSub(SubPage.SHARES) }
                    RowDivider()
                    SettingsRow(
                        Icons.Default.Shield,
                        "违规记录",
                        tint = com.picui.app.ui.theme.AppColors.Warning,
                    ) { onOpenSub(SubPage.VIOLATIONS) }
                }

                SectionTitle("服务")
                SettingsGroup {
                    SettingsRow(Icons.AutoMirrored.Filled.ReceiptLong, "我的套餐") { onOpenSub(SubPage.SUBSCRIBES) }
                    RowDivider()
                    SettingsRow(Icons.Default.Schedule, "订单记录") { onOpenSub(SubPage.ORDERS) }
                    RowDivider()
                    SettingsRow(Icons.Default.ShoppingCart, "购买服务") { onOpenSub(SubPage.PLANS) }
                    RowDivider()
                    SettingsRow(Icons.Default.CardGiftcard, "兑换码") { onOpenSub(SubPage.REDEEM) }
                    RowDivider()
                    SettingsRow(Icons.Default.SupportAgent, "我的工单") { onOpenSub(SubPage.TICKETS) }
                }

                SectionTitle("开发者")
                SettingsGroup {
                    SettingsRow(Icons.Default.Key, "API Token") { onOpenSub(SubPage.TOKENS) }
                }

                SectionTitle("其他")
                SettingsGroup {
                    SettingsRow(Icons.Default.Settings, "账号设置") { onOpenSub(SubPage.SETTINGS) }
                    RowDivider()
                    SettingsRow(
                        Icons.Default.SystemUpdate,
                        "版本更新",
                        value = "v" + BuildConfig.APP_VERSION_NAME,
                    ) { onOpenSub(SubPage.UPDATES) }
                }

                Spacer(Modifier.height(Dimens.Space5))

                TextButton(
                    onClick = { confirmLogout = true },
                    enabled = !vm.loggingOut,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconSm),
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (vm.loggingOut) "退出中…" else "退出登录",
                        style = AppType.Body,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(Modifier.height(Dimens.Space2))
                Text(
                    "PICUI 图床 · picui.cn",
                    style = AppType.Micro,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }

    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("退出登录") },
            text = { Text("确定要退出当前账号吗？") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    vm.logout(onLoggedOut)
                }) {
                    Text("退出", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("取消") }
            },
        )
    }
}

/** 无头像时用昵称首字符 + 半透明渐变底，比灰色默认人像更有辨识度 */
@Composable
private fun UserAvatar(
    name: String?,
    avatar: String?,
    modifier: Modifier = Modifier,
) {
    val initial = remember(name) {
        val n = name?.trim().orEmpty()
        if (n.isEmpty()) "P" else n.first().toString().uppercase()
    }
    Box(
        modifier = modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f))
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (avatar.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(initial, style = AppType.Headline, color = Color.White)
            }
        } else {
            AsyncImage(
                model = avatar,
                contentDescription = "用户头像",
                placeholder = ColorPainter(Color.White.copy(alpha = 0.2f)),
                error = ColorPainter(Color.White.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun StatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = AppShapes.Card,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun fraction(used: Double, total: Double): Float =
    if (total <= 0) 0f else (used / total).toFloat().coerceIn(0f, 1f)

private fun percent(used: Double, total: Double): Int =
    (fraction(used, total) * 100).toInt()
