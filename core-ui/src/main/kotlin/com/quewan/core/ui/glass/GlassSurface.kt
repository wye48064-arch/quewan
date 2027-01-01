package com.quewan.core.ui.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.quewan.core.ui.theme.QuewanTheme

/**
 * 玻璃表面统一包装组件：所有液态玻璃效果必须经由本组件输出，禁止业务侧直连 backdrop API。
 *
 * 降级矩阵（D1 决策）：
 * - [GlassSwitch] 关闭 → 半透明实色面板（无任何 RenderEffect）；
 * - backdrop 为 null（无可用采样源）→ 同上；
 * - API 31–32 → 仅 vibrancy + blur（库内部无 lens 可用，自动磨砂降级）；
 * - API < 31 → 无系统模糊，库内部静默跳过效果，仅剩半透明基底；
 * - API 33+ → vibrancy + blur + lens（完整折射）。
 *
 * 玻璃只允许出现在悬浮层（底栏等）；内容区保持纯色，由主题 token 控制。
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(QuewanTheme.shapes.extraLarge),
    /** 玻璃采样源；传 null 或开关关闭时自动走降级路径。 */
    backdrop: Backdrop? = null,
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
                            blur(4.dp.toPx())
                        }
                        // lens 依赖 RuntimeShader，仅 Android 13+ 生效
                        if (Build.VERSION.SDK_INT >= 33) {
                            lens(
                                refractionHeight = 16.dp.toPx(),
                                refractionAmount = 32.dp.toPx(),
                            )
                        }
                    },
                    // 可读性半透明基底：浅色下压白、深色下压暗
                    onDrawSurface = { drawRect(surfaceTint.value) },
                ),
        ) { content() }
    } else {
        // 降级：半透明实色面板，视觉层级与玻璃版接近但不做模糊/折射
        Box(
            modifier
                .clip(shape)
                .background(colors.surfaceContainer.copy(alpha = 0.92f)),
        ) { content() }
    }
}
