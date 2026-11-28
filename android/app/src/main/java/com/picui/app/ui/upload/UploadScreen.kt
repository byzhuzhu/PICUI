package com.picui.app.ui.upload

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Surface
import androidx.compose.material3.IconButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.picui.app.PicuiApplication
import com.picui.app.data.StrategyItem
import com.picui.app.data.UploadData
import com.picui.app.data.UploadPolicy
import com.picui.app.ui.AnimatedProgress
import com.picui.app.ui.AppCard
import com.picui.app.ui.PageHeader
import com.picui.app.ui.PrimaryButton
import com.picui.app.data.OfflineStore
import com.picui.app.ui.copyToClipboard
import com.picui.app.ui.formatSizeKb
import com.picui.app.ui.uriToCacheFile
import com.picui.app.ui.theme.AppColors
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

enum class UploadStatus { QUEUED, UPLOADING, SUCCESS, FAILED }

data class UploadTask(
    val id: Long,
    val uri: Uri,
    val name: String,
    val status: UploadStatus = UploadStatus.QUEUED,
    val progress: Float = 0f,
    val result: UploadData? = null,
    val error: String? = null,
)

private fun displayName(context: Context, uri: Uri): String = runCatching {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    }
}.getOrNull()?.takeIf { it.isNotBlank() } ?: "图片"

class UploadViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository
    private var nextId = 0L

    var tasks by mutableStateOf<List<UploadTask>>(emptyList())
        private set
    var running by mutableStateOf(false)
        private set

    /** 服务端下发的上传规则；未取到时用兜底白名单 */
    var policy by mutableStateOf(UploadPolicy())
        private set

    /** 文件夹扫描中（递归读目录可能耗时，给个明确状态） */
    var scanning by mutableStateOf(false)
        private set

    val pendingCount: Int get() = tasks.count { it.status == UploadStatus.QUEUED }
    val successCount: Int get() = tasks.count { it.status == UploadStatus.SUCCESS }
    val failedCount: Int get() = tasks.count { it.status == UploadStatus.FAILED }
    val finishedCount: Int get() = successCount + failedCount
    val concurrent: Int get() = policy.effectiveConcurrent

    init {
        viewModelScope.launch {
            runCatching { repo.appConfig().upload }.getOrNull()?.let { policy = it }
        }
    }

    fun enqueue(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val ctx = getApplication<Application>()
        tasks = tasks + uris.map { UploadTask(nextId++, it, displayName(ctx, it)) }
    }

    /** 扫描目录：递归取出所有图片，直接入队 */
    fun enqueueFolder(treeUri: Uri) {
        if (scanning) return
        viewModelScope.launch {
            scanning = true
            try {
                val context = getApplication<Application>()
                val uris = withContext(Dispatchers.IO) {
                    FolderScanner.scan(context, treeUri, policy.effectiveSuffixes)
                }
                enqueue(uris)
                folderMessage = if (uris.isEmpty()) {
                    "这个文件夹里没有可上传的图片"
                } else {
                    "已加入 ${uris.size} 张图片"
                }
            } catch (e: Exception) {
                folderMessage = "读取文件夹失败：${e.message ?: "请重试"}"
            } finally {
                scanning = false
            }
        }
    }

    var folderMessage by mutableStateOf<String?>(null)
        private set

    /** 可用的储存线路（与网页端同一套规则，登录后由接口返回） */
    var strategies by mutableStateOf<List<StrategyItem>>(emptyList())
        private set
    private val prefs = app.getSharedPreferences("upload_prefs", android.content.Context.MODE_PRIVATE)

    /** 当前选中的线路；空表示用服务端默认；本地记住上次选择 */
    var strategyId by mutableStateOf<Int?>(prefs.getInt("strategy_id", 0).takeIf { it > 0 })
        private set

    fun selectStrategy(id: Int) {
        strategyId = id
        prefs.edit().putInt("strategy_id", id).apply()
    }

    fun loadStrategies() {
        viewModelScope.launch {
            runCatching { repo.strategies() }.onSuccess { list ->
                strategies = list
                if (strategyId == null || list.none { it.id == strategyId }) {
                    strategyId = list.firstOrNull()?.id
                }
            }
        }
    }

    fun clearFolderMessage() {
        folderMessage = null
    }

    fun remove(id: Long) {
        tasks = tasks.filterNot { it.id == id }
    }

    fun retry(id: Long) {
        update(id) { it.copy(status = UploadStatus.QUEUED, progress = 0f, error = null) }
        start()
    }

    fun retryAllFailed() {
        tasks = tasks.map {
            if (it.status == UploadStatus.FAILED) {
                it.copy(status = UploadStatus.QUEUED, progress = 0f, error = null)
            } else it
        }
        start()
    }

    fun clearFinished() {
        tasks = tasks.filter { it.status == UploadStatus.QUEUED || it.status == UploadStatus.UPLOADING }
    }

    fun reset() {
        tasks = emptyList()
    }

    /**
     * 并发上传：同时传 N 张（N 取自服务端组配置，默认 10）。
     * 并发能显著缩短批量上传的等待时间；单张失败不影响其他任务。
     */
    fun start() {
        if (running) return
        viewModelScope.launch {
            running = true
            try {
                val limit = concurrent
                val semaphore = Semaphore(limit)
                val queue = tasks.filter { it.status == UploadStatus.QUEUED }
                coroutineScope {
                    queue.forEach { task ->
                        launch {
                            semaphore.withPermit { uploadOne(task) }
                        }
                    }
                }
            } finally {
                running = false
            }
        }
    }

    private suspend fun uploadOne(task: UploadTask) {
        update(task.id) { it.copy(status = UploadStatus.UPLOADING, progress = 0f, error = null) }
        try {
            val context = getApplication<Application>()
            val file = withContext(Dispatchers.IO) { uriToCacheFile(context, task.uri) }
            var lastNotified = 0f
            val data = repo.upload(file, strategyId = strategyId, onProgress = { p ->
                if (p - lastNotified >= 0.02f || p >= 1f) {
                    lastNotified = p
                    viewModelScope.launch(Dispatchers.Main.immediate) {
                        update(task.id) { it.copy(progress = p) }
                    }
                }
            })
            withContext(Dispatchers.IO) { file.delete() }
            update(task.id) {
                it.copy(status = UploadStatus.SUCCESS, progress = 1f, result = data)
            }
        } catch (e: Exception) {
            update(task.id) {
                it.copy(status = UploadStatus.FAILED, error = e.message ?: "上传失败，请重试")
            }
        }
    }

    private fun update(id: Long, block: (UploadTask) -> UploadTask) {
        tasks = tasks.map { if (it.id == id) block(it) else it }
    }
}

/**
 * 文件夹扫描：用 SAF 的 tree Uri 递归列出子目录里的图片。
 *
 * 不用 DocumentFile 是为了少引一个依赖，直接走 DocumentsContract 查询；
 * 深度与数量都设上限，避免误选到超大目录（如整个内部存储）把内存打满。
 */
object FolderScanner {
    private const val MAX_FILES = 3000
    private const val MAX_DEPTH = 8

    fun scan(context: Context, treeUri: Uri, allowSuffixes: List<String>): List<Uri> {
        val out = mutableListOf<Uri>()
        val allow = allowSuffixes.map { it.lowercase() }.toSet()
        runCatching {
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            walk(context, treeUri, rootId, allow, out, 0)
        }
        return out
    }

