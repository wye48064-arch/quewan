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

    /** 更新目录（本地书重解析；照 ReadBookViewModel.loadChapterListAwait 本地分支）。返回 (成功, 失败)。 */
    suspend fun updateToc(bookUrls: List<String>): Pair<Int, Int> = withContext(Dispatchers.IO) {
        var ok = 0
        var fail = 0
        bookUrls.forEach { url ->
            kotlin.runCatching {
                val book = appDb.bookDao.getBook(url) ?: error("book not found")
                val chapters = LocalBook.getChapterList(book)
                appDb.bookChapterDao.delByBook(book.bookUrl)
                appDb.bookChapterDao.insert(*chapters.toTypedArray())
                appDb.bookDao.update(book)
            }.onSuccess { ok++ }.onFailure { fail++ }
        }
        ok to fail
    }

    /** 批量删除（书架管理）。返回成功条数。 */
    suspend fun deleteMany(bookUrls: List<String>): Int {
        var n = 0
        bookUrls.forEach { if (delete(it)) n++ }
        return n
    }

    /** 批量加分组（按位或，保留原有分组）。 */
    suspend fun addToGroup(bookUrls: List<String>, groupId: Long): Int = withContext(Dispatchers.IO) {
        var n = 0
        bookUrls.forEach { url ->
            kotlin.runCatching {
                val book = appDb.bookDao.getBook(url) ?: return@runCatching
                book.group = book.group or groupId
                appDb.bookDao.update(book)
                n++
            }
        }
        n
    }

    /** 批量「移动到分组」：直接设置 books.group = groupId（0 = 移出分组）。 */
    suspend fun setGroup(bookUrls: List<String>, groupId: Long): Int = withContext(Dispatchers.IO) {
        var n = 0
        bookUrls.forEach { url ->
            kotlin.runCatching {
                val book = appDb.bookDao.getBook(url) ?: return@runCatching
                book.group = groupId
                appDb.bookDao.update(book)
                n++
            }
        }
        n
    }

    // ---------------------------------------------------------------- 书单（JSON）导出 / 导入

    data class ShelfExportRow(
        val bookUrl: String,
        val name: String,
        val author: String,
        val group: Long,
        val groupName: String,
    )

    /** 导出书单 JSON（`[{bookUrl,name,author,group,groupName}]`）到 SAF uri。返回条数。 */
    suspend fun exportShelf(context: Context, uri: Uri, rows: List<ShelfExportRow>): Int =
        withContext(Dispatchers.IO) {
            val arr = org.json.JSONArray()
            rows.forEach { r ->
                arr.put(
                    org.json.JSONObject()
                        .put("bookUrl", r.bookUrl)
                        .put("name", r.name)
                        .put("author", r.author)
                        .put("group", r.group)
                        .put("groupName", r.groupName),
                )
            }
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(arr.toString(2).toByteArray(Charsets.UTF_8))
            } ?: error("无法写入导出文件")
            rows.size
        }

    /**
     * 导入书单：按 bookUrl 命中已有书 → 用 group（或 groupName 查到的 groupId）更新分组；
     * 未命中的跳过（不写脏数据）。返回 (更新数, 跳过数)。
     */
    suspend fun importShelf(context: Context, uri: Uri): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use {
            it.readBytes().toString(Charsets.UTF_8)
        } ?: error("无法读取书单")
        val arr = org.json.JSONArray(text)
        var updated = 0
        var skipped = 0
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("bookUrl")
            val book = if (url.isNotBlank()) appDb.bookDao.getBook(url) else null
            if (book == null) { skipped++; continue }
            var gid = o.optLong("group", 0L)
            if (gid == 0L) {
                val name = o.optString("groupName")
                if (name.isNotBlank()) gid = appDb.bookGroupDao.getByName(name)?.groupId ?: 0L
            }
            if (gid <= 0L) { skipped++; continue }
            book.group = gid
            appDb.bookDao.update(book)
            updated++
        }
        updated to skipped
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
