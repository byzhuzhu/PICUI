package com.picui.desktop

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class UpdateState(
    val checking: Boolean = false,
    val latestName: String? = null,
    val latestCode: Int = 0,
    val changelog: String = "",
    val downloadUrl: String? = null,
    val upToDate: Boolean = false,
    val error: String? = null,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val downloadedFile: String? = null,
    val installLaunched: Boolean = false,
    /** 服务端要求强制更新：不允许跳过/关闭 */
    val force: Boolean = false,
    /** 多通道下载地址（按优先级） */
    val sources: List<String> = emptyList(),
)

private val SETTINGS_TABS = listOf(
    Triple("account", "账户", Glyph.User),
    Triple("preferences", "偏好设置", Glyph.Palette),
    Triple("notifications", "通知", Glyph.Bell),
    Triple("about", "关于", Glyph.Info),
)

@Composable
fun SettingsPage(
    prefs: Prefs,
    onPrefs: (Prefs) -> Unit,
    profile: Profile?,
    albums: List<AlbumRow>,
    strategies: List<StrategyRow>,
    update: UpdateState,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onAvatar: () -> Unit,
    onOpenAccount: () -> Unit,
    onLogout: () -> Unit,
    onTestNotify: () -> Unit,
) {
    val p = P()
    var tab by remember { mutableStateOf("account") }
    var confirmLogout by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        // 左侧子导航
        Column(
            Modifier.width(196.dp).fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(p.surface)
                .border(1.dp, p.line, RoundedCornerShape(16.dp))
                .padding(10.dp),
        ) {
            Text(
                "设置",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.sub,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
            SETTINGS_TABS.forEach { (key, label, icon) ->
                SettingsNavItem(label, icon, key == tab) { tab = key }
            }
            Spacer(Modifier.weight(1f))
            DividerLine(Modifier.padding(horizontal = 6.dp))
            Spacer(Modifier.height(6.dp))
            SettingsNavItem("退出登录", Glyph.Logout, false, danger = true) { confirmLogout = true }
        }

        Column(
            Modifier.weight(1f).fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(p.surface)
                .border(1.dp, p.line, RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            when (tab) {
                "preferences" -> PreferencesSection(prefs, onPrefs, albums, strategies)
                "notifications" -> NotificationsSection(prefs, onPrefs, onTestNotify)
                "about" -> AboutSection(update, onCheckUpdate, onDownloadUpdate, onInstallUpdate)
                else -> AccountSection(profile, prefs, onAvatar, onOpenAccount)
            }
        }
    }

    if (confirmLogout) {
        ModalOverlay({ confirmLogout = false }) {
            DialogCard(420.dp) {
                DialogHeader("退出登录", "本地登录状态会被清除，重新登录后可继续使用")
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    PicuiButton("取消", { confirmLogout = false }, kind = "ghost")
                    PicuiButton("退出登录", { confirmLogout = false; onLogout() }, kind = "danger", kindGlyph = Glyph.Logout)
                }
            }
        }
    }
}

@Composable
private fun SettingsNavItem(
    label: String,
    icon: Glyph,
    selected: Boolean,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val p = P()
    val fg = when {
        danger -> p.danger
        selected -> p.accent
        else -> p.inkSoft
    }
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) p.accentSoft else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(icon, fg, 16.dp, 1.7.dp)
        Spacer(Modifier.width(10.dp))
        Text(label, fontSize = 12.5.sp, color = fg, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal)
    }
}

// ---------------------------------------------------------------------------
// 账户
// ---------------------------------------------------------------------------

