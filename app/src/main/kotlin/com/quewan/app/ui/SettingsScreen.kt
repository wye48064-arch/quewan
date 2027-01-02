package com.quewan.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quewan.app.GlassEngine
import com.quewan.core.storage.SettingsRepository
import com.quewan.core.ui.glass.GlassSwitch
import com.quewan.core.ui.theme.QuewanTheme
import kotlinx.coroutines.launch

/**
 * 设置页（S2.3）：外观（液态玻璃开关 / 玻璃引擎 —— 持久化与即时生效逻辑沿用 S1 未改）
 * + 书库设置入口（→ RouteKey.BOOK_SETTINGS）+ 关于。
 */
@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
    onOpenBookSettings: () -> Unit = {},
) {
    val colors = QuewanTheme.colors
    val scope = rememberCoroutineScope()
    val glassEnabled = GlassSwitch.isEnabled
    // 引擎持久值：流驱动，写入后本页与整树同步重组；initial 与仓库默认值一致（GLASMIO）
    val storedEngine by settingsRepository.glassEngineFlow
        .collectAsState(initial = GlassEngine.GLASMIO.stored)
    val currentEngine = GlassEngine.fromStored(storedEngine)

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = "设置",
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            // ---------------- 外观 ----------------
            SettingsSectionTitle("外观")
            SettingsCard {
                // 液态玻璃开关
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "液态玻璃效果",
                            style = TextStyle(fontSize = 16.sp),
                            color = colors.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "关闭后底栏等悬浮层退化为实色面板（1dp 描边，不做模糊占位）",
                            style = TextStyle(fontSize = 12.sp),
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = glassEnabled,
                        onCheckedChange = { enabled ->
                            GlassSwitch.update(enabled)
                            scope.launch { settingsRepository.setGlassEnabled(enabled) }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                    )
                }

                HorizontalDivider(color = colors.divider)

                // 玻璃引擎选择
                Text(
                    text = "玻璃引擎",
                    style = TextStyle(fontSize = 16.sp),
                    color = colors.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
                GlassEngine.entries.forEach { engine ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = engine == currentEngine,
                                role = Role.RadioButton,
                                onClick = {
                                    if (engine != currentEngine) {
                                        scope.launch { settingsRepository.setGlassEngine(engine.stored) }
                                    }
                                },
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = engine == currentEngine,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = colors.accent),
                        )
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(
                                text = engine.displayName,
                                style = TextStyle(fontSize = 15.sp),
                                color = colors.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = engine.description,
                                style = TextStyle(fontSize = 12.sp),
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // ---------------- 书库 ----------------
            SettingsSectionTitle("书库")
            SettingsCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenBookSettings)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                    ) {
                        Text(
                            text = "书库设置",
                            style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                            color = colors.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "目录规则 · 替换 · 备份 · 书签 · 阅读记录",
                            style = TextStyle(fontSize = 12.sp),
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                    )
                }
            }

            // ---------------- 关于 ----------------
            SettingsSectionTitle("关于")
            SettingsCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "版本",
                        style = TextStyle(fontSize = 15.sp),
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "quewan v0.1.0 · S2 书库",
                        style = TextStyle(fontSize = 13.sp),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    val colors = QuewanTheme.colors
    Text(
        text = text,
        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val colors = QuewanTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface),
    ) {
        Column(verticalArrangement = Arrangement.Center) { content() }
    }
}
