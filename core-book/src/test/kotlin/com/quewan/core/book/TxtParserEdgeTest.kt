package com.quewan.core.book

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

/**
 * TXT 解析器边界用例（S2-2 验收点：编码探测 UTF-8 / GBK / UTF-16 BOM 与切章正确）。
 *
 * 现有 [TxtParserTest] 覆盖正常流，本文件覆盖编码边界、换行归一、标题边界与空内容兜底。
 * 用例命名带需求点，便于需求变更时按名称定位要改的条目。
 */
class TxtParserEdgeTest {

    // ------------------------------------------------------------ 编码探测

    @Test
    fun `UTF-16LE BOM 文本可解码并正常切章`() {
        val body = "第一章 起\n内容甲\n"
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + body.toByteArray(Charsets.UTF_16LE)
        val book = TxtParser.parse(bytes)
        assertEquals(listOf("第一章 起"), book.chapters.map { it.title })
        assertEquals("内容甲", book.chapters.single().content)
    }

    @Test
    fun `UTF-16BE BOM 文本可解码并正常切章`() {
        val body = "第一章 起\n内容甲\n"
        val bytes = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + body.toByteArray(Charsets.UTF_16BE)
        val book = TxtParser.parse(bytes)
        assertEquals(listOf("第一章 起"), book.chapters.map { it.title })
        assertEquals("内容甲", book.chapters.single().content)
    }

