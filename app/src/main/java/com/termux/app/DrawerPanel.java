package com.termux.app;

import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.termux.R;
import com.termux.app.terminal.InterceptHorizontalScrollView;
import com.termux.app.terminal.TerminalContextMenu;
import com.termux.app.terminal.theme.Theme;
import com.termux.app.terminal.theme.ThemeMotion;
import com.termux.app.terminal.theme.ThemeMotionPlayer;
import com.termux.app.terminal.theme.ThemePreset;
import com.termux.app.terminal.theme.ThemeStore;
import com.termux.shared.logger.Logger;

/**
 * 左抽屉面板（Tab 化 + 界面主题管理器 + 收藏夹 + 更多菜单）。
 *
 * <p>「设置」页直接渲染 TerminalContextMenu.getVisibleItems()，不重复维护菜单项；
 * 长按与选中气泡「更多…」都只打开这一页，系统 ContextMenu 已彻底退役。
 *
 * <p>结构：Tab 表驱动（{@link #TABS}）+ 页面构建统一入口（{@link #renderPage}）。
 * 页面方法只负责往传入的 LinearLayout 里塞内容，不关心滚动容器与主题底色。
 */
public final class DrawerPanel {

    // ==================== 常量 ====================

    private static final int TAB_ICON_SIZE_DP = 18;
    private static final int TAB_PAD_H_DP = 8;
    private static final int TAB_PAD_V_DP = 9;
    private static final int TAB_MIN_W_DP = 44;
    private static final int MAX_FIT_TABS = 5;

    private static final int ICON_THEME = R.drawable.ic_drawer_theme;
    private static final int ICON_MORE = R.drawable.ic_drawer_more;
    private static final int ICON_SNIPPET = R.drawable.ic_drawer_snippet;
    private static final int ICON_ABOUT = R.drawable.ic_drawer_about;

    /** Tab key 常量自持，不依赖 TermuxActivity 的可见性 */
    public static final String TAB_THEME = "theme";
    public static final String TAB_MORE = "more";
    public static final String TAB_SNIPPET = "snippet";
    public static final String TAB_ABOUT = "about";

    private static final String LOG_TAG = "DrawerPanel";

    // ==================== 字段 ====================

    private final TermuxActivity mActivity;
    private final View mRoot;
    private final LinearLayout mTabContainer;
    private final FrameLayout mContent;
    private final SnippetManager mSnippet;

    private Theme mTheme;
    private int mColorText;
    private int mColorTextSec;
    private int mColorIcon;
    private int mColorAccent;

    private View mSelectedTab;
    private boolean mSnippetTabActive;
    private String mCurrentTabKey;
    private Runnable mOnTabChanged;

    // ==================== 构造 / 对外 API ====================

    public DrawerPanel(@NonNull TermuxActivity activity, @Nullable SnippetManager snippet) {
        mActivity = activity;
        mSnippet = snippet;
        if (mSnippet != null) {
            mSnippet.setTabMode(true);
        }

        applyColors();

        mRoot = LayoutInflater.from(activity).inflate(R.layout.drawer_panel, null, false);
        mTabContainer = mRoot.findViewById(R.id.drawer_tab_container);
        mContent = mRoot.findViewById(R.id.drawer_content);
        mRoot.setElevation(0f);

        applyPanel();
        buildTabs();
        setupVersion();

        if (mTabContainer.getChildCount() > 0) {
            mTabContainer.getChildAt(0).performClick();
        }
    }

    @NonNull
    public View getView() {
        return mRoot;
    }

    public void setOnTabChanged(Runnable r) {
        mOnTabChanged = r;
    }

    public boolean isCurrentTab(String tabKey) {
        return tabKey != null && tabKey.equals(mCurrentTabKey);
    }

    public String getCurrentTabKey() {
        return mCurrentTabKey;
    }

    /** 设置页每次打开都重建，保证选中态与会话状态实时。 */
    public void refreshCurrentTab() {
        if (TAB_MORE.equals(mCurrentTabKey)) {
            showMorePage();
        }
    }

    public void reloadTheme() {
        applyColors();
        applyPanel();

        ThemeMotion motion = mTheme.motion();
        if (motion.animateThemeSwitch && motion.themeSwitchDurationMs > 0) {
            mRoot.animate().cancel();
            mRoot.setAlpha(0.6f);
            mRoot.animate().setDuration(motion.themeSwitchDurationMs).alpha(1f).start();
        }

        setupVersion();
        buildTabs();
        if (mCurrentTabKey != null) {
            openTab(mCurrentTabKey);
        } else if (mTabContainer.getChildCount() > 0) {
            mTabContainer.getChildAt(0).performClick();
        }
        if (mSnippet != null) {
            mSnippet.reloadTheme();
        }
    }

