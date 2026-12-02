package com.wardrobe.shared.catalog

import java.util.concurrent.ConcurrentHashMap

/** 管理 Android 宿主和 Kuikly 页面之间的会话绑定。 */
object WardrobeRegistry {
    private val sessions = ConcurrentHashMap<String, WardrobeBackend>()

    /** 安装该宿主的独立会话。宿主须在页面销毁时解绑。 */
    fun attach(key: String, backend: WardrobeBackend) {
        sessions[key] = backend
    }

    /** 删除当前宿主会话，避免保留已销毁的宿主。 */
    fun detach(key: String) {
        sessions.remove(key)
    }

    internal fun get(key: String): WardrobeBackend = checkNotNull(sessions[key]) { "找不到衣柜会话。" }
}

internal actual fun wardrobeBackend(key: String): WardrobeBackend = WardrobeRegistry.get(key)
