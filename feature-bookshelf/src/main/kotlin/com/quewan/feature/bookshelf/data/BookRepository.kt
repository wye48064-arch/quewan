package com.quewan.feature.bookshelf.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.quewan.core.book.BookFormat
import com.quewan.core.book.EpubParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** 单次导入结果。 */
sealed interface ImportResult {
    data class Added(val book: Book) : ImportResult
    data class Duplicate(val title: String) : ImportResult
    data class Unsupported(val name: String) : ImportResult
    data class Failed(val name: String, val reason: String) : ImportResult
}

/**
 * 书架仓库（S2-1）：书籍元数据 + 本地文件入库。
 *
 * - 存储：`files/bookshelf/books.json`（版本化 JSON，原子写：先写 .tmp 再 rename）；
 * - 文件：`files/bookshelf/files/{id}.{ext}`（导入即复制进私有目录，不依赖 SAF 授权持久性）；
 * - 读写串行化：Mutex 保护「改文件 + 改索引」；[books] 为只读 StateFlow 供 UI 订阅。
 *
 * 架构说明：S2 起步阶段不引入 Room（零新依赖）。对外统一经 [BookRepository] 读写，
 * 后续若换 Room 只需替换本类内部实现，UI 无感。
 */
class BookRepository private constructor(private val context: Context) {

    private val shelfDir = File(context.filesDir, "bookshelf")
    private val filesDir = File(shelfDir, "files")
    private val indexFile = File(shelfDir, "books.json")
    private val mutex = Mutex()

    private val _books = MutableStateFlow(loadFromDisk())
    val books: StateFlow<List<Book>> = _books.asStateFlow()

    /**
     * 从 SAF Uri 导入一本书：识别格式 → 复制到私有目录 → 写索引。
     * 整个过程在 IO 线程执行；失败不会留下半成品（临时文件已清理、索引不改）。
     */
    suspend fun importFromUri(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(resolver, uri)
        val format = detectFormat(displayName, resolver.getType(uri))
            ?: return@withContext ImportResult.Unsupported(displayName ?: uri.toString())
        val originalName = displayName ?: "未命名.${format.ext}"
        val title = cleanTitle(originalName)
        val declaredSize = querySize(resolver, uri)

        mutex.withLock {
            // 去重规则：同名同大小（大小未知时退化为同名）视为重复导入
            val duplicate = _books.value.any {
                it.originalName == originalName && (declaredSize == null || declaredSize <= 0 || it.fileSize == declaredSize)
            }
            if (duplicate) return@withLock ImportResult.Duplicate(title)

            filesDir.mkdirs()
            val id = UUID.randomUUID().toString()
            val storedName = "$id.${format.ext}"
            val temp = File(filesDir, "$storedName.part")
            val target = File(filesDir, storedName)
            try {
                val input = resolver.openInputStream(uri)
                    ?: return@withLock ImportResult.Failed(originalName, "无法读取文件")
                input.use { source ->
                    temp.outputStream().use { sink -> source.copyTo(sink, 64 * 1024) }
                }
                if (!temp.renameTo(target)) {
                    temp.delete()
                    return@withLock ImportResult.Failed(originalName, "文件写入失败")
                }
            } catch (e: Exception) {
                temp.delete()
                target.delete()
                return@withLock ImportResult.Failed(originalName, e.message ?: "复制失败")
            }

            // S2-2：epub 落盘后顺手解析元信息（书名/作者），解析失败不影响导入；
            // 大文件（>8MB）跳过解析，避免整本拉进堆；书名仍为空时退回文件名清洗值。txt 不做额外解析。
            val parsedMeta = if (format == BookFormat.EPUB && target.length() <= META_PARSE_MAX_BYTES) {
                runCatching { EpubParser.parseMetadata(target.readBytes()) }.getOrNull()
            } else {
                null
            }
            val parsedTitle = parsedMeta?.title?.takeIf { it.isNotBlank() }
            val parsedAuthor = parsedMeta?.author?.takeIf { it.isNotBlank() }.orEmpty()

            val now = System.currentTimeMillis()
            val book = Book(
                id = id,
                title = parsedTitle ?: title,
                author = parsedAuthor,
                format = format,
                fileName = storedName,
                originalName = originalName,
                fileSize = target.length(),
                addedAt = now,
            )
            val updated = _books.value + book
            if (!persist(updated)) {
                target.delete()
                return@withLock ImportResult.Failed(originalName, "保存书架失败")
            }
            _books.value = updated
            ImportResult.Added(book)
        }
    }

