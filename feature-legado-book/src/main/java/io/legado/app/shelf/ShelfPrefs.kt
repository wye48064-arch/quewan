// S2.2：书架偏好（持久化到 legado AppConfig / SharedPreferences，杀进程后保持）
package io.legado.app.shelf

import io.legado.app.help.config.AppConfig

object ShelfPrefs {

    /** 排序：0 最近阅读 / 1 书名 / 2 进度（复用 AppConfig.bookshelfSort 槽位，当前 UI 独占）。 */
    fun sort(): ShelfSort = when (AppConfig.bookshelfSort) {
        1 -> ShelfSort.NAME
        2 -> ShelfSort.PROGRESS
        else -> ShelfSort.RECENT_READ
    }

    fun setSort(value: ShelfSort) {
        AppConfig.bookshelfSort = when (value) {
            ShelfSort.RECENT_READ -> 0
            ShelfSort.NAME -> 1
            ShelfSort.PROGRESS -> 2
        }
    }

    /** 列数：1 = 单列；3 = 三列（默认）。复用 AppConfig.bookshelfLayout（1 → 单列，其余 → 三列）。 */
    fun columns(): Int = if (AppConfig.bookshelfLayout == 1) 1 else 3

    fun setColumns(value: Int) {
        AppConfig.bookshelfLayout = if (value == 1) 1 else 3
    }

    /** 显示书名（legado showBookname：2 = 不显示）。 */
    fun showName(): Boolean = AppConfig.showBookname != 2

    fun setShowName(show: Boolean) {
        AppConfig.showBookname = if (show) 0 else 2
    }

    /** 显示未读角标（legado showUnread）。 */
    fun showUnread(): Boolean = AppConfig.showUnread

    fun setShowUnread(show: Boolean) {
        AppConfig.showUnread = show
    }
}
