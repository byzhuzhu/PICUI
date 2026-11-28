package com.picui.app.ui.more

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.picui.app.ui.theme.AppShapes
import com.picui.app.PicuiApplication
import com.picui.app.data.ShareItem
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.formatTime
import com.picui.app.ui.EmptyBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.LoadingBox
import com.picui.app.ui.copyToClipboard
import kotlinx.coroutines.launch

class SharesViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var items by mutableStateOf<List<ShareItem>>(emptyList())
        private set
    var page by mutableIntStateOf(1)
        private set
    var lastPage by mutableIntStateOf(1)
        private set

    init {
        refresh()
    }

    fun refresh() = load(1, true)

    fun loadMore() {
        if (loading || page >= lastPage) return
        load(page + 1, false)
    }

    fun delete(id: Int, onDone: (String) -> Unit) {
        viewModelScope.launch {
            try {
                repo.deleteShares(listOf(id))
                items = items.filter { it.id != id }
                onDone("已删除")
            } catch (e: Exception) {
                onDone(e.message ?: "删除失败")
            }
        }
    }

    private fun load(p: Int, replace: Boolean) {
        viewModelScope.launch {
            if (replace) loading = true
            error = null
            try {
                val data = repo.myShares(p)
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
fun SharesScreen() {
    val context = LocalContext.current
    val vm: SharesViewModel = viewModel()

    RefreshableBox(
        refreshing = vm.loading && vm.items.isNotEmpty(),
        onRefresh = { vm.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            vm.loading && vm.items.isEmpty() -> LoadingBox()
            vm.error != null && vm.items.isEmpty() -> ErrorBox(vm.error!!, onRetry = { vm.refresh() })
            vm.items.isEmpty() -> EmptyBox("还没有创建分享")
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(vm.items, key = { it.id }) { share ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = AppShapes.CardSmall,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (share.type == 1) "图片分享" else "相册分享",
                                    fontWeight = FontWeight.Medium,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "访问 ${share.viewNum}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!share.content.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    share.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "创建于 ${formatTime(share.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!share.url.isNullOrBlank()) {
                                    TextButton(onClick = {
                                        copyToClipboard(context, share.url.orEmpty(), "分享链接已复制")
                                    }) {
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.width(16.dp).height(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("复制链接")
                                    }
                                }
                                TextButton(onClick = {
                                    vm.delete(share.id) { msg ->
                                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.width(16.dp).height(16.dp),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("删除", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                if (vm.page < vm.lastPage) {
                    item {
                        TextButton(onClick = { vm.loadMore() }, modifier = Modifier.fillMaxWidth()) {
                            Text("加载更多")
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}
