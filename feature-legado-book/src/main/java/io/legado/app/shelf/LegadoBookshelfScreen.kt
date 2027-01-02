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
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioActivityIndicator
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.legado.app.data.appDb
import io.legado.app.ui.book.read.ReadBookActivity
import kotlinx.coroutines.launch

/**
 * 玻璃门控（UI 规范 §3.2/§3.4）：API≥31 + 液态玻璃开关开 + 引擎非 Backdrop。
 * 不满足时整页走 M3 实色件降级（位置/间距/触控区不变，版式零跳动）。
 *
 * ⚠ P0 根因（2027-01-02 真机实锤）：书架页位于 app 外壳 `GlasmioBackdropHost(sampledContent = QuewanNavHost)`
 * 的采样层内，页内再嵌第二个 `GlasmioBackdropHost` → 内层 RenderNode 进入外层采样树 → 自引用成环 →
 * `RenderNode::prepareTreeImpl ↔ SkiaDisplayList::prepareListAndChildren` 无限递归 → RenderThread
 * `Fatal signal 11`（启动即崩）。修法：**页内不再建采样宿主**，所有 Glasmio 件一律
 * `sampleBackdrop = false` + 显式 `emptyBackdrop()`（不采样任何内容层，只保留 Glasmio 自己的
 * 材质染色/描边/高光/按压物理）；菜单/弹窗沿用 Glasmio 件并以 `emptyBackdrop()` 传入。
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
 * 玻璃路径：页内自嵌 [GlasmioBackdropHost]（sampledContent=整屏页面，overlayContent=顶栏 3 枚玻璃圆钮），
 * 避免把玻璃件放进 app 外层 sampledContent 里递归采样。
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

    // 有书 → 网格可滚动，登记滚动状态给 Glasmio 底栏收缩；空态不可滚动（保持 null，合法态）
    val scrollable = books.isNotEmpty()
    DisposableEffect(scrollable, gridState) {
        if (scrollable) PageScrollBus.attach(gridState)
        onDispose { if (scrollable) PageScrollBus.detach(gridState) }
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

    val page: @Composable (Backdrop?, Boolean) -> Unit = { backdrop, inlineActions ->
        ShelfPage(
            books = books,
            sort = sort,
            importing = importing,
            dark = dark,
            gridState = gridState,
            glass = glass,
            backdrop = backdrop,
            inlineActions = inlineActions,
            pendingDelete = pendingDelete,
            onDismissDelete = { pendingDelete = null },
            onConfirmDelete = {
                val target = pendingDelete
                pendingDelete = null
                if (target != null) {
                    scope.launch {
                        val ok = ShelfStore.delete(target.bookUrl)
                        if (!ok) Toast.makeText(context, "删除失败", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onSort = { sort = it },
            onImport = launchImport,
            onOpenSettings = onOpenSettings,
            onBookClick = { book -> openReader(context, book) },
            onBookLongClick = { book -> pendingDelete = book },
        )
    }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        // 不嵌套采样：书架页处于 app 外壳 GlasmioBackdropHost 的 sampledContent 内，
        // 这里**不再创建第二个 GlasmioBackdropHost**（会 RenderNode 成环 → RenderThread SIGSEGV）；
        // 玻璃圆钮改用 Glasmio 的 sampleBackdrop=false + emptyBackdrop()（不采样任何内容层）。
        page(if (glass) emptyBackdrop() else null, true)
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

// ---------------------------------------------------------------- 页面骨架

@Composable
private fun ShelfPage(
    books: List<ShelfBookUi>,
    sort: ShelfSort,
    importing: Boolean,
    dark: Boolean,
    gridState: LazyGridState,
    glass: Boolean,
    backdrop: Backdrop?,
    inlineActions: Boolean,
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
            if (inlineActions) {
                ShelfTopActions(
                    booksNotEmpty = books.isNotEmpty(),
                    importing = importing,
                    sort = sort,
                    glass = glass,
                    backdrop = backdrop,
                    onSort = onSort,
                    onImport = onImport,
                    onOpenSettings = onOpenSettings,
                )
            }
        }

        if (books.isEmpty()) {
            EmptyShelf(
                dark = dark,
                importing = importing,
                glass = glass,
                backdrop = backdrop,
                onImport = onImport,
            )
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
            glass = glass,
            backdrop = backdrop,
            onDismiss = onDismissDelete,
            onConfirm = onConfirmDelete,
        )
    }
}

// ---------------------------------------------------------------- 顶栏按钮（玻璃 / M3 降级）

@Composable
private fun ShelfTopActions(
    booksNotEmpty: Boolean,
    importing: Boolean,
    sort: ShelfSort,
    glass: Boolean,
    backdrop: Backdrop?,
    onSort: (ShelfSort) -> Unit,
    onImport: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (booksNotEmpty) {
            SortAction(sort = sort, glass = glass, backdrop = backdrop, onSort = onSort)
        }
        ImportAction(importing = importing, glass = glass, backdrop = backdrop, onImport = onImport)
        SettingsAction(glass = glass, backdrop = backdrop, onOpenSettings = onOpenSettings)
    }
}

/**
 * 菜单/弹窗能否用 Glasmio 件：本页无法提供真实 backdrop（采样会成环），
 * GlasmioMenu/GlasmioAlertDialog 在 emptyBackdrop 下渲染成纯灰面板（明暗细节全丢），
 * 观感劣于 M3 白卡片 → 1C 固定走 M3 降级分支（UI 规范 §3.2 降级列）；带 backdrop 后可切回。
 */
