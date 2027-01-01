package com.quewan.feature.bookshelf.data

import com.quewan.core.book.BookFormat

/**
 * 书架条目（S2-1 最小模型）。
 *
 * 进度字段先占位，S2-3 阅读器写入：
 * - [progressPercent] 0f 表示未读；>0 时书架显示进度徽标；
 * - [progressChapterIndex] 0 起；[progressCharOffset] 章节内字符偏移。
 *
 * 格式枚举统一复用 core-book 的 [BookFormat]（S2-2）：JSON 仍以 `format.name`
 * 落盘（TXT / EPUB），与 S2-1 已存索引完全兼容。
 *
 * 文件实体存放于 app 私有目录 `files/bookshelf/files/{id}.{ext}`，
 * [fileName] 只存文件名（不存绝对路径，便于后续备份迁移）。
 */
data class Book(
    val id: String,
    val title: String,
    val author: String = "",
    val format: BookFormat,
    /** 落盘文件名（`{id}.{ext}`）。 */
    val fileName: String,
    /** 导入时的原始文件名（用于去重与展示）。 */
    val originalName: String = "",
    val fileSize: Long = 0L,
    val addedAt: Long = 0L,
    val lastReadAt: Long = 0L,
    val progressPercent: Float = 0f,
    val progressChapterIndex: Int = 0,
    val progressChapterTitle: String = "",
    val progressCharOffset: Int = 0,
)
