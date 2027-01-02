// S2 Step 1C：Compose 书架（Legado 骨架 + quewan 皮肤 + Glasmio 玻璃按钮）
// 视觉基线：E:/Doubao/work/2027-01-01-23-28-03/quewan-S2-书库UI规范.md（v1.0）
// 数据：Room `books` 表 Flow（io.legado.app.data.appDb.bookDao.flowAll()）→ 进度/目录由 1B 阅读器回写
package io.legado.app.shelf

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quewan.core.storage.SettingsRepository
import com.quewan.core.ui.component.PageScrollBus
import com.quewan.core.ui.glass.GlassSwitch
import com.quewan.core.ui.theme.QuewanTheme
import io.github.neoruaa.glasmio.glass.GlasmioTopBarEffect
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlasmioTopBarEffect
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.ui.GlasmioActivityIndicator
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlasmioToolbarActionStyle
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.scaffold.GlasmioPageBody
import io.github.neoruaa.glasmio.scaffold.GlasmioTitleMode
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioTitleTransitionState
import io.github.neoruaa.glasmio.ui.GlasmioTopBar
import io.github.neoruaa.glasmio.ui.GlasmioTopBarStyle
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookGroup
import io.legado.app.ui.book.read.ReadBookActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 玻璃门控（UI 规范 §3.2/§3.4）：API≥31 + 液态玻璃开关开 + 引擎非 Backdrop。
 * 不满足时整页走 M3 实色降级（位置/间距/触控区不变，版式零跳动）。
 *
 * P0 教训（2027-01-02 真机实锤）：书架页位于 app 外壳 `GlasmioBackdropHost(sampledContent = QuewanNavHost)`
 * 的采样层内，页内再嵌第二个 `GlasmioBackdropHost` → RenderNode 成环 → RenderThread `Fatal signal 11`。
 * 现方案：页内**不新建**任何 `GlasmioBackdropHost`；玻璃路径改用 Glasmio 官方
 * [GlasmioPinnedPage]（其内部只用一个 `rememberLayerBackdrop()` + `conditionalLayerBackdrop`
 * 导出 content 层，顶栏与模糊带为兄弟节点采样该层，不提供 LocalGlassBackdrop 给 content）。
 */
@Composable
private fun rememberShelfGlass(): Boolean {
    val context = LocalContext.current
    val switchOn = GlassSwitch.isEnabled
    val engine by remember(context) {
        SettingsRepository(context.applicationContext).glassEngineFlow
    }.collectAsStateWithLifecycle(initialValue = SettingsRepository.ENGINE_GLASMIO)
    return Build.VERSION.SDK_INT >= 31 && switchOn && engine != SettingsRepository.ENGINE_BACKDROP
}

/**
 * 书库页内左右滑手势 → 切换分组 Tab（不是切库：切库只走底栏点击）。
 * 阈值同旧切库手势：拖过 22% 屏宽或速度 ≥900px/s；横向 slop 后才消费，竖向滚动/卡片点击不受影响。
 */
@Composable
private fun rememberGroupSwipeModifier(enabled: Boolean, onSwipe: (Int) -> Unit): Modifier {
    val enabledState = rememberUpdatedState(enabled)
    val onSwipeState = rememberUpdatedState(onSwipe)
    return remember(enabled) {
        Modifier.pointerInput(enabled) {
            if (!enabled) return@pointerInput
            var totalDx = 0f
            var velocityX = 0f
            var dragStartAt = 0L
            var lastEventTime = 0L
            detectHorizontalDragGestures(
                onDragStart = {
                    totalDx = 0f
                    velocityX = 0f
                    dragStartAt = SystemClock.uptimeMillis()
                    lastEventTime = dragStartAt
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    totalDx += dragAmount
                    val t = change.uptimeMillis
                    if (t > lastEventTime) {
                        velocityX = 0.6f * velocityX + 0.4f * (dragAmount / (t - lastEventTime) * 1000f)
                        lastEventTime = t
                    }
                },
                onDragEnd = {
                    if (!enabledState.value) return@detectHorizontalDragGestures
                    val elapsed = (lastEventTime - dragStartAt).coerceAtLeast(1L)
                    val avgVelocityX = totalDx / elapsed * 1000f
                    val speed = maxOf(abs(velocityX), abs(avgVelocityX))
                    if (abs(totalDx) >= size.width * 0.22f || speed >= 900f) {
                        onSwipeState.value(if (totalDx < 0f) +1 else -1)
                    }
                },
                onDragCancel = { },
            )
        }
    }
}

/**
 * 书库页（S2.2）。由 `LegadoBookInitializer` 注册到 `RouteKey.BOOKSHELF`。
 *
 * 两条显示路径（[rememberShelfGlass] 门控）：glass → [ShelfPinnedPage]（GlasmioPageBody + TopBar
 * CompactLargeTitle + ProgressiveBlur）；!glass → [ShelfPage]（M3 实色降级）。
 * 顶栏右 2 枚玻璃圆钮：⊕（添加）/ ⋮（溢出）；排序迁入 ⋮ 菜单顶部 chip 行；分组 Tab 在工作区顶部。
 */
