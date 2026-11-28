package com.picui.app.ui.violation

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.picui.app.ui.theme.AppShapes
import com.picui.app.PicuiApplication
import com.picui.app.data.ViolationItem
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.formatTime
import com.picui.app.ui.PageHeader
import com.picui.app.ui.EmptyBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.LoadingBox
import kotlinx.coroutines.launch

class ViolationViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var loading by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var items by mutableStateOf<List<ViolationItem>>(emptyList())
        private set
    var page by mutableIntStateOf(1)
        private set
    var lastPage by mutableIntStateOf(1)
        private set
    var total by mutableIntStateOf(0)
        private set
    var acting by mutableStateOf(false)
        private set

    init {
        refresh()
    }

    fun refresh() = load(1, replace = true)

    fun loadMore() {
        if (loading || loadingMore || page >= lastPage) return
        load(page + 1, replace = false)
    }

    fun delete(id: Int, onDone: (String) -> Unit) {
        if (acting) return
        viewModelScope.launch {
            acting = true
            try {
                repo.deleteViolation(id)
                items = items.map { if (it.id == id) it.copy(handledAt = "已处理") else it }
                onDone("图片已删除")
            } catch (e: Exception) {
                onDone(e.message ?: "删除失败")
            } finally {
                acting = false
            }
        }
    }

    private fun load(p: Int, replace: Boolean) {
        viewModelScope.launch {
            if (replace) loading = true else loadingMore = true
            error = null
            try {
                val data = repo.violations(p)
                items = if (replace) data.data else items + data.data
                page = data.currentPage
                lastPage = data.lastPage
                total = data.total
            } catch (e: Exception) {
                if (replace) error = e.message ?: "加载失败"
            } finally {
                loading = false
                loadingMore = false
            }
        }
    }
}

@Composable
fun ViolationScreen(showHeader: Boolean = true) {
    val context = LocalContext.current
    val vm: ViolationViewModel = viewModel()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (showHeader) {
            Spacer(Modifier.height(12.dp))
            PageHeader(
                title = "违规记录",
                subtitle = "共 ${vm.total} 条记录",
                actions = {
                    IconButton(onClick = { vm.refresh() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新")
                    }
                },
            )
        } else {
            Spacer(Modifier.height(4.dp))
        }

        Spacer(Modifier.height(8.dp))

        // 顶部申诉提示（申诉统一走工单）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = AppShapes.CardSmall,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "如需申诉，请前往「我的 → 我的工单」提交工单，管理员会尽快复核。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        RefreshableBox(
            refreshing = vm.loading && vm.items.isNotEmpty(),
            onRefresh = { vm.refresh() },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                vm.loading && vm.items.isEmpty() -> LoadingBox()
                vm.error != null && vm.items.isEmpty() -> ErrorBox(vm.error!!, onRetry = { vm.refresh() })
                vm.items.isEmpty() -> EmptyBox("暂无违规记录，保持良好习惯 👍")
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(vm.items, key = { it.id }) { item ->
                        ViolationCard(
                            item = item,
                            acting = vm.acting,
                            onDelete = {
                                vm.delete(item.id) { msg ->
                                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                    if (vm.page < vm.lastPage) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (vm.loadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                } else {
                                    TextButton(onClick = { vm.loadMore() }) { Text("加载更多") }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ViolationCard(
    item: ViolationItem,
    acting: Boolean,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(AppShapes.CardSmall)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!item.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth().height(76.dp),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        item.imageName ?: "违规图片 #${item.id}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.desc ?: "无判定说明",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "上传时间：${formatTime(item.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "上传 IP：${item.uploadedIp ?: "-"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (item.isHandled) {
                Spacer(Modifier.height(8.dp))
                StatusChip("已删除", MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = onDelete,
                enabled = !item.isHandled && !acting,
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.CardSmall,
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (item.isHandled) "已删除" else "删除图片")
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, color: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = AppShapes.Chip,
        color = color.copy(alpha = 0.12f),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}
