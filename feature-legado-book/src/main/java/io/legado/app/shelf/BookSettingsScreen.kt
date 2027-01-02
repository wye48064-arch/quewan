// S2.3：书库设置二级页（RouteKey.BOOK_SETTINGS）
// 只显示"已能工作"的项：TXT 目录规则（启停）/ 替换管理（启停）/ 书签 / 阅读记录 / 备份与恢复 / 关于。
// 未具备能力的项（书源管理 S2.5、字典规则、其它设置、文件管理、主题模式）本轮不显示（不显灰项）。
package io.legado.app.shelf

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quewan.core.ui.theme.QuewanTheme
import io.legado.app.data.appDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BookSettingsPage(val title: String) {
    ROOT("书库设置"),
    TOC_RULE("TXT 目录规则"),
    REPLACE_RULE("替换管理"),
    BOOKMARK("书签"),
    READ_RECORD("阅读记录"),
    ABOUT("关于"),
}

@Composable
fun BookSettingsScreen(onBack: () -> Unit) {
    val colors = QuewanTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(BookSettingsPage.ROOT) }

    // 备份 = 复用书单同一套 JSON（ShelfStore.exportShelf / importShelf）
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val groups = appDb.bookGroupDao.all
                    val nameById = groups.associate { it.groupId to it.groupName }
                    val rows = appDb.bookDao.all.map { b ->
                        val gid = groups.firstOrNull { g -> g.groupId >= 0 && (b.group and g.groupId) != 0L }?.groupId ?: 0L
                        ShelfStore.ShelfExportRow(b.bookUrl, b.name, b.author, gid, nameById[gid] ?: "")
                    }
                    ShelfStore.exportShelf(context, uri, rows)
                }.onSuccess {
                    Toast.makeText(context, "已导出书库备份（$it 本）", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "导出失败：${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { ShelfStore.importShelf(context, uri) }
                    .onSuccess { (updated, skipped) ->
                        Toast.makeText(context, "备份导入：更新 $updated 本，跳过 $skipped 本", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure {
                        Toast.makeText(context, "导入失败：${it.message}", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // 顶栏：返回（子页回列表，根页回设置页）
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (page == BookSettingsPage.ROOT) onBack() else page = BookSettingsPage.ROOT
                },
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = page.title,
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            when (page) {
                BookSettingsPage.ROOT -> BookSettingsRoot(
                    onOpen = { page = it },
                    onExport = { exportLauncher.launch("quewan-backup.json") },
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                )
                BookSettingsPage.TOC_RULE -> TocRuleList()
                BookSettingsPage.REPLACE_RULE -> ReplaceRuleList()
                BookSettingsPage.BOOKMARK -> BookmarkList()
                BookSettingsPage.READ_RECORD -> ReadRecordList()
                BookSettingsPage.ABOUT -> AboutContent()
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

// ---------------------------------------------------------------- 根列表

@Composable
private fun BookSettingsRoot(
    onOpen: (BookSettingsPage) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    BsSectionTitle("阅读增强")
    BsCard {
        BsEntry("TXT 目录规则", "本地 txt 章节拆分规则（启停）") { onOpen(BookSettingsPage.TOC_RULE) }
        BsDivider()
        BsEntry("替换管理", "正文净化替换规则（启停）") { onOpen(BookSettingsPage.REPLACE_RULE) }
        BsDivider()
        BsEntry("书签", "查看已添加的书签") { onOpen(BookSettingsPage.BOOKMARK) }
        BsDivider()
        BsEntry("阅读记录", "查看阅读时长记录") { onOpen(BookSettingsPage.READ_RECORD) }
    }
    BsSectionTitle("备份与恢复")
    BsCard {
        BsEntry("导出书库备份", "JSON（书单：bookUrl / 书名 / 作者 / 分组）", onClick = onExport)
        BsDivider()
        BsEntry("导入书库备份", "按 bookUrl 更新已有书的分组；未命中的跳过", onClick = onImport)
    }
    BsSectionTitle("关于")
    BsCard {
        BsEntry("关于 quewan", "版本 · GPL-3.0 · 三方许可") { onOpen(BookSettingsPage.ABOUT) }
    }
}

// ---------------------------------------------------------------- TXT 目录规则

@Composable
private fun TocRuleList() {
    val colors = QuewanTheme.colors
    val scope = rememberCoroutineScope()
    val rules by remember { appDb.txtTocRuleDao.observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    Column {
        if (rules.isEmpty()) {
            BsEmpty("暂无 TXT 目录规则")
        } else {
            BsCard {
                rules.forEachIndexed { index, rule ->
                    if (index > 0) BsDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = rule.name.ifBlank { "未命名规则" },
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = rule.rule,
                                style = TextStyle(fontSize = 11.sp),
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = rule.enable,
                            onCheckedChange = { enabled ->
                                scope.launch(Dispatchers.IO) {
                                    val r = appDb.txtTocRuleDao.get(rule.id) ?: return@launch
                                    r.enable = enabled
                                    appDb.txtTocRuleDao.update(r)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 替换管理

@Composable
private fun ReplaceRuleList() {
    val colors = QuewanTheme.colors
    val scope = rememberCoroutineScope()
    val rules by remember { appDb.replaceRuleDao.flowAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    Column {
        if (rules.isEmpty()) {
            BsEmpty("暂无替换规则")
        } else {
            BsCard {
                rules.forEachIndexed { index, rule ->
                    if (index > 0) BsDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = rule.name.ifBlank { rule.pattern },
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = rule.pattern,
                                style = TextStyle(fontSize = 11.sp),
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = rule.isEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch(Dispatchers.IO) {
                                    val r = appDb.replaceRuleDao.findById(rule.id) ?: return@launch
                                    r.isEnabled = enabled
                                    appDb.replaceRuleDao.update(r)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 书签

@Composable
private fun BookmarkList() {
    val colors = QuewanTheme.colors
    val bookmarks by remember { appDb.bookmarkDao.flowAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    Column {
        if (bookmarks.isEmpty()) {
            BsEmpty("暂无书签")
        } else {
            BsCard {
                bookmarks.forEachIndexed { index, bm ->
                    if (index > 0) BsDivider()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(
                            text = bm.bookName.ifBlank { "未知书籍" },
                            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = bm.chapterName.ifBlank { "第 ${bm.chapterIndex + 1} 章" },
                            style = TextStyle(fontSize = 12.sp),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 阅读记录

@Composable
private fun ReadRecordList() {
    val colors = QuewanTheme.colors
    var records by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    LaunchedEffect(Unit) {
        records = kotlin.runCatching {
            appDb.readRecordDao.all
                .sortedByDescending { it.lastRead }
                .map { it.bookName.ifBlank { "未知书籍" } to it.readTime }
        }.getOrDefault(emptyList())
    }
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    Column {
        if (records.isEmpty()) {
            BsEmpty("暂无阅读记录")
        } else {
            BsCard {
                records.forEachIndexed { index, (name, readTime) ->
                    if (index > 0) BsDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = name,
                            style = TextStyle(fontSize = 15.sp),
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${readTime / 60000} 分钟",
                            style = TextStyle(fontSize = 12.sp),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 关于

@Composable
private fun AboutContent() {
    val colors = QuewanTheme.colors
    BsCard {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            SelectionContainer {
                Column {
                    Text(
                        text = "quewan v0.1.0 · S2 书库",
                        style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "书影音聚合阅读/播放器。本应用整体以 GPL-3.0 许可证开源分发（见根目录 LICENSE / NOTICE）。",
                        style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "三方许可与致谢",
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    listOf(
                        "legado-new（Ktouls/legado-new，GPL-3.0）：阅读器 / 本地书解析 / 书架数据模型复刻来源",
                        "epublib（me.ag2s，Apache-2.0）：EPUB 解析（modules:book）",
                        "Rhino（Mozilla，MPL-2.0）：TXT 规则脚本引擎（modules:rhino）",
                        "Glasmio（Apache-2.0）：液态玻璃底栏与组件",
                        "AndroidLiquidGlass / Backdrop（Kyant，Apache-2.0）：玻璃渲染原语",
                        "MeiloX（致谢）：顶栏/底栏玻璃交互参考",
                        "Jetpack Compose / Room / Navigation（AndroidX，Apache-2.0）",
                    ).forEach { line ->
                        Text(
                            text = "· $line",
                            style = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 小部件

@Composable
private fun BsSectionTitle(text: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        color = QuewanTheme.colors.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun BsCard(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(QuewanTheme.colors.surface),
    ) {
        Column(verticalArrangement = Arrangement.Center) { content() }
    }
}

@Composable
private fun BsDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(1.dp)
            .background(QuewanTheme.colors.divider),
    )
}

@Composable
private fun BsEntry(title: String, subtitle: String? = null, onClick: () -> Unit) {
    val colors = QuewanTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = colors.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = TextStyle(fontSize = 12.sp),
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun BsEmpty(text: String) {
    val colors = QuewanTheme.colors
    Box(
        Modifier.fillMaxWidth().padding(top = 80.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = 14.sp),
            color = colors.onSurfaceVariant,
        )
    }
}
