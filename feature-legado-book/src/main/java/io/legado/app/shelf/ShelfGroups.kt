// S2.2：书架分组 Tab 模型与过滤（沿用 legado book_groups 表，不新建表/不改 schema）
package io.legado.app.shelf

import io.legado.app.data.entities.BookGroup

/** 书架分组 Tab：「全部」+「本地」+ 有内容的自定义分组。 */
data class ShelfTab(
    val id: Long,
    val label: String,
    val isCustom: Boolean = false,
)

/**
 * 计算可见 Tab：
 * - 全部（BookGroup.IdAll = -1）：永远显示（空态也只有它 + 「本地」按需）；
 * - 本地（BookGroup.IdLocal = -2）：仅当库里存在本地书时显示；
 * - 自定义（bookGroupDao.flowAll() 的 groupId >= 0）：show == true 即显示（空组也出现），按 order 升序。
 */
fun buildShelfTabs(
    groups: List<BookGroup>,
    books: List<ShelfBookUi>,
): List<ShelfTab> = buildList {
    add(ShelfTab(BookGroup.IdAll, "全部"))
    if (books.any { it.isLocal }) add(ShelfTab(BookGroup.IdLocal, "本地"))
    groups.asSequence()
        // 自定义分组：show == true 即显示（空组也出现 → 切进去是"这个分组还没有书"空态）
        .filter { it.groupId >= 0 && it.show }
        .sortedBy { it.order }
        .forEach { add(ShelfTab(it.groupId, it.groupName.ifBlank { "分组${it.groupId}" }, isCustom = true)) }
}

/** 按 Tab 过滤（只影响显示，不重排排序；排序由 sortShelf 负责）。 */
fun filterShelfBooks(books: List<ShelfBookUi>, tabId: Long): List<ShelfBookUi> = when (tabId) {
    BookGroup.IdAll -> books
    BookGroup.IdLocal -> books.filter { it.isLocal }
    else -> books.filter { (it.group and tabId) != 0L }
}
