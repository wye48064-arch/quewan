package io.legado.app.help

import io.legado.app.data.appDb
import io.legado.app.data.entities.TxtTocRule
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonArray
import splitties.init.appCtx
import java.io.File

/**
 * 1A-2 精简自 legado-new help/DefaultData.kt：
 * 只保留本地书解析需要的 txtTocRules / importDefaultTocRules。
 * TODO(1B): httpTTS / readConfigs / themeConfigs / rssSources / coverRule / dictRules /
 * keyboardAssists / upVersion 随对应表与配置类一起恢复。
 */
object DefaultData {

    val txtTocRules: List<TxtTocRule> by lazy {
        val json = String(
            appCtx.assets.open("defaultData${File.separator}txtTocRule.json")
                .readBytes()
        )
        GSON.fromJsonArray<TxtTocRule>(json).getOrNull() ?: emptyList()
    }

    fun importDefaultTocRules() {
        appDb.txtTocRuleDao.deleteDefault()
        appDb.txtTocRuleDao.insert(*txtTocRules.toTypedArray())
    }

}
