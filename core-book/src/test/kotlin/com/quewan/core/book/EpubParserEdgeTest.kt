package com.quewan.core.book

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * EPUB 解析器边界用例（S2-2 验收点：container / opf / manifest / spine / nav / NCX 输出章节）。
 *
 * 现有 [EpubParserTest] 覆盖 EPUB2(NCX) 与 EPUB3(nav) 正常流，本文件覆盖
 * 结构缺失异常、spine 过滤规则、标题回退链、HTML 实体边界与路径解析。
 */
class EpubParserEdgeTest {

    // ------------------------------------------------------------ 测试夹具

    private fun zip(entries: List<Pair<String, String>>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { out ->
            entries.forEach { (name, content) ->
                out.putNextEntry(ZipEntry(name))
                out.write(content.toByteArray(Charsets.UTF_8))
                out.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    private fun containerXml(opfPath: String = "OEBPS/content.opf") = """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="$opfPath" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>"""

    private fun opfXml(
        manifest: String,
        spine: String,
        creators: List<String> = listOf("某人"),
        title: String = "边界书",
    ) = """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="uid">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:title>$title</dc:title>
${creators.joinToString("\n") { "    <dc:creator>$it</dc:creator>" }}
  </metadata>
  <manifest>$manifest</manifest>
  <spine>$spine</spine>
</package>"""

    // ------------------------------------------------------------ 结构缺失

    @Test
    fun `缺少 container xml 时抛 BookParseException 且元信息解析返回 null`() {
        val bytes = zip(
            listOf(
                "mimetype" to "application/epub+zip",
                "OEBPS/c1.xhtml" to "<html><body><p>正文</p></body></html>",
            ),
        )
        val e = assertThrows(BookParseException::class.java) { EpubParser.parse(bytes) }
        assertTrue(e.message!!.contains("container.xml"))
        assertNull(EpubParser.parseMetadata(bytes))
    }

    @Test
    fun `container 未声明 rootfile 时抛 BookParseException`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to """<?xml version="1.0"?>
<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles/></container>""",
            ),
        )
        val e = assertThrows(BookParseException::class.java) { EpubParser.parse(bytes) }
        assertTrue(e.message!!.contains("opf"))
    }

