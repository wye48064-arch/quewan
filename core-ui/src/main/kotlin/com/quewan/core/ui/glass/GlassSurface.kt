package com.quewan.core.ui.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.quewan.core.ui.theme.QuewanTheme

/**
 * 液态玻璃渲染参数集中表：所有玻璃件的 blur / lens 取值只在这里改，便于真机 spike 调优。
 *
 * S2 修订（HIG 底栏改造批）：可见性增强——blur 4→24dp、lens 16/32→24/48dp，
 * 主件开启 depth 高光，独立搜索件降半档 blur 且无 depth 高光偏移。
 */
object GlassParams {

    /** 主玻璃件（底栏主胶囊）blur 半径。 */
    val blurRadius: Dp = 24.dp

    /** 独立搜索玻璃件 blur 半径（比主件略降）。 */
    val searchBlurRadius: Dp = 20.dp

    /** lens 折射带高度（沿边缘向内的折射区间）。 */
    val lensRefractionHeight: Dp = 24.dp

    /** lens 折射位移量（边缘处像素位移幅度）。 */
    val lensRefractionAmount: Dp = 48.dp

    /** 主件 lens 是否启用 depth 高光（向中心渐强的深度折射）。 */
    const val lensDepthEffect: Boolean = true

    /** 独立搜索件不做 depth 高光偏移（HIG 规范：无 lens 高光偏移）。 */
    const val searchLensDepthEffect: Boolean = false
}

/**
 * 玻璃表面统一包装组件：所有液态玻璃效果必须经由本组件输出，禁止业务侧直连 backdrop API。
 *
 * 降级矩阵（D1 决策 + S2 修订）：
 * - [GlassSwitch] 关闭 → 实色面板（surfaceContainer + 1dp outlineVariant 描边，无任何 RenderEffect）；
 * - backdrop 为 null（无可用采样源）→ 同上；
 * - API 31–32 → 仅 vibrancy + blur（库内部无 lens 可用，自动磨砂降级）；
 * - API < 31 → 无系统模糊，库内部静默跳过效果，仅剩半透明基底；
 * - API 33+ → vibrancy + blur + lens（完整折射）。
 *
 * 玻璃只允许出现在悬浮层（底栏等）；内容区保持纯色，由主题 token 控制。
 *
 * 玻璃件形态差异（主胶囊 vs 搜索件）通过 blurRadius / lens* 参数表达，
 * 默认值取 [GlassParams]，两套底栏玻璃件各自显式传入所需档位。
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(QuewanTheme.shapes.extraLarge),
    /** 玻璃采样源；传 null 或开关关闭时自动走降级路径。 */
    backdrop: Backdrop? = null,
    /** 本件 blur 半径；默认主玻璃档位，搜索件传 [GlassParams.searchBlurRadius]。 */
    blurRadius: Dp = GlassParams.blurRadius,
    /** 本件 lens 折射带高度。 */
    lensRefractionHeight: Dp = GlassParams.lensRefractionHeight,
    /** 本件 lens 折射位移量。 */
    lensRefractionAmount: Dp = GlassParams.lensRefractionAmount,
    /** 本件 lens 是否启用 depth 高光偏移。 */
    lensDepthEffect: Boolean = GlassParams.lensDepthEffect,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = QuewanTheme.colors
    val glassEnabled = GlassSwitch.isEnabled && backdrop != null

    if (glassEnabled && backdrop != null) {
        // onDrawSurface 回调运行在 Draw 阶段，用 state 包装避免主题切换时闭包取旧值
        val surfaceTint = rememberUpdatedState(colors.glassTint)
        Box(
            modifier
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        // 效果链顺序敏感：color filter ⇒ blur ⇒ lens
                        if (Build.VERSION.SDK_INT >= 31) {
                            vibrancy()
                            blur(blurRadius.toPx())
                        }
                        // lens 依赖 RuntimeShader，仅 Android 13+ 生效
                        if (Build.VERSION.SDK_INT >= 33) {
                            lens(
                                refractionHeight = lensRefractionHeight.toPx(),
                                refractionAmount = lensRefractionAmount.toPx(),
                                depthEffect = lensDepthEffect,
                            )
                        }
                    },
                    // 可读性半透明基底：浅色下压白、深色下压暗
                    onDrawSurface = { drawRect(surfaceTint.value) },
                ),
        ) { content() }
    } else {
        // 降级：实色面板 + 1dp 描边，与玻璃形态（圆角/胶囊/圆）一致，不做模糊/折射占位
        Box(
            modifier
                .clip(shape)
                .background(colors.surfaceContainer)
                .border(width = 1.dp, color = colors.outlineVariant, shape = shape),
        ) { content() }
    }
}
