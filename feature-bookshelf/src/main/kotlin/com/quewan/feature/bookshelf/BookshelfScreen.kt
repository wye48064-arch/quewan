package com.quewan.feature.bookshelf

import androidx.compose.runtime.Composable
import com.quewan.core.ui.component.EmptyLibraryScreen

/**
 * 书库页（S1 空库占位）。
 * 复用 core-ui 的 EmptyLibraryScreen 模板，后续替换为真正的书架列表。
 */
@Composable
fun BookshelfScreen(onOpenSettings: () -> Unit) {
    EmptyLibraryScreen(
        title = "书库",
        emptyHint = "书库建设中，敬请期待",
        onOpenSettings = onOpenSettings,
    )
}
