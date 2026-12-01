package com.termux.app.terminal.theme;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/**
 * 主题中枢：<b>只做合成</b>，不保留任何“预设”概念。
 *
 * <p>★ 配色唯一真相源是 {@link ThemeColors#ALL}。本类的 {@link #COLOR_NAMES}
 * 与之严格一一对应（长度断言见 {@link #assertConsistent}），加一项配色只改 ThemeColors。
 *
 * <p>★ 四维（配色 / 形状 / 材质 / 动效）全部由本类以 {@code xxxItems()} 暴露为 List，
 * UI（ThemePage）直接 for-each 渲染，不自存平行名字数组。
 *
 * <p>★★ v7：胶囊不再是独立开关，而是圆角滑块的 100 端点。
 * 落盘的 {@code pill} 键仅作旧数据迁移源读取，写入恒为 false；
 * 胶囊语义完全由 {@code corner_pct == 100} 表达（见 {@link #isPill}）。
 *
 * <p>★★ v7.1 修复：
 * <ul>
 *   <li>bug①：selectCustom 不再无条件写 KEY_SHAPE —— 该键是迁移锚点，
 *       被形状网格下标污染后，一旦 corner/stroke 丢失会迁移出错误圆角。</li>
 *   <li>bug②：customPick() 改为先迁移、再基于<b>迁移后</b>的 sp 快照取值，
 *       消除“首次迁移返回默认值”与“读路径写盘后仍读旧快照”。</li>
 *   <li>③：缓存 key 补入 motion_pct，避免幅度变化后命中陈旧 Theme。</li>
 *   <li>④：motionAt(int) 去副作用；原带幅度版本改名 motionAtWithAmp，
 *       避免 getter 静默改全局幅度。</li>
 * </ul>
 */
public final class ThemeStore {
    private static final String TAG = "ThemeStore";

    /* ============================================================
     * 常量：持久化键
     * ============================================================ */
    private static final String PREF = "app_theme";
    private static final String KEY_NAME = "name";
    private static final String KEY_CUSTOM = "custom";
    private static final String KEY_COLOR_INDEX = "color_index";
    /**
     * ★v7.1：仅作<b>旧档位迁移锚点</b>，v7 起<b>不再写入</b>。
     * 原先把形状网格下标写进来，会污染 decomposePreset 的迁移输入，
     * 导致 corner/stroke 丢失时圆角跳变。
     */
    private static final String KEY_SHAPE = "shape";
    /** ★v6 形状改为连续量：圆角%/描边%。KEY_SHAPE 仅留作旧档位迁移源 */
    private static final String KEY_CORNER = "corner_pct";
    private static final String KEY_STROKE = "stroke_pct";
    /** ★v7 已废弃：胶囊并入 corner_pct==100。仅用于识别“老档位是否已迁移”与一次性升级 */
    private static final String KEY_PILL_LEGACY = "pill";
    private static final int DEFAULT_CORNER = 50;   // = radiusScale 1.0（经典）
    private static final int DEFAULT_STROKE = 25;   // = 1.0dp
    private static final String KEY_TEXTURE = "texture";
    private static final String KEY_MOTION = "motion";
    /** ★ v6：动效幅度 0..100（滑块原始百分比） */
    private static final String KEY_MOTION_PCT = "motion_pct";
    /** ★ 材质强度（float 存为 int 万分比，默认 3500 = 0.35） */
    private static final String KEY_TEX_STRENGTH = "tex_strength";
    /** ★ 界面底色透明度（百分比 0..100，100=完全不透明） */
    private static final String KEY_ALPHA = "alpha";
    private static final String OLD_PREF = "drawer_theme";
    private static final String OLD_KEY_PRESET = "preset";
    /** 材质强度默认 / 范围 */
    public static final float DEFAULT_STRENGTH = 0.35f;
    public static final float MIN_STRENGTH = 0.05f;
    public static final float MAX_STRENGTH = 1.00f;
    /** 界面透明度默认 / 范围（百分比） */
    public static final int DEFAULT_ALPHA = 100;
    public static final int MIN_ALPHA = 0;
    public static final int MAX_ALPHA = 100;
    /** 全透配色 key（对应 ThemeColors.keyList() 首位） */
    private static final String CLEAR_KEY = "glass-clear";
    private static final int UNSET_ALPHA = ThemeColors.UNSET;
    /** 动效幅度默认（滑块原始百分比，50 = 预设原始强度） */
    private static final int DEFAULT_MOTION_PCT = 50;

