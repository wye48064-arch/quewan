package com.quewan.core.ui.glass

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 液态玻璃全局开关（内存态，Compose state 驱动）。
 *
 * - S1：设置页占位项直接切换本开关，GlassSurface 即时响应；
 * - 持久化由 core-storage 的 SettingsRepository 负责，
 *   app 壳在启动时从 DataStore 回灌本开关的值。
 */
object GlassSwitch {

    /** true = 玻璃生效；false = 全部玻璃表面退化为半透明实色面板。 */
    var isEnabled: Boolean by mutableStateOf(true)
        private set

    fun update(enabled: Boolean) {
        isEnabled = enabled
    }
}
