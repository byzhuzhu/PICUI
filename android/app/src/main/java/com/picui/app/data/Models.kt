package com.picui.app.data

import com.google.gson.annotations.SerializedName

/** 统一响应包装：{status, message, data} */
data class ApiResponse<T>(
    val status: Boolean = false,
    val message: String = "",
    val data: T? = null,
)

data class LoginRequest(
    val account: String,
    val password: String,
)

data class LoginData(
    val token: String = "",
    val user: UserProfile? = null,
)

/** 注册提交体，字段名与 app-api 的 snake_case 对齐 */
data class RegisterRequest(
    val username: String,
    val name: String,
    val email: String,
    val password: String,
    @SerializedName("password_confirmation") val passwordConfirmation: String,
    @SerializedName("captcha_id") val captchaId: String,
    @SerializedName("captcha_answer") val captchaAnswer: String,
    val device: String = "android",
)

/** 服务端下发的算式验证码（一次性，5 分钟有效） */
data class ExchangeRequest(
    val code: String,
    val device: String = "android",
)

data class CaptchaData(
    val id: String = "",
    val question: String = "",
)

/** 注册前置配置：是否开放注册、允许的邮箱后缀等 */
data class RegisterOptions(
    val enabled: Boolean = false,
    @SerializedName("need_verify") val needVerify: Boolean = false,
    @SerializedName("password_min") val passwordMin: Int = 8,
    @SerializedName("email_whitelist") val emailWhitelist: Boolean = false,
    @SerializedName("email_domains") val emailDomains: List<String> = emptyList(),
)

/** 服务端小数既可能返回数字也可能返回字符串，统一安全转换 */
fun toKb(v: Any?): Double = when (v) {
    null -> 0.0
    is Number -> v.toDouble()
    else -> v.toString().toDoubleOrNull() ?: 0.0
}

data class StrategyItem(
    val id: Int = 0,
    val name: String = "",
)

data class StrategyList(
    val strategies: List<StrategyItem> = emptyList(),
)

data class UserProfile(
    val id: Int = 0,
    val username: String? = null,
    val name: String? = null,
    val avatar: String? = null,
    val email: String? = null,
    val capacity: Any? = null,
    val size: Any? = null,
    val url: String? = null,
    @SerializedName("image_num") val imageNum: Int = 0,
    @SerializedName("album_num") val albumNum: Int = 0,
    @SerializedName("group_id") val groupId: Int = 0,
    @SerializedName("is_svip") val isSvip: Boolean = false,
    @SerializedName("group_name") val groupName: String? = null,
    @SerializedName("registered_ip") val registeredIp: String? = null,
) {
    val sizeKb: Double get() = toKb(size)
    val capacityKb: Double get() = toKb(capacity)
}

data class ImageLinks(
    val url: String? = null,
    val html: String? = null,
    val bbcode: String? = null,
    val markdown: String? = null,
    @SerializedName("markdown_with_link") val markdownWithLink: String? = null,
    @SerializedName("thumbnail_url") val thumbnailUrl: String? = null,
    @SerializedName("delete_url") val deleteUrl: String? = null,
)

data class ImageItem(
    val key: String? = null,
    val name: String? = null,
    val pathname: String? = null,
    @SerializedName("origin_name") val originName: String? = null,
    val size: Any? = null,
    val mimetype: String? = null,
    val extension: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val links: ImageLinks? = null,
    @SerializedName("human_date") val humanDate: String? = null,
    val date: String? = null,
) {
    val displayUrl: String get() = links?.url ?: pathname ?: ""
    val sizeKb: Double get() = toKb(size)
}

data class UploadData(
    val key: String? = null,
    val name: String? = null,
    val pathname: String? = null,
    @SerializedName("origin_name") val originName: String? = null,
    val size: Any? = null,
    val mimetype: String? = null,
    val extension: String? = null,
    val links: ImageLinks? = null,
) {
    val displayUrl: String get() = links?.url ?: pathname ?: ""
    val sizeKb: Double get() = toKb(size)
}

/** Laravel 分页结构 */
data class PagedData<T>(
    @SerializedName("current_page") val currentPage: Int = 1,
    val data: List<T> = emptyList(),
    @SerializedName("last_page") val lastPage: Int = 1,
    val total: Int = 0,
    @SerializedName("per_page") val perPage: Int = 20,
)

data class ViolationItem(
    val id: Int = 0,
    val desc: String? = null,
    @SerializedName("uploaded_ip") val uploadedIp: String? = null,
    @SerializedName("appealed_at") val appealedAt: String? = null,
    @SerializedName("handled_at") val handledAt: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("image_name") val imageName: String? = null,
) {
    val isAppealed: Boolean get() = !appealedAt.isNullOrBlank()
    val isHandled: Boolean get() = !handledAt.isNullOrBlank()
}

// ===== 用户中心（相册/分享/Tokens/订单/套餐/工单）=====

data class AlbumItem(
    val id: Int = 0,
    val name: String? = null,
    val intro: String? = null,
    @SerializedName("image_num") val imageNum: Int = 0,
    val cover: String? = null,
    val permission: Int = 0,
    @SerializedName("created_at") val createdAt: String? = null,
)

data class ShareItem(
    val id: Int = 0,
    val type: Int = 0,
    val key: String? = null,
    val content: String? = null,
    @SerializedName("view_num") val viewNum: Int = 0,
    @SerializedName("expired_at") val expiredAt: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    val url: String? = null,
)

