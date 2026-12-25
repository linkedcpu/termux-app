package com.termux.app

import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.termux.R
import com.termux.app.terminal.InterceptHorizontalScrollView
import com.termux.app.terminal.TerminalContextMenu
import com.termux.app.terminal.theme.Theme
import com.termux.app.terminal.theme.ThemePage
import com.termux.app.terminal.theme.ThemeMotion
import com.termux.app.terminal.theme.ThemeStore
import com.termux.shared.logger.Logger

class DrawerPanel(
    private val mActivity: TermuxActivity,
    private val mSnippetCompose: SnippetManagerCompose?  // ★ 替换原来的 SnippetManager?
) {
    companion object {
        private const val TAB_ICON_SIZE_DP = 18
        private const val TAB_PAD_H_DP = 8
        private const val TAB_PAD_V_DP = 9
        private const val TAB_MIN_W_DP = 44
        private const val MAX_FIT_TABS = 5

        const val TAB_THEME = "theme"
        const val TAB_MORE = "more"
        const val TAB_SNIPPET = "snippet"
        const val TAB_ABOUT = "about"

        private const val LOG_TAG = "DrawerPanel"

        private val ICON_THEME: Int get() = R.drawable.ic_drawer_theme
        private val ICON_MORE: Int get() = R.drawable.ic_drawer_more
        private val ICON_SNIPPET: Int get() = R.drawable.ic_drawer_snippet
        private val ICON_ABOUT: Int get() = R.drawable.ic_drawer_about
    }

    private val mRoot: View
    private val mTabContainer: LinearLayout
    private val mContent: FrameLayout
    private val mThemePage: ThemePage

    private var mTheme: Theme
    private var mColorText: Int
    private var mColorTextSec: Int
    private var mColorIcon: Int
    private var mColorAccent: Int

    private var mSelectedTab: View? = null
    private var mSnippetTabActive: Boolean = false
    private var mCurrentTabKey: String? = null
    private var mOnTabChanged: Runnable? = null

    init {

        mTheme = ThemeStore.get(mActivity)
        mColorText = mTheme.textPrimary()
        mColorTextSec = mTheme.textSecondary()
        mColorIcon = mTheme.color(Theme.ICON)
        mColorAccent = mTheme.accent()

        mThemePage = ThemePage(mActivity)

        mRoot = LayoutInflater.from(mActivity).inflate(R.layout.drawer_panel, null, false)
        mTabContainer = mRoot.findViewById(R.id.drawer_tab_container)
        mContent = mRoot.findViewById(R.id.drawer_content)
        mRoot.elevation = 0f

        applyPanel()
        buildTabs()
        setupVersion()

        if (mTabContainer.childCount > 0) {
            mTabContainer.getChildAt(0).performClick()
        }
    }

    fun getView(): View = mRoot

    fun setOnTabChanged(r: Runnable?) { mOnTabChanged = r }

    fun isCurrentTab(tabKey: String?): Boolean = tabKey != null && tabKey == mCurrentTabKey

    fun getCurrentTabKey(): String? = mCurrentTabKey

    fun refreshCurrentTab() {
        if (TAB_MORE == mCurrentTabKey) showMorePage()
    }

    fun reloadTheme() {
        applyColors()
        mThemePage.reloadTheme()
        applyPanel()

        val motion = mTheme.motion()
        if (motion.animateThemeSwitch && motion.themeSwitchDurationMs > 0) {
            mRoot.animate().cancel()
            mRoot.alpha = 0.6f
            mRoot.animate()
                .setDuration(motion.themeSwitchDurationMs.toLong())
                .alpha(1f)
                .start()
        }

        setupVersion()
        buildTabs()

        if (mCurrentTabKey != null) openTab(mCurrentTabKey!!)
        else if (mTabContainer.childCount > 0) mTabContainer.getChildAt(0).performClick()

        // ★ Compose 版：触发重组即可
     //   mSnippetCompose?.reloadTheme()
    }

    fun openTab(key: String) {
        for (i in 0 until mTabContainer.childCount) {
            val tab = mTabContainer.getChildAt(i)
            if (key == tab.tag) { tab.performClick(); return }
        }
        if (mTabContainer.childCount > 0) mTabContainer.getChildAt(0).performClick()
    }

    // ==================== Tab ====================

    private enum class Tab(val key: String, val title: String, val iconResProvider: () -> Int) {
        THEME(TAB_THEME, "主题", { ICON_THEME }),
        MORE(TAB_MORE, "设置", { ICON_MORE }),
        SNIPPET(TAB_SNIPPET, "收藏夹", { ICON_SNIPPET }),
        ABOUT(TAB_ABOUT, "关于", { ICON_ABOUT })
    }

    private fun buildTabs() {
        mTabContainer.removeAllViews()
        mSelectedTab = null
        mCurrentTabKey = null

        val defs = Tab.values()
        val fit = defs.size <= MAX_FIT_TABS

        mTabContainer.layoutParams?.let { lp ->
            lp.width = if (fit) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT
            mTabContainer.layoutParams = lp
        }
        mTabContainer.weightSum = if (fit) defs.size.toFloat() else 0f

        for (def in defs) {
            val icon = def.iconResProvider()
            if (icon == 0) Log.w(LOG_TAG, "Tab icon resource missing: ${def.key}")

            val tab = newTabView(def, icon)
            val lp = LinearLayout.LayoutParams(
                if (fit) 0 else ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                if (fit) weight = 1f
                marginStart = dp(TAB_PAD_H_DP / 2f)
                marginEnd = dp(TAB_PAD_H_DP / 2f)
            }
            mTabContainer.addView(tab, lp)
        }
    }

    private fun newTabView(def: Tab, iconRes: Int): TextView {
        return TextView(mActivity).apply {
            text = ""
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            includeFontPadding = false
            minWidth = dp(TAB_MIN_W_DP)
            setPadding(dp(TAB_PAD_H_DP), dp(TAB_PAD_V_DP), dp(TAB_PAD_H_DP), dp(TAB_PAD_V_DP))
            tag = def.key
            contentDescription = def.title
            ThemeMotion.attach(this, mTheme)
            setTabIcon(this, iconRes, mColorIcon)
            background = selectedBackground(false)
            setOnClickListener {
                mSnippetTabActive = Tab.SNIPPET.key == def.key
                selectTab(this)
                dispatchPage(def)
                notifyTabChanged(def.key)
            }
        }
    }

    private fun dispatchPage(tab: Tab) {
        when (tab) {
            Tab.THEME -> showThemePage()
            Tab.MORE -> showMorePage()
            Tab.SNIPPET -> showSnippetPage()
            Tab.ABOUT -> showAboutPage()
        }
    }

    private fun notifyTabChanged(key: String) {
        mCurrentTabKey = key
        mOnTabChanged?.run()
    }

    // ==================== 页面 ====================

    private fun renderPage(builder: (LinearLayout) -> Unit) {
        val page = LinearLayout(mActivity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = mTheme.card(mActivity)
        }
        builder(page)
        val scroller = ScrollView(mActivity).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(page)
        }
        mContent.removeAllViews()
        mContent.addView(scroller)
    }

    private fun renderView(view: View) {
        mContent.removeAllViews()
        mContent.addView(view)
    }

    private fun showMorePage() {
        val menu = mActivity.terminalContextMenu
        renderPage { page ->
            if (menu == null) {
                page.addView(makeText("菜单不可用", 13f, false))
            } else {
                for (item in menu.visibleItems) {
                    page.addView(
                        if (item.checkable) makeToggle(item.title, item.checked) { act(item.id) }
                        else makeButton(item.title) { act(item.id) }
                    )
                }
            }
            if (!mActivity.hasCurrentSession()) {
                page.addView(makeText("（当前无会话，会话相关项已隐藏）", 12f, false))
            }
        }
    }

    private fun act(id: Int) {
        val menu = mActivity.terminalContextMenu ?: return
        closeDrawer()
        if (!menu.dispatchById(id)) {
            Toast.makeText(mActivity, "该操作当前不可用", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showThemePage() {
        renderPage { mThemePage.render(it) }
    }

    // ==================== ★ 收藏夹（Compose 版） ====================

    private fun showSnippetPage() {
        try {
            val snippet = mSnippetCompose ?: throw IllegalStateException("SnippetManagerCompose 未注入")
            snippet.expand()
            mSnippetTabActive = true

            // ★ 跟 showAboutPage() 完全同模式
            val composeView = createSnippetComposeView(snippet)
            composeView.layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            renderView(composeView)
        } catch (t: Throwable) {
            Logger.logWarn(LOG_TAG, "收藏夹加载失败: ${t.message}")
            mSnippetTabActive = false
            renderPage { page ->
                page.addView(makeText("收藏夹", 16f, true))
                page.addView(makeText("收藏夹加载失败：\n${t.message}", 13f, false))
            }
        }
    }

    private fun createSnippetComposeView(snippet: SnippetManagerCompose): View {
        return ComposeView(mActivity).apply {
            setContent {
                snippet.Panel()
            }
        }
    }

    // ==================== 关于（已有） ====================

    private fun showAboutPage() {
        val composeView = createAboutComposeView(mActivity) {
            Toast.makeText(mActivity, "Compose 按钮点击了啊啊啊！", Toast.LENGTH_SHORT).show()
        }
        composeView.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        renderView(composeView)
    }

    // ==================== Tab 选中 ====================

    private fun selectTab(tab: View) {
        mSelectedTab?.let { prev ->
            prev.isSelected = false
            prev.background = selectedBackground(false)
            (prev as? TextView)?.let { setTabIcon(it, iconForTag(prev), mColorIcon) }
        }
        mSelectedTab = tab
        tab.isSelected = true
        tab.background = selectedBackground(true)
        (tab as? TextView)?.let { setTabIcon(it, iconForTag(tab), mColorAccent) }

        tab.post {
            val parent = tab.parent as? View ?: return@post
            val scroller = parent.parent as? View ?: return@post
            if (scroller !is InterceptHorizontalScrollView) return@post
            if (tab.right <= scroller.width) return@post
            scroller.smoothScrollTo(Math.max(tab.left - dp(16), 0), 0)
        }
    }

    private fun selectedBackground(selected: Boolean): Drawable {
        val base = mTheme.tab(mActivity)
        if (!selected) return base
        return try { mTheme.button(mActivity) ?: base } catch (ignored: Throwable) { base }
    }

    private fun setTabIcon(tab: TextView, iconRes: Int, color: Int) {
        if (iconRes == 0) {
            Log.w(LOG_TAG, "setTabIcon skipped: iconRes=0 tag=${tab.tag}")
            tab.setCompoundDrawables(null, null, null, null)
            tab.compoundDrawablePadding = 0
            return
        }
        val d = ContextCompat.getDrawable(mActivity, iconRes) ?: run {
            Log.w(LOG_TAG, "setTabIcon skipped: drawable null res=$iconRes")
            tab.setCompoundDrawables(null, null, null, null)
            return
        }
        val wrapped = DrawableCompat.wrap(d).mutate()
        DrawableCompat.setTint(wrapped, color)
        val size = dp(TAB_ICON_SIZE_DP)
        wrapped.setBounds(0, 0, size, size)
        tab.setCompoundDrawables(null, null, wrapped, null)
        tab.compoundDrawablePadding = 0
    }

    private fun iconForTag(tab: View): Int {
        val tag = tab.tag
        return Tab.values().firstOrNull { it.key == tag }?.iconResProvider?.invoke() ?: ICON_THEME
    }

    // ==================== 主题 / 版本 ====================

    private fun applyColors() {
        mTheme = ThemeStore.get(mActivity)
        mColorText = mTheme.textPrimary()
        mColorTextSec = mTheme.textSecondary()
        mColorIcon = mTheme.color(Theme.ICON)
        mColorAccent = mTheme.accent()
    }

    private fun applyPanel() { mRoot.background = mTheme.page(mActivity) }

    private fun setupVersion() {
        val version = mRoot.findViewById<TextView?>(R.id.drawer_version) ?: return
        var text = "Termux"
        try { text += " · ${mActivity.packageManager.getPackageInfo(mActivity.packageName, 0).versionName}" } catch (ignored: Exception) {}
        version.text = text
        version.setTextColor(mColorTextSec)
    }

    private fun closeDrawer() { mActivity.drawer?.closeDrawers() }

    // ==================== UI 零件 ====================

    private fun makeText(text: String, sizeSp: Float, bold: Boolean): TextView =
        TextView(mActivity).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setLineSpacing(dp(2).toFloat(), 1f)
            typeface = Typeface.defaultFromStyle(if (bold) Typeface.BOLD else Typeface.NORMAL)
            setTextColor(mColorText)
            setPadding(0, dp(6), 0, dp(6))
        }

    private fun makeButton(text: String, listener: View.OnClickListener): TextView =
        TextView(mActivity).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setTextColor(mColorAccent)
            background = mTheme.button(mActivity)
            setOnClickListener(listener)
            ThemeMotion.attach(this, mTheme)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, dp(8), 0, dp(8))
            }
        }

    private fun makeToggle(text: String, on: Boolean, listener: View.OnClickListener): View {
        val row = LinearLayout(mActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = mTheme.button(mActivity)
            setOnClickListener(listener)
            ThemeMotion.attach(this, mTheme)
        }
        row.addView(TextView(mActivity).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(mColorText)
            typeface = Typeface.defaultFromStyle(if (on) Typeface.BOLD else Typeface.NORMAL)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(View(mActivity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
            background = GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setStroke(dp(2), if (on) mColorAccent else mColorIcon)
                setColor(if (on) mColorAccent else 0)
            }
        })
        row.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(0, dp(8), 0, dp(8))
        }
        return row
    }

    private fun dp(value: Float): Int = Math.round(value * mActivity.resources.displayMetrics.density)
    private fun dp(value: Int): Int = dp(value.toFloat())
}
