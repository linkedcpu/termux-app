package com.termux.app.terminal.theme;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.termux.app.TermuxActivity;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * 左抽屉「主题」页：通用合成器（配色 × 形状 × 材质 × 动效）。
 *
 * <p>★★★ 美化 Tab 版（在 Tab 版基础上做视觉升级）：
 * <ul>
 *   <li>页眉（灯点 + termux 标题 + 点按应用胶囊 + 分隔线）已移除，顶部渐变条直接贴顶并做顶部圆角裁切</li>
 *   <li>① Tab 胶囊轨道 + 滑动高亮块：选中态是一个跟随点击平滑位移的亮色胶囊，不再硬跳</li>
 *   <li>③ Tab 切换淡入位移动画：切出淡出上移、切入淡入归位（View.animate，无第三方库）</li>
 *   <li>⑥ Tab 摘要角标：每个 Tab 文字下方一行 9sp 极淡摘要（石墨·85% / 圆角50% …）</li>
 *   <li>② 视觉规格统一：预览卡 14 / Tab 轨道 12 / 单元格 6 三级圆角语言；预览卡叠极淡内阴影</li>
 *   <li>⑤ 形状实时预览条：形状页顶部一条随圆角/描边实时变形的横条，比文字胶囊直观</li>
 *   <li>逻辑（手风琴 / 随机 / 强度 / 透明度 / 预览 / 应用）与 v7.4 完全一致，未改一行</li>
 * </ul>
 */
public final class ThemePage {
    private final TermuxActivity mActivity;
    private Theme mTheme;
    private int mColorText;
    private int mColorAccent;

    private int mPickColor = 0;
    private int mPickShape = 0;
    private int mPickTexture = 0;
    private int mPickMotion = 0;
    private int mPickAlpha = ThemeStore.DEFAULT_ALPHA;
    private SeekBar mAlphaBar;

    private GradientDrawable mPreviewCard;
    private GradientDrawable mPreviewCardBox;
    private View mPreviewBox;
    private View mPreviewTex;
    private View mPreviewSwatch;
    private TextView mPreviewGlyph;
    private TextView mPreviewLabel;
    private TextView mPreviewInfo;
    private TextView mPreviewHint;

    private int mExpanded = -1;

    private LinearLayout mPageRoot;
    private GridLayout[] mGrids = new GridLayout[4];
    private int mGridUniH = 0;
    private TextView[] mGridTitles = new TextView[4];
    private TextView[] mGridToggles = new TextView[4];

    /* ================= Tab 相关字段 ================= */
    private int mTabIndex = 0;
    private LinearLayout mTabBar;
    private FrameLayout mTabContent;
    private final LinearLayout[] mTabPages = new LinearLayout[4];
    private final TextView[] mTabViews = new TextView[4];     // Tab 主文字
    private final TextView[] mTabSubs = new TextView[4];      // ⑥ Tab 摘要角标
    private View mTabThumb;
    private FrameLayout mTabStack;                                   // ① 滑动高亮块
    private final int[] mTabTextW = new int[4];               // 每个 Tab 文字测量宽（thumb 定位用）
    private static final String[] TAB_NAMES = { "配色", "形状", "材质", "动效" };
    /* ===== 继续美化：跟手按压 / 网格呼吸 / 形状预览条 / 顶部渐变条 ===== */
    private final TextView[] mTabMainViews = new TextView[4];                // 主文字（缩放呼吸用）
    private View mShapeBar;          // ⑤ 形状预览条外层（渐变描边用，复用 syncShapePreviewBar）
    private View mTopAccentBar;                                              // ② 预览卡顶部渐变条

    /* ⑤ 形状实时预览条 */
    private GradientDrawable mShapePreviewBar;
    private static final int SHAPE_PREVIEW_H_DP = 26;

    private static final Random RANDOM = new Random();

    public ThemePage(@NonNull TermuxActivity activity) {
        mActivity = activity;
        applyColors();
    }

    public void reloadTheme() {
        applyColors();
    }

    public void render(@NonNull LinearLayout page) {
        mPageRoot = page;
        for (int i = 0; i < 4; i++) { mGridTitles[i] = null; mGridToggles[i] = null; }
        restorePick();
        page.addView(makeSectionTitle("主题合成", this::randomAll));
        page.addView(makeComposer());
    }

    private void restorePick() {
        int[] pick = ThemeStore.customPick(mActivity);
        if (pick == null || pick.length < 4 || pick[0] < 0) return;
        mPickColor = Math.max(0, Math.min(ThemeStore.colorCount() - 1, pick[0]));
        mPickShape = Math.max(0, Math.min(ThemeStore.shapeCount() - 1, pick[1]));
        mPickTexture = Math.max(0, Math.min(ThemeTexture.KIND_COUNT, pick[2]));
        mPickMotion = Math.max(0, Math.min(ThemeStore.motionCount() - 1, pick[3]));
        mPickAlpha = ThemeStore.customAlpha(mActivity);
        if (pick.length >= 5) {
            float st = ThemeStore.storeToFloatPublic(pick[4]);
            int lo = Math.round(ThemeStore.MIN_STRENGTH * 100f);
            int hi = Math.round(ThemeStore.MAX_STRENGTH * 100f);
            mStrength[2] = Math.max(lo, Math.min(hi, Math.round(st * 100f)));
        }
        if (pick.length > ThemeStore.PICK_PILL) {
            mStrength[1] = Math.max(0, Math.min(100, pick[ThemeStore.PICK_CORNER]));
            mStrength[4] = Math.max(0, Math.min(100, pick[ThemeStore.PICK_STROKE]));
            if (pick[ThemeStore.PICK_PILL] == 1) mStrength[1] = 100;
        }
    }

    /* ================= 合成器 ================= */
    private void randomAll() {
        randomPickSilent(ThemeStore.colorItems().size(), 0, i -> mPickColor = i);
        mStrength[DIM_CORNER] = RANDOM.nextInt(101);
        mStrength[DIM_STROKE] = RANDOM.nextInt(101);
        randomPickSilent(gridCellCount(2), 2, i -> mPickTexture = i);
        int mc = ThemeStore.motionCount();
        randomPickSilent(Math.max(1, mc - 1), 3, i -> mPickMotion = i + 1);
        int lo = Math.round(ThemeStore.MIN_STRENGTH * 100f);
        int hi = Math.round(ThemeStore.MAX_STRENGTH * 100f);
        mStrength[2] = lo + RANDOM.nextInt(Math.max(1, hi - lo + 1));
        mStrength[3] = ThemeStore.motionPct();
        sanityAlphaWithColor();
        syncSliderProgress();
        rebuildGrids();
        refreshPreview();
    }

    private void syncSliderProgress() {
        for (int i = 0; i < mBars.length; i++) {
            SeekBar b = mBars[i];
            if (b != null) b.setProgress(progressOf(i));
            syncSliderLabel(i);
        }
    }

    private View makeComposer() {
        LinearLayout box = new LinearLayout(mActivity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(6), dp(6), dp(6), dp(8));

        /* ===== 预览卡（终端窗口） ===== */
        LinearLayout card = new LinearLayout(mActivity);
        card.setOrientation(LinearLayout.VERTICAL);
        mPreviewCardBox = new GradientDrawable();
        mPreviewCardBox.setCornerRadius(dp(14));
        mPreviewCardBox.setColor(isDarkColor(mColorText) ? 0x12ffffff : 0x12000000);
        mPreviewCardBox.setStroke(dp(1), alphaColor(mColorAccent, 0x4D));
        card.setBackground(mPreviewCardBox);
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription("应用合成主题");
        card.setOnClickListener(v -> {
            applyCustom();
            ThemeMotion.playDemo(v,
                    ThemeStore.motionAt(mPickMotion, mStrength[DIM_MOTION]),
                    mStrength[DIM_MOTION]);
        });
        // 页眉移除后：卡片裁剪子视图，保证顶部渐变条两端贴合 14dp 圆角，不溢出毛刺
        card.setClipToOutline(true);
        mPreviewBox = card;

        // 顶部渐变彩条已移除（页眉 + 彩条均去掉，卡片内容区直接从顶部开始）

        LinearLayout preview = new LinearLayout(mActivity);
        preview.setOrientation(LinearLayout.HORIZONTAL);
        preview.setGravity(Gravity.CENTER_VERTICAL);
        preview.setPadding(dp(12), dp(11), dp(12), dp(12));

        LinearLayout texts = new LinearLayout(mActivity);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(Gravity.START | Gravity.TOP);

        // 标题行：名称 + 「点按应用」提示文字（纯提示，不占点击）
        LinearLayout labelRow = new LinearLayout(mActivity);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);

