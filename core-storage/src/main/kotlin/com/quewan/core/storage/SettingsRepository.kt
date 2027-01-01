package com.quewan.core.storage

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.quewanDataStore by preferencesDataStore(name = "quewan_settings")

/**
 * 设置仓库（S1 持有"液态玻璃开关"布尔值 + "玻璃引擎"字符串）。
 *
 * S1 为空壳定位：不做 DI，由 app 壳手动构造单例并传入。
 * S2 扩展项（阅读偏好 / 播放进度 / 主题模式等）都在此类追加。
 *
 * 玻璃引擎值约定（字面量由 app 层枚举定义，此处只做透明存储）：
 * - "glasmio" = Glasmio 正式方案（默认；仅 API 31+ 生效，app 层负责低版本回落）；
 * - "backdrop" = Kyant Backdrop 自研玻璃（低版本回退 / 对比用）。
 */
class SettingsRepository(private val context: Context) {

    /** 液态玻璃开关持久值（默认开启）。 */
    val glassEnabledFlow: Flow<Boolean> =
        context.quewanDataStore.data.map { prefs -> prefs[KEY_GLASS_ENABLED] ?: true }

    suspend fun setGlassEnabled(enabled: Boolean) {
        context.quewanDataStore.edit { prefs -> prefs[KEY_GLASS_ENABLED] = enabled }
    }

    /** 玻璃引擎持久值（默认 glasmio；低版本由 app 层按 API 回落 backdrop）。 */
    val glassEngineFlow: Flow<String> =
        context.quewanDataStore.data.map { prefs -> prefs[KEY_GLASS_ENGINE] ?: ENGINE_GLASMIO }

    suspend fun setGlassEngine(engine: String) {
        context.quewanDataStore.edit { prefs -> prefs[KEY_GLASS_ENGINE] = engine }
    }

    // companion 公开：引擎存储值字面量需被 app 层 GlassEngine 枚举引用
    companion object {
        internal val KEY_GLASS_ENABLED = booleanPreferencesKey("glass_enabled")
        internal val KEY_GLASS_ENGINE = stringPreferencesKey("glass_engine")

        /** 引擎存储值字面量（与 app 层 GlassEngine 枚举保持一致）。 */
        const val ENGINE_BACKDROP = "backdrop"
        const val ENGINE_GLASMIO = "glasmio"
    }
}
