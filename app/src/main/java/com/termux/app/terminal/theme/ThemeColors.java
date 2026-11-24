package com.termux.app.terminal.theme;

/**
 * ★ 全工程唯一的色值来源（single source of truth）。
 *
 * <p>一组皮肤的颜色是一个整体：界面色（bg / surface / accent / scrim）与终端 19 色
 * 全装在这里，用 {@link #of(String)} 一个函数拿齐。两个消费方都只读它，不再各存一份：
 *
 * <pre>{@code
 * ThemeColors c = ThemeColors.of("mint-light");  // ← 唯一入口
 * c.bg / c.resolveSurface() / c.accent / c.scrim   // ① 预设组装（ThemePreset.from）
 * c.terminalBody()                                 // ② 终端落盘（TerminalColorsWriter.apply）
 * }</pre>
 *
 * <p>★ 哨兵约定（与 {@link Theme}、{@link ThemePreset} 保持一致）：
 *
 * <ul>
 *   <li>{@link #UNSET} —— 「未设置」，交由 Theme 自动推导（surface 回退 bg；scrim 按明暗兜底）
 *   <li>{@link #SCRIM_NONE} —— 显式「不要蒙层」（全透明）。注意 0x00000000 字面量就是 0，别写裸 0
 * </ul>
 *
 * <p>★ 浅色 11（index 0..10）+ 深色 9（index 11..19）= 20 组，顺序即 UI 展示顺序，
 * 与 {@link ThemePreset#ALL} 严格一一对应。改配色只改本文件的 {@link #of(String)}。
 */
public final class ThemeColors {

    /** 未设置哨兵：与 Theme.UNSET 同值 */
    public static final int UNSET = 0xff000000;

    /** 显式「不要蒙层」：全透明黑 */
    public static final int SCRIM_NONE = 0x00000000;

    /** 浅色主题统一深蒙层 */
    public static final int SCRIM_LIGHT = 0xe6000000;

    /** 深色主题统一轻蒙层 */
    public static final int SCRIM_DARK = 0x4d000000;

    /** 深色主题稍重一档的蒙层 */
    public static final int SCRIM_DARK_SOFT = 0x59000000;

    /** 终端配色 19 个键，顺序即 colors.properties 的写入顺序 */
    public static final String[] SLOT_NAMES = {
        "background", "foreground", "cursor",
        "color0", "color1", "color2", "color3", "color4", "color5", "color6", "color7",
        "color8", "color9", "color10", "color11", "color12", "color13", "color14", "color15"
    };

    /** 20 个稳定英文 key，顺序即 UI 展示顺序 */
    public static final String[] KEYS = {
"bean-green-light", "paper-cream-light", "sage-gray-light", "sand-warm-light", "mist-cyan-light", "mint-light", "cream-light", "latte-light", "olive-light", "sea-salt-light", "ubuntu-light", "ink-green-night", "ink-blue-night", "warm-brown-night", "ubuntu-purple", "nord-ice-blue", "rainforest-ink-green", "retro-warm-night", "sundial-dark", "rose-pine-dark"
    };

    public final String key;
    public final String displayName;
    public final int bg;
    public final int surface;
    public final int accent;
    public final int scrim;

    /** 终端 19 色（#RRGGBB，无 alpha），顺序同 {@link #SLOT_NAMES} */
    private final String[] terminal;

    public ThemeColors(String key, String displayName, int bg, int surface, int accent,
            int scrim, String[] terminal) {
        this.key = key;
        this.displayName = displayName;
        this.bg = bg;
        this.surface = surface;
        this.accent = accent;
        this.scrim = scrim;
        this.terminal = terminal;
    }

    /** surface 未显式给定时回退为 bg */
    public int resolveSurface() {
        return surface == UNSET ? bg : surface;
    }

    /* ---------------- 终端配色（供 TerminalColorsWriter 消费） ---------------- */

    /** 19 行 #RRGGBB 副本，顺序 background, foreground, cursor, color0..color15 */
    public String[] terminalColors() {
        return terminal.clone();
    }

    /** 可直接落盘的 colors.properties 正文（19 行，每行以 \n 结尾） */
    public String terminalBody() {
        StringBuilder sb = new StringBuilder(terminal.length * 20);
        for (int i = 0; i < terminal.length; i++) {
            sb.append(SLOT_NAMES[i]).append('=').append(terminal[i]).append('\n');
        }
        return sb.toString();
    }

    /**
     * 取本组的 surface（界面第二层底色）。已显式给定时原样返回，== {@link #UNSET} 时回退 bg。
     * 预设与终端都只认这一个出口，不再各自写死。
     */
    public int surfaceOf() {
        return resolveSurface();
    }

