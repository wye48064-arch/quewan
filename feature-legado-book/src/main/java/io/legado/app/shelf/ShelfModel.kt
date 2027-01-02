// S2 Step 1C：Compose 书架 UI 模型与排序（与 Room 实体解耦；字段按 quewan-S2-书库UI规范 §2.3）
package io.legado.app.shelf

import io.legado.app.data.entities.Book
import io.legado.app.help.book.isEpub
import io.legado.app.help.book.isLocal
import java.text.Collator
import java.util.Locale
import kotlin.math.max

/**
 * 书架排序（用户 2027-01-02 21:xx 定稿的三项：最近阅读 / 书名 / 进度）。
 * - 最近阅读 = `durChapterTime` 倒序（Legado 默认，bookshelfSort 0）
 * - 书名 = `name` Collator 中文排序（bookshelfSort 2）
 * - 进度 = 已读章节 `durChapterIndex` 倒序、同章按 `durChapterPos` 倒序（读得越靠后越靠前）
 */
enum class ShelfSort(val label: String) {
    RECENT_READ("最近阅读"),
    NAME("书名"),
    PROGRESS("进度"),
}

/** Compose 书架消费的纯 UI 模型（不持有 Room 实体，字段只留网格/角标所需）。 */
data class ShelfBookUi(
    val bookUrl: String,
    val name: String,
    val author: String,
    val isEpub: Boolean,
    val isLocal: Boolean,
    /** 本地 epub 封面（`externalFiles/covers/{md5}.jpg` 绝对路径）；txt 为 null。 */
    val coverPath: String?,
    val durChapterIndex: Int,
    val durChapterTitle: String,
    val durChapterPos: Int,
    val durChapterTime: Long,
    val totalChapterNum: Int,
    val latestChapterTitle: String,
    val latestChapterTime: Long,
    val lastCheckCount: Int,
    val order: Int,
    /** 所属分组位图（legado `books.group`，自定义分组 groupId >= 0 按位与）。 */
    val group: Long = 0L,
) {
    /** 未读章数（= legado `Book.getUnreadChapterNum()`；0 → 不渲染角标）。 */
    val unreadCount: Int
        get() = max(totalChapterNum - durChapterIndex - 1, 0)

    /** 格式标（本地书按文件名后缀判定：EPUB / TXT）。 */
    val formatLabel: String
        get() = if (isEpub) "EPUB" else "TXT"
}

fun Book.toShelfUi(): ShelfBookUi = ShelfBookUi(
    bookUrl = bookUrl,
    name = name.ifBlank { originName.ifBlank { "未命名" } },
    author = author,
    isEpub = isEpub,
    isLocal = isLocal,
    coverPath = getDisplayCover()?.takeIf { it.isNotBlank() },
    durChapterIndex = durChapterIndex,
    durChapterTitle = durChapterTitle.orEmpty(),
    durChapterPos = durChapterPos,
    durChapterTime = durChapterTime,
    totalChapterNum = totalChapterNum,
    latestChapterTitle = latestChapterTitle.orEmpty(),
    latestChapterTime = latestChapterTime,
    lastCheckCount = lastCheckCount,
    order = order,
    group = group,
)

/** 排序（照 legado `BookshelfFragment2.initBooksData`：默认 durChapterTime 倒序 / latestChapterTime 倒序 / 书名 Collator）。 */
fun sortShelf(books: List<ShelfBookUi>, sort: ShelfSort): List<ShelfBookUi> = when (sort) {
    ShelfSort.RECENT_READ -> books.sortedByDescending { it.durChapterTime }
    ShelfSort.NAME -> books.sortedWith(
        compareBy(Collator.getInstance(Locale.CHINA)) { it.name },
    )
    ShelfSort.PROGRESS -> books.sortedWith(
        compareByDescending<ShelfBookUi> { it.durChapterIndex }.thenByDescending { it.durChapterPos },
    )
}
