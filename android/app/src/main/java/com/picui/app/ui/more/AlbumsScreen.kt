package com.picui.app.ui.more

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.PicuiApplication
import com.picui.app.data.AlbumItem
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.EmptyBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.LoadingBox
import kotlinx.coroutines.launch

class AlbumsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var items by mutableStateOf<List<AlbumItem>>(emptyList())
        private set
    var page by mutableIntStateOf(1)
        private set
    var lastPage by mutableIntStateOf(1)
        private set
    var acting by mutableStateOf(false)
        private set

    // ===== 批量管理 =====
    var manageMode by mutableStateOf(false)
        private set
    var selectedIds by mutableStateOf<Set<Int>>(emptySet())
        private set

    init {
        refresh()
    }

    fun refresh() = load(1, true)

    fun loadMore() {
        if (loading || page >= lastPage) return
        load(page + 1, false)
    }

    fun toggleManage() {
        manageMode = !manageMode
        if (!manageMode) selectedIds = emptySet()
    }

    fun toggleSelect(id: Int) {
        selectedIds = if (selectedIds.contains(id)) selectedIds - id else selectedIds + id
    }

    fun toggleSelectAll() {
        selectedIds = if (items.isNotEmpty() && selectedIds.size == items.size) {
            emptySet()
        } else {
            items.map { it.id }.toSet()
        }
    }

    fun create(name: String, intro: String, permission: Int, onDone: (String) -> Unit) {
        viewModelScope.launch {
            acting = true
            try {
                repo.createAlbum(name, intro, permission)
                onDone("创建成功")
                refresh()
            } catch (e: Exception) {
                onDone(e.message ?: "创建失败")
            } finally {
                acting = false
            }
        }
    }

    fun delete(id: Int, onDone: (String) -> Unit) {
        viewModelScope.launch {
            acting = true
            try {
                repo.deleteAlbums(listOf(id))
                items = items.filter { it.id != id }
                selectedIds = selectedIds - id
                onDone("已删除")
            } catch (e: Exception) {
                onDone(e.message ?: "删除失败")
            } finally {
                acting = false
            }
        }
    }

    fun batchDelete(onDone: (String) -> Unit) {
        if (selectedIds.isEmpty()) {
            onDone("请先选择相册")
            return
        }
        val ids = selectedIds.toList()
        viewModelScope.launch {
            acting = true
            try {
                repo.deleteAlbums(ids)
                items = items.filterNot { it.id in ids }
                selectedIds = emptySet()
                manageMode = false
                onDone("已删除 ${ids.size} 个相册")
            } catch (e: Exception) {
                onDone(e.message ?: "批量删除失败")
            } finally {
                acting = false
            }
        }
    }

    private fun load(p: Int, replace: Boolean) {
        viewModelScope.launch {
            if (replace) loading = true
            error = null
            try {
                val data = repo.myAlbums(p)
                items = if (replace) data.data else items + data.data
                page = data.currentPage
                lastPage = data.lastPage
            } catch (e: Exception) {
                if (replace) error = e.message ?: "加载失败"
            } finally {
                loading = false
            }
        }
    }
}