    /* ============================================================
     * 缓存
     * ============================================================ */
    private static volatile Theme sCache;
    private static volatile String sKey;

    private ThemeStore() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /* ============================================================
     * ★ v6：UI 选择态（内存）
     * 注意：只有动效幅度需要独立字段——圆角/描边/透明度在
     * selectCustom 里以参数参与落盘，无需长期持有。
     * ============================================================ */
    /** 动效幅度 0..100（滑块原始百分比，默认 50 = 预设原始强度） */
    private static int mPickMotionAmp = DEFAULT_MOTION_PCT;

    /** 当前内存态动效幅度 */
    public static int motionPct() {
        // 顺带确保活源与已绑定 View 同步（冷启动 / 配置变更后首次按压读到正确幅度）
        ThemeMotion.setLiveAmplitude(mPickMotionAmp);
        return mPickMotionAmp;
    }

    /** 页面滑块拖动时同步内存态 */
    public static void setMotionPct(int pct) {
        mPickMotionAmp = Math.max(0, Math.min(100, pct));
        ThemeMotion.setLiveAmplitude(mPickMotionAmp);
    }

    /** rebuildCustom 预读用：只从 sp 读，不写内存态 */
    private static int motionPctOf(SharedPreferences sp) {
        return sp.getInt(KEY_MOTION_PCT, DEFAULT_MOTION_PCT);
    }

    /* ============================================================
     * 配色：中文名不再单列一张表，唯一名字源 = ThemeColors.ALL[i].displayName
     * ============================================================ */
    /**
     * 形状 5 档名字表。★v7 起<b>仅迁移用</b>，v7 无 UI 入口
     *（形状区只剩 圆角/描边 滑块；胶囊 = 圆角 100）。
     * 顺序同 {@link #shapeAt(int)}。
     */
    private static final String[] SHAPE_NAMES = {"经典", "漫画", "扁平", "胶囊", "微圆"};
    /** 动效维度名字表（唯一口径，顺序同 {@link #motionAt(int)}） */
    private static final String[] MOTION_NAMES = {"标准", "干脆", "果冻", "拉伸", "摇摆", "弹跳", "旋涡", "淡入"};

    static {
        assertConsistent();
    }

    /** 名字与颜色同处一条记录，无需校验两表同序 */
    private static void assertConsistent() {
        for (int i = 0; i < ThemeColors.count(); i++) {
            if (ThemeColors.at(i) == null) {
                throw new ExceptionInInitializerError("ThemeColors.ALL[" + i + "] 为空");
            }
        }
    }

    public static int colorCount() {
        return ThemeColors.count();
    }

    public static String colorName(int i) {
        return ThemeColors.at(i).displayName;
    }

    /** 由下标取颜色组（唯一取色口径，越界钳制） */
    public static ThemeColors colorsAt(int i) {
        return ThemeColors.of(Math.max(0, Math.min(colorCount() - 1, i)));
    }

