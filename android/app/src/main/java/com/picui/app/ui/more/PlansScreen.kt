package com.picui.app.ui.more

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
import com.picui.app.data.ClientCache
import com.picui.app.data.OrderCreated
import com.picui.app.data.PlanCalc
import com.picui.app.data.PlanItem
import com.picui.app.ui.AppCard
import com.picui.app.ui.PageHeader
import com.picui.app.ui.EmptyBox
import com.picui.app.ui.ErrorBox
import com.picui.app.ui.PrimaryButton
import com.picui.app.ui.LoadingBox
import com.picui.app.ui.QrCodeView
import com.picui.app.ui.RefreshableBox
import com.picui.app.ui.Tag
import com.picui.app.ui.copyToClipboard
import com.picui.app.ui.formatSizeKb
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 用系统浏览器打开支付链接；失败时由调用方显示兜底提示 */
private fun openBrowser(context: Context, url: String) {
    context.startActivity(
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

/** 套餐列表的本地快照，仅用于首屏秒开，价格以下单接口为准 */
private data class PlansSnapshot(
    val plans: List<PlanItem> = emptyList(),
    val channels: List<String> = emptyList(),
)

private const val CACHE_KEY_PLANS = "plans_snapshot"

class PlansViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository
    private val cacheCtx = app.applicationContext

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
    /** 当前账号是否 SVIP：决定导购弹窗与购买提示 */
    var isSvip by mutableStateOf(false)
        private set
    var profileLoaded by mutableStateOf(false)
        private set

    /** 优惠码试算结果 */
    var calc by mutableStateOf<PlanCalc?>(null)
        private set
    var calcLoading by mutableStateOf(false)
        private set
    var calcError by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            runCatching { repo.profile() }.onSuccess {
                isSvip = it.isSvip || it.groupId == 3
            }
            profileLoaded = true
        }
        loadCached()
        refresh()
    }

    /** 先把上次的套餐铺出来，冷启动不再对着空白等接口 */
    private fun loadCached() {
        viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) {
                ClientCache.get<PlansSnapshot>(cacheCtx, CACHE_KEY_PLANS, PlansSnapshot::class.java)
            } ?: return@launch
            if (plans.isEmpty() && snap.plans.isNotEmpty()) plans = snap.plans
            if (payChannels.isEmpty() && snap.channels.isNotEmpty()) payChannels = snap.channels
        }
    }

    fun refresh() {
        viewModelScope.launch {
            // 有缓存就静默刷新，只有首屏空白才显示加载态
            if (plans.isEmpty()) loading = true
            error = null
            try {
                val cfg = repo.appConfig()
                plans = cfg.plans
                payChannels = cfg.payChannels.ifEmpty { cfg.payment }
                if (plans.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        ClientCache.put(cacheCtx, CACHE_KEY_PLANS, PlansSnapshot(plans, payChannels))
                    }
                }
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
    // 服务端 prices 可能是 JSON 字符串（老数据/双重编码），先解码再用
    val value: Any? = if (plan.prices is String) {
        runCatching {
            com.google.gson.Gson().fromJson<List<Map<String, Any?>>>(
                plan.prices as String,
                object : com.google.gson.reflect.TypeToken<List<Map<String, Any?>>>() {}.type,
            )
        }.getOrNull()
    } else {
        plan.prices
    }
    val raw = value as? List<*> ?: return emptyList()
    return raw.mapNotNull { item ->
        val map = item as? Map<*, *> ?: return@mapNotNull null
        map.entries.associate { it.key.toString() to it.value }
    }
}

private fun planFeatures(plan: PlanItem): List<String> {
    val raw = plan.features as? List<*> ?: return emptyList()
    return raw.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }
}

