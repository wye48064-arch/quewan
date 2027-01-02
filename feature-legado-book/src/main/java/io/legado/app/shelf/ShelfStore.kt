// S2 Step 1C：书架数据动作（导入 / 删除）——只调 legado 现成入口，不写任何解析器
package io.legado.app.shelf

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.legado.app.data.appDb
import io.legado.app.model.localBook.LocalBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 一次多选导入的汇总（仅用于 Toast 文案）。 */
data class ShelfImportResult(val added: Int, val failed: Int)

object ShelfStore {

    private const val IMPORT_DIR = "legado_book/import"

    /**
     * SAF 多选 uri → 复制到 app 私有目录 `files/legado_book/import/<文件名>` → `LocalBook.importFile`
     * → 章节预解析（照 legado `ReadBookViewModel.loadChapterListAwait` 本地分支的三步）。
     *
     * 为什么先复制：SAF 授权不持久（进程重启后 content:// 可能失效），私有目录副本
     * 与 1A-2 自检路径一致（`Uri.fromFile`），`Book.bookUrl` 落成绝对路径，删除时由
     * `LocalBook.deleteBook(book, deleteOriginal = true)` 一并清掉。
     */
    suspend fun import(context: Context, uris: List<Uri>): ShelfImportResult = withContext(Dispatchers.IO) {
        var added = 0
        var failed = 0
        val dir = File(context.filesDir, IMPORT_DIR).apply { mkdirs() }
        uris.forEach { uri ->
            val displayName = queryDisplayName(context, uri)
            kotlin.runCatching {
                val name = sanitize(displayName) ?: "book_${System.currentTimeMillis()}.txt"
                val target = uniqueFile(dir, name)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
                } ?: error("无法读取所选文件")
                // 入库（内部 bookDao.insert；epub 顺带解析书名/作者/封面）
                val book = LocalBook.importFile(Uri.fromFile(target))
                // 目录预解析：失败不影响"已导入"（照 legado，首次打开阅读器还会再解析一次）
                kotlin.runCatching {
                    val chapters = LocalBook.getChapterList(book)
                    appDb.bookChapterDao.delByBook(book.bookUrl)
                    appDb.bookChapterDao.insert(*chapters.toTypedArray())
                    appDb.bookDao.update(book)
                }
                added++
            }.onFailure {
                failed++
            }
        }
        ShelfImportResult(added = added, failed = failed)
    }

    /** 删除：先清缓存/封面/原文件（`deleteOriginal = true`），再删库行 → Room Flow 自动刷新。 */
    suspend fun delete(bookUrl: String): Boolean = withContext(Dispatchers.IO) {
        kotlin.runCatching {
            val book = appDb.bookDao.getBook(bookUrl) ?: return@runCatching false
            LocalBook.deleteBook(book, deleteOriginal = true)
            appDb.bookDao.delete(book)
            true
        }.getOrDefault(false)
    }

    // ---------------------------------------------------------------- 内部工具

    private fun queryDisplayName(context: Context, uri: Uri): String? = kotlin.runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()

    /** 只留文件名（防路径穿越）+ 去非法字符；无扩展名补 .txt。 */
    private fun sanitize(name: String?): String? {
        val base = name?.substringAfterLast('/')?.substringAfterLast('\\')?.trim().orEmpty()
        if (base.isEmpty()) return null
        val cleaned = base.replace(Regex("[\\\\:*?\"<>|\\u0000-\\u001F]"), "_")
        return if (cleaned.contains('.')) cleaned else "$cleaned.txt"
    }

    private fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val stem = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        var i = 1
        while (f.exists()) {
            f = File(dir, "${stem}_${i++}.$ext")
        }
        return f
    }
}
