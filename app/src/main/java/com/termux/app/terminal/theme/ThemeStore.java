package com.termux.app.terminal.theme;

import android.content.Context;
import android.content.SharedPreferences;

/** 主题持久化：只负责读写、缓存与联动，不含颜色判断 */
public final class ThemeStore {

    private static final String PREF = "app_theme";
    private static final String KEY_NAME = "name";
    private static final String KEY_WALLPAPER = "wallpaper";

    /** ★ 合成主题的四项选择（仅 custom=true 时生效） */
    private static final String KEY_CUSTOM = "custom";
    private static final String KEY_COLOR_INDEX = "color_index";
    private static final String KEY_SHAPE = "shape";
    private static final String KEY_TEXTURE = "texture";
    private static final String KEY_MOTION = "motion";

    private static final String OLD_PREF = "drawer_theme";
    private static final String OLD_KEY_PRESET = "preset";

    private static volatile Theme sCache;
    private static volatile String sKey;

    private ThemeStore() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static Theme get(Context c) {
        SharedPreferences sp = prefs(c);
        migrateIfNeeded(c, sp);

        boolean custom = sp.getBoolean(KEY_CUSTOM, false);
        String name = sp.getString(KEY_NAME, ThemePreset.ALL[0].name);

        // 缓存 key 拼入三项选择，避免改了形状/材质/动效但 name 相同导致缓存不失效
        String cacheKey = custom
                ? name + "|" + sp.getInt(KEY_SHAPE, 0) + "|" + sp.getInt(KEY_TEXTURE, 0)
                        + "|" + sp.getInt(KEY_MOTION, 0)
                : name;

        Theme t = sCache;
        if (t == null || !cacheKey.equals(sKey)) {
            sKey = cacheKey;
            sCache = new Theme(custom ? rebuildCustom(sp)
                    : ThemePreset.get(ThemePreset.indexOf(name)));
        }
        return sCache;
    }

    /** 用「基准配色 + 形状档 + 材质档 + 动效档」重建一个临时预设 */
    private static ThemePreset rebuildCustom(SharedPreferences sp) {
        int colorIdx = sp.getInt(KEY_COLOR_INDEX, 0);
        int shapeIdx = sp.getInt(KEY_SHAPE, 0);
        int texKind = sp.getInt(KEY_TEXTURE, 0);
        int motionIdx = sp.getInt(KEY_MOTION, 0);

        ThemePreset base = ThemePreset.get(
                Math.max(0, Math.min(ThemePreset.count() - 1, colorIdx)));

        return new ThemePreset(
                base.name + "·合成",
                base.bg,
                base.surface,
                base.accent,
                base.scrim,
                base.terminalScheme,
                shapeAt(shapeIdx),
                texKind == 0 ? ThemeTexture.none() : textureAt(texKind, 0.06f),
                motionAt(motionIdx),
                base.forceDark);
    }

    /** 形状 20 档，与 DrawerThemePage.SHAPE_NAMES 顺序一致 */
    public static ThemeShape shapeAt(int i) {
        switch (Math.max(0, Math.min(19, i))) {
            case 0:  return ThemeShape.classic();
            case 1:  return ThemeShape.manga();
            case 2:  return ThemeShape.flat();
            case 3:  return ThemeShape.pill();
            case 4:  return ThemeShape.soft();
            case 5:  return ThemeShape.outline();
            case 6:  return ThemeShape.softGlass(8f);
            case 7:  return ThemeShape.outlineGlass(10f);
            case 8:  return ThemeShape.ultraGlass(14f);
            case 9:  return ThemeShape.mangaGlass(10f);
            case 10: return ThemeShape.glass(8f);
            case 11: return ThemeShape.deepGlass(12f);
            case 12: return ThemeShape.flatGlass(10f);
            case 13: return ThemeShape.pillGlass(12f);
            case 14: return ThemeShape.textured(32f);
            case 15: return ThemeShape.flatTextured(36f);
            case 16: return ThemeShape.pillTextured(32f);
            case 17: return ThemeShape.glassTextured(10f, 20f);
            case 18: return ThemeShape.deepGlassTextured(14f, 40f);
            default: return ThemeShape.softTextured(36f);
        }
    }

