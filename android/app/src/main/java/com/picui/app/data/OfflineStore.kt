package com.picui.app.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * 图片离线存储：下载到公共「下载/picui」目录（Download/picui）。
 *
 * - API 29+：走 MediaStore.Downloads，RELATIVE_PATH=Download/picui，无需任何存储权限
 * - API 26~28：直接写公共 Download/picui 目录，需要 WRITE_EXTERNAL_STORAGE 运行时权限
 *
 * 文件名统一为「{图片key}.{扩展名}」：同一张图永远对应同一个文件名，
 * 所以「是否已存在这张图」= 目录里是否已有该文件名，天然实现增量校验。
 * 图片被用户手动删除后，校验会发现缺失并重新下载。
 */
object OfflineStore {

    const val SUB_DIR = "picui"
    private const val REL_PATH = "Download/picui"

    /** API 28 及以下需要运行时存储权限 */
    fun needsRuntimePermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    /** 图片的本地文件名（key 作主键） */
    fun fileName(key: String?, url: String): String {
        val k = key?.takeIf { it.isNotBlank() } ?: "u${url.hashCode()}"
        val ext = url.substringBefore('?')
            .substringAfterLast('/', "")
            .substringAfterLast('.', "")
        val safeExt = if (ext.length in 2..5) ext.lowercase() else "jpg"
        return "$k.$safeExt"
    }

    private fun legacyDir(): File = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        SUB_DIR,
    )

    /** 一次查询 Download/picui 下所有文件：key -> 本地 Uri */
    fun queryAll(context: Context): Map<String, Uri> {
        val map = mutableMapOf<String, Uri>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
            )
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                arrayOf("$REL_PATH/"),
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol) ?: continue
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        cursor.getLong(idCol),
                    )
                    map[name.substringBeforeLast('.')] = uri
                }
            }
        } else {
            legacyDir().listFiles()?.forEach { file ->
                map[file.name.substringBeforeLast('.')] = Uri.fromFile(file)
            }
        }
        return map
    }

    /** 下载一张图片到 Download/picui/{fileName}，返回本地 Uri；失败抛异常 */
    /** 导出文本到「下载/picui」（TXT/CSV）。返回展示路径，失败返回 null */
    fun saveText(context: Context, fileName: String, mime: String, content: String): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, REL_PATH)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return null
            context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
            "$REL_PATH/$fileName"
        } else {
            val dir = legacyDir().apply { mkdirs() }
            val f = File(dir, fileName)
            f.writeText(content)
            f.absolutePath
        }
    }.getOrNull()

    suspend fun download(
        context: Context,
        url: String,
        fileName: String,
    ): Uri = withContext(Dispatchers.IO) {
        val mime = when (fileName.substringAfterLast('.', "").lowercase()) {
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }

        // 默认 readTimeout 只有 10s，免费 CDN 慢一点就会大面积超时
        val client = OkHttpClient.Builder()
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        val response = client.newCall(Request.Builder().url(url).build()).execute()
        if (!response.isSuccessful) throw IOException("下载失败（HTTP ${response.code}）")
        val body = response.body ?: throw IOException("无响应内容")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, REL_PATH)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("无法创建下载文件")
            try {
                resolver.openOutputStream(uri)?.use { output ->
                    body.byteStream().copyTo(output)
                } ?: throw IOException("无法写入文件")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } catch (e: Exception) {
                // 写入失败时清掉半截文件，避免留下损坏的图片
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        } else {
            val dir = legacyDir()
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            file.outputStream().use { output ->
                body.byteStream().copyTo(output)
            }
            Uri.fromFile(file)
        }
    }
}
