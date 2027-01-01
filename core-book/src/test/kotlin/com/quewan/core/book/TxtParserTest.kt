package com.quewan.core.book

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class TxtParserTest {

    @Test
    fun `utf8 文本按章节标题切分且空标题段被丢弃`() {
        val text = buildString {
            append("第一卷 初入江湖\n\n")
            append("第一章 起点\n")
            append("       正文甲……\n\n")
            append("第二章 远行\n")
            append("正文乙……\n")
        }
        val book = TxtParser.parse(text.toByteArray(Charsets.UTF_8))
        assertEquals(BookFormat.TXT, book.format)
        assertEquals(listOf("第一章 起点", "第二章 远行"), book.chapters.map { it.title })
        assertEquals("正文甲……", book.chapters[0].content)
        assertEquals("正文乙……", book.chapters[1].content)
        assertEquals(listOf(0, 1), book.chapters.map { it.index })
    }

    @Test
    fun `GBK 编码文本解码不乱码`() {
        val text = "第一章 开始\n中文内容测试，标点也要对：？！\n"
        val bytes = text.toByteArray(Charset.forName("GBK"))
        val book = TxtParser.parse(bytes)
        assertEquals("中文内容测试，标点也要对：？！", book.chapters.single().content)
    }

    @Test
    fun `UTF-8 BOM 被剥离`() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val body = "第一章 序\n内容".toByteArray(Charsets.UTF_8)
        val book = TxtParser.parse(bom + body)
        assertEquals("第一章 序", book.chapters.single().title)
        assertEquals("内容", book.chapters.single().content)
    }

    @Test
    fun `无章节标题时整本作为正文一章`() {
        val text = "这是一段没有章节标题的散文。\r\n第二段内容。\r\n"
        val book = TxtParser.parse(text.toByteArray(Charsets.UTF_8))
        val chapter = book.chapters.single()
        assertEquals("正文", chapter.title)
        assertEquals("这是一段没有章节标题的散文。\n第二段内容。", chapter.content)
    }

    @Test
    fun `短书名页丢弃而长引子单独成章`() {
        val shortPreamble = "书名\n作者：某某\n\n第一章 开始\n内容一\n"
        val book1 = TxtParser.parse(shortPreamble.toByteArray(Charsets.UTF_8))
        assertEquals(listOf("第一章 开始"), book1.chapters.map { it.title })

        val longPreamble = "内容".repeat(40) + "\n\n第一章 开始\n内容一\n"
        val book2 = TxtParser.parse(longPreamble.toByteArray(Charsets.UTF_8))
        assertEquals(listOf("前言", "第一章 开始"), book2.chapters.map { it.title })
    }

    @Test
    fun `句末带标点的长段落不误判为标题`() {
        val text = "第一章 开始\n" +
            "第一章讲的是主角第一次离开村子，路上遇到了很多人，这一段本身就是正文。\n" +
            "第二章 继续\n结束。\n"
        val book = TxtParser.parse(text.toByteArray(Charsets.UTF_8))
        assertEquals(listOf("第一章 开始", "第二章 继续"), book.chapters.map { it.title })
        assertTrue(book.chapters[0].content.contains("主角第一次离开村子"))
    }

    @Test
    fun `楔子与番外等特殊标题可识别`() {
        val text = "楔子\n很久以前。\n\n第一章 正文\n内容。\n\n番外 一\n番外内容。\n"
        val book = TxtParser.parse(text.toByteArray(Charsets.UTF_8))
        assertEquals(listOf("楔子", "第一章 正文", "番外 一"), book.chapters.map { it.title })
    }
}
