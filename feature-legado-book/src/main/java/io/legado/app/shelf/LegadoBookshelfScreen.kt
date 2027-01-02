// S2 Step 1C：Compose 书架（Legado 骨架 + quewan 皮肤 + Glasmio 玻璃按钮）
// 视觉基线：E:/Doubao/work/2027-01-01-23-28-03/quewan-S2-书库UI规范.md（v1.0）
// 数据：Room `books` 表 Flow（io.legado.app.data.appDb.bookDao.flowAll()）→ 进度/目录由 1B 阅读器回写
package io.legado.app.shelf

import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import io.legado.app.ui.book.read.ReadBookActivity
import kotlinx.coroutines.launch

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
 * 书库页（Step 1C）。由 `LegadoBookInitializer` 注册到 `RouteKey.BOOKSHELF`。
 *
 * 两条显示路径（由 [rememberShelfGlass] 门控）：
 * - `glass == true` → [ShelfPinnedPage]：Glasmio 官方 `GlasmioPinnedPage`（固定玻璃顶栏 + 折叠大标题 + 顶部模糊带），
 *   顶栏 3 枚按钮用 PinnedPage 自己的 pageBackdrop（不传 sampleBackdrop=false、不自建宿主）；
 * - `glass == false` → [ShelfPage]：原 M3 实色布局原样保留（版式零跳动）。
 * 排序菜单 = 原生 GlasmioMenu（圆钮 morph 展开，backdrop = LocalGlassBackdrop.current = pageBackdrop）；
 * 删除确认 = 原生 GlasmioAlertDialog（独立窗口）；glass == false 的降级路径仍用 M3 菜单/弹窗。
 */
@Composable
fun LegadoBookshelfScreen(onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val colors = QuewanTheme.colors
    val dark = isSystemInDarkTheme()
    val glass = rememberShelfGlass()

    // Room Flow：书籍增删/阅读进度回写（durChapterTime/durChapterIndex）自动刷新
    val rawBooks by remember { appDb.bookDao.flowAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var sort by rememberSaveable { mutableStateOf(ShelfSort.RECENT_READ) }
    var importing by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ShelfBookUi?>(null) }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    val books = remember(rawBooks, sort) {
        sortShelf(rawBooks.map { it.toShelfUi() }, sort)
    }

    // 登记网格滚动状态给 Glasmio 底栏收缩（PinnedPage / M3 两路径共用同一个 gridState）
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
    val openBook: (ShelfBookUi) -> Unit = { book -> openReader(context, book) }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        if (glass) {
            ShelfPinnedPage(
                books = books,
                sort = sort,
                importing = importing,
                dark = dark,
                gridState = gridState,
                pendingDelete = pendingDelete,
                onDismissDelete = { pendingDelete = null },
                onConfirmDelete = confirmDelete,
                onSort = { sort = it },
                onImport = launchImport,
                onOpenSettings = onOpenSettings,
                onBookClick = openBook,
                onBookLongClick = { book -> pendingDelete = book },
            )
        } else {
            ShelfPage(
                books = books,
                sort = sort,
                importing = importing,
                dark = dark,
                gridState = gridState,
                pendingDelete = pendingDelete,
                onDismissDelete = { pendingDelete = null },
                onConfirmDelete = confirmDelete,
                onSort = { sort = it },
                onImport = launchImport,
                onOpenSettings = onOpenSettings,
                onBookClick = openBook,
                onBookLongClick = { book -> pendingDelete = book },
            )
        }
    }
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
    books: List<ShelfBookUi>,
    sort: ShelfSort,
    importing: Boolean,
    dark: Boolean,
    gridState: LazyGridState,
    pendingDelete: ShelfBookUi?,
    onDismissDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onSort: (ShelfSort) -> Unit,
    onImport: () -> Unit,
    onOpenSettings: () -> Unit,
    onBookClick: (ShelfBookUi) -> Unit,
    onBookLongClick: (ShelfBookUi) -> Unit,
) {
    val colors = QuewanTheme.colors
    // 模糊/回弹进度源：直接传对象（GlasmioTitleTransitionState : () -> Float），
    // 走 GlasmioPageBody 的 motion 分支（derivedStateOf + spring + overscroll 回弹联动），
    // 不再包 lambda（lambda 会落到 fallback 的 rememberGlasmioHeaderReveal + maxOf，模糊生硬）。
    // mode = OnScroll：大标题 item 已删，默认 Large 的折叠阈值取 item 0（第一排书卡）高度，
    // 短列表/小滚动几乎不触发模糊；OnScroll 让「滚动即显影 + 下拉回弹也显影」的顶部模糊带生效。
    val transition = rememberGlasmioTitleTransitionState(
        state = gridState,
        mode = GlasmioTitleMode.OnScroll,
    )
    // 页面采样层：GlasmioPageBody 把 content 录进 pageBackdrop，顶栏玻璃按钮 + 顶栏模糊带采样它
    // （sibling，不 Provide 给 content，不用 GlasmioBackdropHost → 不成环）
    val pageBackdrop = rememberLayerBackdrop()
    // = glasmioPageHeaderInsets（库内 internal）：状态栏 + 顶部字幕条
    val headerInsets = WindowInsets.statusBars.union(WindowInsets.captionBar.only(WindowInsetsSides.Top))
    val toolbarHeight = headerInsets.asPaddingValues().calculateTopPadding() + 62.dp
    val pagePadding = remember(toolbarHeight) {
        PaddingValues(
            start = 0.dp,
            top = toolbarHeight + 10.dp,
            end = 0.dp,
            bottom = 106.dp, // 18 手势 + 64 底栏 + 8 边距 + 16 呼吸
        )
    }
    // ProgressiveBlur：顶栏模糊带 = 「越往上越糊、向下渐清晰」的 34dp 渐变带（无硬边），
    // 且 GlasmioPageBody 据此自动给内容加 scrollEdgeContentFade（内容在顶栏下缘渐隐）。
    // 不设则默认 UIKit = 均匀薄膜 + clip 直边（即上一版的硬线）。
    CompositionLocalProvider(LocalGlasmioTopBarEffect provides GlasmioTopBarEffect.ProgressiveBlur) {
        Box(Modifier.fillMaxSize()) {
            GlasmioPageBody(
                contentPadding = pagePadding,
                scrollBarState = gridState,
                topBarBlurProgress = transition, // 直传对象（不包 { transition() }）
                modifier = Modifier.fillMaxSize(),
                backgroundColor = colors.background,
                backdrop = pageBackdrop,
                showScrollBar = false,
                content = { padding ->
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 8.dp,
                            end = 8.dp,
                            top = padding.calculateTopPadding(), // = headerTop + 62dp + 10dp，避让顶栏
                            bottom = 106.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // 大标题 item 已移除：标题由 GlasmioTopBar(CompactLargeTitle) 单行承担
                        if (books.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "shelf-empty") {
                                EmptyShelfInGrid(dark = dark, importing = importing, onImport = onImport)
                            }
                        } else {
                            shelfBookItems(books, dark, onBookClick, onBookLongClick)
                        }
                    }
                },
            )
            CompositionLocalProvider(LocalGlassBackdrop provides pageBackdrop) {
                GlasmioTopBar(
                    title = "书库",
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(headerInsets)
                        .align(Alignment.TopCenter),
                    style = GlasmioTopBarStyle.CompactLargeTitle,
                    actions = {
                        ShelfPinnedActions(
                            booksNotEmpty = books.isNotEmpty(),
                            importing = importing,
                            sort = sort,
                            onSort = onSort,
                            onImport = onImport,
                            onOpenSettings = onOpenSettings,
                        )
                    },
                    actionsStyle = GlasmioToolbarActionStyle.Separated,
                )
            }
        }
    }

    pendingDelete?.let { book ->
        // 原生 GlasmioAlertDialog（独立窗口，不采样到自己）；backdrop 取外壳 host 的全局玻璃源
        ShelfDeleteDialog(
            book = book,
            glass = true,
            backdrop = LocalGlassBackdrop.current,
            onDismiss = onDismissDelete,
            onConfirm = onConfirmDelete,
        )
    }
}