    /** 删除书籍：同时删除本地文件与索引条目。 */
    suspend fun delete(bookId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val book = _books.value.firstOrNull { it.id == bookId } ?: return@withLock
            bookFile(book).delete()
            val updated = _books.value.filterNot { it.id == bookId }
            if (persist(updated)) {
                _books.value = updated
            }
        }
    }

    /**
     * 元信息回填（S2-2）：仅当传入值非空且与现值不同才更新并落盘。
     * 场景：详情页解析出真实书名/作者后，把书架条目从「文件名清洗值」纠正为真书名。
     */
    suspend fun updateMetadata(bookId: String, title: String? = null, author: String? = null) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val current = _books.value.firstOrNull { it.id == bookId } ?: return@withLock
                val newTitle = title?.takeIf { it.isNotBlank() }?.takeIf { it != current.title } ?: current.title
                val newAuthor = author?.takeIf { it.isNotBlank() }?.takeIf { it != current.author } ?: current.author
                if (newTitle == current.title && newAuthor == current.author) return@withLock
                val updatedBook = current.copy(title = newTitle, author = newAuthor)
                val updated = _books.value.map { if (it.id == bookId) updatedBook else it }
                if (persist(updated)) {
                    _books.value = updated
                }
            }
        }
    }

    /** 本地文件句柄（供详情页 / 阅读器读取并解析）。 */
    fun bookFile(book: Book): File = File(filesDir, book.fileName)

    // ---------------------------------------------------------------- 索引读写

    private fun loadFromDisk(): List<Book> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val root = JSONObject(indexFile.readText())
            val arr = root.optJSONArray("books") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val fileName = o.optString("fileName")
                    // 文件丢失的条目直接跳过（自愈，避免书架出现打不开的空壳）
                    if (id.isBlank() || fileName.isBlank() || !File(filesDir, fileName).exists()) continue
                    val format = runCatching { BookFormat.valueOf(o.optString("format", "TXT")) }
                        .getOrDefault(BookFormat.TXT)
                    add(
                        Book(
                            id = id,
                            title = o.optString("title", "未命名"),
                            author = o.optString("author", ""),
                            format = format,
                            fileName = fileName,
                            originalName = o.optString("originalName", ""),
                            fileSize = o.optLong("fileSize", 0L),
                            addedAt = o.optLong("addedAt", 0L),
                            lastReadAt = o.optLong("lastReadAt", 0L),
                            progressPercent = o.optDouble("progressPercent", 0.0).toFloat(),
                            progressChapterIndex = o.optInt("progressChapterIndex", 0),
                            progressChapterTitle = o.optString("progressChapterTitle", ""),
                            progressCharOffset = o.optInt("progressCharOffset", 0),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    /** 原子落盘：写临时文件后 rename 覆盖；失败返回 false 并保留原索引。 */
    private fun persist(list: List<Book>): Boolean = runCatching {
        shelfDir.mkdirs()
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("title", b.title)
                    put("author", b.author)
                    put("format", b.format.name)
                    put("fileName", b.fileName)
                    put("originalName", b.originalName)
                    put("fileSize", b.fileSize)
                    put("addedAt", b.addedAt)
                    put("lastReadAt", b.lastReadAt)
                    put("progressPercent", b.progressPercent.toDouble())
                    put("progressChapterIndex", b.progressChapterIndex)
                    put("progressChapterTitle", b.progressChapterTitle)
                    put("progressCharOffset", b.progressCharOffset)
                },
            )
        }
        val root = JSONObject().apply {
            put("version", 1)
            put("books", arr)
        }
        val tmp = File(shelfDir, "books.json.tmp")
        tmp.writeText(root.toString())
        if (!tmp.renameTo(indexFile)) {
            indexFile.delete()
            if (!tmp.renameTo(indexFile)) return false
        }
        true
    }.getOrDefault(false)

    // ---------------------------------------------------------------- SAF 辅助

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? =
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()

    private fun querySize(resolver: ContentResolver, uri: Uri): Long? =
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
            }
        }.getOrNull()

    /** 依扩展名优先、MIME 兜底识别格式；不支持返回 null。 */
    private fun detectFormat(name: String?, mime: String?): BookFormat? {
        val ext = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return when {
            ext == "txt" -> BookFormat.TXT
            ext == "epub" -> BookFormat.EPUB
            mime.equals("text/plain", ignoreCase = true) -> BookFormat.TXT
            mime.equals("application/epub+zip", ignoreCase = true) -> BookFormat.EPUB
            else -> null
        }
    }

    /** 文件名去扩展名、下划线转空格、去首尾空白；空则「未命名」。 */
    private fun cleanTitle(fileName: String): String {
        val noExt = fileName.substringBeforeLast('.', fileName)
        return noExt.replace('_', ' ').trim().ifBlank { "未命名" }
    }

    companion object {
        /** 导入时 epub 元信息解析上限：超过 8MB 跳过解析（书名沿用文件名清洗值）。 */
        private const val META_PARSE_MAX_BYTES = 8L * 1024 * 1024

        fun create(context: Context): BookRepository = BookRepository(context.applicationContext)
    }
}

/** 进程级单例入口（无 DI 框架，与 S1 的 DataStore 手动持有方式一致）。 */
object BookshelfRepositoryProvider {
    @Volatile
    private var instance: BookRepository? = null

    fun get(context: Context): BookRepository =
        instance ?: synchronized(this) {
            instance ?: BookRepository.create(context).also { instance = it }
        }
}
