package com.termux.app;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Toast;
import com.termux.app.theme.ThemeRepository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.viewpager.widget.ViewPager;

import com.termux.R;
import com.termux.app.activities.HelpActivity;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.api.file.FileReceiverActivity;
import com.termux.app.terminal.SessionTabBarCompose;
import com.termux.app.terminal.TerminalContextMenu;
import com.termux.app.terminal.TermuxActivityRootView;
import com.termux.app.terminal.TermuxTerminalSessionActivityClient;
import com.termux.app.terminal.TermuxTerminalViewClient;
import com.termux.app.terminal.io.TerminalToolbarViewPager;
import com.termux.app.terminal.io.TermuxTerminalExtraKeys;
import com.termux.app.terminal.theme.Theme;
import com.termux.app.terminal.theme.ThemeStore;
import com.termux.app.theme.ThemeRepository;
import com.termux.shared.activities.ReportActivity;
import com.termux.shared.activity.ActivityUtils;
import com.termux.shared.activity.media.AppCompatActivityUtils;
import com.termux.shared.android.PermissionUtils;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_ACTIVITY;
import com.termux.shared.termux.TermuxUtils;
import com.termux.shared.termux.crash.TermuxCrashUtils;
import com.termux.shared.termux.extrakeys.ExtraKeysView;
import com.termux.shared.termux.interact.TextInputDialogUtils;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.properties.TermuxAppSharedProperties;
import com.termux.shared.termux.theme.TermuxThemeUtils;
import com.termux.shared.theme.NightMode;
import com.termux.shared.view.ViewUtils;
import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;

/**
 * Termux 主界面
 *
 * <p>★ 左抽屉 = 独立 DrawerPanel（菜单 + 收藏夹 + 更多）
 *
 * <p>★ 底部 = SessionTabBarCompose（标签 / ＋ / ☆ / ≡）
 *
 * <p>★ 长按 = 打开抽屉「设置」页（TerminalContextMenu 只提供数据，不再弹系统菜单）
 */
public final class TermuxActivity extends AppCompatActivity implements ServiceConnection {

    TermuxService mTermuxService;
    TerminalView mTerminalView;
    TermuxTerminalViewClient mTermuxTerminalViewClient;
    TermuxTerminalSessionActivityClient mTermuxTerminalSessionActivityClient;
    private TermuxAppSharedPreferences mPreferences;
    private TermuxAppSharedProperties mProperties;
    TermuxActivityRootView mTermuxActivityRootView;
    View mTermuxActivityBottomSpaceView;
    ExtraKeysView mExtraKeysView;
    TermuxTerminalExtraKeys mTermuxTerminalExtraKeys;

    private final BroadcastReceiver mTermuxActivityBroadcastReceiver =
            new TermuxActivityBroadcastReceiver();
    Toast mLastToast;
    private boolean mIsVisible;
    private boolean mIsOnResumeAfterOnCreate = false;
    private boolean mIsActivityRecreated = false;
    private boolean mIsInvalidState;
    private int mNavBarHeight;
    private float mTerminalToolbarDefaultHeight;

    /** ★ Compose 版 SessionTabBar */
    private SessionTabBarCompose mComposeTabBar;

    /** ★ Compose 版收藏夹 */
    private DrawerSnippetCompose mSnippetMgr;

    private DrawerPanel mDrawerPanel;
    private TerminalContextMenu mContextMenu;

    /** ★ Compose 主题仓库（供 DrawerPanel / DrawerThemeContent 访问） */
    public ThemeRepository themeRepository;

    private static final String TAB_SNIPPET = "snippet";
    public static final String TAB_MORE = "more";

    private static final String ARG_TERMINAL_TOOLBAR_TEXT_INPUT = "terminal_toolbar_text_input";
    private static final String ARG_ACTIVITY_RECREATED = "activity_recreated";
    private static final String LOG_TAG = "TermuxActivity";

    /* ========================================================= */
    /* 生命周期                                                   */
    /* ========================================================= */

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Logger.logDebug(LOG_TAG, "onCreate");
        mIsOnResumeAfterOnCreate = true;
        if (savedInstanceState != null)
            mIsActivityRecreated = savedInstanceState.getBoolean(ARG_ACTIVITY_RECREATED, false);

