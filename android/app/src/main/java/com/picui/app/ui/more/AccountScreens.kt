package com.picui.app.ui.more

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.picui.app.ui.theme.AppShapes
import com.picui.app.PicuiApplication
import com.picui.app.data.OrderItem
import com.picui.app.data.PlanItem
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.formatTime
import com.picui.app.ui.EmptyBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.LoadingBox
import kotlinx.coroutines.launch

// ===================== 我的套餐 / 订单 =====================

class OrdersViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var items by mutableStateOf<List<OrderItem>>(emptyList())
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

    fun cancel(id: Int, onDone: (String) -> Unit) {
        viewModelScope.launch {
            try {
                repo.cancelOrders(listOf(id))
                refresh()
                onDone("已取消")
            } catch (e: Exception) {
                onDone(e.message ?: "取消失败")
            }
        }
    }

    private fun load(p: Int, replace: Boolean) {
        viewModelScope.launch {
            if (replace) loading = true
            error = null
            try {
                val data = repo.myOrders(p)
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
fun OrdersScreen() {
    val context = LocalContext.current
    val vm: OrdersViewModel = viewModel()

    RefreshableBox(
        refreshing = vm.loading && vm.items.isNotEmpty(),
        onRefresh = { vm.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            vm.loading && vm.items.isEmpty() -> LoadingBox()
            vm.error != null && vm.items.isEmpty() -> ErrorBox(vm.error!!, onRetry = { vm.refresh() })
            vm.items.isEmpty() -> EmptyBox("暂无订单")
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(vm.items, key = { it.id }) { order ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = AppShapes.CardSmall,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    order.planName,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "¥${order.amountText}",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "订单号：${order.tradeNo ?: "-"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "创建时间：${formatTime(order.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val (label, color) = when {
                                    order.isPaid -> "已支付" to MaterialTheme.colorScheme.primary
                                    order.isCanceled -> "已取消" to MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> "待支付" to MaterialTheme.colorScheme.error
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
                                Spacer(Modifier.weight(1f))
                                if (!order.isPaid && !order.isCanceled) {
                                    TextButton(onClick = {
                                        vm.cancel(order.id) { msg ->
                                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }) { Text("取消订单", color = MaterialTheme.colorScheme.error) }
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

// ===================== 兑换码 =====================

class RedeemViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var submitting by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun redeem(code: String) {
        if (code.isBlank()) {
            message = "请输入兑换码"
            return
        }
        viewModelScope.launch {
            submitting = true
            message = null
            try {
                message = repo.redeem(code.trim())
            } catch (e: Exception) {
                message = e.message ?: "兑换失败"
            } finally {
                submitting = false
            }
        }
    }
}

@Composable
fun RedeemScreen() {
    val vm: RedeemViewModel = viewModel()
    var code by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = AppShapes.Card,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.CardGiftcard,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("兑换会员 / 存储套餐", fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase() },
                    label = { Text("兑换码") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { vm.redeem(code) },
                    enabled = !vm.submitting,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = AppShapes.CardSmall,
                ) {
                    if (vm.submitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("立即兑换")
                    }
                }
                vm.message?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