        mPreviewLabel = new TextView(mActivity);
        mPreviewLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        mPreviewLabel.setTypeface(Typeface.DEFAULT_BOLD);
        mPreviewLabel.setTextColor(mColorText);
        mPreviewLabel.setIncludeFontPadding(false);
        labelRow.addView(mPreviewLabel,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        mPreviewInfo = new TextView(mActivity);
        mPreviewInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        mPreviewInfo.setTextColor(mColorText);
        mPreviewInfo.setAlpha(0.78f);
        mPreviewInfo.setLineSpacing(0, 1.22f);
        mPreviewInfo.setIncludeFontPadding(false);
        mPreviewInfo.setSingleLine(false);
        mPreviewInfo.setMaxLines(6);

        texts.addView(labelRow,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        texts.addView(mPreviewInfo);
        preview.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        // 右侧列：提示文字在上，色块在下
        LinearLayout swatchCol = new LinearLayout(mActivity);
        swatchCol.setOrientation(LinearLayout.VERTICAL);
        swatchCol.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);

        TextView applyHint = new TextView(mActivity);
        applyHint.setText("点按应用");
        applyHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 7.5f);
        applyHint.setTextColor(mColorAccent);
        applyHint.setAlpha(0.5f);
        applyHint.setIncludeFontPadding(false);
        applyHint.setPadding(0, 0, 0, dp(3));
        swatchCol.addView(applyHint,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout swatch = new LinearLayout(mActivity);
        swatch.setOrientation(LinearLayout.VERTICAL);
        swatch.setGravity(Gravity.CENTER);
        swatch.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        mPreviewCard = new GradientDrawable();
        mPreviewCard.setCornerRadius(dp(10));
        mPreviewCard.setStroke(SWATCH_STROKE_MIN, alphaColor(mColorAccent, 0x8C));
        swatch.setBackground(mPreviewCard);
        mPreviewTex = new View(mActivity);
        swatch.addView(mPreviewTex,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mPreviewGlyph = new TextView(mActivity);
        mPreviewGlyph.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        mPreviewGlyph.setTypeface(Typeface.DEFAULT_BOLD);
        mPreviewGlyph.setIncludeFontPadding(false);
        mPreviewGlyph.setGravity(Gravity.CENTER);
        swatch.addView(mPreviewGlyph,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        swatchCol.addView(swatch,
                new LinearLayout.LayoutParams(dp(46), dp(46)));
        preview.addView(swatchCol);
        mPreviewSwatch = swatch;
        // 色块不拦截触摸：不设任何 listener、不改 clickable，
        // 事件自然冒泡到父级 card 的 OnClickListener（点色块=点卡片）。
        // 注意：切勿再调用 swatch.setOnTouchListener(null)，
        // 那会把 mOnTouchListener 标记置为“已启用”，反而吞掉事件导致卡片点不动。
        card.addView(preview);

        box.addView(card);

        /* ===== ★Tab 栏 + 内容区 ===== */
        box.addView(makeTabBar());
        mTabContent = new ShrinkFrame(mActivity);
        box.addView(mTabContent,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 配色页
        mTabPages[0] = new LinearLayout(mActivity);
        mTabPages[0].setOrientation(LinearLayout.VERTICAL);
        mTabPages[0].addView(makeGridTitle("配色", 0));
        mTabPages[0].addView(slotGrid(0));
        mTabPages[0].addView(makeSliderRow(SLIDER_LABELS[0], 0));

        // 形状页（⑤ 实时预览条 + 圆角/描边滑块）
        mTabPages[1] = new LinearLayout(mActivity);
        mTabPages[1].setOrientation(LinearLayout.VERTICAL);
        mTabPages[1].addView(makeShapeSection());

        // 材质页
        mTabPages[2] = new LinearLayout(mActivity);
        mTabPages[2].setOrientation(LinearLayout.VERTICAL);
        mTabPages[2].addView(makeGridTitle("材质", 2));
        mTabPages[2].addView(slotGrid(2));
        mTabPages[2].addView(makeSliderRow(SLIDER_LABELS[2], 2));

        // 动效页
        mTabPages[3] = new LinearLayout(mActivity);
        mTabPages[3].setOrientation(LinearLayout.VERTICAL);
        mTabPages[3].addView(makeGridTitle("动效", 3));
        mTabPages[3].addView(slotGrid(3));
        mTabPages[3].addView(makeSliderRow(SLIDER_LABELS[3], 3));

        for (int i = 0; i < 4; i++) {
            mTabContent.addView(mTabPages[i],
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // 底部脚注
        TextView foot = new TextView(mActivity);
        foot.setText("Termux · " + appVersion() + "   合成你的专属终端");
        foot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
        foot.setTextColor(mColorText);
        foot.setAlpha(0.28f);
        foot.setGravity(Gravity.CENTER);
        foot.setIncludeFontPadding(false);
        foot.setPadding(0, dp(10), 0, dp(2));
        box.addView(foot);

        rebuildGrids();
        refreshPreview();
        // 首帧先无动画定位 thumb（等 layout 完成后拿得到宽度）
        mTabBar.post(() -> { moveThumbTo(mTabIndex, false); updateTabStyle(); });
        switchTab(0, false);
        return box;
    }

    /* ================= ★Tab 栏（滑动高亮胶囊 + 摘要角标） ================= */
    private View makeTabBar() {
        mTabBar = new LinearLayout(mActivity);
        mTabBar.setOrientation(LinearLayout.HORIZONTAL);
        mTabBar.setPadding(dp(6), dp(8), dp(6), dp(4));

        // 外层轨道（圆角 12，与预览卡 14 构成层级）
        LinearLayout track = new LinearLayout(mActivity);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setGravity(Gravity.CENTER_VERTICAL);
        // ★左右内边距压到 2dp：四个 Tab 等分屏宽，省下的空间全给文字
        track.setPadding(dp(2), dp(3), dp(2), dp(3));
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setCornerRadius(dp(12));
        trackBg.setColor(isDarkColor(mColorText) ? 0x0FFFFFFF : 0x08000000);
        track.setBackground(trackBg);

        // 滑动高亮块：直接放进 stack（FrameLayout），与 tabsRow 重叠；初始宽 0，交给 moveThumbTo
        mTabThumb = new View(mActivity);
        GradientDrawable thumbBg = new GradientDrawable();
        thumbBg.setCornerRadius(dp(9));
        thumbBg.setColor(alphaColor(mColorAccent, 0x26));
        thumbBg.setStroke(dp(1), alphaColor(mColorAccent, 0x59));
        mTabThumb.setBackground(thumbBg);
        mTabThumb.setAlpha(0f);

        // 叠放容器：thumb 垫底，tabsRow 在上（后加的在上层）
        FrameLayout stack = new FrameLayout(mActivity);
        mTabStack = stack;
        stack.addView(mTabThumb, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));

        // 四个 Tab（主文字 + 摘要）
        LinearLayout tabsRow = new LinearLayout(mActivity);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(mActivity);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            // ★横向 padding 归零：宽度完全由 weight 等分决定，避免 padding 吃掉文字空间
            cell.setPadding(0, dp(6), 0, dp(5));
            cell.setClickable(true);
            cell.setFocusable(true);
            cell.setOnClickListener(v -> switchTab(idx, true));
            ThemeMotion.attach(cell, mTheme);

            TextView main = new TextView(mActivity);
            main.setText(TAB_NAMES[i]);
            main.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            main.setGravity(Gravity.CENTER);
            main.setIncludeFontPadding(false);
            main.setMaxLines(1);
            // 主文字只有 2 字，正常不会截断；极端窄屏走自动缩字号而非省略号
            applyTabAutoSize(main, 11.5f, 9f);
            cell.addView(main,
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            mTabMainViews[i] = main;

            TextView sub = new TextView(mActivity);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
            sub.setGravity(Gravity.CENTER);
            sub.setIncludeFontPadding(false);
            sub.setAlpha(0.55f);
            sub.setMaxLines(1);
            // ★不设 ellipsize：改用 AutoSize 把长摘要（如「薄荷雪顶·100%」）整条压进一行，
            //   宁可字小一点也不出现「薄荷雪…」这种半截文案
            applyTabAutoSize(sub, 8f, 5.5f);
            cell.addView(sub,
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            mTabViews[i] = main;
            mTabSubs[i] = sub;
            tabsRow.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }

        // tabsRow 盖在 thumb 之上（后加 → 上层，可点击）
        stack.addView(tabsRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        track.addView(stack, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        mTabBar.addView(track, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        refreshTabSubs();
        return mTabBar;
    }

    /** ① 把高亮块平滑移到第 idx 个 Tab */
    private void moveThumbTo(int idx, boolean animate) {
        if (mTabThumb == null || mTabStack == null) return;
        View cell = (View) mTabViews[idx].getParent();
        if (cell == null || cell.getWidth() == 0 || mTabStack.getHeight() == 0) {
            // 还没测量完，下一帧再来
            mTabThumb.post(() -> moveThumbTo(idx, animate));
            return;
        }
        // cell 相对 stack 的坐标：cell 的 left/top 是相对 tabsRow，tabsRow 与 stack 同宽同高、top=0，
        // 故横向直接用 cell.getLeft()；纵向取 cell 中心对齐，thumb 高度略小于 cell 更像“胶囊轨道”
        int left = cell.getLeft();
        int w = cell.getWidth();
        int h = cell.getHeight();
        int top = cell.getTop();
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) mTabThumb.getLayoutParams();
        if (!animate) {
            lp.width = w; lp.height = h;
            lp.setMargins(left, top, 0, 0);
            lp.gravity = Gravity.TOP | Gravity.START;
            mTabThumb.setLayoutParams(lp);
            mTabThumb.setAlpha(1f);
        } else {
            lp.gravity = Gravity.TOP | Gravity.START;
            mTabThumb.setLayoutParams(lp);
            mTabThumb.animate().cancel();
            mTabThumb.animate().alpha(1f).setDuration(120).start();
            animateThumbBounds(left, top, w, h);
        }
    }

    /** @deprecated 已改用 cell.getTop()（tabsRow 与 stack 同高同原点），保留空壳避免旧引用报错 */
    private int stackTopOffset(View cell) {
        return cell != null ? cell.getTop() : 0;
    }

    private void animateThumbBounds(int toL, int toT, int toW, int toH) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) mTabThumb.getLayoutParams();
        final int fromL = lp.leftMargin, fromT = lp.topMargin, fromW = lp.width, fromH = lp.height;
        if (fromW == 0) { lp.leftMargin = toL; lp.topMargin = toT; lp.width = toW; lp.height = toH;
            mTabThumb.setLayoutParams(lp); return; }
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(200);
        va.setInterpolator(new AccelerateDecelerateInterpolator());
        va.addUpdateListener(a -> {
            float f = (Float) a.getAnimatedValue();
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) mTabThumb.getLayoutParams();
            p.leftMargin = fromL + Math.round((toL - fromL) * f);
            p.topMargin = fromT + Math.round((toT - fromT) * f);
            p.width = fromW + Math.round((toW - fromW) * f);
            p.height = fromH + Math.round((toH - fromH) * f);
            mTabThumb.setLayoutParams(p);
        });
        va.start();
    }

    /** ⑥ 刷新四个 Tab 的摘要角标 */
    private void refreshTabSubs() {
        if (mTabSubs[0] == null) return;
        // ★摘要文案精简：去掉「 · 」两侧空格，用极窄分隔「·」，
        //   配合 AutoSize 保证「薄荷雪顶·100%」这类长串也能整条显示，不被截成「薄荷雪…」
        mTabSubs[0].setText(shortColorName(mPickColor) + "·" + pct(mPickAlpha));
        mTabSubs[1].setText(isPill() ? "胶囊" : (mStrength[DIM_CORNER] == 0 ? "直角" : "圆角" + pct(mStrength[DIM_CORNER])));
        mTabSubs[2].setText(labelAt(2, mPickTexture) + (mPickTexture != 0 ? "·" + pct(mStrength[DIM_TEXTURE]) : ""));
        mTabSubs[3].setText(labelAt(3, mPickMotion) + (mPickMotion > 0 ? "·" + pct(mStrength[DIM_MOTION]) : ""));
        // ★低版本需要手动重排缩字号；API 26+ 由 aut size 自动处理
        for (TextView s : mTabSubs) reflowTabSub(s);
    }

    private String shortColorName(int idx) {
        String n = ThemeStore.colorsAt(idx).displayName;
        if (n == null || n.isEmpty()) return "—";
        // ★配色名压到 2~3 字：「薄荷雪顶」→「薄荷」，「露水玻璃」→「露水」
        //   摘要行空间只有 1/4 屏宽，3 字 + 百分比就会溢出
        return n.length() <= 2 ? n : n.substring(0, 2);
    }

    /**
     * ★Tab 文字自动缩字号：优先走 TextView 原生 aut size（API 26+），
     *   低版本回退到 post 后二分测量。保证长摘要整条显示而不是被省略号截断。
     *
     * @param maxSp 理想字号；@param minSp 兜底最小字号（低于此才允许截断）
     */
    private void applyTabAutoSize(TextView tv, float maxSp, float minSp) {
        if (tv == null) return;
        tv.setMaxLines(1);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            tv.setAutoSizeTextTypeUniformWithConfiguration(
                    Math.round(minSp), Math.round(maxSp), 1, TypedValue.COMPLEX_UNIT_SP);
            return;
        }
        // —— 低版本回退：等布局完成后测宽，超了就逐磅缩小 ——
        tv.post(() -> {
            float size = maxSp;
            float textW = tv.getPaint().measureText(tv.getText().toString());
            float avail = tv.getMeasuredWidth() - tv.getPaddingLeft() - tv.getPaddingRight();
            if (avail <= 0) avail = tv.getWidth();
            if (avail <= 0) return;
            while (textW > avail && size > minSp) {
                size -= 0.5f;
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
                textW = tv.getPaint().measureText(tv.getText().toString());
            }
        });
    }

    /** 摘要文案变化后主动触发一次低版本回退重排（API 26+ 由系统自动处理） */
    private void reflowTabSub(TextView tv) {
        if (tv == null || android.os.Build.VERSION.SDK_INT >= 26) return;
        applyTabAutoSize(tv, 8f, 5.5f);
    }

    private void switchTab(int idx) { switchTab(idx, true); }

    /** 最近一次成功切换的时刻，用于防抖（毫秒） */
    private long mLastSwitchAt = 0;

    private void switchTab(int idx, boolean animate) {
        int safe = Math.max(0, Math.min(3, idx));
        boolean changed = (safe != mTabIndex);
        // 防抖：120ms 内的重复触发直接吞掉，避免双触发把动画打断成“看起来没切”
        long now = android.os.SystemClock.uptimeMillis();
        if (changed && now - mLastSwitchAt < 120) return;
        if (changed) mLastSwitchAt = now;
        mTabIndex = safe;
        moveThumbTo(safe, animate && changed);
        for (int i = 0; i < 4; i++) {
            if (mTabPages[i] == null) continue;
            boolean on = (i == mTabIndex);
            if (on) {
                mTabPages[i].animate().cancel();
                mTabPages[i].setVisibility(View.VISIBLE);
                if (animate && changed) {
                    mTabPages[i].setAlpha(0f);
                    mTabPages[i].setTranslationY(dp(6));
                    mTabPages[i].animate().cancel();
                    mTabPages[i].animate().alpha(1f).translationY(0f)
                            .setDuration(150).setInterpolator(new AccelerateDecelerateInterpolator()).start();
                } else {
                    mTabPages[i].setAlpha(1f);
                    mTabPages[i].setTranslationY(0f);
                }
            } else {
                if (animate && changed && mTabPages[i].getVisibility() == View.VISIBLE) {
                    final View out = mTabPages[i];
                    out.animate().cancel();
                    out.setTag(null);
                    out.setTag("leaving");
                    out.animate().alpha(0f).translationY(dp(-6)).setDuration(90)
                            .withEndAction(() -> {
                                // 只有仍在离场状态才真正 GONE，防止被后续切入覆盖
                                if (out.getTag() == null || !"leaving".equals(out.getTag())) return;
                                out.setVisibility(View.GONE);
                                out.setTag(null);
                            }).start();
                } else {
                    mTabPages[i].setVisibility(View.GONE);
                }
            }
        }
        updateTabStyle();
        syncGridTitles();
        // ★ 动效页(cell 自动试播)离场即停并归位，回场重播选中项，避免后台空转/残留歪斜
        if (changed) {
            if (safe != 3) {
                stopGridDemos(3);
            } else {
                GridLayout mg = mGrids[3];
                if (mg != null) refreshGridSelection(3, mg, readPick(3));
            }
        }
    }

    private void updateTabStyle() {
        for (int i = 0; i < 4; i++) {
            TextView t = mTabViews[i];
            TextView s = mTabSubs[i];
            if (t == null) continue;
            boolean on = (i == mTabIndex);
            t.setTextColor(on ? mColorAccent : mColorText);
            t.setAlpha(on ? 1f : 0.5f);
            t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            if (s != null) {
                s.setTextColor(on ? mColorAccent : mColorText);
                s.setAlpha(on ? 0.85f : 0.4f);
            }
        }
    }

    /* ===== ① 跟手按压：已移除 =====
     * 原实现给每个 Tab cell 挂了 OnTouchListener 做「高亮块跟手偏移 + UP 时 performClick」，
     * 会与 cell 自身的 OnClickListener 形成双触发，且滑动出边界后拿不到 UP/CANCEL，
     * 导致 tracking 状态残留、后续点击被误判为拖动。现改为只保留 OnClickListener，
     * 按压反馈交给 cell 的 pressed state 与高亮块滑动动画，切换稳定优先。 */

    /** ③ 切到的 Tab 主文字做一次轻微缩放呼吸 */
    private void bumpTabText(int idx) {
        TextView t = mTabMainViews[idx];
        if (t == null) return;
        t.animate().cancel();
        t.setScaleX(1f); t.setScaleY(1f);
        t.animate().scaleX(1.12f).scaleY(1.12f).setDuration(90)
                .withEndAction(() -> t.animate().scaleX(1f).scaleY(1f).setDuration(110).start()).start();
    }

    /** ④ 网格单元格选中时轻微 pop 一下（呼吸） */
    private void bumpCell(View cell) {
        if (cell == null) return;
        cell.animate().cancel();
        cell.setScaleX(1f); cell.setScaleY(1f);
        cell.clearAnimation();
        cell.animate().scaleX(1.05f).scaleY(1.05f).setDuration(110)
                .withEndAction(() -> cell.animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).setInterpolator(new AccelerateDecelerateInterpolator()).start()).start();
    }

    private CellRenderer rendererFor(int which) {
        switch (which) {
            case 0: return new ColorCell(ThemeStore.colorItems());
            case 1: return new ShapeCell(ThemeStore.shapeItems());
            case 2: return new TextureCell(ThemeStore.textureItems());
            default: return new MotionCell(ThemeStore.motionItems());
        }
    }

    private void randomPickSilent(int size, int which, OnPick setter) {
        if (size <= 0) return;
        setter.onPicked(RANDOM.nextInt(size));
        GridLayout g = mGrids[which];
        if (g != null) refreshGridSelection(which, g, readPick(which));
    }

    private int readPick(int which) {
        switch (which) {
            case 0: return mPickColor;
            case 1: return mPickShape;
            case 2: return mPickTexture;
            default: return mPickMotion;
        }
    }

    private int gridCellCount(int which) {
        return labelsOf(which).size();
    }

    private LinearLayout currentComposerBox() {
        if (mPreviewSwatch == null) return null;
        ViewParent p = mPreviewSwatch.getParent();
        if (p instanceof View) {
            ViewParent gp = ((View) p).getParent();
            if (gp instanceof LinearLayout) return (LinearLayout) gp;
        }
        return null;
    }

    /* —— 四个滑条的值存储与换算 —— */
    private static final String[] SLIDER_LABELS = { "透明度", "圆角", "强度", "幅度", "描边" };
    private static final float CORNER_RADIUS_SENTINEL = -1f;
    private static final int DIM_ALPHA = 0, DIM_CORNER = 1, DIM_TEXTURE = 2, DIM_MOTION = 3, DIM_STROKE = 4;
    private static final int[] SLIDER_DEFAULTS = new int[] {
            ThemeStore.DEFAULT_ALPHA,
            50,
            Math.round(ThemeStore.DEFAULT_STRENGTH * 100f),
            60,
            25
    };

    private final int[] mStrength = new int[] {
            SLIDER_DEFAULTS[0], SLIDER_DEFAULTS[1], SLIDER_DEFAULTS[2], SLIDER_DEFAULTS[3], SLIDER_DEFAULTS[4]
    };
    private final SeekBar[] mBars = new SeekBar[5];
    private final TextView[] mValues = new TextView[5];
    private static final int CORNER_PILL = 100;
    private LinearLayout mCornerRow, mStrokeRow;
    /** 形状页：圆角/描边滑块容器（可折叠，默认收起） */
    private LinearLayout mShapeSliders;
    /** 形状页滑块区是否展开（收起时只留标题 + 预览条） */
    private boolean mShapeSlidersExpanded = true;
    private TextView mShapeShapeToggle;

    private View makeSliderRow(String labelText, int dim) {
        LinearLayout row = new LinearLayout(mActivity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), dp(3), dp(6), dp(5));
        row.setTag("slider_row:" + dim);

        TextView label = new TextView(mActivity);
        label.setText(labelText);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        label.setTextColor(mColorText);
        label.setAlpha(0.7f);
        label.setMinWidth(dp(40));
        row.addView(label);

        SeekBar bar = new SeekBar(mActivity);
        tintSeekBar(bar);
        bar.setMax(10);
        bar.setProgress(progressOf(dim));
        final int fDim = dim;
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar s) {
                if (fDim == DIM_MOTION) {
                    ThemeStore.setMotionPct(mStrength[DIM_MOTION]);
                    ThemeMotion.setLive(ThemeStore.motionAt(mPickMotion, mStrength[DIM_MOTION]), mStrength[DIM_MOTION]);
                }
            }
            @Override public void onStopTrackingTouch(SeekBar s) { }
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                setStrength(fDim, progress);
                syncSliderLabel(fDim);
                if (fDim == DIM_MOTION) {
                    ThemeStore.setMotionPct(mStrength[DIM_MOTION]);
                    ThemeMotion.setLive(ThemeStore.motionAt(mPickMotion, mStrength[DIM_MOTION]), mStrength[DIM_MOTION]);
                }
                refreshPreview();
            }
        });
        if (dim == 0) mAlphaBar = bar;
        mBars[dim] = bar;
        row.addView(bar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        TextView value = new TextView(mActivity);
        value.setText(labelValue(dim));
        value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        value.setTextColor(mColorAccent);
        value.setMinWidth(dp(38));
        value.setGravity(Gravity.CENTER);
        value.setIncludeFontPadding(false);
        value.setPadding(dp(6), dp(2), dp(6), dp(2));
        value.setTag("slider_value:" + dim);
        GradientDrawable cap = new GradientDrawable();
        cap.setCornerRadius(dp(8));
        cap.setColor(alphaColor(mColorAccent, 0x1A));
        cap.setStroke(dp(1), alphaColor(mColorAccent, 0x4D));
        value.setBackground(cap);
        mValues[dim] = value;
        row.addView(value);
        return row;
    }

    private int progressOf(int dim) {
        return Math.max(0, Math.min(10, Math.round(mStrength[dim] / 10f)));
    }
    private String labelValue(int dim) {
        if (dim == DIM_STROKE) {
            float dp = ThemeShape.pctToStroke(mStrength[dim]);
            return dp <= 0.05f ? "无" : String.format(java.util.Locale.US, "%.1f", dp);
        }
        return mStrength[dim] + "%";
    }
    private String sliderLabel(int dim) {
        return SLIDER_LABELS[Math.max(0, Math.min(SLIDER_LABELS.length - 1, dim))];
    }
    private void setStrength(int dim, int progress10) {
        int v = progress10 * 10;
        if (dim == 0) {
            mPickAlpha = Math.max(ThemeStore.MIN_ALPHA, Math.min(ThemeStore.MAX_ALPHA, v));
            mStrength[0] = mPickAlpha;
        } else if (dim == 2) {
            mStrength[2] = Math.max(textureStrengthMinPct(),
                    Math.min(Math.round(ThemeStore.MAX_STRENGTH * 100f), v));
        } else {
            mStrength[dim] = Math.max(0, Math.min(100, v));
        }
    }
    private float textureStrength() { return mStrength[2] / 100f; }
    private int textureStrengthMinPct() { return Math.round(ThemeStore.MIN_STRENGTH * 100f); }
    private float motionStrength() {
        ThemeStore.setMotionPct(mStrength[DIM_MOTION]);
        return mStrength[3] / 100f;
    }
    private float shapeRadiusScale() {
        if (mStrength[DIM_CORNER] >= CORNER_PILL) return CORNER_RADIUS_SENTINEL;
        return ThemeShape.pctToRadius(mStrength[DIM_CORNER]);
    }
    private boolean isPill() { return mStrength[DIM_CORNER] >= CORNER_PILL; }
    private float shapeStrokeDp() { return ThemeShape.pctToStroke(mStrength[DIM_STROKE]); }
    private ThemeShape currentShape() {
        return ThemeShape.of(shapeRadiusScale(), shapeStrokeDp(), isPill());
    }
    private float shapeStrength() { return shapeRadiusScale(); }

    private void syncSliderLabel(int dim) {
        TextView tv = mValues[dim];
        if (tv != null) tv.setText(labelValue(dim));
    }

    /* ============ 形状维度 = ⑤实时预览条 + 圆角滑块 + 描边滑块 ============ */
    private View makeShapeSection() {
        LinearLayout wrap = new LinearLayout(mActivity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(2), 0, dp(2));

        LinearLayout title = new LinearLayout(mActivity);
        title.setOrientation(LinearLayout.HORIZONTAL);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(dp(8), dp(9), dp(10), dp(3));
        TextView diamond = new TextView(mActivity);
        diamond.setText("◆");
        diamond.setTextSize(TypedValue.COMPLEX_UNIT_SP, 7);
        diamond.setTextColor(mColorAccent);
        diamond.setAlpha(0.8f);
        diamond.setIncludeFontPadding(false);
        diamond.setPadding(0, 0, dp(5), 0);
        title.addView(diamond);
        TextView name = new TextView(mActivity);
        name.setText("形状");
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(mColorText);
        name.setIncludeFontPadding(false);
        title.addView(name);
        TextView hint = new TextView(mActivity);
        hint.setText("圆角 100 = 胶囊 · 0 = 直角");
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
        hint.setTextColor(mColorText);
        hint.setAlpha(0.4f);
        hint.setIncludeFontPadding(false);
        hint.setPadding(dp(8), 0, 0, 0);
        title.addView(hint);

        TextView cur1 = new TextView(mActivity);
        cur1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        cur1.setTextColor(mColorAccent);
        cur1.setIncludeFontPadding(false);
        cur1.setPadding(dp(6), dp(1), dp(6), dp(1));
        cur1.setTag("curCap:1");
        GradientDrawable c1cap = new GradientDrawable();
        c1cap.setCornerRadius(dp(7));
        c1cap.setColor(alphaColor(mColorAccent, 0x14));
        c1cap.setStroke(dp(1), alphaColor(mColorAccent, 0x33));
        cur1.setBackground(c1cap);
        cur1.setText(isPill() ? "胶囊" : (mStrength[DIM_CORNER] == 0 ? "直角" : pct(mStrength[DIM_CORNER])));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp1.setMargins(dp(6), 0, 0, 0);
        title.addView(cur1, lp1);
        wrap.addView(title);

        // ⑤ 实时形状预览条
        View bar = makeShapePreviewBar();
        wrap.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(SHAPE_PREVIEW_H_DP)) {
            { setMargins(dp(8), dp(6), dp(8), dp(4)); }
        });

        // 圆角/描边滑块收进可折叠容器：收起态只显示标题 + 预览条，
        // 避免“收起状态下滑块还挂在最底部”
        mShapeSliders = new LinearLayout(mActivity);
        mShapeSliders.setOrientation(LinearLayout.VERTICAL);
        mCornerRow = (LinearLayout) makeSliderRow(SLIDER_LABELS[DIM_CORNER], DIM_CORNER);
        mShapeSliders.addView(mCornerRow);
        mStrokeRow = (LinearLayout) makeSliderRow(SLIDER_LABELS[DIM_STROKE], DIM_STROKE);
        mShapeSliders.addView(mStrokeRow);
        wrap.addView(mShapeSliders);
        applyShapeSlidersExpanded(true);   // 形状只有两个滑块，常驻展开，不再套折叠
        return wrap;
    }

    /** 形状页滑块区展开/收起：收起时隐藏圆角+描边两条滑块，预览条仍实时变形 */
    private void applyShapeSlidersExpanded(boolean expanded) {
        mShapeSlidersExpanded = expanded;
        if (mShapeSliders != null) {
            mShapeSliders.setVisibility(expanded ? View.VISIBLE : View.GONE);
        }
        TextView t = mShapeShapeToggle;
        if (t != null) {
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(9));
            if (expanded) {
                d.setColor(alphaColor(mColorAccent, 0x26));
                d.setStroke(dp(1), alphaColor(mColorAccent, 0x80));
                t.setText("收起 \u25B4");
            } else {
                d.setColor(0x00000000);
                d.setStroke(dp(1), alphaColor(mColorAccent, 0x4D));
                t.setText("展开 \u25BE");
            }
            t.setBackground(d);
            t.setTextColor(mColorAccent);
        }
    }

    private View makeShapePreviewBar() {
        View v = new View(mActivity);
        mShapePreviewBar = new GradientDrawable();
        mShapePreviewBar.setColor(alphaColor(mColorAccent, 0x14));
        v.setBackground(mShapePreviewBar);
        syncShapePreviewBar();
        return v;
    }

    /** 让预览条随圆角/描边实时变形（与色块同一口径） */
    private void syncShapePreviewBar() {
        if (mShapePreviewBar == null) return;
        float r = isPill() ? dp(13) : shapeRadiusScale() * dp(10);
        mShapePreviewBar.setCornerRadius(r);
        float s = shapeStrokeDp();
        int sw = s <= 0f ? 0 : Math.max(1, Math.min(SWATCH_STROKE_MAX, Math.round(dp(s))));
        mShapePreviewBar.setStroke(sw, alphaColor(mColorAccent, s <= 0f ? 0x33 : 0x8C));
    }

    private void syncAllSliderLabels() {
        for (int i = 0; i < mValues.length; i++) syncSliderLabel(i);
    }
    private void syncAlphaLabel() { syncSliderLabel(0); }

    private void tintSeekBar(SeekBar bar) {
        int accent = mColorAccent;
        int trackOff = isDarkColor(mColorText) ? 0x33000000 : 0x33ffffff;
        try {
            if (bar.getThumb() != null) {
                bar.getThumb().setColorFilter(accent, android.graphics.PorterDuff.Mode.SRC_IN);
            }
            android.graphics.drawable.Drawable pd = bar.getProgressDrawable();
            if (pd instanceof android.graphics.drawable.LayerDrawable) {
                android.graphics.drawable.LayerDrawable ld = (android.graphics.drawable.LayerDrawable) pd;
                if (ld.findDrawableByLayerId(android.R.id.background) != null) {
                    ld.findDrawableByLayerId(android.R.id.background).setColorFilter(trackOff, android.graphics.PorterDuff.Mode.SRC_IN);
                }
                if (ld.findDrawableByLayerId(android.R.id.progress) != null) {
                    ld.findDrawableByLayerId(android.R.id.progress).setColorFilter(accent, android.graphics.PorterDuff.Mode.SRC_IN);
                }
                if (ld.findDrawableByLayerId(android.R.id.secondaryProgress) != null) {
                    ld.findDrawableByLayerId(android.R.id.secondaryProgress).setColorFilter(trackOff, android.graphics.PorterDuff.Mode.SRC_IN);
                }
            } else if (pd != null) {
                pd.setColorFilter(accent, android.graphics.PorterDuff.Mode.SRC_ATOP);
            }
        } catch (Throwable ignored) { }
    }

    private void sanityAlphaWithColor() {
        if (ThemeStore.isClearColor(mPickColor) && mPickAlpha >= 100) {
            mPickAlpha = 85;
        } else if (!ThemeStore.isClearColor(mPickColor) && mPickAlpha == 0) {
            mPickAlpha = ThemeStore.DEFAULT_ALPHA;
        }
        mStrength[0] = mPickAlpha;
        if (mAlphaBar != null) mAlphaBar.setProgress(Math.round(mPickAlpha / 10f));
        syncAllSliderLabels();
    }

    /* ================= 单元格渲染 ================= */
    private static final int ST_SEL_DP = 2;
    private static final int ST_NORM_DP = 1;
    private static final int ST_NORM_COLOR = 0x33888888;
    private static final int ST_SHAPE_NORM = 0x28444444;

    private GradientDrawable roundedPanel(int color, boolean selected) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(CELL_RADIUS_DP));
        d.setColor(color);
        applyCellStroke(d, selected);
        return d;
    }

    private int strokeOf(boolean selected) {
        return selected ? dp(ST_SEL_DP) : dp(ST_NORM_DP);
    }
    private int strokeColorOf(boolean selected) {
        return selected ? mColorAccent : ST_NORM_COLOR;
    }
    private void applyCellStroke(GradientDrawable d, boolean selected) {
        d.setStroke(strokeOf(selected), strokeColorOf(selected));
    }

    private interface CellRenderer {
        void bind(TextView cell, int index, boolean selected);
    }

    private final class ColorCell implements CellRenderer {
        private final List<ThemeStore.ColorItem> items;
        ColorCell(List<ThemeStore.ColorItem> items) { this.items = items; }
        @Override
        public void bind(TextView cell, int index, boolean selected) {
            ThemeStore.ColorItem it = items.get(Math.max(0, Math.min(items.size() - 1, index)));
            ThemeColors c = ThemeStore.colorsAt(it.index);
            cell.setBackground(cellBgDrawable(c.bg, selected));
            int alpha = (int) ((c.bg >>> 24) & 0xFF);
            if (alpha < 0x20) {
                cell.setTextColor(0xffdddddd);
            } else if (isDarkColor(c.bg)) {
                cell.setTextColor(c.accent);
            } else {
                cell.setTextColor(0xB3000000);
            }
            cell.setText(it.name);
            cell.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private static android.graphics.Paint sCheckB;
    private static android.graphics.Paint checkB() {
        if (sCheckB == null) {
            sCheckB = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            sCheckB.setColor(0xffa3a3a3);
            sCheckB.setStyle(android.graphics.Paint.Style.FILL);
        }
        return sCheckB;
    }

    private static final int SWATCH_STROKE_MIN = 1;
    private static final int SWATCH_STROKE_MAX = 6;

    private int blendOverTile(int c) {
        int a = (c >>> 24) & 0xFF;
        float t = (a >= 0xE6) ? 0f : (1f - a / 230f) * 0.22f;
        if (t <= 0.002f) return c;
        int iv = (int) (255 * t);
        int outA = Math.min(255, a + iv);
        int r = mix((c >> 16) & 0xFF, 255, t);
        return (outA << 24) | (r << 16) | (g(c, t) << 8) | b(c, t);
    }

    private int g(int c, float t) { return mix((c >> 8) & 0xFF, 255, t); }
    private int b(int c, float t) { return mix(c & 0xFF, 255, t); }
    private int mix(int v, int target, float t) {
        return Math.max(0, Math.min(255, Math.round(v + (target - v) * t)));
    }

    private android.graphics.drawable.Drawable cellBgDrawable(int bg, boolean selected) {
        int alpha = (int) ((bg >>> 24) & 0xFF);
        if (alpha >= 0x20) {
            return roundedPanel(bg, selected);
        }
        int tile = Math.max(2, dp(4));
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(tile * 2, tile * 2,
            android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(bm);
        cv.drawColor(0xff7d7d7d);
        cv.drawRect(new android.graphics.RectF(tile, 0, tile * 2, tile), checkB());
        cv.drawRect(new android.graphics.RectF(0, tile, tile * 2, tile * 2), checkB());
        android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(
            mActivity.getResources(), bm);
        bd.setTileModeXY(android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT);
        GradientDrawable overlay = new GradientDrawable();
        overlay.setCornerRadius(dp(6));
        overlay.setColor(0x11000000);
        android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(
            new android.graphics.drawable.Drawable[] { bd, overlay });
        ld.setLayerInset(1, 0, 0, 0, 0);
        GradientDrawable frame = new GradientDrawable();
        frame.setCornerRadius(dp(6));
        frame.setColor(0x00000000);
        frame.setStroke(selected ? dp(2) : dp(1), selected ? mColorAccent : 0x55999999);
        return new android.graphics.drawable.LayerDrawable(
            new android.graphics.drawable.Drawable[] { ld, frame });
    }

    private final class ShapeCell implements CellRenderer {
        private final List<ThemeStore.ShapeItem> items;
        ShapeCell(List<ThemeStore.ShapeItem> items) { this.items = items; }
        @Override
        public void bind(TextView cell, int index, boolean selected) {
            ThemeStore.ShapeItem it = items.get(Math.max(0, Math.min(items.size() - 1, index)));
            ThemeShape s = it.shape;
            GradientDrawable d = new GradientDrawable();
            if (s.isPill()) {
                d.setCornerRadius(dp(99));
            } else {
                d.setCornerRadius(s.radiusScale * dp(10));
            }
            if (selected) {
                int w = Math.max(1, dp(Math.max(s.strokeDp, 1)));
                d.setStroke(w, mColorAccent);
                d.setColor(alphaColor(mColorAccent, 0x22));
            } else {
                d.setStroke(dp(1), ST_SHAPE_NORM);
                d.setColor(0x0A000000);
            }
            cell.setBackground(d);
            cell.setTextColor(selected ? mColorAccent : mColorText);
            cell.setAlpha(selected ? 1f : 0.82f);
            cell.setText(it.name);
            cell.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private final class TextureCell implements CellRenderer {
        private final List<ThemeStore.TextureItem> items;
        TextureCell(List<ThemeStore.TextureItem> items) { this.items = items; }
        @Override
        public void bind(TextView cell, int index, boolean selected) {
            ThemeStore.TextureItem it = items.get(Math.max(0, Math.min(items.size() - 1, index)));
            if (it.kind == ThemeTexture.NONE) {
                cell.setBackground(roundedPanel(selected ? alphaColor(mColorAccent, 0x2E) : 0x1A000000, selected));
                cell.setTextColor(selected ? mColorAccent : mColorText);
                cell.setText(it.name);
                cell.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                return;
            }
            int fg = textureFgFor(selected ? 0xFF000000 : 0xFFFFFFFF);
            Bitmap bmp = ThemeStore.textureAt(it.kind, Math.max(textureStrength(), 0.04f)).tile(fg, 72);
            Drawable bg = bmp != null ? new BitmapDrawable(bmp) : null;
            if (bg instanceof BitmapDrawable) {
                ((BitmapDrawable) bg).setTileModeX(Shader.TileMode.REPEAT);
                ((BitmapDrawable) bg).setTileModeY(Shader.TileMode.REPEAT);
                GradientDrawable pad = new GradientDrawable();
                pad.setCornerRadius(dp(CELL_RADIUS_DP));
                pad.setColor(selected ? alphaColor(mColorAccent, 0x2E) : 0x1A000000);
                applyCellStroke(pad, selected);
                LayerDrawable layered = new LayerDrawable(new Drawable[]{pad, bg});
                layered.setLayerInset(1, dp(1), dp(1), dp(1), dp(1));
                cell.setBackground(layered);
            } else {
                GradientDrawable d = new GradientDrawable();
                d.setCornerRadius(dp(CELL_RADIUS_DP));
                d.setColor(0x1A000000);
                cell.setBackground(d);
            }
            cell.setTextColor(selected ? mColorAccent : mColorText);
            cell.setText(it.name);
            cell.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private static final String MOTION_BOUND = "motionBound";
    /** keyed tag 用的唯一 int key（不依赖资源 id，只要彼此不同且非 0） */
    private static final int TAG_DEMO_KIND = 0x7A110001; // 记录已试播的“动效类型+选中态”
    private static final int TAG_DEMO_ANIM = 0x7A110002; // 存放正在播放的 AnimatorSet
    /** 是否让“选中”的动效 cell 常驻循环呼吸展示（false=每个只播一次，省电聚焦） */
    private static final boolean MOTION_CELL_LOOP = false;

    private final class MotionCell implements CellRenderer {
        private final List<ThemeStore.MotionItem> items;
        MotionCell(List<ThemeStore.MotionItem> items) { this.items = items; }
        /** 取第 index 个动效项（越界安全），供点击时“点一次播一次”取用 */
        ThemeStore.MotionItem motionAt(int index) {
            if (items == null || items.isEmpty()) return null;
            return items.get(Math.max(0, Math.min(items.size() - 1, index)));
        }
        @Override
        public void bind(TextView cell, int index, boolean selected) {
            ThemeStore.MotionItem it = items.get(Math.max(0, Math.min(items.size() - 1, index)));
            cell.setBackground(roundedPanel(selected ? alphaColor(mColorAccent, 0x2E) : 0x1A000000, selected));
            cell.setTextColor(selected ? mColorAccent : mColorText);
            cell.setText(it.name);
            cell.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            // ★ 每个 cell 绑一次：点击安全（只变淡、几何恒定，点击必达）+
            //   自动试播自己的那一种动效。选中只改外观，绝不重绑、不重建。
            if (!MOTION_BOUND.equals(cell.getTag())) {
                ThemeMotion.reset(cell);
                ThemeMotion.attachClickSafe(cell);
                cell.setTag(MOTION_BOUND);
            }
            // ★ 点一次播一次：绑定时不再自动试播，只在点击该 cell 时播一次。
            //   这里仅记住动效类型，供点击时取用；不触发任何动画。
            final int effect = it.motion != null ? it.motion.effect : ThemeMotion.NONE;
            cell.setTag(TAG_DEMO_KIND, effect + (selected ? "#sel" : "#off"));
        }
    }

    /**
     * ★ 动效网格 cell 自主试播：用「关键帧 {0→峰值→0}」，终点写死回 0，
     * 即使被 cancel/切页打断也不会像 press/release 那样卡在歪斜态。
     */
    private void playCellDemo(final TextView cell, ThemeMotion m, boolean selected) {
        if (cell == null || m == null) return;
        stopCellDemo(cell);
        final int eff = m.effect;
        if (eff == ThemeMotion.NONE) { ThemeMotion.reset(cell); return; }
        // ★读活源实时幅度（与预览卡 playDemo 同一套），滑块拖动后点 cell 立即按新幅度播
        final ThemeMotion.Magnitude g = m.magnitude(ThemeMotion.ampOf(cell, m));
        final float density = cell.getResources() != null
                ? cell.getResources().getDisplayMetrics().density : 1f;
        // 关键帧峰值由幅度派生：rotate/bounce/stretch/scale 均随滑块变化
        final float rot = (eff == ThemeMotion.SPIN) ? Math.max(g.rotate, 360f * g.k)
                : (eff == ThemeMotion.ROTATE || eff == ThemeMotion.JELLY
                    || eff == ThemeMotion.BOUNCE) ? g.rotate : 0f;
        final float tx = (eff == ThemeMotion.STRETCH) ? g.stretchX * density : 0f;
        final float ty = (eff == ThemeMotion.BOUNCE) ? -g.bounce * density
                       : (eff == ThemeMotion.STRETCH) ? g.stretchY * density : 0f;
        final float sLo = (eff == ThemeMotion.SCALE || eff == ThemeMotion.JELLY) ? g.scaleX : 1f;
        // ★ALPHA 动效：峰值变淡到 g.alpha，再回到本格“应有多选中态透明度”
        final float baseAlpha = selected ? 1f : 0.82f;   // 与 refreshGridSelection 口径一致
        final float aLo = (eff == ThemeMotion.ALPHA) ? Math.max(0.05f, g.alpha) : baseAlpha;
        // 时长也跟随幅度（幅度越大略慢），与 press/release 观感一致
        final long dur = Math.max(240L, g.pressDur + g.releaseDur);

        final ObjectAnimator oRot = ObjectAnimator.ofFloat(cell, View.ROTATION, 0f, rot, 0f);
        final ObjectAnimator oTx  = ObjectAnimator.ofFloat(cell, View.TRANSLATION_X, 0f, tx, 0f);
        final ObjectAnimator oTy  = ObjectAnimator.ofFloat(cell, View.TRANSLATION_Y, 0f, ty, 0f);
        final ObjectAnimator oSx  = ObjectAnimator.ofFloat(cell, View.SCALE_X, 1f, sLo, 1f);
        final ObjectAnimator oSy  = ObjectAnimator.ofFloat(cell, View.SCALE_Y, 1f, sLo, 1f);
        final ObjectAnimator oAl  = ObjectAnimator.ofFloat(cell, View.ALPHA, baseAlpha, aLo, baseAlpha);
        final AnimatorSet set = new AnimatorSet();
        set.playTogether(oRot, oTx, oTy, oSx, oSy, oAl);
        set.setDuration(dur);
        set.setInterpolator(new AccelerateDecelerateInterpolator());
        if (MOTION_CELL_LOOP && selected) {
            // AnimatorSet 没有 setRepeatCount/ setRepeatMode，需在每个子动画上设置
            for (ObjectAnimator oa : new ObjectAnimator[]{oRot, oTx, oTy, oSx, oSy, oAl}) {
                oa.setRepeatCount(ValueAnimator.INFINITE);
                oa.setRepeatMode(ValueAnimator.REVERSE);
            }
        }
        set.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (MOTION_CELL_LOOP && selected) return;
                // ★不用 ThemeMotion.reset（它会把 alpha 硬设 1f，破坏未选中格的 0.82），
                //   只归位几何，alpha 交回选中态口径
                resetCellTransformKeepAlpha(cell, baseAlpha);
            }
            @Override public void onAnimationCancel(Animator animation) {
                resetCellTransformKeepAlpha(cell, baseAlpha);
            }
        });
        cell.setTag(TAG_DEMO_ANIM, set);
        set.start();
    }

    /** 归位几何变换，但 alpha 回到“选中态应有值”而非硬编码 1f，避免压掉未选中格的 0.82 */
    private void resetCellTransformKeepAlpha(View cell, float baseAlpha) {
        if (cell == null) return;
        cell.setRotation(0f);
        cell.setRotationX(0f);
        cell.setRotationY(0f);
        cell.setTranslationX(0f);
        cell.setTranslationY(0f);
        cell.setScaleX(1f);
        cell.setScaleY(1f);
        cell.setAlpha(baseAlpha);
    }

    /** 停止某 cell 正在进行的试播动画并归位 */
    private void stopCellDemo(View cell) {
        if (cell == null) return;
        Object tag = cell.getTag(TAG_DEMO_ANIM);
        if (tag instanceof AnimatorSet) {
            ((AnimatorSet) tag).cancel();
            cell.setTag(TAG_DEMO_ANIM, null);
        }
        ThemeMotion.reset(cell);
    }

    private float dp2px(View v, float dp) {
        return dp * (v != null && v.getResources() != null
                ? v.getResources().getDisplayMetrics().density : 1f);
    }

    /** 停止某一页网格内所有 cell 的试播动画并归位（切走 Tab / 收起时调用，避免后台空转与残留） */
    private void stopGridDemos(int which) {
        GridLayout g = mGrids[which];
        if (g == null) return;
        for (int i = 0; i < g.getChildCount(); i++) {
            stopCellDemo(g.getChildAt(i));
        }
    }

    private void refreshGridSelection(int which, GridLayout grid, int selected) {
        CellRenderer renderer = mRenderers[which] != null ? mRenderers[which] : rendererFor(which);
        for (int i = 0; i < grid.getChildCount(); i++) {
            View child = grid.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            renderer.bind((TextView) child, i, i == selected);
        }
    }

    private LinearLayout makeGridTitle(String text, final int which) {
        LinearLayout row = new LinearLayout(mActivity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), dp(9), dp(6), dp(3));

        TextView dot = new TextView(mActivity);
        dot.setText("◆");
        dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 7);
        dot.setTextColor(mColorAccent);
        dot.setIncludeFontPadding(false);
        dot.setPadding(0, 0, dp(5), 0);
        row.addView(dot);

        TextView tv = new TextView(mActivity);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTextColor(mColorText);
        tv.setAlpha(0.9f);
        tv.setIncludeFontPadding(false);
        row.addView(tv);
        if (which < 0) return row;

        mGridTitles[which] = tv;
        tv.setOnClickListener(v -> toggleWhich(which));
        tv.setClickable(true);
        tv.setFocusable(true);

        TextView cur = new TextView(mActivity);
        cur.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        cur.setTextColor(mColorAccent);
        cur.setIncludeFontPadding(false);
        cur.setPadding(dp(6), dp(1), dp(6), dp(1));
        cur.setTag("curCap:" + which);
        cur.setText(labelAt(which, readPick(which)));
        GradientDrawable cap = new GradientDrawable();
        cap.setCornerRadius(dp(7));
        cap.setColor(alphaColor(mColorAccent, 0x14));
        cap.setStroke(dp(1), alphaColor(mColorAccent, 0x33));
        cur.setBackground(cap);
        LinearLayout.LayoutParams curLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        curLp.setMargins(dp(6), 0, 0, 0);
        row.addView(cur, curLp);

        View spacer = new View(mActivity);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 0, 1));

        TextView toggle = new TextView(mActivity);
        toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        toggle.setGravity(Gravity.CENTER);
        toggle.setIncludeFontPadding(false);
        toggle.setPadding(dp(9), dp(3), dp(9), dp(3));
        toggle.setMinWidth(dp(46));
        toggle.setClickable(true);
        toggle.setFocusable(true);
        toggle.setOnClickListener(v -> toggleWhich(which));
        ThemeMotion.attach(toggle, mTheme);
        mGridToggles[which] = toggle;
        toggle.setTag("gridToggle:" + which);
        row.addView(toggle);
        syncToggleDrawable(toggle, mExpanded == which);
        return row;
    }

    private void refreshTogglesFromViewTree() {
        ViewGroup root = null;
        if (mPageRoot != null && mPageRoot.getChildCount() > 0) {
            root = mPageRoot;
        } else {
            for (int i = 0; i < 4; i++) {
                GridLayout g = mGrids[i];
                if (g != null && g.getParent() instanceof ViewGroup) {
                    root = (ViewGroup) g.getParent();
                    break;
                }
            }
        }
        if (root == null) return;
        for (int i = 0; i < 4; i++) {
            View v = findViewByTag(root, "gridToggle:" + i);
            if (v instanceof TextView) {
                syncToggleDrawable((TextView) v, mExpanded == i);
                mGridToggles[i] = (TextView) v;
            }
        }
    }

    private View findViewByTag(ViewGroup root, String tag) {
        for (int i = 0; i < root.getChildCount(); i++) {
            View c = root.getChildAt(i);
            if (tag.equals(c.getTag())) return c;
            if (c instanceof ViewGroup) {
                View hit = findViewByTag((ViewGroup) c, tag);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private void toggleWhich(int which) {
        if (which == 1) return;
        if (mExpanded == which) collapseAll();
        else expand(which);
    }

    private void syncToggleDrawable(TextView toggle, boolean expanded) {
        if (toggle == null) return;
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(9));
        if (expanded) {
            d.setColor(alphaColor(mColorAccent, 0x26));
            d.setStroke(dp(1), alphaColor(mColorAccent, 0x80));
            toggle.setText("收起 ▴");
            toggle.setTextColor(mColorAccent);
        } else {
            d.setColor(0x00000000);
            d.setStroke(dp(1), alphaColor(mColorAccent, 0x4D));
            toggle.setText("展开 ▾");
            toggle.setTextColor(mColorAccent);
        }
        toggle.setBackground(d);
    }

    /* ================= Accordion ================= */
    private static final int ACC_COLS = 6;   // 收起态列数：单行 6 格
    private static final int ACC_ROWS = 1;   // 收起态行数：单行，共显示 ACC_COLS*ACC_ROWS=6 个
    private static final int EXP_COLS = 7;
    /** 收起态磁贴尺寸与间距（DP）。单行 6 格：窄胶囊，等宽填满一行 */
    private static final int ACC_TILE_W_DP = 0;   // 0 = 等权填满（weight=1），避免 6 格留白或溢出
    private static final int ACC_TILE_H_DP = 34;
    private static final int ACC_GAP_DP = 3;
    private static final float CELL_TEXT_SP = 8f;
    private static final int CELL_RADIUS_DP = 6;

    private GridLayout newGridTemplate() {
        GridLayout g = new GridLayout(mActivity);
        g.setUseDefaultMargins(false);
        g.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        g.setOrientation(GridLayout.HORIZONTAL);
        g.setColumnCount(ACC_COLS);
        g.setPadding(0, 0, 0, 0);
        applyUniformGridHeight(g);
        return g;
    }

    private GridLayout slotGrid(int which) {
        GridLayout g = newGridTemplate();
        g.setTag(GRID_TEMPLATE_TAG + which);
        mGrids[which] = g;
        mRenderGen[which]++;
        mBuiltSel[which] = -1;
        return g;
    }

    private static final String GRID_TEMPLATE_TAG = "gridSlot:";

    /**
     * FrameLayout 默认会把所有 child 按 MATCH_PARENT 量成自身大小，
     * 叠了 4 个 Tab 页时，父级 WRAP_CONTENT 会被最高的那页顶住，
     * 切到内容少的页就留一大片空白。这里只按「当前 VISIBLE 的那一页」算高度。
     */
    private static final class ShrinkFrame extends FrameLayout {
        ShrinkFrame(@NonNull android.content.Context c) { super(c); }
        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int hSize = MeasureSpec.getSize(hSpec);
            int hMode = MeasureSpec.getMode(hSpec);
            int maxH = 0, maxW = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (c.getVisibility() == GONE) continue;
                measureChildWithMargins(c, wSpec, 0, hSpec, 0);
                maxW = Math.max(maxW, c.getMeasuredWidth());
                maxH = Math.max(maxH, c.getMeasuredHeight());
            }
            int w = hMode == MeasureSpec.EXACTLY ? MeasureSpec.getSize(wSpec)
                  : Math.max(getSuggestedMinimumWidth(), maxW + getPaddingLeft() + getPaddingRight());
            int h = hMode == MeasureSpec.EXACTLY ? hSize
                  : Math.max(getSuggestedMinimumHeight(), maxH + getPaddingTop() + getPaddingBottom());
            setMeasuredDimension(w, h);
        }
    }

    /**
     * 不再做「收起态网格等高拉伸」。
     * 旧实现会把所有收起态网格的 minimumHeight 撑到最矮那一格的高度，
     * 结果每个 Tab 下方都留一大坨空白（截图里配色页半屏空白就是它干的）。
     * 现在收起态高度 = 内容真实高度，有多少内容占多高。
     */
    private void applyUniformGridHeight(@NonNull GridLayout g) {
        g.setMinimumHeight(0);
    }

    private void measureGridBaseline() {
        // 保留空壳，避免旧调用点报错；逻辑已废弃
    }

    private final CellRenderer[] mRenderers = new CellRenderer[4];
    private final int[] mRenderGen = new int[4];
    private final int[] mBuiltSel = new int[] { -1, -1, -1, -1 };
    private final boolean[] mBuiltExpand = new boolean[4];

    private void collapseAll() {
        if (mExpanded < 0) { syncGridTitles(); return; }
        mExpanded = -1;
        rebuildGrids();
        syncGridTitles();
    }

    private void expand(int which) {
        if (mExpanded == which) { collapseAll(); return; }
        int prev = mExpanded;
        mExpanded = which;
        if (which == 1) {
            if (prev >= 0) rebuildOne(prev);
            syncGridTitles();
            return;
        }
        if (prev >= 0) rebuildOne(prev);
        rebuildOne(which);
        syncGridTitles();
    }

    private void rebuildOne(int which) {
        if (which == 1) return;
        if (which < 0 || which >= 4) return;
        GridLayout host = mGrids[which];
        if (host == null) return;
        int selected = readPick(which);
        boolean expanded = (mExpanded == which);
        if (mBuiltExpand[which] != expanded) {
            mBuiltSel[which] = -1;
        } else if (mBuiltSel[which] == selected && host.getChildCount() > 0) {
            return;
        }
        mBuiltSel[which] = selected;
        mBuiltExpand[which] = expanded;
        host.removeAllViews();
        buildGridInto(which, selected, expanded, rendererFor(which));
    }

    private void rebuildGrids() {
        for (int i = 0; i < 4; i++) {
            if (i == 1) continue;
            mBuiltSel[i] = -1;
            rebuildOne(i);
        }
        syncGridTitles();
    }

    private void buildGridInto(int which, int selected, boolean expanded, CellRenderer renderer) {
        GridLayout host = mGrids[which];
        if (host == null) return;
        final int total = labelsOf(which).size();
        final int gen = mRenderGen[which];
        host.removeAllViews();
        host.setColumnCount(expanded ? EXP_COLS : ACC_COLS);
        // 对齐：GridLayout 既没有 setGravity()，其 LayoutParams 也没有 gravity 字段
        // （那是 LinearLayout/FrameLayout 的）。GridLayout 自身对齐用 setAlignmentMode，
        // 外层 LinearLayout.LayoutParams.gravity 负责整块水平填充/居中。
        host.setAlignmentMode(expanded ? GridLayout.ALIGN_BOUNDS : GridLayout.ALIGN_MARGINS);
        android.view.ViewGroup.LayoutParams hostLp = host.getLayoutParams();
        if (hostLp instanceof LinearLayout.LayoutParams) {
            ((LinearLayout.LayoutParams) hostLp).gravity =
                    expanded ? Gravity.FILL_HORIZONTAL : Gravity.CENTER_HORIZONTAL;
            host.setLayoutParams(hostLp);
        }
        mRenderers[which] = renderer;
        // 收起态也建全部 cell（展开关建），只把首行之外的 GONE，
        // 这样 展开/收起 只需切 visibility，不必重建；列数由 ACC_COLS 决定首行几个。
        final int show = total;
        for (int i = 0; i < show; i++) {
            final int idx = i;
            TextView cell = makeCell();
            renderer.bind(cell, idx, idx == selected);
            cell.setOnClickListener(v -> {
                if (mRenderGen[which] != gen) return;
                setPick(which, idx);
                // ★ 选中只做「就地刷新」：改背景/字重。不调 rebuildOne()，cell 不重建。
                mBuiltSel[which] = idx;          // 同步缓存，防止 rebuildOne 误判为脏
                refreshGridSelection(which, host, idx);
                syncShapePreviewBar();
                syncGridTitles();
                refreshPreview();
                if (which == 0) toastPick(which, idx);
                // ★ 点一次播一次：动效页里，被点的 cell 播一次自己的动效。
                //   关键帧 {0→峰值→0} 自带归位，不会卡歪；点谁谁动，不点不动、不耗电。
                if (which == 3 && renderer instanceof MotionCell) {
                    ThemeStore.MotionItem mi = ((MotionCell) renderer).motionAt(idx);
                    if (mi != null) playCellDemo((TextView) v, mi.motion, false);
                }
            });
            host.addView(cell, cellLp(expanded, i, show));
            // 新建 cell 默认 VISIBLE；若本页正处于收起态，单行 6 格(ACC_COLS*ACC_ROWS)之外的先藏起来
            if (!expanded && i >= ACC_COLS * ACC_ROWS) cell.setVisibility(View.GONE);
        }
    }

    private TextView makeCell() {
        TextView t = new TextView(mActivity);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, CELL_TEXT_SP);
        t.setMinHeight(dp(30));
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(dp(2), dp(3), dp(2), dp(3));
        t.setIncludeFontPadding(false);
        return t;
    }

    private GridLayout.LayoutParams cellLp(boolean expanded, int posInRow, int show) {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        final int cols = Math.max(1, expanded ? EXP_COLS : ACC_COLS);
        if (posInRow < 0) posInRow = 0;
        if (posInRow >= cols) posInRow = cols - 1;
        if (expanded) {
            // 展开态：等权自适应，铺满整行（7 列全量）
            lp.width = 0;
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.setMargins(dp(1), dp(2), dp(1), dp(2));
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1, 1f);
            lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1);
        } else {
            // 收起态：单行 6 格窄胶囊。width=0 + weight=1 等权铺满整行，
            // 不用固定宽，避免窄屏溢出 / 宽屏两侧留白；host gravity 居中兜底。
            lp.width = (ACC_TILE_W_DP > 0) ? dp(ACC_TILE_W_DP) : 0;
            lp.height = dp(ACC_TILE_H_DP);
            final int g = dp(ACC_GAP_DP);
            lp.setMargins(g, g, g, g);
            lp.columnSpec = (ACC_TILE_W_DP > 0)
                    ? GridLayout.spec(posInRow % cols, 1)
                    : GridLayout.spec(GridLayout.UNDEFINED, 1, 1f);
            lp.rowSpec = GridLayout.spec(expanded ? (posInRow / cols) : 0, 1);
        }
        return lp;
    }

    private List<String> labelsOf(int which) {
        switch (which) {
            case 0: return labelsOfItems(ThemeStore.colorItems());
            case 1: return labelsOfItems(ThemeStore.shapeItems());
            case 2: return labelsOfItems(ThemeStore.textureItems());
            default: return labelsOfItems(ThemeStore.motionItems());
        }
    }

    private List<String> labelsOfItems(List<?> items) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        for (Object o : items) {
            try {
                out.add(String.valueOf(o.getClass().getField("name").get(o)));
            } catch (Throwable t) {
                out.add(String.valueOf(o));
            }
        }
        return out;
    }

    private String labelAt(int which, int idx) {
        List<String> l = labelsOf(which);
        if (l.isEmpty()) return "—";
        return l.get(Math.max(0, Math.min(l.size() - 1, idx)));
    }

    private void setPick(int which, int idx) {
        int n = labelsOf(which).size();
        int safe = Math.max(0, Math.min(n - 1, idx));
        switch (which) {
            case 0: mPickColor = safe; sanityAlphaWithColor(); break;
            case 1: mPickShape = safe; break;
            case 2: mPickTexture = safe; break;
            default: mPickMotion = safe; break;
        }
    }

    /**
     * 收起态不是整块 GONE，而是「至少留一行」：
     * 让首行 child 保持 VISIBLE、其余 GONE，GridLayout 自然只占一行的高度。
     * 这样既没有大面积空白，又保留了「还有更多」的视觉暗示，
     * 点「展开」或点标题才有地方长出来。展开则全部 VISIBLE。
     */
    private void syncGridVisibility() {
        for (int i = 0; i < 4; i++) {
            if (i == 1) continue;                       // 形状页没有网格手风琴
            GridLayout g = mGrids[i];
            if (g == null) continue;
            boolean expanded = (mExpanded == i);
            final int visibleCount = expanded ? Integer.MAX_VALUE : ACC_COLS * ACC_ROWS;
            for (int j = 0; j < g.getChildCount(); j++) {
                View c = g.getChildAt(j);
                if (c == null) continue;
                boolean show = expanded || j < visibleCount;    // 收起时只放单行 ACC_COLS*ACC_ROWS 个
                if (show != (c.getVisibility() == View.VISIBLE)) {
                    c.setVisibility(show ? View.VISIBLE : View.GONE);
                }
            }
        }
    }

    private void syncGridTitles() {
        syncGridVisibility();
        String[] base = { "配色", "形状", "材质", "动效" };
        for (int i = 0; i < 4; i++) {
            if (i == 1) {
                TextView cap1 = (TextView) findViewByTag(mPageRoot, "curCap:1");
                if (cap1 != null) {
                    cap1.setText(isPill() ? "胶囊"
                            : (mStrength[DIM_CORNER] == 0 ? "直角" : pct(mStrength[DIM_CORNER])));
                    cap1.setVisibility(View.VISIBLE);
                }
                syncToggleDrawable(mGridToggles[1], false);
                continue;
            }
            TextView tv = mGridTitles[i];
            if (tv != null) tv.setText(base[i]);
            syncToggleDrawable(mGridToggles[i], mExpanded == i);
            if (mPageRoot != null) {
                View cap = findViewByTag(mPageRoot, "curCap:" + i);
                if (cap instanceof TextView) {
                    ((TextView) cap).setText(labelAt(i, readPick(i)));
                    cap.setVisibility((mTabIndex == i && mExpanded == i) ? View.GONE : View.VISIBLE);
                }
            }
        }
        if (mGridToggles[0] == null && mGridToggles[1] == null
                && mGridToggles[2] == null && mGridToggles[3] == null) {
            refreshTogglesFromViewTree();
        }
    }

    private void toastPick(int which, int idx) { }

    private LinearLayout makeSectionTitle(String text, Runnable onRandom) {
        LinearLayout wrap = new LinearLayout(mActivity);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setGravity(Gravity.CENTER_VERTICAL);
        wrap.setPadding(dp(6), dp(12), dp(6), dp(4));

        TextView dot = new TextView(mActivity);
        dot.setText("◆");
        dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
        dot.setTextColor(mColorAccent);
        dot.setIncludeFontPadding(false);
        dot.setPadding(0, 0, dp(6), 0);
        wrap.addView(dot);

        TextView tv = new TextView(mActivity);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTextColor(mColorAccent);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setIncludeFontPadding(false);
        wrap.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        if (onRandom != null) {
            TextView rnd = new TextView(mActivity);
            rnd.setText("🎲 随机全部");
            rnd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            rnd.setTextColor(mColorAccent);
            rnd.setIncludeFontPadding(false);
            rnd.setPadding(dp(10), dp(3), dp(10), dp(3));
            GradientDrawable cap = new GradientDrawable();
            cap.setCornerRadius(dp(9));
            cap.setColor(alphaColor(mColorAccent, 0x14));
            cap.setStroke(dp(1), alphaColor(mColorAccent, 0x40));
            rnd.setBackground(cap);
            rnd.setOnClickListener(v -> onRandom.run());
            ThemeMotion.attach(rnd, mTheme);
            wrap.addView(rnd);
        }
        return wrap;
    }

    private void refreshPreview() {
        if (mPreviewCard == null) return;
        ThemeColors base = ThemeStore.colorsAt(mPickColor);
        mPreviewCard.setCornerRadius(isPill() ? dp(23) : shapeRadiusScale() * dp(12));
        final float sStroke = shapeStrokeDp();
        final int swatchStrokeW = sStroke <= 0f ? 0
                : Math.max(SWATCH_STROKE_MIN, Math.min(SWATCH_STROKE_MAX, Math.round(dp(sStroke))));
        mPreviewCard.setStroke(swatchStrokeW, alphaColor(mColorAccent, sStroke <= 0f ? 0x4D : 0x8C));
        int pvBg = ThemeStore.applyAlpha(base.bg, mPickAlpha);
        int pvA = (pvBg >>> 24) & 0xFF;
        if (pvA < 0x20) {
            mPreviewCard.setColor(0x00000000);
            Drawable checker = cellBgDrawable(pvBg, false);
            if (checker instanceof LayerDrawable) {
                ((LayerDrawable) checker).setDrawable(1, mPreviewCard);
                mPreviewSwatch.setBackground(checker);
            } else {
                mPreviewSwatch.setBackground(new LayerDrawable(new Drawable[]{checker, mPreviewCard}));
            }
        } else {
            mPreviewCard.setColor(pvA < 0xE6 ? blendOverTile(pvBg) : pvBg);
            mPreviewSwatch.setBackground(mPreviewCard);
        }

        Drawable tex = mPickTexture == 0 ? null
                : textureDrawableAt(mPickTexture, Math.max(textureStrength(), 0.04f), textureFgFor(base.bg));
        if (tex instanceof BitmapDrawable) {
            ((BitmapDrawable) tex).setTileModeX(Shader.TileMode.REPEAT);
            ((BitmapDrawable) tex).setTileModeY(Shader.TileMode.REPEAT);
        }
        if (mPreviewTex != null) {
            mPreviewTex.setBackground(tex);
            mPreviewTex.setAlpha(mPickTexture == 0 ? 0f : 1f);
        }
        if (mPreviewGlyph != null) {
            if (mPickTexture == 0) {
                String nm = base.displayName;
                String ch = nm.isEmpty() ? "" : nm.substring(0, 1);
                if (!mPreviewGlyph.getText().toString().equals(ch)) mPreviewGlyph.setText(ch);
                mPreviewGlyph.setTextColor(alphaColor(mColorAccent, 0x8A));
                if (mPreviewGlyph.getAlpha() < 1f || mPreviewGlyph.getTag() == null) {
                    mPreviewGlyph.animate().cancel();
                    mPreviewGlyph.setTag("glyphShown");
                    mPreviewGlyph.animate().alpha(1f).setDuration(140).start();
                }
            } else {
                if (mPreviewGlyph.getAlpha() != 0f || mPreviewGlyph.getTag() != null) {
                    mPreviewGlyph.animate().cancel();
                    mPreviewGlyph.setTag(null);
                    mPreviewGlyph.animate().alpha(0f).setDuration(120)
                            .withEndAction(() -> { if (mPreviewGlyph != null) mPreviewGlyph.setText(""); })
                            .start();
                }
            }
        }
        if (mPreviewCardBox != null) {
            int a = sStroke <= 0f ? 0x26 : Math.max(0x33, Math.min(0x99, 0x26 + Math.round(sStroke * 0x1C)));
            mPreviewCardBox.setStroke(dp(1), alphaColor(mColorAccent, a));
        }
        if (mPreviewBox != null) {
            ThemeMotion.attach(mPreviewBox, ThemeStore.motionAt(mPickMotion, mStrength[DIM_MOTION]));
        }
        mPreviewLabel.setText(base.displayName);
        final String SP = "\u00A0";
        final String NL = "\n";
        StringBuilder sb = new StringBuilder();
        sb.append("透明度").append(SP).append(pct(mPickAlpha));
        sb.append(NL).append("圆角").append(SP).append(SP);
        if (isPill()) {
            sb.append("胶囊");
        } else {
            final int cornerPct = Math.max(0, Math.min(100, mStrength[DIM_CORNER]));
            if (cornerPct == 0) sb.append("直角"); else
            if (cornerPct >= 99) sb.append("满圆角");
            else sb.append(pct(cornerPct));
        }
        sb.append(NL).append("描边").append(SP).append(SP);
        final float strokeDp = shapeStrokeDp();
        if (mStrength[DIM_STROKE] <= 0) sb.append("无");
        else sb.append(String.format(Locale.US, "%.1f", strokeDp)).append("dp");
        sb.append(NL).append("材质").append(SP).append(SP);
        sb.append(labelAt(2, mPickTexture));
        if (mPickTexture != 0) sb.append(SP).append(pct(mStrength[DIM_TEXTURE]));
        sb.append(NL).append("动效").append(SP).append(SP);
        sb.append(labelAt(3, mPickMotion));
        if (mPickMotion > 0) sb.append(SP).append(pct(mStrength[DIM_MOTION]));
        mPreviewInfo.setText(sb.toString());

        // ⑤ 形状预览条 + ⑥ Tab 摘要 跟随刷新
        syncShapePreviewBar();
        refreshTabSubs();
    }

    private static String pct(int v) {
        return Math.max(0, Math.min(100, v)) + "%";
    }

    private void applyCustom() {
        ThemeStore.selectCustom(mActivity, mPickColor, mPickShape, mPickTexture, mPickMotion,
                Math.max(ThemeStore.MIN_STRENGTH, Math.min(ThemeStore.MAX_STRENGTH, textureStrength())),
                mPickAlpha, mStrength[DIM_CORNER], mStrength[DIM_STROKE],
                mStrength[DIM_MOTION]);
        mActivity.applyThemeToUiFromDrawer();
    }

    private static Drawable textureDrawableAt(int kind, float strength, int fgColor) {
        Bitmap bmp = ThemeStore.textureAt(kind, strength).tile(fgColor, 64);
        if (bmp == null) return null;
        return new BitmapDrawable(bmp);
    }

    private static int textureFgFor(int bgColor) {
        boolean dark = isDarkColor(bgColor);
        return dark ? 0xB0FFFFFF : 0x8C000000;
    }

    private static int alphaColor(int color, int a) {
        return (color & 0x00ffffff) | (a << 24);
    }

    private static boolean isDarkColor(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return (0.299 * r + 0.587 * g + 0.114 * b) < 128;
    }

    private void applyColors() {
        mTheme = ThemeStore.get(mActivity);
        mColorText = mTheme.textPrimary();
        mColorAccent = mTheme.accent();
    }

    private int dp(float value) {
        return Math.round(value * mActivity.getResources().getDisplayMetrics().density);
    }

    private interface OnPick {
        void onPicked(int index);
    }

    private String appVersion() {
        try {
            return mActivity.getPackageManager().getPackageInfo(mActivity.getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            return "Termux";
        }
    }
}