        ReportActivity.deleteReportInfoFilesOlderThanXDays(this, 14, false);
        mProperties = TermuxAppSharedProperties.getProperties();
        reloadProperties();
        setActivityTheme();

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_termux);

        mPreferences = TermuxAppSharedPreferences.build(this, true);
        if (mPreferences == null) {
            mIsInvalidState = true;
            return;
        }

        setMargins();

        mTermuxActivityRootView = findViewById(R.id.activity_termux_root_view);
        mTermuxActivityRootView.setActivity(this);
        mTermuxActivityBottomSpaceView = findViewById(R.id.activity_termux_bottom_space_view);
        mTermuxActivityRootView.setOnApplyWindowInsetsListener(
                new TermuxActivityRootView.WindowInsetsListener());

        View content = findViewById(android.R.id.content);
        content.setOnApplyWindowInsetsListener(
                (v, insets) -> {
                    mNavBarHeight = insets.getSystemWindowInsetBottom();
                    return insets;
                });

        if (mProperties.isUsingFullScreen())
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);

        setTermuxTerminalViewAndClients();

        // ★ 初始化 Compose 版收藏夹
        mSnippetMgr = new DrawerSnippetCompose(this);

        setTerminalToolbarView(savedInstanceState);

        // ★ 初始化主题仓库（必须在 installDrawerPanel 之前，DrawerPanel 会用到）
        themeRepository = new ThemeRepository(this);

        installDrawerPanel();
        setupDrawerListener();

        // ★★★ Compose 版 SessionTabBar 初始化 ★★★
        mComposeTabBar = new SessionTabBarCompose(this, findViewById(R.id.tab_bar_root), new ThemeRepository(this));

        mComposeTabBar.init();
        View composeView = mComposeTabBar.createComposeView(this);

        View tabContainer = findViewById(R.id.tab_container);
        if (tabContainer != null) {
            ViewGroup parent = (ViewGroup) tabContainer.getParent();
            int index = parent.indexOfChild(tabContainer);
            parent.removeView(tabContainer);
            ViewGroup.LayoutParams lp =
                    new ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.MATCH_PARENT);
            parent.addView(composeView, index, lp);
        }

        mContextMenu =
                new TerminalContextMenu(
                        mTerminalView,
                        mTermuxTerminalViewClient,
                        new TerminalContextMenu.ExtraKeysHandle() {
                            @Override
                            public boolean isVisible() {
                                return isTerminalToolbarShowing();
                            }

                            @Override
                            public void toggle() {
                                toggleTerminalToolbar();
                            }
                        },
                        new TerminalContextMenu.TabBarHandle() {
                            @Override
                            public boolean isVisible() {
                                return mComposeTabBar != null && mComposeTabBar.isVisibleNow();
                            }

                            @Override
                            public void toggle() {
                                if (mComposeTabBar != null) mComposeTabBar.toggle();
                            }
                        },
                        new TerminalContextMenu.SessionHandle() {
                            @Override
                            public void onReset() {
                                if (mTermuxTerminalSessionActivityClient != null)
                                    mTermuxTerminalSessionActivityClient.onResetTerminalSession();
                            }

                            @Override
                            public void saveKeepScreenOn(boolean on) {
                                mPreferences.setKeepScreenOn(on);
                            }
                        },
                        this::showStylingDialog,
                        new TerminalContextMenu.NavigationHandle() {
                            @Override
                            public void openHelp() {
                                ActivityUtils.startActivity(
                                        TermuxActivity.this,
                                        new Intent(TermuxActivity.this, HelpActivity.class));
                            }

                            @Override
                            public void openSettings() {
                                ActivityUtils.startActivity(
                                        TermuxActivity.this,
                                        new Intent(TermuxActivity.this, SettingsActivity.class));
                            }

                            @Override
                            public void showKillConfirm(@NonNull TerminalSession session) {
                                TermuxActivity.this.confirmKill(session);
                            }

                            @Override
                            public void toast(int resId, boolean longDur) {
                                TermuxActivity.this.showToast(getString(resId), longDur);
                            }
                        },
                        this::getCurrentSession);

        setupTerminalLongPress();

        FileReceiverActivity.updateFileReceiverActivityComponentsState(this);

        try {
            Intent serviceIntent = new Intent(this, TermuxService.class);
            startService(serviceIntent);
            if (!bindService(serviceIntent, this, 0))
                throw new RuntimeException("bindService() failed");
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(
                    LOG_TAG, "TermuxActivity failed to start TermuxService", e);
            Logger.showToast(
                    this,
                    getString(
                            e.getMessage() != null
                                            && e.getMessage().contains("app is in background")
                                    ? R.string.error_termux_service_start_failed_bg
                                    : R.string.error_termux_service_start_failed_general),
                    true);
            mIsInvalidState = true;
            return;
        }

        TermuxUtils.sendTermuxOpenedBroadcast(this);
        if (mComposeTabBar != null) mComposeTabBar.render();
    }

    @Override
    public void onStart() {
        super.onStart();
        Logger.logDebug(LOG_TAG, "onStart");
        if (mIsInvalidState) return;
        mIsVisible = true;
        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onStart();
        if (mTermuxTerminalViewClient != null) mTermuxTerminalViewClient.onStart();
        if (mPreferences.isTerminalMarginAdjustmentEnabled())
            addTermuxActivityRootViewGlobalLayoutListener();
        registerTermuxActivityBroadcastReceiver();
    }

    @Override
    public void onResume() {
        super.onResume();
        Logger.logVerbose(LOG_TAG, "onResume");
        if (mIsInvalidState) return;
        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onResume();
        if (mTermuxTerminalViewClient != null) mTermuxTerminalViewClient.onResume();
        TermuxCrashUtils.notifyAppCrashFromCrashLogFile(this, LOG_TAG);
        mIsOnResumeAfterOnCreate = false;
        if (mComposeTabBar != null) {
            if (shouldShowSessionTabBar()) mComposeTabBar.ensureVisible();
            mComposeTabBar.render();
        }
        syncDrawerButtonHighlights();
    }

    @Override
    protected void onStop() {
        super.onStop();
        Logger.logDebug(LOG_TAG, "onStop");
        if (mIsInvalidState) return;
        mIsVisible = false;
        if (mComposeTabBar != null) mComposeTabBar.detach();
        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onStop();
        if (mTermuxTerminalViewClient != null) mTermuxTerminalViewClient.onStop();
        removeTermuxActivityRootViewGlobalLayoutListener();
        unregisterTermuxActivityBroadcastReceiver();
        getDrawer().closeDrawers();
        // ★ DrawerSnippetCompose 内部自动持久化，无需外部 save()
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Logger.logDebug(LOG_TAG, "onDestroy");
        if (mIsInvalidState) return;
        if (mSnippetMgr != null) mSnippetMgr.onDestroy();
        if (mComposeTabBar != null) mComposeTabBar.detach();
        if (mTermuxService != null) {
            mTermuxService.unsetTermuxTerminalSessionClient();
            mTermuxService = null;
        }
        if (mTermuxTerminalSessionActivityClient != null) {
            mTermuxTerminalSessionActivityClient.detachFromActivity();
        }
        mContextMenu = null;
        mDrawerPanel = null;
        mComposeTabBar = null;
        try {
            unbindService(this);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        Logger.logVerbose(LOG_TAG, "onSaveInstanceState");
        super.onSaveInstanceState(out);
        saveTerminalToolbarTextInput(out);
        out.putBoolean(ARG_ACTIVITY_RECREATED, true);
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
        Logger.logDebug(LOG_TAG, "onServiceConnected");
        mTermuxService = ((TermuxService.LocalBinder) service).service;

        final Intent intent = getIntent();
        setIntent(null);

        if (mTermuxService.isTermuxSessionsEmpty()) {
            if (mIsVisible) {
                TermuxInstaller.setupBootstrapIfNeeded(
                        TermuxActivity.this,
                        () -> {
                            if (mTermuxService == null) return;
                            try {
                                boolean fs =
                                        intent != null
                                                && intent.getExtras() != null
                                                && intent.getExtras()
                                                        .getBoolean(
                                                                TERMUX_ACTIVITY
                                                                        .EXTRA_FAILSAFE_SESSION,
                                                                false);
                                mTermuxTerminalSessionActivityClient.addNewSession(fs, null);
                            } catch (WindowManager.BadTokenException ignored) {
                            }
                        });
            } else finishActivityIfNotFinishing();
        } else {
            if (!mIsActivityRecreated
                    && intent != null
                    && Intent.ACTION_RUN.equals(intent.getAction())) {
                mTermuxTerminalSessionActivityClient.addNewSession(
                        intent.getBooleanExtra(TERMUX_ACTIVITY.EXTRA_FAILSAFE_SESSION, false),
                        null);
            } else {
                mTermuxTerminalSessionActivityClient.setCurrentSession(
                        mTermuxTerminalSessionActivityClient.getCurrentStoredSessionOrLast());
            }
        }
        mTermuxService.setTermuxTerminalSessionClient(mTermuxTerminalSessionActivityClient);
        if (mComposeTabBar != null) {
            if (shouldShowSessionTabBar()) mComposeTabBar.ensureVisible();
            mComposeTabBar.render();
        }
        if (mDrawerPanel != null) mDrawerPanel.notifySessionChanged();
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        Logger.logDebug(LOG_TAG, "onServiceDisconnected");
        finishActivityIfNotFinishing();
    }

    /* ========================================================= */
    /* ★ Session 栏显隐偏好                                       */
    /* ========================================================= */

    public boolean shouldShowSessionTabBar() {
        if (mPreferences == null) return true;
        return mPreferences.shouldShowSessionTabBar();
    }

    public boolean toggleSessionTabBar() {
        return mComposeTabBar != null && mComposeTabBar.toggle();
    }

    /* ========================================================= */
    /* ★ 左抽屉面板                                              */
    /* ========================================================= */

    private void installDrawerPanel() {
        ViewGroup leftDrawer = findViewById(R.id.left_drawer);
        if (leftDrawer == null) return;
        leftDrawer.removeAllViews();

        mDrawerPanel = new DrawerPanel(this, mSnippetMgr);
        mDrawerPanel.setOnTabChanged(this::syncDrawerButtonHighlights);

        ViewGroup.LayoutParams lp =
                new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        leftDrawer.addView(mDrawerPanel.getView(), lp);
    }

    private void setupDrawerListener() {
        DrawerLayout drawer = getDrawer();
        if (drawer == null) return;
        drawer.addDrawerListener(
                new DrawerLayout.SimpleDrawerListener() {
                    @Override
                    public void onDrawerClosed(View drawerView) {
                        syncDrawerButtonHighlights();
                    }

                    @Override
                    public void onDrawerOpened(View drawerView) {
                        if (mDrawerPanel != null) mDrawerPanel.refreshCurrentTab();
                        syncDrawerButtonHighlights();
                    }
                });
    }

    private void applyThemeToUi() {
        if (mDrawerPanel != null) mDrawerPanel.reloadTheme();
        // ★ DrawerSnippetCompose 暂不接主题，无 reloadTheme()
        if (mComposeTabBar != null) mComposeTabBar.reloadTheme();
        applyThemeToExtraKeys();
        syncDrawerButtonHighlights();
    }

    public void applyThemeToUiFromDrawer() {
        applyThemeToUi();
    }

    /* ========================================================= */
    /* ★ 底部 ☆ / ≡                                             */
    /* ========================================================= */

    private void openDrawerTab(@NonNull String tabKey) {
        DrawerLayout drawer = getDrawer();
        if (drawer == null) {
            Logger.logWarn(LOG_TAG, "DrawerLayout 未找到，无法打开抽屉");
            return;
        }
        drawer.openDrawer(Gravity.LEFT);
        if (mDrawerPanel != null) {
            mDrawerPanel.openTab(tabKey);
        } else {
            Logger.logWarn(LOG_TAG, "DrawerPanel 未就绪，tabKey=" + tabKey);
        }
    }

    private void syncDrawerButtonHighlights() {
        if (mComposeTabBar != null) mComposeTabBar.syncHighlights();
    }

    private boolean isDrawerOnTab(String tabKey) {
        DrawerLayout d = getDrawer();
        if (d == null || !d.isDrawerOpen(Gravity.LEFT)) return false;
        return mDrawerPanel != null && mDrawerPanel.isCurrentTab(tabKey);
    }

    public void openDrawerTabPublic(@NonNull String tabKey) {
        openDrawerTab(tabKey);
    }

    public boolean isDrawerOnTabPublic(String tabKey) {
        return isDrawerOnTab(tabKey);
    }

    /* ========================================================= */
    /* 属性 / 视图初始化                                          */
    /* ========================================================= */

    private void reloadProperties() {
        mProperties.loadTermuxPropertiesFromDisk();
        if (mTermuxTerminalViewClient != null) mTermuxTerminalViewClient.onReloadProperties();
    }

    private void setActivityTheme() {
        TermuxThemeUtils.setAppNightMode(mProperties.getNightMode());
        AppCompatActivityUtils.setNightMode(this, NightMode.getAppNightMode().getName(), true);
    }

    private void setMargins() {
        ViewGroup frame = findViewById(R.id.activity_termux_root_frame);
        if (frame == null) {
            Logger.logWarn(LOG_TAG, "activity_termux_root_frame 未找到，跳过 margin 设置");
            return;
        }
        ViewUtils.setLayoutMarginsInDp(
                frame,
                mProperties.getTerminalMarginHorizontal(),
                mProperties.getTerminalMarginVertical(),
                mProperties.getTerminalMarginHorizontal(),
                mProperties.getTerminalMarginVertical());
    }

    public void addTermuxActivityRootViewGlobalLayoutListener() {
        getTermuxActivityRootView()
                .getViewTreeObserver()
                .addOnGlobalLayoutListener(getTermuxActivityRootView());
    }

    public void removeTermuxActivityRootViewGlobalLayoutListener() {
        if (getTermuxActivityRootView() != null)
            getTermuxActivityRootView()
                    .getViewTreeObserver()
                    .removeOnGlobalLayoutListener(getTermuxActivityRootView());
    }

    private void setTermuxTerminalViewAndClients() {
        mTermuxTerminalSessionActivityClient = new TermuxTerminalSessionActivityClient(this);
        mTermuxTerminalViewClient =
                new TermuxTerminalViewClient(this, mTermuxTerminalSessionActivityClient);
        mTerminalView = findViewById(R.id.terminal_view);
        mTerminalView.setTerminalViewClient(mTermuxTerminalViewClient);
        if (mTermuxTerminalViewClient != null) mTermuxTerminalViewClient.onCreate();
        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onCreate();
    }

    private void setTerminalToolbarView(Bundle savedInstanceState) {
        mTermuxTerminalExtraKeys =
                new TermuxTerminalExtraKeys(
                        this,
                        mTerminalView,
                        mTermuxTerminalViewClient,
                        mTermuxTerminalSessionActivityClient);
        final ViewPager vp = getTerminalToolbarViewPager();
        if (mPreferences.shouldShowTerminalToolbar()) vp.setVisibility(View.VISIBLE);
        ViewGroup.LayoutParams lp = vp.getLayoutParams();
        mTerminalToolbarDefaultHeight = lp.height;
        setTerminalToolbarHeight();
        String saved =
                savedInstanceState == null
                        ? null
                        : savedInstanceState.getString(ARG_TERMINAL_TOOLBAR_TEXT_INPUT);
        vp.setAdapter(new TerminalToolbarViewPager.PageAdapter(this, saved));
        vp.addOnPageChangeListener(new TerminalToolbarViewPager.OnPageChangeListener(this, vp));
        applyThemeToExtraKeys();
    }

    private void setTerminalToolbarHeight() {
        final ViewPager vp = getTerminalToolbarViewPager();
        if (vp == null) return;
        ViewGroup.LayoutParams lp = vp.getLayoutParams();
        int rows =
                mTermuxTerminalExtraKeys.getExtraKeysInfo() == null
                        ? 0
                        : mTermuxTerminalExtraKeys.getExtraKeysInfo().getMatrix().length;
        lp.height =
                Math.round(
                        mTerminalToolbarDefaultHeight
                                * rows
                                * mProperties.getTerminalToolbarHeightScaleFactor());
        vp.setLayoutParams(lp);
    }

    public boolean toggleTerminalToolbar() {
        final ViewPager vp = getTerminalToolbarViewPager();
        if (vp == null) return false;
        final boolean show = mPreferences.toogleShowTerminalToolbar();
        Logger.showToast(
                this,
                getString(
                        show
                                ? R.string.msg_enabling_terminal_toolbar
                                : R.string.msg_disabling_terminal_toolbar),
                true);
        vp.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            applyThemeToExtraKeys();
            if (isTerminalToolbarTextInputViewSelected())
                findViewById(R.id.terminal_toolbar_text_input).requestFocus();
        }
        return show;
    }

    private boolean isTerminalToolbarShowing() {
        final ViewPager vp = getTerminalToolbarViewPager();
        return vp != null && vp.getVisibility() == View.VISIBLE;
    }

    private void saveTerminalToolbarTextInput(Bundle out) {
        if (out == null) return;
        android.widget.EditText et = findViewById(R.id.terminal_toolbar_text_input);
        if (et != null && !et.getText().toString().isEmpty())
            out.putString(ARG_TERMINAL_TOOLBAR_TEXT_INPUT, et.getText().toString());
    }

    /* ========================================================= */
    /* ★ 扩展键栏主题联动                                        */
    /* ========================================================= */

    private void applyThemeToExtraKeys() {
        if (mExtraKeysView == null || mTermuxTerminalExtraKeys == null) return;
        Theme theme;
        try {
            theme = ThemeStore.get(this);
        } catch (Throwable t) {
            return;
        }

        mExtraKeysView.setButtonTextAllCaps(mProperties.shouldExtraKeysTextBeAllCaps());
        mExtraKeysView.reload(
                mTermuxTerminalExtraKeys.getExtraKeysInfo(), mTerminalToolbarDefaultHeight);
        mExtraKeysView.setBackground(
                theme.surface(this, theme.pillButtons() ? Theme.RADIUS_LARGE : Theme.RADIUS_SMALL));
        mExtraKeysView.applyTheme(
                theme.color(Theme.TEXT),
                theme.color(Theme.ON_ACCENT),
                theme.color(Theme.RAISED),
                theme.color(Theme.ACCENT),
                theme.radius(this, Theme.RADIUS_SMALL),
                theme.pillButtons(),
                theme.stroke(this),
                theme.color(Theme.OUTLINE));
    }

    /* ========================================================= */
    /* ★ 桥接方法                                                */
    /* ========================================================= */

    public void setCurrentSession(TerminalSession s) {
        mTermuxTerminalSessionActivityClient.setCurrentSession(s);
        if (mDrawerPanel != null) mDrawerPanel.notifySessionChanged(); // ★ 切换 session → 刷新 More 页
    }

    public void addNewSession(boolean failsafe, String name) {
        mTermuxTerminalSessionActivityClient.addNewSession(failsafe, name);
        if (mDrawerPanel != null) mDrawerPanel.notifySessionChanged(); // ★ 新建 session → 刷新 More 页
    }

    public void showNamedSessionDialog(boolean failsafe) {
        TextInputDialogUtils.textInput(
                TermuxActivity.this,
                R.string.title_create_named_session,
                null,
                R.string.action_create_named_session_confirm,
                t -> mTermuxTerminalSessionActivityClient.addNewSession(failsafe, t),
                R.string.action_new_session_failsafe,
                t -> mTermuxTerminalSessionActivityClient.addNewSession(true, t),
                -1,
                null,
                null);
    }

    public void resetSession(TerminalSession session) {
        if (session != null) {
            session.reset();
            showToast(getString(R.string.msg_terminal_reset), true);
            if (mTermuxTerminalSessionActivityClient != null)
                mTermuxTerminalSessionActivityClient.onResetTerminalSession();
            if (mDrawerPanel != null) mDrawerPanel.notifySessionChanged(); // ★ 重置终端 → 刷新 More 页
        }
    }

    public void confirmKill(TerminalSession session) {
        if (session == null) return;
        new AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setMessage(R.string.title_confirm_kill_process)
                .setPositiveButton(
                        android.R.string.yes,
                        (d, w) -> {
                            d.dismiss();
                            session.finishIfRunning();
                            if (mDrawerPanel != null)
                                mDrawerPanel.notifySessionChanged(); // ★ 杀进程 → 刷新 More 页
                        })
                .setNegativeButton(android.R.string.no, null)
                .show();
    }

    @SuppressWarnings("rawtypes")
    public void closeSession(TerminalSession session) {
        if (session == null) return;
        TermuxService service = getTermuxService();
        if (service == null) return;
        int idx = service.getIndexOfSession(session);
        session.finishIfRunning();
        final int fidx = idx;
        mTerminalView.postDelayed(
                () -> {
                    session.write("\n");
                    service.removeTermuxSession(session);
                    int n = service.getTermuxSessionsSize();
                    if (n == 0) finishActivityIfNotFinishing();
                    else {
                        int newIdx = Math.max(0, Math.min(fidx, n - 1));
                        Object o = service.getTermuxSession(newIdx);
                        if (o
                                instanceof
                                com.termux.shared.termux.shell.command.runner.terminal
                                        .TermuxSession) {
                            com.termux.shared.termux.shell.command.runner.terminal.TermuxSession
                                    next =
                                            (com.termux.shared.termux.shell.command.runner.terminal
                                                            .TermuxSession)
                                                    o;
                            if (next.getTerminalSession() != null) {
                                mTerminalView.attachSession(next.getTerminalSession());
                                mTermuxTerminalSessionActivityClient.setCurrentSession(
                                        next.getTerminalSession());
                            }
                        }
                    }
                    mTerminalView.post(
                            () -> {
                                if (mComposeTabBar != null) {
                                    mComposeTabBar.ensureVisible();
                                    mComposeTabBar.render();
                                }
                                if (mDrawerPanel != null)
                                    mDrawerPanel.notifySessionChanged(); // ★ 关闭 session → 刷新 More 页
                            });
                },
                10);
    }

    public boolean dispatchContextMenuAction(int id) {
        if (mContextMenu == null) return false;
        return mContextMenu.dispatchById(id);
    }

    public boolean hasCurrentSession() {
        return getCurrentSession() != null;
    }

    @Nullable
    public TerminalContextMenu getTerminalContextMenu() {
        return mContextMenu;
    }

    /* ========================================================= */
    /* ★ 菜单入口                                                */
    /* ========================================================= */

    private void setupTerminalLongPress() {
        if (mTerminalView == null) return;
        mTerminalView.setLongClickable(true);
        mTerminalView.setOnLongClickListener(
                v -> {
                    openDrawerTab(TAB_MORE);
                    return true;
                });
        mTerminalView.setOnMoreMenuRequested(() -> openDrawerTab(TAB_MORE));
    }

    /* ========================================================= */
    /* 样式 / 权限 / 杂项                                        */
    /* ========================================================= */

    private void showStylingDialog() {
        Intent i = new Intent();
        i.setClassName(
                TermuxConstants.TERMUX_STYLING_PACKAGE_NAME,
                TermuxConstants.TERMUX_STYLING_APP.TERMUX_STYLING_ACTIVITY_NAME);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException | IllegalArgumentException e) {
            new AlertDialog.Builder(this)
                    .setMessage(getString(R.string.error_styling_not_installed))
                    .setPositiveButton(
                            R.string.action_styling_install,
                            (d, w) ->
                                    ActivityUtils.startActivity(
                                            this,
                                            new Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse(
                                                            TermuxConstants
                                                                    .TERMUX_STYLING_FDROID_PACKAGE_URL))))
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        }
    }

    public void requestStoragePermission(boolean callback) {
        final int rc = callback ? -1 : PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION;
        new Thread(
                        () -> {
                            if (isDestroyed() || mIsInvalidState) return;
                            if (PermissionUtils
                                    .checkAndRequestLegacyOrManageExternalStoragePermission(
                                            TermuxActivity.this, rc, !callback)) {
                                if (callback)
                                    Logger.logInfoAndShowToast(
                                            TermuxActivity.this,
                                            LOG_TAG,
                                            getString(
                                                    com.termux.shared.R.string
                                                            .msg_storage_permission_granted_on_request));
                                TermuxInstaller.setupStorageSymlinks(TermuxActivity.this);
                            } else if (callback) {
                                Logger.logInfoAndShowToast(
                                        TermuxActivity.this,
                                        LOG_TAG,
                                        getString(
                                                com.termux.shared.R.string
                                                        .msg_storage_permission_not_granted_on_request));
                            }
                        })
                .start();
    }

    @Override
    protected void onActivityResult(int rc, int res, @Nullable Intent data) {
        super.onActivityResult(rc, res, data);
        if (rc == PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION) requestStoragePermission(true);
    }

    @Override
    public void onRequestPermissionsResult(int rc, @NonNull String[] p, @NonNull int[] g) {
        super.onRequestPermissionsResult(rc, p, g);
        if (rc == PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION) requestStoragePermission(true);
    }

    /* ================= 访问器 ================= */

    public int getNavBarHeight() {
        return mNavBarHeight;
    }

    public TermuxActivityRootView getTermuxActivityRootView() {
        return mTermuxActivityRootView;
    }

    public View getTermuxActivityBottomSpaceView() {
        return mTermuxActivityBottomSpaceView;
    }

    public ExtraKeysView getExtraKeysView() {
        return mExtraKeysView;
    }

    public TermuxTerminalExtraKeys getTermuxTerminalExtraKeys() {
        return mTermuxTerminalExtraKeys;
    }

    public void setExtraKeysView(ExtraKeysView v) {
        mExtraKeysView = v;
    }

    public DrawerLayout getDrawer() {
        return (DrawerLayout) findViewById(R.id.drawer_layout);
    }

    public ViewPager getTerminalToolbarViewPager() {
        return (ViewPager) findViewById(R.id.terminal_toolbar_view_pager);
    }

    public float getTerminalToolbarDefaultHeight() {
        return mTerminalToolbarDefaultHeight;
    }

    public boolean isTerminalViewSelected() {
        return getTerminalToolbarViewPager().getCurrentItem() == 0;
    }

    public boolean isTerminalToolbarTextInputViewSelected() {
        return getTerminalToolbarViewPager().getCurrentItem() == 1;
    }

    public void termuxSessionListNotifyUpdated() {
        if (mComposeTabBar != null) mComposeTabBar.render();
    }

    public boolean isVisible() {
        return mIsVisible;
    }

    public boolean isOnResumeAfterOnCreate() {
        return mIsOnResumeAfterOnCreate;
    }

    public boolean isActivityRecreated() {
        return mIsActivityRecreated;
    }

    public TermuxService getTermuxService() {
        return mTermuxService;
    }

    public TerminalView getTerminalView() {
        return mTerminalView;
    }

    @Nullable
    public TerminalSession getCurrentSession() {
        return mTerminalView != null ? mTerminalView.getCurrentSession() : null;
    }

    public TermuxTerminalViewClient getTermuxTerminalViewClient() {
        return mTermuxTerminalViewClient;
    }

    public TermuxTerminalSessionActivityClient getTermuxTerminalSessionClient() {
        return mTermuxTerminalSessionActivityClient;
    }

    /** ★ Compose 版 TabBar 访问器（替代旧 getSessionTabBar） */
    @Nullable
    public SessionTabBarCompose getComposeTabBar() {
        return mComposeTabBar;
    }

    public void renderTabBar() {
        if (mComposeTabBar != null) mComposeTabBar.render();
    }

    public TermuxAppSharedPreferences getPreferences() {
        return mPreferences;
    }

    public TermuxAppSharedProperties getProperties() {
        return mProperties;
    }

    public static void updateTermuxActivityStyling(Context ctx, boolean recreate) {
        Intent i = new Intent(TERMUX_ACTIVITY.ACTION_RELOAD_STYLE);
        i.putExtra(TERMUX_ACTIVITY.EXTRA_RECREATE_ACTIVITY, recreate);
        ctx.sendBroadcast(i);
    }

    private void registerTermuxActivityBroadcastReceiver() {
        IntentFilter f = new IntentFilter();
        f.addAction(TERMUX_ACTIVITY.ACTION_NOTIFY_APP_CRASH);
        f.addAction(TERMUX_ACTIVITY.ACTION_RELOAD_STYLE);
        f.addAction(TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS);
        registerReceiver(mTermuxActivityBroadcastReceiver, f);
    }

    private void unregisterTermuxActivityBroadcastReceiver() {
        unregisterReceiver(mTermuxActivityBroadcastReceiver);
    }

    private void fixBroadcastIntent(Intent i) {
        if (i == null) return;
        if ("storage".equals(i.getStringExtra(TERMUX_ACTIVITY.EXTRA_RELOAD_STYLE))) {
            i.removeExtra(TERMUX_ACTIVITY.EXTRA_RELOAD_STYLE);
            i.setAction(TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS);
        }
    }

    class TermuxActivityBroadcastReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context ctx, Intent i) {
            if (i == null || !mIsVisible) return;
            fixBroadcastIntent(i);
            switch (i.getAction()) {
                case TERMUX_ACTIVITY.ACTION_NOTIFY_APP_CRASH:
                    TermuxCrashUtils.notifyAppCrashFromCrashLogFile(ctx, LOG_TAG);
                    break;
                case TERMUX_ACTIVITY.ACTION_RELOAD_STYLE:
                    reloadActivityStyling(
                            i.getBooleanExtra(TERMUX_ACTIVITY.EXTRA_RECREATE_ACTIVITY, true));
                    break;
                case TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS:
                    requestStoragePermission(false);
                    break;
                default:
                    break;
            }
        }
    }

    private void reloadActivityStyling(boolean recreate) {
        if (mProperties != null) {
            reloadProperties();
            TermuxThemeUtils.setAppNightMode(mProperties.getNightMode());
        }
        setMargins();
        setTerminalToolbarHeight();
        FileReceiverActivity.updateFileReceiverActivityComponentsState(this);
        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onReloadActivityStyling();
        if (mTermuxTerminalViewClient != null) mTermuxTerminalViewClient.onReloadActivityStyling();

        applyThemeToExtraKeys();
        applyThemeToUi();
        if (mComposeTabBar != null) mComposeTabBar.render();

        if (recreate) {
            Logger.logDebug(LOG_TAG, "Recreating activity");
            recreate();
        }
    }

    public static void startTermuxActivity(@NonNull Context ctx) {
        ActivityUtils.startActivity(ctx, newInstance(ctx));
    }

    public static Intent newInstance(@NonNull Context ctx) {
        Intent i = new Intent(ctx, TermuxActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    @SuppressLint("RtlHardcoded")
    @Override
    public void onBackPressed() {
        if (mComposeTabBar != null && mComposeTabBar.onBackPressed()) return;
        if (getDrawer().isDrawerOpen(Gravity.LEFT)) {
            getDrawer().closeDrawers();
            return;
        }
        finishActivityIfNotFinishing();
    }

    public void finishActivityIfNotFinishing() {
        if (!isFinishing()) finish();
    }

    public void showToast(String text, boolean longDur) {
        if (text == null || text.isEmpty()) return;
        if (mLastToast != null) mLastToast.cancel();
        mLastToast = Toast.makeText(this, text, longDur ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT);
        mLastToast.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, dp(48));
        mLastToast.show();
    }

    private int dp(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
