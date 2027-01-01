package com.quewan.feature.bookshelf

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.quewan.core.book.BookParseException
import com.quewan.core.book.BookParser
import com.quewan.core.book.ChapterTitleContract
import com.quewan.core.book.ParsedBook
import com.quewan.core.ui.theme.QuewanTheme
import com.quewan.feature.bookshelf.data.Book
import com.quewan.feature.bookshelf.data.BookshelfRepositoryProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 书籍详情页（S2-2）：封面 / 书名 / 作者 / 格式信息 + 「开始阅读」+ 章节目录。
 *
 * 数据来源：仓库流取条目 → IO 线程读本地文件 → core-book 的 [BookParser] 解析。
 * 解析出的真书名 / 作者会回填仓库（书架标题随之从文件名变成真书名）。
 * 纯色内容区 + 保留底栏（路由 `book/{bookId}` 不在沉浸式前缀里）。
 */
@Composable
fun BookDetailScreen(bookId: String, onBack: () -> Unit) {
    val colors = QuewanTheme.colors
    val context = LocalContext.current
    val repository = remember(context) { BookshelfRepositoryProvider.get(context) }
    val books by repository.books.collectAsState()
    val book = remember(books, bookId) { books.firstOrNull { it.id == bookId } }

    var parsed by remember(bookId) { mutableStateOf<ParsedBook?>(null) }
    var error by remember(bookId) { mutableStateOf<String?>(null) }
    var loading by remember(bookId) { mutableStateOf(true) }
    var attempt by remember(bookId) { mutableStateOf(0) }

    val showReaderToast = {
        Toast.makeText(context, "阅读器将在 S2-3 接入", Toast.LENGTH_SHORT).show()
    }

    // 解析：bookId 变了 / 重试（attempt 递增）/ 落盘文件变了（fileName 变化）才重跑；
    // 回填元信息后 book 的 title/author 变化不会改变 fileName，因此不会形成重跑循环。
    LaunchedEffect(attempt, book?.fileName) {
        val current = book ?: return@LaunchedEffect
        loading = true
        error = null
        parsed = null
        // 大文件守卫：超阈值不 readBytes，直接失败（点「重试」同样拦截）；
        // 阈值取自 core-book 的单一契约 BookParser.MAX_PARSE_BYTES（32MB），不另立本地常量。
        if (current.fileSize > BookParser.MAX_PARSE_BYTES) {
            loading = false
            error = "文件过大（超过 32MB），暂不支持解析"
            return@LaunchedEffect
        }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = repository.bookFile(current).readBytes()
                BookParser.parse(current.format, bytes)
            }
        }
        result.fold(
            onSuccess = { ok ->
                parsed = ok
                loading = false
                // 元信息回填：非空才写，值未变时仓库内直接跳过
                val realTitle = ok.meta.title?.takeIf { it.isNotBlank() }
                val realAuthor = ok.meta.author?.takeIf { it.isNotBlank() }
                if (realTitle != null || realAuthor != null) {
                    withContext(Dispatchers.IO) {
                        repository.updateMetadata(current.id, title = realTitle, author = realAuthor)
                    }
                }
            },
            onFailure = { e ->
                loading = false
                error = describeParseError(e)
            },
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // 顶栏 56dp：返回 + 书名
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 4.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = colors.onSurface,
                )
            }
            Text(
                text = book?.title ?: "书籍详情",
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 用局部 val 承接状态，避免 delegated property 无法智能转换
        val currentError = error
        val currentParsed = parsed
        when {
            book == null -> DetailHint(text = "书籍不存在")

            loading -> DetailLoading()

            currentError != null -> DetailError(message = currentError, onRetry = { attempt++ })

            currentParsed != null -> BookDetailContent(
                book = book,
                parsed = currentParsed,
                onStartReading = { showReaderToast() },
            )
        }
    }
}

// ---------------------------------------------------------------- 状态区

@Composable
private fun DetailLoading() {
    val colors = QuewanTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 2.5.dp,
            color = colors.accent,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "正在解析…",
            style = TextStyle(fontSize = 14.sp),
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun DetailError(message: String, onRetry: () -> Unit) {
    val colors = QuewanTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "解析失败：$message",
            style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onRetry) {
            Text(
                text = "重试",
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = colors.accent,
            )
        }
    }
}