@Composable
fun LegadoBookshelfScreen(onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val colors = QuewanTheme.colors
    val dark = isSystemInDarkTheme()
    val glass = rememberShelfGlass()
    val scope = rememberCoroutineScope()

    // 关键：在 Flow 里就转成 ShelfBookUi（data class 全字段 equals）。
    // 不能直接 collect List<Book> —— Book.equals 只比 bookUrl，Compose state 结构相等 → 改 group 不重组（已踩）。
    // initial = null → Loading 态：首帧（Room Flow 未到）不渲染空态，避免"闪空书架"
    val rawBooks by remember {
        appDb.bookDao.flowAll().map { list -> list.map { it.toShelfUi() } }
    }.collectAsStateWithLifecycle(initialValue = null as List<ShelfBookUi>?)
    val loading = rawBooks == null
    val groups by remember { appDb.bookGroupDao.flowAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    // 偏好（AppConfig 持久化：杀进程后保持）
    var sort by remember { mutableStateOf(ShelfPrefs.sort()) }
    var columns by remember { mutableStateOf(ShelfPrefs.columns()) }
    var showName by remember { mutableStateOf(ShelfPrefs.showName()) }
    var showUnread by remember { mutableStateOf(ShelfPrefs.showUnread()) }

    var selectedTabId by rememberSaveable { mutableStateOf(BookGroup.IdAll) }
    var importing by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ShelfBookUi?>(null) }
    var layoutOpen by remember { mutableStateOf(false) }
    var groupManageOpen by remember { mutableStateOf(false) }
    var logsOpen by remember { mutableStateOf(false) }
    var manageMode by remember { mutableStateOf(false) }
    var manageSelected by remember { mutableStateOf(setOf<String>()) }
    var manageDeleteConfirm by remember { mutableStateOf(false) }
    var moveDialogOpen by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()

    // 书架管理（多选态）时，返回/手势先退出多选态，不再直接 finish Activity（且重启后不会残留选择态）
    BackHandler(enabled = manageMode) {
        manageMode = false
        manageSelected = emptySet()
        manageDeleteConfirm = false
        moveDialogOpen = false
    }

    val shelfBooks = rawBooks ?: emptyList()
    val allBooks = sortShelf(shelfBooks, sort)
    val tabs = buildShelfTabs(groups, shelfBooks)
    LaunchedEffect(tabs, selectedTabId) {
        if (tabs.none { it.id == selectedTabId }) selectedTabId = BookGroup.IdAll
    }
    val books = filterShelfBooks(allBooks, selectedTabId)
    // 页内左右滑 = 切分组 Tab（边界静默、manageMode 禁用）
    val onSwipeGroup: (Int) -> Unit = { delta ->
        val idx = tabs.indexOfFirst { it.id == selectedTabId }
        val target = if (idx >= 0) tabs.getOrNull(idx + delta) else null
        if (target != null) selectedTabId = target.id
    }
    val groupSwipeEnabled = tabs.size > 1 && !manageMode && !loading

    // 登记网格滚动状态给 Glasmio 底栏收缩（两条路径共用同一个 gridState）
    DisposableEffect(gridState) {
        PageScrollBus.attach(gridState)
        onDispose { PageScrollBus.detach(gridState) }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        importing = true
        scope.launch {
            val result = ShelfStore.import(context, uris)
            importing = false
            Toast.makeText(context, importSummary(result), Toast.LENGTH_SHORT).show()
        }
    }
    val launchImport: () -> Unit = { picker.launch(arrayOf("*/*")) }

    // 导出 / 导入书单（SAF）
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val nameById = groups.associate { it.groupId to it.groupName }
                val rows = books.map { b ->
                    val gid = groups.firstOrNull { (b.group and it.groupId) != 0L }?.groupId ?: 0L
                    ShelfStore.ShelfExportRow(b.bookUrl, b.name, b.author, gid, nameById[gid] ?: "")
                }
                runCatching { ShelfStore.exportShelf(context, uri, rows) }
                    .onSuccess { Toast.makeText(context, "已导出 ${it} 本", Toast.LENGTH_SHORT).show() }
                    .onFailure { Toast.makeText(context, "导出失败：${it.message}", Toast.LENGTH_SHORT).show() }
            }
        }
    }
    val importListLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { ShelfStore.importShelf(context, uri) }
                    .onSuccess { (updated, skipped) ->
                        Toast.makeText(context, "书单导入：更新 $updated 本，跳过 $skipped 本", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { Toast.makeText(context, "导入书单失败：${it.message}", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    val updateToc: () -> Unit = {
        val targets = books.map { it.bookUrl }
        if (targets.isEmpty()) {
            Toast.makeText(context, "当前分组没有书", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "正在更新目录（${targets.size} 本）…", Toast.LENGTH_SHORT).show()
            scope.launch {
                val (ok, fail) = ShelfStore.updateToc(targets)
                Log.i("ShelfToc", "UPDATE_TOC ok=$ok fail=$fail")
                Toast.makeText(context, "更新目录：成功 $ok，失败 $fail", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val callbacks = ShelfCallbacks(
        onOpenSettings = onOpenSettings,
        onAddLocal = launchImport,
        onUpdateToc = updateToc,
        onOpenGroupManage = { groupManageOpen = true },
        onOpenLayout = { layoutOpen = true },
        onEnterManage = {
            manageMode = true
            manageSelected = emptySet()
        },
        onExport = { exportLauncher.launch("quewan-bookshelf.json") },
        onImportList = { importListLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        onOpenLogs = { logsOpen = true },
    )

    val confirmDelete: () -> Unit = {
        val target = pendingDelete
        pendingDelete = null
        if (target != null) {
            scope.launch {
                val ok = ShelfStore.delete(target.bookUrl)
                if (!ok) Toast.makeText(context, "删除失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        if (glass) {
            ShelfPinnedPage(
                allBooks = allBooks,
                loading = loading,
                tabs = tabs,
                selectedTabId = selectedTabId,
                onSelectTab = { selectedTabId = it },
                sort = sort,
                onSort = {
                    sort = it
                    ShelfPrefs.setSort(it)
                },
                columns = columns,
                showName = showName,
                showUnread = showUnread,
                importing = importing,
                dark = dark,
                gridState = gridState,
                groupSwipeEnabled = groupSwipeEnabled,
                onSwipeGroup = onSwipeGroup,
                hasAnyBooks = allBooks.isNotEmpty(),
                manageMode = manageMode,
                manageSelected = manageSelected,
                callbacks = callbacks,
                onExitManage = {
                    manageMode = false
                    manageSelected = emptySet()
                },
                onSelectAll = { manageSelected = books.map { it.bookUrl }.toSet() },
                onMoveSelected = { moveDialogOpen = true },
                onDeleteSelected = { manageDeleteConfirm = true },
                onBookClick = { book -> openReader(context, book) },
                onBookLongClick = { book -> pendingDelete = book },
                onToggleSelect = { book ->
                    manageSelected = if (book.bookUrl in manageSelected) manageSelected - book.bookUrl
                    else manageSelected + book.bookUrl
                },
            )
        } else {
            ShelfPage(
                books = books,
                loading = loading,
                tabs = tabs,
                selectedTabId = selectedTabId,
                onSelectTab = { selectedTabId = it },
                sort = sort,
                onSort = {
                    sort = it
                    ShelfPrefs.setSort(it)
                },
                columns = columns,
                showName = showName,
                showUnread = showUnread,
                importing = importing,
                dark = dark,
                gridState = gridState,
                groupSwipeEnabled = groupSwipeEnabled,
                onSwipeGroup = onSwipeGroup,
                hasAnyBooks = allBooks.isNotEmpty(),
                manageMode = manageMode,
                manageSelected = manageSelected,
                callbacks = callbacks,
                onExitManage = {
                    manageMode = false
                    manageSelected = emptySet()
                },
                onSelectAll = { manageSelected = books.map { it.bookUrl }.toSet() },
                onMoveSelected = { moveDialogOpen = true },
                onDeleteSelected = { manageDeleteConfirm = true },
                onBookClick = { book -> openReader(context, book) },
                onBookLongClick = { book -> pendingDelete = book },
                onToggleSelect = { book ->
                    manageSelected = if (book.bookUrl in manageSelected) manageSelected - book.bookUrl
                    else manageSelected + book.bookUrl
                },
            )
        }
    }

    // ---------------- 弹窗（玻璃路径用原生 Glasmio 组件；!glass 走 M3） ----------------
    val glassBackdrop: Backdrop? = if (glass) LocalGlassBackdrop.current else null
    pendingDelete?.let { book ->
        ShelfDeleteDialog(
            book = book,
            glass = glass,
            backdrop = glassBackdrop,
            onDismiss = { pendingDelete = null },
            onConfirm = confirmDelete,
        )
    }
    if (layoutOpen) {
        ShelfLayoutDialog(
            glass = glass,
            columns = columns,
            showName = showName,
            showUnread = showUnread,
            sort = sort,
            onColumns = {
                columns = it
                ShelfPrefs.setColumns(it)
            },
            onShowName = {
                showName = it
                ShelfPrefs.setShowName(it)
            },
            onShowUnread = {
                showUnread = it
                ShelfPrefs.setShowUnread(it)
            },
            onSort = {
                sort = it
                ShelfPrefs.setSort(it)
            },
            onDismiss = { layoutOpen = false },
        )
    }
    if (groupManageOpen) {
        ShelfGroupManageDialog(
            glass = glass,
            groups = groups.filter { it.groupId >= 0 }.sortedBy { it.order },
            onCreate = { name ->
                scope.launch(Dispatchers.IO) {
                    val dao = appDb.bookGroupDao
                    if (dao.getByName(name) != null) {
                        withContextMain { Toast.makeText(context, "同名分组已存在", Toast.LENGTH_SHORT).show() }
                    } else {
                        val order = (dao.all.maxOfOrNull { it.order } ?: 0) + 1
                        dao.insert(
                            BookGroup(
                                groupId = dao.getUnusedId(),
                                groupName = name,
                                order = order,
                                show = true,
                            ),
                        )
                    }
                }
            },
            onRename = { group, name ->
                scope.launch(Dispatchers.IO) {
                    val g = appDb.bookGroupDao.getByID(group.groupId) ?: return@launch
                    g.groupName = name
                    appDb.bookGroupDao.update(g)
                }
            },
            onToggleShow = { group, show ->
                scope.launch(Dispatchers.IO) {
                    val g = appDb.bookGroupDao.getByID(group.groupId) ?: return@launch
                    g.show = show
                    appDb.bookGroupDao.update(g)
                }
            },
            onDelete = { group ->
                scope.launch(Dispatchers.IO) {
                    val dao = appDb.bookGroupDao
                    val g = dao.getByID(group.groupId) ?: return@launch
                    dao.delete(g)
                    // 组内书不删：清掉该分组位，书仍在「全部」
                    appDb.bookDao.all.filter { (it.group and g.groupId) != 0L }.forEach { b ->
                        b.group = b.group and g.groupId.inv()
                        appDb.bookDao.update(b)
                    }
                }
            },
            onDismiss = { groupManageOpen = false },
        )
    }
    if (logsOpen) {
        ShelfLogsDialog(glass = glass, onDismiss = { logsOpen = false })
    }
    if (moveDialogOpen) {
        ShelfMoveGroupDialog(
            glass = glass,
            groups = groups,
            count = manageSelected.size,
            onMove = { gid ->
                val urls = manageSelected.toList()
                scope.launch {
                    ShelfStore.setGroup(urls, gid)
                    manageMode = false
                    manageSelected = emptySet()
                }
            },
            onDismiss = { moveDialogOpen = false },
        )
    }
    if (manageDeleteConfirm) {
        ShelfManageDeleteDialog(
            glass = glass,
            count = manageSelected.size,
            onConfirm = {
                manageDeleteConfirm = false
                val urls = manageSelected.toList()
                scope.launch {
                    ShelfStore.deleteMany(urls)
                    manageMode = false
                    manageSelected = emptySet()
                }
            },
            onDismiss = { manageDeleteConfirm = false },
        )
    }
}

/** 把一段 UI 操作切回主线程执行。 */
private suspend fun withContextMain(block: () -> Unit) {
    kotlinx.coroutines.withContext(Dispatchers.Main) { block() }
}

private fun openReader(context: Context, book: ShelfBookUi) {
    runCatching {
        context.startActivity(
            Intent(context, ReadBookActivity::class.java).putExtra("bookUrl", book.bookUrl),
        )
    }.onFailure {
        Toast.makeText(context, "打开失败：${it.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

private fun importSummary(result: ShelfImportResult): String = when {
    result.added > 0 && result.failed > 0 -> "已导入 ${result.added} 本 · 失败 ${result.failed} 个"
    result.added > 0 -> "已导入 ${result.added} 本"
    result.failed > 0 -> "导入失败 ${result.failed} 个"
    else -> "未导入"
}

// ---------------------------------------------------------------- Glasmio PageBody + TopBar(CompactLargeTitle)（glass == true）

@Composable
private fun ShelfPinnedPage(
    allBooks: List<ShelfBookUi>,
    loading: Boolean,
    groupSwipeEnabled: Boolean,
    onSwipeGroup: (Int) -> Unit,
    tabs: List<ShelfTab>,
    selectedTabId: Long,
    onSelectTab: (Long) -> Unit,
    sort: ShelfSort,
    onSort: (ShelfSort) -> Unit,
    columns: Int,
    showName: Boolean,
    showUnread: Boolean,
    importing: Boolean,
    dark: Boolean,
    gridState: LazyGridState,
    hasAnyBooks: Boolean,
    manageMode: Boolean,
    manageSelected: Set<String>,
    callbacks: ShelfCallbacks,
    onExitManage: () -> Unit,
    onSelectAll: () -> Unit,
    onMoveSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onBookClick: (ShelfBookUi) -> Unit,
    onBookLongClick: (ShelfBookUi) -> Unit,
    onToggleSelect: (ShelfBookUi) -> Unit,
) {
    val colors = QuewanTheme.colors
    val books = filterShelfBooks(allBooks, selectedTabId)
    val groupSwipeModifier = rememberGroupSwipeModifier(groupSwipeEnabled, onSwipeGroup)
    // 模糊/回弹进度源：对象直传（走 GlasmioPageBody 的 motion 分支：derivedStateOf + spring + overscroll）
    val transition = rememberGlasmioTitleTransitionState(
        state = gridState,
        mode = GlasmioTitleMode.OnScroll,
    )
    val pageBackdrop = rememberLayerBackdrop()
    val headerInsets = WindowInsets.statusBars.union(WindowInsets.captionBar.only(WindowInsetsSides.Top))
    val headerTop = headerInsets.asPaddingValues().calculateTopPadding()
    // 顶栏 54dp（CompactLargeTitle 行）+ 分组 Tab 36dp（仍在 62+34=96dp 渐进模糊带内）
    val pagePadding = remember(headerTop) {
        PaddingValues(
            start = 0.dp,
            top = headerTop + 54.dp + 36.dp + 8.dp,
            end = 0.dp,
            bottom = 106.dp, // 18 手势 + 64 底栏 + 8 边距 + 16 呼吸
        )
    }
    // ProgressiveBlur：顶栏模糊带 34dp 渐变（无硬边）+ 内容在顶栏下缘渐隐
    CompositionLocalProvider(LocalGlasmioTopBarEffect provides GlasmioTopBarEffect.ProgressiveBlur) {
        Box(Modifier.fillMaxSize()) {
            GlasmioPageBody(
                contentPadding = pagePadding,
                scrollBarState = gridState,
                topBarBlurProgress = transition,
                modifier = Modifier.fillMaxSize(),
                backgroundColor = colors.background,
                backdrop = pageBackdrop,
                showScrollBar = false,
                content = { padding ->
                    if (loading) {
                        // 首帧 Room Flow 未到：不渲染空态/网格（避免闪"空书架"）
                        Box(Modifier.fillMaxSize())
                    } else {
                        // 分组 Tab 切换用 180ms 交叉淡入，避免硬切
                        Crossfade(targetState = selectedTabId, animationSpec = tween(180), label = "shelfTab") { tabId ->
                            val tabBooks = filterShelfBooks(allBooks, tabId)
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                state = gridState,
                                modifier = Modifier.fillMaxSize().then(groupSwipeModifier),
                                contentPadding = PaddingValues(
                                    start = 8.dp,
                                    end = 8.dp,
                                    top = padding.calculateTopPadding(),
                                    bottom = 106.dp,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (tabBooks.isEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "shelf-empty") {
                                        if (hasAnyBooks) {
                                            EmptyGroupInGrid(dark = dark)
                                        } else {
                                            EmptyShelfInGrid(dark = dark, importing = importing, onImport = callbacks.onAddLocal)
                                        }
                                    }
                                } else if (columns == 1) {
                                    // 单列 = Legado 列表行（小封面 + 书名/作者/进度），不是大封面卡
                                    shelfListItems(
                                        books = tabBooks,
                                        dark = dark,
                                        showName = showName,
                                        showUnread = showUnread,
                                        manageMode = manageMode,
                                        manageSelected = manageSelected,
                                        onBookClick = onBookClick,
                                        onBookLongClick = onBookLongClick,
                                        onToggleSelect = onToggleSelect,
                                    )
                                } else {
                                    shelfBookItems(
                                        books = tabBooks,
                                        dark = dark,
                                        showName = showName,
                                        showUnread = showUnread,
                                        manageMode = manageMode,
                                        manageSelected = manageSelected,
                                        onBookClick = onBookClick,
                                        onBookLongClick = onBookLongClick,
                                        onToggleSelect = onToggleSelect,
                                    )
                                }
                            }
                        }
                    }
                },
            )
            CompositionLocalProvider(LocalGlassBackdrop provides pageBackdrop) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(headerInsets)
                        .align(Alignment.TopCenter),
                ) {
                    GlasmioTopBar(
                        title = "书库",
                        modifier = Modifier.fillMaxWidth(),
                        style = GlasmioTopBarStyle.CompactLargeTitle,
                        actions = {
                            ShelfPinnedActions(
                                booksNotEmpty = books.isNotEmpty(),
                                sort = sort,
                                onSort = onSort,
                                callbacks = callbacks,
                            )
                        },
                        actionsStyle = GlasmioToolbarActionStyle.Separated,
                    )
                    if (manageMode) {
                        ShelfManageBar(
                            selectedCount = manageSelected.size,
                            totalCount = books.size,
                            onSelectAll = onSelectAll,
                            onMove = onMoveSelected,
                            onDelete = onDeleteSelected,
                            onCancel = onExitManage,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    } else {
                        ShelfGroupTabs(
                            tabs = tabs,
                            selectedId = selectedTabId,
                            onSelect = onSelectTab,
                            onLongPress = callbacks.onOpenGroupManage,
                            modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 顶栏右 2 枚 48dp 玻璃圆钮：⋮（溢出）/ ⚙（设置，直进设置页）；走 pageBackdrop（不传 sampleBackdrop=false）。 */
@Composable
private fun ShelfPinnedActions(
    booksNotEmpty: Boolean,
    sort: ShelfSort,
    onSort: (ShelfSort) -> Unit,
    callbacks: ShelfCallbacks,
) {
    var overflowOpen by remember { mutableStateOf(false) }
    ShelfOverflowMenu(
        expanded = overflowOpen,
        onExpandedChange = { overflowOpen = it },
        sort = sort,
        onSort = onSort,
        entries = buildOverflowEntries(callbacks, booksEmpty = !booksNotEmpty),
    )
    GlasmioIconButton(onClick = callbacks.onOpenSettings, size = 48.dp) {
        Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = "设置",
            modifier = Modifier.size(20.dp),
        )
    }
}

// ---------------------------------------------------------------- M3 降级布局（glass == false）

@Composable
private fun ShelfPage(
    books: List<ShelfBookUi>,
    loading: Boolean,
    groupSwipeEnabled: Boolean,
    onSwipeGroup: (Int) -> Unit,
    tabs: List<ShelfTab>,
    selectedTabId: Long,
    onSelectTab: (Long) -> Unit,
    sort: ShelfSort,
    onSort: (ShelfSort) -> Unit,
    columns: Int,
    showName: Boolean,
    showUnread: Boolean,
    importing: Boolean,
    dark: Boolean,
    gridState: LazyGridState,
    hasAnyBooks: Boolean,
    manageMode: Boolean,
    manageSelected: Set<String>,
    callbacks: ShelfCallbacks,
    onExitManage: () -> Unit,
    onSelectAll: () -> Unit,
    onMoveSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onBookClick: (ShelfBookUi) -> Unit,
    onBookLongClick: (ShelfBookUi) -> Unit,
    onToggleSelect: (ShelfBookUi) -> Unit,
) {
    val colors = QuewanTheme.colors
    val groupSwipeModifier = rememberGroupSwipeModifier(groupSwipeEnabled, onSwipeGroup)
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                Text(
                    text = "书库",
                    modifier = Modifier.align(Alignment.CenterStart),
                    style = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                )
            }
            ShelfTopActions(
                booksNotEmpty = books.isNotEmpty(),
                sort = sort,
                onSort = onSort,
                callbacks = callbacks,
            )
        }
        if (manageMode) {
            ShelfManageBar(
                selectedCount = manageSelected.size,
                totalCount = books.size,
                onSelectAll = onSelectAll,
                onMove = onMoveSelected,
                onDelete = onDeleteSelected,
                onCancel = onExitManage,
                modifier = Modifier.padding(start = 4.dp),
            )
        } else {
            ShelfGroupTabs(
                tabs = tabs,
                selectedId = selectedTabId,
                onSelect = onSelectTab,
                onLongPress = callbacks.onOpenGroupManage,
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth().then(groupSwipeModifier)) {
        if (loading) {
            // 首帧未到：不渲染空态
        } else if (books.isEmpty()) {
            if (hasAnyBooks) {
                Box(Modifier.fillMaxWidth().padding(top = 48.dp)) { EmptyGroupInGrid(dark = dark) }
            } else {
                EmptyShelf(dark = dark, importing = importing, onImport = callbacks.onAddLocal)
            }
        } else {
            BookGrid(
                books = books,
                dark = dark,
                columns = columns,
                showName = showName,
                showUnread = showUnread,
                gridState = gridState,
                manageMode = manageMode,
                manageSelected = manageSelected,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
                onToggleSelect = onToggleSelect,
            )
        }
        }
    }
}

@Composable
private fun ShelfTopActions(
    booksNotEmpty: Boolean,
    sort: ShelfSort,
    onSort: (ShelfSort) -> Unit,
    callbacks: ShelfCallbacks,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.MoreVert, contentDescription = "更多", modifier = Modifier.size(20.dp), tint = colors.onSurface)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = colors.surface) {
                ShelfSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text("排序 · ${option.label}", fontSize = 15.sp, color = colors.onSurface) },
                        onClick = { menuOpen = false; onSort(option) },
                        trailingIcon = if (option == sort) {
                            { Icon(Icons.Filled.Check, contentDescription = "当前排序", tint = colors.accent, modifier = Modifier.size(18.dp)) }
                        } else null,
                    )
                }
                buildOverflowEntries(callbacks, booksEmpty = !booksNotEmpty).forEach { entry ->
                    DropdownMenuItem(
                        text = { Text(entry.title, fontSize = 15.sp, color = if (entry.enabled) colors.onSurface else colors.onSurfaceVariant) },
                        enabled = entry.enabled,
                        onClick = { menuOpen = false; entry.onClick() },
                    )
                }
            }
        }
        IconButton(onClick = callbacks.onOpenSettings, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Outlined.Settings, contentDescription = "设置", modifier = Modifier.size(20.dp), tint = colors.onSurface)
        }
    }
}

// ---------------------------------------------------------------- 网格（Legado 骨架：无作者、无百分比）

/** 单列列表行（Legado 列表样式）：小封面 62×88 + 书名 15sp + 作者 13sp + 进度/未读。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfListRow(
    book: ShelfBookUi,
    dark: Boolean,
    showName: Boolean,
    showUnread: Boolean,
    manageMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    enterIndex: Int = -1,
) {
    val colors = QuewanTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(120),
        label = "shelfRowPress",
    )
    val enter = remember { Animatable(if (enterIndex >= 0) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (enterIndex >= 0 && enter.value < 1f) {
            delay((enterIndex * 28).coerceAtMost(200).toLong())
            enter.animateTo(1f, tween(260))
        }
    }
    Row(
        modifier
            .graphicsLayer {
                val e = enter.value
                alpha = e
                translationY = (1f - e) * 14.dp.toPx()
                scaleX = scale * (0.98f + 0.02f * e)
                scaleY = scale * (0.98f + 0.02f * e)
            }
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .heightIn(min = 104.dp)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 小封面 62×88（≈ 62dp 宽，Legado 列表 66×90）
        Box(
            Modifier
                .width(62.dp)
                .height(88.dp)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            CoverArea(book = book, dark = dark, watermarkSize = 22.sp)
            FormatChip(
                text = book.formatLabel,
                dark = dark,
                modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp),
            )
            if (showUnread && book.unreadCount > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .heightIn(min = 14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(BadgeBg)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = if (book.unreadCount > 99) "99+" else book.unreadCount.toString(),
                        style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                }
            }
            if (manageMode) {
                ShelfSelectMark(
                    selected = selected,
                    modifier = Modifier.align(Alignment.TopStart).padding(2.dp),
                )
            }
        }
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 4.dp),
        ) {
            if (showName) {
                Text(
                    text = book.name,
                    style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (book.author.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = book.author,
                    style = TextStyle(fontSize = 13.sp),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = book.durChapterTitle.ifBlank { "未开始阅读" },
                    style = TextStyle(fontSize = 13.sp),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (showUnread && book.unreadCount > 0) {
                    Text(
                        text = "未读 ${book.unreadCount} 章",
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        color = colors.accent,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyGridScope.shelfListItems(
    books: List<ShelfBookUi>,
    dark: Boolean,
    showName: Boolean,
    showUnread: Boolean,
    manageMode: Boolean,
    manageSelected: Set<String>,
    onBookClick: (ShelfBookUi) -> Unit,
    onBookLongClick: (ShelfBookUi) -> Unit,
    onToggleSelect: (ShelfBookUi) -> Unit,
) {
    itemsIndexed(items = books, key = { _, b -> b.bookUrl }) { index, book ->
        ShelfListRow(
            book = book,
            dark = dark,
            showName = showName,
            showUnread = showUnread,
            manageMode = manageMode,
            selected = manageSelected.contains(book.bookUrl),
            enterIndex = index,
            modifier = Modifier.animateItem(
                fadeInSpec = tween(180),
                fadeOutSpec = tween(150),
                placementSpec = null,
            ),
            onClick = { if (manageMode) onToggleSelect(book) else onBookClick(book) },
            onLongClick = { if (manageMode) onToggleSelect(book) else onBookLongClick(book) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyGridScope.shelfBookItems(
    books: List<ShelfBookUi>,
    dark: Boolean,
    showName: Boolean,
    showUnread: Boolean,
    manageMode: Boolean,
    manageSelected: Set<String>,
    onBookClick: (ShelfBookUi) -> Unit,
    onBookLongClick: (ShelfBookUi) -> Unit,
    onToggleSelect: (ShelfBookUi) -> Unit,
) {
    itemsIndexed(items = books, key = { _, b -> b.bookUrl }) { index, book ->
        ShelfBookCard(
            book = book,
            dark = dark,
            showName = showName,
            showUnread = showUnread,
            manageMode = manageMode,
            selected = manageSelected.contains(book.bookUrl),
            enterIndex = index,
            modifier = Modifier.animateItem(
                fadeInSpec = tween(180),
                fadeOutSpec = tween(150),
                placementSpec = null, // 排序瞬时重排，不播位移动画
            ),
            onClick = { if (manageMode) onToggleSelect(book) else onBookClick(book) },
            onLongClick = { if (manageMode) onToggleSelect(book) else onBookLongClick(book) },
        )
    }
}

@Composable
private fun BookGrid(
    books: List<ShelfBookUi>,
    dark: Boolean,
    columns: Int,
    showName: Boolean,
    showUnread: Boolean,
    gridState: LazyGridState,
    manageMode: Boolean,
    manageSelected: Set<String>,
    onBookClick: (ShelfBookUi) -> Unit,
    onBookLongClick: (ShelfBookUi) -> Unit,
    onToggleSelect: (ShelfBookUi) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        // 8dp 页边 / 12dp 列行间距 / 底部 106dp 让末行完整露在悬浮底栏之上（UI 规范 §2.7）
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 106.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (columns == 1) {
            shelfListItems(
                books = books,
                dark = dark,
                showName = showName,
                showUnread = showUnread,
                manageMode = manageMode,
                manageSelected = manageSelected,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
                onToggleSelect = onToggleSelect,
            )
        } else {
            shelfBookItems(
                books = books,
                dark = dark,
                showName = showName,
                showUnread = showUnread,
                manageMode = manageMode,
                manageSelected = manageSelected,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
                onToggleSelect = onToggleSelect,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfBookCard(
    book: ShelfBookUi,
    dark: Boolean,
    showName: Boolean,
    showUnread: Boolean,
    manageMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    enterIndex: Int = -1,
) {
    val colors = QuewanTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(120),
        label = "shelfCardPress",
    )
    // 入场动画（首次进入/切组）：alpha 0→1 + 上移 14dp→0 + scale 0.98→1，按 index 错峰（≤200ms）
    val enter = remember { Animatable(if (enterIndex >= 0) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (enterIndex >= 0 && enter.value < 1f) {
            delay((enterIndex * 28).coerceAtMost(200).toLong())
            enter.animateTo(1f, tween(260))
        }
    }
    Column(
        modifier
            .graphicsLayer {
                val e = enter.value
                alpha = e
                translationY = (1f - e) * 14.dp.toPx()
                scaleX = scale * (0.98f + 0.02f * e)
                scaleY = scale * (0.98f + 0.02f * e)
            }
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            CoverArea(book = book, dark = dark)
            if (showUnread && book.unreadCount > 0) {
                UnreadBadge(
                    count = book.unreadCount,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                )
            }
            FormatChip(
                text = book.formatLabel,
                dark = dark,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
            )
            if (manageMode) {
                ShelfSelectMark(
                    selected = selected,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                )
            }
        }
        if (showName) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = book.name,
                modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 封面：渐变 + 首字水印兜底；epub 本地封面经 Glide 加载，就绪后 150ms 淡入。 */
@Composable
private fun CoverArea(book: ShelfBookUi, dark: Boolean, watermarkSize: TextUnit = 40.sp) {
    val palette = shelfPalette(book.bookUrl, dark)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(palette.gradient)),
    ) {
        // 书脊高光
        Box(
            Modifier
                .fillMaxHeight()
                .width(6.dp)
                .background(Color.White.copy(alpha = if (dark) 0.10f else 0.22f)),
        )
        // 首字水印
        Text(
            text = book.name.trim().take(1),
            modifier = Modifier.align(Alignment.Center),
            style = TextStyle(fontSize = watermarkSize, fontWeight = FontWeight.Bold),
            color = palette.ink.copy(alpha = if (dark) 0.20f else 0.22f),
            textAlign = TextAlign.Center,
        )
        val cover = rememberShelfCover(book.coverPath)
        if (cover != null) {
            val alpha by animateFloatAsState(
                targetValue = 1f,
                animationSpec = tween(150),
                label = "shelfCoverFade",
            )
            Image(
                bitmap = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.alpha = alpha },
            )
        }
    }
}

@Composable
private fun UnreadBadge(count: Int, modifier: Modifier = Modifier) {
    val text = if (count > 99) "99+" else count.toString()
    Box(
        modifier
            .heightIn(min = 16.dp)
            .widthIn(min = 16.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(BadgeBg)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold),
            color = Color.White,
        )
    }
}

@Composable
private fun FormatChip(text: String, dark: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (dark) ChipBgDark else ChipBgLight)
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontSize = 9.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
            ),
            color = if (dark) ChipTextDark else ChipTextLight,
        )
    }
}

