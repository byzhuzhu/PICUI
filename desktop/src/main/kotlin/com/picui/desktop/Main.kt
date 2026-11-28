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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import java.awt.Cursor
import androidx.compose.ui.window.rememberWindowState
import com.google.gson.JsonObject
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.request
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.launch
import java.awt.Desktop
import java.awt.Dimension
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import java.io.File
import java.net.URI
import java.net.URLDecoder
import javax.swing.JFileChooser

// ---------------------------------------------------------------------------
// 常量
// ---------------------------------------------------------------------------

const val SITE = "https://picui.cn"
const val BASE = "$SITE/app-api"
const val AUTH_PAGE = "$SITE/app-auth?platform=desktop"
const val LOCAL_AUTH_PORT = 58921
const val DESKTOP_VERSION_CODE = 25
const val DESKTOP_VERSION_NAME = "0.6.9"

val Brand = Color(0xFF0284C7)
val BrandLight = Color(0xFF38BDF8)
val OkGreen = Color(0xFF10B981)
val FailRed = Color(0xFFDC2626)
val WarnAmber = Color(0xFFF59E0B)

// ---------------------------------------------------------------------------
// 凭据
// ---------------------------------------------------------------------------

private fun tokenFile(): File {
    val base = System.getenv("APPDATA") ?: System.getProperty("user.home")
    return File(base, "PICUI").apply { mkdirs() }.resolve("token.txt")
}

fun readToken(): String? = runCatching {
    tokenFile().takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotEmpty() }
}.getOrNull()

fun writeToken(token: String) {
    runCatching { tokenFile().writeText(token) }
}

fun clearToken() {
    runCatching { tokenFile().delete() }
    DiskCache.clear()
}

/** 列表缓存：5 分钟 TTL，冷启动先展示缓存再静默刷新，避免一直转圈 */
object DiskCache {
    private const val TTL_MS = 5 * 60 * 1000L

    private fun dir(): File = File(Prefs.dataDir(), "cache").apply { mkdirs() }
    private fun file(key: String) = File(dir(), "$key.json")

    fun read(key: String): String? = runCatching {
        val f = file(key)
        if (!f.isFile) return null
        if (System.currentTimeMillis() - f.lastModified() > TTL_MS) return null
        f.readText()
    }.getOrNull()

    fun write(key: String, body: String) {
        runCatching { file(key).writeText(body) }
    }

    fun clear() {
        runCatching { dir().deleteRecursively() }
    }
}

// ---------------------------------------------------------------------------
// HTTP
// ---------------------------------------------------------------------------

private val http = HttpClient(CIO) {
    install(HttpTimeout) {
        connectTimeoutMillis = 15_000
        requestTimeoutMillis = 120_000
        socketTimeoutMillis = 120_000
    }
}

internal suspend fun apiGet(path: String, bearer: String? = null): Pair<Int, String> {
    val r: HttpResponse = http.get(BASE + path) {
        bearer?.let { header("Authorization", "Bearer $it") }
        header("Accept", "application/json")
    }
    return r.status.value to r.bodyAsText()
}

internal suspend fun apiSend(
    method: String,
    path: String,
    form: Map<String, String> = emptyMap(),
    bearer: String? = null,
): Pair<Int, String> {
    val body = form.entries.joinToString("&") { e ->
        "${e.key}=${java.net.URLEncoder.encode(e.value, "UTF-8")}"
    }
    val r: HttpResponse = http.request(BASE + path) {
        this.method = io.ktor.http.HttpMethod.parse(method)
        bearer?.let { header("Authorization", "Bearer $it") }
        header("Accept", "application/json")
        header("Content-Type", "application/x-www-form-urlencoded")
        if (form.isNotEmpty()) setBody(body)
    }
    return r.status.value to r.bodyAsText()
}

internal suspend fun apiPost(path: String, form: Map<String, String>, bearer: String? = null) =
    apiSend("POST", path, form, bearer)

internal suspend fun apiDelete(path: String, bearer: String?) = apiSend("DELETE", path, emptyMap(), bearer)

internal suspend fun apiPut(path: String, form: Map<String, String>, bearer: String?) =
    apiSend("PUT", path, form, bearer)

/** DELETE 带表单体（服务端用 $request->all() 取数组，键用 0/1/2…） */
internal suspend fun apiDeleteForm(path: String, form: Map<String, String>, bearer: String?) =
    apiSend("DELETE", path, form, bearer)

/** 取 JSON 路径上的字符串（最后一段允许是字符串字面量） */
fun jsonString(json: String, path: String): String? = runCatching {
    var el: com.google.gson.JsonElement = com.google.gson.JsonParser.parseString(json)
    for (seg in path.split('/')) {
        el = el.asJsonObject.get(seg) ?: return@runCatching null
    }
    if (el.isJsonNull) null else el.asString
}.getOrNull()

fun parseArray(json: String, path: String): List<JsonObject> = runCatching {
    var el: com.google.gson.JsonElement = com.google.gson.JsonParser.parseString(json)
    path.split('/').forEach { seg -> el = el.asJsonObject.get(seg) }
    el.asJsonArray.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
}.getOrDefault(emptyList())

fun stringArray(json: String, path: String): List<String> = runCatching {
    var el: com.google.gson.JsonElement = com.google.gson.JsonParser.parseString(json)
    path.split('/').forEach { seg -> el = el.asJsonObject.get(seg) }
    el.asJsonArray.mapNotNull { runCatching { it.asString }.getOrNull() }
}.getOrDefault(emptyList())

fun str(o: JsonObject, key: String, def: String = ""): String =
    runCatching { if (o.get(key) == null || o.get(key).isJsonNull) def else o.get(key).asString }.getOrDefault(def)

fun long(o: JsonObject, key: String, def: Long = 0L): Long =
    runCatching { if (o.get(key) == null || o.get(key).isJsonNull) def else o.get(key).asLong }.getOrDefault(def)

fun int(o: JsonObject, key: String, def: Int = 0): Int =
    runCatching { if (o.get(key) == null || o.get(key).isJsonNull) def else o.get(key).asInt }.getOrDefault(def)

// ---------------------------------------------------------------------------
// 数据
// ---------------------------------------------------------------------------

data class ImageRow(
    val key: String,
    val name: String,
    val size: String,
    val date: String,
    val url: String,
    val markdown: String,
    val html: String,
)

data class AlbumRow(val id: Long, val name: String, val intro: String, val imageNum: Int, val createdAt: String)
data class StrategyRow(val id: Int, val name: String)
data class ViolationRow(val id: Long, val desc: String, val ip: String, val appealedAt: String, val createdAt: String, val imageName: String)
data class ShareRow(val id: Long, val type: String, val url: String, val viewNum: Int, val createdAt: String)
data class TokenRow(val id: Long, val name: String, val lastUsed: String, val createdAt: String)
data class PriceTier(
    val index: Int,
    val name: String,
    val price: String,
    val duration: Long,
    val capacity: Long,
)

data class PlanRow(
    val id: Long,
    val type: String,
    val name: String,
    val intro: String,
    val badge: String,
    val price: String,
    val features: List<String> = emptyList(),
    val tiers: List<PriceTier> = emptyList(),
    val maxQuantity: Int = 1,
    val supportsQuantity: Boolean = false,
    val renewable: Boolean = false,
)
data class OrderRow(
    val id: Long, val tradeNo: String, val amount: String, val planName: String,
    val paid: Boolean, val canceled: Boolean, val createdAt: String,
)
data class SubscribeRow(val id: Long, val name: String, val membership: Boolean, val capacity: Long, val permanent: Boolean, val expiredAt: String)
data class TicketRow(val id: Long, val issueNo: String, val title: String, val level: Int, val status: Int, val createdAt: String)
data class ReplyRow(val id: Long, val userId: Long, val content: String, val createdAt: String)

data class Profile(
    val id: Long,
    val name: String,
    val email: String,
    val group: String,
    val groupId: Int,
    val avatar: String = "",
    val capacityKb: Long,
    val sizeKb: Long,
    val imageNum: Int,
)

class UploadItem(val name: String) {
    var status by mutableStateOf("等待中")
    var url by mutableStateOf<String?>(null)
    var failed by mutableStateOf(false)
}

internal fun humanSize(kb: Long): String = when {
    kb >= 1024 * 1024 -> String.format("%.2f GB", kb / 1024.0 / 1024.0)
    kb >= 1024 -> String.format("%.2f MB", kb / 1024.0)
    else -> "$kb KB"
}

