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
                // 启动时从 DataStore 回灌玻璃开关持久值（内存态开关见 core-ui.GlassSwitch）
                LaunchedEffect(Unit) {
                    settingsRepository.glassEnabledFlow.collect { persisted ->
                        GlassSwitch.update(persisted)
                    }
                }
                QuewanAppRoot(settingsRepository = settingsRepository)
            }
        }
    }
}
