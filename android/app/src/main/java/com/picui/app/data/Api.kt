package com.picui.app.data

import kotlin.jvm.JvmSuppressWildcards

import okhttp3.MultipartBody
import kotlinx.coroutines.runBlocking
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface PicuiApi {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): ApiResponse<LoginData>

    /** 注册前置配置（是否开放注册、邮箱白名单后缀） */
    @GET("auth/register-options")
    suspend fun registerOptions(): ApiResponse<RegisterOptions>

    /** 注册用算式验证码 */
    @GET("auth/captcha")
    suspend fun captcha(): ApiResponse<CaptchaData>

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): ApiResponse<LoginData>

    /** 浏览器快捷登录：用网页回跳的一次性 code 换 token */
    @POST("auth/exchange")
    suspend fun exchange(@Body body: ExchangeRequest): ApiResponse<LoginData>

    @POST("auth/logout")
    suspend fun logout(): ApiResponse<Any>

    @GET("profile")
    suspend fun profile(): ApiResponse<UserProfile>

    @POST("my/tickets/{issue_no}/urge")
    suspend fun urgeTicket(@Path("issue_no") issueNo: String): ApiResponse<Any>

    @POST("upload")
    suspend fun upload(@Body body: MultipartBody): ApiResponse<UploadData>

    @GET("strategies")
    suspend fun strategies(): ApiResponse<StrategyList>

    @GET("my/subscribes")
    suspend fun subscribes(): ApiResponse<SubscribeList>

    @GET("images")
    suspend fun images(
        @Query("page") page: Int = 1,
        @Query("q") q: String? = null,
    ): ApiResponse<PagedData<ImageItem>>

    @DELETE("images/{key}")
    suspend fun deleteImage(@Path("key") key: String): ApiResponse<Any>

    @GET("violations")
    suspend fun violations(@Query("page") page: Int = 1): ApiResponse<PagedData<ViolationItem>>

    @POST("violations/{id}/appeal")
    suspend fun appeal(@Path("id") id: Int): ApiResponse<Any>

    @DELETE("violations/{id}")
    suspend fun deleteViolation(@Path("id") id: Int): ApiResponse<Any>

    // ===== 用户中心 =====

    @GET("my/albums")
    suspend fun myAlbums(@Query("page") page: Int = 1): ApiResponse<PagedData<AlbumItem>>

    @POST("my/albums")
    suspend fun createAlbum(@Body body: Map<String, String>): ApiResponse<Any>

    @HTTP(method = "DELETE", path = "images", hasBody = true)
    suspend fun deleteImages(@Body keys: List<String>): ApiResponse<Any>

    @HTTP(method = "DELETE", path = "my/albums", hasBody = true)
    suspend fun deleteAlbums(@Body ids: List<Int>): ApiResponse<Any>

    @GET("my/shares")
    suspend fun myShares(@Query("page") page: Int = 1): ApiResponse<PagedData<ShareItem>>

    @HTTP(method = "DELETE", path = "my/shares", hasBody = true)
    suspend fun deleteShares(@Body ids: List<Int>): ApiResponse<Any>

    @GET("my/tokens")
    suspend fun myTokens(@Query("page") page: Int = 1): ApiResponse<PagedData<TokenItem>>

    @POST("my/tokens")
    suspend fun createToken(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<TokenCreated>

    @HTTP(method = "DELETE", path = "my/tokens", hasBody = true)
    suspend fun deleteTokens(@Body ids: List<Int>): ApiResponse<Any>

    @GET("my/orders")
    suspend fun myOrders(@Query("page") page: Int = 1): ApiResponse<PagedData<OrderItem>>

    @HTTP(method = "DELETE", path = "my/orders", hasBody = true)
    suspend fun cancelOrders(@Body ids: List<Int>): ApiResponse<Any>

    @GET("my/plans")
    suspend fun plans(): ApiResponse<List<PlanItem>>

    @POST("my/plans/{plan}/calc")
    suspend fun calcPlan(
        @Path("plan") planId: Int,
        @Body body: Map<String, String>,
    ): ApiResponse<PlanCalc>

    @POST("my/redeem")
    suspend fun redeem(@Body body: Map<String, String>): ApiResponse<Any>

    @GET("my/tickets")
    suspend fun myTickets(@Query("page") page: Int = 1): ApiResponse<PagedData<TicketItem>>

    @GET("my/tickets/{issueNo}")
    suspend fun ticketDetail(@Path("issueNo") issueNo: String): ApiResponse<TicketDetailData>

    @POST("my/tickets")
    suspend fun createTicket(@Body body: Map<String, String>): ApiResponse<Any>

    @POST("my/tickets/{issueNo}/reply")
    suspend fun replyTicket(
        @Path("issueNo") issueNo: String,
        @Body body: Map<String, String>,
    ): ApiResponse<Any>

    @PUT("my/tickets/close")
    suspend fun closeTickets(@Body issueNos: List<String>): ApiResponse<Any>

    @GET("version")
    suspend fun version(): ApiResponse<VersionInfo>

    /** 静态文件，返回所有历史版本的更新说明（不是 ApiResponse 包装） */
    @GET("history.json")
    suspend fun versionHistory(): VersionHistory

    @GET("config")
    suspend fun appConfig(): ApiResponse<AppConfig>

    @POST("my/orders/{plan}")
    suspend fun createOrder(
        @Path("plan") planId: Int,
        @Body body: Map<String, String>,
    ): ApiResponse<OrderCreated>

    @GET("my/orders/{id}/payment")
    suspend fun orderPayment(
        @Path("id") orderId: Int,
        @Query("method") method: String,
        @Query("type") type: String? = null,
    ): ApiResponse<Map<String, Any>>

    @PUT("my/settings")
    suspend fun updatePassword(
        @Query("tab") tab: String = "password",
        @Body body: Map<String, String>,
    ): ApiResponse<Any>
}

