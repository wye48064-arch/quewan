package com.quewan.core.book

/**
 * XHTML → 纯文本提取（正则实现，不依赖 HTML 解析器；epub 章节均为良构 XHTML）。
 *
 * 段落契约（下游排版依赖）：
 * - 块级结束标签（p / div / h1-6 / li / tr / blockquote / section …）→ 段落分隔，文本恒为 `"\n\n"`；
 * - `<br>` → 行内换行，文本为 `"\n"`；
 * - 因此 `<p>甲</p><p>乙</p>` → `甲\n\n乙`（段落之间恒为一个空行），`甲<br/>乙` → `甲\n乙`。
 *
 * 规则：
 * - 去掉 head / script / style / 注释；
 * - 上述换行替换后剥掉其余标签；实体解码（命名实体常用集 + 十进制/十六进制数字实体）；
 * - 行内首尾空白裁剪、连续空行合并为一个空行。
 */
object HtmlText {

    private val commentRegex = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    private val headRegex = Regex("<head\\b[^>]*>.*?</head\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val scriptRegex = Regex("<script\\b[^>]*>.*?</script\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val styleRegex = Regex("<style\\b[^>]*>.*?</style\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val brRegex = Regex("<br\\b[^>]*/?>", RegexOption.IGNORE_CASE)
    private val blockEndRegex = Regex(
        "</(p|div|h[1-6]|li|tr|blockquote|section|article|header|footer|pre|table|ul|ol|dd|dt|figcaption)\\s*>",
        RegexOption.IGNORE_CASE,
    )
    private val tagRegex = Regex("<[^>]+>")
    private val titleHRegex = Regex("<h[1-2]\\b[^>]*>(.*?)</h[1-2]\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val titleTagRegex = Regex("<title\\b[^>]*>(.*?)</title\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val numericEntityRegex = Regex("&#(x?)([0-9a-fA-F]+);")
    private val whitespaceRegex = Regex("[ \\t\\u00A0]+")

    /** 提取正文纯文本（段落间恒为一个空行，见类注释的段落契约）。 */
    fun extract(html: String): String {
        var s = html
        s = commentRegex.replace(s, "")
        s = headRegex.replace(s, "")
        s = scriptRegex.replace(s, "")
        s = styleRegex.replace(s, "")
        s = brRegex.replace(s, "\n")
        // 块级结束标签 = 段落边界（与 br 的行内换行区分）
        s = blockEndRegex.replace(s, "\n\n")
        s = tagRegex.replace(s, "")
        s = decodeEntities(s)
        s = s.replace('\u00A0', ' ').replace("\r\n", "\n").replace('\r', '\n')

        val builder = StringBuilder()
        var blankPending = false
        for (rawLine in s.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                if (builder.isNotEmpty()) blankPending = true
                continue
            }
            if (blankPending) {
                builder.append('\n')
                blankPending = false
            }
            if (builder.isNotEmpty()) builder.append('\n')
            builder.append(line)
        }
        return builder.toString()
    }

    /** 取章节标题：优先 h1/h2，其次 `<title>`；取不到返回 null。 */
    fun extractTitle(html: String): String? {
        titleHRegex.find(html)?.groupValues?.get(1)?.let { plainInline(it) }
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }
        titleTagRegex.find(html)?.groupValues?.get(1)?.let { plainInline(it) }
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }
        return null
    }

    /** 行内片段转纯文本：剥标签 + 解码实体 + 空白折叠成单空格。 */
    fun plainInline(htmlFragment: String): String {
        val stripped = tagRegex.replace(htmlFragment, "")
        val decoded = decodeEntities(stripped)
        return whitespaceRegex.replace(decoded.replace('\u00A0', ' '), " ").trim()
    }

    /** 实体解码：命名实体（重音符号等常用集）→ 数字实体 → `&amp;` 最后处理（避免二次解码）。 */
    fun decodeEntities(text: String): String {
        if ('&' !in text) return text
        var s = text
        for ((name, value) in NAMED_ENTITIES) {
            if (s.contains(name)) s = s.replace(name, value)
        }
        s = numericEntityRegex.replace(s) { match ->
            val isHex = match.groupValues[1] == "x"
            val code = match.groupValues[2].toIntOrNull(if (isHex) 16 else 10)
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
        }
        return s
    }

    private val NAMED_ENTITIES: List<Pair<String, String>> = listOf(
        "&nbsp;" to " ",
        "&lt;" to "<",
        "&gt;" to ">",
        "&quot;" to "\"",
        "&apos;" to "'",
        "&hellip;" to "…",
        "&mdash;" to "—",
        "&ndash;" to "–",
        "&ldquo;" to "“",
        "&rdquo;" to "”",
        "&lsquo;" to "‘",
        "&rsquo;" to "’",
        "&middot;" to "·",
        "&copy;" to "©",
        "&times;" to "×",
        "&divide;" to "÷",
        "&emsp;" to " ",
        "&ensp;" to " ",
        "&thinsp;" to " ",
        "&amp;" to "&",
    )
}
