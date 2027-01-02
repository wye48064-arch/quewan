// S2.2：书架补齐的 UI 组件（分组 Tab / 排序 chip 行 / ⋮ 与 ⊕ 菜单 / 书架布局 / 分组管理 / 日志 / 批量管理）
// 玻璃路径全部用原生 Glasmio 组件（GlasmioMenu / GlasmioAlertDialog / GlasmioSwitch / GlasmioIconButton），
// 不自绘玻璃浮层、不新建采样宿主；glass == false 走 M3 等价件。
package io.legado.app.shelf

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ColumnScope
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioAlertButton
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioAlertFieldGroup
import io.github.neoruaa.glasmio.ui.GlasmioAlertTextField
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import com.quewan.core.ui.theme.QuewanTheme
import io.legado.app.constant.AppLog
import io.legado.app.data.entities.BookGroup
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------- 分组 Tab 行（指示条 spring 动画）

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ShelfGroupTabs(
    tabs: List<ShelfTab>,
    selectedId: Long,
    onSelect: (Long) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val positions = remember { mutableMapOf<Long, Pair<Float, Float>>() }
    val animX = remember { Animatable(0f) }
    val animW = remember { Animatable(0f) }
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(selectedId, positions[selectedId]) {
        val pos = positions[selectedId] ?: return@LaunchedEffect
        val targetX = pos.first
        val targetW = (pos.second - with(density) { 16.dp.toPx() }).coerceAtLeast(0f)
        if (!ready) {
            animX.snapTo(targetX + with(density) { 8.dp.toPx() })
            animW.snapTo(targetW)
            ready = true
        } else {
            val spec = spring<Float>(dampingRatio = 0.80f, stiffness = 500f)
            launch { animX.animateTo(targetX + with(density) { 8.dp.toPx() }, spec) }
            launch { animW.animateTo(targetW, spec) }
        }
    }

    Box(modifier.horizontalScroll(scroll)) {
        Box {
            Row(Modifier.height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEach { tab ->
                    val selected = tab.id == selectedId
                    Box(
                        Modifier
                            .onGloballyPositioned { c ->
                                positions[tab.id] = c.positionInParent().x to c.size.width.toFloat()
                            }
                            .combinedClickable(onClick = { onSelect(tab.id) }, onLongClick = onLongPress)
                            .height(36.dp)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tab.label,
                            style = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) colors.onSurface else if (dark) TextSecondaryDark else TextSecondaryLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            // 指示条：宽 = tab 宽 − 16dp、高 3dp、距底 4dp、accent
            val xDp = with(density) { animX.value.toDp() }
            val wDp = with(density) { animW.value.toDp() }
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = xDp)
                    .width(wDp)
                    .padding(bottom = 2.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(colors.accent),
            )
        }
    }
}


// ---------------------------------------------------------------- 批量管理操作条（管理模式下替换 Tab 行）

@Composable
internal fun ShelfManageBar(
    selectedCount: Int,
    totalCount: Int,
    onSelectAll: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    Row(
        modifier.fillMaxWidth().height(36.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "已选 $selectedCount 本",
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        ManageTextButton("全选", onClick = onSelectAll)
        ManageTextButton("移动", onClick = onMove, enabled = selectedCount > 0)
        ManageTextButton("删除", onClick = onDelete, enabled = selectedCount > 0, danger = true)
        ManageTextButton("取消", onClick = onCancel)
    }
    if (totalCount == 0) Spacer(Modifier.height(0.dp))
}

@Composable
private fun ManageTextButton(text: String, onClick: () -> Unit, enabled: Boolean = true, danger: Boolean = false) {
    val colors = QuewanTheme.colors
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = when {
                !enabled -> colors.onSurfaceVariant
                danger -> Color(0xFFFF3B30)
                else -> colors.accent
            },
        )
    }
}

// ---------------------------------------------------------------- 排序 chip 行