    /* ============================================================
     * 持久化区（恒合成态）
     * ============================================================ */
    public static Theme get(Context c) {
        SharedPreferences sp = prefs(c);
        migrateIfNeeded(c, sp);
        sp = ensureDefaults(sp);
        String cacheKey = sp.getString(KEY_NAME, "")
                + "|" + sp.getInt(KEY_COLOR_INDEX, 0)
                + "|" + sp.getInt(KEY_SHAPE, 0)
                + "|" + sp.getInt(KEY_TEXTURE, 0)
                + "|" + sp.getInt(KEY_MOTION, 0)
                + "|" + sp.getInt(KEY_TEX_STRENGTH, 0)
                + "|" + sp.getInt(KEY_ALPHA, DEFAULT_ALPHA)
                + "|" + sp.getInt(KEY_CORNER, DEFAULT_CORNER)
                + "|" + sp.getInt(KEY_STROKE, DEFAULT_STROKE)
                + "|" + sp.getInt(KEY_MOTION_PCT, DEFAULT_MOTION_PCT);  // ★③ 补入，防陈旧缓存
        Theme t = sCache;
        if (t == null || !cacheKey.equals(sKey)) {
            sKey = cacheKey;
            sCache = rebuildCustom(sp);
        }
        return sCache;
    }

    /** 首次启动 / 字段缺失：补一套合成默认值（不再摊平任何“预设”） */
    private static SharedPreferences ensureDefaults(SharedPreferences sp) {
        if (sp.getBoolean(KEY_CUSTOM, false)) return sp;
        int alpha = sanitizeAlphaWithColor(sp.getInt(KEY_COLOR_INDEX, 0),
                sp.getInt(KEY_ALPHA, DEFAULT_ALPHA));
        sp.edit()
                .putBoolean(KEY_CUSTOM, true)
                .putInt(KEY_COLOR_INDEX, 0)
                .putInt(KEY_SHAPE, 0)
                .putInt(KEY_TEXTURE, 0)
                .putInt(KEY_MOTION, 0)
                .putInt(KEY_TEX_STRENGTH, floatToStore(DEFAULT_STRENGTH))
                .putInt(KEY_ALPHA, alpha)
                .putInt(KEY_CORNER, DEFAULT_CORNER)
                .putInt(KEY_STROKE, DEFAULT_STROKE)
                .putInt(KEY_MOTION_PCT, DEFAULT_MOTION_PCT)
                .putString(KEY_NAME, colorName(0) + "·合成")
                .apply();
        return sp;
    }

    /** 由当前选择组装 Theme（preset 已删除，直接喂字段） */
    private static Theme rebuildCustom(SharedPreferences sp) {
        int colorIdx = sp.getInt(KEY_COLOR_INDEX, 0);
        int texKind = sp.getInt(KEY_TEXTURE, 0);
        int motionIdx = sp.getInt(KEY_MOTION, 0);
        mPickMotionAmp = sp.getInt(KEY_MOTION_PCT, DEFAULT_MOTION_PCT);
        float strength = storeToFloat(sp.getInt(KEY_TEX_STRENGTH, floatToStore(DEFAULT_STRENGTH)));
        ThemeColors base = colorsAt(colorIdx);
        int alphaPct = sp.getInt(KEY_ALPHA, DEFAULT_ALPHA);
        int bg = applyAlpha(base.bg, alphaPct);
        int surface = applyAlpha(base.surfaceOf() == UNSET_ALPHA ? base.bg : base.surfaceOf(),
                Math.max(alphaPct, 12));
        return new Theme(
                colorName(colorIdx) + "·合成",
                bg, surface, base.accent,
                alphaPct >= 100 ? base.scrimOf() : ThemeColors.SCRIM_NONE,
                base.key,
                customShape(sp),   // ★v7：连续量（圆角/描边），胶囊 = 圆角 100
                texKind == 0 ? ThemeTexture.none() : textureAt(texKind, strength),
                motionAt(motionIdx),
                scrimToForceDark(base.scrimOf()));
    }

    private static Boolean scrimToForceDark(int scrim) {
        if (scrim == ThemeColors.SCRIM_NONE) return null;
        return scrim != ThemeColors.SCRIM_LIGHT;
    }

    /* ============================================================
     * ★ 应用合成主题（唯一设置入口）
     * ============================================================ */