    @Test
    fun `GBK 生僻标点区不出现乱码`() {
        val punct = "——……「」『』《》【】※★～·"
        val text = "第一章 标点\n　$punct\n"
        val bytes = text.toByteArray(Charset.forName("GBK"))
        // 前置条件校验：这份字节不是合法 UTF-8，必须走 GB18030 兜底分支
        assertTrue(runCatching { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)) }.isFailure)
        val book = TxtParser.parse(bytes)
        assertEquals("第一章 标点", book.chapters.single().title)
        assertEquals(punct, book.chapters.single().content)
    }

    @Test
    fun `GB18030 四字节生僻字（非 BMP）解码不丢失`() {
        val text = "第一章 𠮷\n内容𠮷字\n"
        val bytes = text.toByteArray(Charset.forName("GB18030"))
        val book = TxtParser.parse(bytes)
        assertEquals("第一章 𠮷", book.chapters.single().title)
        assertEquals("内容𠮷字", book.chapters.single().content)
    }

    @Test
    fun `统一入口 BookParser 分发 TXT 且输出 BookFormat 正确`() {
        val book = BookParser.parse(BookFormat.TXT, "第一章 甲\n正文\n".toByteArray(Charsets.UTF_8))
        assertEquals(BookFormat.TXT, book.format)
        assertEquals("第一章 甲", book.chapters.single().title)
    }

    /**
     * 编码探测契约（S2-2 整改）：严格 UTF-8 失败后，只有坏字符 < 原始字节数 0.5%（`bad * 200 < size`）
     * 才容忍为 UTF-8。本用例是「大量 ASCII + 少量中文」的短 GBK 文本 ——
     * 容错判据若写成比例宽松版本或漏掉严格解码前置分支，这里会被误判成 UTF-8 乱码。
     */
    @Test
    fun `短 GBK 文本不被误判为 UTF-8`() {
        val short = "Chapter 1" + "\n" + "中文"
        val bytes = short.toByteArray(Charset.forName("GBK"))
        // 前置：严格 UTF-8 必失败，且 REPLACE 解码的坏字符数很少（仅 2 个中文字 = 4 字节）
        assertTrue(runCatching { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)) }.isFailure)
        assertEquals(short, TxtParser.decodeText(bytes))
    }

    @Test
    fun `章节占位标题契约 fallback 与 isFallback 一致`() {
        assertEquals("第 1 章", ChapterTitleContract.fallback(1))
        assertEquals(String.format(ChapterTitleContract.FALLBACK_FORMAT, 12), ChapterTitleContract.fallback(12))
        assertTrue(ChapterTitleContract.isFallback("第 1 章"))
        assertTrue(ChapterTitleContract.isFallback("  第 12 章  "))
        // 真实标题不得被判为占位：无空格写法、带副标题的写法都要区分开
        assertTrue(!ChapterTitleContract.isFallback("第1章 起点"))
        assertTrue(!ChapterTitleContract.isFallback("第一章 起点"))
        assertTrue(!ChapterTitleContract.isFallback("第 1 章 起点"))
        // 已知局限（P3，设计取舍而非缺陷）：isFallback 只看标题字符串，不区分来源。
        // 若某本书的真实 nav/NCX 标题恰好就是「第 1 章」，也会被判为占位 → UI 弱化权重（降级为同等可读的次要样式）。
        // 如需区分，需让 Chapter 带上「标题来源」字段（toc / h1·h2 / fallback），属 core-book public API 变更，留待 S3 评估。
        assertTrue(ChapterTitleContract.isFallback("第 1 章"))
    }

    // ------------------------------------------------------------ 空内容与兜底

    /**
     * 契约（S2-2 整改后统一）：解析器内部 `TxtParser.parse` 对空内容返回 0 章，
     * 统一出口 `BookParser.parse` 在 `chapters.isEmpty()` 时抛 [BookParseException]。
     * 调用方（书架导入 / 详情页）只需 catch [BookParseException]，不必再判空章节列表。
     */
    @Test
    fun `空文件与纯空白文本经 BookParser 抛 BookParseException`() {
        // 内部行为：TxtParser 仍返回 0 章（不做异常控制流）
        assertTrue(TxtParser.parse(ByteArray(0)).chapters.isEmpty())
        assertTrue(TxtParser.parse("".toByteArray(Charsets.UTF_8)).chapters.isEmpty())
        assertTrue(TxtParser.parse("   \n\n \t \n".toByteArray(Charsets.UTF_8)).chapters.isEmpty())

        // 对外契约：统一出口必须抛 BookParseException
        for (bytes in listOf(ByteArray(0), "".toByteArray(Charsets.UTF_8), "   \n\n \t \n".toByteArray(Charsets.UTF_8))) {
            val e = assertThrows(BookParseException::class.java) { BookParser.parse(BookFormat.TXT, bytes) }
            assertTrue(e.message!!.contains("未解析到正文"))
        }
    }

    @Test
    fun `超过 32MB 的输入在入口直接拒绝`() {
        // 只分配字节，不构造内容：入口检查发生在解析之前，因此不会进入解码/切章
        val tooLarge = ByteArray(BookParser.MAX_PARSE_BYTES + 1)
        val e = assertThrows(BookParseException::class.java) { BookParser.parse(BookFormat.TXT, tooLarge) }
        assertTrue(e.message!!.contains("32MB"))
        // epub 分支同样走出口检查（不依赖格式）
        assertThrows(BookParseException::class.java) { BookParser.parse(BookFormat.EPUB, tooLarge) }
    }

    @Test
    fun `只有标题行没有正文时整体兜底为正文单章`() {
        val book = TxtParser.parse("第一章 开始\n第二章 继续\n".toByteArray(Charsets.UTF_8))
        val chapter = book.chapters.single()
        assertEquals("正文", chapter.title)
        assertEquals("第一章 开始\n第二章 继续", chapter.content)
    }

    @Test
    fun `末尾标题后无正文时该标题段被丢弃且不产生空章`() {
        val book = TxtParser.parse("第一章 甲\n内容甲\n第二章 乙\n".toByteArray(Charsets.UTF_8))
        assertEquals(listOf("第一章 甲"), book.chapters.map { it.title })
        assertEquals("内容甲", book.chapters.single().content)
    }

    // ------------------------------------------------------------ 换行归一

    @Test
    fun `纯 CR 换行与 CRLF 换行均归一为 LF`() {
        val crOnly = TxtParser.parse("第一章 甲\r内容甲一段\r内容甲二段\r第二章 乙\r内容乙\r".toByteArray(Charsets.UTF_8))
        assertEquals(listOf("第一章 甲", "第二章 乙"), crOnly.chapters.map { it.title })
        assertEquals("内容甲一段\n内容甲二段", crOnly.chapters[0].content)

        val crlf = TxtParser.parse("第一章 甲\r\n内容甲一段\r\n\r\n内容甲二段\r\n".toByteArray(Charsets.UTF_8))
        assertEquals("内容甲一段\n\n内容甲二段", crlf.chapters.single().content)
    }

    // ------------------------------------------------------------ 标题识别边界

    @Test
    fun `标题行长度 40 字符阈值边界`() {
        val okBody = "第一章 " + "字".repeat(36) // 4 + 36 = 40，恰好等于阈值
        val tooLong = "第一章 " + "字".repeat(37) // 41，超过阈值

        val okBook = TxtParser.parse("$okBody\n内容\n".toByteArray(Charsets.UTF_8))
        assertEquals(okBody, okBook.chapters.single().title)

        // 超长行不作为标题：整本回退为「正文」单章（标题行留在正文里）
        val longBook = TxtParser.parse("$tooLong\n内容\n".toByteArray(Charsets.UTF_8))
        assertEquals("正文", longBook.chapters.single().title)
        assertTrue(longBook.chapters.single().content.contains(tooLong))
    }

    @Test
    fun `标题行首尾空白与全角冒号变体可识别`() {
        val text = "  第一章：起点  \n内容一\n第12章无空格\n内容二\n"
        val book = TxtParser.parse(text.toByteArray(Charsets.UTF_8))
        assertEquals(listOf("第一章：起点", "第12章无空格"), book.chapters.map { it.title })
        assertEquals(listOf(0, 1), book.chapters.map { it.index })
    }

    @Test
    fun `首章前引子的 50 字符阈值边界`() {
        val exactly50 = TxtParser.parse(("字".repeat(50) + "\n第一章 甲\n内容\n").toByteArray(Charsets.UTF_8))
        assertEquals(listOf("第一章 甲"), exactly50.chapters.map { it.title })

        val over50 = TxtParser.parse(("字".repeat(51) + "\n第一章 甲\n内容\n").toByteArray(Charsets.UTF_8))
        assertEquals(listOf("前言", "第一章 甲"), over50.chapters.map { it.title })
        assertEquals("字".repeat(51), over50.chapters[0].content)
    }

    /**
     * 标题变体（S2-2 整改已支持）：「第 12 章」（空格）、全角数字「第１章」、小写「chapter 4」。
     * 该用例原先因 P2 缺口 @Ignore，整改后启用作为回归用例。
     */
    @Test
    fun `标题空格与全角数字变体应可识别`() {
        val space = TxtParser.parse("第 12 章 空格变体\n内容一\n".toByteArray(Charsets.UTF_8))
        assertEquals(listOf("第 12 章 空格变体"), space.chapters.map { it.title })

        val fullWidth = TxtParser.parse("第１章 全角数字\n内容一\n".toByteArray(Charsets.UTF_8))
        assertEquals(listOf("第１章 全角数字"), fullWidth.chapters.map { it.title })

        val lower = TxtParser.parse("chapter 4 lower\ncontent\n".toByteArray(Charsets.UTF_8))
        assertEquals(listOf("chapter 4 lower"), lower.chapters.map { it.title })
    }

    /**
     * 编码探测契约边界（S2-2 整改）：严格 UTF-8 失败后，`bad * 200 < bytes.size` 才容忍为 UTF-8。
     * 用「N 个 ASCII + GBK 的『中』（D6 D0）」构造切换点：REPLACE 解码恒得 2 个坏字符（bad*200 = 400），
     * 因此 size=401 走容忍分支、size=400 落回 GB18030 —— 两侧各差 1 字节，判定写错任一边都会挂。
     */
    @Test
    fun `UTF-8 容错判据的 0_5 百分比边界两侧各差 1 字节`() {
        val zhGb = "中".toByteArray(Charset.forName("GBK"))
        assertEquals(listOf<Byte>(0xD6.toByte(), 0xD0.toByte()), zhGb.toList())

        fun textOf(asciiCount: Int) =
            ByteArray(asciiCount) { 'a'.code.toByte() } + zhGb

        // size = 401：400 < 401 → 容忍为 UTF-8（结果是 399 个 a + 2 个替换符）
        val tolerated = textOf(399)
        assertEquals(401, tolerated.size)
        assertEquals("a".repeat(399) + "\uFFFD\uFFFD", TxtParser.decodeText(tolerated))

        // size = 400：400 < 400 不成立 → 回退 GB18030（结果是 398 个 a + 「中」）
        val fallback = textOf(398)
        assertEquals(400, fallback.size)
        assertEquals("a".repeat(398) + "中", TxtParser.decodeText(fallback))
    }
}