fun parseImages(json: String): List<ImageRow> = runCatching {
    parseArray(json, "data/data").map { o ->
        val links = o.getAsJsonObject("links")
        ImageRow(
            key = str(o, "key"),
            name = str(o, "origin_name", "未命名"),
            size = humanSize(long(o, "size")),
            date = str(o, "human_date"),
            url = links?.let { str(it, "url") } ?: "",
            markdown = links?.let { str(it, "markdown") } ?: "",
            html = links?.let { str(it, "html") } ?: "",
        )
    }
}.getOrDefault(emptyList())

fun pageMeta(json: String): Pair<Int, Int> = runCatching {
    val d = com.google.gson.JsonParser.parseString(json).asJsonObject.getAsJsonObject("data")
    int(d, "current_page", 1) to int(d, "last_page", 1)
}.getOrDefault(1 to 1)

fun parseAlbums(json: String): List<AlbumRow> = parseArray(json, "data/data").map {
    AlbumRow(long(it, "id"), str(it, "name", "未命名相册"), str(it, "intro"), int(it, "image_num"), str(it, "created_at"))
}

fun parseStrategies(json: String): List<StrategyRow> = parseArray(json, "data/strategies").map {
    StrategyRow(int(it, "id"), str(it, "name"))
}

fun parseViolations(json: String): List<ViolationRow> = parseArray(json, "data/data").map {
    ViolationRow(
        long(it, "id"), str(it, "desc"), str(it, "uploaded_ip"),
        str(it, "appealed_at"), str(it, "created_at"), str(it, "image_name"),
    )
}

fun parseShares(json: String): List<ShareRow> = parseArray(json, "data/data").map {
    ShareRow(long(it, "id"), str(it, "type"), str(it, "url"), int(it, "view_num"), str(it, "created_at"))
}

fun parseTokens(json: String): List<TokenRow> = parseArray(json, "data/data").map {
    TokenRow(long(it, "id"), str(it, "name"), str(it, "last_used_at", "从未使用"), str(it, "created_at"))
}

fun parsePlans(json: String): List<PlanRow> = parseArray(json, "data").map { p ->
    val tiers = runCatching {
        p.getAsJsonArray("prices")?.mapIndexed { idx, el ->
            val o = el.asJsonObject
            PriceTier(
                index = idx,
                name = str(o, "name", "默认"),
                price = str(o, "price", "0.00"),
                duration = runCatching { o.get("duration").asLong }.getOrDefault(0L),
                capacity = runCatching { o.get("capacity").asLong }.getOrDefault(0L),
            )
        } ?: emptyList()
    }.getOrDefault(emptyList())
    val features = runCatching {
        p.getAsJsonArray("features")?.mapNotNull { it.takeIf { e -> !e.isJsonNull }?.asString } ?: emptyList()
    }.getOrDefault(emptyList())
    PlanRow(
        id = long(p, "id"),
        type = str(p, "type"),
        name = str(p, "name"),
        intro = str(p, "intro"),
        badge = str(p, "badge"),
        price = tiers.firstOrNull()?.price ?: "",
        features = features,
        tiers = tiers,
        maxQuantity = int(p, "max_quantity", 1).coerceAtLeast(1),
        supportsQuantity = runCatching { p.get("supports_quantity").asBoolean }.getOrDefault(false),
        renewable = runCatching { p.get("renewable").asBoolean }.getOrDefault(false),
    )
}

fun parseOrders(json: String): List<OrderRow> = parseArray(json, "data/data").map { o ->
    val snap = o.getAsJsonObject("snapshot")
    OrderRow(
        id = long(o, "id"),
        tradeNo = str(o, "trade_no"),
        amount = str(o, "amount", "0.00"),
        planName = snap?.let { str(it, "name") } ?: "订单",
        paid = str(o, "paid_at").isNotBlank(),
        canceled = str(o, "canceled_at").isNotBlank(),
        createdAt = str(o, "created_at"),
    )
}

fun parseSubscribes(json: String): List<SubscribeRow> = parseArray(json, "data/subscribes").map {
    SubscribeRow(
        id = long(it, "id"),
        name = str(it, "name", "套餐"),
        membership = runCatching { it.get("is_membership").asBoolean }.getOrDefault(false),
        capacity = long(it, "capacity"),
        permanent = runCatching { it.get("permanent").asBoolean }.getOrDefault(false),
        expiredAt = str(it, "expired_at"),
    )
}

fun parseTickets(json: String): List<TicketRow> = parseArray(json, "data/data").map {
    TicketRow(long(it, "id"), str(it, "issue_no"), str(it, "title"), int(it, "level"), int(it, "status"), str(it, "created_at"))
}

fun parseReplies(json: String): List<ReplyRow> = parseArray(json, "data/replies").map {
    ReplyRow(long(it, "id"), long(it, "user_id"), str(it, "content"), str(it, "created_at"))
}

fun parseProfile(json: String): Profile? = runCatching {
    val d = com.google.gson.JsonParser.parseString(json).asJsonObject.getAsJsonObject("data")
    Profile(
        id = long(d, "id"),
        name = str(d, "name", "-"),
        email = str(d, "email", "-"),
        group = str(d, "group_name", "普通用户"),
        groupId = int(d, "group_id", 0),
        avatar = str(d, "avatar", ""),
        capacityKb = long(d, "capacity"),
        sizeKb = long(d, "size"),
        imageNum = int(d, "image_num"),
    )
}.getOrNull()

// ---------------------------------------------------------------------------
// 图标 / 托盘
// ---------------------------------------------------------------------------

fun pickImageFiles(multi: Boolean, title: String): List<java.io.File> {
    // 2026-11-25：改用系统原生文件对话框（JFileChooser 是 Java 老式 UI）
    val dlg = java.awt.FileDialog(null as java.awt.Frame?, title, java.awt.FileDialog.LOAD)
    dlg.isMultipleMode = multi
    dlg.setFilenameFilter { _, name ->
        name.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
    }
    dlg.isVisible = true
    return dlg.files?.toList().orEmpty()
}


fun brandImage(size: Int): BufferedImage {
    // 2026-11-25：优先加载新品牌 logo（resources/brand.png），缺失时回退到旧的手绘兜底
    object : Any() {}.javaClass.getResourceAsStream("/brand.png")?.let { res ->
        val raw = ImageIO.read(res)
        val out = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g2 = out.createGraphics()
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        val pad2 = size * 0.08f
        val side2 = (size - pad2 * 2).toInt()
        g2.drawImage(raw, pad2.toInt(), pad2.toInt(), side2, side2, null)
        g2.dispose()
        res.close()
        return out
    }

    val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)

    val pad = size * 0.05f
    val side = size - pad * 2
    val arc = side * 0.28f
    g.paint = GradientPaint(
        0f, pad, java.awt.Color(0x02, 0x84, 0xC7),
        0f, size - pad, java.awt.Color(0x38, 0xBD, 0xF8),
    )
    g.fillRoundRect(pad.toInt(), pad.toInt(), side.toInt(), side.toInt(), arc.toInt(), arc.toInt())

    val pts = listOf(
        0.560 to 0.070, 0.300 to 0.520, 0.470 to 0.520,
        0.420 to 0.930, 0.700 to 0.435, 0.520 to 0.435,
    )
    val path = Path2D.Float()
    pts.forEachIndexed { i, p ->
        val px = (p.first * size).toFloat()
        val py = (p.second * size).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.closePath()
    g.color = java.awt.Color.WHITE
    g.fill(path)

    g.dispose()
    return img
}

/** 生成支付二维码位图（zxing），失败返回 null */
fun qrImage(text: String, size: Int = 260): BufferedImage? = runCatching {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val img = BufferedImage(matrix.width, matrix.height, BufferedImage.TYPE_INT_RGB)
    for (x in 0 until matrix.width) {
        for (y in 0 until matrix.height) {
            img.setRGB(x, y, if (matrix.get(x, y)) 0x0F1B26 else 0xFFFFFF)
        }
    }
    img
}.getOrNull()

object AuthCallback {
    var onCode: ((String) -> Unit)? = null
}