    /**
     * ★ 兼容壳：v6 七参签名（无形状连续量）。
     * 形状连续量取当前落盘值，保证老调用方不会把已存的圆角/描边冲掉。
     */
    public static void selectCustom(Context c, int colorIndex, int shapeIndex,
                                     int textureKind, int motionIndex,
                                     float strength, int alphaPct) {
        selectCustom(c, colorIndex, textureKind, motionIndex,
                strength, alphaPct, cornerPct(c), strokePct(c), mPickMotionAmp);
    }

    /** ★兼容壳：v6 十参（含 pill）。shapeIndex 与 pill 均被忽略 */
    public static void selectCustom(Context c, int colorIndex, int shapeIndex,
                                     int textureKind, int motionIndex, float strength,
                                     int alphaPct, int cornerPct, int strokePct, boolean pill) {
        selectCustom(c, colorIndex, textureKind, motionIndex, strength,
                alphaPct, cornerPct, strokePct, mPickMotionAmp);
    }

    /**
     * ★兼容壳：9 实参（Context+8）。供 reset() 等内部调用，
     * 幅度取当前内存态 mPickMotionAmp，避免调用方再传一个魔数。
     */
    public static void selectCustom(Context c, int colorIndex, int textureKind,
                                    int motionIndex, float strength, int alphaPct,
                                    int cornerPct, int strokePct) {
        selectCustom(c, colorIndex, textureKind, motionIndex, strength,
                alphaPct, cornerPct, strokePct, mPickMotionAmp);
    }

    /** ★兼容壳：v7 九参（带 shapeIndex）。shapeIndex 仅用于旧网格回显，<b>不落盘</b> */
    public static void selectCustom(Context c, int colorIndex, int shapeIndex,
                                     int textureKind, int motionIndex, float strength,
                                     int alphaPct, int cornerPct, int strokePct,
                                     int motionPct) {
        selectCustom(c, colorIndex, textureKind, motionIndex, strength,
                alphaPct, cornerPct, strokePct, motionPct);
    }

    /**
     * ★v7.1 八参主入口：形状连续量（圆角% / 描边%）+ 动效幅度。
     * cornerPct == 100 即胶囊，不再有独立布尔。
     * ★不再接收 shapeIndex：KEY_SHAPE 是迁移锚点，不能被网格下标污染（bug①）。
     */
    public static void selectCustom(Context c, int colorIndex,
                                     int textureKind, int motionIndex, float strength,
                                     int alphaPct, int cornerPct, int strokePct,
                                     int motionPct) {
        mPickMotionAmp = Math.max(0, Math.min(100, motionPct));
        // ★t9.7：落盘后广播活源，抽屉/终端里已 attach 的真实按钮立即跟手
        ThemeMotion.setLiveAmplitude(mPickMotionAmp);
        int ci = Math.max(0, Math.min(colorCount() - 1, colorIndex));
        int a = sanitizeAlphaWithColor(ci, alphaPct);
        prefs(c).edit()
                .putBoolean(KEY_CUSTOM, true)
                .putInt(KEY_COLOR_INDEX, ci)
                // ★v7.1：不再 putInt(KEY_SHAPE, ...) —— 迁移锚点保持原值
                .putInt(KEY_CORNER, Math.max(0, Math.min(100, cornerPct)))
                .putInt(KEY_STROKE, Math.max(0, Math.min(100, strokePct)))
                .putBoolean(KEY_PILL_LEGACY, false)   // ★v7 恒写 false，语义已并入 corner_pct
                .putInt(KEY_TEXTURE, textureKind)
                .putInt(KEY_MOTION, motionIndex)
                .putInt(KEY_MOTION_PCT, Math.max(0, Math.min(100, motionPct)))
                .putInt(KEY_TEX_STRENGTH, floatToStore(strength))
                .putInt(KEY_ALPHA, a)
                .putString(KEY_NAME, colorName(ci) + "·合成")
                .apply();
        // 终端 19 色用未叠透明度的原色，避免把 alpha 写进 colors.properties
        TerminalColorsWriter.apply(c, colorsAt(ci));
        invalidate();
    }

