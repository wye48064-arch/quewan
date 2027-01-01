package com.quewan.core.book

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EpubParserTest {

    private fun buildEpub(
        opfHrefForSecond: String = "text/chapter2.xhtml",
        withNav: Boolean = false,
    ): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            fun put(name: String, content: String, stored: Boolean = false) {
                val bytes = content.toByteArray(Charsets.UTF_8)
                val entry = ZipEntry(name)
                if (stored) {
                    entry.method = ZipEntry.STORED
                    entry.size = bytes.size.toLong()
                    entry.compressedSize = bytes.size.toLong()
                    entry.crc = CRC32().apply { update(bytes) }.value
                }
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }

            put("mimetype", "application/epub+zip", stored = true)
            put(
                "META-INF/container.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>""",
            )
            val navItem = if (withNav) """<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""" else ""
            val ncxItem = if (withNav) "" else """<item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>"""
            val spineToc = if (withNav) "" else " toc=\"ncx\""
            put(
                "OEBPS/content.opf",
                """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="2.0" unique-identifier="uid">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:title>小王子</dc:title>
    <dc:creator>圣埃克苏佩里</dc:creator>
  </metadata>
  <manifest>
    $ncxItem
    $navItem
    <item id="c1" href="text/chapter1.xhtml" media-type="application/xhtml+xml"/>
    <item id="c2" href="$opfHrefForSecond" media-type="application/xhtml+xml"/>
  </manifest>
  <spine$spineToc>
    <itemref idref="c1"/>
    <itemref idref="c2"/>
  </spine>
</package>""",
            )
            if (!withNav) {
                put(
                    "OEBPS/toc.ncx",
                    """<?xml version="1.0" encoding="UTF-8"?>
<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
  <docTitle><text>小王子</text></docTitle>
  <navMap>
    <navPoint id="n1" playOrder="1">
      <navLabel><text>第一章 蟒蛇与画</text></navLabel>
      <content src="text/chapter1.xhtml"/>
    </navPoint>
    <navPoint id="n2" playOrder="2">
      <navLabel><text>第二章 沙漠里的相见</text></navLabel>
      <content src="text/chapter2.xhtml"/>
    </navPoint>
  </navMap>
</ncx>""",
                )
            } else {
                put(
                    "OEBPS/nav.xhtml",
                    """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<body><nav epub:type="toc"><ol>
  <li><a href="text/chapter1.xhtml">第一章 蟒蛇与画</a></li>
  <li><a href="text/chapter2.xhtml">第二章 沙漠里的相见</a></li>
</ol></nav></body></html>""",
                )
            }
            put(
                "OEBPS/text/chapter1.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml">
<head><title>第一章</title><style>p{color:red}</style></head>
<body>
<h1>第一章 蟒蛇与画</h1>
<p>六岁那年&nbsp;我在书里看到&nbsp;<b>一幅插画</b>。</p>
<p>第二段 &amp; 结尾。</p>
<script>alert(1)</script>
</body></html>""",
            )
            put(
                "OEBPS/text/chapter2.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml">
<head><title>第二章</title></head>
<body>
<h2>第二章 沙漠里的相见</h2>
<p>第一行<br/>第二行</p>
<p>数字实体&#x4E2D;&#25991;</p>
</body></html>""",
            )
        }
        return bos.toByteArray()
    }

    @Test
    fun `解析 epub2 元信息与章节正文`() {
        val book = EpubParser.parse(buildEpub())
        assertEquals(BookFormat.EPUB, book.format)
        assertEquals("小王子", book.meta.title)
        assertEquals("圣埃克苏佩里", book.meta.author)
        assertEquals(listOf("第一章 蟒蛇与画", "第二章 沙漠里的相见"), book.chapters.map { it.title })

        val chapter1 = book.chapters[0]
        assertEquals(0, chapter1.index)
        assertTrue(chapter1.content.contains("六岁那年 我在书里看到 一幅插画。"))
        assertTrue(chapter1.content.contains("第二段 & 结尾。"))
        assertFalse(chapter1.content.contains("alert"))
        assertFalse(chapter1.content.contains("color:red"))

        val chapter2 = book.chapters[1]
        assertTrue(chapter2.content.contains("第一行\n第二行"))
        assertTrue(chapter2.content.contains("数字实体中文"))
    }

    @Test
    fun `解析 epub3 nav 目录并支持相对路径折返`() {
        val book = EpubParser.parse(buildEpub(opfHrefForSecond = "../OEBPS/text/chapter2.xhtml", withNav = true))
        assertEquals(listOf("第一章 蟒蛇与画", "第二章 沙漠里的相见"), book.chapters.map { it.title })
    }

    @Test
    fun `只解析元信息不要求正文`() {
        val meta = EpubParser.parseMetadata(buildEpub())
        assertEquals("小王子", meta?.title)
        assertEquals("圣埃克苏佩里", meta?.author)
    }

    @Test
    fun `损坏文件抛出 BookParseException`() {
        val broken = "this is not a zip".toByteArray()
        try {
            BookParser.parse(BookFormat.EPUB, broken)
            throw AssertionError("应当抛出 BookParseException")
        } catch (e: BookParseException) {
            assertTrue(e.message != null)
        }
        assertEquals(null, EpubParser.parseMetadata(broken))
    }
}
