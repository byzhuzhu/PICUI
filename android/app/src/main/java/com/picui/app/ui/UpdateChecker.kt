package com.picui.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.picui.app.BuildConfig
import com.picui.app.PicuiApplication
import com.picui.app.data.VersionInfo
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 更新能力集中在这里：启动弹窗与「版本更新」页共用同一套比对 / 下载 / 安装逻辑。
 *
 * 本地版本一律用编译期 BuildConfig，而不是运行时 PackageInfo：
 * 后者在个别 ROM 上读取失败会返回 0，导致「明明装的是最新版却一直提示更新」。
 */
object AppUpdate {
    private const val PREF = "app_update_prefs"
    private const val KEY_SKIPPED = "skipped_version_code"

    fun localCode(): Int = BuildConfig.APP_VERSION_CODE
    fun localName(): String = BuildConfig.APP_VERSION_NAME

    /** 版本号必须严格变大，且版本名不同，防止 version.json 与包不一致时反复提示 */
    fun isNewer(latest: VersionInfo): Boolean =
        latest.versionCode > localCode() &&
            latest.versionName.isNotBlank() &&
            latest.versionName != localName()

    /**
     * 「稍后」只忽略这一个版本。
     * 原来用 `>=`，一旦跳过过某个版本，之后重装低版本或服务端回滚都会永久收不到提示。
     */
    fun isSkipped(context: Context, code: Int): Boolean =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getInt(KEY_SKIPPED, 0) == code

    fun skip(context: Context, code: Int) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putInt(KEY_SKIPPED, code).apply()
    }

    /**
     * 下载更新包。三重防御，杜绝「装到旧版本」：
     * 1. 文件名按版本命名（picui-update-1.3.5.apk），旧会话残留的包不会被误装
     * 2. URL 带时间戳，绕过任何中间缓存，确保拿到当前版本的包
     * 3. 下载完成后用 PackageManager 校验包内版本号，不符即删除并报错
     */
    suspend fun download(
        context: Context,
        version: VersionInfo,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val fileName = "picui-update-${version.versionName}.apk"
        val target = File(context.cacheDir, fileName)
        val tmp = File(context.cacheDir, "$fileName.part")

        // 通道顺序：服务端下发的 downloadUrls 优先，最后兜底 downloadUrl
        val sources = (version.downloadUrls + listOf(version.downloadUrl))
            .filterNot { it.isBlank() || it.contains("github", ignoreCase = true) }
            .map {
                if (it.contains('?')) "$it&t=${System.currentTimeMillis()}"
                else "$it?t=${System.currentTimeMillis()}"
            }
            .distinct()

        var lastError: Throwable? = null
        for ((idx, src) in sources.withIndex()) {
            try {
                downloadFrom(src, tmp, onProgress)
                if (tmp.length() < 1024 * 1024) throw IOException("安装包不完整")
                target.delete()
                if (!tmp.renameTo(target)) throw IOException("安装包写入失败")

                // 校验包内版本：任何来源的旧包在这里都会被拦下
                val info = context.packageManager.getPackageArchiveInfo(target.absolutePath, 0)
                    ?: throw IOException("安装包损坏")
                val code = androidx.core.content.pm.PackageInfoCompat
                    .getLongVersionCode(info).toInt()
                if (code != version.versionCode) {
                    target.delete()
                    throw IOException("安装包版本异常（${info.versionName}）")
                }
                return@withContext target
            } catch (e: Throwable) {
                lastError = e
                tmp.delete()
                if (idx == sources.lastIndex) break
                // 立刻切换下一个通道，下载进度归零重试
                withContext(Dispatchers.Main.immediate) { onProgress(0f) }
            }
        }
        throw IOException("所有下载线路均失败：${lastError?.message ?: "未知错误"}")
    }

    /** 单通道下载到临时文件；任何异常都代表该通道不可用 */
    private suspend fun downloadFrom(
        src: String,
        tmp: File,
        onProgress: (Float) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val client = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        client.newCall(Request.Builder().url(src).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("线路不可用（HTTP ${resp.code}）")
            val body = resp.body ?: throw IOException("无响应内容")
            val total = body.contentLength()
            var read = 0L
            var last = 0f
            tmp.outputStream().use { out ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val len = input.read(buffer)
                        if (len < 0) break
                        out.write(buffer, 0, len)
                        read += len
                        if (total > 0) {
                            val p = (read.toFloat() / total).coerceIn(0f, 1f)
                            if (p - last >= 0.01f || p >= 1f) {
                                last = p
                                withContext(Dispatchers.Main.immediate) { onProgress(p) }
                            }
                        }
                    }
                }
            }
        }
    }

    /** 清理旧版本的更新包，避免「重新打开安装」装到旧包 */
    fun cleanupOldApks(context: Context, keep: File?) {
        context.cacheDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("picui-update") && file != keep) {
                file.delete()
            }
        }
    }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

