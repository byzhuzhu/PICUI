package com.picui.app.data

import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class PicuiRepository(private val tokenStore: TokenStore) {

    private val api get() = ApiClient.api

    suspend fun login(account: String, password: String): ApiResponse<LoginData> {
        val res = api.login(LoginRequest(account.trim(), password))
        if (res.status && res.data != null) {
            tokenStore.save(res.data.token, account.trim())
        }
        return res
    }

    suspend fun logout() {
        runCatching { api.logout() }
        tokenStore.clear()
    }

    /** 注册前置配置，失败时返回 null，界面按「不可注册」处理 */
    suspend fun registerOptions(): RegisterOptions? =
        runCatching { api.registerOptions().data }.getOrNull()

    /** 取算式验证码 */
    suspend fun captcha(): CaptchaData {
        val res = api.captcha()
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取验证码失败" })
        return res.data
    }

    /** 浏览器快捷登录：用一次性 code 换 token */
    suspend fun exchange(code: String): ApiResponse<LoginData> {
        val res = api.exchange(ExchangeRequest(code))
        if (res.status && res.data != null && res.data.token.isNotBlank()) {
            tokenStore.save(res.data.token, res.data.user?.username ?: "")
        }
        return res
    }

    /** 注册；成功后服务端直接返回 token，等价于已登录 */
    suspend fun register(body: RegisterRequest): ApiResponse<LoginData> {
        val res = api.register(body)
        if (res.status && res.data != null && res.data.token.isNotBlank()) {
            tokenStore.save(res.data.token, body.username)
        }
        return res
    }

    suspend fun profile(): UserProfile {
        val res = api.profile()
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取账户信息失败" })
        return res.data
    }

    suspend fun strategies(): List<StrategyItem> {
        val res = api.strategies()
        if (!res.status || res.data == null) return emptyList()
        return res.data.strategies
    }

    suspend fun upload(file: File, mimeType: String? = null): UploadData =
        upload(file, onProgress = {}, mimeType = mimeType)

    /** 带真实字节进度的上传，供批量上传队列使用 */
    suspend fun upload(
        file: File,
        onProgress: (Float) -> Unit,
        mimeType: String? = null,
        strategyId: Int? = null,
    ): UploadData {
        val type = mimeType ?: when (file.extension.lowercase()) {
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "heic", "heif" -> "image/heic"
            else -> "image/jpeg"
        }
        val body = ProgressRequestBody(file, type.toMediaTypeOrNull(), onProgress)
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", file.name, body)
            .apply {
                strategyId?.takeIf { it > 0 }?.let { addFormDataPart("strategy_id", it.toString()) }
            }
            .build()
        val res = api.upload(multipart)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "上传失败" })
        return res.data
    }

    suspend fun images(page: Int, query: String? = null): PagedData<ImageItem> {
        val res = api.images(page, query?.takeIf { it.isNotBlank() })
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取图库失败" })
        return res.data
    }

    suspend fun deleteImages(keys: List<String>) {
        val res = api.deleteImages(keys)
        if (!res.status) throw ApiException(res.message.ifBlank { "删除失败" })
    }

    suspend fun deleteImage(key: String) {
        val res = api.deleteImage(key)
        if (!res.status) throw ApiException(res.message.ifBlank { "删除失败" })
    }

    suspend fun violations(page: Int): PagedData<ViolationItem> {
        val res = api.violations(page)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取违规记录失败" })
        return res.data
    }

    suspend fun appeal(id: Int): String {
        val res = api.appeal(id)
        if (!res.status) throw ApiException(res.message.ifBlank { "申诉失败" })
        return res.message
    }

    suspend fun deleteViolation(id: Int) {
        val res = api.deleteViolation(id)
        if (!res.status) throw ApiException(res.message.ifBlank { "删除失败" })
    }

    // ===== 用户中心 =====

    suspend fun myAlbums(page: Int): PagedData<AlbumItem> {
        val res = api.myAlbums(page)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取相册失败" })
        return res.data
    }

    suspend fun createAlbum(name: String, intro: String, permission: Int) {
        val res = api.createAlbum(
            mapOf(
                "name" to name,
                "intro" to intro,
                "permission" to permission.toString(),
            )
        )
        if (!res.status) throw ApiException(res.message.ifBlank { "创建相册失败" })
    }

    suspend fun deleteAlbums(ids: List<Int>) {
        val res = api.deleteAlbums(ids)
        if (!res.status) throw ApiException(res.message.ifBlank { "删除相册失败" })
    }

    suspend fun myShares(page: Int): PagedData<ShareItem> {
        val res = api.myShares(page)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取分享失败" })
        return res.data
    }

    suspend fun deleteShares(ids: List<Int>) {
        val res = api.deleteShares(ids)
        if (!res.status) throw ApiException(res.message.ifBlank { "删除分享失败" })
    }

    suspend fun myTokens(page: Int): PagedData<TokenItem> {
        val res = api.myTokens(page)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取 Token 失败" })
        return res.data
    }

    suspend fun createToken(name: String, abilities: List<String> = listOf("image:upload", "image:list")): TokenCreated {
        val res = api.createToken(mapOf("name" to name, "abilities" to abilities))
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "创建 Token 失败" })
        return res.data
    }

    suspend fun deleteTokens(ids: List<Int>) {
        val res = api.deleteTokens(ids)
        if (!res.status) throw ApiException(res.message.ifBlank { "删除 Token 失败" })
    }

    suspend fun myOrders(page: Int): PagedData<OrderItem> {
        val res = api.myOrders(page)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取订单失败" })
        return res.data
    }

    suspend fun cancelOrders(ids: List<Int>) {
        val res = api.cancelOrders(ids)
        if (!res.status) throw ApiException(res.message.ifBlank { "取消失败" })
    }

    suspend fun plans(): List<PlanItem> {
        val res = api.plans()
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取套餐失败" })
        return res.data
    }

    suspend fun redeem(code: String): String {
        val res = api.redeem(mapOf("code" to code))
        if (!res.status) throw ApiException(res.message.ifBlank { "兑换失败" })
        return res.message
    }

    suspend fun subscribes(): List<SubscribeItem> {
        val res = api.subscribes()
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取套餐失败" })
        return res.data.subscribes
    }

    suspend fun myTickets(page: Int): PagedData<TicketItem> {
        val res = api.myTickets(page)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取工单失败" })
        return res.data
    }

    suspend fun ticketDetail(issueNo: String): TicketDetailData {
        val res = api.ticketDetail(issueNo)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取工单详情失败" })
        return res.data
    }

    suspend fun createTicket(title: String, level: Int, content: String) {
        val res = api.createTicket(
            mapOf(
                "title" to title,
                "level" to level.toString(),
                "content" to content,
            )
        )
        if (!res.status) throw ApiException(res.message.ifBlank { "提交工单失败" })
    }

    suspend fun replyTicket(issueNo: String, content: String) {
        val res = api.replyTicket(issueNo, mapOf("content" to content))
        if (!res.status) throw ApiException(res.message.ifBlank { "回复失败" })
    }

    suspend fun urgeTicket(issueNo: String) {
        val res = api.urgeTicket(issueNo)
        if (!res.status) throw ApiException(res.message.ifBlank { "催单失败" })
    }

    suspend fun closeTickets(issueNos: List<String>) {
        val res = api.closeTickets(issueNos)
        if (!res.status) throw ApiException(res.message.ifBlank { "关闭工单失败" })
    }

    suspend fun version(): VersionInfo {
        val res = api.version()
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取版本失败" })
        return res.data
    }

    suspend fun versionHistory(): VersionHistory = runCatching {
        api.versionHistory()
    }.getOrDefault(VersionHistory())

    suspend fun appConfig(): AppConfig {
        val res = api.appConfig()
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "获取配置失败" })
        return res.data
    }

    suspend fun calcPlan(planId: Int, index: Int, coupon: String?): PlanCalc {
        val body = mutableMapOf("index" to index.toString())
        if (!coupon.isNullOrBlank()) body["coupon"] = coupon
        val res = api.calcPlan(planId, body)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "优惠码不可用" })
        return res.data
    }

    suspend fun createOrder(planId: Int, priceIndex: Int, applyMode: String = "overlay", coupon: String? = null): OrderCreated {
        val body = mutableMapOf(
            "index" to priceIndex.toString(),
            "apply_mode" to applyMode,
        )
        if (!coupon.isNullOrBlank()) body["coupon"] = coupon
        val res = api.createOrder(planId, body)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "下单失败" })
        return res.data
    }

    suspend fun orderPayment(orderId: Int, method: String, type: String? = null): Map<String, Any> {
        val res = api.orderPayment(orderId, method, type)
        if (!res.status || res.data == null) throw ApiException(res.message.ifBlank { "发起支付失败" })
        return res.data
    }

    suspend fun updatePassword(currentPassword: String, password: String, confirmation: String) {
        val res = api.updatePassword(
            "password",
            mapOf(
                "current_password" to currentPassword,
                "password" to password,
                "password_confirmation" to confirmation,
            ),
        )
        if (!res.status) throw ApiException(res.message.ifBlank { "修改密码失败" })
    }
}