    public void openTab(@NonNull String key) {
        for (int i = 0; i < mTabContainer.getChildCount(); i++) {
            View tab = mTabContainer.getChildAt(i);
            if (key.equals(tab.getTag())) {
                tab.performClick();
                return;
            }
        }
        if (mTabContainer.getChildCount() > 0) {
            mTabContainer.getChildAt(0).performClick();
        }
    }

    // ==================== Tab 表驱动 ====================

    /** Tab 定义：加一页只需在此表加一行 + 写一个 show 方法 */
    private enum Tab {
        THEME(TAB_THEME, "主题", ICON_THEME),
        MORE(TAB_MORE, "设置", ICON_MORE),
        SNIPPET(TAB_SNIPPET, "收藏夹", ICON_SNIPPET),
        ABOUT(TAB_ABOUT, "关于", ICON_ABOUT);

        final String key;
        final String title;
        final int icon;

        Tab(String key, String title, int icon) {
            this.key = key;
            this.title = title;
            this.icon = icon;
        }
    }

    private void buildTabs() {
        mTabContainer.removeAllViews();
        mSelectedTab = null;
        mCurrentTabKey = null;

        Tab[] defs = Tab.values();
        boolean fit = defs.length <= MAX_FIT_TABS;

        ViewGroup.LayoutParams containerLp = mTabContainer.getLayoutParams();
        if (containerLp != null) {
            containerLp.width = fit
                    ? ViewGroup.LayoutParams.MATCH_PARENT
                    : ViewGroup.LayoutParams.WRAP_CONTENT;
            mTabContainer.setLayoutParams(containerLp);
        }
        mTabContainer.setWeightSum(fit ? defs.length : 0f);

        for (Tab def : defs) {
            TextView tab = newTabView(def);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    fit ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (fit) lp.weight = 1;
            lp.setMarginStart(dp(TAB_PAD_H_DP / 2f));
            lp.setMarginEnd(dp(TAB_PAD_H_DP / 2f));
            mTabContainer.addView(tab, lp);
        }
    }

    @NonNull
    private TextView newTabView(@NonNull Tab def) {
        TextView tab = new TextView(mActivity);
        tab.setText("");
        tab.setTextSize(13f);
        tab.setGravity(Gravity.CENTER);
        tab.setClickable(true);
        tab.setFocusable(true);
        tab.setIncludeFontPadding(false);
        tab.setMinWidth(dp(TAB_MIN_W_DP));
        tab.setPadding(dp(TAB_PAD_H_DP), dp(TAB_PAD_V_DP), dp(TAB_PAD_H_DP), dp(TAB_PAD_V_DP));
        tab.setTag(def.key);
        tab.setContentDescription(def.title);
        ThemeMotionPlayer.attach(tab, mTheme);
        setTabIcon(tab, def.icon, mColorIcon);
        tab.setBackground(selectedBackground(false));

        tab.setOnClickListener(v -> {
            mSnippetTabActive = Tab.SNIPPET.key.equals(def.key);
            selectTab(tab);
            dispatchPage(def);
            notifyTabChanged(def.key);
        });
        return tab;
    }

    /** Tab → 页面分发。新增页面只需在此加一个分支。 */
    private void dispatchPage(@NonNull Tab tab) {
        switch (tab) {
            case THEME:
                showThemePage();
                break;
            case MORE:
                showMorePage();
                break;
            case SNIPPET:
                showSnippetPage();
                break;
            case ABOUT:
                showAboutPage();
                break;
        }
    }

    private void notifyTabChanged(@NonNull String key) {
        mCurrentTabKey = key;
        if (mOnTabChanged != null) {
            mOnTabChanged.run();
        }
    }

    // ==================== 页面：统一构建入口 ====================

    /**
     * 页面构建唯一入口：负责建页容器、套主题底色、包滚动、挂到内容区。
     * 各 show 方法只需往传入的 LinearLayout 里塞内容。
     */
    private void renderPage(@NonNull PageBuilder builder) {
        LinearLayout page = new LinearLayout(mActivity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(4), dp(4), dp(4), dp(4));
        page.setBackground(mTheme.card(mActivity));

        builder.build(page);

        ScrollView scroller = new ScrollView(mActivity);
        scroller.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroller.addView(page);

        mContent.removeAllViews();
        mContent.addView(scroller);
    }

