// S2 Step 1C：书架视觉 token（只承载 UI 规范里 Theme.kt 未覆盖的新增项 + 无封面渐变调色板）
package io.legado.app.shelf

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/** 13sp 副文案色（UI 规范 §1.1 新增 token textSecondary：浅 4.72:1 / 深 7.0:1）。 */
internal val TextSecondaryLight = Color(0xFF6E6E78)
internal val TextSecondaryDark = Color(0xFF9C9CA6)

/** 空态图标 / ≥18sp 说明（textTertiary，浅深同值）。 */
internal val TextTertiary = Color(0xFF8A8A93)

/** 未读角标：底 #0A6FD8 + 白字（4.90:1）。 */
internal val BadgeBg = Color(0xFF0A6FD8)

/** 格式角标：浅＝白 78% + #1A1A1E；深＝黑 50% + #F2F2F6。 */
internal val ChipBgLight = Color(0xC7FFFFFF)
internal val ChipBgDark = Color(0x80000000)
internal val ChipTextLight = Color(0xFF1A1A1E)
internal val ChipTextDark = Color(0xFFF2F2F6)

/** 无封面渐变卡配色：渐变（顶→底）+ 首字水印墨色。 */
internal data class ShelfPalette(val gradient: List<Color>, val ink: Color)

private val LightPalettes = listOf(
    ShelfPalette(listOf(Color(0xFFB9CCE8), Color(0xFFDCE7F5)), Color(0xFF23364D)),
    ShelfPalette(listOf(Color(0xFFD5C3E9), Color(0xFFEFE1F0)), Color(0xFF3F2D55)),
    ShelfPalette(listOf(Color(0xFFBFDCCF), Color(0xFFE4F1EA)), Color(0xFF214438)),
    ShelfPalette(listOf(Color(0xFFF0D3B2), Color(0xFFF8E9D6)), Color(0xFF5A3A1A)),
    ShelfPalette(listOf(Color(0xFFF2C6C6), Color(0xFFF9E3E3)), Color(0xFF5C2626)),
    ShelfPalette(listOf(Color(0xFFC3D3EE), Color(0xFFE6ECF9)), Color(0xFF22375E)),
)

private val DarkPalettes = listOf(
    ShelfPalette(listOf(Color(0xFF35496B), Color(0xFF223047)), Color(0xFFD6E3F5)),
    ShelfPalette(listOf(Color(0xFF453A5E), Color(0xFF2A2340)), Color(0xFFE7DBF7)),
    ShelfPalette(listOf(Color(0xFF2E5547), Color(0xFF1E3730)), Color(0xFFD3F0E2)),
    ShelfPalette(listOf(Color(0xFF6B4A2B), Color(0xFF422D1C)), Color(0xFFF7E3CB)),
    ShelfPalette(listOf(Color(0xFF6B3636), Color(0xFF402323)), Color(0xFFF7DCDC)),
    ShelfPalette(listOf(Color(0xFF2F4570), Color(0xFF1F2D4A)), Color(0xFFDCE6F9)),
)

/** 同一本书（bookUrl）在浅/深下取同一索引 → 换主题色相不变。 */
internal fun shelfPalette(seed: String, dark: Boolean): ShelfPalette {
    val list = if (dark) DarkPalettes else LightPalettes
    return list[abs(seed.hashCode()) % list.size]
}

/** 空态渐变占位卡（3 张，底边贴屏底落在玻璃底栏下方 → 折射可见性验收点）。 */
internal val EmptyCardsLight = listOf(
    listOf(Color(0xFFB9CCE8), Color(0xFFDCE7F5)),
    listOf(Color(0xFFD5C3E9), Color(0xFFEFE1F0)),
    listOf(Color(0xFFBFDCCF), Color(0xFFE4F1EA)),
)

internal val EmptyCardsDark = listOf(
    listOf(Color(0xFF2B3A52), Color(0xFF1E2937)),
    listOf(Color(0xFF3B3050), Color(0xFF241E36)),
    listOf(Color(0xFF2A4238), Color(0xFF1D2E28)),
)
