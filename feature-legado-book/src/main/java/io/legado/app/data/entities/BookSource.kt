// TODO(Step2+): 书源占位类型 —— legado-new 的 BookSource(314 行)/BaseSource(343 行) 依赖
//  okhttp/AnalyzeUrl/JsExtensions/CacheManager/crypto(RowUi/AES)/CookieStore 等联网面，
//  1B（路线 B 精简阅读器）只读本地书，ReadBook.bookSource 恒为 null，但 model/ImageProvider、
//  model/ReadBook 与 ui/book/read/page/** 的类型签名需要这个类型，故此处只保留最小占位。
//  Step2 搬入书源表（book_sources）+ DAO + 联网面时，整文件换回 legado-new 原版即可，调用点无需改动。
package io.legado.app.data.entities

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
class BookSource(
    var bookSourceUrl: String = "",
    var bookSourceName: String = ""
) : Parcelable