    /** 给颜色叠百分比透明度（100 原样返回） */
    public static int applyAlpha(int color, int alphaPct) {
        if (color == ThemeColors.UNSET) return color;
        int a = Math.max(MIN_ALPHA, Math.min(MAX_ALPHA, alphaPct));
        if (a >= MAX_ALPHA) return color;
        return (color & 0x00ffffff) | (Math.round((color >>> 24) * a / 100f) << 24);
    }

    /** 是否为全透配色 */
    public static boolean isClearColor(int colorIndex) {
        return CLEAR_KEY.equals(colorsAt(colorIndex).key);
    }

    /**
     * 全透配色 + 100% 不透明 = 看不出效果，自动降到 85%；
     * 非全透配色且 alpha 为 0 时复位到 100%，避免误拖成全隐。
     */
    public static int sanitizeAlphaWithColor(int colorIndex, int alphaPct) {
        int a = Math.max(MIN_ALPHA, Math.min(MAX_ALPHA, alphaPct));
        if (isClearColor(colorIndex) && a >= MAX_ALPHA) return 85;
        if (!isClearColor(colorIndex) && a == 0) return MAX_ALPHA;
        return a;
    }

    public static int customAlpha(Context c) {
        return prefs(c).getInt(KEY_ALPHA, DEFAULT_ALPHA);
    }

    /* ============ 形状连续量读写 + 旧档位迁移 ============ */

    public static int cornerPct(Context c) {
        return prefs(c).getInt(KEY_CORNER, DEFAULT_CORNER);
    }

    public static int strokePct(Context c) {
        return prefs(c).getInt(KEY_STROKE, DEFAULT_STROKE);
    }

    /** ★v7：胶囊 = 圆角端点，唯一判据 */
    public static boolean isPill(Context c) {
        return cornerPct(c) >= ThemeShape.CORNER_PILL;
    }

    /** 圆角/描边是否已写过（false = 老版本升级上来，需迁移） */
    private static boolean shapeMigrated(SharedPreferences sp) {
        return sp.contains(KEY_CORNER) && sp.contains(KEY_STROKE);
    }

    /**
     * ★旧档位 → 连续量 一次性迁移：读到旧 shape 下标，映射成 圆角%/描边% 并写盘。
     * 老版本若存过 pill=true，这里一并折成圆角 100，保证旧胶囊主题外观不丢。
     *
     * @return 迁移后的（或未迁移时的当前）圆角/描边，供调用方<b>直接</b>使用，
     *         避免拿着迁移前的 sp 快照读到默认值（bug②）
     */
    public static int[] migrateShapeIfNeeded(Context c) {
        SharedPreferences sp = prefs(c);
        if (shapeMigrated(sp)) {
            return new int[]{sp.getInt(KEY_CORNER, DEFAULT_CORNER),
                    sp.getInt(KEY_STROKE, DEFAULT_STROKE)};
        }
        int[] v = ThemeShape.decomposePreset(sp.getInt(KEY_SHAPE, 0));
        int corner = v[0];
        if (sp.getBoolean(KEY_PILL_LEGACY, false)) corner = ThemeShape.CORNER_PILL;
        sp.edit()
                .putInt(KEY_CORNER, corner)
                .putInt(KEY_STROKE, v[1])
                .putBoolean(KEY_PILL_LEGACY, false)
                .apply();
        return new int[]{corner, v[1]};
    }

    /** buildTheme 用：按连续量构造 ThemeShape */
    public static ThemeShape customShape(Context c) {
        migrateShapeIfNeeded(c);
        return customShape(prefs(c));
    }

