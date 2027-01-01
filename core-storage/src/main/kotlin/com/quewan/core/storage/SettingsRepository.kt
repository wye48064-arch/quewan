package com.quewan.core.storage

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.quewanDataStore by preferencesDataStore(name = "quewan_settings")

/**
 * 设置仓库（S1 仅持有"液态玻璃开关"布尔值）。
 *
 * S1 为空壳定位：不做 DI，由 app 壳手动构造单例并传入。
 * S2 扩展项（阅读偏好 / 播放进度 / 主题模式等）都在此类追加。
 */
class SettingsRepository(private val context: Context) {

    /** 液态玻璃开关持久值（默认开启）。 */
    val glassEnabledFlow: Flow<Boolean> =
        context.quewanDataStore.data.map { prefs -> prefs[KEY_GLASS_ENABLED] ?: true }

    suspend fun setGlassEnabled(enabled: Boolean) {
        context.quewanDataStore.edit { prefs -> prefs[KEY_GLASS_ENABLED] = enabled }
    }

    private companion object {
        val KEY_GLASS_ENABLED = booleanPreferencesKey("glass_enabled")
    }
}
