package com.quewan.app.songdock

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.quewan.app.TabMotion
import com.quewan.core.ui.component.BottomTab
import com.quewan.core.ui.theme.QuewanTheme
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/*
 * 松果 SONG 风格底栏（GPL-3.0 兼容移植）。
 *
 * 来源：Songguo-SONG（GPL-3.0）
 *   app/src/main/java/com/songguomusic/app/ui/components/chrome/
 *     - SongChromeBottomNavigation.kt（dock：左胶囊 + 右圆钮 / 行高 lerp(60dp,54dp,vCollapse)
 *       / 胶囊宽 lerp(expandedWidth,54dp,collapse) / 间距 8dp）
 *     - SongChromeNavigationLens.kt（内容 smoothstep 淡出：未选中 1-smoothstep(c,.08,.60)、
 *       标签 1-smoothstep(c,0,.65)、选中项图标收进圆钮）
 *     - SongChromeScrollMotion.kt（双弹簧 ζ.96 / 1080·240·480·960，阈值 .0015）
 *   原文件版权归 Songguo-SONG 作者所有，依 GPL-3.0 保留来源说明（详见 NOTICE）。
 *
 * 简化点（依赖闭包无法整体搬运，见汇报）：
 * - 玻璃材质用 Glasmio 的 GlassSurface（NavigationGlassMaterial.RegularSmall）代替松果
 *   ui/glass + SongChromePlaybackMaterial/ReferenceMaterial（AGSL 着色器大闭包）；
 * - 未移植：松果选中透镜拉伸（SongChromeNavigationLens 的 1.85× 拖拽/按压弹性）、
 *   账号按钮 halo、滚动 hint 时钟、软液态字形（SoftLiquidGlyph，改用 material 图标）；
 * - 保留松果核心：真实几何收缩（非整层 scale）、双弹簧参数、smoothstep 内容淡出、
 *   中心线锚定（外层固定 60dp 槽 + Center 对齐 → 高度 60→54 时垂直中心不变）。
 */

/** 松果 dock 展开态行高（SongChromeExpandedDockHeight = 60dp）。 */
internal val SongDockExpandedHeight = 60.dp

/** 松果 dock 收起态圆钮直径（SongChromeBottomNavigation circlePx = 54dp）。 */
internal val SongDockCircleSize = 54.dp

/** 胶囊与右圆钮间隙（SongChromeBottomNavigation gapPx = 8dp）。 */
private val SongDockGap = 8.dp