    /**
     * 供 rebuildCustom(SharedPreferences) 内部使用：
     * 该方法入参只有 sp、没有 Context，不能直接调 customShape(Context)。
     */
    private static ThemeShape customShape(SharedPreferences sp) {
        int corner, stroke;
        if (!shapeMigrated(sp)) {
            int[] v = ThemeShape.decomposePreset(sp.getInt(KEY_SHAPE, 0));
            corner = v[0];
            if (sp.getBoolean(KEY_PILL_LEGACY, false)) corner = ThemeShape.CORNER_PILL;
            stroke = v[1];
            sp.edit()
                    .putInt(KEY_CORNER, corner)
                    .putInt(KEY_STROKE, stroke)
                    .putBoolean(KEY_PILL_LEGACY, false)
                    .apply();
        } else {
            corner = sp.getInt(KEY_CORNER, DEFAULT_CORNER);
            stroke = sp.getInt(KEY_STROKE, DEFAULT_STROKE);
        }
        return ThemeShape.of(
                ThemeShape.pctToRadius(corner),
                ThemeShape.pctToStroke(stroke));
    }

    public static boolean isCustom(Context c) {
        return true; // 恒合成态
    }

    /**
     * 读回选择供网格回显。★v7：长度 9（末位 PICK_PILL 保留但恒为 0/只读兼容）
     * ★v7.1：先迁移、再基于<b>迁移结果</b>取值，消除首次迁移读到默认值的窗口。
     */
    public static int[] customPick(Context c) {
        SharedPreferences sp = prefs(c);
        int[] shape = migrateShapeIfNeeded(c);   // ★先迁移，拿到权威值
        return new int[]{
                sp.getInt(KEY_COLOR_INDEX, 0),
                sp.getInt(KEY_SHAPE, 0),          // 迁移锚点，只读
                sp.getInt(KEY_TEXTURE, 0),
                sp.getInt(KEY_MOTION, 0),
                sp.getInt(KEY_TEX_STRENGTH, floatToStore(DEFAULT_STRENGTH)),
                sp.getInt(KEY_ALPHA, DEFAULT_ALPHA),
                shape[0],                         // ★圆角：用迁移结果
                shape[1],                         // ★描边：用迁移结果
                shape[0] >= ThemeShape.CORNER_PILL ? 1 : 0   // ★只读派生值
        };
    }

    /** customPick() 下标常量：6=圆角% 7=描边% 8=胶囊(★v7 只读派生，写入无效) */
    public static final int PICK_CORNER = 6, PICK_STROKE = 7, PICK_PILL = 8;

    public static float customStrength(Context c) {
        return storeToFloat(prefs(c).getInt(KEY_TEX_STRENGTH, floatToStore(DEFAULT_STRENGTH)));
    }

    /** 供 UI 把 customPick 里的强度 int（万分比）转回 float */
    public static float storeToFloatPublic(int stored) {
        return storeToFloat(stored);
    }

    public static void reset(Context c) {
        prefs(c).edit().clear().apply();
        invalidate();
        // ★v7.1：八参主入口签名为 (c, color, texture, motion, strength, alpha, corner, stroke)
        selectCustom(c, 0, 0, 0, DEFAULT_STRENGTH, DEFAULT_ALPHA,
                DEFAULT_CORNER, DEFAULT_STROKE);
    }

    public static String currentName(Context c) {
        return prefs(c).getString(KEY_NAME, colorName(0) + "·合成");
    }

    /** ★ 诊断：返回当前落盘状态。仅 DEBUG 使用，Release 建议裁掉 */
    public static String diagState(Context c) {
        try {
            SharedPreferences sp = prefs(c);
            return " 存idx=" + sp.getInt(KEY_COLOR_INDEX, -1)
                    + " 存名=" + sp.getString(KEY_NAME, "?")
                    + " custom=" + sp.getBoolean(KEY_CUSTOM, false)
                    + " alpha=" + sp.getInt(KEY_ALPHA, -1)
                    + " corner=" + sp.getInt(KEY_CORNER, -1)
                    + " stroke=" + sp.getInt(KEY_STROKE, -1);
        } catch (Throwable t) {
            return " 诊断失败:" + t.getMessage();
        }
    }

