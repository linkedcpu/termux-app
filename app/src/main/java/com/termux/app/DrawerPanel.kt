package com.termux.app

import android.view.View
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import com.termux.R
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.termux.app.theme.ThemePrefs
import com.termux.app.theme.AppTheme

class DrawerPanel(
    private val mActivity: TermuxActivity,
    private val mSnippetCompose: DrawerSnippetCompose?
) {
    companion object {
        const val TAB_THEME = "theme"
        const val TAB_MORE = "more"
        const val TAB_SNIPPET = "snippet"
        const val TAB_ABOUT = "about"
    }

    private val _sessionVersion = mutableStateOf(0)
    fun notifySessionChanged() { _sessionVersion.value++ }

    private val _selectionVersion = mutableStateOf(0)
    fun notifySelectionChanged() {
        _selectionVersion.value += 1
        android.util.Log.d("DrawerPanel", "notifySelectionChanged -> ${_selectionVersion.value}")
    }

    private var mCurrentTabKey: String? = null
    private var mOnTabChanged: Runnable? = null
    private val _externalTabRequest = mutableStateOf<String?>(null)

    // ★ 抽屉打开触发器：每次 onDrawerOpened → ++
    private val _morePageRefreshTrigger = mutableStateOf(0)

    // ★ 缓存 ComposeView，避免每次 getView() 重建（解决重复创建导致的卡顿）
    private var cachedView: View? = null

    fun getView(): View {
        return cachedView ?: ComposeView(mActivity).apply {
            setContent {
                // ★ 用 AppTheme 包裹，主题切换全局生效
                AppTheme(repository = mActivity.themeRepository) {
                    DrawerPanelContent()
                }
            }
            cachedView = this
        }
    }

    fun setOnTabChanged(listener: Runnable) { mOnTabChanged = listener }
    fun isCurrentTab(tabKey: String?): Boolean = tabKey != null && tabKey == mCurrentTabKey
    fun getCurrentTabKey(): String? = mCurrentTabKey

    // ★ 抽屉打开时调用，触发 More 页刷新
    fun refreshCurrentTab() {
        android.util.Log.d("DrawerPanel", "refreshCurrentTab called, currentTab=$mCurrentTabKey")
        if (mCurrentTabKey == TAB_MORE) {
            _morePageRefreshTrigger.value++
        }
    }

    fun reloadTheme() {}
    fun openTab(key: String) { _externalTabRequest.value = key }

    @Composable
    private fun DrawerPanelContent() {
        val tabs = remember {
            listOf(
                TabItem(TAB_THEME, "主题", Icons.Filled.Palette),
                TabItem(TAB_MORE, "更多", Icons.Filled.MoreVert),
                TabItem(TAB_SNIPPET, "收藏", Icons.Filled.BookmarkBorder),
                TabItem(TAB_ABOUT, "关于", Icons.Filled.Info)
            )
        }

        var selectedTabKey by remember { mutableStateOf(TAB_MORE) }

        val externalRequest = _externalTabRequest.value
        LaunchedEffect(externalRequest) {
            if (externalRequest != null) {
                selectedTabKey = externalRequest
                _externalTabRequest.value = null
            }
        }

        LaunchedEffect(selectedTabKey) {
            mCurrentTabKey = selectedTabKey
            mOnTabChanged?.run()
        }

        Column(modifier = Modifier.fillMaxSize()) {
            PrimaryTabRow(
                selectedTabIndex = tabs.indexOfFirst { it.key == selectedTabKey }.coerceAtLeast(0),
                divider = {}
            ) {
                tabs.forEach { tab ->
                    Tab(
                        selected = tab.key == selectedTabKey,
                        onClick = { selectedTabKey = tab.key },
                        text = { Text(tab.title, fontSize = 13.sp) },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when (selectedTabKey) {
                    TAB_THEME -> ThemeComposePage()
                    TAB_MORE -> MoreComposePage()
                    TAB_SNIPPET -> SnippetComposePage()
                    TAB_ABOUT -> AboutComposePage()
                }
            }
        }
    }

    @Composable
    private fun MoreComposePage() {
        val menu = mActivity.getTerminalContextMenu()
        val sessionVersion = _sessionVersion.value
        val menuSelectionVersion = menu?.getSelectionVersion() ?: 0
        val localSelectionVersion = _selectionVersion.value
        val selectionVersion = menuSelectionVersion + localSelectionVersion

        // ★ 核心：抽屉打开时触发 menu 内部版本号递增 → key 重建 → getVisibleItems() 重执行
        val refreshTrigger = _morePageRefreshTrigger.value
        LaunchedEffect(refreshTrigger) {
            if (refreshTrigger > 0 && menu != null) {
                android.util.Log.d("DrawerPanel", "MoreComposePage refresh triggered ($refreshTrigger), notifying menu")
                menu.notifySelectionChanged()
            }
        }

        android.util.Log.d("DrawerPanel", "MoreComposePage recomposing, session=$sessionVersion, selection=$selectionVersion, trigger=$refreshTrigger")

        if (menu == null) {
            ErrorCompose("菜单不可用")
        } else {
            key(sessionVersion to selectionVersion) {
                DrawerMoreComposeContent(
                    menu = menu,
                    onAction = {
                        mActivity.getDrawer()?.closeDrawers()
                    },
                    onRefresh = {
                        android.util.Log.d("DrawerPanel", "onRefresh called")
                        menu.notifySelectionChanged()
                        notifySelectionChanged()
                    },
                    sessionVersion = sessionVersion,
                    selectionVersion = selectionVersion
                )
            }
        }
    }

    // ★★★ 核心修复：ThemeComposePage 用新签名 ★★★
    @Composable
    private fun ThemeComposePage() {
        val prefs by mActivity.themeRepository.prefsFlow.collectAsState(initial = ThemePrefs())
        val scope = rememberCoroutineScope()

        DrawerThemeContent(
            prefs = prefs,
            onPrefsChange = { newPrefs ->
                scope.launch {
                    mActivity.themeRepository.updateAll(newPrefs)
                }
            },
            onConfirm = {
                mActivity.getDrawer()?.closeDrawers()
            }
        )
    }

    @Composable
    private fun SnippetComposePage() {
        val snippet = mSnippetCompose
        if (snippet == null) {
            ErrorCompose("DrawerSnippetCompose 未注入")
        } else {
            // ★ 关键改动：第一次显示收藏页时才加载数据（懒加载 + 后台 I/O）
            LaunchedEffect(Unit) {
                snippet.ensureLoaded()
                snippet.expand()
            }
            Box(Modifier.fillMaxSize()) { snippet.Panel() }
        }
    }

    @Composable
    private fun AboutComposePage() {
        DrawerAboutContent {
            Toast.makeText(mActivity, "Compose 按钮点击了啊啊啊！", Toast.LENGTH_SHORT).show()
        }
    }

    @Composable
    private fun ErrorCompose(msg: String) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(msg, fontSize = 14.sp)
        }
    }

    private data class TabItem(
        val key: String,
        val title: String,
        val icon: ImageVector
    )
}