    @Test
    fun `container 指向的 opf 不存在时抛 BookParseException`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml("OEBPS/content.opf"),
                "OEBPS/c1.xhtml" to "<html><body><p>正文</p></body></html>",
            ),
        )
        val e = assertThrows(BookParseException::class.java) { EpubParser.parse(bytes) }
        assertTrue(e.message!!.contains("OEBPS/content.opf"))
        assertNull(EpubParser.parseMetadata(bytes))
    }

    @Test
    fun `空 zip 与零字节输入均抛 BookParseException`() {
        val emptyZip = zip(emptyList())
        assertThrows(BookParseException::class.java) { EpubParser.parse(emptyZip) }
        assertThrows(BookParseException::class.java) { EpubParser.parse(ByteArray(0)) }
        assertNull(EpubParser.parseMetadata(emptyZip))
    }

    @Test
    fun `所有页面均无正文时抛 BookParseException`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/>""",
                ),
                "OEBPS/c1.xhtml" to "<html><body><img src=\"cover.jpg\"/></body></html>",
            ),
        )
        val e = assertThrows(BookParseException::class.java) { EpubParser.parse(bytes) }
        assertTrue(e.message!!.contains("正文"))
    }

    // ------------------------------------------------------------ spine 过滤

    @Test
    fun `spine 中 linear 为 no 的页面被跳过`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="cover" href="cover.xhtml" media-type="application/xhtml+xml"/>
                        <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="cover" linear="no"/><itemref idref="c1"/>""",
                ),
                "OEBPS/cover.xhtml" to "<html><body><h1>封面</h1><p>封面文字不应出现</p></body></html>",
                "OEBPS/c1.xhtml" to "<html><body><h1>第一章</h1><p>正文一</p></body></html>",
            ),
        )
        val book = EpubParser.parse(bytes)
        assertEquals(listOf("第一章"), book.chapters.map { it.title })
        assertFalse(book.chapters.single().content.contains("封面文字不应出现"))
        assertEquals(0, book.chapters.single().index)
    }

    @Test
    fun `非 xhtml 清单项与无文本页面被跳过且章节编号保持连续`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>
                        <item id="pic" href="pic.png" media-type="image/png"/>
                        <item id="blank" href="blank.xhtml" media-type="application/xhtml+xml"/>
                        <item id="c2" href="c2.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/><itemref idref="pic"/><itemref idref="blank"/><itemref idref="c2"/>""",
                ),
                "OEBPS/c1.xhtml" to "<html><body><h1>第一章</h1><p>正文一</p></body></html>",
                "OEBPS/pic.png" to "not-really-png",
                "OEBPS/blank.xhtml" to "<html><body><img src=\"x.png\"/></body></html>",
                "OEBPS/c2.xhtml" to "<html><body><h1>第二章</h1><p>正文二</p></body></html>",
            ),
        )
        val book = EpubParser.parse(bytes)
        assertEquals(listOf("第一章", "第二章"), book.chapters.map { it.title })
        assertEquals(listOf(0, 1), book.chapters.map { it.index })
    }

    @Test
    fun `spine 引用不存在的 id 或缺失文件时容错跳过不崩溃`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="missing" href="not-exist.xhtml" media-type="application/xhtml+xml"/>
                        <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="ghost"/><itemref idref="missing"/><itemref idref="c1"/>""",
                ),
                "OEBPS/c1.xhtml" to "<html><body><h1>唯一一章</h1><p>正文一</p></body></html>",
            ),
        )
        val book = EpubParser.parse(bytes)
        assertEquals(listOf("唯一一章"), book.chapters.map { it.title })
    }

    // ------------------------------------------------------------ 标题回退链

    @Test
    fun `无 NCX 无 nav 时标题依次回退 h1h2、title 标签、第 N 章`() {
        val pages = listOf(
            "OEBPS/p1.xhtml" to "<html><body><div>无名页正文</div></body></html>",
            "OEBPS/p2.xhtml" to "<html><head><title>标签标题</title></head><body><p>正文二</p></body></html>",
            "OEBPS/p3.xhtml" to "<html><body><h2>小标题</h2><p>正文三</p></body></html>",
            "OEBPS/p4.xhtml" to "<html><head><title>被忽略的标题</title></head><body><h1>真正的标题</h1><p>正文四</p></body></html>",
        )
        val manifest = pages.indices.joinToString("\n") { i ->
            """<item id="p${i + 1}" href="p${i + 1}.xhtml" media-type="application/xhtml+xml"/>"""
        }
        val spine = pages.indices.joinToString("\n") { i -> """<itemref idref="p${i + 1}"/>""" }
        val bytes = zip(listOf("META-INF/container.xml" to containerXml(), "OEBPS/content.opf" to opfXml(manifest, spine)) + pages)

        val book = EpubParser.parse(bytes)
        assertEquals(
            listOf("第 1 章", "标签标题", "小标题", "真正的标题"),
            book.chapters.map { it.title },
        )
        assertEquals("无名页正文", book.chapters[0].content)
        assertTrue(book.chapters[3].content.contains("正文四"))
        assertFalse(book.chapters[3].content.contains("被忽略的标题"))
    }

    @Test
    fun `epub3 nav 中带 fragment 的链接仍能映射到对应文件`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                        <item id="c1" href="text/c1.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/>""",
                ),
                "OEBPS/nav.xhtml" to """<html><body><nav><ol>
                    <li><a href="text/c1.xhtml#sec1">第一章 <b>带片段</b></a></li>
                </ol></nav></body></html>""",
                "OEBPS/text/c1.xhtml" to "<html><body><h1>不应作为标题</h1><p>正文一</p></body></html>",
            ),
        )
        val book = EpubParser.parse(bytes)
        assertEquals(listOf("第一章 带片段"), book.chapters.map { it.title })
    }

    // ------------------------------------------------------------ 实体与元信息

    @Test
    fun `HTML 实体的边界处理：只解一次并支持数字实体与重音实体`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/>""",
                ),
                "OEBPS/c1.xhtml" to "<html><body>" +
                    "<p>A&amp;lt;B</p>" +
                    "<p>C&#x4E2D;D&#25991;E</p>" +
                    "<p>F&nbsp;G</p>" +
                    "<p>H&amp;amp;I</p>" +
                    "<p>J&hellip;K&mdash;L</p>" +
                    "<p>M&#x1F600;N</p>" +
                    "</body></html>",
            ),
        )
        val book = EpubParser.parse(bytes)
        val expected = listOf(
            "A&lt;B", // &amp;lt; 只解一次，不还原成 '<'
            "C中D文E", // 十六进制与十进制数字实体
            "F G", // &nbsp; 折成普通空格
            "H&amp;I",
            "J…K—L", // 命名实体
            "M\uD83D\uDE00N", // 非 BMP 数字实体（代理对）
        ).joinToString("\n\n") // S2-2 整改：块级 </p> → 段落分隔 "\\n\\n"（原为单换行）
        assertEquals(expected, book.chapters.single().content)
    }

    /**
     * 段落契约（S2-2 整改）：块级结束标签 → 段落分隔（恒为一个空行）；`<br>` → 单换行；
     * 且 extract() 首尾不留空行（下游按 "\n\n" 切段排版）。
     */
    @Test
    fun `块级标签段落之间恒为一个空行而 br 保持单换行`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/>""",
                ),
                "OEBPS/c1.xhtml" to "<html><body><h1>段落章</h1><p>甲<br/>乙</p><div>丙</div><p></p><p>丁</p></body></html>",
            ),
        )
        val chapter = EpubParser.parse(bytes).chapters.single()
        assertEquals("段落章", chapter.title)
        assertEquals("甲\n乙\n\n丙\n\n丁", chapter.content)
        assertFalse(chapter.content.startsWith("\n"))
        assertFalse(chapter.content.endsWith("\n"))
    }

    @Test
    fun `正文首行与章节标题重复时剥离首行且不丢正文`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>
                        <item id="c2" href="c2.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/><itemref idref="c2"/>""",
                ),
                // c1：h1 与正文首行同标题 → 剥掉首行
                "OEBPS/c1.xhtml" to "<html><body><h1>第一章 起</h1><p>正文一</p></body></html>",
                // c2：整页只有标题一行 → 保留原正文，不产生空章
                "OEBPS/c2.xhtml" to "<html><body><h1>只有标题页</h1></body></html>",
            ),
        )
        val book = EpubParser.parse(bytes)
        assertEquals(listOf("第一章 起", "只有标题页"), book.chapters.map { it.title })
        assertEquals("正文一", book.chapters[0].content)
        assertEquals("只有标题页", book.chapters[1].content)
    }

    // ------------------------------------------------------------ 安全与资源守卫

    @Test
    fun `含 DOCTYPE 或 ENTITY 声明的 XML 被拒绝`() {
        val doctype = zip(
            listOf(
                "META-INF/container.xml" to """<?xml version="1.0"?>
<!DOCTYPE container [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles/></container>""",
            ),
        )
        val e1 = assertThrows(BookParseException::class.java) { EpubParser.parse(doctype) }
        assertTrue(e1.message!!.contains("DOCTYPE"))

        // opf 里带 ENTITY 也必须拒绝（parseMetadata 仍吞异常返 null）
        val opfEntity = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE package <!ENTITY bomb "&bomb;&bomb;&bomb;">>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>实体炸弹</dc:title></metadata>
  <manifest/>
  <spine/>
</package>""",
            ),
        )
        val e2 = assertThrows(BookParseException::class.java) { EpubParser.parse(opfEntity) }
        assertTrue(e2.message!!.contains("ENTITY") || e2.message!!.contains("DOCTYPE"))
        assertNull(EpubParser.parseMetadata(opfEntity))
    }

    @Test
    fun `图片等非文本 entry 不被解压且损坏字节收敛为 BookParseException`() {
        val withImages = zip(
            listOf(
                "mimetype" to "application/epub+zip",
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/>""",
                ),
                "OEBPS/c1.xhtml" to "<html><body><h1>第一章</h1><p>正文一</p></body></html>",
                "OEBPS/images/p1.jpg" to "not-really-a-jpeg",
                "OEBPS/fonts/a.ttf" to "font-bytes",
                "OEBPS/audio/a.mp3" to "mp3-bytes",
            ),
        )
        val book = EpubParser.parse(withImages)
        assertEquals(listOf("第一章"), book.chapters.map { it.title })
        assertEquals("正文一", book.chapters.single().content)

        // 截断的 zip → 内部 ZipException 必须被收敛成 BookParseException（直调 EpubParser 也不漏）
        val truncated = withImages.copyOf(withImages.size / 2)
        assertThrows(BookParseException::class.java) { EpubParser.parse(truncated) }
    }

    @Test
    fun `多个 dc creator 以顿号连接`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/>""",
                    creators = listOf("作者甲", "作者乙"),
                    title = "双作者书",
                ),
                "OEBPS/c1.xhtml" to "<html><body><h1>第一章</h1><p>正文一</p></body></html>",
            ),
        )
        val meta = EpubParser.parseMetadata(bytes)!!
        assertEquals("双作者书", meta.title)
        assertEquals("作者甲、作者乙", meta.author)
    }

    @Test
    fun `opf 位于 zip 根目录的扁平结构也能解析`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml("content.opf"),
                "content.opf" to opfXml(
                    manifest = """<item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/>""",
                ),
                "c1.xhtml" to "<html><body><h1>根目录章</h1><p>正文一</p></body></html>",
            ),
        )
        val book = EpubParser.parse(bytes)
        assertEquals("边界书", book.meta.title)
        assertEquals(listOf("根目录章"), book.chapters.map { it.title })
    }

    // ------------------------------------------------------------ 相对路径解析

    @Test
    fun `resolvePath 折叠相对路径并解码百分号编码`() {
        assertEquals("OEBPS/images/a.png", EpubParser.resolvePath("OEBPS/text", "../images/a.png"))
        assertEquals("OEBPS/第1章.xhtml", EpubParser.resolvePath("OEBPS", "%E7%AC%AC1%E7%AB%A0.xhtml"))
        assertEquals("OEBPS/a.xhtml", EpubParser.resolvePath("OEBPS/text", "/OEBPS/a.xhtml"))
        assertEquals("a/c.xhtml", EpubParser.resolvePath("", "a/b/../c.xhtml#frag"))
        assertEquals("OEBPS/text/c.xhtml", EpubParser.resolvePath("OEBPS", "./text/./c.xhtml?x=1"))
        assertEquals("a.xhtml", EpubParser.resolvePath("OEBPS", "../../a.xhtml"))
        assertEquals("OEBPS/text/chapter 1.xhtml", EpubParser.resolvePath("OEBPS/text", "chapter 1.xhtml"))
    }

    // ------------------------------------------------------------ 编码：不依赖 XML 声明

    private fun zipBytes(entries: List<Pair<String, ByteArray>>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { out ->
            entries.forEach { (name, content) ->
                out.putNextEntry(ZipEntry(name))
                out.write(content)
                out.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    /**
     * 契约（S2-2 整改）：container / opf / xhtml / ncx / nav 一律走 `TxtParser.decodeText`，
     * **不按 `<?xml encoding=...?>` 声明选编码** —— 保证 Android Expat 与 JVM Xerces 行为一致。
     * 因此「GBK 字节 + 声明 GBK」与「GBK 字节 + 声明误写 UTF-8」都必须正确解码。
     */
    @Test
    fun `GBK 字节的 xhtml 与 ncx 无论 XML 声明如何都能正确解码`() {
        val gbk = Charset.forName("GBK")
        fun gbkXhtml(decl: String) =
            """<?xml version="1.0" encoding="$decl"?>
