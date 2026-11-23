package com.termux.app.terminal.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 一套皮肤的原始数据。新增皮肤 = ALL 里加一行，控件零改动。
 *
 * <p>★ 哨兵约定（与 {@link Theme} 保持一致）：
 *
 * <ul>
 *   <li>{@link #UNSET} —— 「未设置」，交由 Theme 自动推导（surface 回退 bg；scrim 按明暗兜底）
 *   <li>{@link #SCRIM_NONE} —— 显式「不要蒙层」（全透明），等同于传入 0x00000000
 * </ul>
 *
 * <p>★ 护眼配色 20 套 = TerminalColorsWriter 的 20 个 key（浅色 11 + 深色 9）一一对应。
 * ★ 形状 20 档各用一次；材质 20 种（含 NONE）各用一次，不重复。
 */
public final class ThemePreset {

    /** 未设置哨兵：与 Theme.UNSET 同值 */
    static final int UNSET = 0xff000000;

    /** 显式「不要蒙层」：全透明黑 */
    public static final int SCRIM_NONE = 0x00000000;

    public final String name;
    public final int bg;
    public final int surface;
    public final int accent;

    /** SCRIM 蒙层色；UNSET=自动按 bg 明暗推导；SCRIM_NONE=不要蒙层；其它值按传入（支持半透明） */
    public final int scrim;

    public final String terminalScheme;
    public final ThemeShape shape;
    public final ThemeTexture texture;
    public final ThemeMotion motion;

    /** null=按 bg 亮度自动判定；true/false=强制深/浅，供全透明主题兜底 */
    public final Boolean forceDark;

    public ThemePreset(
            String name,
            int bg,
            int surface,
            int accent,
            int scrim,
            String terminalScheme,
            ThemeShape shape,
            ThemeTexture texture,
            ThemeMotion motion) {
        this(name, bg, surface, accent, scrim, terminalScheme, shape, texture, motion, null);
    }

    public ThemePreset(
            String name,
            int bg,
            int surface,
            int accent,
            int scrim,
            String terminalScheme,
            ThemeShape shape,
            ThemeTexture texture,
            ThemeMotion motion,
            Boolean forceDark) {
        this.name = name != null ? name : "theme";
        this.bg = bg;
        this.surface = surface;
        this.accent = accent;
        this.scrim = (scrim == 0) ? UNSET : scrim;
        this.terminalScheme = terminalScheme;
        this.shape = shape != null ? shape : ThemeShape.classic();
        this.texture = texture != null ? texture : ThemeTexture.none();
        this.motion = motion != null ? motion : ThemeMotion.standard();
        this.forceDark = forceDark;
    }

    /** 常用：名称 + 底色 + 强调色 + 蒙层 + 终端配色；surface 走自动（=bg） */
    public ThemePreset(String name, int bg, int accent, int scrim, String terminalScheme) {
        this(name, bg, UNSET, accent, scrim, terminalScheme, null, null, null);
    }

    /** 最简：名称 + 底色 + 强调色 */
    public ThemePreset(String name, int bg, int accent) {
        this(name, bg, UNSET, accent, 0, null, null, null, null);
    }

    /* ============================================================
     * ★ 护眼配色 20 套：浅色 11（index 0..10）+ 深色 9（index 11..19）
     *   terminalScheme 一一对应 TerminalColorsWriter 的 20 个 key。
     *
     *   形状 20 档各用一次：
     *     浅色 11 = classic / manga / flat / pill / soft / outline
     *              / softGlass / outlineGlass / ultraGlass / mangaGlass / glass
     *     深色 9  = deepGlass / flatGlass / pillGlass / textured
     *              / flatTextured / pillTextured / glassTextured
     *              / deepGlassTextured / softTextured
     *   材质 20 种（含 NONE）各用一次：
     *     浅色 11 = NONE / DOT / GRID / DIAGONAL / CHECKER / NOISE
     *              / CIRCLES / BRICK / CROSS / HASH / DOTGRID
     *     深色 9  = WAVE / TRIANGLE / HEXAGON / SCALE / STAR
     *              / CROSSBRICK / STRIPE_V / DIAMOND / ZIGZAG
     *   浓度 0.04~0.10；格子 20~40dp；浅色深蒙层、深色轻蒙层。
     * ============================================================ */
    @SuppressWarnings("SpellCheckingInspection")
    public static final ThemePreset[] ALL = {
        /* ================= 浅色系 11（index 0..10） ================= */

        // 00 classic —— NONE
        new ThemePreset(
                "豆青浅绿",
                0xffc9dccb,
                0xffd7e6d8,
                0xff3f6b4d,
                0xe6000000,
                "bean-green-light",
                ThemeShape.classic(),
                ThemeTexture.none(),
                ThemeMotion.standard()),

        // 01 manga —— DOT
        new ThemePreset(
                "米纸浅黄",
                0xfff2ead4,
                0xfff8f2e4,
                0xff8a7a4a,
                0xe6000000,
                "paper-cream-light",
                ThemeShape.manga(),
                ThemeTexture.dot(0.06f),
                ThemeMotion.standard()),

        // 02 flat —— GRID
        new ThemePreset(
                "鼠尾浅灰",
                0xffe5e7d8,
                0xffeff1e6,
                0xff5f7a4a,
                0xe6000000,
                "sage-gray-light",
                ThemeShape.flat(),
                ThemeTexture.grid(0.05f),
                ThemeMotion.standard()),

        // 03 pill —— DIAGONAL
        new ThemePreset(
                "暖砂浅棕",
                0xffe8e0cc,
                0xfff2ecdd,
                0xff8a6a3a,
                0xe6000000,
                "sand-warm-light",
                ThemeShape.pill(),
                ThemeTexture.diagonal(0.06f),
                ThemeMotion.standard()),

        // 04 soft —— CHECKER
        new ThemePreset(
                "雾青浅灰",
                0xffe9eeea,
                0xfff3f6f3,
                0xff3f7a6a,
                0xe6000000,
                "mist-cyan-light",
                ThemeShape.soft(),
                ThemeTexture.checker(0.05f),
                ThemeMotion.standard()),

        // 05 outline —— NOISE
        new ThemePreset(
                "薄荷浅绿",
                0xffe2ece4,
                0xfff0f6f1,
                0xff4a7a5a,
                0xe6000000,
                "mint-light",
                ThemeShape.outline(),
                ThemeTexture.noise(0.06f),
                ThemeMotion.standard()),

        // 06 softGlass(8) —— CIRCLES
        new ThemePreset(
                "奶白浅黄",
                0xfff4eddd,
                0xfffaf5e9,
                0xff8a7744,
                0xe6000000,
                "cream-light",
                ThemeShape.softGlass(8f),
                ThemeTexture.circles(0.05f),
                ThemeMotion.standard()),

        // 07 outlineGlass(10) —— BRICK
        new ThemePreset(
                "拿铁浅棕",
                0xffebe2d2,
                0xfff5efe3,
                0xff8a6a3c,
                0xe6000000,
                "latte-light",
                ThemeShape.outlineGlass(10f),
                ThemeTexture.brick(0.05f),
                ThemeMotion.standard()),

        // 08 ultraGlass(14) —— CROSS
        new ThemePreset(
                "橄榄浅绿",
                0xffdfe4cd,
                0xffeaeecf,
                0xff5f7a3a,
                0xe6000000,
                "olive-light",
                ThemeShape.ultraGlass(14f),
                ThemeTexture.cross(0.06f),
                ThemeMotion.standard()),

        // 09 mangaGlass(10) —— HASH
        new ThemePreset(
                "海盐浅青",
                0xffe4eae8,
                0xfff0f4f2,
                0xff3a6f68,
                0xe6000000,
                "sea-salt-light",
                ThemeShape.mangaGlass(10f),
                ThemeTexture.hash(0.05f),
                ThemeMotion.standard()),

        // 10 glass(8) —— DOTGRID
        new ThemePreset(
                "乌班图灰",
                0xfff4f1ea,
                0xfffaf8f3,
                0xffc45508,
                0xe6000000,
                "ubuntu-light",
                ThemeShape.glass(8f),
                ThemeTexture.dotgrid(0.05f),
                ThemeMotion.standard()),

        /* ================= 深色系 9（index 11..19） ================= */

        // 11 deepGlass(12) —— WAVE
        new ThemePreset(
                "墨绿夜读",
                0xff1b2620,
                0xff24312a,
                0xff7aa88a,
                0x4d000000,
                "ink-green-night",
                ThemeShape.deepGlass(12f),
                ThemeTexture.wave(0.08f),
                ThemeMotion.standard()),

        // 12 flatGlass(10) —— TRIANGLE
        new ThemePreset(
                "墨蓝夜读",
                0xff18222e,
                0xff202c3a,
                0xff6f9bc4,
                0x4d000000,
                "ink-blue-night",
                ThemeShape.flatGlass(10f),
                ThemeTexture.triangle(0.06f),
                ThemeMotion.standard()),

        // 13 pillGlass(12) —— HEXAGON
        new ThemePreset(
                "暖棕夜读",
                0xff241f1b,
                0xff2e2823,
                0xffa88a5f,
                0x59000000,
                "warm-brown-night",
                ThemeShape.pillGlass(12f),
                ThemeTexture.hexagon(0.06f),
                ThemeMotion.standard()),

        // 14 textured(32) —— SCALE
        new ThemePreset(
                "乌班图紫",
                0xff1b1d24,
                0xff24272f,
                0xffe95420,
                0x59000000,
                "ubuntu-purple",
                ThemeShape.textured(32f),
                ThemeTexture.scale(0.06f),
                ThemeMotion.standard()),

        // 15 flatTextured(36) —— STAR
        new ThemePreset(
                "北欧冰蓝",
                0xff2e3440,
                0xff3b4252,
                0xff88c0d0,
                0x4d000000,
                "nord-ice-blue",
                ThemeShape.flatTextured(36f),
                ThemeTexture.star(0.06f),
                ThemeMotion.standard()),

        // 16 pillTextured(32) —— CROSSBRICK
        new ThemePreset(
                "雨林墨绿",
                0xff2d353b,
                0xff3d484d,
                0xffa7c080,
                0x4d000000,
                "rainforest-ink-green",
                ThemeShape.pillTextured(32f),
                ThemeTexture.crossbrick(0.05f),
                ThemeMotion.standard()),

        // 17 glassTextured(10, 20) —— STRIPE_V
        new ThemePreset(
                "复古暖夜",
                0xff282828,
                0xff3c3836,
                0xffd79921,
                0x59000000,
                "retro-warm-night",
                ThemeShape.glassTextured(10f, 20f),
                ThemeTexture.stripeV(0.05f),
                ThemeMotion.standard()),

        // 18 deepGlassTextured(14, 40) —— DIAMOND
        new ThemePreset(
                "日晷暗夜",
                0xff002b36,
                0xff073642,
                0xff268bd2,
                0x4d000000,
                "sundial-dark",
                ThemeShape.deepGlassTextured(14f, 40f),
                ThemeTexture.diamond(0.06f),
                ThemeMotion.standard()),

        // 19 softTextured(36) —— ZIGZAG
        new ThemePreset(
                "玫瑰暗夜",
                0xff191724,
                0xff26233a,
                0xffc4a7e7,
                0x59000000,
                "rose-pine-dark",
                ThemeShape.softTextured(36f),
                ThemeTexture.zigzag(0.06f),
                ThemeMotion.standard()),
    };

    /** 不可变视图，防止外部改数组元素 */
    public static List<ThemePreset> all() {
        List<ThemePreset> l = new ArrayList<>(ALL.length);
        Collections.addAll(l, ALL);
        return Collections.unmodifiableList(l);
    }

    public static ThemePreset get(int index) {
        if (index < 0 || index >= ALL.length) {
            android.util.Log.w(
                    "ThemePreset",
                    "index " + index + " out of [" + 0 + "," + (ALL.length - 1) + "], clamped");
            index = Math.max(0, Math.min(index, ALL.length - 1));
        }
        return ALL[index];
    }

    public static int count() {
        return ALL.length;
    }

    public static int indexOf(String name) {
        if (name != null) {
            for (int i = 0; i < ALL.length; i++) {
                if (ALL[i].name.equals(name)) return i;
            }
        }
        return 0;
    }
}
