package com.quewan.core.book

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * EPUB 解析器（EPUB 2 / EPUB 3 通用最小实现，纯 Kotlin，无 Android 依赖）。
 *
 * 流程：解 zip → `META-INF/container.xml` 定位 opf → 解析 metadata（书名/作者）、
 * manifest（id→href/media-type）、spine（阅读顺序）→ 目录标题（EPUB3 nav 优先，EPUB2 NCX
 * 兜底）→ 按 spine 顺序逐章提取纯文本。spine 中 `linear="no"` 的辅助页跳过；
 * 无正文的页（纯图片封面页等）跳过；正文首行与章节标题重复时剥掉首行（见 [stripLeadingTitleLine]）。
 *
 * 加固：
 * - 两遍读 zip：第一遍只解压 container.xml + opf（.xml/.opf），第二遍按 manifest 引用的文本资源
 *   （∪ 文本类后缀兜底）精确解压，图片 / 音频等二进制项不读内容（防漫画型 epub OOM，
 *   同时不因 `.xht` 等非常规扩展名丢章节）；
 * - 含 `<!DOCTYPE` / `<!ENTITY` 的 XML 一律拒绝（文案「含不支持的 DOCTYPE/ENTITY 声明」）；
 * - [parse] 对外只抛 [BookParseException]，内部异常（ZipException / SAXException / IOException …）已收敛。
 */
object EpubParser {

    private const val CONTAINER_PATH = "META-INF/container.xml"

    @Throws(BookParseException::class)
    fun parse(bytes: ByteArray): ParsedBook = try {
        parseInternal(bytes)
    } catch (e: BookParseException) {
        throw e
    } catch (e: Exception) {
        // ZipException / SAXException / IOException / IllegalArgumentException 等一律收敛
        throw BookParseException("epub 解析失败：${e.message ?: e.javaClass.simpleName}", e)
    }

    private fun parseInternal(bytes: ByteArray): ParsedBook {
        // 第一遍：只解压 container.xml 与 opf（极小文件）以定位章节来源
        val head = readZip(bytes) { isStructuralEntry(it) }
        val containerBytes = head[CONTAINER_PATH]
            ?: throw BookParseException("epub 缺少 META-INF/container.xml")
        val opfPath = parseRootFilePath(containerBytes)
            ?: throw BookParseException("epub 的 container.xml 未声明 opf 路径")
        val opfBytes = head[opfPath]
            ?: throw BookParseException("epub 缺少 opf 文件：$opfPath")
        val opfDir = opfPath.substringBeforeLast('/', "")
        val opf = parseOpf(opfBytes)
        // 第二遍：按 manifest 精确解压文本资源（∪ 文本后缀兜底），图片等二进制项不读
        val wanted = wantedEntries(opf, opfDir, opfPath)
        val entries = readZip(bytes) { it in wanted || isTextEntry(it) }
        val tocLabels = readTocLabels(entries, opf, opfDir)

        val chapters = ArrayList<Chapter>()
        for (idref in opf.spine) {
            val item = opf.manifest[idref] ?: continue
            // 黑名单口径：只有明确的图片 / 音视频 / 字体才跳过；media-type 写错或缺失的按正文候选处理
            // （取不到正文时后面 `content.isBlank()` 会兜底跳过）
            if (isBinaryMediaType(item.mediaType)) continue
            val path = resolvePath(opfDir, item.href)
            val raw = entries[path] ?: continue
            val html = TxtParser.decodeText(raw)
            val content = HtmlText.extract(html)
            if (content.isBlank()) continue
            val tocTitle = tocLabels[path]?.takeIf { it.isNotBlank() }
            val htmlTitle = if (tocTitle == null) HtmlText.extractTitle(html) else null
            val title = tocTitle ?: htmlTitle ?: ChapterTitleContract.fallback(chapters.size + 1)
            // 标题来自目录 / h1·h2 时，正文首行常是同一个标题，剥掉避免详情页标题与正文重复
            val body = if (tocTitle != null || htmlTitle != null) {
                stripLeadingTitleLine(content, title)
            } else {
                content
            }
            chapters.add(Chapter(chapters.size, title, body))
        }
        if (chapters.isEmpty()) throw BookParseException("epub 中未解析到可显示的正文")
        return ParsedBook(BookFormat.EPUB, opf.meta, chapters)
    }

    /**
     * 剥离正文首行（若与章节标题完全一致）及其后的空行。
     * 整页只有标题一行时保留原正文，避免丢内容。
     */
    private fun stripLeadingTitleLine(content: String, title: String): String {
        val target = title.trim()
        if (target.isEmpty()) return content
        val lines = content.split('\n')
        var i = 0
        while (i < lines.size && lines[i].isBlank()) i++
        if (i >= lines.size || lines[i].trim() != target) return content
        val rest = lines.subList(i + 1, lines.size).joinToString("\n").trim()
        return rest.ifEmpty { content }
    }