/** 顶栏 3 枚玻璃圆钮（48dp）：走 PinnedPage 提供的 pageBackdrop（不传 sampleBackdrop=false）。 */
@Composable
private fun ShelfPinnedActions(
    booksNotEmpty: Boolean,
    importing: Boolean,
    sort: ShelfSort,
    onSort: (ShelfSort) -> Unit,
    onImport: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = QuewanTheme.colors
    if (booksNotEmpty) {
        var expanded by remember { mutableStateOf(false) }
        // 原生 GlasmioMenu（morphFromAnchor 默认 true）：圆钮液态形变成玻璃菜单面板；
        // backdrop = LocalGlassBackdrop.current → here = PinnedPage 的 pageBackdrop（不采样自身）
        GlasmioMenu(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            itemCount = ShelfSort.entries.size,
            backdrop = LocalGlassBackdrop.current,
            reserveCheckmarkSpace = true,
            anchor = { onClick ->
                GlasmioIconButton(onClick = onClick, size = 48.dp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = "排序：${sort.label}",
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            content = { bd, close ->
                ShelfSort.entries.forEach { option ->
                    GlasmioMenuItem(
                        title = option.label,
                        onClick = {
                            expanded = false
                            onSort(option)
                            close()
                        },
                        checked = option == sort,
                        backdrop = bd,
                    )
                }
            },
        )
    }
    GlasmioIconButton(onClick = onImport, size = 48.dp, enabled = !importing) {
        if (importing) {
            GlasmioActivityIndicator(color = colors.accent, size = 16.dp)
        } else {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "导入书籍",
                modifier = Modifier.size(20.dp),
            )
        }
    }
    GlasmioIconButton(onClick = onOpenSettings, size = 48.dp) {
        Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = "设置",
            modifier = Modifier.size(20.dp),
        )
    }
}

