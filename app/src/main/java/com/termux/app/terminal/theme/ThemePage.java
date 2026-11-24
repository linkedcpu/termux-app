package com.termux.app.terminal.theme;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import com.termux.app.TermuxActivity;
import com.termux.app.terminal.theme.Theme;
import com.termux.app.terminal.theme.ThemeMotion;
import com.termux.app.terminal.theme.ThemeMotionPlayer;
import com.termux.app.terminal.theme.ThemePreset;
import com.termux.app.terminal.theme.ThemeShape;
import com.termux.app.terminal.theme.ThemeStore;
import com.termux.app.terminal.theme.ThemeTexture;

/**
 * 左抽屉「主题」页：通用合成器（配色 × 形状 × 材质 × 动效 网格）+ 预设主题列表。
 *
 * <p>合成器不构造 ThemePreset，四项选择交给
 * {@link ThemeStore#selectCustom(Context, int, int, int, int)} 重建并落库；
 * 本页只负责网格 UI 与实时预览。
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

    private GradientDrawable mPreviewCard;
    private View mPreviewTex;
    private View mPreviewSwatch;
    private TextView mPreviewLabel;
    private TextView mPreviewInfo;

    private static final String[] SHAPE_NAMES = {
            "经典", "漫画", "扁平", "胶囊", "微圆", "硬边描边",
            "微圆毛玻璃", "描边毛玻璃", "极糊毛玻璃", "漫画毛玻璃", "毛玻璃",
            "深糊毛玻璃", "扁平毛玻璃", "胶囊毛玻璃",
            "经典材质", "扁平材质", "胶囊材质", "毛玻璃材质", "深糊材质", "极简材质"
    };

    private static final String[] MOTION_NAMES = {
            "标准", "干脆", "果冻", "拉伸", "摇摆", "弹跳", "旋涡", "淡入"
    };

    public ThemePage(@NonNull TermuxActivity activity) {
        mActivity = activity;
        applyColors();
    }

    public void reloadTheme() {
        applyColors();
    }

    public void render(@NonNull LinearLayout page) {
        restorePick();
        page.addView(makeSectionTitle("通用主题合成"));
        page.addView(makeComposer());
        page.addView(makeSectionTitle("预设主题"));
        for (int i = 0; i < ThemePreset.count(); i++) {
            page.addView(makeThemeOption(i, ThemePreset.get(i).name));
        }
    }

    /** 从 Store 恢复上次合成的四项选择；非合成态保持默认 */
    private void restorePick() {
        int[] pick = ThemeStore.customPick(mActivity);
        if (pick == null || pick.length < 3 || pick[0] < 0) return;
        mPickColor   = Math.max(0, Math.min(ThemePreset.count() - 1, pick[0]));
        mPickShape   = Math.max(0, Math.min(SHAPE_NAMES.length - 1, pick[1]));
        mPickTexture = Math.max(0, Math.min(ThemeTexture.KIND_COUNT, pick[2]));
        if (pick.length >= 4) {
            mPickMotion = Math.max(0, Math.min(MOTION_NAMES.length - 1, pick[3]));
        }
    }

    /* ================= 合成器 ================= */

    private View makeComposer() {
        LinearLayout box = new LinearLayout(mActivity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(4), dp(6), dp(4), dp(6));

        // —— 实时预览卡（底层底色 + 上层材质） ——
        LinearLayout preview = new LinearLayout(mActivity);
        preview.setOrientation(LinearLayout.HORIZONTAL);
        preview.setGravity(Gravity.CENTER_VERTICAL);
        preview.setPadding(dp(12), dp(12), dp(12), dp(12));

        mPreviewLabel = new TextView(mActivity);
        mPreviewLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        mPreviewLabel.setTextColor(mColorText);

        mPreviewInfo = new TextView(mActivity);
        mPreviewInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        mPreviewInfo.setTextColor(mColorText);
        mPreviewInfo.setAlpha(0.7f);

        LinearLayout texts = new LinearLayout(mActivity);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(mPreviewLabel);
        texts.addView(mPreviewInfo);
        preview.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        LinearLayout swatch = new LinearLayout(mActivity);
        swatch.setOrientation(LinearLayout.VERTICAL);
        swatch.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        mPreviewCard = new GradientDrawable();
        mPreviewCard.setCornerRadius(dp(8));
        mPreviewCard.setStroke(dp(1), mColorAccent);
        swatch.setBackground(mPreviewCard);
        mPreviewTex = new View(mActivity);
        swatch.addView(mPreviewTex, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        preview.addView(swatch);
        mPreviewSwatch = swatch;
        box.addView(preview);

        // —— 配色网格 ——
        box.addView(makeGridTitle("配色"));
        String[] colorNames = new String[ThemePreset.ALL.length];
        for (int i = 0; i < colorNames.length; i++) colorNames[i] = ThemePreset.get(i).name;
        box.addView(makeGrid(colorNames, mPickColor, new ColorCell(), idx -> {
            mPickColor = idx;
            refreshPreview();
        }));

        // —— 形状网格 ——
        box.addView(makeGridTitle("形状"));
        box.addView(makeGrid(SHAPE_NAMES, mPickShape, new ShapeCell(), idx -> {
            mPickShape = idx;
            refreshPreview();
        }));

        // —— 材质网格（含“无”） ——
        box.addView(makeGridTitle("材质"));
        String[] texNames = new String[ThemeTexture.KIND_COUNT + 1];
        texNames[0] = "无";
        for (int i = 1; i <= ThemeTexture.KIND_COUNT; i++) texNames[i] = ThemeTexture.nameOf(i);
        box.addView(makeGrid(texNames, mPickTexture, new TextureCell(), idx -> {
            mPickTexture = idx;
            refreshPreview();
        }));

        // —— 动效网格 ——
        box.addView(makeGridTitle("动效"));
        box.addView(makeGrid(MOTION_NAMES, mPickMotion, new MotionCell(), idx -> {
            mPickMotion = idx;
            refreshPreview();
        }));

        // —— 应用按钮 ——
        Button apply = new Button(mActivity);
        apply.setText("应用合成主题");
        apply.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        apply.setOnClickListener(v -> applyCustom());
        ThemeMotionPlayer.attach(apply, mTheme);
        box.addView(apply);

        refreshPreview();
        return box;
    }

    /* ================= 网格单元格渲染 ================= */

    private interface CellRenderer {
        void bind(TextView cell, int index, boolean selected);
    }

    private final class ColorCell implements CellRenderer {
        @Override public void bind(TextView cell, int index, boolean selected) {
            ThemePreset p = ThemePreset.get(
                    Math.max(0, Math.min(ThemePreset.count() - 1, index)));
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(6));
            d.setColor(p.bg);
            d.setStroke(selected ? dp(2) : dp(1), selected ? mColorAccent : 0x33888888);
            cell.setBackground(d);
            cell.setTextColor(p.accent);
            cell.setText(p.name);
        }
    }

    private final class ShapeCell implements CellRenderer {
        @Override public void bind(TextView cell, int index, boolean selected) {
            ThemeShape s = ThemeStore.shapeAt(index);
            GradientDrawable d = new GradientDrawable();
            if (s.pillButtons) {
                d.setCornerRadius(dp(99));
            } else {
                d.setCornerRadius(s.radiusScale * dp(10));
            }
            if (s.strokeDp > 0) {
                d.setStroke(Math.max(1, dp(s.strokeDp)), selected ? mColorAccent : 0x99ffffff);
            } else {
                d.setStroke(selected ? dp(2) : dp(1), selected ? mColorAccent : 0x33888888);
            }
            d.setColor(selected ? 0x22ffffff : 0x11000000);
            cell.setBackground(d);
            cell.setTextColor(selected ? mColorAccent : mColorText);
            cell.setText(SHAPE_NAMES[Math.max(0, Math.min(SHAPE_NAMES.length - 1, index))]);
        }
    }

    private final class TextureCell implements CellRenderer {
        @Override public void bind(TextView cell, int index, boolean selected) {
            if (index == 0) {
                GradientDrawable d = new GradientDrawable();
                d.setCornerRadius(dp(6));
                d.setColor(0x11000000);
                d.setStroke(selected ? dp(2) : dp(1), selected ? mColorAccent : 0x33888888);
                cell.setBackground(d);
                cell.setTextColor(selected ? mColorAccent : mColorText);
                cell.setText("无");
                cell.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null);
                return;
            }
            Bitmap bmp = ThemeStore.textureAt(index, 0.9f).tile(0x99ffffff, 48);
            Drawable bg = bmp != null ? new BitmapDrawable(bmp) : null;
            if (bg instanceof BitmapDrawable) {
                ((BitmapDrawable) bg).setTileModeX(Shader.TileMode.REPEAT);
                ((BitmapDrawable) bg).setTileModeY(Shader.TileMode.REPEAT);
                cell.setBackground(bg);
            } else {
                GradientDrawable d = new GradientDrawable();
                d.setCornerRadius(dp(6));
                d.setColor(0x11000000);
                cell.setBackground(d);
            }
            cell.setTextColor(selected ? mColorAccent : mColorText);
            cell.setText(ThemeTexture.nameOf(index));
            cell.setCompoundDrawablesWithIntrinsicBounds(
                    selected ? makeCheckDot() : null, null, null, null);
        }
    }

    /** 动效格：外观 + 选中项真实挂上动效，点一下就能试 */
    private final class MotionCell implements CellRenderer {
        @Override public void bind(TextView cell, int index, boolean selected) {
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(6));
            d.setColor(selected ? 0x22ffffff : 0x11000000);
            d.setStroke(selected ? dp(2) : dp(1), selected ? mColorAccent : 0x33888888);
            cell.setBackground(d);
            cell.setTextColor(selected ? mColorAccent : mColorText);
            cell.setText(MOTION_NAMES[Math.max(0, Math.min(MOTION_NAMES.length - 1, index))]);
            // 只有选中项接流动效，避免每格都在抖
            ThemeMotionPlayer.attach(cell, selected
                    ? ThemeStore.motionAt(index)
                    : ThemeMotion.snappy());
        }
    }

    private Drawable makeCheckDot() {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(mColorAccent);
        d.setSize(dp(8), dp(8));
        return d;
    }

    private GridLayout makeGrid(String[] labels, int selected,
                                CellRenderer renderer, OnPick listener) {
        GridLayout grid = new GridLayout(mActivity);
        grid.setColumnCount(4);
        grid.setPadding(0, dp(4), 0, dp(4));
        grid.setTag(renderer);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView cell = new TextView(mActivity);
            cell.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(6), dp(10), dp(6), dp(10));
            cell.setMinWidth(dp(48));
            cell.setMinHeight(dp(40));
            renderer.bind(cell, idx, idx == selected);
            cell.setOnClickListener(v -> {
                listener.onPicked(idx);
                refreshGridSelection(grid, idx);
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            cell.setLayoutParams(lp);
            grid.addView(cell);
        }
        return grid;
    }

    private void refreshGridSelection(GridLayout grid, int selected) {
        Object tag = grid.getTag();
        if (!(tag instanceof CellRenderer)) return;
        CellRenderer renderer = (CellRenderer) tag;
        for (int i = 0; i < grid.getChildCount(); i++) {
            View child = grid.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            renderer.bind((TextView) child, i, i == selected);
        }
    }

    private TextView makeGridTitle(String text) {
        TextView tv = new TextView(mActivity);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTextColor(mColorText);
        tv.setAlpha(0.75f);
        tv.setPadding(dp(4), dp(8), dp(4), dp(2));
        return tv;
    }

    private LinearLayout makeSectionTitle(String text) {
        LinearLayout wrap = new LinearLayout(mActivity);
        wrap.setPadding(dp(4), dp(12), dp(4), dp(4));
        TextView tv = new TextView(mActivity);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTextColor(mColorAccent);
        wrap.addView(tv);
        return wrap;
    }

    private void refreshPreview() {
        if (mPreviewCard == null) return;
        ThemePreset base = ThemePreset.get(
                Math.max(0, Math.min(ThemePreset.count() - 1, mPickColor)));
        ThemeShape shape = ThemeStore.shapeAt(mPickShape);

        mPreviewCard.setCornerRadius(shape.radiusScale * dp(12));
        if (shape.strokeDp > 0) {
            mPreviewCard.setStroke(Math.max(1, dp(shape.strokeDp)), mColorAccent);
        } else {
            mPreviewCard.setStroke(0, 0);
        }
        mPreviewCard.setColor(base.bg);

        Drawable tex = textureDrawableAt(mPickTexture, 0x33000000);
        if (tex instanceof BitmapDrawable) {
            ((BitmapDrawable) tex).setTileModeX(Shader.TileMode.REPEAT);
            ((BitmapDrawable) tex).setTileModeY(Shader.TileMode.REPEAT);
        }
        if (mPreviewTex != null) {
            mPreviewTex.setBackground(tex);
            mPreviewTex.setAlpha(mPickTexture == 0 ? 0f : 1f);
        }
        // 预览卡挂上当前动效，点一下即可体验手感
        if (mPreviewSwatch != null) {
            ThemeMotionPlayer.attach(mPreviewSwatch, ThemeStore.motionAt(mPickMotion));
        }

        mPreviewLabel.setText(base.name);
        mPreviewInfo.setText(
                SHAPE_NAMES[Math.max(0, Math.min(SHAPE_NAMES.length - 1, mPickShape))]
                + " · " + (mPickTexture == 0 ? "无材质" : ThemeTexture.nameOf(mPickTexture))
                + " · " + MOTION_NAMES[Math.max(0, Math.min(MOTION_NAMES.length - 1, mPickMotion))]);
    }

    private void applyCustom() {
        ThemeStore.selectCustom(mActivity, mPickColor, mPickShape, mPickTexture, mPickMotion);
        mActivity.applyThemeToUiFromDrawer();
    }

    private static Drawable textureDrawableAt(int kind, int fgColor) {
        if (kind == 0) return null;
        Bitmap bmp = ThemeStore.textureAt(kind, 0.9f).tile(fgColor, 48);
        if (bmp == null) return null;
        return new BitmapDrawable(bmp);
    }

    private void applyColors() {
        mTheme = ThemeStore.get(mActivity);
        mColorText = mTheme.textPrimary();
        mColorAccent = mTheme.accent();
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
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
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

    private int dp(float value) {
        return Math.round(value * mActivity.getResources().getDisplayMetrics().density);
    }

    private interface OnPick {
        void onPicked(int index);
    }
}
