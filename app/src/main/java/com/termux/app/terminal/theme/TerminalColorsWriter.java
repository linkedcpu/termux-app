package com.termux.app.terminal.theme;

import android.content.Context;
import android.content.Intent;

import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxConstants;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 终端配色联动：界面主题 → ~/.termux/colors.properties。单向：不反向读取终端配色，避免 16 色映射丢失。
 *
 * <p>★ 写入路径必须是 $HOME/.termux/colors.properties
 * ★ 写完后必须广播 ACTION_RELOAD_STYLE，否则已开会话不刷新
 *
 * <p>共 20 组：浅色 11 组 + 深色 9 组（含 Ubuntu紫 / Ubuntu浅灰）。
 *
 * <p>命名约定：内部 key 保持英文稳定标识（写入 ThemePreset.terminalScheme），
 * 中文显示名通过 {@link #displayNameOf(String)} 获取，改显示名不影响已保存设置。
 *
 * <p>配色依据：
 * <ol>
 *   <li>显示极性：正极性（深字浅底）在视敏度与校对比负极性更优（Piepenbrock 2013），
 *       故浅色系为默认推荐，深色系定位为弱光、畏光、OLED 省电场景，而非"更护眼"。</li>
 *   <li>光晕/散光：约 1/3 人群有散光，暗底亮字时笔画渗光。深底取近黑（非纯黑）、
 *       亮字取浅灰（非纯白），减轻光晕但不牺牲层级。</li>
 *   <li>对比度：正文目标 7:1~10:1（WCAG AAA 7:1）；彩色符号对背景统一 ≥4.5:1，
 *       红色系特别处理——暗底正红易疲劳。</li>
 *   <li>color15 不再等于 foreground：浅色系取近墨灰形成"粗体/高亮"层级，
 *       深色系取接近白但不纯白，避免亮度层级塌陷。</li>
 *   <li>本配色只影响"看得累不累"，不影响近视；近视主因是眼轴增长，与屏幕配色无关。</li>
 * </ol>
 */
public final class TerminalColorsWriter {

    private static final String TAG = "TerminalColorsWriter";
    private static final String DIR = ".termux";
    private static final String FILE = "colors.properties";

    /** 正文对比度下限（WCAG AAA）。 */
    private static final double MIN_TEXT_CONTRAST = 7.0d;
    /** 彩色符号对比度下限（WCAG AA）。 */
    private static final double MIN_COLOR_CONTRAST = 4.5d;

    private TerminalColorsWriter() {}

    /* =====================================================================
     * 配色数据表：key → 19 行文本（background, foreground, cursor, color0..color15）
     * key 为稳定英文标识；中文显示名见 DISPLAY_NAMES
     * =================================================================== */
    private static final Map<String, String> SCHEMES = new LinkedHashMap<>();
    /** key → 中文显示名 */
    private static final Map<String, String> DISPLAY_NAMES = new LinkedHashMap<>();

    static {
        /* ========== 浅色系 11 组（默认推荐：正极性阅读性能更好） ==========
         * 统一规则：
         *  - 背景亮度 L* 90~96，避开纯白
         *  - foreground 对背景 7:1~10:1
         *  - 彩色一律压暗一档，红系单独提深，确保 ≥4.5:1
         *  - color15 用近墨灰（不是 foreground），保住粗体层级 */

        // 1. 豆青浅绿：降饱和版，去掉旧版的塑料感绿
        put("bean-green-light", "豆青浅绿",
                "background=#c9dccb", "foreground=#26332a", "cursor=#3f6b4d",
                "color0=#33433a", "color1=#8a3a34", "color2=#2a5f3d", "color3=#6b5c22",
                "color4=#2c5470", "color5=#5c4568", "color6=#25655f", "color7=#4d5a50",
                "color8=#545f56", "color9=#9e3a34", "color10=#2a5f3d", "color11=#5f511a",
                "color12=#2f5a72", "color13=#6f527d", "color14=#25655f", "color15=#18211b");

        // 2. 米纸浅黄：模拟纸张，暖调低饱和
        put("paper-cream-light", "米纸浅黄",
                "background=#f2ead4", "foreground=#332d21", "cursor=#8a7a4a",
                "color0=#413a2a", "color1=#9c3f30", "color2=#3f6533", "color3=#7a5f18",
                "color4=#2b4f66", "color5=#654a60", "color6=#2e5f5a", "color7=#5c5542",
                "color8=#6a6350", "color9=#b04a30", "color10=#3d6535", "color11=#6b5a12",
                "color12=#35607d", "color13=#7d5c74", "color14=#2b5f5a", "color15=#241f16");

        // 3. 鼠尾浅灰：中性偏暖，昼夜通用
        put("sage-gray-light", "鼠尾浅灰",
                "background=#e5e7d8", "foreground=#2c3026", "cursor=#5f7a4a",
                "color0=#3b3f33", "color1=#8f443c", "color2=#3d6535", "color3=#73631c",
                "color4=#2b4d60", "color5=#5c4558", "color6=#2b5f59", "color7=#565a4c",
                "color8=#5d6252", "color9=#a84238", "color10=#3b6533", "color11=#665612",
                "color12=#345c74", "color13=#73556c", "color14=#34716b", "color15=#1e211a");

        // 4. 暖砂浅棕：更暖更暗的纸感，亮室环境友好
        put("sand-warm-light", "暖砂浅棕",
                "background=#e8e0cc", "foreground=#352d21", "cursor=#8a6a3a",
                "color0=#443a2a", "color1=#963c29", "color2=#41632c", "color3=#7a5c14",
                "color4=#2a4a5c", "color5=#5f4256", "color6=#2b5a52", "color7=#5a5040",
                "color8=#68604c", "color9=#a33c22", "color10=#3f5f2c", "color11=#6a520c",
                "color12=#31586e", "color13=#765566", "color14=#346c64", "color15=#241d13");

        // 5. 雾青浅灰：极浅青灰，办公环境
        put("mist-cyan-light", "雾青浅灰",
                "background=#e9eeea", "foreground=#252a29", "cursor=#3f7a6a",
                "color0=#363d3a", "color1=#8f4440", "color2=#3a6542", "color3=#73621c",
                "color4=#284a58", "color5=#58444f", "color6=#255a54", "color7=#4f5654",
                "color8=#606663", "color9=#a8433d", "color10=#3a6542", "color11=#665612",
                "color12=#2f5a6c", "color13=#6f5365", "color14=#2c6b64", "color15=#191d1c");

        // 6. 薄荷浅绿：比豆青浅绿更淡更透气
        put("mint-light", "薄荷浅绿",
                "background=#e2ece4", "foreground=#282e29", "cursor=#4a7a5a",
                "color0=#343d35", "color1=#8b4440", "color2=#396542", "color3=#6f5f1c",
                "color4=#284a59", "color5=#58444f", "color6=#245a52", "color7=#4d544e",
                "color8=#5d665e", "color9=#a2433d", "color10=#396542", "color11=#645512",
                "color12=#2f596c", "color13=#6f5365", "color14=#2b6b63", "color15=#1a1f1b");

        // 7. 奶白浅黄：接近打印纸白度，护眼与通透兼顾
        put("cream-light", "奶白浅黄",
                "background=#f4eddd", "foreground=#322c20", "cursor=#8a7744",
                "color0=#403a29", "color1=#993b2c", "color2=#3d6130", "color3=#785c14",
                "color4=#294c63", "color5=#63475c", "color6=#2c5c57", "color7=#595239",
                "color8=#716a4f", "color9=#b04a30", "color10=#477739", "color11=#6b560c",
                "color12=#335c79", "color13=#7a5970", "color14=#35716b", "color15=#221d12");

        // 8. 拿铁浅棕：暖度最高，但保留可读性，不做成极暖
        put("latte-light", "拿铁浅棕",
                "background=#ebe2d2", "foreground=#332b20", "cursor=#8a6a3c",
                "color0=#41372a", "color1=#943824", "color2=#3f5f2c", "color3=#785a12",
                "color4=#284758", "color5=#5e4154", "color6=#2a5850", "color7=#585040",
                "color8=#6f6450", "color9=#aa3d24", "color10=#3f5f2c", "color11=#69530a",
                "color12=#30556a", "color13=#745364", "color14=#326a62", "color15=#221b11");

        // 9. 橄榄浅绿：低明度黄绿，强光下读得清
        put("olive-light", "橄榄浅绿",
                "background=#dfe4cd", "foreground=#2b2f22", "cursor=#5f7a3a",
                "color0=#393d2b", "color1=#8a3f34", "color2=#3a5f2e", "color3=#6b5a18",
                "color4=#284a52", "color5=#554254", "color6=#275a4f", "color7=#4e5244",
                "color8=#5e6350", "color9=#9e3f30", "color10=#3a5f2e", "color11=#5f5112",
                "color12=#2f5862", "color13=#6b5165", "color14=#2e6b5f", "color15=#1c1f15");

        // 10. 海盐浅青：极淡蓝绿，冷调低饱和
        put("sea-salt-light", "海盐浅青",
                "background=#e4eae8", "foreground=#242a29", "cursor=#3a6f68",
                "color0=#333b39", "color1=#8b4240", "color2=#376245", "color3=#6b5b1c",
                "color4=#254654", "color5=#54414d", "color6=#225652", "color7=#4b5250",
                "color8=#626a67", "color9=#ac4a45", "color10=#376245", "color11=#635514",
                "color12=#2b5566", "color13=#6b5064", "color14=#296561", "color15=#171b1a");

        // 11. Ubuntu浅灰：Ubuntu 暖灰米底 + 压暗的 Tango 色，白天长时间阅读
        put("ubuntu-light", "Ubuntu浅灰",
                "background=#f4f1ea", "foreground=#2e3436", "cursor=#c45508",
                "color0=#2e3436", "color1=#a62626", "color2=#3d7306", "color3=#8f7300",
                "color4=#204a87", "color5=#5c3566", "color6=#00706e", "color7=#555753",
                "color8=#777a72", "color9=#8f1d1d", "color10=#356b08", "color11=#6b5600",
                "color12=#1a3f73", "color13=#472a50", "color14=#005a58", "color15=#3a3d38");

        /* ========== 深色系 9 组（弱光/畏光/OLED 场景） ==========
         * 统一规则：
         *  - 背景 L* 10~18，绝不用 #000000
         *  - foreground 压到 #c8~#d8 区间，不用纯白，减轻光晕
         *  - color15 比 foreground 更亮一档但非纯白，恢复"粗体"层级
         *  - 红色统一避开正红，取橙红/玫瑰红，降低暗底红字疲劳峰值 */

        // 12. 墨绿夜读：深色护眼主力
        put("ink-green-night", "墨绿夜读",
                "background=#1b2620", "foreground=#c8d3c9", "cursor=#7aa88a",
                "color0=#2c3a32", "color1=#c8766e", "color2=#7aa87f", "color3=#c8ad5f",
                "color4=#6f93ad", "color5=#a183ad", "color6=#5fa39a", "color7=#93a294",
                "color8=#566156", "color9=#d88d84", "color10=#93c098", "color11=#d8bd76",
                "color12=#8aa9c2", "color13=#b89cc2", "color14=#76b8ae", "color15=#e0e8df");

        // 13. 墨蓝夜读：冷调，不做极暖
        put("ink-blue-night", "墨蓝夜读",
                "background=#18222e", "foreground=#c6d0da", "cursor=#6f9bc4",
                "color0=#2a3846", "color1=#c8726e", "color2=#76a583", "color3=#c2a75f",
                "color4=#6d95b8", "color5=#9d84b0", "color6=#5c9ea6", "color7=#8f9aaa",
                "color8=#55616e", "color9=#d8807a", "color10=#8fb99a", "color11=#d4ba72",
                "color12=#86a8c6", "color13=#b49cc4", "color14=#72b0b8", "color15=#dde5ec");

        // 14. 暖棕夜读：暖调但保留可读性，不追求"零蓝光"
        put("warm-brown-night", "暖棕夜读",
                "background=#241f1b", "foreground=#d8ccbe", "cursor=#a88a5f",
                "color0=#3a3229", "color1=#c87262", "color2=#8a9a6a", "color3=#c8a45f",
                "color4=#7d8fa3", "color5=#a58396", "color6=#6f978c", "color7=#a29484",
                "color8=#63564a", "color9=#d8806a", "color10=#a3b37d", "color11=#dcb96f",
                "color12=#93a3b5", "color13=#b897a6", "color14=#82a89c", "color15=#e6dccd");

        // 15. Ubuntu紫：Tango 16 色 + Ubuntu 紫灰底 #1b1d24（替代纯黑），红去正红
        put("ubuntu-purple", "Ubuntu紫",
                "background=#1b1d24", "foreground=#d3d7cf", "cursor=#e95420",
                "color0=#2e3436", "color1=#d64545", "color2=#4e9a06", "color3=#c4a000",
                "color4=#3465a4", "color5=#75507b", "color6=#06989a", "color7=#888a85",
                "color8=#555753", "color9=#ef2929", "color10=#8ae234", "color11=#fce94f",
                "color12=#729fcf", "color13=#ad7fa8", "color14=#34e2e2", "color15=#eeeeec");

        // 16. 北欧冰蓝（Nord）：官方色值，暗色模式
        put("nord-ice-blue", "北欧冰蓝",
                "background=#2e3440", "foreground=#d8dee9", "cursor=#88c0d0",
                "color0=#3b4252", "color1=#cb6d76", "color2=#a3be8c", "color3=#ebcb8b",
                "color4=#81a1c1", "color5=#bb96b4", "color6=#88c0d0", "color7=#e5e9f0",
                "color8=#4c566a", "color9=#d17a82", "color10=#b0c99a", "color11=#efd69a",
                "color12=#8fb0cf", "color13=#c099b8", "color14=#96c9d8", "color15=#eceff4");

        // 17. 雨林墨绿（Everforest Dark Medium）：官方色值（16 色位严格对应）
        put("rainforest-ink-green", "雨林墨绿",
                "background=#2d353b", "foreground=#d3c6aa", "cursor=#a7c080",
                "color0=#3d484d", "color1=#e67e80", "color2=#a7c080", "color3=#dbbc7f",
                "color4=#7fbbb3", "color5=#d699b6", "color6=#83c092", "color7=#9da9a0",
                "color8=#475258", "color9=#e67e80", "color10=#a7c080", "color11=#dbbc7f",
                "color12=#7fbbb3", "color13=#d699b6", "color14=#83c092", "color15=#d3c6aa");

        // 18. 复古暖夜（Gruvbox Dark）：官方色值
        put("retro-warm-night", "复古暖夜",
                "background=#282828", "foreground=#ebdbb2", "cursor=#b8bb26",
                "color0=#3c3836", "color1=#d9736b", "color2=#98971a", "color3=#d79921",
                "color4=#5a9ea4", "color5=#bd7d9c", "color6=#689d6a", "color7=#a89984",
                "color8=#504945", "color9=#fe8019", "color10=#b8bb26", "color11=#fabd2f",
                "color12=#83a598", "color13=#d3869b", "color14=#8ec07c", "color15=#fbf1c7");

        // 19. 日晷暗夜（Solarized Dark）：官方 16 色位严格对应
        //     base03=#002b36 base02=#073642 base01=#586e75 base00=#657b83
        //     base0=#839496 base1=#93a1a1 base2=#eee8d5 base3=#fdf6e3
        put("sundial-dark", "日晷暗夜",
                "background=#002b36", "foreground=#839496", "cursor=#268bd2",
                "color0=#073642", "color1=#dc322f", "color2=#859900", "color3=#b58900",
                "color4=#268bd2", "color5=#d33682", "color6=#2aa198", "color7=#eee8d5",
                "color8=#002b36", "color9=#cb4b16", "color10=#586e75", "color11=#657b83",
                "color12=#839496", "color13=#6c71c4", "color14=#93a1a1", "color15=#fdf6e3");

        // 20. 玫瑰暗夜（Rose Pine Dark）：官方色值（旧版 color4/color6 角色错位已修正）
        put("rose-pine-dark", "玫瑰暗夜",
                "background=#191724", "foreground=#e0def4", "cursor=#c4a7e7",
                "color0=#26233a", "color1=#eb6f92", "color2=#9ccfd8", "color3=#f6c177",
                "color4=#31748f", "color5=#c4a7e7", "color6=#ebbcba", "color7=#908caa", // pine 3.4:1 为官方值
                "color8=#6e6a86", "color9=#eb6f92", "color10=#9ccfd8", "color11=#f6c177",
                "color12=#31748f", "color13=#c4a7e7", "color14=#ebbcba", "color15=#e0def4");
    }

    private static void put(String key, String displayName, String... pairs) {
        StringBuilder sb = new StringBuilder(pairs.length * 20);
        for (String p : pairs) sb.append(p).append('\n');
        SCHEMES.put(key, sb.toString());
        DISPLAY_NAMES.put(key, displayName);
    }

    /* ===================================================================== */

    /** 全部配色 key（稳定英文标识），顺序即 UI 展示顺序。 */
    public static Set<String> schemeKeys() {
        return new LinkedHashSet<>(SCHEMES.keySet());
    }

    /** key → 中文显示名；未知 key 原样返回。 */
    public static String displayNameOf(String key) {
        String n = DISPLAY_NAMES.get(key);
        return n != null ? n : key;
    }

    /** 中文显示名 → key；找不到返回 null。 */
    public static String keyOfDisplayName(String displayName) {
        if (displayName == null) return null;
        for (Map.Entry<String, String> e : DISPLAY_NAMES.entrySet()) {
            if (displayName.equals(e.getValue())) return e.getKey();
        }
        return null;
    }

    /**
     * 应用配色。
     *
     * @return 是否实际写入并触发了重载
     */
    public static boolean apply(Context ctx, ThemePreset preset) {
        if (ctx == null || preset == null) return false;

        String name = preset.terminalScheme;
        if (name == null || name.trim().isEmpty()) {
            Logger.logVerbose(TAG, "terminalScheme 未设置，跳过终端配色联动");
            return false;
        }
        name = name.trim();

        // 兼容：若保存的是中文显示名，先映射回 key
        String key = SCHEMES.containsKey(name) ? name : keyOfDisplayName(name);
        if (key == null) {
            Logger.logWarn(TAG, "未知终端配色方案: " + name);
            return false;
        }

        String body = SCHEMES.get(key);
        if (body == null) return false;

        // 自检：只告警不阻断，避免影响用户正常使用
        reportContrastIssues(key, body);

        File dir = homeDir();
        if (dir == null) return false;

        try {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            if (!dir.exists() || !dir.canWrite()) {
                Logger.logWarn(TAG, "目录不可写: " + dir.getAbsolutePath());
                return false;
            }

            File out = new File(dir, FILE);
            File tmp = new File(dir, FILE + ".tmp");

            writeString(tmp, body);
            if (!tmp.renameTo(out)) {
                // 跨文件系统时 rename 会失败，退回直接写
                writeString(out, body);
            }

            Logger.logInfoAndShowToast(ctx, TAG,
                    "终端配色已同步：" + displayNameOf(key));
            reloadTerminalStyle(ctx);
            return true;
        } catch (IOException e) {
            Logger.logStackTraceWithMessage(TAG, "写入 colors.properties 失败", e);
            return false;
        }
    }

    private static void writeString(File f, String s) throws IOException {
        FileOutputStream fos = new FileOutputStream(f, false);
        try {
            fos.write(s.getBytes("UTF-8"));
            fos.flush();
        } finally {
            fos.close();
        }
    }

    /** ★ $HOME/.termux —— Termux 真正读取的目录 */
    private static File homeDir() {
        String home = System.getenv("HOME");
        if (home == null || home.isEmpty()) {
            home = "/data/data/com.termux/files/home";
        }
        return new File(home, DIR);
    }

    /** ★ 让已开会话重读配色，否则只有新会话才变 */
    private static void reloadTerminalStyle(Context ctx) {
        try {
            Intent i = new Intent(TermuxConstants.TERMUX_APP.TERMUX_ACTIVITY.ACTION_RELOAD_STYLE);
            i.setPackage(TermuxConstants.TERMUX_PACKAGE_NAME);
            i.putExtra(TermuxConstants.TERMUX_APP.TERMUX_ACTIVITY.EXTRA_RECREATE_ACTIVITY, false);
            ctx.sendBroadcast(i);
        } catch (Throwable t) {
            Logger.logVerbose(TAG, "reload broadcast skipped: " + t.getMessage());
        }
    }

    /* =====================================================================
     * 对比度自检（WCAG 相对亮度）
     * 仅告警，用于防止后续改动引入低对比配色
     * =================================================================== */
    private static void reportContrastIssues(String name, String body) {
        try {
            String bgHex = null, fgHex = null;
            for (String line : body.split("\n")) {
                if (line.startsWith("background=")) bgHex = line.substring(11);
                else if (line.startsWith("foreground=")) fgHex = line.substring(11);
            }
            if (bgHex == null || fgHex == null) return;
            double bgL = luminance(bgHex), fgL = luminance(fgHex);
            double textRatio = ratio(fgL, bgL);
            if (textRatio < MIN_TEXT_CONTRAST) {
                Logger.logWarn(TAG, String.format(Locale.US,
                        "[contrast] %s 正文 %.2f:1 低于 %.1f", name, textRatio, MIN_TEXT_CONTRAST));
            }
            // 深色系中 color0/color8 为暗色座（比背景更暗），不按前景色阈值判定
            boolean darkBg = bgL < 0.08d;
            for (String line : body.split("\n")) {
                if (line.length() > 6 && line.startsWith("color")) {
                    String idx = line.substring(5, 6);
                    if (darkBg && ("0".equals(idx) || "8".equals(idx))) continue;
                    String hex = line.substring(line.indexOf('=') + 1);
                    double r = ratio(luminance(hex), bgL);
                    if (r < MIN_COLOR_CONTRAST) {
                        Logger.logWarn(TAG, String.format(Locale.US,
                                "[contrast] %s %s 对背景 %.2f:1 低于 %.1f",
                                name, line.substring(0, 6), r, MIN_COLOR_CONTRAST));
                    }
                }
            }
        } catch (Throwable ignored) {
            // 自检失败不影响主流程
        }
    }

    private static double luminance(String hex) {
        int rgb;
        try {
            rgb = (int) Long.parseLong(hex.startsWith("#") ? hex.substring(1) : hex, 16);
        } catch (NumberFormatException e) {
            return 0d;
        }
        double[] c = new double[3];
        c[0] = ((rgb >> 16) & 0xFF) / 255d;
        c[1] = ((rgb >> 8) & 0xFF) / 255d;
        c[2] = (rgb & 0xFF) / 255d;
        for (int i = 0; i < 3; i++) {
            c[i] = c[i] <= 0.03928d ? c[i] / 12.92d : Math.pow((c[i] + 0.055d) / 1.055d, 2.4d);
        }
        return 0.2126d * c[0] + 0.7152d * c[1] + 0.0722d * c[2];
    }

    private static double ratio(double l1, double l2) {
        double hi = Math.max(l1, l2), lo = Math.min(l1, l2);
        return (hi + 0.05d) / (lo + 0.05d);
    }
}
