package com.quewan.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quewan.core.storage.SettingsRepository
import com.quewan.core.ui.glass.GlassSwitch
import com.quewan.core.ui.theme.QuewanTheme
import kotlinx.coroutines.launch

/**
 * 设置页（S1 占位）。
 *
 * 仅含"液态玻璃效果"开关：先切内存态 GlassSwitch（即时生效），
 * 再异步写入 DataStore 持久化（下次启动由 MainActivity 回灌）。
 */
@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
) {
    val colors = QuewanTheme.colors
    val scope = rememberCoroutineScope()
    val glassEnabled = GlassSwitch.isEnabled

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
            Spacer(Modifier.height(0.dp))
            Text(
                text = "设置",
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
        }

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
                    text = "关闭后底栏等悬浮层退化为半透明实色面板",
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

        Spacer(Modifier.weight(1f))
        Text(
            text = "quewan v0.1.0 · S1 框架壳",
            style = TextStyle(fontSize = 12.sp),
            color = colors.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 24.dp),
        )
    }
}
