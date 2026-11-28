import io, os

path = r'C:\Users\Admin\Desktop\picui\android\app\src\main\java\com\picui\app\ui\more\PlansScreen.kt'
s = io.open(path, encoding='utf-8').read()
cut = s.index('@Composable\nprivate fun PayDialog(')
tail = s[cut:]

prefix = r'''package com.picui.app.ui.more

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.picui.app.PicuiApplication
import com.picui.app.data.OrderCreated
import com.picui.app.data.PlanCalc
import com.picui.app.data.PlanItem
import com.picui.app.ui.AppCard
import com.picui.app.ui.EmptyBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.GradientButton
import com.picui.app.ui.LoadingBox
import com.picui.app.ui.QrCodeView
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.Tag
import com.picui.app.ui.copyToClipboard
import com.picui.app.ui.formatSizeKb
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import kotlinx.coroutines.launch

/** 用系统浏览器打开支付链接；失败时由调用方显示兜底提示 */
private fun openBrowser(context: Context, url: String) {
    context.startActivity(
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

class PlansViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var plans by mutableStateOf<List<PlanItem>>(emptyList())
        private set
    var payChannels by mutableStateOf<List<String>>(emptyList())
        private set
    var submitting by mutableStateOf(false)
        private set
    var order by mutableStateOf<OrderCreated?>(null)
        private set
    var payResult by mutableStateOf<Map<String, Any>?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    /** 优惠码试算结果 */
    var calc by mutableStateOf<PlanCalc?>(null)
        private set
    var calcLoading by mutableStateOf(false)
        private set
    var calcError by mutableStateOf<String?>(null)
        private set

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            loading = true
            error = null
            try {
                val cfg = repo.appConfig()
                plans = cfg.plans
                payChannels = cfg.payChannels.ifEmpty { cfg.payment }
            } catch (e: Exception) {
                error = e.message ?: "加载失败"
            } finally {
                loading = false
            }
        }
    }

    fun calcPrice(planId: Int, index: Int, coupon: String?) {
        viewModelScope.launch {
            calcLoading = true
            calcError = null
            try {
                calc = repo.calcPlan(planId, index, coupon?.trim()?.takeIf { it.isNotEmpty() })
            } catch (e: Exception) {
                calc = null
                calcError = e.message ?: "优惠码不可用"
            } finally {
                calcLoading = false
            }
        }
    }

    fun clearCalc() {
        calc = null
        calcError = null
    }

    fun createOrder(planId: Int, priceIndex: Int, coupon: String? = null) {
        viewModelScope.launch {
            submitting = true
            message = null
            try {
                order = repo.createOrder(planId, priceIndex, coupon = coupon?.trim()?.takeIf { it.isNotEmpty() })
            } catch (e: Exception) {
                message = e.message ?: "下单失败"
            } finally {
                submitting = false
            }
        }
    }

    fun payWithChannel(orderId: Int, channel: String) {
        viewModelScope.launch {
            submitting = true
            message = null
            try {
                payResult = repo.orderPayment(orderId, "epay", channel)
            } catch (e: Exception) {
                message = e.message ?: "发起支付失败"
            } finally {
                submitting = false
            }
        }
    }

    fun clearPay() {
        payResult = null
        order = null
    }

    fun clearOrder() {
        order = null
        message = null
    }
}

private fun planPrices(plan: PlanItem): List<Map<String, Any?>> {
    val raw = plan.prices as? List<*> ?: return emptyList()
    return raw.mapNotNull { item ->
        val map = item as? Map<*, *> ?: return@mapNotNull null
        map.entries.associate { it.key.toString() to it.value }
    }
}

private fun planFeatures(plan: PlanItem): List<String> {
    val raw = plan.features as? List<*> ?: return emptyList()
    return raw.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }
}

private fun priceValue(price: Map<String, Any?>): Double = when (val raw = price["price"]) {
    is Number -> raw.toDouble()
    else -> raw?.toString()?.toDoubleOrNull() ?: 0.0
}

private fun money(value: Double): String {
    val text = String.format("%.2f", value)
    return text.trimEnd('0').trimEnd('.')
}

private fun capacityGift(price: Map<String, Any?>): String? {
    val cap = when (val raw = price["capacity"]) {
        is Number -> raw.toDouble()
        else -> raw?.toString()?.toDoubleOrNull() ?: 0.0
    }
    return if (cap > 0) "赠送容量 ${formatSizeKb(cap)}" else null
}

@Composable
fun PlansScreen() {
    val vm: PlansViewModel = viewModel()
    val memberships = remember(vm.plans) { vm.plans.filter { it.isMembership } }
    val storagePlans = remember(vm.plans) { vm.plans.filter { !it.isMembership } }
    val defaultTab = if (memberships.isNotEmpty() || storagePlans.isEmpty()) "membership" else "storage"
    var tab by remember(vm.plans) { mutableStateOf(defaultTab) }
    var detailPlan by remember { mutableStateOf<PlanItem?>(null) }
    var selectedIndex by remember { mutableStateOf(0) }
    var coupon by remember { mutableStateOf("") }

    val current = if (tab == "storage") storagePlans else memberships

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))

        if (memberships.isNotEmpty() && storagePlans.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlanTab("会员套餐", memberships.size, tab == "membership", Modifier.weight(1f)) { tab = "membership" }
                PlanTab("存储套餐", storagePlans.size, tab == "storage", Modifier.weight(1f)) { tab = "storage" }
            }
        }

        RefreshableBox(
            refreshing = vm.loading && vm.plans.isNotEmpty(),
            onRefresh = { vm.refresh() },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                vm.loading && vm.plans.isEmpty() -> LoadingBox()
                vm.error != null && vm.plans.isEmpty() -> ErrorBox(vm.error!!, onRetry = { vm.refresh() })
                current.isEmpty() -> EmptyBox(if (tab == "storage") "暂无可购买的存储套餐" else "暂无可购买的会员套餐")
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(current, key = { it.id }) { plan ->
                        PlanCard(plan = plan, onBuy = {
                            detailPlan = plan
                            selectedIndex = 0
                            coupon = ""
                            vm.clearCalc()
                        })
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    // 套餐详情：周期 + 优惠码 + 合计
    detailPlan?.let { plan ->
        val prices = planPrices(plan)
        val currentPrice = prices.getOrNull(selectedIndex)
        val origin = currentPrice?.let { priceValue(it) } ?: 0.0
        val total = vm.calc?.total ?: origin
        val discount = vm.calc?.discount ?: 0.0

        AlertDialog(
            onDismissRequest = {
                detailPlan = null
                vm.clearCalc()
            },
            title = { Text(plan.name ?: "套餐") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    plan.intro?.takeIf { it.isNotBlank() }?.let {
                        Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                    }

                    planFeatures(plan).take(8).forEach { feature ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(feature, fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider(Modifier.padding(vertical = 10.dp))
                    Text("选择周期", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    prices.forEachIndexed { index, price ->
                        PeriodRow(
                            price = price,
                            selected = index == selectedIndex,
                            onClick = {
                                selectedIndex = index
                                vm.clearCalc()
                            },
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = coupon,
                            onValueChange = { coupon = it },
                            label = { Text("优惠码") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { vm.calcPrice(plan.id, selectedIndex, coupon) },
                            enabled = !vm.calcLoading,
                            shape = AppShapes.ButtonSmall,
                        ) {
                            Text(if (vm.calcLoading) "…" else "应用")
                        }
                    }
                    vm.calcError?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("合计", fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "¥${money(total)}",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (discount > 0) {
                        Text(
                            "已优惠 ¥${money(discount)}（原价 ¥${money(vm.calc?.price ?: origin)}）",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.createOrder(plan.id, selectedIndex, coupon)
                        detailPlan = null
                        vm.clearCalc()
                    },
                    enabled = !vm.submitting,
                ) { Text("去支付") }
            },
            dismissButton = {
                TextButton(onClick = {
                    detailPlan = null
                    vm.clearCalc()
                }) { Text("取消") }
            },
        )
    }

    vm.order?.let { order ->
        PayDialog(
            order = order,
            channels = vm.payChannels,
            submitting = vm.submitting,
            payResult = vm.payResult,
            message = vm.message,
            onPay = { channel -> vm.payWithChannel(order.id, channel) },
            onDismiss = {
                vm.clearPay()
                vm.refresh()
            },
        )
    }
}

@Composable
private fun PlanTab(
    title: String,
    count: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(6.dp))
        Text("$count", color = fg.copy(alpha = 0.85f), fontSize = 12.sp)
    }
}

@Composable
private fun PlanCard(plan: PlanItem, onBuy: () -> Unit) {
    val features = planFeatures(plan)
    val prices = planPrices(plan)
    val minPrice = prices.minByOrNull { priceValue(it) }

    AppCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    plan.name ?: "套餐",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (!plan.badge.isNullOrBlank()) {
                    Tag(plan.badge.orEmpty(), MaterialTheme.colorScheme.primary)
                }
            }
            if (!plan.intro.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    plan.intro,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (features.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                features.take(6).forEach { feature ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(feature, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "¥${money(minPrice?.let { priceValue(it) } ?: 0.0)}",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    minPrice?.get("name")?.toString()?.let {
                        Text(
                            "起 / $it",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(onClick = onBuy, shape = AppShapes.ButtonSmall) {
                    Text("立即订购")
                }
            }
        }
    }
}

@Composable
private fun PeriodRow(price: Map<String, Any?>, selected: Boolean, onClick: () -> Unit) {
    val stroke = if (selected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(stroke, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                price["name"]?.toString() ?: "套餐",
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
            capacityGift(price)?.let {
                Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            "¥${money(priceValue(price))}",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

'''

io.open(path, 'w', encoding='utf-8').write(prefix + tail)
print('PlansScreen rebuilt, lines=', len((prefix + tail).split('\n')))
