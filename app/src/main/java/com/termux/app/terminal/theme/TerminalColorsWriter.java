package com.termux.app.terminal.theme;

import android.content.Context;
import android.content.Intent;

import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxConstants;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 终端配色联动：界面主题 → ~/.termux/colors.properties。单向：不反向读取终端配色，避免 16 色映射丢失。
 *
 * <p>★ 写入路径必须是 $HOME/.termux/colors.properties
 * ★ 写完后必须广播 ACTION_RELOAD_STYLE，否则已开会话不刷新
 *
 * <p>★ 色值全部住在 {@link ThemeColors}（唯一色值来源：20 组 × 19 色）。
 * 本类只做「取 → 自检 → 落盘 → 广播」，不再持有 SCHEMES / DISPLAY_NAMES 表。
 *
 * <p>命名约定：内部 key 保持稳定英文标识（保存在 ThemePreset.terminalScheme），
 * 中文显示名通过 {@link ThemeColors#displayNameOf(String)} 获取，改显示名不影响已保存设置。
 *
 * <p>配色依据同 ThemeColors 各组注释：正极性优先、暗底近黑亮字近灰、正文 ≥7:1、彩色 ≥4.5:1。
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
     * ★ 配色数据不在本类：ThemeColors.of(key).terminalBody() 直接拿到 19 行文本
     * =================================================================== */

    /** 全部配色 key（稳定英文标识），顺序即 UI 展示顺序 */
    public static Set<String> schemeKeys() {
        return new LinkedHashSet<>(Arrays.asList(ThemeColors.KEYS));
    }

    /** key → 中文显示名；未知 key 原样返回 */
    public static String displayNameOf(String key) {
        return ThemeColors.displayNameOf(key);
    }

    /** 中文显示名 → key；找不到返回 null */
    public static String keyOfDisplayName(String displayName) {
        return ThemeColors.keyOfDisplayName(displayName);
    }

    /* ===================================================================== */

    /**
     * 应用配色。
     *
     * @return 是否实际写入并触发了重载
     */
    public static boolean apply(Context ctx, ThemePreset preset) {
        if (ctx == null || preset == null) return false;

        String raw = preset.terminalScheme;
        if (raw == null || raw.trim().isEmpty()) {
            Logger.logVerbose(TAG, "terminalScheme 未设置，跳过终端配色联动");
            return false;
        }
        raw = raw.trim();

        // 兼容：若保存的是中文显示名，先映射回 key；仍认不出则回退默认套
        String key = raw;
        if (!ThemeColors.hasScheme(key) && ThemeColors.keyOfDisplayName(key) != null) {
            key = ThemeColors.keyOfDisplayName(key);
        }
        if (!ThemeColors.hasScheme(key)) {
            Logger.logWarn(TAG, "未知终端配色方案: " + raw + "，回退 " + ThemeColors.KEYS[0]);
            key = ThemeColors.KEYS[0];
        }

        // ★ 色值从 color 组取，本类不持有任何色值
        ThemeColors colors = ThemeColors.of(key);
        String body = colors.terminalBody();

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
                    "终端配色已同步：" + colors.displayName);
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