    /** 直接挂整块视图的页面（收藏夹用，不套卡片底色） */
    private void renderView(@NonNull View view) {
        mContent.removeAllViews();
        mContent.addView(view);
    }

    private interface PageBuilder {
        void build(@NonNull LinearLayout page);
    }

    // ==================== 页面：设置 ====================

    private void showMorePage() {
        TerminalContextMenu menu = mActivity.getTerminalContextMenu();

        renderPage(page -> {
            if (menu == null) {
                page.addView(makeText("菜单不可用", 13, false));
            } else {
                for (TerminalContextMenu.Item item : menu.getVisibleItems()) {
                    page.addView(item.checkable
                            ? makeToggle(item.title, item.checked, v -> act(item.id))
                            : makeButton(item.title, v -> act(item.id)));
                }
            }

            if (!mActivity.hasCurrentSession()) {
                page.addView(makeText("（当前无会话，会话相关项已隐藏）", 12, false));
            }
        });
    }

    private void act(int id) {
        TerminalContextMenu menu = mActivity.getTerminalContextMenu();
        if (menu == null) return;
        closeDrawer();
        if (!menu.dispatchById(id)) {
            Toast.makeText(mActivity, "该操作当前不可用", Toast.LENGTH_SHORT).show();
        }
    }

    // ==================== 页面：主题 ====================

    private void showThemePage() {
        renderPage(page -> {
            for (int i = 0; i < ThemePreset.count(); i++) {
                page.addView(makeThemeOption(i, ThemePreset.get(i).name));
            }
        });
    }

