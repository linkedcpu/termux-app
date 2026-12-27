package com.termux.app.terminal;

import android.content.res.Resources;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.R;
import com.termux.shared.data.DataUtils;
import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;

import java.util.ArrayList;
import java.util.List;

/**
 * 菜单定义与动作分发（仅抽屉消费）。
 */
public final class TerminalContextMenu {

    public static final int ID_SELECT_URL = 0;
    public static final int ID_SHARE_TRANSCRIPT = 1;
    public static final int ID_AUTOFILL_PW = 2;
    public static final int ID_RESET = 3;
    public static final int ID_KILL = 4;
    public static final int ID_STYLING = 5;
    public static final int ID_KEEP_SCREEN = 6;
    public static final int ID_HELP = 7;
    public static final int ID_SETTINGS = 8;
    public static final int ID_REPORT = 9;
    public static final int ID_SHARE_SELECTED = 10;
    public static final int ID_AUTOFILL_USER = 11;
    public static final int ID_TOGGLE_EXTRA_KEYS = 12;
    public static final int ID_TOGGLE_TAB_BAR = 13;

    /** 菜单项视图。 */
    public static final class Item {
        public final int id;
        public final String title;
        public final boolean checkable;
        public final boolean checked;
        public final boolean enabled;  // ★ 新增：是否可点击

        private Item(int id, String title, boolean checkable, boolean checked, boolean enabled) {
            this.id = id;
            this.title = title;
            this.checkable = checkable;
            this.checked = checked;
            this.enabled = enabled;
        }

        /** 普通动作项（默认可用）。 */
        static Item action(int id, String title) {
            return new Item(id, title, false, false, true);
        }

        /** 普通动作项（指定 enabled）。 */
        static Item action(int id, String title, boolean enabled) {
            return new Item(id, title, false, false, enabled);
        }

        /** 开关项：checked 表达当前状态。 */
        static Item toggle(int id, String title, boolean checked) {
            return new Item(id, title, true, checked, true);
        }
    }

    private final TerminalView terminalView;
    private final TermuxTerminalViewClient viewClient;
    private final ExtraKeysHandle extraKeys;
    private final TabBarHandle tabBar;
    private final SessionHandle sessions;
    private final StylingHandle styling;
    private final NavigationHandle nav;
    private final SessionSupplier currentSession;

    private int selectionVersion = 0;

    public TerminalContextMenu(
            @NonNull TerminalView terminalView,
            @NonNull TermuxTerminalViewClient viewClient,
            @NonNull ExtraKeysHandle extraKeys,
            @NonNull TabBarHandle tabBar,
            @NonNull SessionHandle sessions,
            @NonNull StylingHandle styling,
            @NonNull NavigationHandle nav,
            @NonNull SessionSupplier currentSession) {
        this.terminalView = terminalView;
        this.viewClient = viewClient;
        this.extraKeys = extraKeys;
        this.tabBar = tabBar;
        this.sessions = sessions;
        this.styling = styling;
        this.nav = nav;
        this.currentSession = currentSession;
    }

    public int getSelectionVersion() {
        return selectionVersion;
    }

    public void notifySelectionChanged() {
        selectionVersion++;
    }

