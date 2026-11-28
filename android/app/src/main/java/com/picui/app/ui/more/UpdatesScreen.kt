package com.picui.app.ui.more

import android.app.Application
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.picui.app.PicuiApplication
import com.picui.app.data.VersionInfo
import com.picui.app.data.VersionRelease
import com.picui.app.ui.AnimatedProgress
import com.picui.app.ui.AppCard
import com.picui.app.ui.AppUpdate
import com.picui.app.ui.EmptyBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.PrimaryButton
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.SectionHeader
import com.picui.app.ui.SkeletonList
import com.picui.app.ui.Tag
import com.picui.app.ui.theme.AppColors
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import kotlinx.coroutines.launch
import java.io.File

enum class CheckState { Idle, Checking, UpToDate, HasUpdate, Failed }

class UpdatesViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var latest by mutableStateOf<VersionInfo?>(null)
        private set
    var history by mutableStateOf<List<VersionRelease>>(emptyList())
        private set
    var checkState by mutableStateOf(CheckState.Idle)
        private set
    var checkError by mutableStateOf<String?>(null)
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            loading = true
            error = null
            try {
                latest = repo.version()
                history = repo.versionHistory().versions
                    .sortedByDescending { it.versionCode }
            } catch (e: Exception) {
                error = e.message ?: "获取版本信息失败"
            } finally {
                loading = false
            }
        }
    }

    fun check() {
        viewModelScope.launch {
            checkState = CheckState.Checking
            checkError = null
            try {
                val v = repo.version()
                latest = v
                checkState = if (AppUpdate.isNewer(v)) CheckState.HasUpdate else CheckState.UpToDate
            } catch (e: Exception) {
                checkState = CheckState.Failed
                checkError = e.message ?: "检查失败，请稍后重试"
            }
        }
    }
}

/**
 * 版本号 / 进度百分比统一用等宽数字（tnum），避免数字跳动时左右抖动。
 * 只在 AppType 的基础上补一个字形特性，字号与行高仍由 AppType 决定。
 */
private val TabularTitle = AppType.Title.copy(fontFeatureSettings = "tnum")
private val TabularSubtitle = AppType.Subtitle.copy(fontFeatureSettings = "tnum")
private val TabularHeadline = AppType.Headline.copy(fontFeatureSettings = "tnum")
private val TabularCaption = AppType.Caption.copy(fontFeatureSettings = "tnum")
private val TabularMicro = AppType.Micro.copy(fontFeatureSettings = "tnum")

/** 空态 / 错误态面板高度：这两个公共组件是 fillMaxSize，必须给一个有界高度 */
private val PanelHeight = 320.dp

