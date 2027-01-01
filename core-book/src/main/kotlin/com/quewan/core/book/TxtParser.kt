package com.quewan.core.book

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * TXT 解析器：编码探测 + 章节切分。
 *
 * 编码探测顺序（[decodeText]）：
 * 1. BOM（UTF-8 / UTF-16LE / UTF-16BE）；
 * 2. 严格 UTF-8 解码成功 → 直接采用（保住「大量 ASCII + 少量中文」的短 GBK 不被误容）；
 * 3. 严格失败 → 按 UTF-8 + REPLACE 解码并统计替换符 `\uFFFD` 个数 `bad`，
 *    `bad * 200 < bytes.size`（坏字符 < 原始字节数的 0.5%）则采用该 UTF-8 结果；
 * 4. 否则回退 GB18030（GBK / GB2312 的超集）。
 *
 * 章节识别：按行匹配「第…章/节/回/卷/部/集/篇/话」（数字可为阿拉伯 / 全角 / 中文数字，允许空格）、
 * 「序章/楔子/番外…」、英文「Chapter 12 / ch.3」等标题行（行长 ≤ 40 且不含句末标点，
 * 避免误伤正文）；识别不到任何标题时整本作为「正文」一章。
 *
 * 空内容契约：内容为空 / 纯空白时 [splitChapters] 返回空列表，[parse] 返回 0 章，
 * 由统一入口 [BookParser.parse] 抛 [BookParseException]（直调本类需自行判空）。
 */
object TxtParser {

    private val UTF8 = Charsets.UTF_8
    private val UTF16LE = Charsets.UTF_16LE
    private val UTF16BE = Charsets.UTF_16BE
    private val GB18030: Charset = Charset.forName("GB18030")

    private const val MAX_HEADING_LENGTH = 40

    /** 宽松 UTF-8 解码的容忍口径：坏字符数 < 原始字节数的 0.5%（`bad * 200 < bytes.size`）。 */
    private const val BAD_CHAR_DIVISOR = 200

    /** 章节号可用字符：中文数字与量词。 */
    private const val CN_NUMERALS = "零一二三四五六七八九十百千万两"

    private val numberedHeading = Regex("^第[\\s\\u3000]*[0-9０-９$CN_NUMERALS]{1,10}[\\s\\u3000]*[章节回卷部集篇话].*$")
    private val specialHeading = Regex("^(序章|序言|楔子|引子|前言|后序|后记|尾声|终章|番外)([\\s\\u3000:：、.．\\-].*)?$")
    private val englishHeading = Regex("^(chapter|ch\\.)[\\s\\u3000]*\\d{1,4}([\\s\\u3000:：.．\\-].*)?$", RegexOption.IGNORE_CASE)
    private val sentencePunctuation = charArrayOf('。', '！', '？', '!', '?')

    /**
     * 解析 txt 字节：解码 + 切章；无标题时返回单章「正文」。
     * 内容为空 / 纯空白时返回空章节列表（不抛异常），统一入口 [BookParser.parse] 会抛 [BookParseException]。
     */
    fun parse(bytes: ByteArray): ParsedBook {
        val text = decodeText(bytes)
        return ParsedBook(BookFormat.TXT, BookMeta(), splitChapters(text))
    }

    /**
     * 探测编码并解码为字符串：BOM → 严格 UTF-8 → 宽松 UTF-8（坏字符 < 0.5%）→ GB18030。
     * 空字节返回空串。xhtml / ncx / nav 的字节也统一走这里（不按 XML 声明选编码，
     * 保证 Android Expat 与 JVM Xerces 行为一致）。
     */
    fun decodeText(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        bomDecode(bytes)?.let { return it }
        // ① 严格 UTF-8 成功：直接采用（含原文自带 \uFFFD 的情况）
        try {
            return strictDecode(bytes, UTF8)
        } catch (e: CharacterCodingException) {
            // 严格解码失败 → 落到容错分支（e 仅用于控制流）
        }
        // ② 严格失败：容忍零星坏字符（< 原始字节数的 0.5%）
        val utf8 = String(bytes, UTF8)
        val bad = utf8.count { it == '\uFFFD' }
        if (bad * BAD_CHAR_DIVISOR < bytes.size) return utf8
        // ③ GBK / GB2312 的超集兜底
        return String(bytes, GB18030)
    }

    /** 按章节标题切分正文；返回的章节连续编号，内容为空的标题段被丢弃。 */
    fun splitChapters(text: String): List<Chapter> {
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.split('\n')
        val headingLines = lines.indices.filter { isHeading(lines[it]) }

        if (headingLines.isEmpty()) {
            val single = normalized.trim()
            return if (single.isEmpty()) emptyList() else listOf(Chapter(0, "正文", single))
        }

        val raw = ArrayList<Pair<String, String>>()
        // 首个标题之前的引子：内容足够长才单独成章（短书名/作者行丢弃）
        val preamble = lines.subList(0, headingLines.first()).joinToString("\n").trim()
        if (preamble.length > 50) {
            raw.add("前言" to preamble)
        }
        headingLines.forEachIndexed { i, start ->
            val end = headingLines.getOrElse(i + 1) { lines.size }
            val title = lines[start].trim()
            val content = lines.subList(start + 1, end).joinToString("\n").trim()
            if (content.isNotEmpty()) {
                raw.add(title to content)
            }
        }
        if (raw.isEmpty()) {
            // 只有标题没有正文：整体兜底为单章
            return listOf(Chapter(0, "正文", normalized.trim()))
        }
        return raw.mapIndexed { index, (title, content) -> Chapter(index, title, content) }
    }

    private fun isHeading(line: String): Boolean {
        val t = line.trim()
        if (t.isEmpty() || t.length > MAX_HEADING_LENGTH) return false
        if (t.any { it in sentencePunctuation }) return false
        return numberedHeading.matches(t) || specialHeading.matches(t) || englishHeading.matches(t)
    }

    /** BOM 分支解码；无 BOM 返回 null。 */
    private fun bomDecode(bytes: ByteArray): String? {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, UTF8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, UTF16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, UTF16BE)
        }
        return null
    }

    private fun strictDecode(bytes: ByteArray, charset: Charset): String {
        val decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return decoder.decode(ByteBuffer.wrap(bytes)).toString()
    }
}
