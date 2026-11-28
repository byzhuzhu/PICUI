package com.picui.app.ui.gallery

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import com.picui.app.PicuiApplication
import com.picui.app.data.ClientCache
import com.picui.app.data.ImageItem
import com.picui.app.data.OfflineStore
import com.picui.app.ui.AnimatedProgress
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.ImageViewerDialog
import com.picui.app.ui.LoadMoreFooter
import com.picui.app.ui.PageHeader
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.SkeletonGrid
import com.picui.app.ui.StateContent
import com.picui.app.ui.copyToClipboard
import com.picui.app.ui.formatSizeKb
import com.picui.app.ui.formatTime
import com.picui.app.ui.theme.AppMotion
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** 图库首屏快照：只缓存第一页，冷启动/切页先铺出来再静默刷新 */
private data class GallerySnapshot(
    val images: List<ImageItem> = emptyList(),
    val page: Int = 1,
    val lastPage: Int = 1,
    val total: Int = 0,
)

private const val CACHE_KEY_GALLERY = "gallery_first_page"

class GalleryViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository
    private val prefs = app.getSharedPreferences("gallery_prefs", android.content.Context.MODE_PRIVATE)

    var loading by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var images by mutableStateOf<List<ImageItem>>(emptyList())
        private set
    var page by mutableIntStateOf(1)
        private set
    var lastPage by mutableIntStateOf(1)
        private set
    var total by mutableIntStateOf(0)
        private set
    var query by mutableStateOf("")
        private set

    // ===== 批量管理 =====
    var manageMode by mutableStateOf(false)
        private set
    var selectedKeys by mutableStateOf<Set<String>>(emptySet())
    /** 选择顺序（复制/导出按此顺序，而不是列表顺序） */
    var selectionOrder by mutableStateOf<List<String>>(emptyList())
        private set
    var batchActing by mutableStateOf(false)
        private set

    // ===== 自定义布局：每行显示几张（决定单张缩略图大小），本地持久化 =====
    var columns by mutableIntStateOf(prefs.getInt("columns", 2).coerceIn(2, 6))
        private set

    // ===== 离线缓存：图片本体下载到公共「下载/picui」目录 =====
    private var cacheJob: Job? = null

    var caching by mutableStateOf(false)
        private set
    var cacheListStage by mutableStateOf(false)
        private set
    var cacheProgress by mutableFloatStateOf(0f)
        private set
    var cacheDone by mutableIntStateOf(0)
        private set
    var cacheSkipped by mutableIntStateOf(0)
        private set
    var cacheFailed by mutableIntStateOf(0)
        private set
    var cacheTotal by mutableIntStateOf(0)
        private set
    var cacheMessage by mutableStateOf<String?>(null)
        private set

    // ===== 失败埋点：原因聚合 + 明细样本，用于定位「全部失败」的真实原因 =====
    private val errorCounts = linkedMapOf<String, Int>()
    private val errorSamples = mutableListOf<String>()
    var cacheErrorTop by mutableStateOf<String?>(null)
        private set
    var cacheErrorSummary by mutableStateOf<List<Pair<String, Int>>>(emptyList())
        private set
    var cacheErrorSamples by mutableStateOf<List<String>>(emptyList())
        private set

    /** 已保存到「下载/picui」的图片：图片 key -> 本地 Uri，网格优先读本地 */
    var localImages by mutableStateOf<Map<String, Uri>>(emptyMap())
        private set

    init {
        refreshLocal()
        loadCachedFirstPage()
        refresh()
    }

    /** 先把上次的第一页铺出来，再让 refresh 静默更新 */
    private fun loadCachedFirstPage() {
        if (query.isNotEmpty()) return
        viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) {
                ClientCache.get<GallerySnapshot>(
                    getApplication(),
                    CACHE_KEY_GALLERY,
                    GallerySnapshot::class.java,
                )
            } ?: return@launch
            // 网络若已先返回就不覆盖
            if (images.isEmpty() && snap.images.isNotEmpty()) {
                images = snap.images
                page = snap.page.coerceAtLeast(1)
                lastPage = snap.lastPage.coerceAtLeast(page)
                total = snap.total.coerceAtLeast(snap.images.size)
            }
        }
    }

    fun updateColumns(n: Int) {
        columns = n.coerceIn(2, 6)
        prefs.edit().putInt("columns", columns).apply()
    }

    fun clearCacheMessage() {
        cacheMessage = null
    }

    /** 点击「缓存全部」前给用户看的：总数 / 预计占用 / 本次还要下多少 */
    fun estimateCacheSizeText(): String {
        val sample = images.take(50)
        if (sample.isEmpty() || total <= 0) return "未知"
        val avg = sample.map { it.sizeKb }.average().takeIf { !it.isNaN() } ?: 0.0
        return formatSizeKb(avg * total)
    }

    fun remainingToCache(): Int = (total - localImages.size).coerceAtLeast(0)

    fun hasLocal(key: String?): Boolean = key != null && localImages.containsKey(key)

    fun localUri(key: String?): Uri? = key?.let { localImages[it] }

    fun refreshLocal() {
        localImages = OfflineStore.queryAll(getApplication())
    }

    fun refresh() = load(1, replace = true)

    fun search(q: String) {
        query = q
        load(1, replace = true)
    }

    fun loadMore() {
        if (loading || loadingMore || caching || page >= lastPage) return
        load(page + 1, replace = false)
    }

    fun cancelCache() {
        cacheJob?.cancel()
    }

    fun clearCacheErrors() {
        synchronized(errorCounts) {
            errorCounts.clear()
            errorSamples.clear()
        }
        cacheErrorTop = null
        cacheErrorSummary = emptyList()
        cacheErrorSamples = emptyList()
    }

    private fun describeCacheError(e: Exception): String = when (e) {
        is UnknownHostException -> "无法解析域名（DNS）"
        is SocketTimeoutException -> "连接或读取超时"
        is ConnectException -> "无法建立连接"
        is SSLException -> "SSL/证书错误"
        is IllegalArgumentException -> "URL 不合法"
        is java.io.IOException -> e.message?.take(80) ?: "IO 异常"
        else -> "${e.javaClass.simpleName}: ${e.message?.take(60)}"
    }

    private fun recordCacheFailure(name: String, url: String, e: Exception) {
        val reason = describeCacheError(e)
        synchronized(errorCounts) {
            errorCounts[reason] = (errorCounts[reason] ?: 0) + 1
            if (errorSamples.size < 40) {
                errorSamples.add("$name\n    ← $reason\n    URL: ${url.take(120)}")
            }
        }
        cacheErrorTop = synchronized(errorCounts) {
            errorCounts.entries.maxByOrNull { it.value }?.let { "${it.key} ×${it.value}" }
        }
        cacheErrorSummary = synchronized(errorCounts) {
            errorCounts.entries.sortedByDescending { it.value }.map { it.key to it.value }
        }
        cacheErrorSamples = synchronized(errorCounts) { errorSamples.toList() }
    }

    /**
     * 离线缓存全部图片：
     * 1) 先把当前搜索条件下的所有分页拉完，得到完整列表；
     * 2) 再逐张走 Coil 磁盘缓存预取（并发 4）。
     * 命中磁盘缓存时 Coil 直接返回、不发网络请求 —— 即「只校验是否已有这张图」。
     */
    fun cacheAll() {
        if (caching) return
        cacheJob = viewModelScope.launch {
            caching = true
            cacheMessage = null
            cacheFailed = 0
            cacheDone = 0
            clearCacheErrors()
            try {
                // 阶段 1：拉全列表
                cacheListStage = true
                var guard = 0
                while (page < lastPage && guard < 200) {
                    guard++
                    val data = repo.images(page + 1, query)
                    images = images + data.data
                    page = data.currentPage
                    lastPage = data.lastPage
                    total = data.total
                    cacheProgress = if (lastPage <= 1) 1f
                    else page.toFloat() / lastPage.toFloat()
                }

                // 阶段 2：逐张下载到公共「下载/picui」目录，已存在的直接跳过（增量校验）
                cacheListStage = false
                val context = getApplication<Application>()
                cacheSkipped = 0
                cacheDone = 0
                cacheProgress = 0f

                val existing = OfflineStore.queryAll(context)
                val targets = images.mapNotNull { item ->
                    val url = item.displayUrl
                    if (url.isBlank()) return@mapNotNull null
                    val name = OfflineStore.fileName(item.key, url)
                    if (existing.containsKey(name.substringBeforeLast('.'))) {
                        cacheSkipped++
                        return@mapNotNull null
                    }
                    // 埋点：URL 不合法单独归类，快速失败并给出原因
                    if (url.toHttpUrlOrNull() == null) {
                        cacheFailed++
                        recordCacheFailure(name, url, IllegalArgumentException("URL 无法解析"))
                        return@mapNotNull null
                    }
                    Triple(item.key, url, name)
                }
                cacheTotal = targets.size
                cacheProgress = 0f

                val sem = Semaphore(4)
                coroutineScope {
                    targets.forEach { (key, url, name) ->
                        launch {
                            sem.withPermit {
                                try {
                                    val uri = OfflineStore.download(context, url, name)
                                    cacheDone++
                                    if (key != null) {
                                        localImages = localImages + (key to uri)
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    cacheFailed++
                                    recordCacheFailure(name, url, e)
                                }
                                cacheProgress =
                                    (cacheDone + cacheFailed).toFloat() /
                                    cacheTotal.coerceAtLeast(1)
                            }
                        }
                    }
                }
                refreshLocal()
                cacheMessage = buildString {
                    append("缓存完成：新下载 ${cacheDone} 张")
                    if (cacheSkipped > 0) append("，已存在跳过 ${cacheSkipped} 张")
                    if (cacheFailed > 0) {
                        val top = cacheErrorTop ?: "未知原因"
                        append("，失败 ${cacheFailed} 张（主要：$top，可点失败明细查看）")
                    } else {
                        append("，已保存到 Download/picui/")
                    }
                }
            } catch (e: CancellationException) {
                refreshLocal()
                cacheMessage = "已停止缓存，本次完成 ${cacheDone} 张，剩余可再次点击继续"
            } catch (e: Exception) {
                cacheMessage = "缓存失败：${e.message ?: "网络异常"}"
            } finally {
                caching = false
                cacheListStage = false
                cacheJob = null
            }
        }
    }

    fun toggleManage(enabled: Boolean? = null) {
        manageMode = enabled ?: !manageMode
        if (!manageMode) {
            selectedKeys = emptySet()
            selectionOrder = emptyList()
        }
    }

    fun toggleSelect(key: String) {
        if (selectedKeys.contains(key)) {
            selectedKeys = selectedKeys - key
            selectionOrder = selectionOrder - key
        } else {
            selectedKeys = selectedKeys + key
            selectionOrder = selectionOrder + key
        }
    }

    fun toggleSelectAll() {
        val all = images.mapNotNull { it.key }
        if (selectedKeys.size == all.size && all.isNotEmpty()) {
            selectedKeys = emptySet()
            selectionOrder = emptyList()
        } else {
            selectedKeys = all.toSet()
            selectionOrder = all
        }
    }

    /** 批量保存选中的图片到「下载/picui」 */
    fun downloadSelected(onDone: (String) -> Unit) {
        if (batchActing) return
        val targets = selectionOrder.mapNotNull { k -> images.firstOrNull { it.key == k } }
            .filter { localUri(it.key) == null }
        if (targets.isEmpty()) { onDone("选中的图片都已保存"); return }
        viewModelScope.launch {
            batchActing = true
            val ctx = getApplication<Application>()
            var ok = 0
            targets.forEach { img ->
                runCatching {
                    OfflineStore.download(ctx, img.displayUrl, OfflineStore.fileName(img.key, img.displayUrl))
                }.onSuccess { ok++ }
            }
            batchActing = false
            refreshLocal()
            onDone("已保存 $ok / ${targets.size} 张到 下载/picui")
        }
    }

    fun delete(key: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            try {
                repo.deleteImage(key)
                images = images.filter { it.key != key }
                total = (total - 1).coerceAtLeast(0)
                onDone("图片已删除")
            } catch (e: Exception) {
                onDone(e.message ?: "删除失败")
            }
        }
    }

    fun batchDelete(onDone: (String) -> Unit) {
        if (selectedKeys.isEmpty()) {
            onDone("请先选择图片")
            return
        }
        val keys = selectedKeys.toList()
        viewModelScope.launch {
            batchActing = true
            try {
                repo.deleteImages(keys)
                images = images.filterNot { it.key in keys }
                total = (total - keys.size).coerceAtLeast(0)
                selectedKeys = emptySet()
                manageMode = false
                onDone("已删除 ${keys.size} 张图片")
            } catch (e: Exception) {
                onDone(e.message ?: "批量删除失败")
            } finally {
                batchActing = false
            }
        }
    }

    private fun load(p: Int, replace: Boolean) {
        // 离线缓存期间不允许并发刷新，避免两个协程互相覆盖 images / page
        if (caching) return
        viewModelScope.launch {
            if (replace) loading = true else loadingMore = true
            error = null
            try {
                val data = repo.images(p, query)
                images = if (replace) data.data else images + data.data
                page = data.currentPage
                lastPage = data.lastPage
                total = data.total
                // 只缓存「无搜索条件的第一页」，作为下次冷启动的首屏
                if (replace && p == 1 && query.isEmpty() && data.data.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        ClientCache.put(
                            getApplication(),
                            CACHE_KEY_GALLERY,
                            GallerySnapshot(data.data, page, lastPage, total),
                        )
                    }
                }
            } catch (e: Exception) {
                // 加载更多失败不清空已有数据，只在底部保留「加载更多」按钮
                if (replace) error = e.message ?: "加载失败"
            } finally {
                loading = false
                loadingMore = false
            }
        }
    }
}

