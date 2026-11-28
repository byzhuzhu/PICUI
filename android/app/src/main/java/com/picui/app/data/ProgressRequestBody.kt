package com.picui.app.data

import okhttp3.MediaType
import okhttp3.RequestBody
import okio.Buffer
import okio.BufferedSink
import okio.source
import java.io.File

/**
 * 带上传进度的 RequestBody。
 *
 * Retrofit 默认只给「开始 / 结束」两个状态，用户传大图时只能看到一个一直转的圈，
 * 不知道是卡住了还是在传。这里按 8KB 分片回调真实写入进度。
 */
class ProgressRequestBody(
    private val file: File,
    private val contentType: MediaType?,
    private val onProgress: (Float) -> Unit,
) : RequestBody() {

    override fun contentType(): MediaType? = contentType

    override fun contentLength(): Long = file.length()

    override fun writeTo(sink: BufferedSink) {
        val total = file.length().toFloat().coerceAtLeast(1f)
        var uploaded = 0L
        file.source().use { source ->
            val buffer = Buffer()
            // 64KB 一片：既保留细粒度进度，又把「读文件 + 写 socket」的次数降到 1/8
            while (true) {
                val read = source.read(buffer, 64 * 1024L)
                if (read == -1L) break
                sink.write(buffer, read)
                uploaded += read
                onProgress((uploaded / total).coerceIn(0f, 1f))
            }
        }
        onProgress(1f)
    }
}
