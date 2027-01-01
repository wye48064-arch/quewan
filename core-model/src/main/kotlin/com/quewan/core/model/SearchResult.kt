package com.quewan.core.model

/**
 * 书影音统一搜索结果模型（S1 仅定义契约，暂未接入数据源）。
 *
 * 后续各 feature 的搜索数据源都归一到该模型，
 * app 壳的搜索页只面向 [SearchResult] 渲染，不感知具体来源。
 */
data class SearchResult(
    /** 来源内唯一 id，形如 "book:123"。 */
    val id: String,
    /** 结果所属类型（书/音/影）。 */
    val type: SearchResultType,
    /** 主标题。 */
    val title: String,
    /** 副标题（作者 / 歌手 / 年份等）。 */
    val subtitle: String,
    /** 点击后应跳转的目标路由（阅读/播放页由各 feature 自行注册）。 */
    val routeKey: String,
)

/** 统一搜索结果类型。 */
enum class SearchResultType {
    BOOK,
    AUDIO,
    VIDEO,
}
