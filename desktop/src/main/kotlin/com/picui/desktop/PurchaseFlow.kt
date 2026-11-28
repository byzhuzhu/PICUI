@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.picui.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PayTarget(
    val orderId: Long,
    val amount: String,
    val title: String,
    val tradeNo: String = "",
)

data class PayMethod(val method: String, val type: String, val name: String)

private data class CalcResult(
    val unit: Double = 0.0,
    val subtotal: Double = 0.0,
    val total: Double = 0.0,
    val discount: Double = 0.0,
    val couponName: String? = null,
    val quantity: Int = 1,
    val quantityMode: String = "",
    val capacity: Long = 0,
    val duration: Long = 0,
)

private fun money(v: Double): String = String.format("%.2f", v)

private fun numD(o: com.google.gson.JsonObject, key: String, def: Double = 0.0): Double =
    runCatching { o.get(key).takeIf { !it.isJsonNull }?.asDouble ?: def }.getOrDefault(def)

private fun periodText(seconds: Long): String {
    if (seconds <= 0) return "永久"
    val days = seconds / 86400
    return when {
        days >= 365 && days % 365 == 0L -> "${days / 365} 年"
        days >= 30 && days % 30 == 0L -> "${days / 30} 个月"
        days > 0 -> "$days 天"
        else -> "${seconds / 3600} 小时"
    }
}

// ---------------------------------------------------------------------------
// 购买套餐
// ---------------------------------------------------------------------------