    private View makeThemeOption(int index, String label) {
        LinearLayout option = new LinearLayout(mActivity);
        option.setOrientation(LinearLayout.HORIZONTAL);
        option.setGravity(Gravity.CENTER_VERTICAL);
        option.setPadding(dp(4), dp(10), dp(4), dp(10));

        TextView tv = new TextView(mActivity);
        tv.setText(label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(mColorText);
        option.addView(tv, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        View indicator = new View(mActivity);
        int size = dp(18);
        indicator.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        android.graphics.drawable.GradientDrawable g =
                new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setStroke(dp(2), mColorAccent);
        g.setColor(ThemeStore.isSelected(mActivity, index) ? mColorAccent : 0);
        indicator.setBackground(g);
        option.addView(indicator);

        option.setOnClickListener(v -> {
            if (ThemeStore.isSelected(mActivity, index)) return;
            ThemeStore.select(mActivity, index);
            mActivity.applyThemeToUiFromDrawer();
        });
        ThemeMotionPlayer.attach(option, mTheme);
        return option;
    }

    // ==================== 页面：收藏夹 ====================

    private void showSnippetPage() {
        try {
            if (mSnippet == null) {
                throw new IllegalStateException("SnippetManager 未注入");
            }
            View panel = mSnippet.buildPanel();
            if (panel.getParent() instanceof ViewGroup) {
                ((ViewGroup) panel.getParent()).removeView(panel);
            }
            panel.setVisibility(View.VISIBLE);
            mSnippetTabActive = true;

            LinearLayout host = new LinearLayout(mActivity);
            host.setOrientation(LinearLayout.VERTICAL);
            host.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            host.addView(panel, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));

            renderView(host);
        } catch (Throwable t) {
            Logger.logWarn(LOG_TAG, "收藏夹加载失败: " + t.getMessage());
            mSnippetTabActive = false;
            renderPage(page -> {
                page.addView(makeText("收藏夹", 16, true));
                page.addView(makeText("收藏夹加载失败：\n" + t.getMessage(), 13, false));
            });
        }
    }

    // ==================== 页面：关于 ====================

    private void showAboutPage() {
        renderPage(page -> {
            page.addView(makeText("关于 Termux", 16, true));
            page.addView(makeText("终端 · Session 标签栏 · 收藏夹\n\n定制构建", 13, false));
        });
    }

    // ==================== Tab 选中态 ====================

    private void selectTab(@NonNull View tab) {
        if (mSelectedTab != null) {
            mSelectedTab.setSelected(false);
            mSelectedTab.setBackground(selectedBackground(false));
            if (mSelectedTab instanceof TextView) {
                setTabIcon((TextView) mSelectedTab, iconForTag(mSelectedTab), mColorIcon);
            }
        }
        mSelectedTab = tab;
        tab.setSelected(true);
        tab.setBackground(selectedBackground(true));
        if (tab instanceof TextView) {
            setTabIcon((TextView) tab, iconForTag(tab), mColorAccent);
        }

        tab.post(() -> {
            View parent = tab.getParent() instanceof View ? (View) tab.getParent() : null;
            View scroller = parent != null && parent.getParent() instanceof View
                    ? (View) parent.getParent() : null;
            if (!(scroller instanceof InterceptHorizontalScrollView)) return;
            if (tab.getRight() <= scroller.getWidth()) return;
            int target = Math.max(tab.getLeft() - dp(16), 0);
            ((InterceptHorizontalScrollView) scroller).smoothScrollTo(target, 0);
        });
    }

    /** 不调用 Theme 不存在的方法，直接用现有 drawable 区分选中态 */
    private Drawable selectedBackground(boolean selected) {
        Drawable base = mTheme.tab(mActivity);
        if (!selected) return base;
        try {
            Drawable button = mTheme.button(mActivity);
            if (button != null) return button;
        } catch (Throwable ignored) {
        }
        return base;
    }

    private void setTabIcon(@NonNull TextView tab, int iconRes, int color) {
        Drawable d = ContextCompat.getDrawable(mActivity, iconRes);
        if (d == null) return;
        d = DrawableCompat.wrap(d).mutate();
        DrawableCompat.setTint(d, color);
        int size = dp(TAB_ICON_SIZE_DP);
        d.setBounds(0, 0, size, size);
        tab.setCompoundDrawables(null, null, d, null);
        tab.setCompoundDrawablePadding(0);
    }

    private int iconForTag(@NonNull View tab) {
        Object tag = tab.getTag();
        for (Tab def : Tab.values()) {
            if (def.key.equals(tag)) return def.icon;
        }
        return ICON_THEME;
    }

    // ==================== 主题 / 版本 ====================

    private void applyColors() {
        mTheme = ThemeStore.get(mActivity);
        mColorText = mTheme.textPrimary();
        mColorTextSec = mTheme.textSecondary();
        mColorIcon = mTheme.color(Theme.ICON);
        mColorAccent = mTheme.accent();
    }

    private void applyPanel() {
        mRoot.setBackground(mTheme.page(mActivity));
    }

    private void setupVersion() {
        TextView version = mRoot.findViewById(R.id.drawer_version);
        if (version == null) return;
        String text = "Termux";
        try {
            text += " · " + mActivity.getPackageManager()
                    .getPackageInfo(mActivity.getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        version.setText(text);
        version.setTextColor(mColorTextSec);
    }

    private void closeDrawer() {
        if (mActivity.getDrawer() != null) {
            mActivity.getDrawer().closeDrawers();
        }
    }

    // ==================== UI 零件（全文件唯一一份） ====================

    private TextView makeText(String text, float sizeSp, boolean bold) {
        TextView view = new TextView(mActivity);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setLineSpacing(dp(2), 1f);
        view.setTypeface(null, bold ? Typeface.BOLD : Typeface.NORMAL);
        view.setTextColor(mColorText);
        view.setPadding(0, dp(6), 0, dp(6));
        return view;
    }

    private TextView makeButton(String text, View.OnClickListener listener) {
        TextView view = new TextView(mActivity);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        view.setPadding(dp(12), dp(10), dp(12), dp(10));
        view.setTextColor(mColorAccent);
        view.setBackground(mTheme.button(mActivity));
        view.setOnClickListener(listener);
        ThemeMotionPlayer.attach(view, mTheme);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(8), 0, 0);
        view.setLayoutParams(params);
        return view;
    }

    private View makeToggle(String text, boolean on, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(mActivity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(mTheme.button(mActivity));
        row.setOnClickListener(listener);
        ThemeMotionPlayer.attach(row, mTheme);

        TextView tv = new TextView(mActivity);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(mColorText);
        tv.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        View box = new View(mActivity);
        int size = dp(18);
        box.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        android.graphics.drawable.GradientDrawable g =
                new android.graphics.drawable.GradientDrawable();
        g.setCornerRadius(dp(3));
        g.setStroke(dp(2), on ? mColorAccent : mColorIcon);
        g.setColor(on ? mColorAccent : 0);
        box.setBackground(g);
        row.addView(box);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(8), 0, 0);
        row.setLayoutParams(params);
        return row;
    }

    private int dp(float value) {
        return Math.round(value * mActivity.getResources().getDisplayMetrics().density);
    }
}