private const val ShelfGlassPopups = false

@Composable
private fun SortAction(
    sort: ShelfSort,
    glass: Boolean,
    backdrop: Backdrop?,
    onSort: (ShelfSort) -> Unit,
) {
    val colors = QuewanTheme.colors
    var expanded by remember { mutableStateOf(false) }
    val desc = "排序：${sort.label}"
    if (ShelfGlassPopups && glass && backdrop != null) {
        GlasmioMenu(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            itemCount = ShelfSort.entries.size,
            backdrop = backdrop,
            reserveCheckmarkSpace = true,
            anchor = { open ->
                ShelfGlassIconButton(
                    onClick = open,
                    icon = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = desc,
                )
            },
        ) { bd, close ->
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
        }
    } else {
        // 触发器保留玻璃药丸（与另两枚一致），仅菜单面板走 M3 降级
        Box {
            if (glass && backdrop != null) {
                ShelfGlassIconButton(
                    onClick = { expanded = true },
                    icon = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = desc,
                )
            } else {
                IconButton(onClick = { expanded = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = desc,
                        modifier = Modifier.size(20.dp),
                        tint = colors.onSurface,
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = colors.surface,
            ) {
                ShelfSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label, fontSize = 15.sp, color = colors.onSurface) },
                        onClick = {
                            expanded = false
                            onSort(option)
                        },
                        trailingIcon = if (option == sort) {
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
    }
}

@Composable
private fun ImportAction(
    importing: Boolean,
    glass: Boolean,
    backdrop: Backdrop?,
    onImport: () -> Unit,
) {
    val colors = QuewanTheme.colors
    if (glass && backdrop != null) {
        ShelfGlassIconButton(
            onClick = onImport,
            icon = Icons.Filled.Add,
            contentDescription = "导入书籍",
            enabled = !importing,
            loading = importing,
        )
    } else {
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
    }
}

@Composable
private fun SettingsAction(
    glass: Boolean,
    backdrop: Backdrop?,
    onOpenSettings: () -> Unit,
) {
    val colors = QuewanTheme.colors
    if (glass && backdrop != null) {
        ShelfGlassIconButton(
            onClick = onOpenSettings,
            icon = Icons.Filled.Settings,
            contentDescription = "设置",
        )
    } else {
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

// ---------------------------------------------------------------- 无采样玻璃件（P0 后方案 c）
//
// Glasmio 的 GlassSurface 在 sampleBackdrop=false 时不会绘制材质（只剩图标），
// 而页内又不能建第二个 GlasmioBackdropHost（RenderNode 成环 → SIGSEGV）。
// 故：可见的「玻璃药丸」由本页自绘（半透明渐变底 + 1dp 高光描边 + 轻投影），
// 圆钮内仍用 GlasmioIconButton(sampleBackdrop=false) 承接点击/禁用/按压物理与内容色。

@Composable
private fun GlassPill(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = isSystemInDarkTheme()
    Box(
        modifier
            .shadow(
                elevation = 6.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.10f),
                spotColor = Color.Black.copy(alpha = 0.16f),
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (dark) listOf(Color(0xFF3C3C46), Color(0xFF24242C))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE6E6EE)),
                ),
            )
            .border(
                width = 1.dp,
                color = if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.95f),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun ShelfGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = QuewanTheme.colors
    GlassPill(Modifier.size(48.dp)) {
        GlasmioIconButton(
            onClick = onClick,
            backdrop = emptyBackdrop(),
            sampleBackdrop = false,
            size = 48.dp,
            enabled = enabled,
        ) {
            if (loading) {
                GlasmioActivityIndicator(color = colors.accent, size = 16.dp)
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- 网格（Legado 骨架：3 列、无作者、无百分比）

@OptIn(ExperimentalFoundationApi::class)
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

// ---------------------------------------------------------------- 空态（不可滚动）

@Composable
private fun EmptyShelf(
    dark: Boolean,
    importing: Boolean,
    glass: Boolean,
    backdrop: Backdrop?,
    onImport: () -> Unit,
) {
    val colors = QuewanTheme.colors
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(start = 24.dp, end = 24.dp, top = 64.dp),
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
            Spacer(Modifier.height(20.dp))
            ImportPrimaryButton(
                importing = importing,
                glass = glass,
                backdrop = backdrop,
                onImport = onImport,
            )
        }
        // 底部渐变占位卡（落进玻璃底栏下方 → 底栏折射可见性验收点）
        EmptyGradientCards(
            dark = dark,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun ImportPrimaryButton(
    importing: Boolean,
    glass: Boolean,
    backdrop: Backdrop?,
    onImport: () -> Unit,
) {
    val colors = QuewanTheme.colors
    if (glass && backdrop != null) {
        // 强调色玻璃药丸（无采样）：渐变底 + 高光描边 + 轻投影；按压用 ripple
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
    if (ShelfGlassPopups && glass && backdrop != null) {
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