// ---------------------------------------------------------------- 空态

@Composable
private fun ShelfEmptyTexts(dark: Boolean) {
    val colors = QuewanTheme.colors
    Icon(
        imageVector = Icons.AutoMirrored.Filled.MenuBook,
        contentDescription = null,
        tint = TextTertiary,
        modifier = Modifier.size(40.dp),
    )
    Spacer(Modifier.height(12.dp))
    Text(
        text = "书架空空如也",
        style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
        color = colors.onSurface,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = "导入本地 txt · epub 开始阅读",
        style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
        color = if (dark) TextSecondaryDark else TextSecondaryLight,
    )
}

/** M3 降级路径的空态（glass == false，原样保留）。 */
@Composable
private fun EmptyShelf(
    dark: Boolean,
    importing: Boolean,
    onImport: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(start = 24.dp, end = 24.dp, top = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ShelfEmptyTexts(dark)
            Spacer(Modifier.height(20.dp))
            ImportPrimaryButton(importing = importing, glass = false, onImport = onImport)
        }
        // 底部渐变占位卡（落进玻璃底栏下方 → 底栏折射可见性验收点）
        EmptyGradientCards(dark = dark, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/** 空分组的空态（库里其他分组还有书时）：无 CTA。 */
@Composable
private fun EmptyGroupInGrid(dark: Boolean) {
    val colors = QuewanTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.MenuBook,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "这个分组还没有书",
            style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
            color = colors.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "书架管理里选中书 → 移动到该分组",
            style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
            color = if (dark) TextSecondaryDark else TextSecondaryLight,
        )
    }
}