@Composable
private fun AccountSection(profile: Profile?, prefs: Prefs, onAvatar: () -> Unit, onOpenAccount: () -> Unit) {
    val p = P()
    SectionTitle("账户", "当前登录的 PICUI 账号")
    Spacer(Modifier.height(16.dp))

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(62.dp).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(p.accent, p.accent2))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                (profile?.name ?: "?").take(1).uppercase(),
                color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(profile?.name ?: "加载中…", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                Spacer(Modifier.width(8.dp))
                Pill(profile?.group ?: "-", "accent")
            }
            Spacer(Modifier.height(4.dp))
            Text(profile?.email ?: "-", fontSize = 12.sp, color = p.sub)
        }
        PicuiButton("更换头像", onAvatar, kind = "ghost", kindGlyph = Glyph.Gallery, compact = true)
    }

    Spacer(Modifier.height(22.dp))
    DividerLine()
    Spacer(Modifier.height(6.dp))
    InfoRow("用户 ID", profile?.id?.toString() ?: "-")
    InfoRow("用户名", profile?.name ?: "-")
    InfoRow("邮箱", profile?.email ?: "-")
    InfoRow("用户组", profile?.group ?: "-")

    Spacer(Modifier.height(14.dp))
    val used = profile?.sizeKb ?: 0L
    val total = profile?.capacityKb ?: 0L
    val ratio = if (total > 0) (used.toFloat() / total).coerceIn(0f, 1f) else 0f
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("存储空间", fontSize = 12.sp, color = p.sub)
        Spacer(Modifier.weight(1f))
        Text("${humanSize(used)} / ${humanSize(total)}", fontSize = 12.sp, color = p.ink)
    }
    Spacer(Modifier.height(8.dp))
    ProgressBar(ratio, tone = if (ratio >= 0.85f) "warn" else "accent")
    Spacer(Modifier.height(6.dp))
    Text("已用 ${(ratio * 100).toInt()}% · 共 ${profile?.imageNum ?: 0} 张图片", fontSize = 11.sp, color = p.sub)

    Spacer(Modifier.height(20.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PicuiButton("套餐与令牌", onOpenAccount, kind = "ghost", kindGlyph = Glyph.Crown)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val p = P()
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.5.sp, color = p.sub, modifier = Modifier.width(96.dp))
        Text(value, fontSize = 12.5.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------------------
// 偏好设置
// ---------------------------------------------------------------------------

@Composable
private fun PreferencesSection(prefs: Prefs, onPrefs: (Prefs) -> Unit, albums: List<AlbumRow>, strategies: List<StrategyRow>) {
    val p = P()
    SectionTitle("偏好设置", "外观、窗口行为与上传默认值，保存在本机")
    Spacer(Modifier.height(18.dp))

    PreferenceBlock("外观") {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("主题", fontSize = 13.sp, color = p.ink)
                Text("深色模式适合夜间使用", fontSize = 11.sp, color = p.sub)
            }
            Segmented(
                listOf("light" to "浅色", "dark" to "深色"),
                if (prefs.dark) "dark" else "light",
            ) { v -> onPrefs(prefs.copy(dark = v == "dark")) }
        }
    }

    Spacer(Modifier.height(16.dp))
    PreferenceBlock("窗口与启动") {
        ToggleRow(
            "关闭窗口时最小化到托盘",
            "关闭后程序仍在后台运行，可从托盘图标重新打开",
            prefs.closeToTray,
            { onPrefs(prefs.copy(closeToTray = it)) },
            Glyph.Cloud,
        )
        DividerLine()
        ToggleRow(
            "启动时自动检查更新",
            "发现新版本时在「关于」中提示",
            prefs.autoCheckUpdate,
            { onPrefs(prefs.copy(autoCheckUpdate = it)) },
            Glyph.Refresh,
        )
    }

    Spacer(Modifier.height(16.dp))
    PreferenceBlock("上传默认值") {
        ToggleRow(
            "上传完成后自动复制链接",
            "多选上传时复制第一张的直链",
            prefs.autoCopy,
            { onPrefs(prefs.copy(autoCopy = it)) },
            Glyph.Copy,
        )
        DividerLine()
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("默认可见性", fontSize = 13.sp, color = p.ink)
                Text("新建上传时默认选中", fontSize = 11.sp, color = p.sub)
            }
            Segmented(
                listOf("0" to "私有", "1" to "公开"),
                prefs.defaultPermission.toString(),
            ) { v -> onPrefs(prefs.copy(defaultPermission = v.toIntOrNull() ?: 0)) }
        }
        DividerLine()
        Spacer(Modifier.height(4.dp))
        SelectRow(
            label = "默认相册",
            value = albums.firstOrNull { it.id == prefs.defaultAlbumId }?.name ?: "不放入相册",
            options = listOf<Any?>(null) + albums.map { it.id },
            optionLabel = { v ->
                if (v == null) "不放入相册" else albums.firstOrNull { it.id == v }?.name ?: "未知相册"
            },
        ) { v -> onPrefs(prefs.copy(defaultAlbumId = v as? Long)) }
        SelectRow(
            label = "默认线路",
            value = strategies.firstOrNull { it.id == prefs.defaultStrategyId }?.name ?: "默认线路",
            options = listOf<Any?>(null) + strategies.map { it.id },
            optionLabel = { v ->
                if (v == null) "默认线路" else strategies.firstOrNull { it.id == v }?.name ?: "未知线路"
            },
        ) { v -> onPrefs(prefs.copy(defaultStrategyId = v as? Int)) }
    }
}

