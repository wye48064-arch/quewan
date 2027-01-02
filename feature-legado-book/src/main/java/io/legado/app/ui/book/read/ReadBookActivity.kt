// S2 Step 1B/4 薄胶水 Activity —— legado-new 的 ReadBookActivity 有 1808 行（拖进 TTS/朗读/换源/全文搜索/
// 书签/漫画/书源等未搬功能），这里按 legado BaseReadBookActivity + ReadBookActivity 的真实契约做最小接线：
// ① 布局放 ReadView + ReadMenu；② 初始化 ReadBook（本地书：读库→建目录→loadContent）；
// ③ 实现 ReadView.CallBack / ReadBook.CallBack / ContentTextView.CallBack / ReadMenu.CallBack。
// 翻页/排版/分页/章节加载全在照搬的 page/** 与 ReadBook.kt；菜单与弹窗本身是照搬的 ReadMenu/ReadStyleDialog 等。
// 未搬能力（朗读/搜索/换源/书源/书签/替换净化/字体文件/背景取色/偏好页式更多设置）在回调里留空并标 TODO(Step2+)。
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
import androidx.activity.addCallback
import androidx.core.view.isVisible
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookProgress
import io.legado.app.databinding.ActivityBookReadBinding
import io.legado.app.help.book.isLocalModified
import io.legado.app.help.book.update
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.lib.dialogs.selector
import io.legado.app.model.ReadBook
import io.legado.app.model.localBook.LocalBook
import io.legado.app.ui.book.read.config.ClickActionConfigDialog
import io.legado.app.ui.book.read.config.PaddingConfigDialog
import io.legado.app.ui.book.read.config.ReadStyleDialog
import io.legado.app.ui.book.read.page.ContentTextView
import io.legado.app.ui.book.read.page.ReadView
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.ui.book.toc.TocActivityResult
import io.legado.app.utils.gone
import io.legado.app.utils.setLightStatusBar
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReadBookActivity : BaseActivity<ActivityBookReadBinding>(imageBg = false),
    ReadView.CallBack, ReadBook.CallBack, ContentTextView.CallBack, ReadMenu.CallBack {

    override val binding: ActivityBookReadBinding by viewBinding(ActivityBookReadBinding::inflate)
    private val handler = Handler(Looper.getMainLooper())
    private var initFinish = false
    // 照 legado BaseReadBookActivity：底部弹窗（界面/边距/点击区域…）打开时菜单态判定用
    var bottomDialog = 0
    private val menuLayoutIsVisible
        get() = bottomDialog > 0 || binding.readMenu.isVisible
    // 照 legado：目录页回传 index/chapterPos → ReadBook.openChapter 跳章
    private val tocActivity = registerForActivityResult(TocActivityResult()) { r ->
        r?.let { ReadBook.openChapter(it[0] as Int, it[1] as Int) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ReadBook.msg = null
        super.onCreate(savedInstanceState)
    }

    // BaseActivity 的 onActivityCreated 是 abstract（无 super 实现），故不调 super
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        window.setBackgroundDrawable(null)
        // 1B 未搬的菜单按钮：全文搜索 / 替换净化 / 朗读（书源名与自定义按钮对本地书本就 gone）
        binding.readMenu.also {
            it.findViewById<View>(R.id.fabSearch)?.gone()
            it.findViewById<View>(R.id.fabReplaceRule)?.gone()
            it.findViewById<View>(R.id.ll_read_aloud)?.gone()
        }
        ReadBook.register(this)
        keepScreenOn(true)
        // 菜单开着时返回键先收菜单，不退出阅读（legado 是给菜单遮罩加了点击关闭 + BaseActivity 的返回）
        onBackPressedDispatcher.addCallback(this) {
            if (binding.readMenu.isVisible) {
                binding.readMenu.runMenuOut()
            } else {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        }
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
        } else if (isSameBook) ReadBook.loadOrUpContent()
        else ReadBook.loadContent(resetPageOffset = true)
    }

    private fun Book.isLocalModifiedSafe() = runCatching { isLocalModified() }.getOrDefault(false)

    override fun onResume() {
        super.onResume()
        ReadBook.readStartTime = System.currentTimeMillis()
        upSystemUiVisibility()
        binding.readMenu.upBrightnessState()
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

    /** 触发点：ReadView.onSingleTapUp 中区 → click(AppConfig.clickActionMC) 默认 0 → showActionMenu() */
    override fun showActionMenu() {
        // 照 legado ReadBookActivity.showActionMenu()：自动翻页中/正在显示搜索结果时走别的分支，1B 只留菜单
        if (binding.readView.isAutoPage) {
            binding.readMenu.runMenuIn()
        } else {
            binding.readMenu.runMenuIn()
        }
    }

    // TODO(Step2+): 选字菜单（TextActionMenu）未搬，1B 不做划词
    override fun showTextActionMenu() = binding.readView.cancelSelect()

    // 1B：阅读时恒常亮（legado 原版按 keepLight 偏好做息屏计时）
    override fun screenOffTimerStart() = keepScreenOn(true)

    override fun autoPageStop() {
        if (binding.readView.isAutoPage) {
            binding.readView.autoPager.stop()
            binding.readMenu.setAutoPage(false)
        }
    }

    override fun openChapterList() {
        tocActivity.launch(ReadBook.book?.bookUrl ?: "")
    }

    override fun addBookmark() = Unit // TODO(Step2+): 书签（Bookmark 表 + BookmarkDialog）未搬
    override fun changeReplaceRuleState() = Unit // TODO(Step2+): 替换净化开关（ReadMenu 里 fabReplaceRule 已隐藏）
    override fun openSearchActivity(searchWord: String?) = Unit // TODO(Step2+): 全文搜索未搬
    override fun sureNewProgress(progress: BookProgress) = Unit // TODO(Step2+): WebDav 同步进度未搬

    /** 照 BaseReadBookActivity.upSystemUiVisibility(isInMultiWindow, toolBarHide, useBgMeanColor) 的最小等价实现 */
    override fun upSystemUiVisibility() {
        // 菜单/底部弹窗开着时把系统栏放出来（legado: toolBarHide = !menuLayoutIsVisible）
        val hideBars = !menuLayoutIsVisible
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.run {
                if (hideBars && ReadBookConfig.hideNavigationBar) hide(WindowInsets.Type.navigationBars())
                else show(WindowInsets.Type.navigationBars())
                if (hideBars && ReadBookConfig.hideStatusBar) hide(WindowInsets.Type.statusBars())
                else show(WindowInsets.Type.statusBars())
            }
        }
        @Suppress("DEPRECATION")
        var flag = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_IMMERSIVE
        if (!isInMultiWindow) flag = flag or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        if (ReadBookConfig.hideNavigationBar) {
            flag = flag or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            if (hideBars) flag = flag or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        }
        if (ReadBookConfig.hideStatusBar && hideBars) flag = flag or View.SYSTEM_UI_FLAG_FULLSCREEN
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = flag
        if (hideBars) setLightStatusBar(ReadBookConfig.durConfig.curStatusIconDark())
    }

    // ===== ReadMenu.CallBack =====
    override fun autoPage() {
        if (binding.readView.isAutoPage) {
            autoPageStop()
        } else {
            binding.readView.autoPager.start()
            binding.readMenu.setAutoPage(true)
        }
    }

    override fun openReplaceRule() = Unit // TODO(Step2+): 替换净化页（ReplaceRuleActivity）未搬
    override fun openSourceEditActivity() = Unit // TODO(Step2+): 书源编辑未搬
    override fun openBookInfoActivity() = Unit // TODO(Step2+): 书籍详情页（ui/book/info）未搬
    override fun showReadStyle() = showDialogFragment<ReadStyleDialog>()
    override fun showReadAloudDialog() = Unit // TODO(Step2+): 朗读（ReadAloud/ReadAloudDialog）未搬
    override fun onClickReadAloud() = Unit // TODO(Step2+): 朗读未搬
    override fun showHelp() = Unit // TODO(Step2+): 帮助弹窗（TextDialog/markwon）未搬
    override fun showLogin() = Unit // TODO(Step2+): 书源登录未搬
    override fun payAction() = Unit // TODO(Step2+): 章节付费未搬
    override fun disableSource() = Unit // TODO(Step2+): 禁用书源未搬
    override fun onMenuShow() = binding.readView.autoPager.pause()
    override fun onMenuHide() = binding.readView.autoPager.resume()

    override fun skipToChapter(index: Int) {
        ReadBook.saveCurrentBookProgress() // 退出章节跳转后可用返回恢复原进度
        ReadBook.openChapter(index)
    }

    /**
     * 「更多设置」：legado 原版是偏好页式的 MoreConfigDialog（依赖 lib/prefs + xml/pref_config_read），
     * 1B 未搬 lib/prefs，这里用 legado 自己的 selector 弹窗给同等入口：点击区域 / 边距 / 自动翻页。
     */
    override fun showMoreSetting() {
        selector(title = getString(R.string.setting), items = listOf(
            getString(R.string.click_regional_config),
            getString(R.string.padding),
            getString(R.string.auto_next_page)
        )) { _, index ->
            when (index) {
                0 -> showDialogFragment<ClickActionConfigDialog>()
                1 -> showPaddingConfig()
                2 -> autoPage()
            }
        }
    }

    fun showPaddingConfig() = showDialogFragment<PaddingConfigDialog>()
    // TODO(Step2+): 背景/文字色弹窗（BgTextConfigDialog 依赖 colorpicker/http/SAF）未搬
    fun showBgTextConfig() = Unit

    // ===== 样式变化刷新：照 legado observeLiveBus(EventBus.UP_CONFIG) 的取值表 =====
    fun upConfig(list: List<Int>) {
        list.forEach { value ->
            when (value) {
                0 -> upSystemUiVisibility()
                1 -> binding.readView.upBg()
                2 -> binding.readView.upStyle()
                3 -> binding.readView.upBgAlpha()
                4 -> binding.readView.upPageSlopSquare()
                5 -> if (isInitFinish) ReadBook.loadContent(resetPageOffset = false)
                6 -> binding.readView.upContent(resetPageOffset = false)
                8 -> ChapterProvider.upStyle()
                9 -> binding.readView.invalidateTextPage()
                10 -> ChapterProvider.upLayout()
                11 -> binding.readView.submitRenderTask()
                12 -> binding.readView.upPageTouchClick()
            }
        }
    }

    // ===== ReadBook.CallBack =====
    override fun upMenuView() = ui { binding.readMenu.upBookView() }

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

    override fun upPageAnim(upRecorder: Boolean) = ui {
        binding.readView.upPageAnim(upRecorder)
        binding.readMenu.upBookView()
    }

    override fun pageChanged() = ui {
        binding.readView.onPageChange()
        binding.readMenu.upSeekBar()
    }

    override fun contentLoadFinish() {
        Log.i(TAG, "CONTENT_LOAD_FINISH chapter=${ReadBook.durChapterIndex} pos=${ReadBook.durChapterPos}")
        binding.readMenu.upBookView()
    }

    override fun notifyBookChanged() = Unit // TODO(Step2+): 换源/删除书籍后的处理，1B 无换源
    override fun cancelSelect() = ui { binding.readView.cancelSelect() }

    // ===== ContentTextView.CallBack（正文视图的尺寸/翻页状态取自 ReadView；选字相关未搬）=====
    override val headerHeight: Int get() = binding.readView.curPage.headerHeight
    override val imgBgPaddingStart: Int get() = binding.readView.curPage.imgBgPaddingStart
    override val pageFactory get() = binding.readView.pageFactory
    override val pageDelegate get() = binding.readView.pageDelegate
    override val isScroll: Boolean get() = binding.readView.isScroll
    override var isSelectingSearchResult: Boolean = false
    override fun onLongScreenshotTouchEvent(event: MotionEvent): Boolean =
        binding.readView.onTouchEvent(event)
    // TODO(Step2+): 选字手柄（cursor_left/right + TextActionMenu）未搬，选字/长按图片/点击图片回调均留空
    override fun upSelectedStart(x: Float, y: Float, top: Float) = Unit
    override fun upSelectedEnd(x: Float, y: Float) = Unit
    override fun onCancelSelect() = binding.readView.cancelSelect()
    override fun onImageLongPress(x: Float, y: Float, src: String) = Unit
    override fun clickImg(src: String) = Unit

    companion object {
        const val TAG = "LegadoRead1B"
    }
}