    /** 取本组的蒙层色。未设置时回退浅/深兜底，与 Theme 的推导口径一致。 */
    public int scrimOf() {
        if (scrim != UNSET && scrim != SCRIM_NONE) return scrim;
        return terminalColor("background") != bg ? SCRIM_DARK : SCRIM_LIGHT;
    }

    /** 取某一色位：background / foreground / cursor / color0..color15 → 0xffXXXXXX */
    public int terminalColor(String slot) {
        for (int i = 0; i < SLOT_NAMES.length; i++) {
            if (SLOT_NAMES[i].equals(slot)) {
                return (int) Long.parseLong(terminal[i].substring(1), 16) | 0xff000000;
            }
        }
        return bg;
    }

    /* ============================================================
     * ★ 一个函数拿一组颜色：按 terminalScheme 的 key 取。
     *   取不到时回退到第 0 套，与 ThemePreset.get / indexOf 的兜底口径一致。
     * ============================================================ */
    public static ThemeColors of(String terminalScheme) {
        String key = (terminalScheme == null) ? "" : terminalScheme.trim();
        switch (key) {
            case "bean-green-light":
              return new ThemeColors("bean-green-light", "豆青浅绿", 0xffc9dccb, 0xffd7e6d8, 0xff3f6b4d, SCRIM_LIGHT,
                      t(new String[] { "#c9dccb", "#26332a", "#3f6b4d", "#33433a", "#8a3a34", "#2a5f3d", "#6b5c22", "#2c5470", "#5c4568", "#25655f", "#4d5a50", "#545f56", "#9e3a34", "#2a5f3d", "#5f511a", "#2f5a72", "#6f527d", "#25655f", "#18211b" }));
            case "paper-cream-light":
              return new ThemeColors("paper-cream-light", "米纸浅黄", 0xfff2ead4, 0xfff8f2e4, 0xff8a7a4a, SCRIM_LIGHT,
                      t(new String[] { "#f2ead4", "#332d21", "#8a7a4a", "#413a2a", "#9c3f30", "#3f6533", "#7a5f18", "#2b4f66", "#654a60", "#2e5f5a", "#5c5542", "#6a6350", "#b04a30", "#3d6535", "#6b5a12", "#35607d", "#7d5c74", "#2b5f5a", "#241f16" }));
            case "sage-gray-light":
              return new ThemeColors("sage-gray-light", "鼠尾浅灰", 0xffe5e7d8, 0xffeff1e6, 0xff5f7a4a, SCRIM_LIGHT,
                      t(new String[] { "#e5e7d8", "#2c3026", "#5f7a4a", "#3b3f33", "#8f443c", "#3d6535", "#73631c", "#2b4d60", "#5c4558", "#2b5f59", "#565a4c", "#5d6252", "#a84238", "#3b6533", "#665612", "#345c74", "#73556c", "#34716b", "#1e211a" }));
            case "sand-warm-light":
              return new ThemeColors("sand-warm-light", "暖砂浅棕", 0xffe8e0cc, 0xfff2ecdd, 0xff8a6a3a, SCRIM_LIGHT,
                      t(new String[] { "#e8e0cc", "#352d21", "#8a6a3a", "#443a2a", "#963c29", "#41632c", "#7a5c14", "#2a4a5c", "#5f4256", "#2b5a52", "#5a5040", "#68604c", "#a33c22", "#3f5f2c", "#6a520c", "#31586e", "#765566", "#346c64", "#241d13" }));
            case "mist-cyan-light":
              return new ThemeColors("mist-cyan-light", "雾青浅灰", 0xffe9eeea, 0xfff3f6f3, 0xff3f7a6a, SCRIM_LIGHT,
                      t(new String[] { "#e9eeea", "#252a29", "#3f7a6a", "#363d3a", "#8f4440", "#3a6542", "#73621c", "#284a58", "#58444f", "#255a54", "#4f5654", "#606663", "#a8433d", "#3a6542", "#665612", "#2f5a6c", "#6f5365", "#2c6b64", "#191d1c" }));
            case "mint-light":
              return new ThemeColors("mint-light", "薄荷浅绿", 0xffe2ece4, 0xfff0f6f1, 0xff4a7a5a, SCRIM_LIGHT,
                      t(new String[] { "#e2ece4", "#282e29", "#4a7a5a", "#343d35", "#8b4440", "#396542", "#6f5f1c", "#284a59", "#58444f", "#245a52", "#4d544e", "#5d665e", "#a2433d", "#396542", "#645512", "#2f596c", "#6f5365", "#2b6b63", "#1a1f1b" }));
            case "cream-light":
              return new ThemeColors("cream-light", "奶白浅黄", 0xfff4eddd, 0xfffaf5e9, 0xff8a7744, SCRIM_LIGHT,
                      t(new String[] { "#f4eddd", "#322c20", "#8a7744", "#403a29", "#993b2c", "#3d6130", "#785c14", "#294c63", "#63475c", "#2c5c57", "#595239", "#716a4f", "#b04a30", "#477739", "#6b560c", "#335c79", "#7a5970", "#35716b", "#221d12" }));
            case "latte-light":
              return new ThemeColors("latte-light", "拿铁浅棕", 0xffebe2d2, 0xfff5efe3, 0xff8a6a3c, SCRIM_LIGHT,
                      t(new String[] { "#ebe2d2", "#332b20", "#8a6a3c", "#41372a", "#943824", "#3f5f2c", "#785a12", "#284758", "#5e4154", "#2a5850", "#585040", "#6f6450", "#aa3d24", "#3f5f2c", "#69530a", "#30556a", "#745364", "#326a62", "#221b11" }));
            case "olive-light":
              return new ThemeColors("olive-light", "橄榄浅绿", 0xffdfe4cd, 0xffeaeecf, 0xff5f7a3a, SCRIM_LIGHT,
                      t(new String[] { "#dfe4cd", "#2b2f22", "#5f7a3a", "#393d2b", "#8a3f34", "#3a5f2e", "#6b5a18", "#284a52", "#554254", "#275a4f", "#4e5244", "#5e6350", "#9e3f30", "#3a5f2e", "#5f5112", "#2f5862", "#6b5165", "#2e6b5f", "#1c1f15" }));
            case "sea-salt-light":
              return new ThemeColors("sea-salt-light", "海盐浅青", 0xffe4eae8, 0xfff0f4f2, 0xff3a6f68, SCRIM_LIGHT,
                      t(new String[] { "#e4eae8", "#242a29", "#3a6f68", "#333b39", "#8b4240", "#376245", "#6b5b1c", "#254654", "#54414d", "#225652", "#4b5250", "#626a67", "#ac4a45", "#376245", "#635514", "#2b5566", "#6b5064", "#296561", "#171b1a" }));
            case "ubuntu-light":
              return new ThemeColors("ubuntu-light", "乌班图灰", 0xfff4f1ea, 0xfffaf8f3, 0xffc45508, SCRIM_LIGHT,
                      t(new String[] { "#f4f1ea", "#2e3436", "#c45508", "#2e3436", "#a62626", "#3d7306", "#8f7300", "#204a87", "#5c3566", "#00706e", "#555753", "#777a72", "#8f1d1d", "#356b08", "#6b5600", "#1a3f73", "#472a50", "#005a58", "#3a3d38" }));
            case "ink-green-night":
              return new ThemeColors("ink-green-night", "墨绿夜读", 0xff1b2620, 0xff24312a, 0xff7aa88a, SCRIM_DARK,
                      t(new String[] { "#1b2620", "#c8d3c9", "#7aa88a", "#2c3a32", "#c8766e", "#7aa87f", "#c8ad5f", "#6f93ad", "#a183ad", "#5fa39a", "#93a294", "#566156", "#d88d84", "#93c098", "#d8bd76", "#8aa9c2", "#b89cc2", "#76b8ae", "#e0e8df" }));
            case "ink-blue-night":
              return new ThemeColors("ink-blue-night", "墨蓝夜读", 0xff18222e, 0xff202c3a, 0xff6f9bc4, SCRIM_DARK,
                      t(new String[] { "#18222e", "#c6d0da", "#6f9bc4", "#2a3846", "#c8726e", "#76a583", "#c2a75f", "#6d95b8", "#9d84b0", "#5c9ea6", "#8f9aaa", "#55616e", "#d8807a", "#8fb99a", "#d4ba72", "#86a8c6", "#b49cc4", "#72b0b8", "#dde5ec" }));
            case "warm-brown-night":
              return new ThemeColors("warm-brown-night", "暖棕夜读", 0xff241f1b, 0xff2e2823, 0xffa88a5f, SCRIM_DARK_SOFT,
                      t(new String[] { "#241f1b", "#d8ccbe", "#a88a5f", "#3a3229", "#c87262", "#8a9a6a", "#c8a45f", "#7d8fa3", "#a58396", "#6f978c", "#a29484", "#63564a", "#d8806a", "#a3b37d", "#dcb96f", "#93a3b5", "#b897a6", "#82a89c", "#e6dccd" }));
            case "ubuntu-purple":
              return new ThemeColors("ubuntu-purple", "乌班图紫", 0xff1b1d24, 0xff24272f, 0xffe95420, SCRIM_DARK_SOFT,
                      t(new String[] { "#1b1d24", "#d3d7cf", "#e95420", "#2e3436", "#d64545", "#4e9a06", "#c4a000", "#3465a4", "#75507b", "#06989a", "#888a85", "#555753", "#ef2929", "#8ae234", "#fce94f", "#729fcf", "#ad7fa8", "#34e2e2", "#eeeeec" }));
            case "nord-ice-blue":
              return new ThemeColors("nord-ice-blue", "北欧冰蓝", 0xff2e3440, 0xff3b4252, 0xff88c0d0, SCRIM_DARK,
                      t(new String[] { "#2e3440", "#d8dee9", "#88c0d0", "#3b4252", "#cb6d76", "#a3be8c", "#ebcb8b", "#81a1c1", "#bb96b4", "#88c0d0", "#e5e9f0", "#4c566a", "#d17a82", "#b0c99a", "#efd69a", "#8fb0cf", "#c099b8", "#96c9d8", "#eceff4" }));
            case "rainforest-ink-green":
              return new ThemeColors("rainforest-ink-green", "雨林墨绿", 0xff2d353b, 0xff3d484d, 0xffa7c080, SCRIM_DARK,
                      t(new String[] { "#2d353b", "#d3c6aa", "#a7c080", "#3d484d", "#e67e80", "#a7c080", "#dbbc7f", "#7fbbb3", "#d699b6", "#83c092", "#9da9a0", "#475258", "#e67e80", "#a7c080", "#dbbc7f", "#7fbbb3", "#d699b6", "#83c092", "#d3c6aa" }));
            case "retro-warm-night":
              return new ThemeColors("retro-warm-night", "复古暖夜", 0xff282828, 0xff3c3836, 0xffb8bb26, SCRIM_DARK_SOFT,
                      t(new String[] { "#282828", "#ebdbb2", "#b8bb26", "#3c3836", "#d9736b", "#98971a", "#d79921", "#5a9ea4", "#bd7d9c", "#689d6a", "#a89984", "#504945", "#fe8019", "#b8bb26", "#fabd2f", "#83a598", "#d3869b", "#8ec07c", "#fbf1c7" }));
            case "sundial-dark":
              return new ThemeColors("sundial-dark", "日晷暗夜", 0xff002b36, 0xff073642, 0xff268bd2, SCRIM_DARK,
                      t(new String[] { "#002b36", "#839496", "#268bd2", "#073642", "#dc322f", "#859900", "#b58900", "#268bd2", "#d33682", "#2aa198", "#eee8d5", "#002b36", "#cb4b16", "#586e75", "#657b83", "#839496", "#6c71c4", "#93a1a1", "#fdf6e3" }));
            case "rose-pine-dark":
              return new ThemeColors("rose-pine-dark", "玫瑰暗夜", 0xff191724, 0xff26233a, 0xffc4a7e7, SCRIM_DARK_SOFT,
                      t(new String[] { "#191724", "#e0def4", "#c4a7e7", "#26233a", "#eb6f92", "#9ccfd8", "#f6c177", "#31748f", "#c4a7e7", "#ebbcba", "#908caa", "#6e6a86", "#eb6f92", "#9ccfd8", "#f6c177", "#31748f", "#c4a7e7", "#ebbcba", "#e0def4" }));
            default:
              return of(KEYS[0]);
        }
    }

