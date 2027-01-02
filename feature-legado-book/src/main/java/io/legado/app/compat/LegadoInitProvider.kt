package io.legado.app.compat

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import io.legado.app.BuildConfig
import io.legado.app.data.AppDatabase
import io.legado.app.data.appDb
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.model.localBook.LocalBook
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt
import splitties.init.appCtx
import splitties.init.injectAsAppCtx
import java.io.File

/**
 * S2 Step 1 数据层初始化入口（feature 自带，不改 app 壳）。
 *
 * `onCreate()`：
 * 1. 把 Application context 交给 Splitties（appCtx，供 `appDb` 的 Room.databaseBuilder 使用）；
 * 2. 主线程 post 出去，在后台线程预热 `appDb`，触发建库 + 建表 + book_groups 初始数据；
 * 3. 建库成功后，debug 变体再跑一遍「本地书解析自检」（1A-2 验收用，release 不跑）：
 *    样本书（txt/epub）→ `LocalBook.importFile` → `LocalBook.getChapterList` → 章节入库，
 *    打 `PARSE_OK / PARSE_FAIL / PARSE_SUMMARY`。
 *
 * 失败只打日志，不抛异常（不拖垮 app 壳）。日志 tag=LegadoStep1：
 * 建库 `DB_OK tables=<表数> groups=<book_groups 行数>` / `DB_FAIL`。
 */
class LegadoInitProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        val ctx: Context = context?.applicationContext ?: return false
        try {
            ctx.injectAsAppCtx()
        } catch (t: Throwable) {
            Log.e(TAG, "APPCTX_FAIL", t)
        }
        try {
            initReaderTheme(ctx)
        } catch (t: Throwable) {
            Log.e(TAG, "THEME_INIT_FAIL", t)
        }
        Handler(Looper.getMainLooper()).post {
            Thread { warmUp() }.start()
        }
        return true
    }

    /**
     * S2 Step 1B：阅读器主题最小品牌统一（主理人裁决 3）。
     * legado 原本在 App.onCreate 里做 ThemeConfig.applyDayNightInit；本项目不搬 App.kt，
     * 故在 provider 里做一次：首次把 cAccent/cNAccent 预置成品牌色 #0A84FF，再按主题写 ThemeStore。
     */
    private fun initReaderTheme(ctx: Context) {
        if (!ctx.getPrefBoolean(KEY_ACCENT_INITED, false)) {
            ctx.putPrefInt(PreferKey.cAccent, BRAND_ACCENT)
            ctx.putPrefInt(PreferKey.cNAccent, BRAND_ACCENT)
            ctx.putPrefBoolean(KEY_ACCENT_INITED, true)
        }
        ThemeConfig.applyDayNightInit(ctx)
    }

    private fun warmUp() {
        try {
            val db = appDb
            val tables = db.openHelper.readableDatabase
                .query("SELECT count(*) FROM sqlite_master WHERE type='table'")
                .use { cursor ->
                    if (cursor.moveToFirst()) cursor.getInt(0) else -1
                }
            val groups = db.bookGroupDao.all.size
            Log.i(TAG, "DB_OK tables=$tables groups=$groups")
            if (BuildConfig.DEBUG) {
                parseSelfCheck(db)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "DB_FAIL", t)
        }
    }

    // ------------------------------------------------------------------ 1A-2 自检（debug only）

    private fun parseSelfCheck(db: AppDatabase) {
        try {
            val ctx: Context = appCtx
            val bookDir = File(ctx.filesDir, "legado_book").apply { mkdirs() }
            if (AppConfig.defaultBookTreeUri.isNullOrBlank()) {
                AppConfig.defaultBookTreeUri = Uri.fromFile(bookDir).toString()
            }
            collectSamples(ctx, bookDir).forEach { file ->
                try {
                    // 1B 起自检必须是「非破坏性」的：LocalBook.importFile 对已存在的书会 delByBook + 重置
                    // latestChapterTime（触发 isLocalModified），而自检与阅读器同在启动期跑，会把刚打开的书
                    // 的目录清空（实测：阅读页停在「正在加载目录」、页脚 1/0）。故已入库的书只解析、不动库。
                    val uri = Uri.fromFile(file)
                    val existed = db.bookDao.getBook(uri.toString())
                    val book = existed ?: LocalBook.importFile(uri)
                    val chapters = LocalBook.getChapterList(book)
                    // legado 由界面层负责章节入库；自检只在「书是新的」或「目录为空」时落库
                    if (existed == null || db.bookChapterDao.getChapterCount(book.bookUrl) == 0) {
                        db.bookChapterDao.delByBook(book.bookUrl)
                        db.bookChapterDao.insert(*chapters.toTypedArray())
                        book.save()
                    }
                    Log.i(
                        TAG,
                        "PARSE_OK name=${book.name} type=${book.type} chapters=${chapters.size} " +
                                "first=${chapters.firstOrNull()?.title} charset=${book.charset} " +
                                "tocRule=${book.tocUrl.take(28)} rules=${db.txtTocRuleDao.count} " +
                                // 1B：带出 bookUrl，供 am start -n ...ReadBookActivity --es bookUrl <url> 自检
                                "bookUrl=${book.bookUrl}"
                    )
                } catch (t: Throwable) {
                    Log.e(TAG, "PARSE_FAIL file=${file.name}", t)
                }
            }
            val books = db.bookDao.allBookCount
            val chapterCount = countOf(db, "select count(*) from chapters")
            Log.i(TAG, "PARSE_SUMMARY books=$books chapters=$chapterCount")
        } catch (t: Throwable) {
            Log.e(TAG, "PARSE_FAIL file=<selfcheck>", t)
        }
    }

    /**
     * 样本书来源：
     * 1. app 私有目录 `files/bookshelf/files/`（S2-1 导入残留）里的 txt/epub，复制到 `files/legado_book/`；
     * 2. 再额外生成一份「5 章 × 约 2KB」的自检样章 txt（短文件会命中 legado 的 10KB 兜底分章，
     *    需要足够篇幅才能选中默认 TxtTocRule 规则，故按真实书的体量造）。
     */
    private fun collectSamples(ctx: Context, bookDir: File): List<File> {
        val result = mutableListOf<File>()
        val srcDir = File(ctx.filesDir, "bookshelf/files")
        val pool = srcDir.listFiles { f ->
            f.isFile && (f.name.endsWith(".txt", true) || f.name.endsWith(".epub", true))
        }?.sortedBy { it.name }.orEmpty()
        pool.forEach { src ->
            val target = File(bookDir, src.name)
            if (!target.exists() || target.length() != src.length()) {
                runCatching { src.copyTo(target, overwrite = true) }
                    .onFailure { Log.e(TAG, "PARSE_FAIL file=${src.name}", it) }
            }
            if (target.exists()) result.add(target)
        }
        val fallback = File(bookDir, "legado_selfcheck_样章.txt")
        if (!fallback.exists()) {
            val filler = "　　这是 1A-2 自检样章的正文段落，用来把每章撑到 1.5KB 以上（legado 目录规则要求章间距 >1000 字符才算有效命中），以便命中默认 TXT 目录规则。\n"
            fallback.writeText(
                buildString {
                    listOf("第一章 初入江湖", "第二章 风起云涌", "第三章 旧事重提", "第四章 长夜将尽", "第五章 归途").forEach { title ->
                        append(title).append("\n")
                        repeat(32) { append(filler) }
                        append("\n")
                    }
                },
                Charsets.UTF_8
            )
        }
        if (fallback.exists() && result.none { it.name == fallback.name }) result.add(fallback)
        if (result.isEmpty()) Log.e(TAG, "PARSE_FAIL file=<no sample>")
        return result
    }

    private fun countOf(db: AppDatabase, sql: String): Int {
        return db.openHelper.readableDatabase.query(sql).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else -1
        }
    }

    // ------------------------------------------------------------------

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        const val TAG = "LegadoStep1"
        private const val KEY_ACCENT_INITED = "s2_1b_accent_inited"

        /** 品牌蓝 #0A84FF（与应用壳/书库 UI 规范一致） */
        private const val BRAND_ACCENT = 0xFF0A84FF.toInt()
    }
}