    public static void invalidate() {
        sCache = null;
        sKey = null;
    }

    private static void migrateIfNeeded(Context c, SharedPreferences sp) {
        if (sp.contains(KEY_NAME)) {
            if (sp.contains("wallpaper")) {
                sp.edit().remove("wallpaper").apply();
            }
            return;
        }
        // 不做任何旧预设平移：直接落到合成默认态
        SharedPreferences old = c.getSharedPreferences(OLD_PREF, Context.MODE_PRIVATE);
        old.edit().clear().apply();
        sp.edit().putString(KEY_NAME, colorName(0) + "·合成").apply();
    }

    private static int floatToStore(float v) {
        return Math.round(Math.max(MIN_STRENGTH, Math.min(MAX_STRENGTH, v)) * 10000f);
    }

    private static float storeToFloat(int stored) {
        return stored / 10000f;
    }

    /* ============================================================
     * 工厂区
     * ============================================================ */
    /**
     * 形状 5 档（★v7 起仅迁移用，无 UI 入口），顺序同 {@link #SHAPE_NAMES}；
     * 越界钳到末档。
     */
    public static ThemeShape shapeAt(int i) {
        switch (Math.max(0, Math.min(shapeCount() - 1, i))) {
            case 0:
                return ThemeShape.classic();
            case 1:
                return ThemeShape.manga();
            case 2:
                return ThemeShape.flat();
            case 3:
                return ThemeShape.pill();
            default:
                return ThemeShape.soft();
        }
    }

    public static int shapeCount() {
        return SHAPE_NAMES.length;
    }

    public static String shapeName(int i) {
        return SHAPE_NAMES[Math.max(0, Math.min(SHAPE_NAMES.length - 1, i))];
    }

    public static ThemeTexture textureAt(int kind, float strength) {
        switch (Math.max(1, Math.min(ThemeTexture.KIND_COUNT, kind))) {
            case ThemeTexture.DOT:
                return ThemeTexture.dot(strength);
            case ThemeTexture.GRID:
                return ThemeTexture.grid(strength);
            case ThemeTexture.DIAGONAL:
                return ThemeTexture.diagonal(strength);
            case ThemeTexture.CHECKER:
                return ThemeTexture.checker(strength);
            case ThemeTexture.NOISE:
                return ThemeTexture.noise(strength);
            case ThemeTexture.CIRCLES:
                return ThemeTexture.circles(strength);
            case ThemeTexture.BRICK:
                return ThemeTexture.brick(strength);
            case ThemeTexture.CROSS:
                return ThemeTexture.cross(strength);
            case ThemeTexture.HASH:
                return ThemeTexture.hash(strength);
            case ThemeTexture.DOTGRID:
                return ThemeTexture.dotgrid(strength);
            case ThemeTexture.WAVE:
                return ThemeTexture.wave(strength);
            case ThemeTexture.TRIANGLE:
                return ThemeTexture.triangle(strength);
            case ThemeTexture.HEXAGON:
                return ThemeTexture.hexagon(strength);
            case ThemeTexture.SCALE:
                return ThemeTexture.scale(strength);
            case ThemeTexture.STAR:
                return ThemeTexture.star(strength);
            case ThemeTexture.CROSSBRICK:
                return ThemeTexture.crossbrick(strength);
            case ThemeTexture.STRIPE_V:
                return ThemeTexture.stripeV(strength);
            case ThemeTexture.DIAMOND:
                return ThemeTexture.diamond(strength);
            case ThemeTexture.ZIGZAG:
                return ThemeTexture.zigzag(strength);
            case ThemeTexture.ROUNDED:
            default:
                return ThemeTexture.rounded(strength);
        }
    }