fun startLocalAuthServer() {
    runCatching {
        val server = com.sun.net.httpserver.HttpServer.create(
            java.net.InetSocketAddress("127.0.0.1", LOCAL_AUTH_PORT), 0,
        )
        server.createContext("/auth") { ex ->
            val code = ex.requestURI.query
                ?.split('&')
                ?.map { it.split('=', limit = 2) }
                ?.firstOrNull { it[0] == "code" }
                ?.getOrNull(1)
                ?.let { URLDecoder.decode(it, "UTF-8") }
            val hasCode = !code.isNullOrBlank()
            if (hasCode) AuthCallback.onCode?.invoke(code!!)
            val html = if (hasCode) {
                "<!doctype html><meta charset=\"utf-8\"><body style=\"margin:0;height:100vh;display:flex;align-items:center;justify-content:center;background:#070b11;color:#e9f0f8;font-family:system-ui,sans-serif\">" +
                    "<div style=\"text-align:center\"><h2 style=\"font-size:18px\">已发送到客户端</h2><p style=\"color:#8b9db1;font-size:13px\">可以关闭此页面</p></div></body>"
            } else {
                "<!doctype html><meta charset=\"utf-8\"><body style=\"margin:0;height:100vh;display:flex;align-items:center;justify-content:center;background:#070b11;color:#e9f0f8;font-family:system-ui,sans-serif\">" +
                    "<div style=\"text-align:center\"><h2 style=\"font-size:18px\">缺少授权码</h2></div></body>"
            }
            val bytes = html.toByteArray()
            ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
            ex.responseHeaders.add("Access-Control-Allow-Origin", "*")
            ex.responseHeaders.add("Access-Control-Allow-Private-Network", "true")
            ex.responseHeaders.add("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
            ex.responseHeaders.add("Access-Control-Allow-Headers", "*")
            if (ex.requestMethod.equals("OPTIONS", true)) {
                ex.sendResponseHeaders(204, -1)
                ex.close()
                return@createContext
            }
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.executor = null
        server.start()
    }
    registerProtocolHandler()
}

private fun registerProtocolHandler() {
    runCatching {
        val exe = System.getProperty("jpackage.app-path")
            ?: ProcessHandle.current().info().command().orElse(null)
            ?: return@runCatching
        val sep = java.io.File.separator
        val key = "HKCU${sep}Software${sep}Classes${sep}picui"
        val cmd = "$key${sep}shell${sep}open${sep}command"
        listOf(
            listOf("reg", "add", key, "/ve", "URL:picui Protocol", "/f"),
            listOf("reg", "add", key, "/v", "DefaultIcon", "/d", "\"$exe\",0", "/f"),
            listOf("reg", "add", "$key${sep}shell", "/ve", "open", "/f"),
            listOf("reg", "add", cmd, "/ve", "\"$exe\" \"%1\"", "/f"),
        ).forEach { ProcessBuilder(it).redirectErrorStream(true).start().waitFor() }
    }
}

fun codeFromArgs(args: Array<out String>): String? =
    args.firstOrNull { it.startsWith("picui://auth") }
        ?.substringAfter('?', "")
        ?.split('&')
        ?.map { it.split('=', limit = 2) }
        ?.firstOrNull { it[0] == "code" }
        ?.getOrNull(1)
        ?.let { URLDecoder.decode(it, "UTF-8") }

/** 窗口拖放文件回调（AWT DropTarget 触发） */
object DropHolder {
    var onFiles: ((List<File>) -> Unit)? = null
}

object TrayHolder {
    var cleanup: (() -> Unit)? = null
    var icon: TrayIcon? = null
}

fun exitApp() {
    TrayHolder.cleanup?.invoke()
    kotlin.system.exitProcess(0)
}

// ---------------------------------------------------------------------------
// 应用
// ---------------------------------------------------------------------------

fun main(vararg args: String) = application {
    startLocalAuthServer()

    var windowVisible by remember { mutableStateOf(true) }
    var logged by remember { mutableStateOf(readToken() != null) }
    var page by remember { mutableStateOf(System.getenv("PICUI_DEBUG_PAGE") ?: "upload") }

    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var autoFilled by remember { mutableStateOf(false) }

    val uploads = remember { mutableStateListOf<UploadItem>() }
    var profile by remember { mutableStateOf<Profile?>(null) }

    val images = remember { mutableStateListOf<ImageRow>() }
    var imagesPage by remember { mutableStateOf(1) }
    var imagesLast by remember { mutableStateOf(1) }
    var imagesLoading by remember { mutableStateOf(false) }

    // 启动动画：真实进度 + 当前拉取项（2026-11-27）
    var booting by remember { mutableStateOf(true) }
    var bootProgress by remember { mutableStateOf(0f) }
    var bootLabel by remember { mutableStateOf("正在启动…") }
    var imagesError by remember { mutableStateOf<String?>(null) }
    var keyword by remember { mutableStateOf("") }

    val albums = remember { mutableStateListOf<AlbumRow>() }
    val violations = remember { mutableStateListOf<ViolationRow>() }
    var strategies by remember { mutableStateOf(listOf<StrategyRow>()) }

    // 上传选项
    var upAlbumId by remember { mutableStateOf<Long?>(null) }
    var upPermission by remember { mutableStateOf(0) }
    var upStrategyId by remember { mutableStateOf<Int?>(null) }

    // 分享对话框参数
    var shareKeys by remember { mutableStateOf(listOf<String>()) }
    var coverAlbumId by remember { mutableStateOf<Long?>(null) }
    var appealViolationId by remember { mutableStateOf<Long?>(null) }
    var renameAlbumId by remember { mutableStateOf<Long?>(null) }
    val shares = remember { mutableStateListOf<ShareRow>() }
    val tokens = remember { mutableStateListOf<TokenRow>() }
    val plans = remember { mutableStateListOf<PlanRow>() }
    val orders = remember { mutableStateListOf<OrderRow>() }
    val subs = remember { mutableStateListOf<SubscribeRow>() }
    val tickets = remember { mutableStateListOf<TicketRow>() }

    var listRefresh by remember { mutableStateOf(0) }
    var listLoading by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf<String?>(null) }

    // 工单会话
    var openTicket by remember { mutableStateOf<TicketRow?>(null) }
    val replies = remember { mutableStateListOf<ReplyRow>() }
    var replyLoading by remember { mutableStateOf(false) }

    var update by remember { mutableStateOf(UpdateState()) }
    var installPrompt by remember { mutableStateOf(false) }

    // 客户端内购买 / 收银台 / 设置
    var purchasePlan by remember { mutableStateOf<PlanRow?>(null) }
    var payTarget by remember { mutableStateOf<PayTarget?>(null) }
    var previewUrl by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<ToastData?>(null) }
    var prefs by remember { mutableStateOf(Prefs.load()) }

    fun showToast(text: String, ok: Boolean = true) {
        toast = ToastData(text, ok)
    }

    // 图库等子组件通过 ToastBus 弹提示
    LaunchedEffect(ToastBus.message) {
        ToastBus.message?.let { m ->
            toast = ToastData(m, true)
            ToastBus.message = null
        }
    }

    fun notifyTray(title: String, text: String) {
        runCatching {
            TrayHolder.icon?.displayMessage(title, text, java.awt.TrayIcon.MessageType.INFO)
        }
    }

    // 对话框
    var dialog by remember { mutableStateOf<String?>(null) }   // album / ticket / token / redeem
    var dialogInput by remember { mutableStateOf("") }
    var dialogInput2 by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()

    fun applyLogin(token: String) {
        writeToken(token)
        logged = true
        msg = null
        autoFilled = false
        busy = false
        // 使用本机保存的上传默认值
        upPermission = prefs.defaultPermission
        upAlbumId = prefs.defaultAlbumId
        upStrategyId = prefs.defaultStrategyId
    }

    fun downloadUpdate() {
        val sources = (update.sources + listOfNotNull(update.downloadUrl)).filter { it.isNotBlank() }.distinct()
        if (sources.isEmpty()) return
        update = update.copy(downloading = true, progress = 0f, error = null)
        scope.launch(Dispatchers.IO) {
            val target = File(Prefs.dataDir(), "PICUI-$DESKTOP_VERSION_NAME-update.exe")
            var lastError: String? = null
            for ((idx, url) in sources.withIndex()) {
                val part = File(target.absolutePath + ".part")
                runCatching {
                    part.delete()
                    val conn = java.net.URI(url).toURL().openConnection() as java.net.HttpURLConnection
                    conn.connectTimeout = 8000
                    conn.readTimeout = 30000
                    conn.instanceFollowRedirects = true
                    val total = conn.contentLengthLong
                    conn.inputStream.use { input ->
                        part.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var read: Int
                            var done = 0L
                            while (input.read(buf).also { read = it } >= 0) {
                                out.write(buf, 0, read)
                                done += read
                                if (total > 0) {
                                    update = update.copy(progress = (done.toFloat() / total).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                    if (part.length() < 1024 * 1024) throw IllegalStateException("安装包不完整")
                    target.delete()
                    if (!part.renameTo(target)) throw IllegalStateException("安装包写入失败")
                }.onSuccess {
                    update = update.copy(downloading = false, progress = 1f, downloadedFile = target.absolutePath)
                    showToast("安装包已下载完成")
                    installPrompt = true
                    return@launch
                }.onFailure { e ->
                    lastError = e.message ?: "未知错误"
                    part.delete()
                    update = update.copy(progress = 0f)
                    if (idx < sources.lastIndex) showToast("当前通道不可用，切换下一个…", false)
                }
            }
            update = update.copy(downloading = false, error = "下载失败：${lastError ?: "所有通道不可用"}")
            showToast("下载失败：${lastError ?: "所有通道不可用"}", false)
        }
    }

    fun checkUpdate(silent: Boolean = false) {
        if (update.checking) return
        update = update.copy(checking = true, error = null)
        scope.launch(Dispatchers.IO) {
            val result = runCatching {
                val (_, body) = apiGet("/desktop-version.json")
                val code = jsonString(body, "data/versionCode")?.toIntOrNull() ?: 0
                val name = jsonString(body, "data/versionName") ?: ""
                val changelog = jsonString(body, "data/changelog") ?: ""
                val url = jsonString(body, "data/downloadUrl")
                val urls = (stringArray(body, "data/downloadUrls") + stringArray(body, "data/download_urls"))
                    .filter { it.isNotBlank() }
                    .distinct()
                if (code > DESKTOP_VERSION_CODE) {
                    val force = body.contains("\"forceUpdate\":true") || body.contains("\"forceUpdate\": true")
                    update = UpdateState(
                        latestName = name, latestCode = code, changelog = changelog, downloadUrl = url,
                        force = force,
                        sources = (urls + listOfNotNull(url)).distinct(),
                    )
                    notifyTray("PICUI 有新版本", "正在后台自动下载 v$name…")
                    downloadUpdate()
                } else {
                    // 2026-11-25：已是最新版本时保持完全静默，不再弹 toast 打扰
                    update = UpdateState(upToDate = true)
                }
            }
            result.onFailure {
                update = UpdateState(error = it.message ?: "网络不可用")
                if (!silent) showToast("检查更新失败：网络不可用", false)
            }
        }
    }

    fun installUpdate() {
        val file = update.downloadedFile ?: return
        runCatching {
            ProcessBuilder(file).start()
            update = update.copy(installLaunched = true)
            showToast("安装程序已启动，稍后将自动退出")
            kotlinx.coroutines.GlobalScope.launch {
                kotlinx.coroutines.delay(1200)
                exitApp()
            }
        }.onFailure { showToast("启动安装程序失败：${it.message}", false) }
    }

    fun doExchange(code: String) {
        if (busy) return
        busy = true
        scope.launch {
            val (status, body) = apiPost("/auth/exchange", mapOf("code" to code))
            val tk = jsonString(body, "data/token")
            if (status == 200 && tk != null) applyLogin(tk)
            else {
                msg = jsonString(body, "message") ?: "授权失败（HTTP $status）"
                busy = false
            }
        }
    }

    DisposableEffect(Unit) {
        AuthCallback.onCode = { code ->
            autoFilled = true
            doExchange(code)
        }
        onDispose { AuthCallback.onCode = null }
    }
    LaunchedEffect(Unit) {
        // 未登录（含卸载后重装）时清掉上一账号的本地缓存
        if (readToken() == null) DiskCache.clear()
        // 本机偏好：上传默认值 + 自动检查更新
        upPermission = prefs.defaultPermission
        upAlbumId = prefs.defaultAlbumId
        upStrategyId = prefs.defaultStrategyId
        if (prefs.autoCheckUpdate && readToken() != null) checkUpdate(true)
    }
    LaunchedEffect(Unit) {
        codeFromArgs(args)?.let { code ->
            autoFilled = true
            doExchange(code)
        }
    }

    fun loadProfile() {
        scope.launch(Dispatchers.IO) {
            val token = readToken() ?: return@launch
            val (status, body) = runCatching { apiGet("/profile", token) }.getOrElse { return@launch }
            if (status == 401) {
                // 令牌失效：回到登录页，避免界面停留在空数据状态
                clearToken()
                logged = false
                profile = null
                return@launch
            }
            parseProfile(body)?.let { profile = it }
        }
    }

    fun loadImages(reset: Boolean = true) {
        if (imagesLoading) return
        imagesLoading = true
        imagesError = null
        val next = if (reset) 1 else imagesPage + 1
        scope.launch(Dispatchers.IO) {
            val token = readToken()
            if (token == null) {
                imagesError = "登录已失效"
                imagesLoading = false
                return@launch
            }
            val q = buildString {
                append("/images?page=").append(next)
                if (keyword.isNotBlank()) append("&keyword=").append(java.net.URLEncoder.encode(keyword, "UTF-8"))
            }
            val (status, body) = runCatching { apiGet(q, token) }.getOrElse {
                imagesError = "加载失败：网络不可用"
                imagesLoading = false
                return@launch
            }
            if (status == 200) {
                val list = parseImages(body)
                val (cur, last) = pageMeta(body)
                imagesPage = cur
                imagesLast = last
                if (reset) images.clear()
                images.addAll(list)
            } else {
                imagesError = jsonString(body, "message") ?: "加载失败（HTTP $status）"
            }
            imagesLoading = false
        }
    }

    fun applyList(kind: String, body: String) {
        when (kind) {
            "albums" -> { albums.clear(); albums.addAll(parseAlbums(body)) }
            "shares" -> { shares.clear(); shares.addAll(parseShares(body)) }
            "tokens" -> { tokens.clear(); tokens.addAll(parseTokens(body)) }
            "plans" -> { plans.clear(); plans.addAll(parsePlans(body)) }
            "orders" -> { orders.clear(); orders.addAll(parseOrders(body)) }
            "subs" -> { subs.clear(); subs.addAll(parseSubscribes(body)) }
            "tickets" -> { tickets.clear(); tickets.addAll(parseTickets(body)) }
            "violations" -> { violations.clear(); violations.addAll(parseViolations(body)) }
        }
    }

    fun loadList(kind: String, force: Boolean = false) {
        val cached = if (force) null else DiskCache.read(kind)
        if (cached != null) {
            applyList(kind, cached)
            listLoading = false
        } else {
            listLoading = true
        }
        listError = null
        scope.launch(Dispatchers.IO) {
            val token = readToken() ?: return@launch
            val path = when (kind) {
                "albums" -> "/my/albums"
                "shares" -> "/my/shares"
                "tokens" -> "/my/tokens"
                "plans" -> "/my/plans"
                "orders" -> "/my/orders"
                "subs" -> "/my/subscribes"
                "tickets" -> "/my/tickets"
                "violations" -> "/violations"
                else -> return@launch
            }
            runCatching { apiGet(path, token) }.onSuccess { (status, body) ->
                if (status == 200) {
                    applyList(kind, body)
                    DiskCache.write(kind, body)
                } else {
                    listError = jsonString(body, "message") ?: "加载失败（HTTP $status）"
                }
            }.onFailure {
                listError = "加载失败：网络不可用或服务异常"
            }
            listLoading = false
        }
    }

    fun openTicketDetail(t: TicketRow) {
        openTicket = t
        replyLoading = true
        scope.launch(Dispatchers.IO) {
            val token = readToken() ?: return@launch
            val (_, b) = apiGet("/my/tickets/${t.issueNo}", token)
            replies.clear()
            replies.addAll(parseReplies(b))
            replyLoading = false
        }
    }

    fun startUpload(files: List<File>) {
        val picked = files.filter { it.isFile }
        if (picked.isEmpty()) return
        page = "upload"
        val items = picked.map { UploadItem(it.name).also { u -> uploads.add(u) } }
        scope.launch(Dispatchers.IO) {
            val token = readToken()
            val autoCopied = java.util.concurrent.atomic.AtomicBoolean(false)
            val sem = kotlinx.coroutines.sync.Semaphore(3)
            kotlinx.coroutines.coroutineScope {
            picked.forEachIndexed { idx, f ->
              launch {
                sem.withPermit {
                val item = items[idx]
                item.status = "上传中…"
                runCatching {
                    val resp = http.post(BASE + "/upload") {
                        if (token != null) header("Authorization", "Bearer $token")
                        header("Accept", "application/json")
                        setBody(MultiPartFormDataContent(formData {
                            append("file", f.readBytes(), io.ktor.http.Headers.build {
                                append(HttpHeaders.ContentDisposition, "form-data; name=\"file\"; filename=\"${f.name}\"")
                            })
                            append("permission", upPermission.toString())
                            upAlbumId?.let { append("album_id", it.toString()) }
                            upStrategyId?.let { append("strategy_id", it.toString()) }
                        }))
                    }
                    val body = resp.bodyAsText()
                    val url = jsonString(body, "data/links/url")
                    if (resp.status.value == 200 && url != null) {
                        item.status = "已完成"
                        item.url = url
                        if (prefs.autoCopy && autoCopied.compareAndSet(false, true)) {
                            copyToClipboard(url)
                        }
                    } else {
                        item.status = jsonString(body, "message") ?: "失败（HTTP ${resp.status.value}）"
                        item.failed = true
                    }
                }.onFailure {
                    item.status = "失败：${it.message}"
                    item.failed = true
                }
                }
              }
            }
            }
            val done = items.count { it.status == "已完成" }
            val failed = items.count { it.failed }
            if (prefs.notifyUpload && done + failed > 0) {
                notifyTray("上传完成", "成功 $done 张" + (if (failed > 0) "，失败 $failed 张" else ""))
            }
        }
    }

    // 拖拽进来的文件
    DisposableEffect(Unit) {
        DropHolder.onFiles = { files -> startUpload(files) }
        onDispose { DropHolder.onFiles = null }
    }

    // 冷启动：按真实请求推进进度，完成后淡出启动页
    LaunchedEffect(Unit) {
        delay(320)
        bootLabel = "检查登录状态…"
        bootProgress = 0.08f
        val token = readToken()
        if (token == null) {
            bootProgress = 1f
            bootLabel = "准备登录…"
            delay(280)
            booting = false
            return@LaunchedEffect
        }
        try {
            bootProgress = 0.16f
            val (ps, pb) = runCatching { apiGet("/profile", token) }.getOrElse { (0 to "") }
            if (ps == 200) {
                parseProfile(pb)?.let { profile = it; logged = true }
            } else if (ps == 401) {
                clearToken()
            }

            bootProgress = 0.34f
            bootLabel = "拉取线路与相册…"
            kotlinx.coroutines.coroutineScope {
                launch {
                    runCatching { apiGet("/strategies", token) }.getOrNull()?.let { (st, bd) ->
                        if (st == 200) strategies = parseStrategies(bd)
                    }
                }
                launch {
                    runCatching { apiGet("/my/albums", token) }.getOrNull()?.let { (st, bd) ->
                        if (st == 200) { albums.clear(); albums.addAll(parseAlbums(bd)) }
                    }
                }
                launch {
                    runCatching { apiGet("/my/plans", token) }.getOrNull()?.let { (st, bd) ->
                        if (st == 200) { plans.clear(); plans.addAll(parsePlans(bd)) }
                    }
                }
            }

            bootProgress = 0.58f
            bootLabel = "线路 ${strategies.size} 条 · 相册 ${albums.size} 个，加载图库…"
            runCatching { apiGet("/images?page=1", token) }.getOrNull()?.let { (st, bd) ->
                if (st == 200) { images.clear(); images.addAll(parseImages(bd)) }
            }

            bootProgress = 0.78f
            bootLabel = "图库 ${images.size} 张，同步账户…"
            runCatching { apiGet("/my/subscribes", token) }.getOrNull()?.let { (st, bd) ->
                if (st == 200) { subs.clear(); subs.addAll(parseSubscribes(bd)) }
            }
            bootProgress = 0.92f
        } catch (_: Throwable) {
            // 网络异常也放行，页面会各自提示
        } finally {
            bootLabel = if (images.isNotEmpty()) "准备就绪 · 图库 ${images.size} 张" else "准备就绪"
            bootProgress = 1f
            delay(240)
            booting = false
        }
    }

    LaunchedEffect(logged) { if (logged && !booting) loadProfile() }
    LaunchedEffect(page, listRefresh) {
        if (!logged || booting) return@LaunchedEffect
        when (page) {
            "upload" -> {
                if (strategies.isEmpty()) {
                    scope.launch(Dispatchers.IO) {
                        val token = readToken() ?: return@launch
                        val (s, b) = apiGet("/strategies", token)
                        if (s == 200) strategies = parseStrategies(b)
                    }
                }
                if (albums.isEmpty()) loadList("albums")
            }
            "violations" -> loadList("violations")
            "gallery" -> if (images.isEmpty()) loadImages()
            "albums" -> loadList("albums")
            "shares" -> loadList("shares")
            "plans" -> loadList("plans")
            "orders" -> loadList("orders")
            "tickets" -> loadList("tickets")
            "account" -> { loadList("subs"); loadList("tokens") }
        }
    }
    // 调试：PICUI_DEBUG_BUY=1 时自动弹出购买弹窗（仅用于开发自测）
    LaunchedEffect(page, plans.size) {
        if (System.getenv("PICUI_DEBUG_BUY") == "1" && page == "plans" && plans.isNotEmpty() && purchasePlan == null) {
            purchasePlan = plans.first()
        }
    }
    // 调试：PICUI_DEBUG_PAY=<orderId> 直接打开收银台（仅用于开发自测）
    LaunchedEffect(Unit) {
        val debugPay = System.getenv("PICUI_DEBUG_PAY")?.toLongOrNull()
        if (debugPay != null && payTarget == null) {
            payTarget = PayTarget(debugPay, "0.00", "测试订单")
        }
    }

    if (SystemTray.isSupported()) remember(Unit) {
        runCatching {
            val popup = java.awt.PopupMenu().apply {
                add(java.awt.MenuItem("显示主窗口").apply { addActionListener { windowVisible = true } })
                addSeparator()
                add(java.awt.MenuItem("退出").apply { addActionListener { exitApp() } })
            }
            val tray = SystemTray.getSystemTray()
            val icon = TrayIcon(brandImage(64), "PICUI 桌面端", popup)
            icon.isImageAutoSize = true
            icon.addActionListener { windowVisible = true }
            tray.add(icon)
            TrayHolder.icon = icon
            TrayHolder.cleanup = { tray.remove(icon) }
        }
    }

    Window(
        onCloseRequest = {
            if (prefs.closeToTray) windowVisible = false else exitApp()
        },
        visible = windowVisible,
        undecorated = true,
        title = "PICUI",
        icon = remember { BitmapPainter(brandImage(128).toComposeImageBitmap()) },
        state = rememberWindowState(
            position = WindowPosition(Alignment.Center),
            width = minOf(1180f, (java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                .defaultScreenDevice.defaultConfiguration.bounds.width - 80f)).coerceAtLeast(960f).dp,
            height = minOf(780f, (java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                .defaultScreenDevice.defaultConfiguration.bounds.height - 80f)).coerceAtLeast(600f).dp,
        ),
    ) {
        window.minimumSize = Dimension(920, 600)

        // 拖拽文件到窗口即上传
        val awtWindow = window
        LaunchedEffect(Unit) {
            runCatching {
                awtWindow.dropTarget = object : java.awt.dnd.DropTarget() {
                    override fun drop(e: java.awt.dnd.DropTargetDropEvent) {
                        runCatching {
                            e.acceptDrop(java.awt.dnd.DnDConstants.ACTION_COPY)
                            val tr = e.transferable
                            if (tr.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor)) {
                                @Suppress("UNCHECKED_CAST")
                                val list = tr.getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor) as List<File>
                                val imagesOnly = list.filter {
                                    it.isFile && it.extension.lowercase() in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
                                }
                                if (imagesOnly.isNotEmpty()) DropHolder.onFiles?.invoke(imagesOnly)
                            }
                            e.dropComplete(true)
                        }.onFailure { runCatching { e.dropComplete(false) } }
                    }
                }
            }
        }
        PicuiTheme(dark = prefs.dark) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
              Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    DesktopTitleBar(
                        onMinimize = {
                            window.extendedState = window.extendedState or java.awt.Frame.ICONIFIED
                        },
                        onToggleMax = {
                            window.extendedState =
                                if ((window.extendedState and java.awt.Frame.MAXIMIZED_BOTH) != 0)
                                    java.awt.Frame.NORMAL
                                else
                                    java.awt.Frame.MAXIMIZED_BOTH
                        },
                        onClose = { if (prefs.closeToTray) windowVisible = false else exitApp() },
                    )
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                if (!logged) {
                    LoginScreen(
                        busy = busy,
                        msg = msg,
                        autoFilled = autoFilled,
                        onPasswordLogin = { account, password ->
                            if (!busy) {
                                busy = true
                                msg = null
                                scope.launch {
                                    val (status, body) = apiPost(
                                        "/auth/login",
                                        mapOf("username" to account, "account" to account, "password" to password),
                                    )
                                    val tk = jsonString(body, "data/token")
                                    if (status == 200 && tk != null) applyLogin(tk)
                                    else {
                                        msg = jsonString(body, "message") ?: "登录失败（HTTP $status）"
                                        busy = false
                                    }
                                }
                            }
                        },
                        onOpenBrowser = {
                            val authState = java.util.UUID.randomUUID().toString().replace("-", "")
                            val opened = runCatching {
                                Desktop.getDesktop().browse(URI("$SITE/app-auth?platform=desktop&state=$authState"))
                            }
                            if (opened.isFailure) {
                                msg = "无法打开浏览器：${opened.exceptionOrNull()?.message}"
                            } else {
                                msg = null
                                busy = true
                                scope.launch {
                                    val deadline = System.currentTimeMillis() + 5 * 60 * 1000
                                    while (System.currentTimeMillis() < deadline) {
                                        delay(1500)
                                        val (status, body) = apiGet("/auth/poll?state=$authState")
                                        val tk = jsonString(body, "data/token")
                                        if (status == 200 && tk != null) {
                                            applyLogin(tk)
                                            return@launch
                                        }
                                        val code = jsonString(body, "code")
                                        if (status != 200 || (code != null && code != "0" && code != "2")) {
                                            msg = jsonString(body, "message") ?: "授权失败（HTTP $status）"
                                            break
                                        }
                                    }
                                    if (!logged) {
                                        busy = false
                                        if (msg == null) msg = "授权超时，请重新打开浏览器授权"
                                    }
                                }
                            }
                        },
                        onManualCode = { code -> doExchange(code) },
                    )
                } else {
                    MainShell(
                        page = page,
                        onPage = { page = it },
                        profile = profile,
                        uploads = uploads,
                        images = images,
                        imagesLoading = imagesLoading,
                        imagesError = imagesError,
                        imagesLast = imagesLast,
                        keyword = keyword,
                        onKeyword = { keyword = it; loadImages() },
                        albums = albums,
                        shares = shares,
                        plans = plans,
                        orders = orders,
                        subs = subs,
                        tokens = tokens,
                        tickets = tickets,
                        violations = violations,
                        onDeleteViolation = { id ->
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val (s2, b2) = apiDelete("/violations/" + id, token)
                                if (s2 == 200) loadList("violations")
                                else listError = jsonString(b2, "message") ?: "删除失败"
                            }
                        },
                        onPayOrder = { o -> payTarget = PayTarget(o.id, o.amount, o.planName, o.tradeNo) },
                        listLoading = listLoading,
                        listError = listError,
                        openTicket = openTicket,
                        replies = replies,
                        replyLoading = replyLoading,
                        checking = update.checking,
                        strategies = strategies,
                        albumsForUpload = albums,
                        upAlbumId = upAlbumId,
                        upPermission = upPermission,
                        upStrategyId = upStrategyId,
                        onAlbum = { upAlbumId = it },
                        onPermission = { upPermission = it },
                        onStrategy = { upStrategyId = it },
                        onPickFiles = {
                            val picked = pickImageFiles(true, "选择要上传的图片")
                            if (picked.isNotEmpty()) startUpload(picked)
                        },
                        onCopyAllUploads = {
                            val links = uploads.mapNotNull { it.url }
                            if (links.isEmpty()) {
                                showToast("还没有成功的链接", false)
                            } else {
                                copyToClipboard(links.joinToString("\n"))
                                showToast("已复制 ${links.size} 条链接（按上传顺序）")
                            }
                        },
                        onExportUploads = { fmt ->
                            val done = uploads.filter { it.url != null }
                            if (done.isEmpty()) {
                                showToast("还没有成功的链接", false)
                            } else {
                                val ts = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.getDefault())
                                    .format(java.util.Date())
                                val text = if (fmt == "csv") {
                                    buildString {
                                        append("序号,文件名,直链\n")
                                        done.forEachIndexed { i, u ->
                                            append(i + 1).append(',')
                                                .append('"').append(u.name.replace("\"", "\"\"")).append('"').append(',')
                                                .append('"').append(u.url ?: "").append('"').append('\n')
                                        }
                                    }
                                } else {
                                    done.joinToString("\n") { it.url ?: "" }
                                }
                                runCatching {
                                    val dir = File(System.getProperty("user.home"), "Downloads").apply { mkdirs() }
                                    val f = File(dir, "picui-links-$ts.${if (fmt == "csv") "csv" else "txt"}")
                                    f.writeText(text)
                                    showToast("已导出 ${done.size} 条到 ${f.absolutePath}")
                                }.onFailure { showToast("导出失败：${it.message}", false) }
                            }
                        },
                        onRefreshGallery = { loadImages() },
                        onRefreshLists = { listRefresh++ },
                        onLoadMore = { loadImages(false) },
                        onDeleteImages = { keys ->
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val q = keys.joinToString("&") { "keys[]=" + java.net.URLEncoder.encode(it, "UTF-8") }
                                val (s2, b2) = if (keys.size == 1) {
                                    apiDelete("/images/" + keys.first(), token)
                                } else {
                                    apiSend("DELETE", "/images?" + q, emptyMap(), token)
                                }
                                if (s2 == 200) loadImages() else listError = jsonString(b2, "message") ?: "删除失败"
                            }
                        },
                        onCreateShare = { keys ->
                            shareKeys = keys
                            dialog = "share"
                            dialogInput = ""
                            dialogInput2 = ""
                        },
                        onCreateAlbum = { name -> dialog = "album"; dialogInput = name },
                        onSetCover = { a ->
                            val picked = pickImageFiles(false, "选择相册封面")
                            if (picked.isNotEmpty()) {
                                val f = picked.first()
                                scope.launch(Dispatchers.IO) {
                                    val token = readToken() ?: return@launch
                                    runCatching {
                                        val resp = http.post(BASE + "/my/albums/" + a.id + "/cover") {
                                            if (token != null) header("Authorization", "Bearer " + token)
                                            header("Accept", "application/json")
                                            setBody(MultiPartFormDataContent(formData {
                                                append("cover", f.readBytes(), io.ktor.http.Headers.build {
                                                    append(HttpHeaders.ContentDisposition, "form-data; name=cover; filename=" + f.name)
                                                })
                                            }))
                                        }
                                        if (resp.status.value == 200) loadList("albums")
                                        else listError = jsonString(resp.bodyAsText(), "message") ?: "封面设置失败"
                                    }.onFailure { listError = "封面设置失败：" + it.message }
                                }
                            }
                        },
                        onChangeAvatar = {
                            val picked = pickImageFiles(false, "选择头像（不超过 2MB）")
                            if (picked.isNotEmpty()) {
                                val f = picked.first()
                                scope.launch(Dispatchers.IO) {
                                    val token = readToken() ?: return@launch
                                    runCatching {
                                        val resp = http.post(BASE + "/my/avatar") {
                                            if (token != null) header("Authorization", "Bearer " + token)
                                            header("Accept", "application/json")
                                            setBody(MultiPartFormDataContent(formData {
                                                append("avatar", f.readBytes(), io.ktor.http.Headers.build {
                                                    append(HttpHeaders.ContentDisposition, "form-data; name=avatar; filename=" + f.name)
                                                })
                                            }))
                                        }
                                        if (resp.status.value == 200) {
                                            loadProfile()
                                            showToast("头像已更新")
                                        } else {
                                            listError = jsonString(resp.bodyAsText(), "message") ?: "头像上传失败"
                                        }
                                    }.onFailure { listError = "头像上传失败：" + it.message }
                                }
                            }
                        },
                        onAppeal = { v -> appealViolationId = v.id; dialog = "appeal"; dialogInput = "" },
                        onRenameAlbum = { a ->
                            renameAlbumId = a.id
                            dialog = "albumRename"
                            dialogInput = a.name
                            dialogInput2 = a.intro
                        },
                        onDeleteAlbum = { id ->
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val (s2, _) = apiDeleteForm("/my/albums", mapOf("0" to id.toString()), token)
                                if (s2 == 200) loadList("albums")
                            }
                        },
                        onDeleteShare = { id ->
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val (s2, _) = apiDelete("/my/shares/" + id, token)
                                if (s2 == 200) loadList("shares")
                            }
                        },
                        onBuyPlan = { plan -> purchasePlan = plan },
                        onCancelOrder = { id ->
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val (s2, _) = apiDeleteForm("/my/orders", mapOf("0" to id.toString()), token)
                                if (s2 == 200) {
                                    loadList("orders")
                                    showToast("订单已取消")
                                }
                            }
                        },
                        onOpenTicket = { t -> openTicketDetail(t) },
                        onCloseTicketPanel = { openTicket = null; replies.clear() },
                        onReply = { text ->
                            val t = openTicket ?: return@MainShell
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val (s2, _) = apiPost("/my/tickets/" + t.issueNo + "/reply", mapOf("content" to text), token)
                                if (s2 == 200) {
                                    val (_, b) = apiGet("/my/tickets/" + t.issueNo, token)
                                    replies.clear()
                                    replies.addAll(parseReplies(b))
                                }
                            }
                        },
                        onUrgeTicket = { t ->
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val (status, body) = apiPost("/my/tickets/" + t.issueNo + "/urge", emptyMap(), token)
                                val ok = status == 200 && !body.contains("\"status\":false")
                                if (ok) {
                                    loadList("tickets", force = true)
                                    showToast("已催单，管理员会收到提醒")
                                } else {
                                    showToast(jsonString(body, "message") ?: "催单失败", false)
                                }
                            }
                        },
                        onCreateTicket = { title, content ->
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val (s2, _) = apiPost(
                                    "/my/tickets",
                                    mapOf("title" to title, "content" to content, "level" to "3"),
                                    token,
                                )
                                if (s2 == 200) {
                                    loadList("tickets")
                                    dialog = null
                                } else listError = "创建工单失败"
                            }
                        },
                        onCreateToken = { name ->
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val (s2, b) = apiPost("/my/tokens", mapOf("name" to name), token)
                                if (s2 == 200) {
                                    copyToClipboard(jsonString(b, "data.token") ?: "")
                                    loadList("tokens")
                                    dialog = null
                                    showToast("令牌已创建并复制到剪贴板")
                                } else listError = jsonString(b, "message") ?: "创建失败"
                            }
                        },
                        onDeleteToken = { id ->
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val (s2, _) = apiDeleteForm("/my/tokens", mapOf("0" to id.toString()), token)
                                if (s2 == 200) loadList("tokens")
                            }
                        },
                        onRedeem = { code ->
                            scope.launch(Dispatchers.IO) {
                                val token = readToken() ?: return@launch
                                val (s2, b) = apiPost("/my/redeem", mapOf("code" to code), token)
                                if (s2 == 200) {
                                    showToast("兑换成功")
                                    loadProfile()
                                    loadList("subs")
                                } else showToast(jsonString(b, "message") ?: "兑换失败", false)
                                dialog = null
                            }
                        },
                        onCheckUpdate = { checkUpdate(false) },
                        onOpenDialog = { kind -> dialog = kind; dialogInput = ""; dialogInput2 = "" },
                        onLogout = {
                            clearToken()
                            logged = false
                            profile = null
                            images.clear(); uploads.clear(); subs.clear(); tokens.clear()
                            plans.clear(); orders.clear(); shares.clear(); tickets.clear(); violations.clear()
                            page = "upload"
                            showToast("已退出登录")
                        },
                        prefs = prefs,
                        onPrefs = { np -> prefs = np; Prefs.save(np) },
                        update = update,
                        onDownloadUpdate = { downloadUpdate() },
                        onInstallUpdate = { installUpdate() },
                        onTestNotify = { notifyTray("PICUI 通知测试", "托盘通知工作正常") },
                        onPreviewImage = { previewUrl = it },
                    )
                }
                    }   // Box(weight)
                }       // Column
                androidx.compose.animation.AnimatedVisibility(
                    visible = booting,
                    enter = androidx.compose.animation.EnterTransition.None,
                    exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(320)) +
                        androidx.compose.animation.scaleOut(
                            androidx.compose.animation.core.tween(320),
                            targetScale = 0.985f,
                        ),
                ) {
                    LaunchOverlay(bootProgress, bootLabel)
                }
                WindowResizeHandles(window)
              }         // Box(fillMaxSize)
            }

            // 客户端内购买 / 收银台 / 图片预览 / 轻提示
            purchasePlan?.let { plan ->
                val tk = readToken()
                if (tk != null) {
                    PlanPurchaseDialog(
                        plan = plan,
                        token = tk,
                        onDismiss = { purchasePlan = null },
                        onOrderCreated = { id, amount ->
                            purchasePlan = null
                            payTarget = PayTarget(id, amount, plan.name)
                        },
                        onToast = ::showToast,
                    )
                }
            }

            payTarget?.let { target ->
                val tk = readToken()
                if (tk != null) {
                    PaymentDialog(
                        target = target,
                        token = tk,
                        onDismiss = { payTarget = null },
                        onPaid = {
                            loadList("orders")
                            loadList("subs")
                            loadProfile()
                            if (prefs.notifyPayment) {
                                notifyTray("支付成功", it.title + " 已到账")
                            }
                        },
                        onToast = ::showToast,
                    )
                }
            }

            previewUrl?.let { url ->
                ImagePreviewOverlay(url = url, onClose = { previewUrl = null })
            }

            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                ToastHost(toast) { toast = null }
            }

            // 新版本已自动下载完成：询问是否立即安装
            if (installPrompt) {
                AlertDialog(
                    onDismissRequest = { if (!update.force) installPrompt = false },
                    title = { Text((if (update.force) "必须更新到 v" else "发现新版本 v") + (update.latestName ?: "")) },
                    text = {
                        Column {
                            Text("安装包已自动下载完成，是否立即安装？")
                            if (update.changelog.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    update.changelog,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            installPrompt = false
                            installUpdate()
                            exitApp()
                        }) { Text("立即安装") }
                    },
                    dismissButton = {
                        if (!update.force) {
                            TextButton(onClick = { installPrompt = false }) { Text("稍后") }
                        }
                    },
                )
            }

            // 新建相册 / 新建工单 / 新建令牌 / 兑换码
            dialog?.let { kind ->
                AlertDialog(
                    onDismissRequest = { dialog = null },
                    title = {
                        Text(
                            when (kind) {
                                "album" -> "新建相册"
                                "albumRename" -> "重命名相册"
                                "share" -> "创建分享（" + shareKeys.size + " 张图片）"
                                "appeal" -> "提交申诉"
                                "ticket" -> "提交工单"
                                "token" -> "创建 API 令牌"
                                "redeem" -> "兑换码"
                                else -> ""
                            },
                        )
                    },
                    text = {
                        Column {
                            when (kind) {
                                "album" -> {
                                    OutlinedTextField(dialogInput, { dialogInput = it }, label = { Text("相册名称") }, singleLine = true)
                                }
                                "ticket" -> {
                                    OutlinedTextField(dialogInput, { dialogInput = it }, label = { Text("标题") }, singleLine = true)
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        dialogInput2, { dialogInput2 = it },
                                        label = { Text("问题描述") },
                                        minLines = 3,
                                        modifier = Modifier.height(110.dp),
                                    )
                                }
                                "token" -> {
                                    OutlinedTextField(dialogInput, { dialogInput = it }, label = { Text("令牌名称（如 blog）") }, singleLine = true)
                                    Spacer(Modifier.height(8.dp))
                                    Text("创建后会复制到剪贴板，只显示这一次。", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                "redeem" -> {
                                    OutlinedTextField(dialogInput, { dialogInput = it }, label = { Text("兑换码") }, singleLine = true)
                                }
                                "albumRename" -> {
                                    OutlinedTextField(dialogInput, { dialogInput = it }, label = { Text("相册名称") }, singleLine = true)
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(dialogInput2, { dialogInput2 = it }, label = { Text("简介（可选）") }, singleLine = true)
                                }
                                "appeal" -> {
                                    OutlinedTextField(
                                        dialogInput, { dialogInput = it },
                                        label = { Text("申诉理由（200 字以内）") },
                                        minLines = 3,
                                        modifier = Modifier.height(110.dp),
                                    )
                                }
                                "share" -> {
                                    OutlinedTextField(dialogInput, { dialogInput = it }, label = { Text("访问密码（留空则无）") }, singleLine = true)
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(dialogInput2, { dialogInput2 = it }, label = { Text("有效期天数（留空为永久）") }, singleLine = true)
                                    Spacer(Modifier.height(8.dp))
                                    Text("创建后链接会自动复制到剪贴板。", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            listError?.let {
                                Spacer(Modifier.height(8.dp))
                                Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                when (kind) {
                                    "album" -> if (dialogInput.isNotBlank()) {
                                        scope.launch(Dispatchers.IO) {
                                            val token = readToken() ?: return@launch
                                            val (s, _) = apiPost("/my/albums", mapOf("name" to dialogInput, "intro" to "", "permission" to "0"), token)
                                            if (s == 200) { loadList("albums"); dialog = null }
                                            else listError = "创建相册失败"
                                        }
                                    }
                                    "ticket" -> if (dialogInput.isNotBlank() && dialogInput2.isNotBlank()) {
                                        scope.launch(Dispatchers.IO) {
                                            val token = readToken() ?: return@launch
                                            val (s, _) = apiPost(
                                                "/my/tickets",
                                                mapOf("title" to dialogInput, "content" to dialogInput2, "level" to "3"),
                                                token,
                                            )
                                            if (s == 200) { loadList("tickets"); dialog = null }
                                            else listError = "提交失败，请检查内容"
                                        }
                                    }
                                    "token" -> if (dialogInput.isNotBlank()) {
                                        scope.launch(Dispatchers.IO) {
                                            val token = readToken() ?: return@launch
                                            val (s, b) = apiPost(
                                                    "/my/tokens",
                                                    buildMap {
                                                        put("name", dialogInput)
                                                        listOf(
                                                            "user:profile", "image:tokens", "image:upload", "image:list",
                                                            "image:delete", "album:list", "album:delete", "strategy:list",
                                                        ).forEachIndexed { i, a -> put("abilities[$i]", a) }
                                                    },
                                                    token,
                                                )
                                            if (s == 200) {
                                                copyToClipboard(jsonString(b, "data.token") ?: "")
                                                loadList("tokens")
                                                dialog = null
                                            } else listError = jsonString(b, "message") ?: "创建失败"
                                        }
                                    }
                                    "albumRename" -> if (dialogInput.isNotBlank() && renameAlbumId != null) {
                                        scope.launch(Dispatchers.IO) {
                                            val token = readToken() ?: return@launch
                                            val (s, _) = apiPut(
                                                "/my/albums/" + renameAlbumId,
                                                mapOf(
                                                    "name" to dialogInput,
                                                    "intro" to dialogInput2,
                                                    "permission" to "0",
                                                ),
                                                token,
                                            )
                                            if (s == 200) { loadList("albums"); dialog = null }
                                            else listError = "重命名失败"
                                        }
                                    }
                                    "appeal" -> if (dialogInput.isNotBlank() && appealViolationId != null) {
                                        scope.launch(Dispatchers.IO) {
                                            val token = readToken() ?: return@launch
                                            val (s, b) = apiPost(
                                                "/violations/" + appealViolationId + "/appeal",
                                                mapOf("reason" to dialogInput),
                                                token,
                                            )
                                            if (s == 200) { listError = "申诉已提交"; loadList("violations"); dialog = null }
                                            else listError = jsonString(b, "message") ?: "申诉提交失败"
                                        }
                                    }
                                    "share" -> if (shareKeys.isNotEmpty()) {
                                        scope.launch(Dispatchers.IO) {
                                            val token = readToken() ?: return@launch
                                            val q = shareKeys.joinToString("&") {
                                                "selected[]=" + java.net.URLEncoder.encode(it, "UTF-8")
                                            }
                                            val pwd = if (dialogInput.isBlank()) "" else
                                                "&password=" + java.net.URLEncoder.encode(dialogInput, "UTF-8")
                                            val days = dialogInput2.trim().toLongOrNull() ?: 0L
                                            val exp = if (days > 0) {
                                                val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                                                "&expired_at=" + java.net.URLEncoder.encode(
                                                    fmt.format(java.util.Date(System.currentTimeMillis() + days * 86400_000L)),
                                                    "UTF-8",
                                                )
                                            } else ""
                                            val (s, b) = apiPost("/my/shares?type=1&" + q + pwd + exp, emptyMap(), token)
                                            if (s == 200) {
                                                copyToClipboard(jsonString(b, "data/url") ?: "")
                                                page = "shares"
                                                loadList("shares")
                                                dialog = null
                                            } else listError = jsonString(b, "message") ?: "创建分享失败"
                                        }
                                    }
                                    "redeem" -> if (dialogInput.isNotBlank()) {
                                        scope.launch(Dispatchers.IO) {
                                            val token = readToken() ?: return@launch
                                            val (s, b) = apiPost("/my/redeem", mapOf("code" to dialogInput), token)
                                            if (s == 200) { loadProfile(); loadList("subs"); dialog = null }
                                            else listError = jsonString(b, "message") ?: "兑换失败"
                                        }
                                    }
                                }
                            },
                        ) { Text("确定") }
                    },
                    dismissButton = { TextButton(onClick = { dialog = null }) { Text("取消") } },
                )
            }

        }
    }
}

// ---------------------------------------------------------------------------
// 工具
// ---------------------------------------------------------------------------

fun copyToClipboard(text: String) {
    runCatching {
        java.awt.Toolkit.getDefaultToolkit().systemClipboard
            .setContents(java.awt.datatransfer.StringSelection(text), null)
    }
}


/* ------------------------------------------------------------------
 * 无边框窗口：自绘标题栏 + 八向缩放（2026-11-27）
 * ------------------------------------------------------------------ */

@Composable
private fun WindowScope.DesktopTitleBar(
    onMinimize: () -> Unit,
    onToggleMax: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(MaterialTheme.colorScheme.background),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 拖拽区：按住移动窗口，双击最大化/还原
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        window.location = java.awt.Point(
                            window.x + drag.x.toInt(),
                            window.y + drag.y.toInt(),
                        )
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { onToggleMax() },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(14.dp))
                Text(
                    "PICUI",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                )
            }
        }
        TitleBarButton("—", onMinimize)
        TitleBarButton("▢", onToggleMax)
        TitleBarButton("✕", onClose, danger = true)
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun TitleBarButton(label: String, onClick: () -> Unit, danger: Boolean = false) {
    var hover by remember { androidx.compose.runtime.mutableStateOf(false) }
    val dangerColor = MaterialTheme.colorScheme.error
    Box(
        Modifier
            .width(46.dp)
            .fillMaxHeight()
            .background(
                when {
                    hover && danger -> dangerColor.copy(alpha = 0.18f)
                    hover -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                    else -> Color.Transparent
                },
            )
            .pointerHoverIcon(PointerIcon(Cursor(Cursor.HAND_CURSOR)))
            .onPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Enter) { hover = true }
            .onPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Exit) { hover = false }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 12.sp,
            color = if (danger && hover) dangerColor else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WindowResizeHandles(window: java.awt.Window) {
    val minW = 920
    val minH = 600

    fun apply(dx: Float, dy: Float, left: Boolean, right: Boolean, top: Boolean, bottom: Boolean) {
        val b = window.bounds
        var x = b.x
        var y = b.y
        var w = b.width
        var h = b.height
        if (right) w = maxOf(minW, (w + dx).toInt())
        if (left) {
            val nw = maxOf(minW, (w - dx).toInt())
            x += (w - nw)
            w = nw
        }
        if (bottom) h = maxOf(minH, (h + dy).toInt())
        if (top) {
            val nh = maxOf(minH, (h - dy).toInt())
            y += (h - nh)
            h = nh
        }
        window.setBounds(x, y, w, h)
    }

    Box(Modifier.fillMaxSize()) {
        ResizeHandle(Alignment.TopCenter, Cursor.N_RESIZE_CURSOR, Modifier.fillMaxWidth().height(6.dp)) { dx, dy ->
            apply(dx, dy, false, false, true, false)
        }
        ResizeHandle(Alignment.BottomCenter, Cursor.S_RESIZE_CURSOR, Modifier.fillMaxWidth().height(6.dp)) { dx, dy ->
            apply(dx, dy, false, false, false, true)
        }
        ResizeHandle(Alignment.CenterStart, Cursor.W_RESIZE_CURSOR, Modifier.fillMaxHeight().width(6.dp)) { dx, dy ->
            apply(dx, dy, true, false, false, false)
        }
        ResizeHandle(Alignment.CenterEnd, Cursor.E_RESIZE_CURSOR, Modifier.fillMaxHeight().width(6.dp)) { dx, dy ->
            apply(dx, dy, false, true, false, false)
        }
        ResizeHandle(Alignment.TopStart, Cursor.NW_RESIZE_CURSOR, Modifier.size(14.dp)) { dx, dy ->
            apply(dx, dy, true, false, true, false)
        }
        ResizeHandle(Alignment.TopEnd, Cursor.NE_RESIZE_CURSOR, Modifier.size(14.dp)) { dx, dy ->
            apply(dx, dy, false, true, true, false)
        }
        ResizeHandle(Alignment.BottomStart, Cursor.SW_RESIZE_CURSOR, Modifier.size(14.dp)) { dx, dy ->
            apply(dx, dy, true, false, false, true)
        }
        ResizeHandle(Alignment.BottomEnd, Cursor.SE_RESIZE_CURSOR, Modifier.size(14.dp)) { dx, dy ->
            apply(dx, dy, false, true, false, true)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.ResizeHandle(
    align: Alignment,
    cursor: Int,
    modifier: Modifier,
    onDrag: (Float, Float) -> Unit,
) {
    Box(
        modifier
            .align(align)
            .pointerHoverIcon(PointerIcon(Cursor(cursor)))
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    onDrag(drag.x, drag.y)
                }
            },
    )
}