private fun priceValue(price: Map<String, Any?>): Double {
    // 价格字段不同版本可能叫 price / amount，都兜住
    val raw = price["price"] ?: price["amount"] ?: price["total"]
    return when (raw) {
        is Number -> raw.toDouble()
        else -> raw?.toString()?.toDoubleOrNull() ?: 0.0
    }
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
fun PlansScreen(embedded: Boolean = false) {
    val vm: PlansViewModel = viewModel()
    val memberships = remember(vm.plans) { vm.plans.filter { it.isMembership }.sortedBy { it.id } }
    val storagePlans = remember(vm.plans) { vm.plans.filter { !it.isMembership }.sortedBy { it.id } }
    val defaultTab = if (memberships.isNotEmpty() || storagePlans.isEmpty()) "membership" else "storage"
    var tab by remember(vm.plans) { mutableStateOf(defaultTab) }
    var detailPlan by remember { mutableStateOf<PlanItem?>(null) }
    var selectedIndex by remember { mutableStateOf(0) }
    var coupon by remember { mutableStateOf("") }
    // 导购弹窗：等账号资料就绪后再决定，SVIP 不弹（避免闪一下）
    var guideOpen by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(vm.profileLoaded, vm.isSvip) {
        if (vm.profileLoaded && !vm.isSvip) guideOpen = true
    }
    // 被拦截的套餐（海外专线在 App 内不发起支付）
    var blockedPlan by remember { mutableStateOf<PlanItem?>(null) }

    val current = if (tab == "storage") storagePlans else memberships

    if (guideOpen) {
        AlertDialog(
            onDismissRequest = { guideOpen = false },
            title = { Text("图片主要给国内用户看？", style = AppType.Title) },
            text = {
                Column {
                    Text(
                        "SVIP 走 CDN-OS 专属线路，国内打开速度明显更快。",
                        style = AppType.Body,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(Dimens.Space3))
                    Text("· 国内打开速度快很多", style = AppType.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text("· 一次买断 ¥108，长期有效", style = AppType.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Dimens.Space3))
                    Text(
                        "会员套餐升级线路，存储套餐只加容量，可叠加购买。",
                        style = AppType.Micro,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { guideOpen = false; tab = "membership" }) {
                    Text("开通 SVIP ¥108")
                }
            },
            dismissButton = {
                TextButton(onClick = { guideOpen = false }) { Text("先随便看看") }
            },
        )
    }

    blockedPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { blockedPlan = null },
            title = { Text("该套餐需在网页购买") },
            text = {
                Text(
                    "「${plan.name ?: "海外专线"}」是海外专线套餐，请在网页端 picui.cn 购买。"
                            + "SVIP 已包含全部线路，如需更多容量，购买国内存储套餐即可。",
                    style = AppType.Body,
                )
            },
            confirmButton = {
                TextButton(onClick = { blockedPlan = null }) { Text("好") }
            },
        )
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (embedded) {
            Spacer(Modifier.height(Dimens.PagePadding))
            PageHeader("套餐", "会员与存储，按需选择")
            Spacer(Modifier.height(Dimens.Space2))
        } else {
            Spacer(Modifier.height(10.dp))
        }

        if (vm.isSvip) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 10.dp)
                    .clip(AppShapes.Card)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                            ),
                        ),
                    )
                    .border(
                        Dimens.Border,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                        AppShapes.Card,
                    )
                    .padding(Dimens.Space4),
            ) {
                Column {
                    Text(
                        "你已是 SVIP",
                        style = AppType.BodyStrong,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "全部线路已解锁。如需更多容量，可加购国内存储套餐。",
                        style = AppType.Micro,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            PlanGuide(
                hasMembership = memberships.isNotEmpty(),
                hasStorage = storagePlans.isNotEmpty(),
            )
    }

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
                            if (isOverseasPlan(plan)) {
                                blockedPlan = plan
                            } else {
                                detailPlan = plan
                                selectedIndex = 0
                                coupon = ""
                                vm.clearCalc()
                            }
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
                        Text(it, style = AppType.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Text(feature, style = AppType.Caption)
                        }
                    }

                    HorizontalDivider(Modifier.padding(vertical = 10.dp))
                    Text("选择周期", style = AppType.Caption, fontWeight = FontWeight.Medium)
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
                        Text(it, style = AppType.Micro, color = MaterialTheme.colorScheme.error)
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("合计", style = AppType.Caption)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "¥${money(total)}",
                            style = AppType.Stat,
                                                        color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (discount > 0) {
                        Text(
                            "已优惠 ¥${money(discount)}（原价 ¥${money(vm.calc?.price ?: origin)}）",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (vm.submitting) return@TextButton
                        vm.createOrder(plan.id, selectedIndex, coupon)
                        detailPlan = null
                        vm.clearCalc()
                    },
                ) { Text(if (origin > 0) "去支付 ¥${money(total)}" else "去支付") }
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
            .clip(AppShapes.CardSmall)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = fg, style = AppType.Caption, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(6.dp))
        Text("$count", color = fg.copy(alpha = 0.85f), style = AppType.Caption)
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
                    style = AppType.Title,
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
                    style = AppType.Caption,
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
                        Text(feature, style = AppType.Caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "¥${money(minPrice?.let { priceValue(it) } ?: 0.0)}",
                        style = AppType.Stat,
                                                color = MaterialTheme.colorScheme.primary,
                    )
                    minPrice?.get("name")?.toString()?.let {
                        Text(
                            "起 / $it",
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
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.CardSmall)
            .border(stroke, AppShapes.CardSmall)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                price["name"]?.toString() ?: "套餐",
                style = AppType.Body,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
            capacityGift(price)?.let {
                Text(it, style = AppType.Micro, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            "¥${money(priceValue(price))}",
            style = AppType.Subtitle,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PayDialog(
    order: OrderCreated,
    channels: List<String>,
    submitting: Boolean,
    payResult: Map<String, Any>?,
    message: String?,
    onPay: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val type = payResult?.get("type")?.toString() ?: ""
    val content = payResult?.get("content")?.toString() ?: ""

    // type=url 是浏览器收银台，拿到结果直接拉起浏览器，不再让用户复制链接
    var browserLaunched by remember(content) { mutableStateOf(false) }
    var browserError by remember(content) { mutableStateOf<String?>(null) }
    LaunchedEffect(type, content) {
        if (type == "url" && content.startsWith("http", ignoreCase = true) && !browserLaunched) {
            browserLaunched = true
            runCatching { openBrowser(context, content) }
                .onFailure { browserError = "未找到可用浏览器，请复制链接后手动打开" }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("支付订单") },
        text = {
            Column {
                Row {
                    Text("订单号", style = AppType.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    Text(order.tradeNo ?: "-", style = AppType.Caption)
                }
                Spacer(Modifier.height(4.dp))
                Row {
                    Text("金额", style = AppType.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "¥${order.amountText}",
                        style = AppType.Subtitle,
                                                color = MaterialTheme.colorScheme.primary,
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                if (payResult == null) {
                    if (channels.isEmpty()) {
                        Text("站点未配置支付渠道", color = MaterialTheme.colorScheme.error, style = AppType.Caption)
                    } else {
                        Text("选择支付方式", style = AppType.Caption, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        channels.forEach { ch ->
                            OutlinedButton(
                                onClick = { onPay(ch) },
                                enabled = !submitting,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                shape = AppShapes.CardSmall,
                            ) {
                                Text(channelLabel(ch), style = AppType.Body)
                            }
                        }
                    }
                } else {
                    when (type) {
                        "qrcode" -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("请使用支付 APP 扫码", style = AppType.Caption)
                                Spacer(Modifier.height(10.dp))
                                QrCodeView(content, size = 220)
                            }
                        }
                        "urlscheme" -> {
                            Column {
                                Text("点击下方按钮调起支付应用", style = AppType.Caption)
                                Spacer(Modifier.height(8.dp))
                                PrimaryButton(
                                    text = "打开支付应用",
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(content))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            Icons.Default.Star,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    },
                                )
                            }
                        }
                        "url" -> {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.OpenInBrowser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "已打开浏览器完成支付",
                                        style = AppType.BodyStrong,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "付款后返回本页，点「完成 / 关闭」刷新订单状态。",
                                    style = AppType.Caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                browserError?.let {
                                    Spacer(Modifier.height(4.dp))
                                    Text(it, style = AppType.Caption, color = MaterialTheme.colorScheme.error)
                                }
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(AppShapes.CardSmall)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(10.dp),
                                ) {
                                    Text(
                                        content,
                                        style = AppType.Micro,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            runCatching { openBrowser(context, content) }
                                                .onFailure {
                                                    browserError = "未找到可用浏览器，请复制链接后手动打开"
                                                }
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = AppShapes.ButtonSmall,
                                    ) {
                                        Icon(
                                            Icons.Default.OpenInBrowser,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("重新打开", style = AppType.BodyStrong)
                                    }
                                    OutlinedButton(
                                        onClick = { copyToClipboard(context, content, "支付链接已复制") },
                                        modifier = Modifier.weight(1f),
                                        shape = AppShapes.ButtonSmall,
                                    ) {
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("复制链接", style = AppType.BodyStrong)
                                    }
                                }
                            }
                        }
                        "free" -> {
                            Column {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text("该订单金额为 0，已自动完成。", style = AppType.BodyStrong)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "点「完成 / 关闭」刷新套餐状态。",
                                    style = AppType.Caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        else -> {
                            Column {
                                Text("支付信息已生成", style = AppType.BodyStrong)
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(AppShapes.CardSmall)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(10.dp),
                                ) {
                                    Text(content, style = AppType.Micro, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.height(8.dp))
                                if (content.startsWith("http", ignoreCase = true)) {
                                    Button(
                                        onClick = { runCatching { openBrowser(context, content) } },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = AppShapes.ButtonSmall,
                                    ) { Text("在浏览器中打开") }
                                    Spacer(Modifier.height(6.dp))
                                }
                                OutlinedButton(
                                    onClick = { copyToClipboard(context, content, "支付信息已复制") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = AppShapes.CardSmall,
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("复制支付信息")
                                }
                            }
                        }
                    }
                }

                message?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, style = AppType.Caption, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成 / 关闭") }
        },
    )
}

private fun channelLabel(key: String): String = when (key) {
    "alipay" -> "支付宝"
    "wxpay" -> "微信支付"
    "qqpay" -> "QQ 钱包"
    "bank" -> "网银支付"
    "jdpay" -> "京东支付"
    "paypal" -> "PayPal"
    else -> key
}


/** 购买前的导购：先讲清「会员」和「存储」的区别，避免买错 */
@Composable
private fun PlanGuide(hasMembership: Boolean, hasStorage: Boolean) {
    if (!hasMembership && !hasStorage) return
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 10.dp)
            .clip(AppShapes.Card)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.07f))
            .border(
                Dimens.Border,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                AppShapes.Card,
            )
            .padding(Dimens.Space4),
    ) {
        Text("怎么选？", style = AppType.BodyStrong, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(Dimens.Space2))
        if (hasMembership) {
            Text(
                "· 会员套餐：升级账号等级与线路，国内打开更快",
                style = AppType.Micro,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (hasStorage) {
            Text(
                "· 存储套餐：只加容量，不改变等级，可与会员叠加购买",
                style = AppType.Micro,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


/** 海外专线：名称含「海外」，或 id 为 8/9/10（与线上套餐一致） */
private fun isOverseasPlan(plan: PlanItem): Boolean {
    val name = plan.name.orEmpty()
    return name.contains("海外") || plan.id in listOf(8, 9, 10)
}
