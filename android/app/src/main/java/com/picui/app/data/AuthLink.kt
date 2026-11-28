package com.picui.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 浏览器快捷登录回跳的一次性授权码（picui://auth?code=xxx）。
 *
 * Android 应用无法读取浏览器的 Cookie（每个应用的数据目录互相隔离，除非 root），
 * 所以「拿浏览器登录态」的正确做法是：
 *   浏览器已登录 → 用户在网页上确认 → 服务端签发一次性 code → 深链回跳 App → App 用它换 token。
 * 效果与直接读 Cookie 一致，但不需要越权、也不会暴露长期凭证。
 */
object AuthLink {
    /** 待处理的 code；Compose 直接观察这个状态 */
    var pendingCode by mutableStateOf<String?>(null)
        private set

    fun offer(code: String?) {
        if (!code.isNullOrBlank()) pendingCode = code
    }

    fun consume(): String? {
        val current = pendingCode
        pendingCode = null
        return current
    }

    fun clear() {
        pendingCode = null
    }
}