@Composable
fun PlanPurchaseDialog(
    plan: PlanRow,
    token: String,
    onDismiss: () -> Unit,
    onOrderCreated: (Long, String) -> Unit,
    onToast: (String, Boolean) -> Unit,
) {
    val p = P()
    val scope = rememberCoroutineScope()
    val tiers = plan.tiers
    var tierIndex by remember(plan.id) { mutableStateOf(tiers.firstOrNull()?.index ?: 0) }
    var quantity by remember(plan.id) { mutableStateOf(1) }
    var coupon by remember(plan.id) { mutableStateOf("") }
    var calc by remember(plan.id) { mutableStateOf<CalcResult?>(null) }
    var calcLoading by remember(plan.id) { mutableStateOf(false) }
    var calcError by remember(plan.id) { mutableStateOf<String?>(null) }
    var applyMode by remember(plan.id) { mutableStateOf(if (plan.renewable) "renew" else "overlay") }
    var creating by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<String?>(null) }

    val tier = tiers.firstOrNull { it.index == tierIndex } ?: tiers.firstOrNull()
    val maxQty = plan.maxQuantity.coerceIn(1, 99)
    val supportsQty = plan.supportsQuantity && maxQty > 1

    fun recalc(couponCode: String = coupon) {
        calcLoading = true
        calcError = null
        scope.launch(Dispatchers.IO) {
            val (status, body) = apiPost(
                "/my/plans/${plan.id}/calc",
                buildMap {
                    put("index", tierIndex.toString())
                    put("quantity", quantity.toString())
                    if (couponCode.isNotBlank()) put("coupon", couponCode.trim())
                },
                token,
            )
            if (status == 200) {
                val d = runCatching {
                    com.google.gson.JsonParser.parseString(body).asJsonObject.getAsJsonObject("data")
                }.getOrNull()
                if (d != null) {
                    calc = CalcResult(
                        unit = numD(d, "price"),
                        subtotal = numD(d, "subtotal", numD(d, "price")),
                        total = numD(d, "total"),
                        discount = numD(d, "discount"),
                        couponName = runCatching {
                            val couponEl = d.get("coupon")
                            if (couponEl != null && couponEl.isJsonObject) str(couponEl.asJsonObject, "name") else null
                        }.getOrNull()?.takeIf { it.isNotBlank() },
                        quantity = int(d, "quantity", quantity),
                        quantityMode = str(d, "quantity_mode"),
                        capacity = long(d, "capacity"),
                        duration = long(d, "duration"),
                    )
                    if (quantity > 1 && calc?.quantityMode == "capacity") applyMode = "overlay"
                }
            } else {
                calcError = jsonString(body, "message") ?: "试算失败"
            }
            calcLoading = false
        }
    }

    LaunchedEffect(plan.id) { recalc("") }

    ModalOverlay(onDismiss) {
        DialogCard(width = 620.dp, padding = 0.dp) {
            // 头部
            Column(Modifier.fillMaxWidth().padding(start = 26.dp, end = 18.dp, top = 22.dp, bottom = 16.dp)) {
                DialogHeader(
                    plan.name,
                    plan.intro.ifBlank { if (plan.type == "membership") "会员套餐" else "存储套餐" },
                    onDismiss,
                )
                if (plan.badge.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Pill(plan.badge, if (plan.type == "membership") "warn" else "accent")
                }
            }
            DividerLine()

            // 内容区高度自适应窗口，保证底部结算栏始终可见
            val density = androidx.compose.ui.platform.LocalDensity.current
            val containerHeightPx = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
            val winH = with(density) { containerHeightPx.toDp() }
            Column(
                Modifier
                    .heightIn(max = (winH - 260.dp).coerceIn(200.dp, 430.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 26.dp, vertical = 18.dp),
            ) {
                if (plan.features.isNotEmpty()) {
                    plan.features.take(6).forEach { f ->
                        Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                            Box(
                                Modifier.padding(top = 2.dp).size(15.dp).clip(CircleShape).background(p.successSoft),
                                contentAlignment = Alignment.Center,
                            ) { GlyphIcon(Glyph.Check, p.success, 9.dp, 2.2.dp) }
                            Spacer(Modifier.width(8.dp))
                            Text(f, fontSize = 12.sp, color = p.inkSoft)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }

                Text("选择周期", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.ink)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    tiers.forEach { t ->
                        val active = t.index == tierIndex
                        Column(
                            Modifier.weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) p.accentSoft else p.surfaceAlt)
                                .border(1.dp, if (active) p.accent.copy(alpha = 0.55f) else p.line, RoundedCornerShape(11.dp))
                                .clickable {
                                    tierIndex = t.index
                                    recalc()
                                }
                                .padding(vertical = 9.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(t.name, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, color = p.ink)
                            Spacer(Modifier.height(3.dp))
                            Text("¥${t.price}", fontSize = 12.5.sp, color = if (active) p.accent else p.sub, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                if (tier != null && (tier.capacity > 0 || tier.duration > 0)) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        buildString {
                            if (tier.capacity > 0) append("容量 +${humanSize(tier.capacity)}")
                            if (tier.capacity > 0 && tier.duration > 0) append(" · ")
                            if (tier.duration > 0) append("有效期 ${periodText(tier.duration)}")
                        },
                        fontSize = 11.sp,
                        color = p.sub,
                    )
                }

                if (supportsQty) {
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("购买份数", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.ink)
                            Text(
                                if (calc?.quantityMode == "capacity") "每份容量叠加，有效期不变"
                                else "每份时长叠加，容量不变",
                                fontSize = 11.sp, color = p.sub,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clip(RoundedCornerShape(9.dp)).border(1.dp, p.line, RoundedCornerShape(9.dp)),
                        ) {
                            Box(
                                Modifier.size(32.dp).clickable(enabled = quantity > 1) {
                                    quantity = (quantity - 1).coerceAtLeast(1); recalc()
                                },
                                contentAlignment = Alignment.Center,
                            ) { GlyphIcon(Glyph.Minus, if (quantity > 1) p.inkSoft else p.sub.copy(alpha = 0.4f), 13.dp, 2.dp) }
                            Text(
                                quantity.toString(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.ink,
                                modifier = Modifier.width(30.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                            Box(
                                Modifier.size(32.dp).clickable(enabled = quantity < maxQty) {
                                    quantity = (quantity + 1).coerceAtMost(maxQty); recalc()
                                },
                                contentAlignment = Alignment.Center,
                            ) { GlyphIcon(Glyph.Plus, if (quantity < maxQty) p.inkSoft else p.sub.copy(alpha = 0.4f), 13.dp, 2.dp) }
                        }
                    }
                }

                if (plan.renewable || plan.type == "membership") {
                    Spacer(Modifier.height(16.dp))
                    Text("生效方式", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.ink)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ApplyModeChip("立即叠加", "与现有套餐并存，权益累加", "overlay", applyMode, Modifier.weight(1f)) { applyMode = "overlay" }
                        ApplyModeChip("续费顺延", "在现有到期时间上顺延", "renew", applyMode, Modifier.weight(1f)) { applyMode = "renew" }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text("优惠码", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.ink)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PicuiTextField(
                        coupon, { coupon = it },
                        placeholder = "输入优惠码（可选）",
                        modifier = Modifier.weight(1f),
                        onDone = { recalc() },
                    )
                    Spacer(Modifier.width(8.dp))
                    PicuiButton("应用", { recalc() }, kind = "ghost", compact = true, enabled = !calcLoading)
                }
                calcError?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, fontSize = 11.sp, color = p.danger)
                }
                calc?.couponName?.let { name ->
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill(name, "success")
                        Spacer(Modifier.width(8.dp))
                        Text("已优惠 ¥${money(calc?.discount ?: 0.0)}", fontSize = 11.sp, color = p.success)
                    }
                }
            }

            DividerLine()
            // 底部结算
            Column(Modifier.fillMaxWidth().padding(start = 26.dp, end = 22.dp, top = 14.dp, bottom = 18.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text("合计", fontSize = 11.5.sp, color = p.sub)
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("¥", fontSize = 13.sp, color = p.accent)
                            Text(
                                money(calc?.total ?: ((tier?.price?.toDoubleOrNull() ?: 0.0) * quantity)),
                                fontSize = 25.sp, fontWeight = FontWeight.Bold, color = p.accent,
                            )
                            if ((calc?.discount ?: 0.0) > 0) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "原价 ¥${money(calc?.subtotal ?: 0.0)}",
                                    fontSize = 11.sp, color = p.sub,
                                    modifier = Modifier.padding(bottom = 3.dp),
                                )
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (calcLoading) {
                            Text("试算中…", fontSize = 11.sp, color = p.sub)
                        } else {
                            Text("下单后在客户端内扫码支付", fontSize = 11.sp, color = p.sub)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PicuiButton("取消", onDismiss, kind = "ghost", compact = true)
                            PicuiButton(
                                "确认下单",
                                {
                                    if (creating) return@PicuiButton
                                    creating = true
                                    createError = null
                                    scope.launch(Dispatchers.IO) {
                                        val (status, body) = apiPost(
                                            "/my/orders/${plan.id}",
                                            buildMap {
                                                put("index", tierIndex.toString())
                                                put("quantity", quantity.toString())
                                                put("apply_mode", applyMode)
                                                if (calc?.couponName != null && coupon.isNotBlank()) put("coupon", coupon.trim())
                                            },
                                            token,
                                        )
                                        val id = jsonString(body, "data/id")?.toLongOrNull()
                                        if (status == 200 && id != null) {
                                            val amount = money(calc?.total ?: 0.0)
                                            withContext(Dispatchers.Main) {
                                                onToast("订单已创建，请扫码支付", true)
                                                onOrderCreated(id, amount)
                                            }
                                        } else {
                                            withContext(Dispatchers.Main) {
                                                createError = jsonString(body, "message") ?: "下单失败（HTTP $status）"
                                                creating = false
                                            }
                                        }
                                    }
                                },
                                kind = "primary",
                                kindGlyph = Glyph.Wallet,
                                loading = creating,
                                enabled = !calcLoading,
                                compact = true,
                            )
                        }
                    }
                }
                createError?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, fontSize = 11.5.sp, color = p.danger)
                }
            }
        }
    }
}