@Composable
fun GalleryScreen() {
    val context = LocalContext.current
    val vm: GalleryViewModel = viewModel()

    var searchText by remember { mutableStateOf("") }
    var viewerItem by remember { mutableStateOf<ImageItem?>(null) }
    var deleteTarget by remember { mutableStateOf<ImageItem?>(null) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var showColumnsDialog by remember { mutableStateOf(false) }
    var showCacheConfirm by remember { mutableStateOf(false) }
    var showCacheErrors by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    var menuOpen by remember { mutableStateOf(false) }

    // 离线缓存结果提示，6 秒后自动收起
    vm.cacheMessage?.let {
        LaunchedEffect(it) {
            delay(6000)
            vm.clearCacheMessage()
        }
    }

    // 回到图库时刷新「已缓存多少张」的统计
    // 回到图库时重查「下载/picui」目录，同步已保存图片
    LaunchedEffect(Unit) { vm.refreshLocal() }

    // Android 8/9 下载到公共目录需要运行时存储权限；Android 10+ 走 MediaStore 无需权限
    val storagePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            vm.cacheAll()
        } else {
            Toast.makeText(context, "需要存储权限才能保存到下载目录", Toast.LENGTH_LONG).show()
        }
    }

    // 搜索防抖：输入 350ms 后自动检索，不再必须按回车
    LaunchedEffect(searchText) {
        val q = searchText.trim()
        if (q == vm.query) return@LaunchedEffect
        delay(350)
        if (q == vm.query) return@LaunchedEffect
        vm.search(q)
    }

    // 滚到底部前 3 张时自动续页，不再需要手点「加载更多」
    LaunchedEffect(gridState) {
        snapshotFlow {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last to vm.images.size
        }.collect { (last, size) ->
            if (size > 0 && last >= size - 3) vm.loadMore()
        }
    }

    // 批量管理模式下，返回键先退出管理模式
    BackHandler(enabled = vm.manageMode) { vm.toggleManage(false) }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = Dimens.PagePadding),
        ) {
            Spacer(Modifier.height(Dimens.Space2))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "图库",
                        style = AppType.Display,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        (if (vm.query.isBlank()) "共 ${vm.total} 张"
                        else "「${vm.query}」· ${vm.total} 张") + " · 每行 ${vm.columns} 张",
                        style = AppType.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (vm.images.isNotEmpty()) {
                    TextButton(onClick = { vm.toggleManage() }) {
                        Text(
                            if (vm.manageMode) "完成" else "管理",
                            style = AppType.BodyStrong,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Default.MoreHoriz,
                            contentDescription = "更多操作",
                            modifier = Modifier.size(Dimens.IconMd),
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("每行图片数量", style = AppType.Body) },
                            onClick = { menuOpen = false; showColumnsDialog = true },
                        )
                        DropdownMenuItem(
                            text = { Text("刷新图库", style = AppType.Body) },
                            onClick = { menuOpen = false; vm.refresh() },
                        )
                    }
                }
            }

            Spacer(Modifier.height(Dimens.Space2))

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = { Text("搜索图片名…", style = AppType.Body) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "搜索",
                        modifier = Modifier.size(Dimens.IconMd),
                    )
                },
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        IconButton(onClick = { searchText = "" }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "清空搜索",
                                modifier = Modifier.size(Dimens.IconSm),
                            )
                        }
                    }
                },
                singleLine = true,
                enabled = !vm.manageMode,
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.Field,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.search(searchText.trim()) }),
            )

            Spacer(Modifier.height(Dimens.Space2))

            // 分页状态 + 离线缓存全部图片（含进度与结果提示）
            if (vm.page < vm.lastPage || vm.caching || vm.cacheMessage != null || vm.localImages.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        when {
                            vm.caching && vm.cacheListStage ->
                                "正在获取图片列表（第 ${vm.page} / ${vm.lastPage} 页）…"
                            vm.caching ->
                                "正在缓存图片 ${vm.cacheDone + vm.cacheFailed} / ${vm.cacheTotal} 张" +
                                    if (vm.cacheFailed > 0) "（失败 ${vm.cacheFailed}）" else ""
                            else ->
                                "已保存 ${vm.localImages.size} 张到下载目录 · 已加载 ${vm.images.size} 张" +
                                    if (vm.page < vm.lastPage) {
                                        " · 还有 ${(vm.lastPage - vm.page).coerceAtLeast(0)} 页"
                                    } else {
                                        ""
                                    }
                        },
                        style = AppType.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (vm.caching) {
                        TextButton(onClick = { vm.cancelCache() }) {
                            Text(
                                "停止",
                                style = AppType.BodyStrong,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        if (vm.cacheFailed > 0) {
                            TextButton(onClick = { showCacheErrors = true }) {
                                Text(
                                    "失败明细",
                                    style = AppType.BodyStrong,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        TextButton(
                            onClick = { showCacheConfirm = true },
                            enabled = vm.total > 0 && !vm.loading,
                        ) {
                            Text(
                                if (vm.page < vm.lastPage) "获取并缓存全部" else "一键缓存全部",
                                style = AppType.BodyStrong,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                if (vm.caching) {
                    AnimatedProgress(progress = vm.cacheProgress)
                    Spacer(Modifier.height(Dimens.Space1))
                    Text(
                        "已完成 ${(vm.cacheProgress * 100).toInt()}%",
                        style = AppType.Micro,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                vm.cacheMessage?.let { msg ->
                    val ok = msg.startsWith("缓存完成") && !msg.contains("失败")
                    Spacer(Modifier.height(Dimens.Space1))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.Chip)
                            .background(
                                if (ok) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                else MaterialTheme.colorScheme.errorContainer,
                            )
                            .padding(horizontal = Dimens.Space3, vertical = Dimens.Space1),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            msg,
                            style = AppType.Caption,
                            color = if (ok) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { vm.clearCacheMessage() }) {
                            Text("关闭", style = AppType.Caption)
                        }
                    }
                }
            }

            Spacer(Modifier.height(Dimens.Space2))

            RefreshableBox(
                refreshing = vm.loading && vm.images.isNotEmpty(),
                onRefresh = { vm.refresh() },
                modifier = Modifier.weight(1f),
            ) {
                StateContent(
                    loading = vm.loading,
                    error = vm.error,
                    items = vm.images,
                    emptyText = if (vm.query.isBlank()) "还没有上传图片" else "没有找到匹配的图片",
                    emptyDescription = if (vm.query.isBlank()) {
                        "在「上传」页选择图片，上传成功后就能在这里管理外链"
                    } else {
                        "换个关键词试试，或点右上角刷新"
                    },
                    onRetry = { vm.refresh() },
                    skeleton = { SkeletonGrid(columns = vm.columns) },
                ) { list ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(vm.manageMode) {
                                if (!vm.manageMode) return@pointerInput
                                fun selectAt(x: Float, y: Float) {
                                    gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                        x >= info.offset.x && x <= info.offset.x + info.size.width &&
                                            y >= info.offset.y && y <= info.offset.y + info.size.height
                                    }?.index?.let { idx ->
                                        vm.images.getOrNull(idx)?.key?.let { k ->
                                            if (!vm.selectedKeys.contains(k)) vm.toggleSelect(k)
                                        }
                                    }
                                }
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { pos -> selectAt(pos.x, pos.y) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        selectAt(change.position.x, change.position.y)
                                    },
                                )
                            },
                    ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(vm.columns),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = if (vm.manageMode) 88.dp else Dimens.Space5),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.GridGap),
                        verticalArrangement = Arrangement.spacedBy(Dimens.GridGap),
                    ) {
                        items(
                            list,
                            key = { it.key ?: it.pathname ?: it.hashCode().toString() },
                        ) { item ->
                            GalleryCell(
                                item = item,
                                localUri = vm.localUri(item.key),
                                manageMode = vm.manageMode,
                                selected = item.key != null && vm.selectedKeys.contains(item.key),
                                onClick = {
                                    if (vm.manageMode) {
                                        item.key?.let { vm.toggleSelect(it) }
                                    } else {
                                        viewerItem = item
                                    }
                                },
                            )
                        }
                        if (vm.page < vm.lastPage) {
                            item(span = { GridItemSpan(vm.columns) }) {
                                LoadMoreFooter(
                                    hasMore = true,
                                    loadingMore = vm.loadingMore,
                                    onLoadMore = { vm.loadMore() },
                                )
                            }
                        }
                    }
                    }
                }
            }
        }

        // 批量操作栏
        if (vm.manageMode) {
            BatchBar(
                total = vm.images.size,
                selectedCount = vm.selectedKeys.size,
                acting = vm.batchActing,
                onToggleAll = { vm.toggleSelectAll() },
                onCopy = {
                    val ordered = vm.selectionOrder.ifEmpty { vm.selectedKeys.toList() }
                    val urls = ordered.mapNotNull { k -> vm.images.firstOrNull { it.key == k }?.displayUrl }
                    copyToClipboard(context, urls.joinToString("\n"), "已复制 ${urls.size} 条直链")
                },
                onDownload = { vm.downloadSelected { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                } },
                onDelete = { confirmBatchDelete = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // 自定义每行图片数量（决定单张缩略图大小），设置本地持久化
    if (showColumnsDialog) {
        AlertDialog(
            onDismissRequest = { showColumnsDialog = false },
            title = { Text("每行图片数量") },
            text = {
                Column {
                    Text(
                        "列数越多，单张缩略图越小；设置会自动保存。",
                        style = AppType.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Dimens.Space2))
                    (2..6).forEach { n ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AppShapes.Chip)
                                .clickable {
                                    vm.updateColumns(n)
                                    showColumnsDialog = false
                                }
                                .padding(vertical = Dimens.Space1),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = vm.columns == n,
                                onClick = {
                                    vm.updateColumns(n)
                                    showColumnsDialog = false
                                },
                            )
                            Spacer(Modifier.width(Dimens.Space2))
                            Text("$n 张 / 行", style = AppType.Body)
                            Spacer(Modifier.weight(1f))
                            Text(
                                when (n) {
                                    2 -> "大图"
                                    3 -> "偏大"
                                    4 -> "中等"
                                    5 -> "偏小"
                                    else -> "小图"
                                },
                                style = AppType.Caption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showColumnsDialog = false }) { Text("关闭") }
            },
        )
    }

    // 失败埋点明细：原因分布 + 样本，支持一键复制
    if (showCacheErrors) {
        AlertDialog(
            onDismissRequest = { showCacheErrors = false },
            title = { Text("缓存失败明细") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text("失败原因分布", style = AppType.Subtitle)
                    Spacer(Modifier.height(Dimens.Space2))
                    vm.cacheErrorSummary.forEach { (reason, count) ->
                        Row(modifier = Modifier.padding(vertical = Dimens.Space1)) {
                            Text(
                                "·",
                                style = AppType.Caption,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(Dimens.Space3),
                            )
                            Text(
                                "$reason × $count",
                                style = AppType.Caption,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(Dimens.Space3))
                    Text("失败样本（前 ${vm.cacheErrorSamples.size} 条）", style = AppType.Subtitle)
                    Spacer(Modifier.height(Dimens.Space2))
                    vm.cacheErrorSamples.forEach { sample ->
                        Text(
                            sample,
                            style = AppType.Micro,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = Dimens.Space1),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val report = buildString {
                        appendLine("离线缓存失败明细：共 ${vm.cacheFailed} 张失败")
                        appendLine("失败原因分布：")
                        vm.cacheErrorSummary.forEach { (reason, count) ->
                            appendLine("  $reason × $count")
                        }
                        appendLine("失败样本：")
                        vm.cacheErrorSamples.forEach { appendLine(it); appendLine() }
                    }
                    copyToClipboard(context, report, "失败明细已复制")
                }) { Text("复制全部") }
            },
            dismissButton = {
                TextButton(onClick = { showCacheErrors = false }) { Text("关闭") }
            },
        )
    }

    // 离线缓存确认：明确告知数量与占用，再开始下载
    if (showCacheConfirm) {
        AlertDialog(
            onDismissRequest = { showCacheConfirm = false },
            title = { Text("离线缓存全部图片") },
            text = {
                Column {
                    InfoLine("图片总数", "${vm.total} 张")
                    InfoLine("保存位置", "下载 / picui /")
                    InfoLine("预计占用", "约 ${vm.estimateCacheSizeText()}")
                    InfoLine(
                        "已保存",
                        "${vm.localImages.size} 张，本次将下载约 ${vm.remainingToCache()} 张",
                    )
                    Spacer(Modifier.height(Dimens.Space3))
                    Text(
                        "图片会以「图片编号」命名保存到手机的下载目录，之后浏览图库" +
                            "优先读取本地文件、不再依赖网络；再次点击只校验并补齐" +
                            "缺失的图片。",
                        style = AppType.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showCacheConfirm = false
                    if (OfflineStore.needsRuntimePermission() &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        vm.cacheAll()
                    }
                }) { Text("开始缓存") }
            },
            dismissButton = {
                TextButton(onClick = { showCacheConfirm = false }) { Text("取消") }
            },
        )
    }

    // 全屏预览（可缩放）
    viewerItem?.let { item ->
        ImageViewerDialog(
            url = item.displayUrl,
            name = item.originName ?: item.name,
            onDismiss = { viewerItem = null },
            onCopy = { copyToClipboard(context, item.displayUrl, "链接已复制") },
            onDelete = {
                viewerItem = null
                deleteTarget = item
            },
        )
    }

    // 单张删除确认
    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除图片") },
            text = {
                Text(
                    "确定删除「${item.originName ?: item.name ?: "该图片"}」吗？删除后外链将立即失效，且无法恢复。",
                    style = AppType.Body,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    item.key?.let { key ->
                        vm.delete(key) { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                    deleteTarget = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            },
        )
    }

    // 批量删除二次确认（不可逆操作）
    if (confirmBatchDelete) {
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            title = { Text("批量删除图片") },
            text = {
                Text(
                    "将删除选中的 ${vm.selectedKeys.size} 张图片，外链会立即失效且无法恢复。",
                    style = AppType.Body,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmBatchDelete = false
                    vm.batchDelete { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmBatchDelete = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun GalleryCell(
    item: ImageItem,
    localUri: Uri?,
    manageMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = AppShapes.CardSmall
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1.15f else 1f,
        animationSpec = tween(AppMotion.Fast),
        label = "check-scale",
    )
    val placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant)

    Column(
        modifier = Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = if (selected) 2.dp else Dimens.Border,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                },
                shape = shape,
            )
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            // 已离线保存的图片直接读本地文件，永不再黑图
            AsyncImage(
                model = localUri ?: item.displayUrl,
                contentDescription = item.originName ?: item.name ?: "图片缩略图",
                placeholder = placeholder,
                error = placeholder,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            if (manageMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(Dimens.Space1)
                        .size(Dimens.IconLg)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.32f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = if (selected) "已选中" else "未选中",
                        tint = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier
                            .size(Dimens.IconMd)
                            .scale(checkScale),
                    )
                }
                if (selected) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.Space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = AppType.Caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp),
        )
        Text(value, style = AppType.Body)
    }
}

@Composable
private fun BatchBar(
    total: Int,
    selectedCount: Int,
    acting: Boolean,
    onToggleAll: () -> Unit,
    onCopy: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2)
            .clip(AppShapes.Card),
        color = MaterialTheme.colorScheme.surface,
        shape = AppShapes.Card,
        border = BorderStroke(Dimens.Border, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        tonalElevation = 0.dp,
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.Space3, vertical = Dimens.Space1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onToggleAll) {
                Text(
                    if (selectedCount > 0 && selectedCount == total) "取消全选" else "全选",
                    style = AppType.BodyStrong,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                "已选 $selectedCount / $total",
                style = AppType.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onCopy, enabled = selectedCount > 0 && !acting) {
                Text("复制", style = AppType.BodyStrong, color = MaterialTheme.colorScheme.primary)
            }
            TextButton(onClick = onDownload, enabled = selectedCount > 0 && !acting) {
                Text("保存", style = AppType.BodyStrong, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(Dimens.Space1))
            Button(
                onClick = onDelete,
                enabled = selectedCount > 0 && !acting,
                shape = AppShapes.ButtonSmall,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconXs),
                )
                Spacer(Modifier.width(Dimens.Space1))
                Text(if (acting) "删除中…" else "删除($selectedCount)")
            }
        }
    }
}
