package com.picui.desktop

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// 登录
// ---------------------------------------------------------------------------

@Composable
fun LoginScreen(
    busy: Boolean,
    msg: String?,
    autoFilled: Boolean,
    onPasswordLogin: (String, String) -> Unit,
    onOpenBrowser: () -> Unit,
    onManualCode: (String) -> Unit,
) {
    val p = P()
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var manual by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }

    Row(Modifier.fillMaxSize()) {
        // 品牌区
        Column(
            Modifier.width(420.dp).fillMaxHeight()
                .background(Brush.verticalGradient(listOf(Color(0xFF0B4E79), Color(0xFF0B7ED0), Color(0xFF3AA9F0))))
                .padding(38.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = remember { brandImage(96).toComposeImageBitmap() },
                        contentDescription = "PICUI",
                        modifier = Modifier.size(38.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text("PICUI", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(54.dp))
            Text("图片托管\n从此更简单", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 42.sp)
            Spacer(Modifier.height(16.dp))
            Text(
                "上传、管理、分享你的图片。Windows 原生客户端，上传与管理都在本地界面完成。",
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 13.sp,
                lineHeight = 21.sp,
            )
            Spacer(Modifier.weight(1f))
            listOf(
                Glyph.Upload to "拖拽 / 多选批量上传",
                Glyph.Gallery to "图库、相册、分享管理",
                Glyph.Crown to "套餐与订单一站购买",
            ).forEach { (icon, text) ->
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) { GlyphIcon(icon, Color.White, 13.dp, 1.8.dp) }
                    Spacer(Modifier.width(10.dp))
                    Text(text, color = Color.White.copy(alpha = 0.88f), fontSize = 12.5.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        // 表单区
        Box(Modifier.weight(1f).fillMaxHeight().background(p.bgBottom), contentAlignment = Alignment.Center) {
            Column(Modifier.width(330.dp)) {
                Text("欢迎回来", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                Spacer(Modifier.height(6.dp))
                Text("登录后即可管理你的图床", fontSize = 12.sp, color = p.sub)
                Spacer(Modifier.height(24.dp))

                PicuiTextField(account, { account = it }, label = "邮箱 / 用户名", placeholder = "name@example.com")
                Spacer(Modifier.height(12.dp))
                PicuiTextField(
                    password, { password = it },
                    label = "密码", placeholder = "登录密码", password = true,
                    onDone = { if (!busy && account.isNotBlank() && password.isNotBlank()) onPasswordLogin(account.trim(), password) },
                )
                if (msg != null && !autoFilled) {
                    Spacer(Modifier.height(10.dp))
                    Text(msg, fontSize = 11.5.sp, color = p.danger)
                }
                Spacer(Modifier.height(18.dp))
                PicuiButton(
                    "登录",
                    { if (!busy) onPasswordLogin(account.trim(), password) },
                    enabled = account.isNotBlank() && password.isNotBlank(),
                    loading = busy,
                    modifier = Modifier.fillMaxWidth(),
                    kindGlyph = Glyph.User,
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DividerLine(Modifier.weight(1f))
                    Text("  或  ", fontSize = 11.sp, color = p.sub)
                    DividerLine(Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                PicuiButton(
                    "浏览器授权登录",
                    { if (!busy) onOpenBrowser() },
                    kind = "ghost",
                    kindGlyph = Glyph.Qr,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (autoFilled) "正在等待浏览器授权…" else "在浏览器完成授权后会自动回到本客户端",
                    fontSize = 11.sp,
                    color = p.sub,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    if (manual) "收起授权码" else "使用授权码登录",
                    fontSize = 11.5.sp,
                    color = p.accent,
                    modifier = Modifier.clickable { manual = !manual },
                )
                if (manual) {
                    Spacer(Modifier.height(10.dp))
                    PicuiTextField(code, { code = it }, label = "授权码", placeholder = "粘贴网页上显示的授权码")
                    Spacer(Modifier.height(10.dp))
                    PicuiButton("验证授权码", { if (code.isNotBlank()) onManualCode(code.trim()) }, kind = "soft", compact = true)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 主外壳：侧边栏 + 顶栏 + 页面
// ---------------------------------------------------------------------------

private data class NavEntry(val key: String, val label: String, val icon: Glyph)

private val NAV_GROUPS = listOf(
    "工作台" to listOf(
        NavEntry("upload", "上传", Glyph.Upload),
        NavEntry("gallery", "图库", Glyph.Gallery),
        NavEntry("albums", "相册", Glyph.Album),
        NavEntry("shares", "分享", Glyph.Share),
    ),
    "服务" to listOf(
        NavEntry("plans", "套餐", Glyph.Crown),
        NavEntry("orders", "订单", Glyph.Order),
        NavEntry("tickets", "工单", Glyph.Ticket),
        NavEntry("violations", "违规", Glyph.Shield),
    ),
    "账户" to listOf(
        NavEntry("account", "账户", Glyph.User),
        NavEntry("settings", "设置", Glyph.Settings),
    ),
)

@Composable
fun MainShell(
    page: String,
    onPage: (String) -> Unit,
    profile: Profile?,
    uploads: List<UploadItem>,
    images: List<ImageRow>,
    imagesLoading: Boolean,
    imagesError: String?,
    imagesLast: Int,
    keyword: String,
    onKeyword: (String) -> Unit,
    albums: List<AlbumRow>,
    shares: List<ShareRow>,
    plans: List<PlanRow>,
    orders: List<OrderRow>,
    subs: List<SubscribeRow>,
    tokens: List<TokenRow>,
    tickets: List<TicketRow>,
    violations: List<ViolationRow>,
    onDeleteViolation: (Long) -> Unit,
    onPayOrder: (OrderRow) -> Unit,
    listLoading: Boolean,
    listError: String?,
    openTicket: TicketRow?,
    replies: List<ReplyRow>,
    replyLoading: Boolean,
    checking: Boolean,
    strategies: List<StrategyRow>,
    albumsForUpload: List<AlbumRow>,
    upAlbumId: Long?,
    upPermission: Int,
    upStrategyId: Int?,
    onAlbum: (Long?) -> Unit,
    onPermission: (Int) -> Unit,
    onStrategy: (Int?) -> Unit,
    onPickFiles: () -> Unit,
    onCopyAllUploads: () -> Unit,
    onExportUploads: (String) -> Unit,
    onRefreshGallery: () -> Unit,
    onRefreshLists: () -> Unit,
    onLoadMore: () -> Unit,
    onDeleteImages: (List<String>) -> Unit,
    onCreateShare: (List<String>) -> Unit,
    onCreateAlbum: (String) -> Unit,
    onDeleteAlbum: (Long) -> Unit,
    onRenameAlbum: (AlbumRow) -> Unit,
    onSetCover: (AlbumRow) -> Unit,
    onChangeAvatar: () -> Unit,
    onAppeal: (ViolationRow) -> Unit,
    onDeleteShare: (Long) -> Unit,
    onBuyPlan: (PlanRow) -> Unit,
    onCancelOrder: (Long) -> Unit,
    onOpenTicket: (TicketRow) -> Unit,
    onCloseTicketPanel: () -> Unit,
    onReply: (String) -> Unit,
    onUrgeTicket: (TicketRow) -> Unit,
    onCreateTicket: (String, String) -> Unit,
    onCreateToken: (String) -> Unit,
    onDeleteToken: (Long) -> Unit,
    onRedeem: (String) -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenDialog: (String) -> Unit,
    onLogout: () -> Unit,
    prefs: Prefs,
    onPrefs: (Prefs) -> Unit,
    update: UpdateState,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onTestNotify: () -> Unit,
    onPreviewImage: (String) -> Unit,
) {
    val p = P()
    Row(Modifier.fillMaxSize()) {
        // ---- 侧边栏
        Column(
            Modifier.width(216.dp).fillMaxHeight()
                .background(p.surface.copy(alpha = if (p.dark) 0.92f else 0.72f))
                .padding(horizontal = 12.dp, vertical = 18.dp),
        ) {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(p.accent, p.accent2))),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = remember { brandImage(72).toComposeImageBitmap() },
                        contentDescription = null,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("PICUI", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = p.ink)
                    Text("v$DESKTOP_VERSION_NAME", fontSize = 10.sp, color = p.sub)
                }
            }
            Spacer(Modifier.height(18.dp))

            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                NAV_GROUPS.forEach { (title, entries) ->
                    Text(
                        title,
                        fontSize = 10.5.sp,
                        color = p.sub,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
                    )
                    entries.forEach { e -> NavItem(e.label, e.icon, page == e.key) { onPage(e.key) } }
                    Spacer(Modifier.height(12.dp))
                }
            }
            DividerLine(Modifier.padding(horizontal = 8.dp))
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(p.surfaceAlt)
                    .clickable { onPage("account") }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val avatarUrl = (profile?.avatar ?: "").let { if (it.startsWith("/")) "https://picui.cn" + it else it }
                var avatarBmp by remember(avatarUrl) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
                LaunchedEffect(avatarUrl) {
                    avatarBmp = if (avatarUrl.isBlank()) null else withContext(Dispatchers.IO) {
                        runCatching {
                            java.net.URI(avatarUrl).toURL().openStream().use { it.readBytes() }
                                .let { bytes -> org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap() }
                        }.getOrNull()
                    }
                }
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(Brush.linearGradient(listOf(p.accent, p.accent2))),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarBmp != null) {
                        Image(avatarBmp!!, null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Text((profile?.name ?: "?").take(1).uppercase(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(profile?.name ?: "未登录", fontSize = 12.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(profile?.group ?: "-", fontSize = 10.sp, color = p.sub, maxLines = 1)
                }
                GlyphIcon(Glyph.ChevronRight, p.sub, 12.dp, 1.8.dp)
            }
        }

        // 竖向分隔
        Box(Modifier.fillMaxHeight().width(1.dp).background(p.lineSoft))

        // ---- 内容区
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(
                Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(pageTitle(page), fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                    Text(pageSubtitle(page, profile, images.size), fontSize = 11.5.sp, color = p.sub)
                }
                if (page != "settings") {
                    PicuiButton("上传图片", onPickFiles, kindGlyph = Glyph.Upload, kind = "primary", compact = true)
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth().padding(start = 26.dp, end = 26.dp, top = 6.dp, bottom = 22.dp)) {
                Crossfade(targetState = page, animationSpec = tween(220), label = "page") { cur ->
                    when (cur) {
                        "gallery" -> GalleryGrid(
                            images, imagesLoading, imagesError, imagesLast, keyword, onKeyword,
                            onRefresh = onRefreshGallery, onLoadMore = onLoadMore,
                            onDelete = onDeleteImages, onShare = onCreateShare,
                            onPreview = onPreviewImage,
                        )
                        "albums" -> AlbumsPage(
                            albums, listLoading, listError,
                            onRefresh = onRefreshLists,
                            onCreate = { onOpenDialog("album") },
                            onDelete = onDeleteAlbum,
                            onSetCover = onSetCover,
                            onRename = onRenameAlbum,
                        )
                        "shares" -> SharesPage(shares, listLoading, listError, onDelete = onDeleteShare)
                        "plans" -> PlansPage(plans, subs, listLoading, listError, profile, onBuy = onBuyPlan)
                        "orders" -> OrdersPage(orders, listLoading, listError, onCancel = onCancelOrder, onPay = onPayOrder)
                        "violations" -> ViolationsPage(violations, listLoading, listError, onDeleteViolation, onAppeal)
                        "tickets" -> TicketsPage(
                            tickets, listLoading, listError, openTicket, replies, replyLoading,
                            profile?.id ?: -1L,
                            onOpen = onOpenTicket, onClose = onCloseTicketPanel, onReply = onReply,
                            onUrge = onUrgeTicket, onNew = { onOpenDialog("ticket") },
                        )
                        "account" -> AccountPage(
                            profile, subs, tokens, listError,
                            onRedeem = { onOpenDialog("redeem") },
                            onNewToken = { onOpenDialog("token") },
                            onDeleteToken = onDeleteToken,
                            onChangeAvatar = onChangeAvatar,
                            onOpenSettings = { onPage("settings") },
                        )
                        "settings" -> SettingsPage(
                            prefs = prefs,
                            onPrefs = onPrefs,
                            profile = profile,
                            albums = albumsForUpload,
                            strategies = strategies,
                            update = update,
                            onCheckUpdate = onCheckUpdate,
                            onDownloadUpdate = onDownloadUpdate,
                            onInstallUpdate = onInstallUpdate,
                            onAvatar = onChangeAvatar,
                            onOpenAccount = { onPage("account") },
                            onLogout = onLogout,
                            onTestNotify = onTestNotify,
                        )
                        else -> UploadPage(
                            uploads, onPickFiles, strategies, albums,
                            upAlbumId, upPermission, upStrategyId,
                            onAlbum = onAlbum,
                            onPermission = onPermission,
                            onStrategy = onStrategy,
                            onCopyAll = onCopyAllUploads,
                            onExport = onExportUploads,
                        )
                    }
                }
            }
        }
    }
}

private fun pageTitle(page: String) = when (page) {
    "gallery" -> "图库"
    "albums" -> "相册"
    "shares" -> "分享"
    "plans" -> "套餐"
    "orders" -> "订单"
    "tickets" -> "工单"
    "violations" -> "违规记录"
    "account" -> "账户"
    "settings" -> "设置"
    else -> "上传"
}

private fun pageSubtitle(page: String, profile: Profile?, imageCount: Int) = when (page) {
    "gallery" -> "共 $imageCount 张已加载 · 支持搜索、预览与批量操作"
    "albums" -> "整理图片用的分组"
    "shares" -> "分享链接管理"
    "plans" -> "会员与存储套餐，客户端内直接购买"
    "orders" -> "订单记录与支付状态"
    "tickets" -> "提交问题、查看回复"
    "violations" -> "被判定违规的图片，可在此删除或申诉"
    "account" -> profile?.let { "${it.name} · ${it.group}" } ?: "账号信息"
    "settings" -> "偏好、通知与关于"
    else -> "选择图片上传，完成后复制外链"
}

@Composable
private fun NavItem(text: String, icon: Glyph, selected: Boolean, onClick: () -> Unit) {
    val p = P()
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) p.accentSoft else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(icon, if (selected) p.accent else p.sub, 16.dp, 1.7.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) p.accent else p.inkSoft,
        )
    }
}

// ---------------------------------------------------------------------------
// 通用
// ---------------------------------------------------------------------------

@Composable
internal fun ErrorBanner(text: String?) {
    if (text == null) return
    val p = P()
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(p.dangerSoft)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(Glyph.Warning, p.danger, 14.dp, 1.8.dp)
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 11.5.sp, color = p.danger, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun LoadingBox() {
    val p = P()
    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = p.accent)
    }
}

@Composable
private fun PickChip(label: String, value: String, menu: @Composable (close: () -> Unit) -> Unit) {
    val p = P()
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(9.dp))
                .background(p.surface)
                .border(1.dp, p.line, RoundedCornerShape(9.dp))
                .clickable { open = true }
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label + "：", fontSize = 11.sp, color = p.sub)
            Text(value, fontSize = 12.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(4.dp))
            GlyphIcon(Glyph.ChevronRight, p.sub, 11.dp, 1.8.dp, )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            menu { open = false }
        }
    }
}