data class TokenItem(
    val id: Int = 0,
    val name: String? = null,
    val abilities: List<String>? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("last_used_at") val lastUsedAt: String? = null,
)

data class TokenCreated(
    val id: Int = 0,
    val token: String? = null,
)

data class OrderItem(
    val id: Int = 0,
    @SerializedName("trade_no") val tradeNo: String? = null,
    val type: Int = 0,
    @SerializedName("apply_mode") val applyMode: String? = null,
    val amount: Any? = null,
    val snapshot: Any? = null,
    @SerializedName("pay_method") val payMethod: String? = null,
    @SerializedName("paid_at") val paidAt: String? = null,
    @SerializedName("canceled_at") val canceledAt: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
) {
    val isPaid: Boolean get() = !paidAt.isNullOrBlank()
    val isCanceled: Boolean get() = !canceledAt.isNullOrBlank()

    val planName: String
        get() {
            val map = snapshot as? Map<*, *> ?: return "套餐"
            return map["name"]?.toString() ?: "套餐"
        }

    val amountText: String
        get() = when (val a = amount) {
            null -> "0.00"
            is Number -> String.format(java.util.Locale.US, "%.2f", a.toDouble())
            else -> a.toString()
        }
}

data class PlanItem(
    val id: Int = 0,
    val type: String? = null,
    val name: String? = null,
    val intro: String? = null,
    val features: Any? = null,
    val prices: Any? = null,
    val badge: String? = null,
) {
    val isMembership: Boolean get() = type == "membership"
}

/** 套餐试算结果（优惠码） */
data class PlanCalc(
    val price: Double = 0.0,
    val total: Double = 0.0,
    val discount: Double = 0.0,
)

data class TicketItem(
    val id: Int = 0,
    @SerializedName("issue_no") val issueNo: String? = null,
    val title: String? = null,
    val level: Int = 1,
    val status: Int = 1,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
) {
    val isClosed: Boolean get() = status == 2
}

data class TicketReplyItem(
    val id: Int = 0,
    @SerializedName("user_id") val userId: Int = 0,
    val content: String? = null,
    @SerializedName("is_read") val isRead: Boolean = false,
    @SerializedName("created_at") val createdAt: String? = null,
)

data class TicketDetailData(
    val ticket: TicketItem? = null,
    val replies: List<TicketReplyItem> = emptyList(),
)

data class SubscribeItem(
    val id: Int = 0,
    val name: String? = null,
    @SerializedName("is_membership") val isMembership: Boolean = false,
    val capacity: Long = 0,
    val permanent: Boolean = false,
    @SerializedName("expired_at") val expiredAt: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
)

data class SubscribeList(
    val subscribes: List<SubscribeItem> = emptyList(),
)

data class VersionInfo(
    val versionCode: Int = 0,
    val versionName: String = "",
    val downloadUrl: String = "",
    @SerializedName("download_urls") val downloadUrls: List<String> = emptyList(),
    val changelog: String = "",
    val forceUpdate: Boolean = false,
    @SerializedName("minSupportedVersionCode") val minSupportedVersionCode: Int = 0,
    val publishedAt: String = "",
)

/** 服务端静态文件 app-api/history.json 的内容 */
data class VersionHistory(
    val versions: List<VersionRelease> = emptyList(),
)

data class VersionRelease(
    val versionName: String = "",
    val versionCode: Int = 0,
    val publishedAt: String = "",
    val changelog: String = "",
    val downloadUrl: String = "",
)

data class SiteInfo(
    val name: String = "PICUI 图床",
    val subtitle: String = "",
    val notice: String = "",
)

data class ScanInfo(
    val enabled: Boolean = false,
    val driver: String = "",
    val model: String = "",
)

data class AppConfig(
    val site: SiteInfo? = null,
    val features: Map<String, Boolean>? = null,
    val scan: ScanInfo? = null,
    val payment: List<String> = emptyList(),
    @SerializedName("payChannels") val payChannels: List<String> = emptyList(),
    val plans: List<PlanItem> = emptyList(),
    /** 上传规则（服务端按默认用户组下发，APP 只做本地预校验，最终以服务端为准） */
    val upload: UploadPolicy? = null,
)

data class UploadPolicy(
    val suffixes: List<String> = emptyList(),
    @SerializedName("maxSizeKb") val maxSizeKb: Int = 0,
    val concurrent: Int = 6,
) {
    /** 服务端未下发时用的兜底白名单，与网页端保持一致 */
    val effectiveSuffixes: List<String>
        get() = if (suffixes.isNotEmpty()) suffixes else DEFAULT_SUFFIXES

    /**
     * 并发上限压到 6：移动网络下再往上加只会让每个连接都变慢，
     * 服务端 php-fpm 同时处理 10 个 8MB 上传也容易顶到内存。
     */
    val effectiveConcurrent: Int get() = concurrent.coerceIn(1, 6)

    companion object {
        val DEFAULT_SUFFIXES = listOf(
            "jpg", "jpeg", "jpe", "jfif", "png", "apng", "gif",
            "webp", "bmp", "dib", "tif", "tiff", "ico", "cur", "psd",
        )
    }
}

data class OrderCreated(
    val id: Int = 0,
    @SerializedName("trade_no") val tradeNo: String? = null,
    val amount: Any? = null,
) {
    val amountText: String
        get() = when (val a = amount) {
            null -> "0.00"
            is Number -> String.format(java.util.Locale.US, "%.2f", a.toDouble())
            else -> a.toString()
        }
}

/** 业务异常：把 status=false 的响应转成异常 */
class ApiException(message: String) : Exception(message)