@Composable
private fun ApplyModeChip(title: String, desc: String, value: String, selected: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = P()
    val active = value == selected
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) p.accentSoft else p.surfaceAlt)
            .border(1.dp, if (active) p.accent.copy(alpha = 0.5f) else p.line, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(title, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, color = if (active) p.accent else p.ink)
        Spacer(Modifier.height(2.dp))
        Text(desc, fontSize = 10.5.sp, color = p.sub)
    }
}

// ---------------------------------------------------------------------------
// 客户端内收银台
// ---------------------------------------------------------------------------

@Composable
fun PaymentDialog(
    target: PayTarget,
    token: String,
    onDismiss: () -> Unit,
    onPaid: (PayTarget) -> Unit,
    onToast: (String, Boolean) -> Unit,
) {
    val p = P()
    val scope = rememberCoroutineScope()

    var methods by remember { mutableStateOf<List<PayMethod>>(emptyList()) }
    var methodsLoading by remember { mutableStateOf(true) }
    var methodsError by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<PayMethod?>(null) }

    var qr by remember { mutableStateOf<String?>(null) }
    var qrLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var paid by remember { mutableStateOf(false) }
    var cancelled by remember { mutableStateOf(false) }
    var expired by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(15 * 60) }
    var checking by remember { mutableStateOf(false) }

    fun loadMethods() {
        methodsLoading = true
        methodsError = null
        scope.launch(Dispatchers.IO) {
            val (status, body) = apiGet("/my/payment-methods", token)
            if (status == 200) {
                val list = parseArray(body, "data").map {
                    PayMethod(str(it, "method"), str(it, "type"), str(it, "name", "支付"))
                }
                withContext(Dispatchers.Main) {
                    methods = list
                    selected = list.firstOrNull { it.type == "wxpay" } ?: list.firstOrNull()
                    methodsLoading = false
                    if (list.isEmpty()) methodsError = "站点暂未开启在线支付，请稍后再试"
                }
            } else {
                withContext(Dispatchers.Main) {
                    methodsLoading = false
                    methodsError = jsonString(body, "message") ?: "获取支付方式失败"
                }
            }
        }
    }

    fun createQr(m: PayMethod) {
        qrLoading = true
        error = null
        expired = false
        scope.launch(Dispatchers.IO) {
            val (status, body) = apiGet(
                "/my/orders/${target.orderId}/payment?method=${m.method}&type=${m.type}",
                token,
            )
            if (status == 200) {
                val type = jsonString(body, "data/type") ?: ""
                val content = jsonString(body, "data/content") ?: ""
                when {
                    type == "free" -> withContext(Dispatchers.Main) { paid = true }
                    content.isNotBlank() -> withContext(Dispatchers.Main) {
                        qr = content
                        countdown = 15 * 60
                    }
                    else -> withContext(Dispatchers.Main) { error = "支付网关未返回可用参数" }
                }
            } else {
                withContext(Dispatchers.Main) {
                    error = jsonString(body, "message") ?: "发起支付失败（HTTP $status）"
                }
            }
            qrLoading = false
        }
    }

    fun checkPaid() {
        if (checking) return
        checking = true
        scope.launch(Dispatchers.IO) {
            val (status, body) = apiGet("/my/orders/${target.orderId}/status", token)
            if (status == 200) {
                val isPaid = jsonString(body, "data/paid") == "true"
                val isCanceled = jsonString(body, "data/canceled") == "true"
                withContext(Dispatchers.Main) {
                    if (isPaid) paid = true
                    if (isCanceled && !paid) cancelled = true
                }
            }
            checking = false
        }
    }

    LaunchedEffect(Unit) { loadMethods() }

    // 倒计时 + 轮询
    LaunchedEffect(qr, paid, expired) {
        if (qr == null || paid || expired) return@LaunchedEffect
        while (!paid && !expired && countdown > 0) {
            delay(1000)
            countdown -= 1
            if (countdown % 3 == 0) checkPaid()
        }
        if (countdown <= 0 && !paid) expired = true
    }

    // 支付成功后自动关闭并刷新
    LaunchedEffect(paid) {
        if (paid) {
            onPaid(target)
            delay(2400)
            onDismiss()
        }
    }

    ModalOverlay(onDismiss) {
        DialogCard(width = 480.dp) {
            when {
                paid -> {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(64.dp).clip(CircleShape).background(p.successSoft),
                            contentAlignment = Alignment.Center,
                        ) { GlyphIcon(Glyph.Check, p.success, 30.dp, 2.4.dp) }
                        Spacer(Modifier.height(14.dp))
                        Text("支付成功", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                        Spacer(Modifier.height(6.dp))
                        Text("${target.title} · ¥${target.amount}", fontSize = 12.sp, color = p.sub)
                        Spacer(Modifier.height(4.dp))
                        Text("套餐已到账，可在「我的套餐」中查看", fontSize = 11.5.sp, color = p.sub)
                        Spacer(Modifier.height(18.dp))
                        PicuiButton("完成", onDismiss, kind = "soft")
                    }
                }

                cancelled -> {
                    DialogHeader("订单已取消", "该订单已关闭，可重新下单", onDismiss)
                    Spacer(Modifier.height(18.dp))
                    PicuiButton("关闭", onDismiss, kind = "ghost")
                }

                qr == null -> {
                    DialogHeader("收银台", "${target.title} · ¥${target.amount}", onDismiss)
                    Spacer(Modifier.height(16.dp))
                    when {
                        methodsLoading -> Row(Modifier.fillMaxWidth().padding(vertical = 22.dp), horizontalArrangement = Arrangement.Center) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = p.accent)
                        }
                        methodsError != null -> {
                            Text(methodsError!!, fontSize = 12.sp, color = p.danger)
                            Spacer(Modifier.height(12.dp))
                            PicuiButton("重试", { loadMethods() }, kind = "ghost", compact = true)
                        }
                        else -> {
                            Text("选择支付方式", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.ink)
                            Spacer(Modifier.height(9.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                methods.forEach { m ->
                                    val active = selected?.type == m.type
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (active) p.accentSoft else p.surfaceAlt)
                                            .border(1.dp, if (active) p.accent.copy(alpha = 0.5f) else p.line, RoundedCornerShape(11.dp))
                                            .clickable { selected = m }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        GlyphIcon(Glyph.Wallet, if (active) p.accent else p.sub, 18.dp, 1.7.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(m.name, fontSize = 13.sp, color = p.ink, modifier = Modifier.weight(1f))
                                        if (active) GlyphIcon(Glyph.Check, p.accent, 15.dp, 2.2.dp)
                                    }
                                }
                            }
                            error?.let {
                                Spacer(Modifier.height(8.dp))
                                Text(it, fontSize = 11.5.sp, color = p.danger)
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Spacer(Modifier.weight(1f))
                                PicuiButton("取消", onDismiss, kind = "ghost")
                                PicuiButton(
                                    "生成支付二维码",
                                    {
                                        val m = selected
                                        if (m != null) {
                                            selected = m
                                            createQr(m)
                                        }
                                    },
                                    kind = "primary",
                                    kindGlyph = Glyph.Qr,
                                    loading = qrLoading,
                                    enabled = selected != null,
                                )
                            }
                        }
                    }
                }

                else -> {
                    DialogHeader("扫码支付", "${target.title} · ¥${target.amount}", onDismiss)
                    Spacer(Modifier.height(16.dp))
                    val bmp = remember(qr) { qrImage(qr!!, 320) }
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(232.dp).clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .border(1.dp, p.line, RoundedCornerShape(16.dp))
                                .padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = remember(qr) { bmp.toComposeImageBitmap() },
                                    contentDescription = "支付二维码",
                                    modifier = Modifier.size(212.dp),
                                )
                            } else {
                                Text("二维码生成失败", fontSize = 12.sp, color = p.danger)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "请用${selected?.name ?: "手机"}扫一扫完成支付",
                            fontSize = 12.5.sp, color = p.ink, fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (expired) "二维码已过期，请重新获取" else "剩余 ${countdown / 60}:${(countdown % 60).toString().padStart(2, '0')} · 支付成功后自动到账",
                            fontSize = 11.sp,
                            color = if (expired) p.danger else p.sub,
                        )
                        if (expired) {
                            Spacer(Modifier.height(10.dp))
                            PicuiButton("重新获取二维码", { selected?.let { createQr(it) } }, kind = "soft", compact = true)
                        }
                    }
                    error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, fontSize = 11.5.sp, color = p.danger)
                    }
                    Spacer(Modifier.height(16.dp))
                    DividerLine()
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PicuiButton("复制支付链接", { qr?.let { copyToClipboard(it); onToast("支付链接已复制", true) } }, kind = "text", kindGlyph = Glyph.Copy, compact = true)
                        Spacer(Modifier.weight(1f))
                        PicuiButton("取消订单", {
                            scope.launch(Dispatchers.IO) {
                                apiDeleteForm("/my/orders", mapOf("0" to target.orderId.toString()), token)
                                withContext(Dispatchers.Main) {
                                    onToast("订单已取消", true)
                                    onDismiss()
                                }
                            }
                        }, kind = "text", compact = true)
                        Spacer(Modifier.width(8.dp))
                        PicuiButton("我已完成支付", { checkPaid() }, kind = "primary", compact = true, loading = checking)
                    }
                }
            }
        }
    }
}