@Composable
internal fun SortChipsRow(current: ShelfSort, onPick: (ShelfSort) -> Unit, modifier: Modifier = Modifier) {
    val colors = QuewanTheme.colors
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    Row(
        modifier.fillMaxWidth().height(48.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "排序",
            style = TextStyle(fontSize = 11.sp),
            color = if (dark) TextSecondaryDark else TextSecondaryLight,
        )
        ShelfSort.entries.forEach { option ->
            val selected = option == current
            Box(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.surfaceContainer)
                    .clickable { onPick(option) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    text = option.label,
                    style = TextStyle(fontSize = 13.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal),
                    color = if (selected) colors.accent else if (dark) TextSecondaryDark else TextSecondaryLight,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- 菜单行定义 + ⋮ / ⊕ 菜单

@Stable
internal class ShelfCallbacks(
    val onOpenSettings: () -> Unit,
    val onAddLocal: () -> Unit,
    val onUpdateToc: () -> Unit,
    val onOpenGroupManage: () -> Unit,
    val onOpenLayout: () -> Unit,
    val onEnterManage: () -> Unit,
    val onExport: () -> Unit,
    val onImportList: () -> Unit,
    val onOpenLogs: () -> Unit,
)

internal data class ShelfMenuEntry(
    val key: String,
    val title: String,
    val sectionStart: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/** ⋮ 溢出菜单项（S2.2 可用项；未实现项不显示灰项）。 */
internal fun buildOverflowEntries(c: ShelfCallbacks, booksEmpty: Boolean): List<ShelfMenuEntry> = listOf(
    ShelfMenuEntry("update_toc", "更新目录", sectionStart = true, enabled = !booksEmpty, onClick = c.onUpdateToc),
    ShelfMenuEntry("add_local", "添加本地书", sectionStart = true, onClick = c.onAddLocal),
    ShelfMenuEntry("manage", "书架管理", sectionStart = true, enabled = !booksEmpty, onClick = c.onEnterManage),
    ShelfMenuEntry("groups", "分组管理", onClick = c.onOpenGroupManage),
    ShelfMenuEntry("layout", "书架布局", onClick = c.onOpenLayout),
    ShelfMenuEntry("export", "导出书单", sectionStart = true, enabled = !booksEmpty, onClick = c.onExport),
    ShelfMenuEntry("import", "导入书单", onClick = c.onImportList),
    ShelfMenuEntry("logs", "日志", sectionStart = true, onClick = c.onOpenLogs),
)

private const val MENU_ROW_HEIGHT_DP = 44
private const val MENU_CHIPS_HEIGHT_DP = 48

/** ⋮ 溢出：原生 GlasmioMenu，顶部排序 chip 行 + 分组分隔线 + 条目。 */
@Composable
internal fun ShelfOverflowMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    sort: ShelfSort,
    onSort: (ShelfSort) -> Unit,
    entries: List<ShelfMenuEntry>,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    val screenH = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    val dividerCount = entries.withIndex().count { (i, e) -> e.sectionStart && i > 0 }
    val contentHeight = MENU_CHIPS_HEIGHT_DP + 1 + entries.size * MENU_ROW_HEIGHT_DP + dividerCount * 13 + 16
    val menuHeight = minOf(contentHeight, (screenH - 110).coerceAtLeast(240))
    GlasmioMenu(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        itemCount = entries.size,
        modifier = modifier,
        backdrop = LocalGlassBackdrop.current,
        menuWidth = 240.dp,
        heightOverride = menuHeight.dp,
        anchor = { onClick ->
            GlasmioIconButton(onClick = onClick, size = 48.dp) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "更多",
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        content = { bd, close ->
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SortChipsRow(current = sort, onPick = { onSort(it) })
                Box(Modifier.fillMaxWidth().height(1.dp).padding(horizontal = 12.dp).background(colors.divider))
                entries.forEachIndexed { index, entry ->
                    if (entry.sectionStart && index > 0) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .padding(horizontal = 12.dp)
                                .height(1.dp)
                                .background(colors.divider),
                        )
                    }
                    GlasmioMenuItem(
                        title = entry.title,
                        onClick = {
                            close()
                            entry.onClick()
                        },
                        enabled = entry.enabled,
                        rowHeight = MENU_ROW_HEIGHT_DP.dp,
                        backdrop = bd,
                    )
                }
            }
        },
    )
}

// ---------------------------------------------------------------- 通用弹窗壳（玻璃 / M3）

@Composable
internal fun ShelfDialog(
    visible: Boolean,
    title: String,
    message: String? = null,
    glass: Boolean,
    confirmText: String?,
    onConfirm: (() -> Unit)? = null,
    dismissText: String = "取消",
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    if (!visible) return
    val colors = QuewanTheme.colors
    if (glass) {
        val buttons = buildList {
            add(GlasmioAlertButtonSpec(dismissText, onDismiss, GlasmioAlertButtonRole.Cancel))
            if (confirmText != null && onConfirm != null) {
                add(GlasmioAlertButtonSpec(confirmText, onConfirm))
            }
        }
        GlasmioAlertDialog(
            onDismissRequest = onDismiss,
            title = title,
            // 整块对话框布局自行排（不用库内 title 槽 + 内置 buttons 槽）：
            // 库内 AlertSurface = inner Column(padding bottom 24dp, spacedBy 10) { title } 再 content()，
            // 且把 IosTypography.headline（大行高）经 LocalTextStyle 泄漏给内容 → 小标签行框被撑高、
            // 标题到首组间距实测 ~59dp。改为：标题/正文/按钮全部放进 titleContent 自排，
            // buttons 传空、content 传空 → 标题→首组 = 12dp（与段间距一致）、内容→按钮 = 16dp，可完全对齐。
            titleContent = {
                val body = content
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        text = title,
                        style = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
                        color = LocalGlassColors.current.content,
                    )
                    if (!message.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = message,
                            style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
                            color = LocalGlassColors.current.secondaryContent,
                        )
                    }
                    // 标题→首组：8dp（叠加字形行框上下留白后，可视间距 ≈12dp，与段间距一致）
                    Spacer(Modifier.height(8.dp))
                    body()
                    if (buttons.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            buttons.forEach { b ->
                                GlasmioAlertButton(
                                    text = b.label,
                                    onClick = { if (visible && b.enabled) b.onClick() },
                                    modifier = Modifier.weight(1f),
                                    role = b.role,
                                    enabled = b.enabled,
                                )
                            }
                        }
                    }
                }
            },
            message = null,
            backdrop = LocalGlassBackdrop.current,
            buttons = emptyList(),
            visible = visible,
            content = {},
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = colors.surface,
            title = { Text(title, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), color = colors.onSurface) },
            text = {
                Column {
                    message?.let {
                        Text(it, style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp), color = colors.onSurfaceVariant)
                    }
                    content()
                }
            },
            confirmButton = {
                if (confirmText != null && onConfirm != null) {
                    TextButton(onClick = onConfirm) { Text(confirmText, color = colors.accent) }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(dismissText, color = colors.accent) }
            },
        )
    }
}

