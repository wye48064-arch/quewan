// S2.3：书库设置二级页（RouteKey.BOOK_SETTINGS）
// 列表页统一「紧凑行 + 多选 + 编辑/置顶置底删除」：
//   [Checkbox] 名称(15sp) + 副文案(12sp) … [Switch 启用] [✎ 编辑] [⋮ 置顶/置底/删除]
//   底部多选栏：[全选 (n/total)] [反选] … [删除]
// 未具备能力的项（书源管理 S2.5、字典规则、其它设置、文件管理、主题模式）不显示灰项。
package io.legado.app.shelf

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.legado.app.data.entities.Bookmark
import io.legado.app.data.entities.ReadRecord
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.data.entities.TxtTocRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch


// UI 模型：Room 实体的 equals 只比 id（TxtTocRule/ReplaceRule）→ List 结构相等会被 Compose 去重不重组，
// 所以列表一律映射为「全字段 data class」再渲染（与书架 ShelfBookUi 同一坑同一解法）。
private data class TocRuleUi(val id: Long, val name: String, val rule: String, val example: String?, val enable: Boolean)
private data class ReplaceRuleUi(val id: Long, val name: String, val pattern: String, val replacement: String, val isEnabled: Boolean)
private data class BookmarkUi(val time: Long, val bookName: String, val chapterName: String, val chapterIndex: Int)
private data class ReadRecordUi(val bookName: String, val readTime: Long)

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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(BookSettingsPage.ROOT) }
    // 子页（TXT规则/替换/书签/记录/关于）返回先回「书库设置」根，再返回才退出到设置页
    BackHandler(enabled = page != BookSettingsPage.ROOT) { page = BookSettingsPage.ROOT }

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

    when (page) {
        BookSettingsPage.ROOT -> BookSettingsRootPage(
            onBack = onBack,
            onOpen = { page = it },
            onExport = { exportLauncher.launch("quewan-backup.json") },
            onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        )
        BookSettingsPage.TOC_RULE -> TocRulePage(onBack = { page = BookSettingsPage.ROOT })
        BookSettingsPage.REPLACE_RULE -> ReplaceRulePage(onBack = { page = BookSettingsPage.ROOT })
        BookSettingsPage.BOOKMARK -> BookmarkPage(onBack = { page = BookSettingsPage.ROOT })
        BookSettingsPage.READ_RECORD -> ReadRecordPage(onBack = { page = BookSettingsPage.ROOT })
        BookSettingsPage.ABOUT -> AboutPage(onBack = { page = BookSettingsPage.ROOT })
    }
}

// ---------------------------------------------------------------- 通用骨架 / 组件

@Composable
private fun BsScaffold(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = QuewanTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = title,
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.weight(1f))
            trailing()
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            content = content,
        )
        bottomBar?.invoke()
    }
}

/** 紧凑行：[Checkbox] 名称(15sp) + 副文案(12sp) … trailing（Switch / ✎ / ⋮）。 */
@Composable
private fun CompactRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = QuewanTheme.colors
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(checkedColor = colors.accent),
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 2.dp, end = 4.dp),
            ) {
                Text(
                    text = title,
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = TextStyle(fontSize = 12.sp),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            trailing()
        }
        HorizontalDivider(color = colors.divider)
    }
}

/** 行尾 ⋮ 菜单：置顶 / 置底 / 删除（红）。 */
@Composable
private fun RowOverflowMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onTop: () -> Unit,
    onBottom: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = QuewanTheme.colors
    Box {
        IconButton(onClick = { onExpandedChange(true) }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "更多", tint = colors.onSurfaceVariant)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            containerColor = colors.surface,
        ) {
            DropdownMenuItem(text = { Text("置顶", fontSize = 15.sp) }, onClick = { onExpandedChange(false); onTop() })
            DropdownMenuItem(text = { Text("置底", fontSize = 15.sp) }, onClick = { onExpandedChange(false); onBottom() })
            DropdownMenuItem(
                text = { Text("删除", fontSize = 15.sp, color = androidx.compose.ui.graphics.Color(0xFFFF3B30)) },
                onClick = { onExpandedChange(false); onDelete() },
            )
        }
    }
}