// ---------------------------------------------------------------- M3 降级布局（glass == false，原样保留）

@Composable
private fun ShelfPage(
    books: List<ShelfBookUi>,
    sort: ShelfSort,
    importing: Boolean,
    dark: Boolean,
    gridState: LazyGridState,
    pendingDelete: ShelfBookUi?,
    onDismissDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onSort: (ShelfSort) -> Unit,
    onImport: () -> Unit,
    onOpenSettings: () -> Unit,
    onBookClick: (ShelfBookUi) -> Unit,
    onBookLongClick: (ShelfBookUi) -> Unit,
) {
    val colors = QuewanTheme.colors
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // 顶栏 56dp：标题严格沿用 S1（左 16dp、20sp SemiBold）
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
                importing = importing,
                sort = sort,
                onSort = onSort,
                onImport = onImport,
                onOpenSettings = onOpenSettings,
            )
        }

        if (books.isEmpty()) {
            EmptyShelf(dark = dark, importing = importing, onImport = onImport)
        } else {
            BookGrid(
                books = books,
                dark = dark,
                gridState = gridState,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
            )
        }
    }

    pendingDelete?.let { book ->
        ShelfDeleteDialog(
            book = book,
            glass = false,
            backdrop = null,
            onDismiss = onDismissDelete,
            onConfirm = onConfirmDelete,
        )
    }
}

@Composable
private fun ShelfTopActions(
    booksNotEmpty: Boolean,
    importing: Boolean,
    sort: ShelfSort,
    onSort: (ShelfSort) -> Unit,
    onImport: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (booksNotEmpty) {
            var expanded by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { expanded = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = "排序：${sort.label}",
                        modifier = Modifier.size(20.dp),
                        tint = colors.onSurface,
                    )
                }
                ShelfSortMenuFallback(
                    expanded = expanded,
                    current = sort,
                    onDismiss = { expanded = false },
                    onSort = {
                        expanded = false
                        onSort(it)
                    },
                )
            }
        }
        IconButton(onClick = onImport, enabled = !importing, modifier = Modifier.size(48.dp)) {
            if (importing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = colors.accent,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "导入书籍",
                    modifier = Modifier.size(20.dp),
                    tint = colors.onSurface,
                )
            }
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "设置",
                modifier = Modifier.size(20.dp),
                tint = colors.onSurface,
            )
        }
    }
}

/**
 * 排序菜单（M3）：仅供 glass == false 的降级路径（API<31 / 关玻璃 / Backdrop 引擎）——
 * 那里没有 Glasmio host/provider，`LocalGlassBackdrop.current` 不可用，故保留此 M3 分支。
 */
@Composable
private fun ShelfSortMenuFallback(
    expanded: Boolean,
    current: ShelfSort,
    onDismiss: () -> Unit,
    onSort: (ShelfSort) -> Unit,
) {
    val colors = QuewanTheme.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
    ) {
        ShelfSort.entries.forEach { option ->
            DropdownMenuItem(
                text = { Text(option.label, fontSize = 15.sp, color = colors.onSurface) },
                onClick = { onSort(option) },
                trailingIcon = if (option == current) {
                    {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "当前排序",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

// ---------------------------------------------------------------- 网格（Legado 骨架：3 列、无作者、无百分比）

@OptIn(ExperimentalFoundationApi::class)
private fun LazyGridScope.shelfBookItems(
    books: List<ShelfBookUi>,
    dark: Boolean,
    onBookClick: (ShelfBookUi) -> Unit,
    onBookLongClick: (ShelfBookUi) -> Unit,
) {
    items(items = books, key = { it.bookUrl }) { book ->
        ShelfBookCard(
            book = book,
            dark = dark,
            modifier = Modifier.animateItem(
                fadeInSpec = tween(180),
                fadeOutSpec = tween(150),
                placementSpec = null, // 排序瞬时重排，不播位移动画
            ),
            onClick = { onBookClick(book) },
            onLongClick = { onBookLongClick(book) },
        )
    }
}

@Composable
private fun BookGrid(
    books: List<ShelfBookUi>,
    dark: Boolean,
    gridState: LazyGridState,
    onBookClick: (ShelfBookUi) -> Unit,
    onBookLongClick: (ShelfBookUi) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        // 8dp 页边 / 12dp 列行间距 / 底部 106dp 让末行完整露在悬浮底栏之上（UI 规范 §2.7）
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 106.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        shelfBookItems(books, dark, onBookClick, onBookLongClick)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfBookCard(
    book: ShelfBookUi,
    dark: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(120),
        label = "shelfCardPress",
    )
    Column(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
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
            if (book.unreadCount > 0) {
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
        }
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

/** 封面：渐变 + 首字水印兜底；epub 本地封面经 Glide 加载，就绪后 150ms 淡入。 */
@Composable
private fun CoverArea(book: ShelfBookUi, dark: Boolean) {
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
            style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold),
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