    private fun walk(
        context: Context,
        treeUri: Uri,
        parentId: String,
        allow: Set<String>,
        out: MutableList<Uri>,
        depth: Int,
    ) {
        if (depth > MAX_DEPTH || out.size >= MAX_FILES) return

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        val cursor = runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)
        }.getOrNull() ?: return

        cursor.use { c ->
            while (c.moveToNext() && out.size < MAX_FILES) {
                val docId = c.getString(0) ?: continue
                val mime = c.getString(1) ?: continue
                val name = c.getString(2) ?: ""

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    walk(context, treeUri, docId, allow, out, depth + 1)
                    continue
                }

                val suffix = name.substringAfterLast('.', "").lowercase()
                val bySuffix = suffix.isNotEmpty() && allow.contains(suffix)
                // 只按 mime 兜底会放进服务端解不了的 heic/heif/avif，
                // 选完整个目录会导致大批失败，这里显式排除
                val byMime = mime.startsWith("image/") &&
                    !mime.contains("heic") &&
                    !mime.contains("heif") &&
                    !mime.contains("avif")
                if (bySuffix || byMime) {
                    out.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                }
            }
        }
    }
}

private fun createCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@Composable
fun UploadScreen() {
    val context = LocalContext.current
    val vm: UploadViewModel = viewModel()
    val scrollState = rememberScrollState()
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    // 可用线路：多线路账号可直接在页面上切换本批上传的目标
    LaunchedEffect(Unit) { vm.loadStrategies() }

    // 不传 maxItems：走系统上限（Android 11+ 通常 100 张），取消原来写死的 9 张
    val pickMultiple = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) vm.enqueue(uris)
    }

    // 选择文件夹：SAF 目录选择器，递归读取目录下所有图片（无数量上限）
    val pickFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            vm.enqueueFolder(uri)
        }
    }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        if (success) cameraUri?.let { vm.enqueue(listOf(it)) }
    }

    val openPicker = {
        pickMultiple.launch(
            PickVisualMediaRequest(
                ActivityResultContracts.PickVisualMedia.ImageOnly,
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(Dimens.PagePadding),
    ) {
        PageHeader(
            title = "上传",
            subtitle = "多张并发 · 自动排队 · 完成后生成直链",
        )

        Spacer(Modifier.height(Dimens.Space4))

        // ---------- 取图卡：一块大入口 + 三个来源 ----------
        Column(
            Modifier
                .fillMaxWidth()
                .clip(AppShapes.Card)
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    Dimens.Border,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                    AppShapes.Card,
                )
                .padding(Dimens.CardPadding),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(AppShapes.CardSmall)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.07f))
                    .border(
                        Dimens.Border,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        AppShapes.CardSmall,
                    )
                    .clickable { openPicker() },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(Dimens.IconLg),
                        )
                    }
                    Spacer(Modifier.height(Dimens.Space2))
                    Text("选择图片", style = AppType.Title, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "支持多选，也可以整个文件夹",
                        style = AppType.Micro,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(Dimens.Space3))

            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
                SourceTile(Icons.Default.PhotoLibrary, "相册", Modifier.weight(1f)) { openPicker() }
                SourceTile(Icons.Default.CameraAlt, "拍照", Modifier.weight(1f)) {
                    val uri = createCameraUri(context)
                    cameraUri = uri
                    takePicture.launch(uri)
                }
                SourceTile(
                    Icons.Default.FolderOpen,
                    if (vm.scanning) "读取中…" else "文件夹",
                    Modifier.weight(1f),
                    enabled = !vm.scanning,
                ) { runCatching { pickFolder.launch(null) } }
            }

            vm.folderMessage?.let { msg ->
                Spacer(Modifier.height(Dimens.Space3))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.Chip)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                        .padding(start = Dimens.Space3, end = Dimens.Space1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        msg,
                        style = AppType.Micro,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { vm.clearFolderMessage() }) {
                        Text("关闭", style = AppType.Micro)
                    }
                }
            }
        }

        // 上传线路：多线路账号才显示，选一次作用于本批
        if (vm.strategies.size > 1) {
            Spacer(Modifier.height(Dimens.Space3))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "上传到",
                    style = AppType.Micro,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(Dimens.Space2))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
                    items(vm.strategies, key = { it.id }) { s ->
                        val active = vm.strategyId == s.id
                        Box(
                            Modifier
                                .clip(AppShapes.Chip)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                )
                                .border(
                                    Dimens.Border,
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                    AppShapes.Chip,
                                )
                                .clickable { vm.selectStrategy(s.id) }
                                .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
                        ) {
                            Text(
                                s.name,
                                style = AppType.Micro,
                                color = if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(Dimens.Space4))

        if (vm.tasks.isEmpty()) {
            Text(
                "选好图片后这里会显示队列与进度；上传完成自动生成 URL / HTML / Markdown 链接。",
                style = AppType.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            SelectedStrip(
                tasks = vm.tasks,
                onAdd = openPicker,
                onRemove = { vm.remove(it) },
            )

            Spacer(Modifier.height(Dimens.Space3))

            // ---------- 进度卡 ----------
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.Card)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        Dimens.Border,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                        AppShapes.Card,
                    )
                    .padding(Dimens.CardPadding),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("上传进度", style = AppType.Title, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${vm.finishedCount}/${vm.tasks.size}",
                        style = AppType.Stat,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(Dimens.Space3))
                AnimatedProgress(
                    progress = if (vm.tasks.isEmpty()) 0f else vm.finishedCount / vm.tasks.size.toFloat(),
                )
                Spacer(Modifier.height(Dimens.Space2))
                Text(
                    "成功 ${vm.successCount}"
                            + if (vm.failedCount > 0) " · 失败 ${vm.failedCount}" else ""
                            + " · 并发 ${vm.concurrent}",
                    style = AppType.Micro,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Dimens.Space4))
                PrimaryButton(
                    text = when {
                        vm.running -> "上传中…"
                        vm.pendingCount > 0 -> "开始上传（${vm.pendingCount}）"
                        vm.failedCount > 0 -> "重试失败图片（${vm.failedCount}）"
                        else -> "继续添加图片"
                    },
                    onClick = {
                        when {
                            vm.running -> Unit
                            vm.pendingCount > 0 -> vm.start()
                            vm.failedCount > 0 -> vm.retryAllFailed()
                            else -> openPicker()
                        }
                    },
                    loading = vm.running,
                )
            }

            Spacer(Modifier.height(Dimens.Space4))

            vm.tasks.forEach { task ->
                UploadTaskCard(
                    task = task,
                    onCopy = { text, label -> copyToClipboard(context, text, label) },
                    onRetry = { vm.retry(task.id) },
                    onRemove = { vm.remove(task.id) },
                    onShare = { url ->
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, url)
                        }
                        context.startActivity(Intent.createChooser(share, "分享图片链接"))
                    },
                )
                Spacer(Modifier.height(Dimens.Space3))
            }

            if (vm.successCount > 0) {
                Spacer(Modifier.height(Dimens.Space2))
                val orderedLinks = vm.tasks
                    .filter { it.status == UploadStatus.SUCCESS }
                    .mapNotNull { it.result?.displayUrl }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppShapes.CardSmall,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                ) {
                    Column(Modifier.padding(Dimens.Space3)) {
                        Text(
                            "链接（按选择顺序，一行一条）",
                            style = AppType.Caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(Dimens.Space1))
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(
                                orderedLinks.joinToString("\n"),
                                style = AppType.Caption.copy(
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (vm.successCount > 0 && !vm.running) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
                ) {
                    OutlinedButton(
                        onClick = {
                            val urls = vm.tasks.mapNotNull { it.result?.displayUrl }.joinToString("\n")
                            copyToClipboard(context, urls, "已复制 ${vm.successCount} 条直链")
                        },
                        modifier = Modifier.weight(1f),
                        shape = AppShapes.Button,
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.IconXs),
                        )
                        Spacer(Modifier.width(Dimens.Space2))
                        Text("复制全部链接", style = AppType.BodyStrong)
                    }
                    TextButton(onClick = { vm.clearFinished() }) {
                        Text("清空已完成", style = AppType.Body)
                    }
                }

                // 2026-11-26：导出外链清单（顺序 = 选择/入队顺序）
                Row(
                    Modifier.fillMaxWidth().padding(top = Dimens.Space2),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space3),
                ) {
                    OutlinedButton(
                        onClick = { exportUploads(context, vm, "txt") },
                        modifier = Modifier.weight(1f),
                        shape = AppShapes.ButtonSmall,
                    ) { Text("导出 TXT", style = AppType.Body) }
                    OutlinedButton(
                        onClick = { exportUploads(context, vm, "csv") },
                        modifier = Modifier.weight(1f),
                        shape = AppShapes.ButtonSmall,
                    ) { Text("导出 CSV（Excel）", style = AppType.Body) }
                }
            }
        }

        Spacer(Modifier.height(Dimens.Space6))
    }
}

