package com.quewan.core.model

/**
 * 全局路由 key。S1 只有顶层页面；阅读/播放等沉浸式页面
 * 由各 feature 在自己的模块内注册带前缀的路由（如 "reader/123"）。
 */
object RouteKey {
    const val BOOKSHELF = "bookshelf"
    const val AUDIO = "audio"
    const val VIDEO = "video"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    /** 书库设置二级页（feature-legado-book 提供：TXT 规则/替换/书签/阅读记录/备份/关于）。 */
    const val BOOK_SETTINGS = "book_settings"

    /**
     * 沉浸式路由前缀扩展点（预留）：
     * 阅读页 / 播放页等全屏页面命中前缀时，app 壳隐藏底栏。
     * feature 新增沉浸式页面时在此追加前缀即可。
     */
    private val immersiveRoutePrefixes: List<String> = listOf(
        "reader/",
        "player/",
        // S2.3：设置 / 书库设置 是二级内容页，不显示悬浮底栏（否则挡住设置项）
        "settings",
        "book_settings",
    )

    /** 判断路由是否为沉浸式页面（底栏需要隐藏）。 */
    fun isImmersiveRoute(route: String?): Boolean =
        route != null && immersiveRoutePrefixes.any { route.startsWith(it) }
}