@Composable
fun AlbumsScreen() {
    val context = LocalContext.current
    val vm: AlbumsViewModel = viewModel()
    var showCreate by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // 顶部操作行
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "共 ${vm.items.size} 个相册",
                    style = AppType.Caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                if (vm.items.isNotEmpty()) {
                    TextButton(onClick = { vm.toggleManage() }) {
                        Text(
                            if (vm.manageMode) "完成" else "管理",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            RefreshableBox(
                refreshing = vm.loading && vm.items.isNotEmpty(),
                onRefresh = { vm.refresh() },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    vm.loading && vm.items.isEmpty() -> LoadingBox()
                    vm.error != null && vm.items.isEmpty() -> ErrorBox(vm.error!!, onRetry = { vm.refresh() })
                    vm.items.isEmpty() -> EmptyBox("还没有创建相册")
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(vm.items, key = { it.id }) { album ->
                            AlbumRow(
                                album = album,
                                manageMode = vm.manageMode,
                                selected = vm.selectedIds.contains(album.id),
                                onToggle = { vm.toggleSelect(album.id) },
                                onDelete = {
                                    android.app.AlertDialog.Builder(context)
                                        .setTitle("删除相册")
                                        .setMessage("确定删除「${album.name}」？相册内的图片不会被删除。")
                                        .setPositiveButton("删除") { _, _ ->
                                            vm.delete(album.id) { msg ->
                                                android.widget.Toast
                                                    .makeText(context, msg, android.widget.Toast.LENGTH_SHORT)
                                                    .show()
                                            }
                                        }
                                        .setNegativeButton("取消", null)
                                        .show()
                                },
                            )
                        }
                        if (vm.page < vm.lastPage) {
                            item {
                                TextButton(
                                    onClick = { vm.loadMore() },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("加载更多") }
                            }
                        }
                        item { Spacer(Modifier.height(96.dp)) }
                    }
                }
            }
        }

        // 底部：管理模式 = 批量操作栏；普通模式 = 创建按钮
        if (vm.manageMode) {
            BatchActionBar(
                total = vm.items.size,
                selectedCount = vm.selectedIds.size,
                acting = vm.acting,
                onToggleAll = { vm.toggleSelectAll() },
                onDelete = {
                    vm.batchDelete { msg ->
                        android.widget.Toast
                            .makeText(context, msg, android.widget.Toast.LENGTH_SHORT)
                            .show()
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            Button(
                onClick = { showCreate = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(48.dp),
                shape = AppShapes.Card,
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("创建相册")
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var intro by remember { mutableStateOf("") }
        var isPublic by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("创建相册") },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("相册名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = intro,
                        onValueChange = { intro = it },
                        label = { Text("简介（可选）") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { isPublic = false },
                            modifier = Modifier.weight(1f),
                        ) { Text(if (!isPublic) "✓ 私密" else "私密") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { isPublic = true },
                            modifier = Modifier.weight(1f),
                        ) { Text(if (isPublic) "✓ 公开" else "公开") }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isBlank()) return@TextButton
                        vm.create(name, intro, if (isPublic) 1 else 0) { msg ->
                            android.widget.Toast
                                .makeText(context, msg, android.widget.Toast.LENGTH_SHORT)
                                .show()
                        }
                        showCreate = false
                    }
                ) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun AlbumRow(
    album: AlbumItem,
    manageMode: Boolean,
    selected: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = AppShapes.Card
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }
    val bg = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .then(if (manageMode) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (manageMode) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                ),
            )
            Spacer(Modifier.width(2.dp))
        }

        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(AppShapes.Card)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!album.cover.isNullOrBlank()) {
                AsyncImage(
                    model = album.cover,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    Icons.Default.PhotoAlbum,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(Modifier.weight(1f)) {
            Text(
                album.name ?: "未命名相册",
                fontWeight = FontWeight.Medium,
                style = AppType.Body,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${album.imageNum} 张 · " + if (album.permission == 1) "公开" else "私密",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!album.intro.isNullOrBlank()) {
                Text(
                    album.intro,
                    style = AppType.Body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        if (!manageMode) {
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun BatchActionBar(
    total: Int,
    selectedCount: Int,
    acting: Boolean,
    onToggleAll: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onToggleAll) {
                Text(
                    if (total > 0 && selectedCount == total) "取消全选" else "全选",
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                "已选 $selectedCount 项",
                style = AppType.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    android.app.AlertDialog.Builder(context)
                        .setTitle("批量删除")
                        .setMessage("确定删除选中的 $selectedCount 个相册？相册内的图片不会被删除。")
                        .setPositiveButton("删除") { _, _ -> onDelete() }
                        .setNegativeButton("取消", null)
                        .show()
                },
                enabled = selectedCount > 0 && !acting,
                shape = AppShapes.CardSmall,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (acting) "删除中…" else "删除(${selectedCount})")
            }
        }
    }
}
