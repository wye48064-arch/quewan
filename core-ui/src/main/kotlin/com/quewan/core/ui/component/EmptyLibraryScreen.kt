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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quewan.core.ui.theme.QuewanTheme

/**
 * 空库占位页通用模板：书库/音库/影库共享同一结构，各 feature 只传入文案。
 *
 * 结构：顶部标题栏（标题 + 右上角设置入口）+ 居中空态
 * + 底部彩色占位卡（液态感增强，S2 修订）。
 *
 * 液态感增强说明：底部 2–3 张错落的低饱和渐变占位卡延伸到屏幕底部、
 * 被悬浮玻璃底栏覆盖一部分，使"内容透过玻璃折射"在真机上肉眼可见；
 * 原"建设中"文案与图标保留在页面上部，不受占位卡遮挡。
 */
@Composable
fun EmptyLibraryScreen(
    title: String,
    emptyHint: String,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    Box(
        modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // 底部彩色占位卡：玻璃采样源（NavHost 内容层）里最下沿的可折射内容
        LibraryPlaceholderCards(Modifier.align(Alignment.BottomCenter))

        Column(Modifier.fillMaxSize()) {
            // 顶栏：标题 + 右上角设置入口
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

            // 居中空态
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
            }
        }
    }
}

/**
 * 底部彩色占位卡组：三张低饱和渐变卡错落排列，整体向下偏移使其
 * 底部延伸出屏幕、上沿被底栏覆盖，玻璃折射在卡片边缘处最明显。
 */
@Composable
private fun LibraryPlaceholderCards(modifier: Modifier = Modifier) {
    Row(
        modifier
            .offset(y = 48.dp)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        PlaceholderCard(
            width = 108.dp,
            height = 196.dp,
            brush = Brush.verticalGradient(listOf(Color(0xFFB9CCE8), Color(0xFFDCE7F5))),
        )
        PlaceholderCard(
            width = 132.dp,
            height = 228.dp,
            brush = Brush.verticalGradient(listOf(Color(0xFFD5C3E9), Color(0xFFEFE1F0))),
        )
        PlaceholderCard(
            width = 108.dp,
            height = 196.dp,
            brush = Brush.verticalGradient(listOf(Color(0xFFBFDCCF), Color(0xFFE4F1EA))),
        )
    }
}

/** 单张占位卡：圆角渐变色块 + 内部浅色"封面/文字条"暗示，无交互语义。 */
@Composable
private fun PlaceholderCard(
    width: Dp,
    height: Dp,
    brush: Brush,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(width = width, height = height)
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
