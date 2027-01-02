// TODO(Step2+): 恒等桩。legado 原版 io.legado.app.utils.ChineseUtils 依赖
//  com.github.liuyueyi.quick-transfer（仅 jitpack 有），本项目不引 jitpack，
//  故按主理人裁决（S2 Step1 1B）写成恒等桩：s2t/t2s 原串返回（简体书无损，繁体书暂不转简）。
//  恢复方式：把 quick-transfer 加进 settings 的 repositories（jitpack）或换等价本地实现，
//  再把本文件 body 换回 legado-new 原版实现即可，调用点无需改动。
package io.legado.app.utils

object ChineseUtils {

    private var fixed = false

    fun s2t(content: String): String = content

    fun t2s(content: String): String {
        fixed = true
        return content
    }

    @Suppress("unused")
    fun isFixed(): Boolean = fixed
}
