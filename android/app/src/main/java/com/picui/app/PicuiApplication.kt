package com.picui.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import com.picui.app.data.ApiClient
import com.picui.app.data.PicuiRepository
import com.picui.app.data.TokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PicuiApplication : Application(), ImageLoaderFactory {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var tokenStore: TokenStore
        private set

    lateinit var repository: PicuiRepository
        private set

    override fun onCreate() {
        super.onCreate()
        tokenStore = TokenStore(this)
        repository = PicuiRepository(tokenStore)

        ApiClient.setTokenProvider { tokenStore.cachedToken }

        appScope.launch { tokenStore.loadCache() }
    }

    /**
     * 全局图片加载器：图库「离线缓存全部」依赖这里的磁盘缓存。
     *
     * - 磁盘缓存 1GB（默认 250MB，几千张图根本装不下）
     * - respectCacheHeaders(false)：CDN 若返回 no-cache 也会照样落盘，
     *   否则「离线缓存」在部分图源上完全失效
     * - 命中磁盘缓存时 Coil 不会再发网络请求，天然实现「只校验是否已有这张图」
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(1024L * 1024L * 1024L)
                .build()
        }
        .respectCacheHeaders(false)
        .build()
}