@Composable
private fun PreferenceBlock(title: String, content: @Composable () -> Unit) {
    val p = P()
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(p.surfaceAlt.copy(alpha = if (p.dark) 0.55f else 1f))
            .padding(16.dp),
    ) {
        Text(title, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.sub)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun <T> SelectRow(
    label: String,
    value: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
) {
    val p = P()
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, color = p.ink, modifier = Modifier.weight(1f))
        Box {
            Row(
                Modifier.clip(RoundedCornerShape(9.dp))
                    .background(p.surface)
                    .border(1.dp, p.line, RoundedCornerShape(9.dp))
                    .clickable { open = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(value, fontSize = 12.sp, color = p.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(4.dp))
                Box(Modifier.rotate(90f)) { GlyphIcon(Glyph.ChevronRight, p.sub, 12.dp, 1.8.dp) }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { v ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(v), fontSize = 12.5.sp) },
                        onClick = { onSelect(v); open = false },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 通知
// ---------------------------------------------------------------------------

@Composable
private fun NotificationsSection(prefs: Prefs, onPrefs: (Prefs) -> Unit, onTestNotify: () -> Unit) {
    val p = P()
    SectionTitle("通知", "使用系统托盘气泡提醒，不会打开任何网页")
    Spacer(Modifier.height(18.dp))
    PreferenceBlock("桌面通知") {
        ToggleRow(
            "上传完成提醒",
            "批量上传结束后汇总提示",
            prefs.notifyUpload,
            { onPrefs(prefs.copy(notifyUpload = it)) },
            Glyph.Upload,
        )
        DividerLine()
        ToggleRow(
            "支付成功提醒",
            "扫码支付到账后弹出托盘通知",
            prefs.notifyPayment,
            { onPrefs(prefs.copy(notifyPayment = it)) },
            Glyph.Wallet,
        )
    }
    Spacer(Modifier.height(12.dp))
    Text("提示：通知依赖系统通知中心，若被 Windows 专注助手拦截，可在系统设置中允许 PICUI 通知。", fontSize = 11.sp, color = p.sub)
    Spacer(Modifier.height(16.dp))
    PicuiButton("发送测试通知", onTestNotify, kind = "ghost", kindGlyph = Glyph.Bell)
}

// ---------------------------------------------------------------------------
// 关于
// ---------------------------------------------------------------------------

@Composable
private fun AboutSection(
    update: UpdateState,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    val p = P()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(58.dp).clip(RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = remember { brandImage(128).toComposeImageBitmap() },
                contentDescription = "PICUI",
                modifier = Modifier.size(58.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text("PICUI 桌面端", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
            Spacer(Modifier.height(3.dp))
            Text("v$DESKTOP_VERSION_NAME · Windows 原生客户端", fontSize = 11.5.sp, color = p.sub)
        }
    }

    Spacer(Modifier.height(22.dp))
    PreferenceBlock("版本更新") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        update.checking -> "正在检查更新…"
                        update.error != null -> "检查失败：${update.error}"
                        update.upToDate -> "已是最新版本"
                        update.latestName != null -> "发现新版本 ${update.latestName}"
                        else -> "检查是否有新版本"
                    },
                    fontSize = 13.sp,
                    color = if (update.error != null) p.danger else p.ink,
                )
                if (update.changelog.isNotBlank() && update.latestName != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(update.changelog, fontSize = 11.sp, color = p.sub, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            PicuiButton(
                if (update.checking) "检查中" else "检查更新",
                onCheckUpdate,
                kind = "ghost",
                kindGlyph = Glyph.Refresh,
                loading = update.checking,
                compact = true,
            )
        }
        if (update.downloadUrl != null && update.latestName != null) {
            Spacer(Modifier.height(12.dp))
            if (update.downloadedFile != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("安装包已下载", fontSize = 12.sp, color = p.success, modifier = Modifier.weight(1f))
                    PicuiButton(
                        if (update.installLaunched) "已启动安装程序" else "安装并退出",
                        onInstallUpdate,
                        kind = "soft",
                        kindGlyph = Glyph.Download,
                        compact = true,
                    )
                }
            } else if (update.downloading) {
                Spacer(Modifier.height(8.dp))
                ProgressBar(update.progress)
                Spacer(Modifier.height(6.dp))
                Text("正在下载 ${(update.progress * 100).toInt()}%（不打开浏览器）", fontSize = 11.sp, color = p.sub)
            } else {
                PicuiButton("下载安装包", onDownloadUpdate, kind = "soft", kindGlyph = Glyph.Download, compact = true)
            }
        }
    }

    Spacer(Modifier.height(16.dp))
    PreferenceBlock("运行环境") {
        InfoRow("操作系统", System.getProperty("os.name") + " " + System.getProperty("os.arch"))
        InfoRow("Java 运行时", System.getProperty("java.version") ?: "-")
        InfoRow("数据目录", Prefs.dataDir().absolutePath)
        InfoRow("版本号", "$DESKTOP_VERSION_NAME ($DESKTOP_VERSION_CODE)")
    }

    Spacer(Modifier.height(18.dp))
    Text(
        "PICUI 图床桌面客户端。所有操作均在本地界面完成，仅与 picui.cn 接口通信；支付通过手机扫码完成。",
        fontSize = 11.sp,
        color = p.sub,
    )
    Spacer(Modifier.height(4.dp))
    Text("© 2026 PICUI", fontSize = 11.sp, color = p.sub)
}
