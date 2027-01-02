// S2 Step 1B 路线 B（精简阅读器）的薄胶水 Activity —— 全 1B **唯一新写**的文件。
// 为什么新写：legado-new 的 ReadBookActivity 有 1808 行，会拖进 ReadMenu/SearchMenu/config 弹窗/TTS/换源/搜索/书签/漫画。
// 本文件只做三件事：① 最简 FrameLayout 里放 ReadView；② 照 BaseReadBookActivity + ReadBookViewModel.initBook
// 的真契约初始化 ReadBook（本地书：读库 → 建目录 → loadContent）；③ 实现 ReadView.CallBack 与 ReadBook.CallBack
// 的必需回调，菜单/朗读/搜索/书签/换源一律留空并标 TODO(1B)。
// 翻页/排版/分页/章节加载逻辑全在照搬的 ui/book/read/page/** 与 model/ReadBook.kt 中，本文件不参与。
package io.legado.app.ui.book.read

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookProgress
import io.legado.app.databinding.ActivityBookReadBinding
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.book.isLocalModified
import io.legado.app.help.book.update
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.model.ReadBook
import io.legado.app.model.localBook.LocalBook
import io.legado.app.ui.book.read.page.ReadView
import io.legado.app.ui.book.toc.TocActivity
import io.legado.app.utils.setLightStatusBar
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReadBookActivity : BaseActivity<ActivityBookReadBinding>(imageBg = false),
    ReadView.CallBack, ReadBook.CallBack {

    override val binding: ActivityBookReadBinding by viewBinding(ActivityBookReadBinding::inflate)
    private val handler = Handler(Looper.getMainLooper())
    private var initFinish = false

    override fun onCreate(savedInstanceState: Bundle?) {
        ReadBook.msg = null
        super.onCreate(savedInstanceState)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        // BaseActivity 里 onActivityCreated 是 abstract（无 super 实现），故不调 super
        window.setBackgroundDrawable(null)
        ReadBook.register(this)
        keepScreenOn(true)
        handler.post { initBook() }
    }

    private fun initBook() {
        val bookUrl = intent.getStringExtra("bookUrl")
        runCatching {
            val book = if (bookUrl.isNullOrEmpty()) appDb.bookDao.lastReadBook
            else appDb.bookDao.getBook(bookUrl)
            if (book == null) {
                ReadBook.upMsg("未找到书籍")
                Log.e(TAG, "BOOK_NOT_FOUND bookUrl=$bookUrl")
                return
            }
            Log.i(TAG, "OPEN_BOOK name=${book.name} bookUrl=${book.bookUrl} " +
                    "chapterIndex=${book.durChapterIndex} chapterPos=${book.durChapterPos}")
            initBookData(book)
        }.onFailure {
            ReadBook.upMsg("初始化失败:${it.localizedMessage}")
            Log.e(TAG, "INIT_FAIL", it)
        }
    }

    /** 照 ReadBookViewModel.initBook 的本地书分支（在线书源分支 1B 不做） */
    private fun initBookData(book: Book) {
        val isSameBook = ReadBook.book?.bookUrl == book.bookUrl
        if (isSameBook) ReadBook.upData(book) else ReadBook.resetData(book)
        initFinish = true
        if (ReadBook.chapterSize == 0 || book.isLocalModifiedSafe()) {
            ReadBook.upMsg("正在加载目录")
            Coroutine.async {
                val chapters = LocalBook.getChapterList(book)
                appDb.bookChapterDao.delByBook(book.bookUrl)
                appDb.bookChapterDao.insert(*chapters.toTypedArray())
                appDb.bookDao.update(book)
                book.update()
                ReadBook.onChapterListUpdated(book)
            }.onError {
                ReadBook.upMsg("LoadTocError:${it.localizedMessage}")
                Log.e(TAG, "LOAD_TOC_FAIL", it)
            }
        } else if (isSameBook) {
            ReadBook.loadOrUpContent()
        } else {
            ReadBook.loadContent(resetPageOffset = true)
        }
    }

    private fun Book.isLocalModifiedSafe(): Boolean = runCatching { isLocalModified() }.getOrDefault(false)

    override fun onResume() {
        super.onResume()
        ReadBook.readStartTime = System.currentTimeMillis()
        upSystemUiVisibility()
    }

    override fun onPause() {
        super.onPause()
        ReadBook.saveRead()
        Log.i(TAG, "PROGRESS book=${ReadBook.book?.bookUrl} " +
                "chapter=${ReadBook.durChapterIndex} pos=${ReadBook.durChapterPos}")
    }

    override fun onDestroy() {
        super.onDestroy()
        binding.readView.onDestroy()
        ReadBook.unregister(this)
        handler.removeCallbacksAndMessages(null)
    }

    private fun keepScreenOn(on: Boolean) {
        val isScreenOn =
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
        if (on == isScreenOn) return
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // ===================== ReadView.CallBack =====================

    override val isInitFinish: Boolean get() = initFinish

    override fun showActionMenu() {
        // TODO(1B): ReadMenu 菜单（进度条/字号/背景/朗读/换源…）未搬，1B 点击中区无响应
    }

    override fun showTextActionMenu() {
        // TODO(1B): 选字菜单（TextActionMenu）未搬，1B 不做划词
        binding.readView.cancelSelect()
    }

    override fun screenOffTimerStart() {
        // 1B：阅读时恒常亮（legado 原版按 keepLight 偏好做息屏计时）
        keepScreenOn(true)
    }

    override fun autoPageStop() {
        binding.readView.autoPager.stop()
    }

    override fun openChapterList() {
        startActivity(
            Intent(this, TocActivity::class.java)
                .putExtra("bookUrl", ReadBook.book?.bookUrl)
        )
    }

    override fun addBookmark() { // TODO(1B): 书签（Bookmark 表 + BookmarkDialog）未搬
    }

    override fun changeReplaceRuleState() { // TODO(1B): 替换净化开关（ReadMenu.upReplaceRuleState）未搬
    }

    override fun openSearchActivity(searchWord: String?) { // TODO(1B): 全文搜索（SearchContentActivity）未搬
    }

    /** 照 BaseReadBookActivity.upSystemUiVisibility(isInMultiWindow, toolBarHide = true) 的最小等价实现 */
    override fun upSystemUiVisibility() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.run {
                if (ReadBookConfig.hideNavigationBar) hide(WindowInsets.Type.navigationBars())
                else show(WindowInsets.Type.navigationBars())
                if (ReadBookConfig.hideStatusBar) hide(WindowInsets.Type.statusBars())
                else show(WindowInsets.Type.statusBars())
            }
        }
        @Suppress("DEPRECATION")
        var flag = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_IMMERSIVE
        if (!isInMultiWindow) flag = flag or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        if (ReadBookConfig.hideNavigationBar) {
            flag = flag or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            flag = flag or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        }
        if (ReadBookConfig.hideStatusBar) flag = flag or View.SYSTEM_UI_FLAG_FULLSCREEN
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = flag
        setLightStatusBar(ReadBookConfig.durConfig.curStatusIconDark())
    }

    override fun sureNewProgress(progress: BookProgress) {
        // 同时满足 ReadView.CallBack 与 ReadBook.CallBack 的 sureNewProgress
        // TODO(1B): WebDav 同步进度回写确认（AppWebDav 未搬）
    }

    // ===================== ReadBook.CallBack =====================

    override fun upMenuView() { // TODO(1B): 菜单未搬
    }

    override fun loadChapterList(book: Book) {
        ReadBook.upMsg("正在更新目录")
        Coroutine.async {
            val chapters = LocalBook.getChapterList(book)
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.bookChapterDao.insert(*chapters.toTypedArray())
            appDb.bookDao.update(book)
            ReadBook.onChapterListUpdated(book)
        }.onError {
            ReadBook.upMsg("LoadTocError:${it.localizedMessage}")
        }
    }

    override fun upContent(relativePosition: Int, resetPageOffset: Boolean, success: (() -> Unit)?) {
        binding.readView.upContent(relativePosition, resetPageOffset)
        success?.invoke()
    }

    override suspend fun upContentAwait(
        relativePosition: Int,
        resetPageOffset: Boolean,
        success: (() -> Unit)?
    ) {
        withContext(Dispatchers.Main.immediate) {
            binding.readView.upContent(relativePosition, resetPageOffset)
            success?.invoke()
        }
    }

    override fun upPageAnim(upRecorder: Boolean) {
        binding.readView.upPageAnim(upRecorder)
    }

    override fun pageChanged() {
        binding.readView.onPageChange()
    }

    override fun contentLoadFinish() {
        Log.i(TAG, "CONTENT_LOAD_FINISH chapter=${ReadBook.durChapterIndex} " +
                "pos=${ReadBook.durChapterPos}")
    }

    override fun notifyBookChanged() { // TODO(1B): 换源/删除书籍后的处理，1B 无换源
    }

    override fun cancelSelect() {
        binding.readView.cancelSelect()
    }

    companion object {
        const val TAG = "LegadoRead1B"
    }
}