// ---------------------------------------------------------------------------
// 上传
// ---------------------------------------------------------------------------

@Composable
fun UploadPage(
    uploads: List<UploadItem>,
    onPickFiles: () -> Unit,
    strategies: List<StrategyRow>,
    albums: List<AlbumRow>,
    upAlbumId: Long?,
    upPermission: Int,
    upStrategyId: Int?,
    onAlbum: (Long?) -> Unit,
    onPermission: (Int) -> Unit,
    onStrategy: (Int?) -> Unit,
    onCopyAll: () -> Unit = {},
    onExport: (String) -> Unit = {},
) {
    val p = P()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            PickChip("相册", albums.firstOrNull { it.id == upAlbumId }?.name ?: "不放入相册") { close ->
                DropdownMenuItem(text = { Text("不放入相册") }, onClick = { onAlbum(null); close() })
                albums.forEach { a ->
                    DropdownMenuItem(text = { Text(a.name) }, onClick = { onAlbum(a.id); close() })
                }
            }
            Spacer(Modifier.width(8.dp))
            PickChip("可见性", if (upPermission == 1) "公开" else "私有") { close ->
                DropdownMenuItem(text = { Text("私有") }, onClick = { onPermission(0); close() })
                DropdownMenuItem(text = { Text("公开") }, onClick = { onPermission(1); close() })
            }
            Spacer(Modifier.width(8.dp))
            PickChip("线路", strategies.firstOrNull { it.id == upStrategyId }?.name ?: "默认线路") { close ->
                DropdownMenuItem(text = { Text("默认线路") }, onClick = { onStrategy(null); close() })
                strategies.forEach { s ->
                    DropdownMenuItem(text = { Text(s.name) }, onClick = { onStrategy(s.id); close() })
                }
            }
            Spacer(Modifier.weight(1f))
            Text("可把图片直接拖进窗口", fontSize = 11.sp, color = p.sub)
        }

        Spacer(Modifier.height(12.dp))
        Column(
            Modifier.fillMaxWidth().height(208.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(p.accentSoft.copy(alpha = 0.55f))
                .border(1.5.dp, p.accent.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                .clickable { onPickFiles() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(15.dp)).background(p.surface),
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(Glyph.Upload, p.accent, 24.dp, 1.8.dp) }
            Spacer(Modifier.height(13.dp))
            Text("点击选择图片上传", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.ink)
            Spacer(Modifier.height(5.dp))
            Text("支持 JPG / PNG / GIF / WebP，可多选，上传后自动复制链接", fontSize = 11.5.sp, color = p.sub)
        }

        Spacer(Modifier.height(22.dp))
        SectionTitle(
            "上传记录",
            "${uploads.count { it.status == "已完成" }} 成功 / ${uploads.size} 总计",
        )
        if (uploads.any { it.status == "已完成" }) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PicuiButton("复制全部", onCopyAll, kind = "soft", compact = true, kindGlyph = Glyph.Copy)
                PicuiButton("导出 TXT", { onExport("txt") }, kind = "ghost", compact = true)
                PicuiButton("导出 Excel", { onExport("csv") }, kind = "ghost", compact = true)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (uploads.isEmpty()) {
            EmptyState(Glyph.Cloud, "还没有上传记录", "选择图片后会显示在这里")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                uploads.asReversed().forEach { item ->
                    PicuiCard(padding = 13.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(8.dp).clip(CircleShape).background(
                                    when {
                                        item.failed -> p.danger
                                        item.status == "已完成" -> p.success
                                        else -> p.accent2
                                    },
                                ),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontSize = 12.5.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.status, fontSize = 11.sp, color = if (item.failed) p.danger else p.sub)
                            }
                            if (item.url != null) {
                                PicuiButton("复制链接", { copyToClipboard(item.url!!) }, kind = "soft", compact = true, kindGlyph = Glyph.Copy)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

// ---------------------------------------------------------------------------
// 图库
// ---------------------------------------------------------------------------

@Composable
fun GalleryPage(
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

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PicuiTextField(
                keyword, onKeyword,
                placeholder = "搜索文件名",
                modifier = Modifier.width(280.dp),
            )
            Spacer(Modifier.width(8.dp))
            PicuiButton(if (loading) "加载中…" else "刷新", onRefresh, kind = "ghost", kindGlyph = Glyph.Refresh, compact = true, enabled = !loading)
            Spacer(Modifier.weight(1f))
            if (selected.isNotEmpty()) {
                Text("${selected.size} 项", fontSize = 12.sp, color = p.sub)
                Spacer(Modifier.width(8.dp))
                PicuiButton("创建分享", { onShare(selected.toList()) }, kind = "soft", kindGlyph = Glyph.Share, compact = true)
                Spacer(Modifier.width(6.dp))
                PicuiButton("删除", { confirmDelete = true }, kind = "danger", kindGlyph = Glyph.Trash, compact = true)
            }
        }
        Spacer(Modifier.height(10.dp))
        ErrorBanner(error)

        when {
            loading && images.isEmpty() -> LoadingBox()
            images.isEmpty() && loading -> SkeletonGrid()
            images.isEmpty() && error == null -> EmptyState(Glyph.Gallery, "还没有图片", "去「上传」页传一张吧", "去上传", onRefresh)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(images) { img ->
                    val checked = selected.contains(img.key)
                    PicuiCard(padding = 10.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on ->
                                    selected = if (on) selected + img.key else selected - img.key
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = p.accent,
                                    uncheckedColor = p.line,
                                ),
                            )
                            Box(
                                Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)).background(p.accentSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    img.name.substringAfterLast('.', "IMG").take(3).uppercase(),
                                    fontSize = 10.sp, color = p.accent, fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(img.name, fontSize = 12.5.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${img.size} · ${img.date}", fontSize = 11.sp, color = p.sub)
                            }
                            PicuiButton("预览", { onPreview(img.url) }, kind = "text", compact = true, kindGlyph = Glyph.Search)
                            var menu by remember { mutableStateOf(false) }
                            Box {
                                PicuiButton("复制", { menu = true }, kind = "text", compact = true, kindGlyph = Glyph.Copy)
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text("图片链接") }, onClick = { copyToClipboard(img.url); menu = false })
                                    DropdownMenuItem(text = { Text("Markdown") }, onClick = { copyToClipboard(img.markdown); menu = false })
                                    DropdownMenuItem(text = { Text("HTML") }, onClick = { copyToClipboard(img.html); menu = false })
                                }
                            }
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                        if (error == null) {
                            PicuiButton(
                                if (loading) "加载中…" else "加载更多",
                                onLoadMore,
                                kind = "ghost",
                                enabled = !loading,
                                compact = true,
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        ModalOverlay({ confirmDelete = false }) {
            DialogCard(420.dp) {
                DialogHeader("删除 ${selected.size} 张图片？", "删除后不可恢复")
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.weight(1f))
                    PicuiButton("取消", { confirmDelete = false }, kind = "ghost")
                    PicuiButton(
                        "删除",
                        {
                            onDelete(selected.toList())
                            selected = emptySet()
                            confirmDelete = false
                        },
                        kind = "danger",
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 相册 / 分享
// ---------------------------------------------------------------------------

@Composable
fun AlbumsPage(
    albums: List<AlbumRow>,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onCreate: () -> Unit,
    onDelete: (Long) -> Unit,
    onRename: (AlbumRow) -> Unit,
    onSetCover: (AlbumRow) -> Unit,
) {
    val p = P()
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("共 ${albums.size} 个相册", fontSize = 12.sp, color = p.sub)
            Spacer(Modifier.weight(1f))
            PicuiButton("新建相册", onCreate, kindGlyph = Glyph.Plus, compact = true)
        }
        Spacer(Modifier.height(12.dp))
        ErrorBanner(error)
        when {
            loading && albums.isEmpty() -> LoadingBox()
            albums.isEmpty() && error == null -> EmptyState(Glyph.Album, "还没有相册", "点右上角「新建相册」开始整理图片", "新建相册", onCreate)
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(230.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(albums) { a ->
                    PicuiCard(padding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(p.accentSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(a.name.take(1).uppercase(), fontSize = 15.sp, color = p.accent, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${a.imageNum} 张", fontSize = 11.sp, color = p.sub)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PicuiButton("封面", { onSetCover(a) }, kind = "ghost", compact = true)
                            PicuiButton("改名", { onRename(a) }, kind = "ghost", compact = true)
                            Spacer(Modifier.weight(1f))
                            PicuiButton("删除", { onDelete(a.id) }, kind = "text", compact = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SharesPage(shares: List<ShareRow>, loading: Boolean, error: String?, onDelete: (Long) -> Unit) {
    val p = P()
    Column(Modifier.fillMaxSize()) {
        Text("共 ${shares.size} 个分享 · 在图库多选后可创建分享", fontSize = 11.5.sp, color = p.sub)
        Spacer(Modifier.height(12.dp))
        ErrorBanner(error)
        when {
            loading && shares.isEmpty() -> LoadingBox()
            shares.isEmpty() && error == null -> EmptyState(Glyph.Share, "还没有分享", "在图库勾选图片后创建分享")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shares) { s ->
                    PicuiCard(padding = 13.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(p.accentSoft),
                                contentAlignment = Alignment.Center,
                            ) { GlyphIcon(Glyph.Link, p.accent, 16.dp, 1.7.dp) }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.url, fontSize = 12.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${s.type} · 浏览 ${s.viewNum} · ${s.createdAt}", fontSize = 10.5.sp, color = p.sub)
                            }
                            PicuiButton("复制", { copyToClipboard(s.url) }, kind = "soft", compact = true, kindGlyph = Glyph.Copy)
                            Spacer(Modifier.width(6.dp))
                            PicuiButton("删除", { onDelete(s.id) }, kind = "text", compact = true)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 套餐
// ---------------------------------------------------------------------------

@Composable
fun PlansPage(
    plans: List<PlanRow>,
    subs: List<SubscribeRow>,
    loading: Boolean,
    error: String?,
    profile: Profile?,
    onBuy: (PlanRow) -> Unit,
) {
    val p = P()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionTitle("当前生效", "已购套餐与有效期")
        Spacer(Modifier.height(10.dp))
        if (subs.isEmpty()) {
            EmptyState(Glyph.Crown, "暂无生效中的套餐", "可以在下方挑选需要的套餐")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                subs.forEach { s ->
                    PicuiCard(padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                                    .background(if (s.membership) p.warnSoft else p.accentSoft),
                                contentAlignment = Alignment.Center,
                            ) { GlyphIcon(Glyph.Crown, if (s.membership) p.warn else p.accent, 16.dp, 1.7.dp) }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.name, fontSize = 13.sp, color = p.ink, fontWeight = FontWeight.Medium)
                                Text(
                                    if (s.permanent) "永久有效" else "到期 ${s.expiredAt}",
                                    fontSize = 11.sp,
                                    color = p.sub,
                                )
                            }
                            if (s.capacity > 0) Pill(humanSize(s.capacity), "accent")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        val isSvip = profile?.groupId == 3
        val memberships = plans.filter { it.type == "membership" && !(isSvip && it.name.contains("海外")) }
        val storages = plans.filter { it.type != "membership" && !(isSvip && it.name.contains("海外")) }

        if (memberships.isNotEmpty()) {
            SectionTitle("会员套餐", "解锁加速与更高权益")
            Spacer(Modifier.height(10.dp))
            memberships.chunked(2).forEach { rowPlans ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowPlans.forEach { plan ->
                        Box(Modifier.weight(1f)) { PlanCard(plan, subs, onBuy) }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(20.dp))
        }

        if (storages.isNotEmpty()) {
            SectionTitle("存储套餐", "扩容储存空间，可叠加购买")
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                storages.forEach { plan -> PlanCard(plan, subs, onBuy) }
            }
        }

        if (plans.isEmpty() && loading) LoadingBox()
        ErrorBanner(error)
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun PlanCard(plan: PlanRow, subs: List<SubscribeRow>, onBuy: (PlanRow) -> Unit) {
    val p = P()
    val owned = subs.any { it.name == plan.name }
    PicuiCard(padding = 18.dp, hoverable = true, onClick = { onBuy(plan) }) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(plan.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                    if (plan.badge.isNotBlank()) {
                        Spacer(Modifier.width(7.dp))
                        Pill(plan.badge, if (plan.type == "membership") "warn" else "accent")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    plan.intro.ifBlank { plan.features.firstOrNull() ?: "" },
                    fontSize = 11.5.sp,
                    color = p.sub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("¥", fontSize = 12.sp, color = p.accent)
                    Text(
                        plan.tiers.firstOrNull()?.price ?: plan.price,
                        fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.accent,
                    )
                }
                if (plan.tiers.size > 1) {
                    Text("共 ${plan.tiers.size} 个周期", fontSize = 10.sp, color = p.sub)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        plan.features.take(3).forEach { f ->
            Row(Modifier.padding(vertical = 2.dp)) {
                GlyphIcon(Glyph.Check, p.success, 12.dp, 2.dp)
                Spacer(Modifier.width(7.dp))
                Text(f, fontSize = 11.sp, color = p.inkSoft)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (owned) Pill("已拥有", "success")
            Spacer(Modifier.weight(1f))
            PicuiButton(
                if (plan.renewable) "续费" else "购买",
                { onBuy(plan) },
                kind = "primary",
                compact = true,
                kindGlyph = Glyph.Wallet,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 订单
// ---------------------------------------------------------------------------

@Composable
fun OrdersPage(
    orders: List<OrderRow>,
    loading: Boolean,
    error: String?,
    onCancel: (Long) -> Unit,
    onPay: (OrderRow) -> Unit,
) {
    val p = P()
    Column(Modifier.fillMaxSize()) {
        ErrorBanner(error)
        when {
            loading && orders.isEmpty() -> LoadingBox()
            orders.isEmpty() && error == null -> EmptyState(Glyph.Order, "还没有订单", "在「套餐」页购买后会出现在这里")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(orders) { o ->
                    PicuiCard(padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            o.paid -> p.successSoft
                                            o.canceled -> p.surfaceAlt
                                            else -> p.warnSoft
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                GlyphIcon(
                                    when {
                                        o.paid -> Glyph.Check
                                        o.canceled -> Glyph.Close
                                        else -> Glyph.Wallet
                                    },
                                    when {
                                        o.paid -> p.success
                                        o.canceled -> p.sub
                                        else -> p.warn
                                    },
                                    17.dp, 1.8.dp,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(o.planName, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.ink)
                                Text(
                                    "${o.tradeNo} · ${o.createdAt}",
                                    fontSize = 10.5.sp, color = p.sub,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("¥${o.amount}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                                Spacer(Modifier.height(3.dp))
                                Pill(
                                    when {
                                        o.paid -> "已支付"
                                        o.canceled -> "已取消"
                                        else -> "待支付"
                                    },
                                    when {
                                        o.paid -> "success"
                                        o.canceled -> "muted"
                                        else -> "warn"
                                    },
                                )
                            }
                            if (!o.paid && !o.canceled) {
                                Spacer(Modifier.width(10.dp))
                                PicuiButton("去支付", { onPay(o) }, kind = "primary", compact = true, kindGlyph = Glyph.Qr)
                                Spacer(Modifier.width(6.dp))
                                PicuiButton("取消", { onCancel(o.id) }, kind = "text", compact = true)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 违规
// ---------------------------------------------------------------------------

@Composable
fun ViolationsPage(
    items: List<ViolationRow>,
    loading: Boolean,
    error: String?,
    onDelete: (Long) -> Unit,
    onAppeal: (ViolationRow) -> Unit,
) {
    val p = P()
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.warnSoft)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphIcon(Glyph.Shield, p.warn, 15.dp, 1.7.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                "违规图片请及时删除；如对判定有疑问可提交申诉。记录会按保留天数自动清理，累计次数不受影响。",
                fontSize = 11.sp, color = p.warn,
            )
        }
        Spacer(Modifier.height(12.dp))
        ErrorBanner(error)
        when {
            loading && items.isEmpty() -> LoadingBox()
            items.isEmpty() && error == null -> EmptyState(Glyph.Shield, "没有违规记录", "继续保持")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items) { v ->
                    PicuiCard(padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(p.dangerSoft),
                                contentAlignment = Alignment.Center,
                            ) { GlyphIcon(Glyph.Warning, p.danger, 16.dp, 1.7.dp) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    v.imageName.ifBlank { "违规图片 #" + v.id },
                                    fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.ink,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    v.desc + " · " + v.createdAt + " · IP " + v.ip,
                                    fontSize = 10.5.sp, color = p.sub,
                                )
                            }
                            PicuiButton("申诉", { onAppeal(v) }, kind = "ghost", compact = true)
                            Spacer(Modifier.width(6.dp))
                            PicuiButton("删除图片", { onDelete(v.id) }, kind = "danger", compact = true)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 工单
// ---------------------------------------------------------------------------

@Composable
fun TicketsPage(
    tickets: List<TicketRow>,
    loading: Boolean,
    error: String?,
    openTicket: TicketRow?,
    replies: List<ReplyRow>,
    replyLoading: Boolean,
    myId: Long,
    onOpen: (TicketRow) -> Unit,
    onClose: () -> Unit,
    onReply: (String) -> Unit,
    onUrge: (TicketRow) -> Unit,
    onNew: () -> Unit,
) {
    val p = P()
    if (openTicket != null) {
        var text by remember { mutableStateOf("") }
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PicuiButton("返回", onClose, kind = "text", kindGlyph = Glyph.ChevronRight, compact = true)
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(openTicket.title, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = p.ink)
                    Text("#${openTicket.issueNo}", fontSize = 11.sp, color = p.sub)
                }
                if (openTicket.status == 1) {
                    PicuiButton("催单", { onUrge(openTicket) }, kind = "ghost", compact = true)
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (replyLoading) LoadingBox()
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(replies) { r ->
                        val mine = r.userId == myId
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                            Column(
                                Modifier.widthIn(max = 520.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (mine) p.accentSoft else p.surface)
                                    .border(1.dp, if (mine) p.accent.copy(alpha = 0.18f) else p.line, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                            ) {
                                Text(r.content, fontSize = 12.5.sp, color = p.ink, lineHeight = 19.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(r.createdAt, fontSize = 10.sp, color = p.sub)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (openTicket.status == 2) {
                // 已完成：不再允许回复，避免与服务端状态不一致
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text("该工单已完成，如需继续沟通请新建工单", fontSize = 12.sp, color = p.sub)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PicuiTextField(text, { text = it }, placeholder = "输入回复内容…", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    PicuiButton(
                        "发送",
                        { if (text.isNotBlank()) { onReply(text.trim()); text = "" } },
                        kind = "primary",
                        kindGlyph = Glyph.Spark,
                        enabled = text.isNotBlank(),
                    )
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("共 ${tickets.size} 个工单", fontSize = 12.sp, color = p.sub)
            Spacer(Modifier.weight(1f))
            PicuiButton("提交工单", onNew, kindGlyph = Glyph.Plus, compact = true)
        }
        Spacer(Modifier.height(12.dp))
        ErrorBanner(error)
        when {
            loading && tickets.isEmpty() -> LoadingBox()
            tickets.isEmpty() && error == null -> EmptyState(Glyph.Ticket, "还没有工单", "遇到问题可以提交工单", "提交工单", onNew)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tickets) { t ->
                    PicuiCard(padding = 14.dp, hoverable = true, onClick = { onOpen(t) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("#${t.issueNo} · ${t.createdAt}", fontSize = 10.5.sp, color = p.sub)
                            }
                            Pill(if (t.status == 2) "已完成" else "处理中", if (t.status == 2) "muted" else "accent")
                            Spacer(Modifier.width(6.dp))
                            GlyphIcon(Glyph.ChevronRight, p.sub, 13.dp, 1.8.dp)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 账户
// ---------------------------------------------------------------------------

@Composable
fun AccountPage(
    profile: Profile?,
    subs: List<SubscribeRow>,
    tokens: List<TokenRow>,
    note: String?,
    onRedeem: () -> Unit,
    onNewToken: () -> Unit,
    onDeleteToken: (Long) -> Unit,
    onChangeAvatar: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val p = P()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PicuiCard(padding = 22.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(Brush.linearGradient(listOf(p.accent, p.accent2))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text((profile?.name ?: "?").take(1).uppercase(), color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(15.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(profile?.name ?: "加载中…", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                        Spacer(Modifier.width(8.dp))
                        Pill(profile?.group ?: "-", "accent")
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(profile?.email ?: "", fontSize = 11.5.sp, color = p.sub)
                }
                PicuiButton("更换头像", onChangeAvatar, kind = "ghost", kindGlyph = Glyph.Gallery, compact = true)
                Spacer(Modifier.width(8.dp))
                PicuiButton("设置", onOpenSettings, kind = "ghost", kindGlyph = Glyph.Settings, compact = true)
            }
            Spacer(Modifier.height(18.dp))
            val used = profile?.sizeKb ?: 0L
            val total = profile?.capacityKb ?: 0L
            val ratio = if (total > 0) (used.toFloat() / total).coerceIn(0f, 1f) else 0f
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("存储空间", fontSize = 11.5.sp, color = p.sub)
                Spacer(Modifier.weight(1f))
                Text("${humanSize(used)} / ${humanSize(total)}", fontSize = 11.5.sp, color = p.ink)
            }
            Spacer(Modifier.height(8.dp))
            ProgressBar(ratio, tone = if (ratio >= 0.85f) "warn" else "accent")
            Spacer(Modifier.height(6.dp))
            Text("已用 ${(ratio * 100).toInt()}% · 共 ${profile?.imageNum ?: 0} 张图片", fontSize = 10.5.sp, color = p.sub)
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle("我的套餐", trailing = {
            PicuiButton("兑换码", onRedeem, kind = "text", compact = true)
        })
        Spacer(Modifier.height(10.dp))
        if (subs.isEmpty()) EmptyState(Glyph.Crown, "暂无生效中的套餐")
        else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            subs.forEach { s ->
                PicuiCard(padding = 13.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.name, fontSize = 12.5.sp, color = p.ink)
                            Text(if (s.permanent) "永久有效" else "到期 ${s.expiredAt}", fontSize = 10.5.sp, color = p.sub)
                        }
                        if (s.capacity > 0) Pill(humanSize(s.capacity), "accent")
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle("API 令牌", trailing = {
            PicuiButton("新建令牌", onNewToken, kind = "text", compact = true)
        })
        Spacer(Modifier.height(10.dp))
        if (tokens.isEmpty()) EmptyState(Glyph.Wallet, "暂无令牌", "令牌用于开放接口访问")
        else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tokens.forEach { t ->
                PicuiCard(padding = 13.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.name, fontSize = 12.5.sp, color = p.ink)
                            Text("最近使用 ${t.lastUsed}", fontSize = 10.5.sp, color = p.sub)
                        }
                        PicuiButton("删除", { onDeleteToken(t.id) }, kind = "text", compact = true)
                    }
                }
            }
        }

        note?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, fontSize = 11.sp, color = p.sub)
        }
        Spacer(Modifier.height(20.dp))
    }
}

// ---------------------------------------------------------------------------
// 图片预览
// ---------------------------------------------------------------------------

@Composable
fun ImagePreviewOverlay(url: String, onClose: () -> Unit) {
    val p = P()
    val bitmap by produceState<java.awt.image.BufferedImage?>(null, url) {
        value = withContext(Dispatchers.IO) {
            try {
                javax.imageio.ImageIO.read(java.net.URI(url).toURL())
            } catch (t: Throwable) {
                null
            }
        }
    }

    ModalOverlay(onClose) {
        Column(
            Modifier.fillMaxSize().padding(40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("图片预览", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                PicuiButton("关闭", onClose, kind = "ghost", compact = true, kindGlyph = Glyph.Close)
            }
            Spacer(Modifier.height(12.dp))
            when {
                bitmap == null -> Box(
                    Modifier.size(120.dp).clip(RoundedCornerShape(14.dp)).background(p.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = p.accent)
                }
                else -> Image(
                    bitmap = bitmap!!.toComposeImageBitmap(),
                    contentDescription = "预览",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("点击「关闭」返回（图片可直接复制链接分享）", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
        }
    }
}


/** 图库骨架屏：加载时占位，避免闪现「还没有图片」 */
@Composable
internal fun SkeletonGrid() {
    val p = P()
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        0.35f, 0.8f,
        infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeleton-alpha",
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(4) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(124.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.surfaceAlt.copy(alpha = alpha)),
                    )
                }
            }
        }
    }
}