@Composable
fun UpdatesScreen() {
    val context = LocalContext.current
    val vm: UpdatesViewModel = viewModel()
    val scope = rememberCoroutineScope()

    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var readyFile by remember { mutableStateOf<File?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }

    RefreshableBox(
        refreshing = vm.loading && vm.history.isNotEmpty(),
        onRefresh = { vm.load() },
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Dimens.PagePadding),
        ) {
            // 当前版本卡
            AppCard {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(Dimens.ButtonHeightSm)
                                .clip(AppShapes.CardSmall)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(Dimens.IconLg),
                            )
                        }
                        Spacer(Modifier.width(Dimens.Space3))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "当前版本",
                                style = AppType.Caption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "v${AppUpdate.localName()}",
                                style = TabularHeadline,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "versionCode ${AppUpdate.localCode()}",
                                style = TabularMicro,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(Dimens.Space4))

                    PrimaryButton(
                        text = if (vm.checkState == CheckState.Checking) "正在检查…" else "检查更新",
                        onClick = { vm.check() },
                        loading = vm.checkState == CheckState.Checking,
                    )

                    when (vm.checkState) {
                        CheckState.UpToDate -> ResultBanner(
                            text = "已是最新版本 v${vm.latest?.versionName ?: AppUpdate.localName()}",
                            tone = BannerTone.Success,
                        )
                        CheckState.HasUpdate -> ResultBanner(
                            text = "发现新版本 v${vm.latest?.versionName ?: ""}，可在下方查看更新内容并安装",
                            tone = BannerTone.Brand,
                        )
                        CheckState.Failed -> ResultBanner(
                            text = vm.checkError ?: "检查失败",
                            tone = BannerTone.Error,
                        )
                        else -> Unit
                    }
                }
            }

            // 新版本卡片
            val latest = vm.latest
            if (latest != null && AppUpdate.isNewer(latest)) {
                Spacer(Modifier.height(Dimens.Space3))
                AppCard {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "新版本 v${latest.versionName}",
                                style = TabularTitle,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Tag("可更新", MaterialTheme.colorScheme.primary)
                        }
                        if (latest.publishedAt.isNotBlank()) {
                            Spacer(Modifier.height(Dimens.Space1))
                            Text(
                                "发布于 ${latest.publishedAt.take(16)}",
                                style = TabularCaption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (latest.changelog.isNotBlank()) {
                            Spacer(Modifier.height(Dimens.Space2))
                            ChangelogLines(latest.changelog)
                        }
                        Spacer(Modifier.height(Dimens.Space3))
                        if (downloading) {
                            AnimatedProgress(progress)
                            Spacer(Modifier.height(Dimens.Space2))
                            Text(
                                "下载中 ${(progress * 100).toInt()}%",
                                style = TabularCaption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            PrimaryButton(
                                text = if (readyFile != null) "重新打开安装" else "下载并安装",
                                onClick = {
                                    val cached = readyFile
                                    if (cached != null && cached.exists()) {
                                        runCatching { AppUpdate.install(context, cached) }
                                            .onFailure { updateError = "无法打开安装界面：${it.message}" }
                                    } else {
                                        scope.launch {
                                            downloading = true
                                            updateError = null
                                            progress = 0f
                                            try {
                                                val file = AppUpdate.download(
                                                    context,
                                                    latest,
                                                ) { p -> progress = p }
                                                readyFile = file
                                                AppUpdate.install(context, file)
                                            } catch (e: Exception) {
                                                updateError = e.message ?: "下载失败，请重试"
                                            } finally {
                                                downloading = false
                                            }
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(Dimens.IconSm),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                    )
                                },
                            )
                        }
                        updateError?.let {
                            Spacer(Modifier.height(Dimens.Space2))
                            Text(it, style = AppType.Caption, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { updateError = null }) {
                                Text("关闭", style = AppType.Caption)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(Dimens.Space4))

            SectionHeader("版本历史")

            when {
                vm.loading && vm.history.isEmpty() -> SkeletonList(rows = 4)
                vm.error != null && vm.history.isEmpty() -> Box(
                    Modifier.fillMaxWidth().height(PanelHeight),
                ) { ErrorBox(vm.error!!, onRetry = { vm.load() }) }
                vm.history.isEmpty() -> Box(
                    Modifier.fillMaxWidth().height(PanelHeight),
                ) {
                    EmptyBox(
                        text = "暂无版本记录",
                        modifier = Modifier.fillMaxSize(),
                        icon = Icons.Default.History,
                        actionLabel = "重新加载",
                        onAction = { vm.load() },
                    )
                }
                else -> vm.history.forEachIndexed { index, release ->
                    VersionHistoryItem(
                        release = release,
                        isCurrent = release.versionName == AppUpdate.localName(),
                        isLatest = index == 0,
                        isLast = index == vm.history.lastIndex,
                    )
                }
            }

            Spacer(Modifier.height(Dimens.Space6))
        }
    }
}

/** 结果横幅的三种语气：成功 / 品牌（提示）/ 错误 */
private enum class BannerTone { Success, Brand, Error }

@Composable
private fun ResultBanner(text: String, tone: BannerTone) {
    val scheme = MaterialTheme.colorScheme
    // 成功色按当前主题明暗取，保证暗色底上也读得清
    val success = if (scheme.surface.luminance() < 0.5f) AppColors.SuccessDark else AppColors.Success

    val icon = when (tone) {
        BannerTone.Success -> Icons.Default.CheckCircle
        BannerTone.Brand -> Icons.Default.SystemUpdate
        BannerTone.Error -> Icons.Default.ErrorOutline
    }
    // 底色用低透明度品牌色 / 语义色；文字一律走 colorScheme，避免固定色在暗色底上糊掉
    val container = when (tone) {
        BannerTone.Success -> success.copy(alpha = 0.12f)
        BannerTone.Brand -> scheme.primary.copy(alpha = 0.10f)
        BannerTone.Error -> scheme.errorContainer
    }
    val iconTint = when (tone) {
        BannerTone.Success -> success
        BannerTone.Brand -> scheme.primary
        BannerTone.Error -> scheme.error
    }
    val textColor = when (tone) {
        BannerTone.Error -> scheme.onErrorContainer
        else -> scheme.onSurfaceVariant
    }

    Spacer(Modifier.height(Dimens.Space2))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.CardSmall)
            .background(container)
            .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(Dimens.IconXs),
        )
        Spacer(Modifier.width(Dimens.Space2))
        Text(
            text,
            style = AppType.Caption,
            color = textColor,
        )
    }
}

@Composable
private fun ChangelogLines(raw: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.Space1)) {
        raw.split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { line ->
                Row {
                    Text(
                        "·",
                        style = AppType.Caption,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(Dimens.Space3),
                    )
                    Text(
                        line.removePrefix("·").trim(),
                        style = AppType.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
    }
}

@Composable
private fun VersionHistoryItem(
    release: VersionRelease,
    isCurrent: Boolean,
    isLatest: Boolean,
    isLast: Boolean,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        // 时间线：圆点 + 竖线
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(Dimens.Space6),
        ) {
            Box(
                modifier = Modifier
                    .size(if (isLatest) Dimens.Space3 else Dimens.Space2)
                    .clip(CircleShape)
                    .background(
                        if (isCurrent || isLatest) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                    ),
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(Dimens.Border)
                        .height(Dimens.Space9)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                )
            }
        }
        Spacer(Modifier.width(Dimens.Space2))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "v${release.versionName}",
                    style = TabularSubtitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (isCurrent) {
                    Spacer(Modifier.width(Dimens.Space2))
                    Tag("当前版本", MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    release.publishedAt.take(10),
                    style = TabularMicro,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (release.changelog.isNotBlank()) {
                Spacer(Modifier.height(Dimens.Space2))
                ChangelogLines(release.changelog)
            }
            Spacer(Modifier.height(Dimens.Space3))
            if (!isLast) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(Modifier.height(Dimens.Space3))
            }
        }
    }
}