    /**
     * 只解析元信息（书名/作者），用于导入时快速回填书架标题。
     * 文件损坏或结构缺失时返回 null，不抛异常。
     */
    fun parseMetadata(bytes: ByteArray): BookMeta? = try {
        // 只要 opf，第一遍扫描即可（不读章节正文）
        val head = readZip(bytes) { isStructuralEntry(it) }
        val containerBytes = head[CONTAINER_PATH] ?: return null
        val opfPath = parseRootFilePath(containerBytes) ?: return null
        val opfBytes = head[opfPath] ?: return null
        parseOpf(opfBytes).meta
    } catch (e: Exception) {
        null
    }

    // ---------------------------------------------------------------- opf / 目录

    private class ManifestItem(
        val href: String,
        val mediaType: String?,
        val properties: String,
    )

    private class Opf(
        val meta: BookMeta,
        val manifest: Map<String, ManifestItem>,
        val spine: List<String>,
        val tocId: String?,
        val navHref: String?,
    )

    private fun parseOpf(bytes: ByteArray): Opf {
        val doc = parseXml(bytes)
        val title = firstText(doc, "title")
        val creators = allTexts(doc, "creator")
        val author = creators.joinToString("、").takeIf { it.isNotBlank() }
        val meta = BookMeta(title = title, author = author)

        val manifest = LinkedHashMap<String, ManifestItem>()
        val itemNodes = doc.getElementsByTagNameNS("*", "item")
        for (i in 0 until itemNodes.length) {
            val el = itemNodes.item(i) as? Element ?: continue
            val id = el.getAttribute("id").trim()
            val href = el.getAttribute("href").trim()
            if (id.isEmpty() || href.isEmpty()) continue
            manifest[id] = ManifestItem(
                href = href,
                mediaType = el.getAttribute("media-type").trim().takeIf { it.isNotEmpty() },
                properties = el.getAttribute("properties").trim(),
            )
        }

        val spine = ArrayList<String>()
        val spineNodes = doc.getElementsByTagNameNS("*", "itemref")
        for (i in 0 until spineNodes.length) {
            val el = spineNodes.item(i) as? Element ?: continue
            if (el.getAttribute("linear").equals("no", ignoreCase = true)) continue
            val idref = el.getAttribute("idref").trim()
            if (idref.isNotEmpty()) spine.add(idref)
        }

        val spineEl = doc.getElementsByTagNameNS("*", "spine").item(0) as? Element
        val tocId = spineEl?.getAttribute("toc")?.trim()?.takeIf { it.isNotEmpty() }
        val navHref = manifest.values.firstOrNull { item ->
            item.properties.split(' ').any { it == "nav" }
        }?.href

        return Opf(meta, manifest, spine, tocId, navHref)
    }

    /** 目录标题映射：文件路径 → 章节标题（EPUB3 nav 文档优先，EPUB2 NCX 补充）。 */
    private fun readTocLabels(entries: Map<String, ByteArray>, opf: Opf, opfDir: String): Map<String, String> {
        val labels = HashMap<String, String>()

        // EPUB3：manifest 中 properties="nav" 的导航文档
        if (opf.navHref != null) {
            val navPath = resolvePath(opfDir, opf.navHref)
            val navHtml = entries[navPath]?.let { TxtParser.decodeText(it) }
            if (navHtml != null) {
                val navDir = navPath.substringBeforeLast('/', "")
                for (match in ANCHOR_REGEX.findAll(navHtml)) {
                    val href = match.groupValues[1].trim()
                    if (href.isEmpty() || href.startsWith("http", ignoreCase = true)) continue
                    val target = resolvePath(navDir, href)
                    val label = HtmlText.plainInline(match.groupValues[2])
                    if (label.isNotEmpty() && target !in labels) labels[target] = label
                }
            }
        }

        // EPUB2：NCX（spine@toc 指定的 manifest 项，或 media-type 为 dtbncx 的项）
        val ncxItem = opf.tocId?.let { opf.manifest[it] }
            ?: opf.manifest.values.firstOrNull { it.mediaType?.contains("dtbncx", ignoreCase = true) == true }
        if (ncxItem != null) {
            val ncxPath = resolvePath(opfDir, ncxItem.href)
            val ncxText = entries[ncxPath]?.let { TxtParser.decodeText(it) }
            if (ncxText != null) {
                runCatching {
                    val doc = parseXmlText(ncxText)
                    val ncxDir = ncxPath.substringBeforeLast('/', "")
                    val points = doc.getElementsByTagNameNS("*", "navPoint")
                    for (i in 0 until points.length) {
                        val point = points.item(i) as? Element ?: continue
                        val navLabel = childElements(point, "navLabel").firstOrNull() ?: continue
                        val label = childElements(navLabel, "text").firstOrNull()
                            ?.textContent?.trim().orEmpty()
                        val contentEl = childElements(point, "content").firstOrNull() ?: continue
                        val src = contentEl.getAttribute("src").trim()
                        if (label.isEmpty() || src.isEmpty()) continue
                        val target = resolvePath(ncxDir, src)
                        if (target !in labels) labels[target] = label
                    }
                }
            }
        }
        return labels
    }