    /** 材质 1..KIND_COUNT；0 = 无 */
    public static ThemeTexture textureAt(int kind, float strength) {
        switch (Math.max(1, Math.min(ThemeTexture.KIND_COUNT, kind))) {
            case ThemeTexture.DOT:        return ThemeTexture.dot(strength);
            case ThemeTexture.GRID:       return ThemeTexture.grid(strength);
            case ThemeTexture.DIAGONAL:   return ThemeTexture.diagonal(strength);
            case ThemeTexture.CHECKER:    return ThemeTexture.checker(strength);
            case ThemeTexture.NOISE:      return ThemeTexture.noise(strength);
            case ThemeTexture.CIRCLES:    return ThemeTexture.circles(strength);
            case ThemeTexture.BRICK:      return ThemeTexture.brick(strength);
            case ThemeTexture.CROSS:      return ThemeTexture.cross(strength);
            case ThemeTexture.HASH:       return ThemeTexture.hash(strength);
            case ThemeTexture.DOTGRID:    return ThemeTexture.dotgrid(strength);
            case ThemeTexture.WAVE:       return ThemeTexture.wave(strength);
            case ThemeTexture.TRIANGLE:   return ThemeTexture.triangle(strength);
            case ThemeTexture.HEXAGON:    return ThemeTexture.hexagon(strength);
            case ThemeTexture.SCALE:      return ThemeTexture.scale(strength);
            case ThemeTexture.STAR:       return ThemeTexture.star(strength);
            case ThemeTexture.CROSSBRICK: return ThemeTexture.crossbrick(strength);
            case ThemeTexture.STRIPE_V:   return ThemeTexture.stripeV(strength);
            case ThemeTexture.DIAMOND:    return ThemeTexture.diamond(strength);
            case ThemeTexture.ZIGZAG:     return ThemeTexture.zigzag(strength);
            case ThemeTexture.ROUNDED:
            default:                      return ThemeTexture.rounded(strength);
        }
    }

    /** 动效 8 档，与 DrawerThemePage.MOTION_NAMES 顺序一致 */
    public static ThemeMotion motionAt(int i) {
        switch (Math.max(0, Math.min(7, i))) {
            case 0:  return ThemeMotion.standard();
            case 1:  return ThemeMotion.snappy();
            case 2:  return ThemeMotion.jelly();
            case 3:  return ThemeMotion.stretch();
            case 4:  return ThemeMotion.rotate();
            case 5:  return ThemeMotion.bounce();
            case 6:  return ThemeMotion.spin();
            default: return ThemeMotion.alphaOnly();
        }
    }

    public static void select(Context c, int index) {
        ThemePreset p = ThemePreset.get(index);
        // 选预设即退出合成态，避免自定义 shape/texture/motion 覆盖预设观感
        prefs(c).edit()
                .putString(KEY_NAME, p.name)
                .putBoolean(KEY_CUSTOM, false)
                .apply();
        TerminalColorsWriter.apply(c, p); // 单向联动终端配色
        invalidate();
    }

    /** ★ 应用合成主题：基准配色 + 形状档 + 材质档 + 动效档 */
    public static void selectCustom(Context c, int colorIndex, int shapeIndex,
                                    int textureKind, int motionIndex) {
        ThemePreset base = ThemePreset.get(
                Math.max(0, Math.min(ThemePreset.count() - 1, colorIndex)));

        prefs(c).edit()
                .putBoolean(KEY_CUSTOM, true)
                .putInt(KEY_COLOR_INDEX, colorIndex)
                .putInt(KEY_SHAPE, shapeIndex)
                .putInt(KEY_TEXTURE, textureKind)
                .putInt(KEY_MOTION, motionIndex)
                .putString(KEY_NAME, base.name + "·合成")
                .apply();

        TerminalColorsWriter.apply(c, base); // 终端配色仍由基准配色决定
        invalidate();
    }

    public static boolean isCustom(Context c) {
        return prefs(c).getBoolean(KEY_CUSTOM, false);
    }

    /**
     * 读回四项选择供网格回显；非合成态返回 {-1,-1,-1,-1}。
     * 老数据只有三项时第 4 位由调用方兜底。
     */
    public static int[] customPick(Context c) {
        SharedPreferences sp = prefs(c);
        if (!sp.getBoolean(KEY_CUSTOM, false)) return new int[] {-1, -1, -1, -1};
        return new int[] {
                sp.getInt(KEY_COLOR_INDEX, 0),
                sp.getInt(KEY_SHAPE, 0),
                sp.getInt(KEY_TEXTURE, 0),
                sp.getInt(KEY_MOTION, 0)
        };
    }

    public static void reset(Context c) {
        prefs(c).edit().clear().apply();
        TerminalColorsWriter.apply(c, ThemePreset.ALL[0]);
        invalidate();
    }

    public static boolean isSelected(Context c, int index) {
        if (isCustom(c)) return false; // 合成态不高亮任何预设
        SharedPreferences sp = prefs(c);
        return ThemePreset.get(index).name.equals(sp.getString(KEY_NAME, ThemePreset.ALL[0].name));
    }

    public static String currentName(Context c) {
        return prefs(c).getString(KEY_NAME, ThemePreset.ALL[0].name);
    }

    public static void invalidate() {
        sCache = null;
        sKey = null;
    }

    private static void migrateIfNeeded(Context c, SharedPreferences sp) {
        if (sp.contains(KEY_NAME)) {
            if (sp.contains(KEY_WALLPAPER)) {
                sp.edit().remove(KEY_WALLPAPER).apply();
            }
            return;
        }
        SharedPreferences old = c.getSharedPreferences(OLD_PREF, Context.MODE_PRIVATE);
        int idx = old.contains(OLD_KEY_PRESET) ? old.getInt(OLD_KEY_PRESET, 0) : 0;
        sp.edit().putString(KEY_NAME, ThemePreset.get(idx).name).apply();
        old.edit().clear().apply();
    }
}
