package com.quewan.core.ui.component

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 页面滚动总线（S2）：登记当前可见页面的纵向滚动状态，
 * 供 Glasmio 底栏滚动收缩（rememberGlasmioNavigationScrollState）绑定。
 *
 * 约定：
 * - 可滚动页进入组合时登记自己的 ScrollState（DisposableEffect），
 *   退出时**仅当登记的仍是自己**才清空——NavHost 交叉过渡期新旧页短暂共存，
 *   避免旧页 onDispose 误清掉新页的登记；
 * - 仅 core-ui 内部写入（internal set），app 层只读；
 * - null = 当前页不可滚动（底栏不响应滚动收缩，收缩态由滚动状态机自行回落）。
 */
object PageScrollBus {

    /** 当前可见页的滚动状态；null 表示当前页无可滚动容器。 */
    var scrollState: ScrollableState? by mutableStateOf(null)
        internal set

    /** feature 页登记自己的滚动状态（页面进入组合时调用，配合 [detach] 在退出时清理）。 */
    fun attach(state: ScrollableState) {
        scrollState = state
    }

    /** 注销：仅当登记的仍是 [state] 自己才清空（防 NavHost 交叉过渡期旧页误清新页）。 */
    fun detach(state: ScrollableState) {
        if (scrollState === state) {
            scrollState = null
        }
    }
}
