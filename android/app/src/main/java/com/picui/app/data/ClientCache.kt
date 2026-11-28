package com.picui.app.data

import android.content.Context
import com.google.gson.Gson
import java.io.File
import java.lang.reflect.Type

/**
 * 轻量响应缓存：把接口结果按 key 落盘到 cacheDir/client_cache。
 *
 * 目的：冷启动、切换页签时先把上次的数据铺出来，再静默请求网络更新，
 * 避免每次进图库 / 套餐页都对着白屏等接口。
 *
 * 注意：只缓存「能接受短暂过期」的展示型数据（图库首页、套餐列表），
 * 订单、支付、余额这类一律不缓存。
 */
object ClientCache {
    private val gson = Gson()

    private fun dir(ctx: Context) = File(ctx.cacheDir, "client_cache").apply { if (!exists()) mkdirs() }

    private fun file(ctx: Context, key: String) = File(dir(ctx), "$key.json")

    fun <T> put(ctx: Context, key: String, value: T) {
        runCatching { file(ctx, key).writeText(gson.toJson(value)) }
    }

    fun <T> get(ctx: Context, key: String, type: Type): T? = runCatching {
        val f = file(ctx, key)
        if (!f.exists()) null else gson.fromJson<T>(f.readText(), type)
    }.getOrNull()

    /** 缓存写入距今多少分钟；没有缓存返回 Long.MAX_VALUE */
    fun ageMinutes(ctx: Context, key: String): Long = runCatching {
        val f = file(ctx, key)
        if (!f.exists()) Long.MAX_VALUE
        else (System.currentTimeMillis() - f.lastModified()) / 60000L
    }.getOrDefault(Long.MAX_VALUE)

    fun remove(ctx: Context, key: String) {
        runCatching { file(ctx, key).delete() }
    }

    fun clear(ctx: Context) {
        runCatching { dir(ctx).listFiles()?.forEach { it.delete() } }
    }
}