/** 三个来源入口：图标 + 文案，等宽 1/3 */
@Composable
private fun SourceTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(72.dp)
            .clip(AppShapes.CardSmall)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.7f else 0.35f))
            .border(
                Dimens.Border,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                AppShapes.CardSmall,
            )
            .clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(Dimens.IconMd),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = AppType.Micro,
            color = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            maxLines = 1,
        )
    }
}

@Composable
private fun SelectPlaceholder(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clickable(onClick = onClick),
        shape = AppShapes.Card,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            Dimens.Border,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.AddPhotoAlternate,
                    contentDescription = "选择图片",
                    modifier = Modifier.size(Dimens.IconXl),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(Dimens.Space3))
            Text("点击选择图片", style = AppType.Subtitle)
            Spacer(Modifier.height(Dimens.Space1))
            Text(
                "最多可一次选择 9 张 · 支持 JPG / PNG / GIF / WebP",
                style = AppType.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SelectedStrip(
    tasks: List<UploadTask>,
    onAdd: () -> Unit,
    onRemove: (Long) -> Unit,
) {
    val placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant)
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space2),
    ) {
        items(tasks, key = { it.id }) { task ->
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(AppShapes.CardSmall)
                    .border(Dimens.Border, MaterialTheme.colorScheme.outline, AppShapes.CardSmall)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    model = task.uri,
                    contentDescription = task.name,
                    placeholder = placeholder,
                    error = placeholder,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (task.status == UploadStatus.SUCCESS) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "上传成功",
                            tint = Color.White,
                            modifier = Modifier.size(Dimens.IconLg),
                        )
                    }
                }
                IconButton(
                    onClick = { onRemove(task.id) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(28.dp)
                        .background(Color.Black.copy(alpha = 0.38f), CircleShape),
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "移除这张图片",
                        tint = Color.White,
                        modifier = Modifier.size(Dimens.IconXs),
                    )
                }
            }
        }
        item {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(AppShapes.CardSmall)
                    .border(
                        Dimens.Border,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        AppShapes.CardSmall,
                    )
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.AddPhotoAlternate,
                    contentDescription = "继续添加图片",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(Dimens.IconLg),
                )
            }
        }
    }
}

