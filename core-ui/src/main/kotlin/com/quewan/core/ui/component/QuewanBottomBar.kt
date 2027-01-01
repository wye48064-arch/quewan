package com.quewan.core.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.quewan.core.model.RouteKey
import com.quewan.core.ui.glass.GlassParams
import com.quewan.core.ui.glass.GlassSurface
import com.quewan.core.ui.theme.QuewanTheme

/**
 * 底栏 tab 清单。路由与 core-model 的 RouteKey 对齐；
 * 图标当前取 material-icons 内置集占位，S2 再替换为定制图形。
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
 * quewan 悬浮玻璃底栏（S2 HIG 修订版）：iOS 26 双玻璃结构。
 *
 * 结构：主胶囊（三标签，四角 32dp 圆角，宽度自适应 264–320dp）+
 * 右端独立 64dp 玻璃搜索件，两件间距 12dp，搜索件距右屏缘 16dp，
 * 整体距底部安全区（手势条）8dp，内容可从底栏下方透出（NavHost 侧 layerBackdrop 采样）。
 *
 * 视觉规范：
 * - 选中标签 = accent 图标 + accent 文字，无任何背景形状（含 ripple）；
 * - 未选中 = onGlassSecondary；文字 12sp Medium；触控区 ≥ 64×44dp；
 * - 搜索件：常态 onGlassPrimary 单色图标；选中搜索页时 accent 图标 + 2dp accent 外圈光环；
 *   按下时玻璃内 8% 前景 scrim + scale 0.94（150ms）。
 *
 * 隐藏逻辑（阅读/播放页）由调用方基于 RouteKey.isImmersiveRoute 控制。
 */
@Composable
fun QuewanBottomBar(
    backdrop: Backdrop,
    selectedTab: BottomTab?,
    onTabSelected: (BottomTab) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 当前是否处于搜索页（控制搜索件的选中光环与图标 accent）。 */
    isSearchSelected: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 主胶囊：占满剩余宽度（三标签均匀 spread），超宽屏封顶 320dp，四角 32dp；
        // 下限由 16+12+64+16=108dp 固定占用自然保证（≥372dp 屏宽时胶囊 ≥264dp）
        Box(
            Modifier
                .weight(1f, fill = true)
                .height(64.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            GlassSurface(
                modifier = Modifier
                    .widthIn(max = MainCapsuleMaxWidth)
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(32.dp),
                backdrop = backdrop,
            ) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                ) {
                    BottomTabItem(BottomTab.BOOKSHELF, selectedTab, onTabSelected, Modifier.weight(1f).fillMaxHeight())
                    BottomTabItem(BottomTab.AUDIO, selectedTab, onTabSelected, Modifier.weight(1f).fillMaxHeight())
                    BottomTabItem(BottomTab.VIDEO, selectedTab, onTabSelected, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }

        SearchGlassPiece(
            backdrop = backdrop,
            selected = isSearchSelected,
            onClick = onSearchClick,
        )
    }
}

/**
 * 独立搜索玻璃件：64dp 圆形，blur 较主件略降、无 depth 高光偏移（GlassParams.search*）。
 * 选中时 accent 外圈 2dp 光环（描边，不做实色底）；按下 8% 前景 scrim + 0.94 缩放。
 */
@Composable
private fun SearchGlassPiece(
    backdrop: Backdrop,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = QuewanTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "searchPressScale",
    )
    // 光环画在外层 Box（描边叠在玻璃表面之上），按压缩放作用于整件含光环
    Box(
        Modifier
            .size(64.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(
                if (selected) {
                    Modifier.border(width = 2.dp, color = colors.accent, shape = CircleShape)
                } else {
                    Modifier
                },
            ),
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            backdrop = backdrop,
            blurRadius = GlassParams.searchBlurRadius,
            lensDepthEffect = GlassParams.searchLensDepthEffect,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                    .drawWithContent {
                        drawContent()
                        if (pressed) {
                            drawRect(colors.onGlassPrimary.copy(alpha = 0.08f))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "搜索",
                    modifier = Modifier.size(24.dp),
                    tint = if (selected) colors.accent else colors.onGlassPrimary,
                )
            }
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
    val contentColor = if (selected) colors.accent else colors.onGlassSecondary
    // 选中态不加任何背景形状（含 ripple），点击反馈交给色彩切换
    Column(
        modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onTabSelected(tab) }
            .padding(vertical = 10.dp)
            .defaultMinSize(minWidth = 64.dp, minHeight = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            modifier = Modifier.size(24.dp),
            tint = contentColor,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = contentColor,
        )
    }
}

/** 主胶囊宽度上限（下限由“填满剩余空间 + 搜索件 64dp + 双 16dp 边距 + 12dp 间隙”自然保证）。 */
private val MainCapsuleMaxWidth = 320.dp
