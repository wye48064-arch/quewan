package com.quewan.core.book

/** 电子书格式（[ext] 用于导入落盘扩展名与格式识别）。 */
enum class BookFormat(val ext: String) {
    TXT("txt"),
    EPUB("epub"),
}

/** 解析出的书籍元信息（字段缺失为 null）。 */
data class BookMeta(
    val title: String? = null,
    val author: String? = null,
)

/**
 * 章节（[index] 从 0 起，连续编号）。
 * [content] 为纯文本正文，不含标题行；段落之间以空行分隔。
 */
data class Chapter(
    val index: Int,
    val title: String,
    val content: String,
)

/** 一本书的解析结果。 */
data class ParsedBook(
    val format: BookFormat,
    val meta: BookMeta,
    val chapters: List<Chapter>,
)

/** 解析失败（文件损坏 / 结构缺失 / 无正文）。 */
class BookParseException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/**
 * 章节占位标题契约：没有目录 / h1·h2 标题时生成的「第 N 章」回退文案。
 * 由 core-book 单点产出，前端（详情页 / 目录）用 [isFallback] 判断标题是否仍是占位，
 * 从而在元信息回填后知道有没有拿到真实标题 —— 不必各自硬编码格式字符串。
 */
object ChapterTitleContract {

    /** 占位标题格式，`String.format(FALLBACK_FORMAT, index)` == [fallback]。 */
    const val FALLBACK_FORMAT: String = "第 %d 章"

    private val FALLBACK_REGEX = Regex("^第 \\d+ 章$")

    /** 生成第 [index] 章（1 起）的占位标题。 */
    fun fallback(index: Int): String = "第 $index 章"

    /** 判断 [title] 是否为占位标题（trim 后精确等于 `第 N 章`）。 */
    fun isFallback(title: String): Boolean = FALLBACK_REGEX.matches(title.trim())
}

/** 解析统一入口：按格式分发，异常统一收敛为 [BookParseException]。 */
object BookParser {

    /** 单文件解析字节上限（32MB）：超过直接拒绝，避免解析期 OOM（前端导入前也应据此预检）。 */
    const val MAX_PARSE_BYTES: Int = 32 * 1024 * 1024

    /**
     * 统一出口契约：
     * 1. `bytes.size > [MAX_PARSE_BYTES]` → 抛「文件过大」；
     * 2. 任何解析器内部异常（ZipException / SAXException / IOException 等）→ 包装为 [BookParseException]；
     * 3. 解析成功但 `chapters.isEmpty()`（空文件 / 纯空白 / 只有标题无正文）→ 抛 [BookParseException]。
     */
    @Throws(BookParseException::class)
    fun parse(format: BookFormat, bytes: ByteArray): ParsedBook {
        if (bytes.size > MAX_PARSE_BYTES) {
            throw BookParseException("文件过大（超过 32MB），暂不支持解析")
        }
        val book = try {
            when (format) {
                BookFormat.TXT -> TxtParser.parse(bytes)
                BookFormat.EPUB -> EpubParser.parse(bytes)
            }
        } catch (e: BookParseException) {
            throw e
        } catch (e: Exception) {
            throw BookParseException(e.message ?: "解析失败", e)
        }
        if (book.chapters.isEmpty()) {
            throw BookParseException("文件为空或未解析到正文")
        }
        return book
    }
}