    /** 按预设序号取（0..19），越界钳制，口径同 {@link ThemePreset#get(int)} */
    public static ThemeColors of(int index) {
        if (index < 0 || index >= KEYS.length) {
            android.util.Log.w("ThemeColors",
                    "index " + index + " out of [0," + (KEYS.length - 1) + "], clamped");
            index = Math.max(0, Math.min(index, KEYS.length - 1));
        }
        return of(KEYS[index]);
    }

    /** 是否为受支持的终端配色 key（旧设置里可能存的是中文显示名，见 keyOfDisplayName） */
    public static boolean hasScheme(String terminalScheme) {
        if (terminalScheme == null) return false;
        String k = terminalScheme.trim();
        for (String s : KEYS) if (s.equals(k)) return true;
        return false;
    }

    /** key → 中文显示名；未知 key 原样返回 */
    public static String displayNameOf(String terminalScheme) {
        if (terminalScheme != null) {
            String k = terminalScheme.trim();
            for (String s : KEYS) if (s.equals(k)) return of(k).displayName;
        }
        return terminalScheme;
    }

    /** 中文显示名 → key；找不到返回 null */
    public static String keyOfDisplayName(String displayName) {
        if (displayName == null) return null;
        for (String k : KEYS) if (displayName.equals(of(k).displayName)) return k;
        return null;
    }

    private static String[] t(String[] terminal) {
        return terminal;
    }

}
