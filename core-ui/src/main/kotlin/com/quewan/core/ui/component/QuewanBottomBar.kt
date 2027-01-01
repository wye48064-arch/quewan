package com.quewan.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.quewan.core.model.RouteKey
import com.quewan.core.ui.glass.GlassSurface
import com.quewan.core.ui.theme.QuewanTheme

/**
 * 底栏 tab 清单。路由与 core-model 的 RouteKey 对齐；
 * 图标当前取 material-icons-core 内置集占位，S2 再替换为定制图形。
 */
enum class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    BOOKSHELF(RouteKey.BOOKSHELF, "书库", Icons.Filled.Home),
    AUDIO(RouteKey.AUDIO, "音库", Icons.Filled.PlayArrow),
    VIDEO(RouteKey.VIDEO, "影库", Icons.Filled.Star),
}

/**
 * quewan 悬浮玻璃底栏：3 tab + 中央 56dp 搜索圆钮。
 *
 * - 容器为 [GlassSurface]，玻璃仅出现在本悬浮层，内容区不受影响；
 * - 中央搜索钮 S1 用 accent 实色占位，玻璃样式待玻璃 spike 后接入；
 * - 隐藏逻辑（阅读/播放页）由调用方基于 RouteKey.isImmersiveRoute 控制。
 */
@Composable
fun QuewanBottomBar(
    backdrop: Backdrop,
    selectedTab: BottomTab?,
    onTabSelected: (BottomTab) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    GlassSurface(
        modifier = modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
            .fillMaxWidth()
            .height(64.dp),
        shape = RoundedCornerShape(32.dp),
        backdrop = backdrop,
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
        ) {
            BottomTabItem(BottomTab.BOOKSHELF, selectedTab, onTabSelected, Modifier.weight(1f))
            BottomTabItem(BottomTab.AUDIO, selectedTab, onTabSelected, Modifier.weight(1f))
            // 中央搜索：56dp 圆钮，5 等分格使其严格居中（第 5 格为视觉配重）
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                FilledIconButton(
                    onClick = onSearchClick,
                    modifier = Modifier.size(56.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                    ),
                ) {
                    Icon(Icons.Filled.Search, contentDescription = "搜索")
                }
            }
            BottomTabItem(BottomTab.VIDEO, selectedTab, onTabSelected, Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun BottomTabItem(
    tab: BottomTab,
    selectedTab: BottomTab?,
    onTabSelected: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    val selected = tab == selectedTab
    val contentColor = if (selected) colors.accent else colors.onSurfaceVariant
    Column(
        modifier
            .clickable { onTabSelected(tab) }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = contentColor,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = TextStyle(fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = contentColor,
        )
    }
}
