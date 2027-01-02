package com.quewan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import com.quewan.core.storage.SettingsRepository
import com.quewan.core.ui.glass.GlassSwitch
import com.quewan.core.ui.theme.QuewanTheme

/**
 * S1 单 Activity 壳：全部页面走 Compose Navigation，无二级 Activity。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // S1 不做 DI：app 壳手动构造单例容器并向下传递
        val settingsRepository = SettingsRepository(applicationContext)
        setContent {
            QuewanTheme {
                // S2.3 修复：用户误触「液态玻璃效果」开关后闪退且无法进入 —— 现已删除开关/引擎切换，
                // 启动一律强制默认（玻璃开 + Glasmio；API<31 仍自动回落 Backdrop），
                // 并把 DataStore 里可能残留的旧持久值重置为默认，保证升级安装可直接进入。
                LaunchedEffect(Unit) {
                    GlassSwitch.update(true)
                    runCatching {
                        settingsRepository.setGlassEnabled(true)
                        settingsRepository.setGlassEngine(SettingsRepository.ENGINE_GLASMIO)
                    }
                }
                QuewanAppRoot()
            }
        }
    }
}
