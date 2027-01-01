package com.quewan.feature.bookshelf

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quewan.core.ui.component.PageScrollBus
import com.quewan.core.ui.theme.QuewanTheme
import com.quewan.feature.bookshelf.data.Book
import com.quewan.feature.bookshelf.data.BookFormat
import com.quewan.feature.bookshelf.data.BookshelfRepositoryProvider
import com.quewan.feature.bookshelf.data.ImportResult
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** 书架排序方式。 */
enum class ShelfSort(val label: String) {
    RECENT_READ("最近阅读"),
    ADDED_TIME("添加时间"),
    NAME("名称"),
}

/**
 * 书库页（S2-1）：书架 + 本地导入（SAF 文件选择器，epub / txt）+ 排序 + 进度徽标 + 删除。
 *
 * 内容区为纯色基底（玻璃只做悬浮层）；滚动状态登记到 [PageScrollBus]，
 * 复用 S1 的 Glasmio 底栏滚动收缩。阅读器 / 详情页在后续迭代接入（S2-2 / S2-3）。
 */
@Composable
fun BookshelfScreen(onOpenSettings: () -> Unit) {
    val colors = QuewanTheme.colors
    val context = LocalContext.current
    val repository = remember(context) { BookshelfRepositoryProvider.get(context) }
    val books by repository.books.collectAsState()
    val scope = rememberCoroutineScope()

    var sort by rememberSaveable { mutableStateOf(ShelfSort.RECENT_READ) }
    var importing by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Book?>(null) }

    // 登记当前页滚动状态（Glasmio 底栏滚动收缩绑定源，同 EmptyLibraryScreen 模式）
    val scrollState = rememberScrollState()
    DisposableEffect(scrollState) {
        PageScrollBus.attach(scrollState)
        onDispose { PageScrollBus.detach(scrollState) }
    }

    val sortedBooks = remember(books, sort) { sortBooks(books, sort) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        importing = true
        scope.launch {
            val results = uris.map { repository.importFromUri(it) }
            importing = false
            Toast.makeText(context, importSummary(results), Toast.LENGTH_SHORT).show()
        }
    }
    val launchPicker = { picker.launch(arrayOf("*/*")) }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // 顶栏：标题 + 排序 + 导入 + 设置
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "书库",
                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
            Spacer(Modifier.weight(1f))
            if (books.isNotEmpty()) {
                SortButton(current = sort, onSelect = { sort = it })
            }
            IconButton(onClick = launchPicker, enabled = !importing) {
                if (importing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = colors.accent,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "导入书籍",
                        tint = colors.onSurface,
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "设置",
                    tint = colors.onSurface,
                )
            }
        }

        // 滚动内容区
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            if (sortedBooks.isEmpty()) {
                EmptyShelf(
                    importing = importing,
                    onImport = launchPicker,
                )
            } else {
                BookGrid(
                    books = sortedBooks,
                    onBookClick = { book ->
                        Toast.makeText(context, "《${book.title}》阅读器将在 S2-3 接入", Toast.LENGTH_SHORT).show()
                    },
                    onBookLongClick = { book -> pendingDelete = book },
                )
                // 给悬浮底栏留出让位（底栏约 64dp 高 + 底部手势条 + 呼吸间距）
                Spacer(Modifier.height(140.dp))
            }
        }
    }

    pendingDelete?.let { book ->
        DeleteBookDialog(
            book = book,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                scope.launch { repository.delete(book.id) }
            },
        )
    }
}

// ---------------------------------------------------------------- 排序

private fun sortBooks(books: List<Book>, sort: ShelfSort): List<Book> = when (sort) {
    // 最近阅读：读过按 lastReadAt 倒序在前，未读的按添加时间倒序排在后
    ShelfSort.RECENT_READ -> books.sortedWith(
        compareByDescending<Book> { it.lastReadAt }.thenByDescending { it.addedAt },
    )
    ShelfSort.ADDED_TIME -> books.sortedByDescending { it.addedAt }
    ShelfSort.NAME -> books.sortedWith(compareBy(Collator.getInstance(Locale.CHINA)) { it.title })
}

@Composable
private fun SortButton(current: ShelfSort, onSelect: (ShelfSort) -> Unit) {
    val colors = QuewanTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = "排序：${current.label}",
                tint = colors.onSurface,
            )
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
                        onSelect(option)
                    },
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
}

// ---------------------------------------------------------------- 空态

@Composable
private fun EmptyShelf(importing: Boolean, onImport: () -> Unit) {
    val colors = QuewanTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.MenuBook,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "书架还是空的",
            style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
            color = colors.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "支持本地 epub / txt，导入后出现在这里",
            style = TextStyle(fontSize = 13.sp),
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onImport,
            enabled = !importing,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
            ),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(text = if (importing) "导入中…" else "导入书籍", fontSize = 15.sp)
        }
        Spacer(Modifier.height(40.dp))
        // 空态底部保留 S1 的渐变占位卡：给悬浮底栏提供可折射的彩色内容
        EmptyShelfPlaceholderCards()
    }
}