/** GlasmioPinnedPage 网格内的空态（大标题 item 之后跨列占满；不可滚动）。 */
@Composable
private fun EmptyShelfInGrid(
    dark: Boolean,
    importing: Boolean,
    onImport: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShelfEmptyTexts(dark)
        Spacer(Modifier.height(20.dp))
        ImportPrimaryButton(importing = importing, glass = true, onImport = onImport)
        Spacer(Modifier.height(28.dp))
        EmptyGradientCards(dark = dark)
    }
}

@Composable
private fun ImportPrimaryButton(
    importing: Boolean,
    glass: Boolean,
    onImport: () -> Unit,
) {
    val colors = QuewanTheme.colors
    if (glass) {
        // 强调色药丸（无采样）：渐变底 + 高光描边 + 轻投影；按压用 ripple
        val interaction = remember { MutableInteractionSource() }
        Box(
            Modifier
                .height(50.dp)
                .widthIn(min = 168.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = colors.accent.copy(alpha = 0.30f),
                    spotColor = colors.accent.copy(alpha = 0.40f),
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF3FA3FF), Color(0xFF0A84FF)),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    enabled = !importing,
                    onClick = onImport,
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (importing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = Color.White,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (importing) "导入中…" else "导入本地书",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
            }
        }
    } else {
        Button(
            onClick = onImport,
            enabled = !importing,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
            ),
            contentPadding = PaddingValues(horizontal = 24.dp),
            modifier = Modifier.height(50.dp).widthIn(min = 168.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (importing) "导入中…" else "导入本地书",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun EmptyGradientCards(dark: Boolean, modifier: Modifier = Modifier) {
    val cards = if (dark) EmptyCardsDark else EmptyCardsLight
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        val sizes = listOf(108.dp to 196.dp, 132.dp to 228.dp, 108.dp to 196.dp)
        sizes.forEachIndexed { index, (w, h) ->
            Box(
                Modifier
                    .size(width = w, height = h)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(cards[index % cards.size])),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(6.dp)
                        .background(Color.White.copy(alpha = if (dark) 0.12f else 0.45f)),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- 删除确认（长按）

@Composable
private fun ShelfDeleteDialog(
    book: ShelfBookUi,
    glass: Boolean,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = QuewanTheme.colors
    val shortName = if (book.name.length > 12) book.name.take(12) + "…" else book.name
    val message = "「$shortName」将从书架移除，本地文件一并删除，不可恢复。"
    if (glass && backdrop != null) {
        GlasmioAlertDialog(
            onDismissRequest = onDismiss,
            title = "删除这本书？",
            message = message,
            backdrop = backdrop,
            buttons = listOf(
                GlasmioAlertButtonSpec("取消", onDismiss, GlasmioAlertButtonRole.Cancel),
                GlasmioAlertButtonSpec("删除", onConfirm, GlasmioAlertButtonRole.Destructive),
            ),
            visible = true,
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = colors.surface,
            title = {
                Text(
                    text = "删除这本书？",
                    style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                )
            },
            text = {
                Text(
                    text = message,
                    style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
                    color = colors.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text(
                        text = "删除",
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        color = Color(0xFFFF3B30),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "取消",
                        style = TextStyle(fontSize = 15.sp),
                        color = colors.accent,
                    )
                }
            },
        )
    }
}