@Composable
private fun DetailHint(text: String) {
    val colors = QuewanTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = 15.sp),
            color = colors.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------- 内容区

@Composable
private fun BookDetailContent(
    book: Book,
    parsed: ParsedBook,
    onStartReading: () -> Unit,
) {
    val colors = QuewanTheme.colors
    val hasChapters = parsed.chapters.isNotEmpty()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // 给悬浮底栏 + 手势条让位
        contentPadding = PaddingValues(bottom = 140.dp),
    ) {
        // 头部：封面 + 书名 / 作者 / 信息 chip
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp, bottom = 20.dp),
            ) {
                DetailCover(book)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = book.title,
                        style = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = book.author.ifBlank { "未知作者" },
                        style = TextStyle(fontSize = 14.sp),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoChip(text = book.format.ext.uppercase(Locale.US))
                        InfoChip(text = formatFileSize(book.fileSize))
                        // core-book 现状：空文件 / 纯空白 txt 返回 0 章而不抛异常，这里如实显示
                        InfoChip(text = if (parsed.chapters.isEmpty()) "无章节" else "${parsed.chapters.size} 章")
                    }
                }
            }
        }

        // 主按钮：开始阅读（0 章时无可读内容，置灰）
        item {
            Button(
                onClick = onStartReading,
                enabled = hasChapters,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    disabledContainerColor = colors.surfaceContainer,
                    disabledContentColor = colors.onSurfaceVariant,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Text(
                    text = "开始阅读",
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        }

        // 分区标题：目录
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "目录",
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "共 ${parsed.chapters.size} 章",
                    style = TextStyle(fontSize = 12.sp),
                    color = colors.onSurfaceVariant,
                )
            }
        }

        // 0 章兜底：core-book 的 txt 解析对空文件 / 纯空白文本返回空列表而不抛异常
        if (!hasChapters) {
            item {
                Text(
                    text = "该文件无可用内容",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    style = TextStyle(fontSize = 14.sp),
                    color = colors.onSurfaceVariant,
                )
            }
        }

        // 章节列表
        itemsIndexed(parsed.chapters) { index, chapter ->
            val rawTitle = chapter.title.ifBlank { ChapterTitleContract.fallback(index + 1) }
            // 解析器回退出的占位标题（「第 N 章」）弱化显示；判定走 core-book 共享契约，
            // 不再由 UI 自己维护正则，解析器改文案时 UI 自动跟随。
            val isPlaceholderTitle = ChapterTitleContract.isFallback(rawTitle)
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onStartReading() }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${index + 1}",
                        modifier = Modifier.width(36.dp),
                        style = TextStyle(fontSize = 12.sp),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        text = rawTitle,
                        modifier = Modifier.weight(1f),
                        style = TextStyle(fontSize = 15.sp),
                        color = if (isPlaceholderTitle) colors.onSurfaceVariant else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (index < parsed.chapters.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 56.dp),
                        color = colors.divider,
                    )
                }
            }
        }
    }
}

/** 详情页封面：与书架 [BookCard] 同配色 / 同书脊条 / 同格式角标。 */
@Composable
private fun DetailCover(book: Book) {
    val palette = coverPalette(book.id)
    Box(
        Modifier
            .size(width = 96.dp, height = 128.dp)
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
        // 格式角标
        Text(
            text = book.format.ext.uppercase(Locale.US),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.55f))
                .padding(horizontal = 5.dp, vertical = 2.dp),
            style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
            color = palette.ink.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun InfoChip(text: String) {
    val colors = QuewanTheme.colors
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceContainer)
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = 11.sp),
            color = colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------- 辅助

/** 文件大小格式化：2.0 KB / 1.2 MB（<1 KB 也按 KB 显示，空值兜底「未知大小」）。 */
internal fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "未知大小"
    val kb = bytes / 1024.0
    return if (kb < 1024.0) {
        String.format(Locale.US, "%.1f KB", kb.coerceAtLeast(0.1))
    } else {
        String.format(Locale.US, "%.1f MB", kb / 1024.0)
    }
}

/** 解析异常文案：优先 [BookParseException] 的业务消息，其余兜底「文件无法读取」。 */
private fun describeParseError(e: Throwable): String = when (e) {
    is BookParseException -> e.message?.takeIf { it.isNotBlank() } ?: "文件结构异常"
    else -> e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
}