    private val ANCHOR_REGEX = Regex(
        "<a\\b[^>]*\\bhref\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a\\s*>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private fun parseRootFilePath(containerBytes: ByteArray): String? {
        val doc = parseXml(containerBytes)
        val nodes = doc.getElementsByTagNameNS("*", "rootfile")
        for (i in 0 until nodes.length) {
            val fullPath = (nodes.item(i) as? Element)?.getAttribute("full-path")?.trim().orEmpty()
            if (fullPath.isNotEmpty()) return normalizeName(fullPath)
        }
        return null
    }

    // ---------------------------------------------------------------- DOM 辅助

    /** DOCTYPE / ENTITY 声明（大小写不敏感）：epub 里的 XML 不需要它们，直接拒绝（XXE / 实体炸弹防护）。 */
    private val DANGEROUS_XML_DECL = Regex("<![\\s]*(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE)

    private fun rejectDangerousDecl(text: String) {
        if (DANGEROUS_XML_DECL.containsMatchIn(text)) {
            throw BookParseException("epub 含不支持的 DOCTYPE/ENTITY 声明")
        }
    }

    private fun parseXml(bytes: ByteArray): Document {
        // 声明判定放在字节层（ISO_8859_1 与 ASCII 1:1），解码后再按字符串解析
        rejectDangerousDecl(String(bytes, Charsets.ISO_8859_1))
        return parseXmlText(TxtParser.decodeText(bytes))
    }

    /** 解析已解码为字符串的 XML（去掉原编码声明后按 UTF-8 解析，避免声明与内容编码不符）。 */
    private fun parseXmlText(text: String): Document {
        rejectDangerousDecl(text)
        val stripped = text.replaceFirst(Regex("^\\s*<\\?xml[^>]*\\?>"), "")
        val builder = newDocumentBuilder()
        return builder.parse(InputSource(StringReader(stripped)))
    }

    private fun newDocumentBuilder(): javax.xml.parsers.DocumentBuilder {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        // 安全加固：禁 DOCTYPE / 外部实体（Android 与桌面 JVM 支持的属性不同，逐项容错）
        runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        val builder = factory.newDocumentBuilder()
        builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
        return builder
    }

    private fun firstText(doc: Document, localName: String): String? =
        allTexts(doc, localName).firstOrNull()

    private fun allTexts(doc: Document, localName: String): List<String> {
        val nodes = doc.getElementsByTagNameNS("*", localName)
        val result = ArrayList<String>(nodes.length)
        for (i in 0 until nodes.length) {
            val text = nodes.item(i)?.textContent?.trim().orEmpty()
            if (text.isNotEmpty()) result.add(text)
        }
        return result
    }

    private fun childElements(parent: Element, localName: String): List<Element> {
        val result = ArrayList<Element>()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i) as? Element ?: continue
            val name = child.localName ?: child.nodeName.substringAfter(':')
            if (name.equals(localName, ignoreCase = true)) result.add(child)
        }
        return result
    }

    // ---------------------------------------------------------------- zip / 路径

    /** 定位 opf 的第一遍扫描：只接受 container.xml 与 opf（.opf / .xml）这类极小文件。 */
    private val STRUCTURAL_ENTRY_EXTENSIONS = setOf("xml", "opf")

    /** 第二遍扫描的兜底白名单：manifest 未声明 / 声明异常时的文本类后缀。 */
    private val TEXT_ENTRY_EXTENSIONS = setOf("xml", "opf", "xhtml", "html", "htm", "ncx", "xht")

    /** 二进制媒体类型前缀：这些 manifest 项一律不读内容。 */
    private val BINARY_MEDIA_PREFIXES = listOf("image/", "audio/", "video/", "font/")

    /** 二进制后缀（按文件名兜底排除）：media-type 被写错成 application 的图片 / 字体 / 音视频靠这里挡住。 */
    private val BINARY_ENTRY_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "tif", "tiff", "ico", "avif", "svgz",
        "mp3", "m4a", "aac", "ogg", "wav", "flac", "mp4", "m4v", "webm", "mov",
        "ttf", "otf", "woff", "woff2", "eot",
    )

    private fun isStructuralEntry(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in STRUCTURAL_ENTRY_EXTENSIONS

    private fun isTextEntry(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in TEXT_ENTRY_EXTENSIONS

    /**
     * media-type 是否为明确的二进制（image / audio / video / font 前缀、字体类 application 声明）。
     * 只按黑名单排除：缺失 / 空 / `application/octet-stream` / 未知 / `text/xxx` / `application/xhtml+xml`
     * 一律按正文候选处理 —— 畸形书源常把章节 media-type 写错，白名单会让这类章节静默消失。
     */
    private fun isBinaryMediaType(mediaType: String?): Boolean {
        val mt = mediaType.orEmpty().trim().lowercase()
        if (mt.isEmpty()) return false
        if (BINARY_MEDIA_PREFIXES.any { mt.startsWith(it) }) return true
        return mt.contains("opentype") || mt.contains("truetype")
    }

    /**
     * manifest 项是否值得读入内存：默认按文本（同 [isBinaryMediaType] 的黑名单口径），
     * 再按二进制后缀兜底 —— 漫画型 epub 的图片清一色 image 前缀，照样不被解压。
     */
    private fun isTextItem(path: String, mediaType: String?): Boolean {
        if (isBinaryMediaType(mediaType)) return false
        return path.substringAfterLast('.', "").lowercase() !in BINARY_ENTRY_EXTENSIONS
    }

    /**
     * 解压 zip：仅 [accept] 为 true 的 entry 读入内存，其余只跳过当前 entry 的数据
     * （不累积到内存，防漫画型 epub 全量解压 OOM）。zip 内一个 entry 都没有时抛错。
     */
    private fun readZip(bytes: ByteArray, accept: (String) -> Boolean): Map<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        var seen = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) continue
                val name = normalizeName(entry.name)
                if (name.isEmpty()) continue
                seen++
                // 不接受的 entry 不读内容：下一次 nextEntry 会自动丢弃其剩余数据
                if (!accept(name)) continue
                val out = ByteArrayOutputStream()
                zis.copyTo(out)
                entries[name] = out.toByteArray()
            }
        }
        if (seen == 0) throw BookParseException("不是有效的 epub（zip 内容为空）")
        return entries
    }

    /**
     * 第二遍扫描要读的 entry：opf 自身 ∪ manifest 中非二进制项的 href（解析为 zip 内路径）
     * ∪ nav / NCX 项 —— 覆盖 `.xht` / 无后缀 / 命名空间 / media-type 写错等非常规写法，
     * 同时不碰图片等二进制项（OOM 防护）。
     */
    private fun wantedEntries(opf: Opf, opfDir: String, opfPath: String): Set<String> {
        val wanted = HashSet<String>()
        wanted.add(opfPath)
        for (item in opf.manifest.values) {
            val path = resolvePath(opfDir, item.href)
            if (isTextItem(path, item.mediaType)) wanted.add(path)
        }
        if (opf.navHref != null) wanted.add(resolvePath(opfDir, opf.navHref))
        opf.tocId?.let { opf.manifest[it] }?.let { wanted.add(resolvePath(opfDir, it.href)) }
        return wanted
    }

    private fun normalizeName(name: String): String {
        var s = name.replace('\\', '/')
        while (s.startsWith("./")) s = s.substring(2)
        s = s.trimStart('/')
        return percentDecode(s)
    }

    /** 解析相对路径（[href] 相对 [baseDir]）：去 fragment/query、解码 %xx、折叠 . 与 .. */
    internal fun resolvePath(baseDir: String, href: String): String {
        val cleaned = href.substringBefore('#').substringBefore('?').trim()
        val decoded = percentDecode(cleaned)
        val combined = when {
            decoded.startsWith("/") -> decoded.trimStart('/')
            baseDir.isEmpty() -> decoded
            else -> "$baseDir/$decoded"
        }
        val stack = ArrayDeque<String>()
        for (segment in combined.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> stack.removeLastOrNull()
                else -> stack.addLast(segment)
            }
        }
        return stack.joinToString("/")
    }

    private fun percentDecode(s: String): String {
        if ('%' !in s) return s
        val out = ByteArrayOutputStream()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '%' && i + 2 < s.length) {
                val hex = s.substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) {
                    out.write(hex)
                    i += 3
                    continue
                }
            }
            out.write(c.toString().toByteArray(Charsets.UTF_8))
            i++
        }
        return out.toString("UTF-8")
    }
}
