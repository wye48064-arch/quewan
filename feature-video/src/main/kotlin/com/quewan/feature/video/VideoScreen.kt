package com.quewan.feature.video

import androidx.compose.runtime.Composable
import com.quewan.core.ui.component.EmptyLibraryScreen

/**
 * 影库页（S1 空库占位）。
 * 复用 core-ui 的 EmptyLibraryScreen 模板，后续替换为真正的媒体库列表。
 */
@Composable
fun VideoScreen(onOpenSettings: () -> Unit) {
    EmptyLibraryScreen(
        title = "影库",
        emptyHint = "影库建设中，敬请期待",
        onOpenSettings = onOpenSettings,
    )
}