    /** ★v7.1：无副作用取动效（幅度沿用活源）。原 motionAt(i, -1) 的等价替代 */
    /**
     * ★兼容壳：v7.1 原签名为 {@code motionAt(int, int)}，ThemePage 有 4 处按双参调用
     * （第二参是"幅度滑条实时值"，经 setLiveAmplitude 进活源）。拆单参后这些调用全部编译失败，
     * 故保留双参入口。pct<0 时等价纯净版 motionAt(int)。
     */
    public static ThemeMotion motionAt(int i, int pct) {
        return motionAtWithAmp(i, pct);
    }

    public static ThemeMotion motionAt(int i) {
        switch (Math.max(0, Math.min(7, i))) {
            case 0:
                return ThemeMotion.standard();
            case 1:
                return ThemeMotion.snappy();
            case 2:
                return ThemeMotion.jelly();
            case 3:
                return ThemeMotion.stretch();
            case 4:
                return ThemeMotion.rotate();
            case 5:
                return ThemeMotion.bounce();
            case 6:
                return ThemeMotion.spin();
            default:
                return ThemeMotion.alphaOnly();
        }
    }

    /** ★带幅度的预设取用：pct<0 表示“不指定，沿用活源”，>=0 则写入该幅度 */
    public static ThemeMotion motionAtWithAmp(int i, int pct) {
        if (pct >= 0) ThemeMotion.setLiveAmplitude(pct);
        return motionAt(i);
    }

    public static int motionCount() {
        return MOTION_NAMES.length;
    }

    public static String motionName(int i) {
        return MOTION_NAMES[Math.max(0, Math.min(MOTION_NAMES.length - 1, i))];
    }

    /* ============================================================
     * ★ 四维条目（UI 直接 for-each，不自存平行名字数组）
     * ============================================================ */
    public static List<ColorItem> colorItems() {
        List<ColorItem> out = new ArrayList<ColorItem>();
        for (int i = 0; i < ThemeColors.count(); i++) {
            ThemeColors c = ThemeColors.at(i);
            out.add(new ColorItem(i, c.displayName, c.key, c.bg, c.accent));
        }
        return out;
    }

    public static List<ShapeItem> shapeItems() {
        List<ShapeItem> out = new ArrayList<ShapeItem>();
        for (int i = 0; i < shapeCount(); i++) {
            out.add(new ShapeItem(i, shapeName(i), shapeAt(i)));
        }
        return out;
    }

    /** ★v7.3：材质条目含 NONE(0) 在首位 —— 网格下标 ≡ kind，一条线通到底 */
    public static List<TextureItem> textureItems() {
        List<TextureItem> out = new ArrayList<TextureItem>();
        for (int i = 0; i <= ThemeTexture.KIND_COUNT; i++) {
            out.add(new TextureItem(i, ThemeTexture.nameOf(i), i));
        }
        return out;
    }

    public static List<MotionItem> motionItems() {
        List<MotionItem> out = new ArrayList<MotionItem>();
        for (int i = 0; i < motionCount(); i++) {
            out.add(new MotionItem(i, motionName(i), motionAt(i)));
        }
        return out;
    }

    public static final class ColorItem {
        public final int index;
        public final String name;
        public final String key;
        public final int bg;
        public final int accent;

        ColorItem(int index, String name, String key, int bg, int accent) {
            this.index = index;
            this.name = name;
            this.key = key;
            this.bg = bg;
            this.accent = accent;
        }
    }

    public static final class ShapeItem {
        public final int index;
        public final String name;
        public final ThemeShape shape;

        ShapeItem(int index, String name, ThemeShape shape) {
            this.index = index;
            this.name = name;
            this.shape = shape;
        }
    }

    public static final class TextureItem {
        public final int index;
        public final String name;
        public final int kind;

        TextureItem(int index, String name, int kind) {
            this.index = index;
            this.name = name;
            this.kind = kind;
        }
    }

    public static final class MotionItem {
        public final int index;
        public final String name;
        public final ThemeMotion motion;

        MotionItem(int index, String name, ThemeMotion motion) {
            this.index = index;
            this.name = name;
            this.motion = motion;
        }
    }
}
