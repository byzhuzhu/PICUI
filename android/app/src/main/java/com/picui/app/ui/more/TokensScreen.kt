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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.picui.app.ui.theme.AppShapes
import com.picui.app.PicuiApplication
import com.picui.app.data.TokenItem
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.formatTime
import com.picui.app.ui.EmptyBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.LoadingBox
import com.picui.app.ui.copyToClipboard
import kotlinx.coroutines.launch

class TokensViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var items by mutableStateOf<List<TokenItem>>(emptyList())
        private set
    var page by mutableIntStateOf(1)
        private set
    var lastPage by mutableIntStateOf(1)
        private set
    var createdToken by mutableStateOf<String?>(null)
        private set

    init {
        refresh()
    }

    fun refresh() = load(1, true)

    fun loadMore() {
        if (loading || page >= lastPage) return
        load(page + 1, false)
    }

    fun create(name: String, abilities: List<String>, onDone: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val created = repo.createToken(name, abilities)
                createdToken = created.token
                refresh()
                onDone("创建成功")
            } catch (e: Exception) {
                onDone(e.message ?: "创建失败")
            }
        }
    }

    fun clearCreated() {
        createdToken = null
    }

    fun delete(id: Int, onDone: (String) -> Unit) {
        viewModelScope.launch {
            try {
                repo.deleteTokens(listOf(id))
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
                val data = repo.myTokens(p)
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
fun TokensScreen() {
    val context = LocalContext.current
    val vm: TokensViewModel = viewModel()
    var showCreate by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        RefreshableBox(
            refreshing = vm.loading && vm.items.isNotEmpty(),
            onRefresh = { vm.refresh() },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                vm.loading && vm.items.isEmpty() -> LoadingBox()
                vm.error != null && vm.items.isEmpty() -> ErrorBox(vm.error!!, onRetry = { vm.refresh() })
                vm.items.isEmpty() -> EmptyBox("还没有创建 API Token")
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(vm.items, key = { it.id }) { token ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = AppShapes.CardSmall,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(AppShapes.Card)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.Key,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        token.name ?: "未命名",
                                        fontWeight = FontWeight.Medium,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        "创建于 ${formatTime(token.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (token.abilities?.isNotEmpty() == true) {
                                        Text(
                                            token.abilities.joinToString(", "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    vm.delete(token.id) { msg ->
                                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "删除",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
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
                    item { Spacer(Modifier.height(60.dp)) }
                }
            }
        }

        Button(
            onClick = { showCreate = true },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
                .height(48.dp),
            shape = AppShapes.CardSmall,
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("创建 Token")
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        val abilities = remember {
            androidx.compose.runtime.mutableStateListOf(
                "user:profile", "image:tokens", "image:upload", "image:list", "image:delete",
                "album:list", "album:delete", "strategy:list",
            )
        }
        val labels = listOf(
            "user:profile" to "读取账号资料",
            "image:tokens" to "获取上传 Token",
            "image:upload" to "上传图片",
            "image:list" to "查看图片列表",
            "image:delete" to "删除图片",
            "album:list" to "查看相册",
            "album:delete" to "删除相册",
            "strategy:list" to "查看存储线路",
        )
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("创建 API Token") },
            text = {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("名称（如：我的脚本）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("权限（至少一项）", style = MaterialTheme.typography.labelLarge)
                    labels.forEach { (key, label) ->
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (abilities.contains(key)) abilities.remove(key) else abilities.add(key)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = abilities.contains(key),
                                onCheckedChange = { on ->
                                    if (on) { if (!abilities.contains(key)) abilities.add(key) } else abilities.remove(key)
                                },
                            )
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank() && abilities.isNotEmpty(),
                    onClick = {
                        if (name.isBlank() || abilities.isEmpty()) return@TextButton
                        vm.create(name, abilities.toList()) { msg ->
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                        showCreate = false
                    },
                ) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("取消") }
            },
        )
    }

    vm.createdToken?.let { token ->
        AlertDialog(
            onDismissRequest = { vm.clearCreated() },
            title = { Text("Token 已创建") },
            text = {
                Column {
                    Text(
                        "请立即复制保存，此 Token 只显示一次。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(10.dp))
                    SelectionContainer {
                        Text(token, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    copyToClipboard(context, token, "Token 已复制")
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("复制")
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.clearCreated() }) { Text("关闭") }
            },
        )
    }
}