object ApiClient {
    const val BASE_URL = "https://picui.cn/app-api/"

    @Volatile
    private var tokenProvider: (() -> String?)? = null

    fun setTokenProvider(provider: () -> String?) {
        tokenProvider = provider
    }

    /** 401 续期成功后回写新 token（由 Application 绑定 TokenStore） */
    fun setTokenSaver(saver: (String) -> Unit) {
        tokenSaver = saver
    }

    private var tokenSaver: ((String) -> Unit)? = null

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            // 之前 180s 的读超时会让弱网下的列表一直转圈；缩短后快速失败并露出重试入口。
            // 上传大图仍保留较长的写超时。
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .authenticator { _, response ->
                // 只处理带我们 token 的请求；/auth/refresh 自身不重试
                val stale = tokenProvider?.invoke()
                val reqAuth = response.request.header("Authorization")
                if (stale.isNullOrBlank()) return@authenticator null
                if (reqAuth != "Bearer $stale") return@authenticator null
                if (response.request.url.encodedPath.endsWith("auth/refresh")) return@authenticator null

                val refreshed = runBlocking {
                    runCatching {
                        val client = OkHttpClient.Builder()
                            .connectTimeout(10, TimeUnit.SECONDS)
                            .readTimeout(20, TimeUnit.SECONDS)
                            .build()
                        val body = FormBody.Builder().build()
                        val req = okhttp3.Request.Builder()
                            .url(BASE_URL.trimEnd('/') + "/auth/refresh")
                            .header("Authorization", "Bearer $stale")
                            .header("Accept", "application/json")
                            .post(body)
                            .build()
                        client.newCall(req).execute().use { resp ->
                            val json = resp.body?.string() ?: return@use null
                            if (!resp.isSuccessful) return@use null
                            val obj = com.google.gson.JsonParser.parseString(json).asJsonObject
                            if (obj.get("status")?.asBoolean != true) return@use null
                            obj.getAsJsonObject("data")?.get("token")?.asString
                        }
                    }.getOrNull()
                } ?: return@authenticator null

                tokenSaver?.invoke(refreshed)
                response.request.newBuilder()
                    .header("Authorization", "Bearer $refreshed")
                    .build()
            }
            .addInterceptor { chain ->
                val builder = chain.request().newBuilder()
                val token = tokenProvider?.invoke()
                if (!token.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $token")
                }
                builder.header("Accept", "application/json")
                chain.proceed(builder.build())
            }
            .build()
    }

    val api: PicuiApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PicuiApi::class.java)
    }
}
