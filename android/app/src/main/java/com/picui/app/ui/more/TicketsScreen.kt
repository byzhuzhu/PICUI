package com.picui.app.ui.more

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.runtime.LaunchedEffect
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.picui.app.ui.theme.AppShapes
import com.picui.app.PicuiApplication
import com.picui.app.data.TicketDetailData
import com.picui.app.data.TicketItem
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.formatTime
import com.picui.app.ui.EmptyBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.LoadingBox
import kotlinx.coroutines.launch

class TicketsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var items by mutableStateOf<List<TicketItem>>(emptyList())
        private set
    var page by mutableIntStateOf(1)
        private set
    var lastPage by mutableIntStateOf(1)
        private set

    var detail by mutableStateOf<TicketDetailData?>(null)
        private set
    var detailLoading by mutableStateOf(false)
        private set
    var acting by mutableStateOf(false)
        private set

    /** 当前登录用户 id：气泡左右靠它判断 */
    var myId by mutableStateOf(0)
        private set

    init {
        refresh()
        viewModelScope.launch {
            runCatching { repo.profile() }.onSuccess { myId = it.id }
        }
    }

    fun urge(issueNo: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            acting = true
            try {
                repo.urgeTicket(issueNo)
                onDone("已催单，管理员会收到提醒")
                openDetail(issueNo)
            } catch (e: Exception) {
                onDone(e.message ?: "催单失败")
            } finally {
                acting = false
            }
        }
    }

    fun refresh() = load(1, true)

    fun loadMore() {
        if (loading || page >= lastPage) return
        load(page + 1, false)
    }

    fun create(title: String, level: Int, content: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            acting = true
            try {
                repo.createTicket(title, level, content)
                refresh()
                onDone("工单已提交")
            } catch (e: Exception) {
                onDone(e.message ?: "提交失败")
            } finally {
                acting = false
            }
        }
    }

    fun openDetail(issueNo: String) {
        viewModelScope.launch {
            detailLoading = true
            try {
                detail = repo.ticketDetail(issueNo)
            } catch (e: Exception) {
                detail = null
            } finally {
                detailLoading = false
            }
        }
    }

    fun closeDetail() {
        detail = null
    }

    fun reply(issueNo: String, content: String, onDone: (String) -> Unit) {
        if (content.isBlank()) return
        viewModelScope.launch {
            acting = true
            try {
                repo.replyTicket(issueNo, content)
                detail = repo.ticketDetail(issueNo)
                onDone("已回复")
            } catch (e: Exception) {
                onDone(e.message ?: "回复失败")
            } finally {
                acting = false
            }
        }
    }

    fun close(issueNo: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            acting = true
            try {
                repo.closeTickets(listOf(issueNo))
                detail = repo.ticketDetail(issueNo)
                refresh()
                onDone("工单已关闭")
            } catch (e: Exception) {
                onDone(e.message ?: "关闭失败")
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
                val data = repo.myTickets(p)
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
fun TicketsScreen() {
    val context = LocalContext.current
    val vm: TicketsViewModel = viewModel()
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
                vm.items.isEmpty() -> EmptyBox("暂无工单，有问题可点击下方按钮提交")
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = AppShapes.CardSmall,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "违规申诉请新建工单，说明违规记录 ID 与申诉理由。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    items(vm.items, key = { it.id }) { ticket ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = AppShapes.CardSmall,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            onClick = { ticket.issueNo?.let { vm.openDetail(it) } },
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        ticket.title ?: "工单",
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val (label, color) = if (ticket.isClosed) {
                                        "已关闭" to MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        "进行中" to MaterialTheme.colorScheme.primary
                                    }
                                    Surface(
                                        shape = AppShapes.Chip,
                                        color = color.copy(alpha = 0.12f),
                                    ) {
                                        Text(
                                            label,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = color,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "工单号：${ticket.issueNo ?: "-"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "创建时间：${formatTime(ticket.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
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
            Text("新建工单")
        }
    }

    if (showCreate) {
        CreateTicketDialog(
            acting = vm.acting,
            onDismiss = { showCreate = false },
            onSubmit = { title, level, content ->
                vm.create(title, level, content) { msg ->
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                }
                showCreate = false
            },
        )
    }

    vm.detail?.let { data ->
        TicketDetailDialog(
            data = data,
            acting = vm.acting,
            myId = vm.myId,
            onUrge = {
                data.ticket?.issueNo?.let { issueNo ->
                    vm.urge(issueNo) { msg ->
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { vm.closeDetail() },
            onReply = { content ->
                data.ticket?.issueNo?.let { issueNo ->
                    vm.reply(issueNo, content) { msg ->
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onClose = {
                data.ticket?.issueNo?.let { issueNo ->
                    vm.close(issueNo) { msg ->
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }
}

@Composable
private fun CreateTicketDialog(
    acting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, Int, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var level by remember { mutableIntStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建工单") },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to "低", 2 to "中", 3 to "高").forEach { (v, label) ->
                        TextButton(onClick = { level = v }) {
                            Text(
                                if (level == v) "✓ $label" else label,
                                color = if (level == v) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("问题描述") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isBlank() || content.isBlank()) return@TextButton
                    onSubmit(title, level, content)
                },
                enabled = !acting,
            ) { Text("提交") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun TicketDetailDialog(
    data: TicketDetailData,
    acting: Boolean,
    myId: Int,
    onDismiss: () -> Unit,
    onReply: (String) -> Unit,
    onClose: () -> Unit,
    onUrge: () -> Unit,
) {
    var reply by remember { mutableStateOf("") }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    // 新消息到达时滚到底部，像聊天软件
    LaunchedEffect(data.replies.size) {
        if (data.replies.isNotEmpty()) {
            listState.animateScrollToItem(data.replies.size - 1)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.88f),
            shape = AppShapes.Card,
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxSize()) {
                // ---------- 顶栏 ----------
                Row(
                    Modifier.fillMaxWidth().padding(start = Dimens.Space4, end = Dimens.Space2, top = Dimens.Space3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            data.ticket?.title ?: "工单详情",
                            style = AppType.Title,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "工单号 ${data.ticket?.issueNo ?: "-"}",
                            style = AppType.Micro,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (data.ticket?.isClosed == false) {
                        TextButton(onClick = onUrge, enabled = !acting) {
                            Text("催单", style = AppType.Caption, color = com.picui.app.ui.theme.AppColors.Warning)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", modifier = Modifier.size(Dimens.IconMd))
                    }
                }
                HorizontalDivider(thickness = Dimens.Border, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                // ---------- 会话 ----------
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = Dimens.Space3),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Space2),
                    contentPadding = PaddingValues(vertical = Dimens.Space3),
                ) {
                    items(data.replies, key = { it.id }) { r ->
                        val mine = myId != 0 && r.userId == myId
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                        ) {
                            Column(
                                Modifier
                                    .widthIn(max = 280.dp)
                                    .clip(
                                        androidx.compose.foundation.shape.RoundedCornerShape(
                                            topStart = 14.dp, topEnd = 14.dp,
                                            bottomStart = if (mine) 14.dp else 4.dp,
                                            bottomEnd = if (mine) 4.dp else 14.dp,
                                        ),
                                    )
                                    .background(
                                        if (mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .border(
                                        Dimens.Border,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                        androidx.compose.foundation.shape.RoundedCornerShape(
                                            topStart = 14.dp, topEnd = 14.dp,
                                            bottomStart = if (mine) 14.dp else 4.dp,
                                            bottomEnd = if (mine) 4.dp else 14.dp,
                                        ),
                                    )
                                    .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
                            ) {
                                TicketRichText(r.content ?: "")
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    r.createdAt ?: "",
                                    style = AppType.Micro,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                }

                // ---------- 输入栏 ----------
                if (data.ticket?.isClosed == false) {
                    HorizontalDivider(thickness = Dimens.Border, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    Row(
                        Modifier.fillMaxWidth().padding(Dimens.Space2),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        OutlinedTextField(
                            value = reply,
                            onValueChange = { reply = it },
                            placeholder = { Text("输入回复…", style = AppType.Body) },
                            modifier = Modifier.weight(1f),
                            maxLines = 4,
                            shape = AppShapes.Field,
                        )
                        Spacer(Modifier.width(Dimens.Space2))
                        Button(
                            onClick = { onReply(reply); reply = "" },
                            enabled = !acting && reply.isNotBlank(),
                            shape = AppShapes.Button,
                            modifier = Modifier.height(48.dp),
                        ) { Text("发送") }
                    }
                } else {
                    Text(
                        "工单已关闭",
                        style = AppType.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(Dimens.Space4),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }
}


/* ------------------------------------------------------------------
 * 工单富文本：识别 ![alt](url) 与裸图片链接，其余按换行分段显示
 * 2026-11-26：与网站工单编辑器对齐（网站支持插入图片）
 * ------------------------------------------------------------------ */
private sealed class RichPart {
    data class Txt(val value: String) : RichPart()
    data class Img(val url: String) : RichPart()
}

private val RICH_MD_IMG = Regex("""!\[[^\]]*]\((https?://[^\s)]+)\)""")
private val RICH_BARE_IMG = Regex("""https?://[^\s]+\.(?:png|jpe?g|gif|webp|bmp)(?:\?[^\s]*)?""", RegexOption.IGNORE_CASE)

private fun splitRich(text: String): List<RichPart> {
    val parts = mutableListOf<RichPart>()
    var rest = text
    while (rest.isNotEmpty()) {
        val md = RICH_MD_IMG.find(rest)
        val bare = RICH_BARE_IMG.find(rest)
        val hit = when {
            md == null -> bare
            bare == null -> md
            md.range.first <= bare.range.first -> md
            else -> bare
        }
        if (hit == null) {
            parts += RichPart.Txt(rest)
            break
        }
        if (hit.range.first > 0) parts += RichPart.Txt(rest.substring(0, hit.range.first))
        val url = if (hit == md) md!!.groupValues[1] else hit.value
        parts += RichPart.Img(url)
        rest = rest.substring(hit.range.last + 1)
    }
    return parts.filterNot { it is RichPart.Txt && it.value.isBlank() }
}

@Composable
private fun TicketRichText(content: String) {
    val parts = remember(content) { splitRich(content) }
    Column {
        parts.forEach { part ->
            when (part) {
                is RichPart.Txt -> Text(
                    part.value.trimEnd(),
                    style = AppType.Body,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                is RichPart.Img -> AsyncImage(
                    model = part.url,
                    contentDescription = "工单图片",
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .widthIn(max = 260.dp)
                        .heightIn(max = 260.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}