@Composable
internal fun ShelfOptionChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = QuewanTheme.colors
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            ),
            color = if (selected) colors.accent else colors.onSurface,
        )
    }
}

@Composable
internal fun ShelfOptionLabel(text: String) {
    val colors = QuewanTheme.colors
    Text(
        text = text,
        style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
        color = colors.onSurfaceVariant,
    )
}

/** 弹窗内一个分组：标签 + 控件（标签↔控件 8dp）。 */
@Composable
private fun ShelfOptionSection(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ShelfOptionLabel(label)
        content()
    }
}

// ---------------------------------------------------------------- 书架布局弹窗（列数 / 显示书名 / 未读角标 / 排序）

@Composable
internal fun ShelfLayoutDialog(
    glass: Boolean,
    columns: Int,
    showName: Boolean,
    showUnread: Boolean,
    sort: ShelfSort,
    onColumns: (Int) -> Unit,
    onShowName: (Boolean) -> Unit,
    onShowUnread: (Boolean) -> Unit,
    onSort: (ShelfSort) -> Unit,
    onDismiss: () -> Unit,
) {
    ShelfDialog(
        visible = true,
        title = "书架布局",
        glass = glass,
        confirmText = null,
        onDismiss = onDismiss,
    ) {
        // 段间距统一 12dp（标题→列数 也是 12dp，由 ShelfDialog 的 top 2dp + 库 spacedBy 10 得到）
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShelfOptionSection("列数") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShelfOptionChip("三列", columns != 1, { onColumns(3) })
                    ShelfOptionChip("单列", columns == 1, { onColumns(1) })
                }
            }
            ShelfOptionSection("显示") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("书名", style = TextStyle(fontSize = 14.sp, lineHeight = 18.sp), color = QuewanTheme.colors.onSurface)
                        if (glass) {
                            GlasmioSwitch(checked = showName, onCheckedChange = onShowName)
                        } else {
                            ShelfOptionChip(if (showName) "显示" else "隐藏", showName, { onShowName(!showName) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("未读角标", style = TextStyle(fontSize = 14.sp, lineHeight = 18.sp), color = QuewanTheme.colors.onSurface)
                        if (glass) {
                            GlasmioSwitch(checked = showUnread, onCheckedChange = onShowUnread)
                        } else {
                            ShelfOptionChip(if (showUnread) "显示" else "隐藏", showUnread, { onShowUnread(!showUnread) })
                        }
                    }
                }
            }
            ShelfOptionSection("排序") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShelfSort.entries.forEach { option ->
                        ShelfOptionChip(option.label, option == sort, { onSort(option) })
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 分组管理弹窗

@Composable
internal fun ShelfGroupManageDialog(
    glass: Boolean,
    groups: List<BookGroup>,
    onCreate: (String) -> Unit,
    onRename: (BookGroup, String) -> Unit,
    onToggleShow: (BookGroup, Boolean) -> Unit,
    onDelete: (BookGroup) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = QuewanTheme.colors
    var inputFor by remember { mutableStateOf<BookGroup?>(null) }
    var creating by remember { mutableStateOf(false) }

    ShelfDialog(
        visible = true,
        title = "分组管理",
        glass = glass,
        confirmText = "新建分组",
        onConfirm = { creating = true },
        dismissText = "关闭",
        onDismiss = onDismiss,
    ) {
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
            if (groups.isEmpty()) {
                Text(
                    text = "还没有自定义分组，点「新建分组」创建",
                    style = TextStyle(fontSize = 13.sp),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            groups.forEach { group ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = group.groupName.ifBlank { "分组${group.groupId}" },
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ManageTextButton("改名", onClick = { inputFor = group })
                    if (glass) {
                        GlasmioSwitch(
                            checked = group.show,
                            onCheckedChange = { onToggleShow(group, it) },
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    } else {
                        ManageTextButton(if (group.show) "显示" else "隐藏", onClick = { onToggleShow(group, !group.show) })
                    }
                    ManageTextButton("删除", onClick = { onDelete(group) }, danger = true)
                }
            }
        }
    }

    if (creating || inputFor != null) {
        var text by remember(creating, inputFor) {
            mutableStateOf(TextFieldValue(inputFor?.groupName ?: ""))
        }
        val editing = inputFor
        ShelfDialog(
            visible = true,
            title = if (editing == null) "新建分组" else "重命名分组",
            glass = glass,
            confirmText = "确定",
            onConfirm = {
                val name = text.text.trim()
                if (name.isNotEmpty()) {
                    if (editing == null) onCreate(name) else onRename(editing, name)
                }
                creating = false
                inputFor = null
            },
            onDismiss = {
                creating = false
                inputFor = null
            },
        ) {
            if (glass) {
                GlasmioAlertFieldGroup {
                    GlasmioAlertTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = "分组名称",
                        keyboardOptions = KeyboardOptions.Default,
                    )
                }
            } else {
                androidx.compose.material3.OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- 日志弹窗

@Composable
internal fun ShelfLogsDialog(glass: Boolean, onDismiss: () -> Unit) {
    val colors = QuewanTheme.colors
    val logs = remember { AppLog.logs.takeLast(40).reversed() }
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    ShelfDialog(
        visible = true,
        title = "日志",
        message = if (logs.isEmpty()) "暂无日志" else "最近 ${logs.size} 条",
        glass = glass,
        confirmText = null,
        dismissText = "关闭",
        onDismiss = onDismiss,
    ) {
        if (logs.isNotEmpty()) {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                logs.forEach { (time, msg, err) ->
                    Text(
                        text = "${fmt.format(Date(time))}  $msg${err?.let { " · ${it.localizedMessage}" } ?: ""}",
                        style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 3.dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 书架管理（批量删除确认）

@Composable
internal fun ShelfManageDeleteDialog(glass: Boolean, count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ShelfDialog(
        visible = true,
        title = "删除所选书籍？",
        message = "将删除所选的 $count 本书及其本地文件，不可恢复。",
        glass = glass,
        confirmText = "删除",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** 选择模式卡片右上角的勾选指示（管理模式下叠加在封面上）。 */
@Composable
internal fun ShelfSelectMark(selected: Boolean, modifier: Modifier = Modifier) {
    val colors = QuewanTheme.colors
    Box(
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) colors.accent else Color.Black.copy(alpha = 0.35f))
            .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = "已选", tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
internal fun ShelfDeleteIcon(contentDescription: String = "删除", modifier: Modifier = Modifier) {
    Icon(Icons.Filled.Delete, contentDescription = contentDescription, modifier = modifier)
}

// ---------------------------------------------------------------- 移动到分组弹窗（书架管理）

@Composable
internal fun ShelfMoveGroupDialog(
    glass: Boolean,
    groups: List<BookGroup>,
    count: Int,
    onMove: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = QuewanTheme.colors
    ShelfDialog(
        visible = true,
        title = "移动 $count 本书到…",
        message = if (groups.isEmpty()) "还没有自定义分组，请先在「分组管理」新建" else null,
        glass = glass,
        confirmText = null,
        dismissText = "关闭",
        onDismiss = onDismiss,
    ) {
        Column {
            groups.filter { it.groupId >= 0 }.sortedBy { it.order }.forEach { g ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            onMove(g.groupId)
                            onDismiss()
                        }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = g.groupName.ifBlank { "分组${g.groupId}" },
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        onMove(0L)
                        onDismiss()
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "移出分组",
                    style = TextStyle(fontSize = 15.sp),
                    color = colors.accent,
                )
            }
        }
    }
}