@Composable
private fun UploadTaskCard(
    task: UploadTask,
    onCopy: (String, String) -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onShare: (String) -> Unit,
) {
    AppCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant)
                AsyncImage(
                    model = task.uri,
                    contentDescription = task.name,
                    placeholder = placeholder,
                    error = placeholder,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(AppShapes.Chip),
                )
                Spacer(Modifier.width(Dimens.Space3))
                Column(Modifier.weight(1f)) {
                    Text(
                        task.name,
                        style = AppType.BodyStrong,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(Dimens.Space1))
                    Text(
                        when (task.status) {
                            UploadStatus.QUEUED -> "等待上传"
                            UploadStatus.UPLOADING -> "上传中 ${(task.progress * 100).toInt()}%"
                            UploadStatus.SUCCESS ->
                                "上传成功 · ${formatSizeKb(task.result?.sizeKb ?: 0.0)}"
                            UploadStatus.FAILED -> task.error ?: "上传失败"
                        },
                        style = AppType.Caption,
                        color = when (task.status) {
                            UploadStatus.SUCCESS -> AppColors.Success
                            UploadStatus.FAILED -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                when (task.status) {
                    UploadStatus.UPLOADING -> CircularProgressIndicator(
                        modifier = Modifier.size(Dimens.IconMd),
                        strokeWidth = 2.dp,
                    )
                    UploadStatus.FAILED -> Icon(
                        Icons.Default.ErrorOutline,
                        contentDescription = "上传失败",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(Dimens.IconMd),
                    )
                    UploadStatus.SUCCESS -> Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "上传成功",
                        tint = AppColors.Success,
                        modifier = Modifier.size(Dimens.IconMd),
                    )
                    UploadStatus.QUEUED -> Unit
                }
            }

            if (task.status == UploadStatus.UPLOADING) {
                Spacer(Modifier.height(Dimens.Space2))
                AnimatedProgress(progress = task.progress)
            }

            task.result?.let { data ->
                val url = data.displayUrl
                Spacer(Modifier.height(Dimens.Space2))
                LinkRow("直链", url, onCopy)
                data.links?.markdown?.let { LinkRow("Markdown", it, onCopy) }
                data.links?.html?.let { LinkRow("HTML", it, onCopy) }
                data.links?.bbcode?.let { LinkRow("BBCode", it, onCopy) }
                Spacer(Modifier.height(Dimens.Space2))
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space2)) {
                    TextButton(onClick = { onShare(url) }) {
                        Text("分享", style = AppType.Body)
                    }
                    TextButton(onClick = { onCopy(url, "链接已复制") }) {
                        Text("复制直链", style = AppType.Body)
                    }
                }
            }

            if (task.status == UploadStatus.FAILED) {
                Spacer(Modifier.height(Dimens.Space2))
                TextButton(onClick = onRetry) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconXs),
                    )
                    Spacer(Modifier.width(Dimens.Space1))
                    Text("重试这张", style = AppType.Body)
                }
            }

            if (task.status != UploadStatus.UPLOADING) {
                TextButton(onClick = onRemove) {
                    Text(
                        "从列表移除",
                        style = AppType.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkRow(label: String, value: String, onCopy: (String, String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCopy(value, "$label 已复制") }
            .padding(vertical = Dimens.Space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = AppType.Micro,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp),
        )
        Text(
            value,
            style = AppType.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Default.ContentCopy,
            contentDescription = "复制$label",
            modifier = Modifier.size(Dimens.IconXs),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}


/** 把已成功的上传结果按入队顺序导出为 TXT / CSV */
private fun exportUploads(
    context: Context,
    vm: UploadViewModel,
    format: String,
) {
    val rows = vm.tasks.filter { it.status == UploadStatus.SUCCESS && it.result != null }
    if (rows.isEmpty()) {
        android.widget.Toast.makeText(context, "还没有上传成功的图片", android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    fun q(v: String?): String = "\"" + (v ?: "").replace("\"", "\"\"") + "\""
    val content = if (format == "csv") {
        buildString {
            append("文件名,直链,HTML,Markdown,BBCode\n")
            rows.forEach { t ->
                val l = t.result?.links
                append(q(t.name)).append(',')
                    .append(q(l?.url ?: t.result?.displayUrl)).append(',')
                    .append(q(l?.html)).append(',')
                    .append(q(l?.markdown)).append(',')
                    .append(q(l?.bbcode)).append('\n')
            }
        }
    } else {
        rows.joinToString("\n") { it.result?.displayUrl ?: "" }
    }
    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.getDefault())
        .format(java.util.Date())
    val name = "picui-links-$stamp.${if (format == "csv") "csv" else "txt"}"
    val mime = if (format == "csv") "text/csv" else "text/plain"
    val saved = OfflineStore.saveText(context, name, mime, content)
    android.widget.Toast.makeText(
        context,
        if (saved != null) "已导出 ${rows.size} 条到 $saved" else "导出失败",
        android.widget.Toast.LENGTH_LONG,
    ).show()
}
