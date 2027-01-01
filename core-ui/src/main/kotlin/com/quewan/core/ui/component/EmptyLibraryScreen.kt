package com.quewan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quewan.core.ui.theme.QuewanTheme

/**
 * 空库占位页通用模板：书库/音库/影库共享同一结构，各 feature 只传入文案。
 *
 * 结构：固定顶栏（标题 + 右上角设置入口）+ 可滚动内容区：
 * 上部"建设中"空态文案 + 3 段占位卡行 + 底部错落彩色占位卡（S2 修订）。
 *
 * S2 修订说明：
 * - 内容改为可上下滚动（rememberScrollState + verticalScroll），滚动范围 ≥ 300dp，
 *   供 Glasmio 底栏滚动收缩（96dp 阈值）触发；进入组合时将 ScrollState 登记到
 *   [PageScrollBus]，退出时仅当登记的仍是自己才清空（防交叉过渡误清）；
 * - 占位卡均为低饱和渐变（玻璃折射的彩色内容源），原"建设中"文案与图标保留在页面上部。
 */
@Composable
fun EmptyLibraryScreen(
    title: String,
    emptyHint: String,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    val scrollState = rememberScrollState()
    // 登记当前页滚动状态（Glasmio 底栏滚动收缩的绑定源）
    DisposableEffect(scrollState) {
        PageScrollBus.scrollState = scrollState
        onDispose {
            // 导航交叉过渡时新旧页短暂共存：只清理"自己登记的那一份"
            if (PageScrollBus.scrollState === scrollState) {
                PageScrollBus.scrollState = null
            }
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // 固定顶栏：标题 + 右上角设置入口
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "设置")
            }
        }

        // 滚动内容区
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            // 空态提示（页面上部）
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = emptyHint,
                    style = TextStyle(fontSize = 14.sp),
                    color = colors.onSurfaceVariant,
                )
            }

            // 3 段占位卡行（拉长滚动范围 ≥300dp 以触发底栏滚动收缩）
            PlaceholderShelfRow(seed = 0)
            PlaceholderShelfRow(seed = 1)
            PlaceholderShelfRow(seed = 2)

            // 底部错落彩色占位卡（原液态感增强内容，保留在内容最下方）
            LibraryPlaceholderCards(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 24.dp),
            )
        }
    }
}

/**
 * 底部彩色占位卡组：三张低饱和渐变卡错落排列（中卡更高）。
 */
@Composable
private fun LibraryPlaceholderCards(modifier: Modifier = Modifier) {
    Row(
        modifier.padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        PlaceholderCard(
            modifier = Modifier.size(width = 108.dp, height = 196.dp),
            brush = Brush.verticalGradient(listOf(Color(0xFFB9CCE8), Color(0xFFDCE7F5))),
        )
        PlaceholderCard(
            modifier = Modifier.size(width = 132.dp, height = 228.dp),
            brush = Brush.verticalGradient(listOf(Color(0xFFD5C3E9), Color(0xFFEFE1F0))),
        )
        PlaceholderCard(
            modifier = Modifier.size(width = 108.dp, height = 196.dp),
            brush = Brush.verticalGradient(listOf(Color(0xFFBFDCCF), Color(0xFFE4F1EA))),
        )
    }
}

/** 占位卡行：两张不等高渐变卡（滚动范围填充 + 玻璃折射彩色内容源）。 */
@Composable
private fun PlaceholderShelfRow(seed: Int) {
    val palettes = listOf(
        listOf(Color(0xFFC7D6EC), Color(0xFFE3ECF7)),
        listOf(Color(0xFFE0CCEF), Color(0xFFF1E4F3)),
        listOf(Color(0xFFC8E2D6), Color(0xFFE6F2EB)),
    )
    val first = palettes[seed % palettes.size]
    val second = palettes[(seed + 1) % palettes.size]
    val firstHeight = if (seed % 2 == 0) 184.dp else 164.dp
    val secondHeight = if (seed % 2 == 0) 164.dp else 184.dp
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PlaceholderCard(
            modifier = Modifier.weight(1f).height(firstHeight),
            brush = Brush.verticalGradient(first),
        )
        PlaceholderCard(
            modifier = Modifier.weight(1f).height(secondHeight),
            brush = Brush.verticalGradient(second),
        )
    }
}

/** 单张占位卡：圆角渐变色块 + 内部浅色"封面/文字条"暗示，无交互语义。 */
@Composable
private fun PlaceholderCard(
    modifier: Modifier = Modifier,
    brush: Brush,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(brush),
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(10.dp)
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.45f)),
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .width(56.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = 0.55f)),
        )
    }
}
