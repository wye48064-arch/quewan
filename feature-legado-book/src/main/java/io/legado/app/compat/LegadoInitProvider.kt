package io.legado.app.compat

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import io.legado.app.data.appDb
import splitties.init.injectAsAppCtx

/**
 * S2 Step 1 数据层初始化入口（feature 自带，不改 app 壳）。
 *
 * 只在 `onCreate` 里做两件事：
 * 1. 把 Application context 交给 Splitties（appCtx，供 `appDb` 的 Room.databaseBuilder 使用）；
 * 2. 主线程 post 出去，在后台线程预热 `appDb`，触发建库 + 建表 + book_groups 初始数据。
 *
 * 失败只打日志，不抛异常（不拖垮 app 壳）。日志 tag=LegadoStep1：
 * 成功 `DB_OK tables=<sqlite_master 表数> groups=<book_groups 行数>`，失败 `DB_FAIL`。
 */
class LegadoInitProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        val ctx: Context = context?.applicationContext ?: return false
        try {
            ctx.injectAsAppCtx()
        } catch (t: Throwable) {
            Log.e(TAG, "APPCTX_FAIL", t)
        }
        Handler(Looper.getMainLooper()).post {
            Thread { warmUp() }.start()
        }
        return true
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
        } catch (t: Throwable) {
            Log.e(TAG, "DB_FAIL", t)
        }
    }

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
    }
}