<html xmlns="http://www.w3.org/1999/xhtml">
<head><title>忽略的标签标题</title></head>
<body><h1>第一章 起点</h1><p>中文正文一段</p><p>中文正文二段</p></body></html>""".toByteArray(gbk)

        listOf("GBK", "UTF-8").forEach { decl ->
            val bytes = zipBytes(
                listOf(
                    "META-INF/container.xml" to containerXml().toByteArray(Charsets.UTF_8),
                    "OEBPS/content.opf" to opfXml(
                        manifest = """<item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
                        spine = """<itemref idref="c1"/>""",
                    ).toByteArray(Charsets.UTF_8),
                    "OEBPS/c1.xhtml" to gbkXhtml(decl),
                ),
            )
            val book = EpubParser.parse(bytes)
            assertEquals("声明 $decl 时应解出正确章节标题", listOf("第一章 起点"), book.chapters.map { it.title })
            // 标题行来自 h1，正文首行与标题重复时被剥离，段落之间一个空行
            assertTrue(book.chapters.single().content.contains("中文正文一段\n\n中文正文二段"))
        }

        // NCX 同样是 GBK 字节：目录标题必须解对，且优先于页面 h1
        val ncx = """<?xml version="1.0" encoding="GBK"?>
<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
  <navMap><navPoint id="n1" playOrder="1">
    <navLabel><text>第一章 目录标题</text></navLabel>
    <content src="c1.xhtml"/>
  </navPoint></navMap>
</ncx>""".toByteArray(gbk)
        val bytes = zipBytes(
            listOf(
                "META-INF/container.xml" to containerXml().toByteArray(Charsets.UTF_8),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                        <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/>""",
                ).replace("<spine>", "<spine toc=\"ncx\">").toByteArray(Charsets.UTF_8),
                "OEBPS/toc.ncx" to ncx,
                "OEBPS/c1.xhtml" to gbkXhtml("GBK"),
            ),
        )
        assertEquals(listOf("第一章 目录标题"), EpubParser.parse(bytes).chapters.map { it.title })
    }

    /**
     * 回归用例（P1 缺陷已修，S2-2 任务 #6）：`readZip` 曾按扩展名白名单
     * {xml, opf, xhtml, html, htm, ncx} 过滤，`.xht` 章节被静默丢弃（整本报「未解析到正文」）。
     * 现修法为「先读结构性 entry 定位 opf → 按 manifest href 集合精确解压」，本用例守此契约。
     */
    @Test
    fun `扩展名不在白名单内但 media-type 为 xhtml 的章节仍应被解析`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="c1" href="c1.xht" media-type="application/xhtml+xml"/>
                        <item id="c2" href="c2.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/><itemref idref="c2"/>""",
                ),
                "OEBPS/c1.xht" to "<html><body><h1>第一章 xht</h1><p>正文一</p></body></html>",
                "OEBPS/c2.xhtml" to "<html><body><h1>第二章 xhtml</h1><p>正文二</p></body></html>",
            ),
        )
        val book = EpubParser.parse(bytes)
        assertEquals(listOf("第一章 xht", "第二章 xhtml"), book.chapters.map { it.title })
        // 元信息回填走同一遍读 zip，同样不能因扩展名而丢书
        assertEquals("边界书", EpubParser.parseMetadata(bytes)?.title)
    }

    /**
     * 畸形书源容错（媒体类型黑名单口径）：章节 media-type 写成 `application/octet-stream`、
     * 或干脆缺失，都必须按正文候选处理（只要有文本就出章）；同时图片/字体仍不得当正文解析。
     */
    @Test
    fun `media-type 缺失或写成 octet-stream 的章节仍应解析且图片项不被当正文`() {
        val bytes = zip(
            listOf(
                "META-INF/container.xml" to containerXml(),
                "OEBPS/content.opf" to opfXml(
                    manifest = """<item id="c1" href="c1.xht" media-type="application/octet-stream"/>
                        <item id="c2" href="no-media-type.xhtml"/>
                        <item id="pic" href="pic.jpg" media-type="image/jpeg"/>
                        <item id="font" href="f.ttf" media-type="application/x-font-ttf"/>
                        <item id="c3" href="c3.xhtml" media-type="application/xhtml+xml"/>""",
                    spine = """<itemref idref="c1"/><itemref idref="c2"/><itemref idref="pic"/>
                        <itemref idref="font"/><itemref idref="c3"/>""",
                ),
                "OEBPS/c1.xht" to "<html><body><h1>第一章 未知类型</h1><p>正文一</p></body></html>",
                "OEBPS/no-media-type.xhtml" to "<html><body><h1>第二章 无类型</h1><p>正文二</p></body></html>",
                "OEBPS/pic.jpg" to "not-really-a-jpeg",
                "OEBPS/f.ttf" to "not-really-a-font",
                // 图片即使被当作 xhtml 强行解析也不应吐出文本；这里同时验证第二遍读 zip 没把二进制当正文
                "OEBPS/c3.xhtml" to "<html><body><h1>第三章 正常</h1><p>正文三</p></body></html>",
            ),
        )
        val book = EpubParser.parse(bytes)
        assertEquals(listOf("第一章 未知类型", "第二章 无类型", "第三章 正常"), book.chapters.map { it.title })
        assertEquals(listOf(0, 1, 2), book.chapters.map { it.index })
        assertTrue(book.chapters.none { it.content.contains("not-really") })
    }
}