/** chromeSmoothPhase 同款：smoothstep((v-start)/(end-start))。 */
internal fun songSmoothstep(v: Float, start: Float, end: Float): Float {
    val t = ((v - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * 松果式底栏 dock：左胶囊（书库/音库/影库）+ 右搜索圆钮。
 *
 * - [collapse]：横向收缩 0→1（左胶囊宽度 expandedWidth→54dp，内容按 smoothstep 淡出/接管）；
 * - [verticalCollapse]：纵向收缩 0→1（行高 60dp→54dp、右圆钮直径同步）；
 * - 中心线锚定：外层固定 [SongDockExpandedHeight] 槽、Row 在槽内 Center 对齐 →
 *   高度变化时垂直中心恒定（底部 = C0 - H/2），与拆解表 21:02 修正一致；
 * - 切库轻弹（LANDING）/ 搜索回弹（POP_IN）沿用原 bob 动效（graphicsLayer，仅小幅度）。
 */
@Composable
fun SongDock(
    selectedTab: BottomTab?,
    collapse: () -> Float,
    verticalCollapse: () -> Float = collapse,
    onTabSelected: (BottomTab) -> Unit,
    onSearchClick: () -> Unit,
    onSearchBoundsChanged: (Rect) -> Unit,
    pendingMotion: TabMotion,
    motionEventId: Int,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val colors = QuewanTheme.colors

    // ---- 切库轻弹（原 GlasmioBottomBar bob 逻辑平移过来）----
    val animationsEnabled = rememberAnimationsEnabled()
    val bounceScale = remember { Animatable(1f) }
    val bounceOffsetYDp = remember { Animatable(0f) }
    var handledMotionId by remember { mutableIntStateOf(0) }
    LaunchedEffect(motionEventId) {
        if (motionEventId <= handledMotionId) return@LaunchedEffect
        handledMotionId = motionEventId
        when (pendingMotion) {
            TabMotion.LANDING -> {
                if (!animationsEnabled) {
                    bounceScale.snapTo(1f)
                    bounceOffsetYDp.snapTo(0f)
                    return@LaunchedEffect
                }
                val spec = spring<Float>(dampingRatio = 0.72f, stiffness = 520f)
                coroutineScope {
                    launch {
                        bounceScale.snapTo(1f)
                        bounceScale.animateTo(0.975f, spec)
                        bounceScale.animateTo(1f, spec)
                    }
                    launch {
                        bounceOffsetYDp.snapTo(0f)
                        bounceOffsetYDp.animateTo(2f, spec)
                        bounceOffsetYDp.animateTo(0f, spec)
                    }
                }
            }
            TabMotion.POP_IN -> {
                if (!animationsEnabled) {
                    bounceScale.snapTo(1f)
                    bounceOffsetYDp.snapTo(0f)
                    return@LaunchedEffect
                }
                val spec = spring<Float>(dampingRatio = 0.68f, stiffness = 420f)
                coroutineScope {
                    launch {
                        bounceScale.snapTo(0.93f)
                        bounceScale.animateTo(1f, spec)
                    }
                    launch {
                        bounceOffsetYDp.snapTo(4f)
                        bounceOffsetYDp.animateTo(0f, spec)
                    }
                }
            }
            TabMotion.NONE -> Unit
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fullWidthPx = constraints.maxWidth
        val expandedHeightPx = with(density) { SongDockExpandedHeight.roundToPx() }
        val circlePx = with(density) { SongDockCircleSize.roundToPx() }
        val gapPx = with(density) { SongDockGap.roundToPx() }
        // SongChromeBottomNavigation：expandedWidth = fullWidth - expandedCircle - gap
        val expandedWidthPx = (fullWidthPx - expandedHeightPx - gapPx).coerceAtLeast(circlePx)
        val diameterPx = {
            lerp(
                expandedHeightPx.toFloat(),
                circlePx.toFloat(),
                verticalCollapse().coerceIn(0f, 1f),
            ).roundToInt()
        }
        // 固定 60dp 槽 + Center 对齐：行高 60→54 变化时垂直中心 C0 恒定（中心线锚定）
        Box(
            Modifier
                .fillMaxWidth()
                .height(SongDockExpandedHeight),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = bounceScale.value
                        scaleY = bounceScale.value
                        translationY = bounceOffsetYDp.value.dp.toPx()
                        transformOrigin = TransformOrigin(0.4f, 0.5f)
                    }
                    .layout { measurable, _ ->
                        val height = diameterPx().coerceAtLeast(1)
                        val child = measurable.measure(Constraints.fixed(fullWidthPx, height))
                        layout(fullWidthPx, height) { child.place(0, 0) }
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 左胶囊：真实几何宽度 lerp(expandedWidth → 54dp, collapse)
                Box(
                    Modifier.layout { measurable, _ ->
                        val width = lerp(
                            expandedWidthPx.toFloat(),
                            circlePx.toFloat(),
                            collapse().coerceIn(0f, 1f),
                        ).roundToInt().coerceAtLeast(1)
                        val height = diameterPx().coerceAtLeast(1)
                        val child = measurable.measure(Constraints.fixed(width, height))
                        layout(width, height) { child.place(0, 0) }
                    },
                ) {
                    SongDockCapsule(
                        selectedTab = selectedTab,
                        collapse = collapse,
                        onTabSelected = onTabSelected,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.weight(1f))
                // 右搜索圆钮：直径随 verticalCollapse 60→54；bounds 回传作搜索条 morph 起点。
                // 搜索激活（收缩上升）时淡出并收小退场——松果原版搜索态右侧无按钮，
                // 避免与 GlasmioFloatingSearch 的 ✕ 取消圆钮叠成"双圆"；
                // 淡出曲线：alpha = 1 - smoothstep(c, .05, .35)，scale = 1 - 0.30·fade。
                SongDockSearchButton(
                    diameterPx = diameterPx,
                    onClick = onSearchClick,
                    modifier = Modifier
                        .graphicsLayer {
                            val c = maxOf(
                                collapse().coerceIn(0f, 1f),
                                verticalCollapse().coerceIn(0f, 1f),
                            )
                            val fade = songSmoothstep(c, 0.05f, 0.35f)
                            alpha = 1f - fade
                            val s = 1f - 0.30f * fade
                            scaleX = s
                            scaleY = s
                        }
                        .onGloballyPositioned { onSearchBoundsChanged(it.boundsInWindow()) },
                )
            }
        }
    }
}

/**
 * 左胶囊内容（SongChromeNavigationLens 简化版）：
 * - 三标签行：整行 alpha = 1 - smoothstep(c, .55, .95)；
 *   未选中项 alpha = 1 - smoothstep(c, .08, .60)；标签文字 alpha = 1 - smoothstep(c, 0, .65)；
 * - 选中项圆内接管：c .55→1 以 smoothstep 淡入居中（scale 0.86→1），
 *   与缩到 54dp 的左胶囊重合即为"收缩成圆钮"的终态；
 * - 玻璃：Glasmio GlassSurface（RegularSmall），形状 percent=50（胶囊=圆 同一形状）。
 */
@Composable
private fun SongDockCapsule(
    selectedTab: BottomTab?,
    collapse: () -> Float,
    onTabSelected: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(percent = 50),
        material = NavigationGlassMaterial.RegularSmall,
    ) {
        Box(Modifier.fillMaxSize()) {
            // 三标签行（收缩至圆时整行淡出，交给圆内选中图标）
            Row(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = 1f - songSmoothstep(collapse().coerceIn(0f, 1f), 0.55f, 0.95f)
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomTab.entries.forEach { tab ->
                    SongDockTabItem(
                        tab = tab,
                        selected = tab == selectedTab,
                        collapse = collapse,
                        onClick = { onTabSelected(tab) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
            // 选中项圆内接管（c .55→1）
            if (selectedTab != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val c = collapse().coerceIn(0f, 1f)
                            val b = songSmoothstep(c, 0.55f, 1f)
                            alpha = b
                            val s = 0.86f + 0.14f * b
                            scaleX = s
                            scaleY = s
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = selectedTab.icon,
                        contentDescription = selectedTab.label,
                        modifier = Modifier.size(24.dp),
                        tint = colors.accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun SongDockTabItem(
    tab: BottomTab,
    selected: Boolean,
    collapse: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    val contentColor = if (selected) colors.accent else colors.onGlassSecondary
    Column(
        modifier
            // 未选中项随收缩淡出（松果：1 - smoothstep(c, .08, .60)）
            .graphicsLayer {
                val c = collapse().coerceIn(0f, 1f)
                alpha = if (selected) 1f else 1f - songSmoothstep(c, 0.08f, 0.60f)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            modifier = Modifier.size(22.dp),
            tint = contentColor,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
            color = contentColor,
            modifier = Modifier.graphicsLayer {
                // 标签文字先淡出（松果：1 - smoothstep(c, 0, .65)）
                alpha = 1f - songSmoothstep(collapse().coerceIn(0f, 1f), 0f, 0.65f)
            },
        )
    }
}

/** 右搜索圆钮：直径 60→54（随 verticalCollapse），玻璃圆 + 放大镜图标。 */
@Composable
private fun SongDockSearchButton(
    diameterPx: () -> Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuewanTheme.colors
    GlassSurface(
        modifier = modifier
            .layout { measurable, _ ->
                val d = diameterPx().coerceAtLeast(1)
                val child = measurable.measure(Constraints.fixed(d, d))
                layout(d, d) { child.place(0, 0) }
            },
        shape = RoundedCornerShape(percent = 50),
        material = NavigationGlassMaterial.RegularSmall,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = "搜索",
            modifier = Modifier.size(22.dp),
            tint = colors.onGlassPrimary,
        )
    }
}

/** 系统动画关闭（ANIMATOR_DURATION_SCALE=0）时轻弹直接落终态。 */
@Composable
private fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) != 0f
        }.getOrDefault(true)
    }
}