// ---------------------------------------------------------------- 书架网格

@Composable
private fun BookGrid(
    books: List<Book>,
    onBookClick: (Book) -> Unit,
    onBookLongClick: (Book) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        books.chunked(3).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { book ->
                    BookCard(
                        book = book,
                        modifier = Modifier.weight(1f),
                        onClick = { onBookClick(book) },
                        onLongClick = { onBookLongClick(book) },
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 封面渐变配色（低饱和彩色 → 底栏玻璃可折射出颜色；墨色保证封面字可读）。 */
private data class CoverPalette(val gradient: List<Color>, val ink: Color)

private val coverPalettes = listOf(
    CoverPalette(listOf(Color(0xFFB9CCE8), Color(0xFFDCE7F5)), Color(0xFF23364D)),
    CoverPalette(listOf(Color(0xFFD5C3E9), Color(0xFFEFE1F0)), Color(0xFF3F2D55)),
    CoverPalette(listOf(Color(0xFFBFDCCF), Color(0xFFE4F1EA)), Color(0xFF214438)),
    CoverPalette(listOf(Color(0xFFF0D3B2), Color(0xFFF8E9D6)), Color(0xFF5A3A1A)),
    CoverPalette(listOf(Color(0xFFF2C6C6), Color(0xFFF9E3E3)), Color(0xFF5C2626)),
    CoverPalette(listOf(Color(0xFFC3D3EE), Color(0xFFE6ECF9)), Color(0xFF22375E)),
)

private fun coverPalette(seed: String): CoverPalette =
    coverPalettes[abs(seed.hashCode()) % coverPalettes.size]

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookCard(
    book: Book,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = QuewanTheme.colors
    val palette = coverPalette(book.id)
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(palette.gradient)),
        ) {
            // 书脊高光条
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(6.dp)
                    .background(Color.White.copy(alpha = 0.22f)),
            )
            // 封面水印大字（书名首字）
            Text(
                text = book.title.trim().take(1),
                modifier = Modifier.align(Alignment.Center),
                style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold),
                color = palette.ink.copy(alpha = 0.22f),
                textAlign = TextAlign.Center,
            )
            // 格式角标
            Text(
                text = book.format.ext.uppercase(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.55f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
                color = palette.ink.copy(alpha = 0.8f),
            )

            // 进度徽标（已读 >0% 才显示）：底部压暗 + 进度线 + 百分比
            if (book.progressPercent > 0f) {
                val percent = book.progressPercent.coerceIn(0f, 1f)
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                            ),
                        ),
                )
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(percent)
                        .height(2.dp)
                        .background(colors.accent),
                )
                Text(
                    text = "已读 ${(percent * 100).roundToInt()}%",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 6.dp),
                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = book.title,
            style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = book.author.ifBlank { "未知作者" },
            style = TextStyle(fontSize = 11.sp),
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------------------------------------------------------- 删除确认

@Composable
private fun DeleteBookDialog(book: Book, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val colors = QuewanTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "删除书籍",
                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
        },
        text = {
            Text(
                text = "「${book.title}」及其本地文件将从书架移除，不可恢复。",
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

// ---------------------------------------------------------------- 空态渐变占位卡（S1 视觉延续）

@Composable
private fun EmptyShelfPlaceholderCards() {
    Row(
        Modifier.padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            Modifier
                .size(width = 108.dp, height = 196.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFB9CCE8), Color(0xFFDCE7F5)))),
        )
        Box(
            Modifier
                .size(width = 132.dp, height = 228.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFD5C3E9), Color(0xFFEFE1F0)))),
        )
        Box(
            Modifier
                .size(width = 108.dp, height = 196.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFBFDCCF), Color(0xFFE4F1EA)))),
        )
    }
}

// ---------------------------------------------------------------- 导入结果汇总

private fun importSummary(results: List<ImportResult>): String {
    val added = results.count { it is ImportResult.Added }
    val duplicate = results.count { it is ImportResult.Duplicate }
    val unsupported = results.count { it is ImportResult.Unsupported }
    val failed = results.count { it is ImportResult.Failed }
    val parts = buildList {
        if (added > 0) add("已导入 $added 本")
        if (duplicate > 0) add("跳过重复 $duplicate 本")
        if (unsupported > 0) add("格式不支持 $unsupported 个")
        if (failed > 0) add("导入失败 $failed 个")
    }
    return if (parts.isEmpty()) "未导入" else parts.joinToString(" · ")
}
