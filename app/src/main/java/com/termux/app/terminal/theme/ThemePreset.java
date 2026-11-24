package com.termux.app.terminal.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 一套皮肤的原始数据。新增皮肤 = ALL 里加一行，控件零改动。
 */
public final class ThemePreset {

    /** 未设置哨兵：实际定义见 {@link ThemeColors#UNSET} */

    /** 未设置哨兵：与 Theme.UNSET 同值 */
    static final int UNSET = ThemeColors.UNSET;

    /** 显式「不要蒙层」：全透明黑 */
    public static final int SCRIM_NONE = ThemeColors.SCRIM_NONE;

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
     *   颜色一律从 ThemeColors 的 color 组读取，本类不含任何色值字面量。
     *   形状 20 档、材质 20 种（含 NONE）各用一次，不重复。
     * ============================================================ */
    @SuppressWarnings("SpellCheckingInspection")
    public static final ThemePreset[] ALL = {
        // 00 豆青浅绿
        ThemePreset.from("豆青浅绿", "bean-green-light",
                ThemeShape.classic(), ThemeTexture.none()),
        // 01 米纸浅黄
        ThemePreset.from("米纸浅黄", "paper-cream-light",
                ThemeShape.manga(), ThemeTexture.dot(0.06f)),
        // 02 鼠尾浅灰
        ThemePreset.from("鼠尾浅灰", "sage-gray-light",
                ThemeShape.flat(), ThemeTexture.grid(0.05f)),
        // 03 暖砂浅棕
        ThemePreset.from("暖砂浅棕", "sand-warm-light",
                ThemeShape.pill(), ThemeTexture.diagonal(0.06f)),
        // 04 雾青浅灰
        ThemePreset.from("雾青浅灰", "mist-cyan-light",
                ThemeShape.soft(), ThemeTexture.checker(0.05f)),
        // 05 薄荷浅绿
        ThemePreset.from("薄荷浅绿", "mint-light",
                ThemeShape.outline(), ThemeTexture.noise(0.06f)),
        // 06 奶白浅黄
        ThemePreset.from("奶白浅黄", "cream-light",
                ThemeShape.softGlass(8f), ThemeTexture.circles(0.05f)),
        // 07 拿铁浅棕
        ThemePreset.from("拿铁浅棕", "latte-light",
                ThemeShape.outlineGlass(10f), ThemeTexture.brick(0.05f)),
        // 08 橄榄浅绿
        ThemePreset.from("橄榄浅绿", "olive-light",
                ThemeShape.ultraGlass(14f), ThemeTexture.cross(0.06f)),
        // 09 海盐浅青
        ThemePreset.from("海盐浅青", "sea-salt-light",
                ThemeShape.mangaGlass(10f), ThemeTexture.hash(0.05f)),
        // 10 乌班图灰
        ThemePreset.from("乌班图灰", "ubuntu-light",
                ThemeShape.glass(8f), ThemeTexture.dotgrid(0.05f)),
        // 11 墨绿夜读
        ThemePreset.from("墨绿夜读", "ink-green-night",
                ThemeShape.deepGlass(12f), ThemeTexture.wave(0.08f)),
        // 12 墨蓝夜读
        ThemePreset.from("墨蓝夜读", "ink-blue-night",
                ThemeShape.flatGlass(10f), ThemeTexture.triangle(0.06f)),
        // 13 暖棕夜读
        ThemePreset.from("暖棕夜读", "warm-brown-night",
                ThemeShape.pillGlass(12f), ThemeTexture.hexagon(0.06f)),
        // 14 乌班图紫
        ThemePreset.from("乌班图紫", "ubuntu-purple",
                ThemeShape.textured(32f), ThemeTexture.scale(0.06f)),
        // 15 北欧冰蓝
        ThemePreset.from("北欧冰蓝", "nord-ice-blue",
                ThemeShape.flatTextured(36f), ThemeTexture.star(0.06f)),
        // 16 雨林墨绿
        ThemePreset.from("雨林墨绿", "rainforest-ink-green",
                ThemeShape.pillTextured(32f), ThemeTexture.crossbrick(0.05f)),
        // 17 复古暖夜
        ThemePreset.from("复古暖夜", "retro-warm-night",
                ThemeShape.glassTextured(10f, 20f), ThemeTexture.stripeV(0.05f)),
        // 18 日晷暗夜
        ThemePreset.from("日晷暗夜", "sundial-dark",
                ThemeShape.deepGlassTextured(14f, 40f), ThemeTexture.diamond(0.06f)),
        // 19 玫瑰暗夜
        ThemePreset.from("玫瑰暗夜", "rose-pine-dark",
                ThemeShape.softTextured(36f), ThemeTexture.zigzag(0.06f)),
    };

    /** ★ 一个函数从 color 组组装预设：四个参数，零色值。surface / scrim 也由 color 组提供。 */
    public static ThemePreset from(String name, String terminalScheme,
            ThemeShape shape, ThemeTexture texture) {
        ThemeColors c = ThemeColors.of(terminalScheme);
        return new ThemePreset(
                name,
                c.bg,
                c.surfaceOf(),
                c.accent,
                c.scrimOf(),                c.key,
                shape,
                texture,
                ThemeMotion.standard());
    }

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
