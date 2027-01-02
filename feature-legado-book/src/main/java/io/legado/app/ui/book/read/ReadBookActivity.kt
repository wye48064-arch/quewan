// S2 Step 1B 路线 B（精简阅读器）薄胶水 Activity —— 全 1B 唯一新写的胶水文件。
// legado-new 的 ReadBookActivity 1808 行会拖进 ReadMenu/SearchMenu/config 弹窗/TTS/换源/搜索/书签/漫画；
// 这里只做三件事：① 最简 FrameLayout 放 ReadView；② 照 BaseReadBookActivity + ReadBookViewModel.initBook
// 契约初始化 ReadBook（本地书：读库→建目录→loadContent）；③ 实现 ReadView.CallBack / ReadBook.CallBack 必需回调
// （菜单/朗读/搜索/书签/换源留空标 TODO(1B)）。翻页/排版/分页/章节加载全在照搬的 page/** 与 ReadBook.kt。
package io.legado.app.ui.book.read

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookProgress
import io.legado.app.databinding.ActivityBookReadBinding
import io.legado.app.help.book.isLocalModified
import io.legado.app.help.book.update
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.model.ReadBook
import io.legado.app.model.localBook.LocalBook
import io.legado.app.ui.book.read.page.ContentTextView
import io.legado.app.ui.book.read.page.ReadView
import io.legado.app.ui.book.toc.TocActivityResult
import io.legado.app.utils.setLightStatusBar
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReadBookActivity : BaseActivity<ActivityBookReadBinding>(imageBg = false),
    ReadView.CallBack, ReadBook.CallBack, ContentTextView.CallBack {

    override val binding: ActivityBookReadBinding by viewBinding(ActivityBookReadBinding::inflate)
    private val handler = Handler(Looper.getMainLooper())
    private var initFinish = false
    // 照 legado：目录页回传 index/chapterPos → ReadBook.openChapter 跳章
    private val tocActivity = registerForActivityResult(TocActivityResult()) { r ->
        r?.let { ReadBook.openChapter(it[0] as Int, it[1] as Int) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ReadBook.msg = null
        super.onCreate(savedInstanceState)
    }

    // BaseActivity 里 onActivityCreated 是 abstract（无 super 实现），故不调 super
    override fun onActivityCreated(savedInstanceState: Bundle?) {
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
                    "idx=${book.durChapterIndex} pos=${book.durChapterPos}")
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
        } else if (isSameBook) ReadBook.loadOrUpContent() else ReadBook.loadContent(resetPageOffset = true)
    }

    private fun Book.isLocalModifiedSafe() = runCatching { isLocalModified() }.getOrDefault(false)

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

    /** ReadBook 的回调可能来自 IO 协程，legado 原版用 lifecycleScope.launch / runOnUiThread 切主线程 */
    private fun ui(block: () -> Unit) {
        handler.post(block)
    }

    private fun keepScreenOn(on: Boolean) {
        val isScreenOn =
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
        if (on == isScreenOn) return
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // ===== ReadView.CallBack =====
    override val isInitFinish: Boolean get() = initFinish

    // 1B 无 ReadMenu：把 legado 的「中区点击 = 打开菜单」落到菜单里当前唯一可用的入口——目录。
    // 触发点：ReadView.onSingleTapUp 的中区九宫格 → click(AppConfig.clickActionMC)，默认值 0 即 showActionMenu()。
    override fun showActionMenu() = openChapterList()

    // TODO(1B): 选字菜单（TextActionMenu）未搬，1B 不做划词
    override fun showTextActionMenu() = binding.readView.cancelSelect()

    // 1B：阅读时恒常亮（legado 原版按 keepLight 偏好做息屏计时）
    override fun screenOffTimerStart() = keepScreenOn(true)

    override fun autoPageStop() = binding.readView.autoPager.stop()
    override fun openChapterList() {
        tocActivity.launch(ReadBook.book?.bookUrl ?: "")
    }

    override fun addBookmark() = Unit // TODO(1B): 书签（Bookmark 表 + BookmarkDialog）未搬
    override fun changeReplaceRuleState() = Unit // TODO(1B): 替换净化开关（ReadMenu）未搬
    override fun openSearchActivity(searchWord: String?) = Unit // TODO(1B): 全文搜索未搬
    override fun sureNewProgress(progress: BookProgress) = Unit // TODO(1B): WebDav 同步进度未搬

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
            flag = flag or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        }
        if (ReadBookConfig.hideStatusBar) flag = flag or View.SYSTEM_UI_FLAG_FULLSCREEN
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = flag
        setLightStatusBar(ReadBookConfig.durConfig.curStatusIconDark())
    }

    // ===== ReadBook.CallBack =====
    override fun upMenuView() = Unit // TODO(1B): 菜单未搬

    override fun loadChapterList(book: Book) {
        ReadBook.upMsg("正在更新目录")
        Coroutine.async {
            val chapters = LocalBook.getChapterList(book)
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.bookChapterDao.insert(*chapters.toTypedArray())
            appDb.bookDao.update(book)
            ReadBook.onChapterListUpdated(book)
        }.onError { ReadBook.upMsg("LoadTocError:${it.localizedMessage}") }
    }

    override fun upContent(relativePosition: Int, resetPageOffset: Boolean, success: (() -> Unit)?) {
        ui {
            binding.readView.upContent(relativePosition, resetPageOffset)
            success?.invoke()
        }
    }


    override suspend fun upContentAwait(relativePosition: Int, resetPageOffset: Boolean, success: (() -> Unit)?) {
        withContext(Dispatchers.Main.immediate) {
            binding.readView.upContent(relativePosition, resetPageOffset)
            success?.invoke()
        }
    }

    override fun upPageAnim(upRecorder: Boolean) = ui { binding.readView.upPageAnim(upRecorder) }
    override fun pageChanged() = ui { binding.readView.onPageChange() }

    override fun contentLoadFinish() {
        Log.i(TAG, "CONTENT_LOAD_FINISH chapter=${ReadBook.durChapterIndex} pos=${ReadBook.durChapterPos}")
    }

    override fun notifyBookChanged() = Unit // TODO(1B): 换源/删除书籍后的处理，1B 无换源
    override fun cancelSelect() = ui { binding.readView.cancelSelect() }

    // ===== ContentTextView.CallBack（正文视图的尺寸/翻页状态取自 ReadView；选字相关 1B 留空）=====
    override val headerHeight: Int get() = binding.readView.curPage.headerHeight
    override val imgBgPaddingStart: Int get() = binding.readView.curPage.imgBgPaddingStart
    override val pageFactory get() = binding.readView.pageFactory
    override val pageDelegate get() = binding.readView.pageDelegate
    override val isScroll: Boolean get() = binding.readView.isScroll
    override var isSelectingSearchResult: Boolean = false
    override fun onLongScreenshotTouchEvent(event: MotionEvent): Boolean =
        binding.readView.onTouchEvent(event)
    // TODO(1B): 选字手柄（cursor_left/right + TextActionMenu）未搬，选字/长按图片/点击图片回调均留空
    override fun upSelectedStart(x: Float, y: Float, top: Float) = Unit
    override fun upSelectedEnd(x: Float, y: Float) = Unit
    override fun onCancelSelect() = binding.readView.cancelSelect()
    override fun onImageLongPress(x: Float, y: Float, src: String) = Unit
    override fun clickImg(src: String) = Unit

    companion object {
        const val TAG = "LegadoRead1B"
    }
}