/** 底部多选栏：全选 (n/total) / 反选 / 删除。 */
@Composable
private fun MultiSelectBar(
    total: Int,
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onInvert: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = QuewanTheme.colors
    Column {
        HorizontalDivider(color = colors.divider)
        Row(
            Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .navigationBarsPadding()
                .height(52.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarText("全选 ($selectedCount/$total)", onClick = onSelectAll, color = colors.accent)
            Spacer(Modifier.width(14.dp))
            BarText("反选", onClick = onInvert, color = colors.accent)
            Spacer(Modifier.weight(1f))
            BarText(
                "删除",
                onClick = onDelete,
                color = if (selectedCount == 0) colors.onSurfaceVariant.copy(alpha = 0.5f) else androidx.compose.ui.graphics.Color(0xFFFF3B30),
                enabled = selectedCount > 0,
            )
        }
    }
}

@Composable
private fun BarText(
    text: String,
    onClick: () -> Unit,
    color: androidx.compose.ui.graphics.Color,
    enabled: Boolean = true,
) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(text, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = color)
    }
}

@Composable
private fun ConfirmDeleteDialog(count: Int, what: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = QuewanTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text("删除所选$what？", style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), color = colors.onSurface) },
        text = { Text("将删除所选的 $count 条$what，不可恢复。", style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp), color = colors.onSurfaceVariant) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("删除", color = androidx.compose.ui.graphics.Color(0xFFFF3B30), fontSize = 15.sp) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = colors.accent, fontSize = 15.sp) } },
    )
}

// ---------------------------------------------------------------- 根列表

