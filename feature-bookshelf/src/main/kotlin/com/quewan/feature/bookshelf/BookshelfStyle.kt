package com.quewan.feature.bookshelf

import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/**
 * 书库封面视觉样式（S2-2 提取）：书架网格与书籍详情页共用，
 * 保证同一本书在两处的封面渐变 / 墨色一致。
 */

/** 封面渐变配色（低饱和彩色 → 底栏玻璃可折射出颜色；墨色保证封面字可读）。 */
internal data class CoverPalette(val gradient: List<Color>, val ink: Color)

internal val coverPalettes = listOf(
    CoverPalette(listOf(Color(0xFFB9CCE8), Color(0xFFDCE7F5)), Color(0xFF23364D)),
    CoverPalette(listOf(Color(0xFFD5C3E9), Color(0xFFEFE1F0)), Color(0xFF3F2D55)),
    CoverPalette(listOf(Color(0xFFBFDCCF), Color(0xFFE4F1EA)), Color(0xFF214438)),
    CoverPalette(listOf(Color(0xFFF0D3B2), Color(0xFFF8E9D6)), Color(0xFF5A3A1A)),
    CoverPalette(listOf(Color(0xFFF2C6C6), Color(0xFFF9E3E3)), Color(0xFF5C2626)),
    CoverPalette(listOf(Color(0xFFC3D3EE), Color(0xFFE6ECF9)), Color(0xFF22375E)),
)

internal fun coverPalette(seed: String): CoverPalette =
    coverPalettes[abs(seed.hashCode()) % coverPalettes.size]