/** 启动时检查 /app-api/version，原生下载并安装（不跳浏览器） */
@Composable
fun UpdateChecker() {
    val context = LocalContext.current
    val app = context.applicationContext as PicuiApplication
    val scope = rememberCoroutineScope()

    var info by remember { mutableStateOf<VersionInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var error by remember { mutableStateOf<String?>(null) }
    var readyFile by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(Unit) {
        // 先清掉旧版本残留的更新包，防止「重新打开安装」装到旧包
        withContext(Dispatchers.IO) { AppUpdate.cleanupOldApks(context, null) }
        runCatching {
            val latest = app.repository.version()
            if (AppUpdate.isNewer(latest) && (latest.forceUpdate || !AppUpdate.isSkipped(context, latest.versionCode))) {
                info = latest
            }
        }
    }

    info?.let { version ->
        AlertDialog(
            onDismissRequest = {
                if (!version.forceUpdate && !downloading) {
                    AppUpdate.skip(context, version.versionCode)
                    info = null
                }
            },
            title = {
                Text(
                    "发现新版本 ${version.versionName}",
                    style = AppType.Title,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Column {
                    Text(
                        version.changelog.ifBlank { "本次更新包含体验优化与问题修复。" },
                        style = AppType.Body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (downloading) {
                        Spacer(Modifier.height(Dimens.Space3))
                        AnimatedProgress(progress)
                        Spacer(Modifier.height(Dimens.Space2))
                        Text(
                            "下载中 ${(progress * 100).toInt()}%",
                            style = AppType.Caption.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    error?.let {
                        Spacer(Modifier.height(Dimens.Space2))
                        Text(
                            it,
                            style = AppType.Caption,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    // 下载/安装完成后依旧可点：之前 Done 状态会让按钮永久禁用（第二次点无响应）
                    enabled = !downloading,
                    onClick = {
                        val cached = readyFile
                        if (cached != null && cached.exists()) {
                            runCatching { AppUpdate.install(context, cached) }
                                .onFailure { error = "无法打开安装界面：${it.message}" }
                            return@TextButton
                        }
                        scope.launch {
                            downloading = true
                            error = null
                            progress = 0f
                            try {
                                val file = AppUpdate.download(context, version) { p ->
                                    progress = p
                                }
                                readyFile = file
                                AppUpdate.install(context, file)
                            } catch (e: Exception) {
                                error = e.message ?: "下载失败，请重试"
                            } finally {
                                // 关键：发完安装意图立刻恢复可点击，用户取消安装后能再次打开
                                downloading = false
                            }
                        }
                    },
                ) {
                    if (downloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Dimens.IconXs),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(Dimens.Space2))
                        Text("下载中", style = AppType.BodyStrong)
                    } else if (readyFile != null) {
                        Text("重新打开安装", style = AppType.BodyStrong)
                    } else {
                        Text("立即更新", style = AppType.BodyStrong)
                    }
                }
            },
            dismissButton = {
                if (!version.forceUpdate) {
                    TextButton(
                        onClick = {
                            AppUpdate.skip(context, version.versionCode)
                            info = null
                        },
                        enabled = !downloading,
                    ) { Text("稍后", style = AppType.BodyStrong) }
                }
            },
        )
    }
}