@Composable
private fun BookSettingsRootPage(
    onBack: () -> Unit,
    onOpen: (BookSettingsPage) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    BsScaffold(title = "书库设置", onBack = onBack) {
        BsSectionTitle("阅读增强")
        BsCard {
            BsEntry("TXT 目录规则", "本地 txt 章节拆分规则（启停 / 编辑 / 排序）") { onOpen(BookSettingsPage.TOC_RULE) }
            BsDivider()
            BsEntry("替换管理", "正文净化替换规则（启停 / 编辑）") { onOpen(BookSettingsPage.REPLACE_RULE) }
            BsDivider()
            BsEntry("书签", "查看 / 删除已添加的书签") { onOpen(BookSettingsPage.BOOKMARK) }
            BsDivider()
            BsEntry("阅读记录", "查看 / 删除阅读时长记录") { onOpen(BookSettingsPage.READ_RECORD) }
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
        Spacer(Modifier.height(28.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

// ---------------------------------------------------------------- TXT 目录规则（样板页）

@Composable
private fun TocRulePage(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val rules by remember {
        appDb.txtTocRuleDao.observeAll().map { list ->
            list.map { TocRuleUi(it.id, it.name, it.rule, it.example, it.enable) }
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var editing by remember { mutableStateOf<TocRuleUi?>(null) }
    var creating by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var menuFor by remember { mutableStateOf<Long?>(null) }

    BsScaffold(
        title = "TXT 目录规则",
        onBack = onBack,
        trailing = {
            IconButton(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, contentDescription = "新建规则")
            }
        },
        bottomBar = {
            MultiSelectBar(
                total = rules.size,
                selectedCount = selected.size,
                onSelectAll = {
                    selected = if (selected.size == rules.size) emptySet() else rules.map { it.id }.toSet()
                },
                onInvert = { selected = rules.map { it.id }.toSet() - selected },
                onDelete = { if (selected.isNotEmpty()) pendingDelete = selected },
            )
        },
    ) {
        if (rules.isEmpty()) {
            BsEmpty("暂无 TXT 目录规则，点右上角 ＋ 新建")
        } else {
            rules.forEach { rule ->
                CompactRow(
                    checked = rule.id in selected,
                    onCheckedChange = { on ->
                        selected = if (on) selected + rule.id else selected - rule.id
                    },
                    title = rule.name.ifBlank { "未命名规则" },
                    subtitle = rule.example?.takeIf { it.isNotBlank() } ?: rule.rule,
                ) {
                    Switch(
                        checked = rule.enable,
                        onCheckedChange = { enabled ->
                            scope.launch(Dispatchers.IO) {
                                val r = appDb.txtTocRuleDao.get(rule.id) ?: return@launch
                                r.enable = enabled
                                appDb.txtTocRuleDao.update(r)
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = QuewanTheme.colors.accent),
                    )
                    IconButton(onClick = { editing = rule }) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑", tint = QuewanTheme.colors.onSurfaceVariant)
                    }
                    RowOverflowMenu(
                        expanded = menuFor == rule.id,
                        onExpandedChange = { menuFor = if (it) rule.id else null },
                        onTop = {
                            scope.launch(Dispatchers.IO) {
                                val dao = appDb.txtTocRuleDao
                                dao.get(rule.id)?.let {
                                    it.serialNumber = dao.minOrder - 1
                                    dao.update(it)
                                }
                            }
                        },
                        onBottom = {
                            scope.launch(Dispatchers.IO) {
                                val dao = appDb.txtTocRuleDao
                                dao.get(rule.id)?.let {
                                    it.serialNumber = dao.maxOrder + 1
                                    dao.update(it)
                                }
                            }
                        },
                        onDelete = { pendingDelete = setOf(rule.id) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (creating || editing != null) {
        // 新建：serialNumber = maxOrder + 1；编辑：写回名称/正则
        RuleEditDialog(
            title = if (editing == null) "新建 TXT 目录规则" else "编辑 TXT 目录规则",
            initialName = editing?.name ?: "",
            initialRule = editing?.rule ?: "",
            ruleLabel = "章节正则（rule）",
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { name, regex, _ ->
                val target = editing
                scope.launch(Dispatchers.IO) {
                    val dao = appDb.txtTocRuleDao
                    if (target == null) {
                        dao.insert(
                            TxtTocRule(
                                id = System.currentTimeMillis(),
                                name = name,
                                rule = regex,
                                enable = true,
                                serialNumber = dao.maxOrder + 1,
                            ),
                        )
                    } else {
                        dao.get(target.id)?.let {
                            it.name = name
                            it.rule = regex
                            dao.update(it)
                        }
                    }
                }
                creating = false
                editing = null
            },
        )
    }
    if (pendingDelete.isNotEmpty()) {
        ConfirmDeleteDialog(
            count = pendingDelete.size,
            what = "规则",
            onConfirm = {
                val ids = pendingDelete
                pendingDelete = emptySet()
                scope.launch(Dispatchers.IO) {
                    ids.forEach { id -> appDb.txtTocRuleDao.get(id)?.let { appDb.txtTocRuleDao.delete(it) } }
                }
                selected = selected - ids
            },
            onDismiss = { pendingDelete = emptySet() },
        )
    }
}

/** 名称 + 正则/替换内容 的通用编辑弹窗（TXT 规则 / 替换规则共用）。 */
@Composable
private fun RuleEditDialog(
    title: String,
    initialName: String,
    initialRule: String,
    ruleLabel: String,
    initialReplacement: String? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, rule: String, replacement: String) -> Unit,
) {
    val colors = QuewanTheme.colors
    var name by remember { mutableStateOf(initialName) }
    var rule by remember { mutableStateOf(initialRule) }
    var replacement by remember { mutableStateOf(initialReplacement ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(title, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), color = colors.onSurface) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = rule,
                    onValueChange = { rule = it },
                    label = { Text(ruleLabel) },
                    singleLine = false,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions.Default,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (initialReplacement != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = replacement,
                        onValueChange = { replacement = it },
                        label = { Text("替换为") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), rule.trim(), replacement) },
                enabled = name.isNotBlank() && rule.isNotBlank(),
            ) { Text("保存", color = colors.accent, fontSize = 15.sp) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = colors.accent, fontSize = 15.sp) } },
    )
}

// ---------------------------------------------------------------- 替换管理

@Composable
private fun ReplaceRulePage(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val rules by remember {
        appDb.replaceRuleDao.flowAll().map { list ->
            list.map { ReplaceRuleUi(it.id, it.name, it.pattern, it.replacement, it.isEnabled) }
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var editing by remember { mutableStateOf<ReplaceRuleUi?>(null) }
    var creating by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var menuFor by remember { mutableStateOf<Long?>(null) }

    BsScaffold(
        title = "替换管理",
        onBack = onBack,
        trailing = {
            IconButton(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, contentDescription = "新建替换规则")
            }
        },
        bottomBar = {
            MultiSelectBar(
                total = rules.size,
                selectedCount = selected.size,
                onSelectAll = {
                    selected = if (selected.size == rules.size) emptySet() else rules.map { it.id }.toSet()
                },
                onInvert = { selected = rules.map { it.id }.toSet() - selected },
                onDelete = { if (selected.isNotEmpty()) pendingDelete = selected },
            )
        },
    ) {
        if (rules.isEmpty()) {
            BsEmpty("暂无替换规则，点右上角 ＋ 新建")
        } else {
            rules.forEach { rule ->
                CompactRow(
                    checked = rule.id in selected,
                    onCheckedChange = { on -> selected = if (on) selected + rule.id else selected - rule.id },
                    title = rule.name.ifBlank { rule.pattern },
                    subtitle = rule.pattern,
                ) {
                    Switch(
                        checked = rule.isEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch(Dispatchers.IO) {
                                val r = appDb.replaceRuleDao.findById(rule.id) ?: return@launch
                                r.isEnabled = enabled
                                appDb.replaceRuleDao.update(r)
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = QuewanTheme.colors.accent),
                    )
                    IconButton(onClick = { editing = rule }) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑", tint = QuewanTheme.colors.onSurfaceVariant)
                    }
                    RowOverflowMenu(
                        expanded = menuFor == rule.id,
                        onExpandedChange = { menuFor = if (it) rule.id else null },
                        onTop = {
                            scope.launch(Dispatchers.IO) {
                                val dao = appDb.replaceRuleDao
                                dao.findById(rule.id)?.let {
                                    it.order = dao.minOrder - 1
                                    dao.update(it)
                                }
                            }
                        },
                        onBottom = {
                            scope.launch(Dispatchers.IO) {
                                val dao = appDb.replaceRuleDao
                                dao.findById(rule.id)?.let {
                                    it.order = dao.maxOrder + 1
                                    dao.update(it)
                                }
                            }
                        },
                        onDelete = { pendingDelete = setOf(rule.id) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (creating || editing != null) {
        RuleEditDialog(
            title = if (editing == null) "新建替换规则" else "编辑替换规则",
            initialName = editing?.name ?: "",
            initialRule = editing?.pattern ?: "",
            ruleLabel = "匹配正则（pattern）",
            initialReplacement = editing?.replacement ?: "",
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { name, pattern, replacement ->
                val target = editing
                scope.launch(Dispatchers.IO) {
                    val dao = appDb.replaceRuleDao
                    if (target == null) {
                        dao.insert(
                            ReplaceRule(
                                id = System.currentTimeMillis(),
                                name = name,
                                pattern = pattern,
                                replacement = replacement,
                                isEnabled = true,
                                order = dao.maxOrder + 1,
                            ),
                        )
                    } else {
                        dao.findById(target.id)?.let {
                            it.name = name
                            it.pattern = pattern
                            it.replacement = replacement
                            dao.update(it)
                        }
                    }
                }
                creating = false
                editing = null
            },
        )
    }
    if (pendingDelete.isNotEmpty()) {
        ConfirmDeleteDialog(
            count = pendingDelete.size,
            what = "替换规则",
            onConfirm = {
                val ids = pendingDelete
                pendingDelete = emptySet()
                scope.launch(Dispatchers.IO) {
                    ids.forEach { id -> appDb.replaceRuleDao.findById(id)?.let { appDb.replaceRuleDao.delete(it) } }
                }
                selected = selected - ids
            },
            onDismiss = { pendingDelete = emptySet() },
        )
    }
}

// ---------------------------------------------------------------- 书签

@Composable
private fun BookmarkPage(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val bookmarks by remember {
        appDb.bookmarkDao.flowAll().map { list ->
            list.map { BookmarkUi(it.time, it.bookName, it.chapterName, it.chapterIndex) }
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var pendingDelete by remember { mutableStateOf<Set<Long>>(emptySet()) }

    BsScaffold(
        title = "书签",
        onBack = onBack,
        bottomBar = {
            MultiSelectBar(
                total = bookmarks.size,
                selectedCount = selected.size,
                onSelectAll = {
                    selected = if (selected.size == bookmarks.size) emptySet() else bookmarks.map { it.time }.toSet()
                },
                onInvert = { selected = bookmarks.map { it.time }.toSet() - selected },
                onDelete = { if (selected.isNotEmpty()) pendingDelete = selected },
            )
        },
    ) {
        if (bookmarks.isEmpty()) {
            BsEmpty("暂无书签")
        } else {
            bookmarks.forEach { bm ->
                CompactRow(
                    checked = bm.time in selected,
                    onCheckedChange = { on -> selected = if (on) selected + bm.time else selected - bm.time },
                    title = bm.bookName.ifBlank { "未知书籍" },
                    subtitle = bm.chapterName.ifBlank { "第 ${bm.chapterIndex + 1} 章" },
                ) {
                    IconButton(onClick = { pendingDelete = setOf(bm.time) }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "删除", tint = QuewanTheme.colors.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (pendingDelete.isNotEmpty()) {
        ConfirmDeleteDialog(
            count = pendingDelete.size,
            what = "书签",
            onConfirm = {
                val ids = pendingDelete
                pendingDelete = emptySet()
                scope.launch(Dispatchers.IO) {
                    appDb.bookmarkDao.all.filter { it.time in ids }.forEach { appDb.bookmarkDao.delete(it) }
                }
                selected = selected - ids
            },
            onDismiss = { pendingDelete = emptySet() },
        )
    }
}

// ---------------------------------------------------------------- 阅读记录

@Composable
private fun ReadRecordPage(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var records by remember { mutableStateOf<List<ReadRecordUi>>(emptyList()) }
    LaunchedEffect(Unit) {
        records = kotlin.runCatching {
            appDb.readRecordDao.all.sortedByDescending { it.lastRead }
                .map { ReadRecordUi(it.bookName, it.readTime) }
        }.getOrDefault(emptyList())
    }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var pendingDelete by remember { mutableStateOf<Set<String>>(emptySet()) }

    BsScaffold(
        title = "阅读记录",
        onBack = onBack,
        bottomBar = {
            MultiSelectBar(
                total = records.size,
                selectedCount = selected.size,
                onSelectAll = {
                    selected = if (selected.size == records.size) emptySet() else records.map { it.bookName }.toSet()
                },
                onInvert = { selected = records.map { it.bookName }.toSet() - selected },
                onDelete = { if (selected.isNotEmpty()) pendingDelete = selected },
            )
        },
    ) {
        if (records.isEmpty()) {
            BsEmpty("暂无阅读记录")
        } else {
            records.forEach { rec ->
                CompactRow(
                    checked = rec.bookName in selected,
                    onCheckedChange = { on -> selected = if (on) selected + rec.bookName else selected - rec.bookName },
                    title = rec.bookName.ifBlank { "未知书籍" },
                    subtitle = "阅读 ${rec.readTime / 60000} 分钟",
                ) {
                    IconButton(onClick = { pendingDelete = setOf(rec.bookName) }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "删除", tint = QuewanTheme.colors.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (pendingDelete.isNotEmpty()) {
        ConfirmDeleteDialog(
            count = pendingDelete.size,
            what = "阅读记录",
            onConfirm = {
                val names = pendingDelete
                pendingDelete = emptySet()
                scope.launch(Dispatchers.IO) {
                    names.forEach { appDb.readRecordDao.deleteByName(it) }
                    records = appDb.readRecordDao.all.sortedByDescending { it.lastRead }
                        .map { ReadRecordUi(it.bookName, it.readTime) }
                }
                selected = selected - names
            },
            onDismiss = { pendingDelete = emptySet() },
        )
    }
}

// ---------------------------------------------------------------- 关于

@Composable
private fun AboutPage(onBack: () -> Unit) {
    val colors = QuewanTheme.colors
    BsScaffold(title = "关于", onBack = onBack) {
        Spacer(Modifier.height(8.dp))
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
        Spacer(Modifier.height(28.dp))
        Spacer(Modifier.navigationBarsPadding())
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