    /**
     * ID_SHARE_SELECTED 始终返回，用 enabled=false 表示灰色不可点。
     */
    public List<Item> getVisibleItems() {
        List<Item> items = new ArrayList<>(14);

        TerminalSession cur = currentSession.get();
        boolean hasSession = cur != null;
        boolean hasSelection = !DataUtils.isNullOrEmpty(terminalView.getStoredSelectedText());
        boolean autoFillEnabled = terminalView.isAutoFillEnabled();
        Resources res = terminalView.getResources();

        // —— 会话相关 ——
        if (hasSession) {
            items.add(Item.action(ID_SELECT_URL, res.getString(R.string.action_select_url)));
            items.add(Item.action(ID_SHARE_TRANSCRIPT, res.getString(R.string.action_share_transcript)));
            items.add(Item.action(ID_RESET, res.getString(R.string.action_reset_terminal)));

            String killTitle = res.getString(R.string.action_kill_process, cur.getPid());
            if (cur.isRunning()) {
                items.add(Item.action(ID_KILL, killTitle));
            }

            // ★ 始终添加，enabled 控制是否可点
            items.add(Item.action(ID_SHARE_SELECTED,
                    res.getString(R.string.action_share_selected_text),
                    hasSelection));

            if (autoFillEnabled) {
                items.add(Item.action(ID_AUTOFILL_USER, res.getString(R.string.action_autofill_username)));
                items.add(Item.action(ID_AUTOFILL_PW, res.getString(R.string.action_autofill_password)));
            }
        }

        // —— 开关项 ——
        items.add(Item.toggle(ID_TOGGLE_EXTRA_KEYS, "快捷键栏（ESC/CTRL/ALT）", extraKeys.isVisible()));
        items.add(Item.toggle(ID_TOGGLE_TAB_BAR, "Session 栏（会话标签）", tabBar.isVisible()));
        items.add(Item.toggle(ID_KEEP_SCREEN, res.getString(R.string.action_toggle_keep_screen_on),
                terminalView.getKeepScreenOn()));

        // —— 全局动作 ——
        items.add(Item.action(ID_STYLING, res.getString(R.string.action_style_terminal)));
        items.add(Item.action(ID_HELP, res.getString(R.string.action_open_help)));
        items.add(Item.action(ID_SETTINGS, res.getString(R.string.action_open_settings)));
        items.add(Item.action(ID_REPORT, res.getString(R.string.action_report_issue)));

        return items;
    }

    /** 唯一动作分发入口。 */
    public boolean dispatchById(int id) {
        TerminalSession cur = currentSession.get();
        boolean hasSession = cur != null;

        switch (id) {
            case ID_SELECT_URL:
                if (!hasSession) return false;
                viewClient.showUrlSelection();
                return true;

            case ID_SHARE_TRANSCRIPT:
                if (!hasSession) return false;
                viewClient.shareSessionTranscript();
                return true;

            case ID_SHARE_SELECTED:
                if (!hasSession || DataUtils.isNullOrEmpty(terminalView.getStoredSelectedText())) return false;
                viewClient.shareSelectedText();
                return true;

            case ID_AUTOFILL_USER:
                if (!hasSession || !terminalView.isAutoFillEnabled()) return false;
                terminalView.requestAutoFillUsername();
                return true;

            case ID_AUTOFILL_PW:
                if (!hasSession || !terminalView.isAutoFillEnabled()) return false;
                terminalView.requestAutoFillPassword();
                return true;

            case ID_RESET:
                if (!hasSession) return false;
                reset(cur);
                return true;

            case ID_KILL:
                if (!hasSession || !cur.isRunning()) return false;
                nav.showKillConfirm(cur);
                return true;

            case ID_TOGGLE_EXTRA_KEYS:
                extraKeys.toggle();
                return true;

            case ID_TOGGLE_TAB_BAR:
                tabBar.toggle();
                return true;

            case ID_STYLING:
                styling.open();
                return true;

            case ID_KEEP_SCREEN:
                toggleKeepScreenOn();
                return true;

            case ID_HELP:
                nav.openHelp();
                return true;

            case ID_SETTINGS:
                nav.openSettings();
                return true;

            case ID_REPORT:
                viewClient.reportIssueFromTranscript();
                return true;

            default:
                return false;
        }
    }

    private void reset(@Nullable TerminalSession session) {
        if (session == null) return;
        session.reset();
        nav.toast(R.string.msg_terminal_reset, true);
        sessions.onReset();
    }

    private void toggleKeepScreenOn() {
        boolean on = !terminalView.getKeepScreenOn();
        terminalView.setKeepScreenOn(on);
        sessions.saveKeepScreenOn(on);
    }

    public interface ExtraKeysHandle {
        boolean isVisible();
        void toggle();
    }

    public interface TabBarHandle {
        boolean isVisible();
        void toggle();
    }

    public interface SessionHandle {
        void onReset();
        void saveKeepScreenOn(boolean on);
    }

    public interface StylingHandle {
        void open();
    }

    public interface NavigationHandle {
        void openHelp();
        void openSettings();
        void showKillConfirm(@NonNull TerminalSession session);
        void toast(int resId, boolean longDur);
    }

    @FunctionalInterface
    public interface SessionSupplier {
        @Nullable
        TerminalSession get();
    }
}
