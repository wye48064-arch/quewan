package com.quewan.feature.audio

import androidx.compose.runtime.Composable
import com.quewan.core.ui.component.EmptyLibraryScreen

/**
 * 音库页（S1 空库占位）。
 * 复用 core-ui 的 EmptyLibraryScreen 模板，后续替换为真正的歌单/播放列表。
 */
@Composable
fun AudioScreen(onOpenSettings: () -> Unit) {
    EmptyLibraryScreen(
        title = "音库",
        emptyHint = "音库建设中，敬请期待",
        onOpenSettings = onOpenSettings,
    )
}
