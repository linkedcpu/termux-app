package com.termux.app.terminal

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import android.content.Context
import android.content.SharedPreferences
import android.view.View
import com.termux.app.TermuxActivity
import com.termux.app.theme.AppTheme
import com.termux.app.theme.ThemePrefs
import com.termux.app.theme.ThemeRepository
import com.termux.app.theme.TextureStyle
import com.termux.app.theme.textureOverlay
import com.termux.app.theme.globalBorder
import com.termux.terminal.TerminalSession

class SessionTabBarCompose(
    private val activity: TermuxActivity,
    private val root: View,
    themeRepository: ThemeRepository? = null
) {
    private val themeRepository: ThemeRepository = themeRepository ?: ThemeRepository(activity)

    companion object {
        private const val PREFS_NAME = "session_tab_bar_compose"
        private const val KEY_ADD_ID = "add_shortcut_id"
        private const val KEY_SNIPPET_ID = "snippet_shortcut_id"
        private const val KEY_MENU_ID = "menu_shortcut_id"

        fun unifiedPopupProvider(
            anchorCenterX: Int,
            anchorTopY: Int,
            density: Density
        ): PopupPositionProvider {
            val gapPx = with(density) { 8.dp.toPx().toInt() }
            return object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize
                ): IntOffset {
                    val x = anchorCenterX - popupContentSize.width / 2
                    val yAbove = anchorTopY - popupContentSize.height - gapPx
                    val yBelow = anchorTopY + gapPx
                    val y = when {
                        yAbove >= 0 -> yAbove
                        yBelow + popupContentSize.height <= windowSize.height -> yBelow
                        else -> maxOf(0, windowSize.height - popupContentSize.height - gapPx)
                    }
                    val safeX = x.coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width))
                    return IntOffset(safeX, y)
                }
            }
        }
    }

    private data class Shortcut(val id: String, val label: String, val icon: ImageVector)
    private data class ActionDef(val section: String?, val shortcut: Shortcut, val needSession: Boolean)
    private data class TabBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)
    private data class BtnAnchor(val centerX: Int, val topY: Int)

    private val S_NEW = Shortcut("act:new_session", "新建会话", Icons.Filled.Add)
    private val S_FAILSAFE = Shortcut("act:new_failsafe", "新建会话（安全模式）", Icons.Filled.Add)
    private val S_NAMED = Shortcut("act:new_named", "新建命名会话", Icons.Filled.Add)

    private val TAB_SHORTCUTS = listOf(
        Shortcut("tab:snippet", "收藏", Icons.Filled.BookmarkBorder),
        Shortcut("tab:more", "更多", Icons.Filled.MoreVert),
        Shortcut("tab:theme", "主题", Icons.Filled.Palette),
        Shortcut("tab:about", "关于", Icons.Filled.Info)
    )

    private val NEW_ACTIONS = listOf(
        ActionDef("新建会话", S_NEW, false),
        ActionDef(null, S_FAILSAFE, false),
        ActionDef(null, S_NAMED, false)
    )

    private val MORE_ACTIONS = listOf(
        ActionDef("更多功能", Shortcut("act:select_url", "选择 URL", Icons.Filled.Link), true),
        ActionDef(null, Shortcut("act:share", "分享转写", Icons.Filled.Share), true),
        ActionDef(null, Shortcut("act:reset", "重置终端", Icons.Filled.Refresh), true),
        ActionDef(null, Shortcut("act:kill", "杀掉进程", Icons.Filled.Clear), true),
        ActionDef(null, Shortcut("act:extrakeys", "快捷键栏", Icons.Filled.Keyboard), false),
        ActionDef(null, Shortcut("act:tabbar", "Session 栏", Icons.AutoMirrored.Filled.ViewList), false),
        ActionDef(null, Shortcut("act:styling", "终端样式", Icons.Filled.Palette), false),
        ActionDef(null, Shortcut("act:keep_screen", "保持亮屏", Icons.Filled.ScreenLockPortrait), false),
        ActionDef(null, Shortcut("act:help", "帮助", Icons.AutoMirrored.Filled.Help), false),
        ActionDef(null, Shortcut("act:settings", "设置", Icons.Filled.Settings), false),
        ActionDef(null, Shortcut("act:report", "反馈问题", Icons.Filled.BugReport), false)
    )

    private val DEFAULT_ADD = S_NEW
    private val DEFAULT_SNIPPET = Shortcut("tab:snippet", "收藏夹", Icons.Filled.BookmarkBorder)
    private val DEFAULT_MENU = Shortcut("tab:more", "更多", Icons.Filled.MoreVert)

    private val visibleState = mutableStateOf(true)
    private val sessionsState = mutableStateListOf<TerminalSession>()
    private val currentSessionState = mutableStateOf<TerminalSession?>(null)
    private val menuSessionState = mutableStateOf<TerminalSession?>(null)
    private val renameSessionState = mutableStateOf<TerminalSession?>(null)
    private val tabBoundsMap = mutableStateMapOf<String, TabBounds>()
    private val pickerAnchorState = mutableStateOf<BtnAnchor?>(null)
    private val addShortcutState = mutableStateOf(DEFAULT_ADD)
    private val snippetShortcutState = mutableStateOf(DEFAULT_SNIPPET)
    private val menuShortcutState = mutableStateOf(DEFAULT_MENU)
    private val pickerSlotState = mutableStateOf<String?>(null)
    private val pickerCurrentState = mutableStateOf<Shortcut?>(null)
    private var shortcutRestored = false
    private val renameVersionState = mutableStateOf(0)

    fun init() { restoreShortcut(); refresh() }
    fun render() = refresh()
    fun ensureVisible() { visibleState.value = true; refresh() }
    fun toggle(): Boolean = visibleState.value.also { visibleState.value = !it }
    fun isVisibleNow(): Boolean = visibleState.value
    fun syncHighlights() = refresh()
    fun reloadTheme() = refresh()
    fun detach() { menuSessionState.value = null; renameSessionState.value = null }

    fun onBackPressed(): Boolean = when {
        menuSessionState.value != null -> { menuSessionState.value = null; true }
        renameSessionState.value != null -> { renameSessionState.value = null; true }
        pickerSlotState.value != null -> { pickerSlotState.value = null; true }
        else -> false
    }

    private fun refresh() {
        val service = activity.termuxService ?: return
        val list = (0 until service.termuxSessionsSize).mapNotNull { i ->
            (service.getTermuxSession(i) as? com.termux.shared.termux.shell.command.runner.terminal.TermuxSession)
                ?.terminalSession
        }
        sessionsState.clear(); sessionsState.addAll(list)
        currentSessionState.value = activity.currentSession
    }

    fun createComposeView(context: Context): View = ComposeView(context).apply {
        setContent {
            AppTheme(repository = themeRepository) {
                BarRoot()
            }
        }
    }

    private fun prefs(): SharedPreferences = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun restoreShortcut() {
        if (shortcutRestored) return
        shortcutRestored = true
        addShortcutState.value = resolve(prefs().getString(KEY_ADD_ID, null), DEFAULT_ADD)
        snippetShortcutState.value = resolve(prefs().getString(KEY_SNIPPET_ID, null), DEFAULT_SNIPPET)
        menuShortcutState.value = resolve(prefs().getString(KEY_MENU_ID, null), DEFAULT_MENU)
    }

    private fun resolve(id: String?, def: Shortcut): Shortcut {
        if (!id.isNullOrEmpty()) {
            NEW_ACTIONS.firstOrNull { it.shortcut.id == id }?.let { return it.shortcut }
            TAB_SHORTCUTS.firstOrNull { it.id == id }?.let { return it }
            MORE_ACTIONS.firstOrNull { it.shortcut.id == id }?.let { return it.shortcut }
        }
        return def
    }

    private fun saveShortcut(who: String, s: Shortcut) {
        val isDefault = (who == "add" && s.id == DEFAULT_ADD.id) ||
                (who == "snippet" && s.id == DEFAULT_SNIPPET.id) ||
                (who == "menu" && s.id == DEFAULT_MENU.id)
        val key = when (who) { "add" -> KEY_ADD_ID; "snippet" -> KEY_SNIPPET_ID; else -> KEY_MENU_ID }
        prefs().edit().putString(key, if (isDefault) "" else s.id).apply()
    }

    private fun runSlot(s: Shortcut) {
        when {
            s.id.startsWith("tab:") -> activity.openDrawerTabPublic(s.id.substring(4))
            s.id == S_NEW.id -> { activity.addNewSession(false, null); refresh() }
            s.id == S_FAILSAFE.id -> { activity.addNewSession(true, null); refresh() }
            s.id == S_NAMED.id -> activity.showNamedSessionDialog(false)
            else -> {
                val def = MORE_ACTIONS.firstOrNull { it.shortcut.id == s.id }
                    ?: run { activity.addNewSession(false, null); return }
                if (def.needSession && !activity.hasCurrentSession()) { activity.showToast("还没有会话", false); return }
                val menuId = menuIdOf(s.id)
                if (menuId >= 0) activity.dispatchContextMenuAction(menuId)
            }
        }
    }

    private fun menuIdOf(id: String): Int = when (id) {
        "act:select_url" -> TerminalContextMenu.ID_SELECT_URL
        "act:share" -> TerminalContextMenu.ID_SHARE_TRANSCRIPT
        "act:reset" -> TerminalContextMenu.ID_RESET
        "act:kill" -> TerminalContextMenu.ID_KILL
        "act:extrakeys" -> TerminalContextMenu.ID_TOGGLE_EXTRA_KEYS
        "act:tabbar" -> TerminalContextMenu.ID_TOGGLE_TAB_BAR
        "act:styling" -> TerminalContextMenu.ID_STYLING
        "act:keep_screen" -> TerminalContextMenu.ID_KEEP_SCREEN
        "act:help" -> TerminalContextMenu.ID_HELP
        "act:settings" -> TerminalContextMenu.ID_SETTINGS
        "act:report" -> TerminalContextMenu.ID_REPORT
        else -> -1
    }

    // ==================== 主 Bar ====================
    @Composable
    private fun BarRoot() {
        if (!visibleState.value) return
        val sessions = sessionsState.toList()
        val current = currentSessionState.value
        val scrollState = rememberScrollState()
        val scheme = MaterialTheme.colorScheme
        val prefs by themeRepository.prefsFlow.collectAsState(initial = ThemePrefs())

        val textureStyle = when (prefs.textureName) {
            "噪点" -> TextureStyle.Noise
            "网格" -> TextureStyle.Grid
            "波浪" -> TextureStyle.Wave
            else -> TextureStyle.None
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(scheme.surface)
                .textureOverlay(textureStyle, scheme.primary)
        ) {
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Row(
                        modifier = Modifier.horizontalScroll(scrollState).fillMaxHeight().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        sessions.forEachIndexed { i, s ->
                            key(s.mSessionName ?: "session_$i") {
                                SessionTab(
                                    index = i,
                                    session = s,
                                    active = current == s,
                                    onClick = { activity.setCurrentSession(s); currentSessionState.value = s },
                                    onMoreClick = { bounds ->
                                        bounds?.let { tabBoundsMap["menu_anchor"] = it }
                                        menuSessionState.value = s
                                    },
                                    prefs = prefs
                                )
                            }
                        }
                    }
                }
                Row(modifier = Modifier.height(36.dp).padding(end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    ActionBtn(
                        shortcut = addShortcutState.value,
                        onClick = { runSlot(addShortcutState.value) },
                        onLongClick = { anchor -> pickerAnchorState.value = anchor; pickerSlotState.value = "add"; pickerCurrentState.value = addShortcutState.value },
                        prefs = prefs
                    )
                    ActionBtn(
                        shortcut = snippetShortcutState.value,
                        onClick = { runSlot(snippetShortcutState.value) },
                        onLongClick = { anchor -> pickerAnchorState.value = anchor; pickerSlotState.value = "snippet"; pickerCurrentState.value = snippetShortcutState.value },
                        prefs = prefs
                    )
                    ActionBtn(
                        shortcut = menuShortcutState.value,
                        onClick = { runSlot(menuShortcutState.value) },
                        onLongClick = { anchor -> pickerAnchorState.value = anchor; pickerSlotState.value = "menu"; pickerCurrentState.value = menuShortcutState.value },
                        prefs = prefs
                    )
                }
            }

            menuSessionState.value?.let { session ->
                tabBoundsMap["menu_anchor"]?.let { bounds ->
                    MenuLayer(session = session, bounds = bounds, prefs = prefs)
                }
            }
        }
        renameSessionState.value?.let { RenameLayer(it, prefs) }

        pickerSlotState.value?.let {
            PickerLayer(
                current = pickerCurrentState.value,
                onDismiss = { pickerSlotState.value = null },
                onSelect = { s ->
                    when (pickerSlotState.value) {
                        "add" -> { addShortcutState.value = s; saveShortcut("add", s) }
                        "snippet" -> { snippetShortcutState.value = s; saveShortcut("snippet", s) }
                        "menu" -> { menuShortcutState.value = s; saveShortcut("menu", s) }
                    }
                    pickerSlotState.value = null
                },
                prefs = prefs
            )
        }
    }

    // ==================== Session Tab ====================
    @Composable
    private fun SessionTab(
        index: Int,
        session: TerminalSession,
        active: Boolean,
        onClick: () -> Unit,
        onMoreClick: (TabBounds?) -> Unit,
        prefs: ThemePrefs
    ) {
        var myBounds by remember { mutableStateOf<TabBounds?>(null) }
        val sessionKey = session.mSessionName ?: "session_$index"
        val scheme = MaterialTheme.colorScheme

        val bgColor by animateColorAsState(
            targetValue = if (active) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.5f),
            animationSpec = tween(200, easing = FastOutSlowInEasing),
            label = "tabBg"
        )
        val textColor by animateColorAsState(
            targetValue = if (active) scheme.onPrimaryContainer else scheme.onSurface.copy(alpha = 0.7f),
            animationSpec = tween(200),
            label = "tabText"
        )
        val borderColor by animateColorAsState(
            targetValue = if (active) scheme.primary else scheme.outline.copy(alpha = 0.25f),
            animationSpec = tween(200),
            label = "tabBorder"
        )
        val elevationAlpha = if (active) 1f else 0.85f

        // ✅ 直接用 prefs.darkMode 判断深色模式
        val dotBaseColor = if (active) scheme.primary else scheme.secondary
        val dotColor by animateColorAsState(
            targetValue = if (session.isRunning) {
                if (prefs.darkMode) {
                    // 深色模式：提亮（RGB 各 +0.25），让圆点从深色背景中浮出来
                    Color(
                        red = (dotBaseColor.red + 0.25f).coerceAtMost(1f),
                        green = (dotBaseColor.green + 0.25f).coerceAtMost(1f),
                        blue = (dotBaseColor.blue + 0.25f).coerceAtMost(1f),
                        alpha = 1f
                    )
                } else {
                    dotBaseColor
                }
            } else {
                scheme.onSurface.copy(alpha = 0.3f)
            },
            animationSpec = tween(200),
            label = "dotColor"
        )

        Box(
            modifier = Modifier
                .height(28.dp)
                .wrapContentWidth()
                .clip(RoundedCornerShape(prefs.cornerRadius.dp))
                .background(bgColor.copy(alpha = elevationAlpha))
                .globalBorder(prefs.borderWidth, borderColor, prefs.cornerRadius)
                .pointerInput(sessionKey) {
                    detectTapGestures(
                        onTap = { onClick() },
                        onLongPress = { onMoreClick(myBounds) }
                    )
                }
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInWindow(); val size = coords.size
                    val bounds = TabBounds(pos.x.toInt(), pos.y.toInt(), (pos.x + size.width).toInt(), (pos.y + size.height).toInt())
                    myBounds = bounds; tabBoundsMap[sessionKey] = bounds
                }
        ) {
            Row(
                modifier = Modifier.fillMaxHeight().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (session.isRunning) {
                    Box(
                        modifier = Modifier
                            .size(if (active) 7.dp else 6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                            .then(
                                if (prefs.darkMode && session.isRunning) {
                                    // ✅ 深色模式加描边，增强对比
                                    Modifier.border(0.5.dp, scheme.onSurface.copy(alpha = 0.15f), CircleShape)
                                } else Modifier
                            )
                    )
                }
                Text(
                    text = session.mSessionName?.takeIf { it.isNotBlank() } ?: "Session ${index + 1}",
                    color = textColor,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier.size(18.dp).clip(RoundedCornerShape(3.dp))
                        .background(scheme.onSurface.copy(alpha = 0.08f))
                        .clickable { onMoreClick(myBounds) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "更多", tint = scheme.onSurface.copy(alpha = 0.6f), modifier = Modifier.size(12.dp))
                }
            }
        }
    }

    // ==================== 快捷按钮 ====================
    @Composable
    private fun ActionBtn(
        shortcut: Shortcut,
        onClick: () -> Unit,
        onLongClick: (BtnAnchor) -> Unit,
        prefs: ThemePrefs
    ) {
        var anchor by remember { mutableStateOf<BtnAnchor?>(null) }
        val scheme = MaterialTheme.colorScheme

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(prefs.cornerRadius.dp))
                .background(scheme.primary.copy(alpha = 0.12f))
                .globalBorder(prefs.borderWidth, scheme.primary.copy(alpha = 0.35f), prefs.cornerRadius)
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInWindow(); val size = coords.size
                    anchor = BtnAnchor((pos.x + size.width / 2).toInt(), pos.y.toInt())
                }
                .pointerInput(shortcut.id) {
                    detectTapGestures(
                        onTap = { onClick() },
                        onLongPress = { anchor?.let { onLongClick(it) } }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(shortcut.icon, contentDescription = shortcut.label, tint = scheme.primary, modifier = Modifier.size(17.dp))
        }
    }

    // ==================== 长按选择器 ====================
    @Composable
    private fun PickerLayer(
        current: Shortcut?,
        onDismiss: () -> Unit,
        onSelect: (Shortcut) -> Unit,
        prefs: ThemePrefs
    ) {
        val allActions = remember {
            mutableListOf<ActionDef>().apply {
                addAll(NEW_ACTIONS)
                TAB_SHORTCUTS.forEach { add(ActionDef("抽屉页", it, false)) }
                addAll(MORE_ACTIONS)
            }
        }
        val density = LocalDensity.current
        val anchor = pickerAnchorState.value ?: return
        val positionProvider = remember(anchor.centerX, anchor.topY, density) { unifiedPopupProvider(anchor.centerX, anchor.topY, density) }
        val scheme = MaterialTheme.colorScheme

        Popup(popupPositionProvider = positionProvider, onDismissRequest = onDismiss, properties = PopupProperties(focusable = false)) {
            Surface(
                modifier = Modifier
                    .width(220.dp).heightIn(max = 400.dp)
                    .globalBorder(prefs.borderWidth, scheme.onSurface.copy(alpha = 0.12f), prefs.cornerRadius),
                shape = RoundedCornerShape(prefs.cornerRadius.dp),
                color = scheme.surface
            ) {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
                    Text("选择快捷操作", color = scheme.onSurface.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    var lastSection: String? = null
                    allActions.forEach { action ->
                        if (action.section != null && action.section != lastSection) {
                            HorizontalDivider(color = scheme.outline.copy(alpha = 0.5f), thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 8.dp))
                            Text(action.section, color = scheme.onSurface.copy(alpha = 0.4f), fontSize = 10.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                            lastSection = action.section
                        }
                        val s = action.shortcut; val isCurrent = current?.id == s.id
                        Box(modifier = Modifier.fillMaxWidth().height(36.dp)
                            .background(if (isCurrent) scheme.primary.copy(alpha = 0.15f) else Color.Transparent)
                            .clickable { onSelect(s) }.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(imageVector = s.icon, contentDescription = null,
                                    tint = if (isCurrent) scheme.primary else scheme.onSurface.copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp))
                                Text(text = s.label,
                                    color = if (isCurrent) scheme.primary else scheme.onSurface,
                                    fontSize = 13.sp, fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }

    // ==================== Session 右键菜单 ====================
    @Composable
    private fun MenuLayer(
        session: TerminalSession,
        bounds: TabBounds,
        prefs: ThemePrefs
    ) {
        val density = LocalDensity.current
        val positionProvider = remember(bounds.left, bounds.right, bounds.top, bounds.bottom, density) {
            unifiedPopupProvider((bounds.left + bounds.right) / 2, bounds.top, density)
        }
        val scheme = MaterialTheme.colorScheme

        Popup(popupPositionProvider = positionProvider, onDismissRequest = { menuSessionState.value = null }, properties = PopupProperties(focusable = false)) {
            Surface(
                modifier = Modifier
                    .width(140.dp)
                    .globalBorder(prefs.borderWidth, scheme.onSurface.copy(alpha = 0.12f), prefs.cornerRadius),
                shape = RoundedCornerShape(prefs.cornerRadius.dp),
                color = scheme.surface
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    MenuRow(Icons.Filled.Edit, "重命名") { renameSessionState.value = session; menuSessionState.value = null }
                    MenuRow(Icons.Filled.Refresh, "重置终端") { activity.resetSession(session); menuSessionState.value = null }
                    MenuRow(Icons.Filled.Clear, "杀死进程", enabled = session.isRunning, danger = true) { activity.confirmKill(session); menuSessionState.value = null }
                    HorizontalDivider(color = scheme.outline.copy(alpha = 0.5f), thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    MenuRow(Icons.Filled.Close, "关闭会话", danger = true) { activity.closeSession(session); menuSessionState.value = null }
                }
            }
        }
    }

    @Composable
    private fun MenuRow(icon: ImageVector? = null, text: String, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) {
        val scheme = MaterialTheme.colorScheme
        val textColor = when { !enabled -> scheme.onSurface.copy(alpha = 0.38f); danger -> Color(0xFFEF5350); else -> scheme.onSurface }
        val iconColor = when { !enabled -> scheme.onSurface.copy(alpha = 0.38f); danger -> Color(0xFFEF5350); else -> scheme.onSurface.copy(alpha = 0.7f) }
        Box(modifier = Modifier.fillMaxWidth().height(36.dp).then(if (enabled) Modifier.clickable { onClick() } else Modifier).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                icon?.let { Icon(imageVector = it, contentDescription = null, tint = iconColor, modifier = Modifier.size(14.dp)) }
                Text(text = text, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }

    // ==================== 重命名弹窗 ====================
    @Composable
    private fun RenameLayer(session: TerminalSession, prefs: ThemePrefs) {
        val scheme = MaterialTheme.colorScheme
        val initialName = session.mSessionName ?: ""
        var textFieldValue by remember { mutableStateOf(TextFieldValue(text = initialName, selection = TextRange(0, initialName.length))) }
        val focusRequester = remember { FocusRequester() }

        AlertDialog(
            onDismissRequest = { renameSessionState.value = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                    Text("重命名会话", color = scheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            },
            text = {
                OutlinedTextField(value = textFieldValue, onValueChange = { textFieldValue = it }, singleLine = true,
                    placeholder = { Text("输入会话名称", color = scheme.onSurface.copy(alpha = 0.4f), fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    shape = RoundedCornerShape(prefs.cornerRadius.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = scheme.onSurface,
                        unfocusedTextColor = scheme.onSurface,
                        focusedBorderColor = scheme.primary,
                        unfocusedBorderColor = scheme.outline,
                        cursorColor = scheme.primary,
                        focusedContainerColor = scheme.surfaceVariant,
                        unfocusedContainerColor = scheme.surfaceVariant
                    ),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp))
            },
            confirmButton = {
                TextButton(onClick = {
                    session.mSessionName = textFieldValue.text.trim()
                    renameSessionState.value = null
                    renameVersionState.value++
                    refresh()
                }) { Text("确定", fontWeight = FontWeight.SemiBold, color = scheme.primary) }
            },
            dismissButton = { TextButton(onClick = { renameSessionState.value = null }) { Text("取消", color = scheme.onSurface.copy(alpha = 0.7f)) } },
            containerColor = scheme.surface,
            shape = RoundedCornerShape((prefs.cornerRadius * 2).dp)
        )
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }
}
