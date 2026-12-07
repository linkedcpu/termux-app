package com.termux.app.terminal.theme;
/**
* ★ 全工程唯一的配色真相源。
* 中文名 + 界面色 + 终端19色 同处一条记录，放进 ALL 一个数组。
* 旧实现把英文 key 放 KEYS[]、中文名放 COLOR_NAMES[]，两张平行数组靠
* 「下标严格同序」对齐；插入一项就会让名字与颜色整体错位，长度校验拦不住。
* 现在名字跟着记录走，物理上不可能错位。
*
* ==================== ★ 40 组 · 按明暗分组 ====================
* ALL 顺序即 UI 展示顺序，共 6 段：
*    索引 0      透明  1 组  露水玻璃（跟随壁纸）
*    索引 1-9    浅色  9 组  护眼暖调原版
*    索引 10-12  浅色  3 组  科学版 sci-*
*    索引 13-18  深色  6 组  主流终端配色 pop-*
*    索引 19-21  深色  3 组  科学版 sci-*
*    索引 22-39  深色 18 组  护眼暖调原版
*  合计 40 组 = 透明 1 + 浅色 12 + 深色 27。
*
* 【⚠ 存储兼容】分组导致 index 位移，旧版按 colorIndex(整数) 存的值会对不上，
*   ThemeStore 迁移时请把旧 index 换算成 key，再用 ThemeColors.of(key) 取。
*   所有 key 均未改名，按 key 存取完全兼容。
*
* 【历史三个硬伤（已修）】
*   1. 浅色组 ANSI 白对背景仅 1.05~1.25:1，白字等于隐形；
*   2. 深色组 ANSI 黑对背景仅 1.02~1.15:1，黑块等于隐形；
*   3. 彩色落在 3.0~4.0:1，相邻色差不足 1.3:1，小字号下绿/青/蓝糊成一片。
*
* 【科学版规则】
*   R1 WCAG 2.x：L=0.2126R+0.7152G+0.0722B，CR=(L亮+0.05)/(L暗+0.05)；
*      正文≥7:1(AAA)、彩色≥4.5:1(AA)、浅色白块≥3.2:1、深色黑块≥2.5:1。
*   R2 只沿亮度轴调，色相与饱和锁定种子色，避免降饱和降成一片灰。
*   R3 深色背景用深灰不用纯黑，文字米白不用纯白（纯黑底+纯白字有光晕 halation）。
*   R4 浅色背景低饱和暖调，正文深灰不用纯黑。
*   R5 深色组彩色降饱和约 14%，避免暗底发光糊边。
*   R6 亮色（8~15 项）由普通色沿亮度轴推 42%~28%，保持色相续接。
*
* 【主流 6 组 pop-*】彩色对背景仅 1.0~2.7:1，是对原版终端配色的忠实还原
*   （重辨识、轻 WCAG）。要彩色也清楚，请用科学版或护眼暖调组。
*
* 【怎么选】白天亮环境 → 科学纸白 / 科学燕麦；夜间暗环境 → 科学灰黑 / 科学暖咖；
*   护眼长读 → Gruvbox 暖夜 / 拿铁暖咖；要高辨识 → Dracula；怕冷色 → 科学暖咖。
*/

public final class ThemeColors {
public static final int UNSET = 0xff000000;
public static final int SCRIM_NONE = 0x00000000;
public static final int SCRIM_LIGHT = 0xe6000000;
public static final int SCRIM_DARK = 0x4d000000;
public static final int SCRIM_DARK_SOFT = 0x59000000;
public static final int BG_TRANSPARENT = 0x00000000;
public static final String[] SLOT_NAMES = {
"黑色", "红色", "绿色", "黄色", "蓝色", "品红", "青色", "白色",
"亮黑", "亮红", "亮绿", "亮黄", "亮蓝", "亮品红", "亮青", "亮白",
"前景", "背景", "光标",
};
private static ThemeColors e(String key, String name, int bg, int surface,
int accent, int scrim, String[] terminal) {
return new ThemeColors(key, name, bg, surface, accent, scrim, terminal);
}
private static String[] t(String[] a) { return a; }
/* ★ 唯一数据：21 组。顺序 == UI 顺序 == 存储 colorIndex
*
* ★★ 护眼改版（依据视觉工效学/人因研究）：
*  - 浅色背景用「暖色纸张调」（米黄/豆绿/暖灰/粉暖/雾紫），中等亮度，避免纯白刺眼与短波蓝光；
*  - 深色背景用「暖暗色」（暖灰/暖咖/墨绿/暗紫），降蓝降饱和，避免冷蓝夜读与纯黑光晕；
*  - 正文（foreground）一律深灰/暖灰白而非纯黑纯白，降低 halation（光晕）与眩光；
*  - 彩色 16 色统一降饱和，正文对比 ≥7:1、彩色 ≥4.5:1（WCAG），去掉 Neon 高亮色；
*  - key 保持不变（存储兼容），仅调整色值与中文显示名。
*/
public static final ThemeColors[] ALL = {
/* ===== 透明底色 1 组：跟随壁纸；算不出固定对比度，壁纸偏杂时字会不好认 ===== */
e("glass-dew", "露水玻璃", 0x00000000, 0x00000000, 0xff8a9099, SCRIM_NONE,
t(new String[]{"#20222a","#c07d76","#6fa582","#c1a06a","#6d93c2","#a085c0","#5aa0a8","#cfd3da",
"#666d7a","#cf8b84","#86b894","#d4b678","#86a8cf","#b79cd0","#74b4bc","#e6e8ec",
"#dfe1e6","#00000000","#8a9099"})),
/* ===== 浅色 9 组 · 护眼暖调原版（低饱和暖底 + 深灰正文） ===== */
e("matcha-milk-light", "抹茶牛乳", 0xffd7e4d6, 0xffe6efe5, 0xff4a7d52, SCRIM_LIGHT,
t(new String[]{"#33413a","#b15a52","#4f8a5c","#9c7f38","#45718c","#85709e","#468784","#e4ebe2",
"#5c6a61","#cd7169","#69a075","#bda055","#5d90a8","#a487b8","#57a3a0","#eef4ec",
"#2b382f","#f2f7ef","#4a7d52"})),
e("oat-latte-light", "燕麦拿铁", 0xfff1e6cf, 0xfff9f1de, 0xff8a6a37, SCRIM_LIGHT,
t(new String[]{"#463c2c","#b5624f","#5c8a4c","#9e7d33","#4e738c","#8c6f9c","#4d8880","#eee2c9",
"#73634f","#d17c66","#74a561","#c19c48","#6891aa","#a984ba","#5aa69c","#f7f0dd",
"#3c3225","#fbf5e7","#8a6a37"})),
e("peach-yogurt-light", "蜜桃酸奶", 0xfff6e6e8, 0xfffbf0f1, 0xffac576a, SCRIM_LIGHT,
t(new String[]{"#44322f","#b65a5c","#5f8a68","#a88543","#53738c","#93739a","#4c8a84","#f2e3e5",
"#6f5a58","#d1797a","#77a582","#c19d57","#6b93aa","#b18cae","#5aa69e","#f9eff0",
"#3b2a29","#fdf5f6","#ac576a"})),
e("taro-milktea-light", "香芋奶茶", 0xffeee7f2, 0xfff5eff8, 0xff6d5a8f, SCRIM_LIGHT,
t(new String[]{"#3a3142","#ad5c60","#63866b","#9e8240","#52668c","#8770a4","#4f8684","#e8e0ee",
"#625668","#cf7d80","#7ba183","#bda254","#6c88a8","#a583bd","#5f9f9c","#f2ebf6",
"#332b3b","#f8f3fb","#6d5a8f"})),
e("seasalt-soda-light", "海盐苏打", 0xffe2e8ea, 0xffedf1f2, 0xff4f7280, SCRIM_LIGHT,
t(new String[]{"#33403f","#a8675f","#6f9a6a","#b39452","#5c7f96","#99839a","#64a2a0","#d9e0df",
"#5a6664","#c98277","#82ac7e","#c9a865","#7296ac","#ad9bb0","#78b0ac","#e8eeec",
"#2e3a39","#eef3f2","#4f7280"})),
e("mint-snow-light", "薄荷雪顶", 0xffe4f3e9,0xfff0f8f2,0xff4a8f5f,SCRIM_LIGHT,
t(new String[]{"#2c3d34","#a8544c","#3d7a4c","#8a7028","#3a6480","#7a5f9c","#35736b","#dbe8dc",
"#4a5a50","#c46a60","#4f9a5e","#a88a3a","#4a7ea0","#9579b8","#418d84","#eef5ee",
"#2c3d34","#f2faf3","#4a8f5f"})),
e("peach-snow-light", "蜜桃雪媚", 0xfffbe8d8,0xfffdf2e6,0xffb06a38,SCRIM_LIGHT,
t(new String[]{"#3d3127","#a5503f","#4d7a3c","#946a1f","#3d5f78","#7a5a8c","#3c7169","#efe0cf",
"#5f5042","#c46855","#5e9a4a","#b0842f","#4d7a9c","#9572a8","#468d82","#f8eee0",
"#3d3127","#fdf4ea","#b06a38"})),
e("cheese-seasalt-light", "奶酪海盐", 0xffe0eef6,0xffeff6fb,0xff3f7fa0,SCRIM_LIGHT,
t(new String[]{"#26343d","#a5544c","#3d7a55","#8a6f28","#2f6486","#6a5f9c","#35736e","#d9e6ec",
"#43555f","#c46a60","#4d9a68","#a88a38","#3d7ea8","#8579b8","#418d86","#ecf4f8",
"#26343d","#f0f7fb","#3f7fa0"})),
e("taro-pudding-light", "芋泥奶冻", 0xfff0e6f5,0xfff7f0fa,0xff7d5fa8,SCRIM_LIGHT,
t(new String[]{"#2f2638","#9e5258","#4d7a50","#846a28","#4a5c8c","#66509c","#3d736e","#e6daea",
"#4e4258","#c0686e","#5e9a62","#a28438","#5a72a8","#7d64b8","#468d86","#f2e9f6",
"#2f2638","#f8f1fb","#7d5fa8"})),
/* ===== 浅色 3 组 · 科学版 sci-*（WCAG 正文≥12:1、彩色≥4.5:1、白块 3.2:1） ===== */
e("sci-paper-light", "科学纸白", 0xfff7f4ec, 0xfffdfbf5, 0xff3d6b52, SCRIM_LIGHT,
t(new String[] {"#59524c", "#c63e38", "#377d46", "#93681a", "#337696", "#9357a5", "#257a76", "#9f8641", "#5f5a50", "#932e2a", "#295e35", "#6f4e14", "#265870", "#6d417b", "#1c5c59", "#fffdf7", "#22201c", "#f7f4ec", "#3d6b52"})),
e("sci-oat-light", "科学燕麦", 0xfff1e6cf, 0xfff8f0dd, 0xff8a6a37, SCRIM_LIGHT,
t(new String[] {"#504b45", "#bb3733", "#317440", "#8c5f16", "#2a6d8e", "#8a509c", "#21726d", "#9f7a29", "#6b5c44", "#8b2926", "#255830", "#6a4811", "#20526b", "#673c74", "#195753", "#fdf8ea", "#2e2618", "#f1e6cf", "#8a6a37"})),
e("sci-mint-light", "科学薄荷", 0xffe6f0e7, 0xfff0f7f0, 0xff2f6b45, SCRIM_LIGHT,
t(new String[] {"#4a524a", "#c13a36", "#2d7843", "#916317", "#2a7293", "#8f52a0", "#227771", "#748a69", "#4d5a50", "#8f2b28", "#225b33", "#6d4b11", "#20566e", "#6a3d77", "#1a5a56", "#f7fbf7", "#1e2620", "#e6f0e7", "#2f6b45"})),
/* ===== 深色 6 组 · 主流终端配色 pop-*（彩色对标原版仅 1.0~2.7:1，重辨识轻 WCAG） ===== */
e("pop-dracula", "Dracula 暗夜", 0xff282a36, 0xff343746, 0xffbd93f9, 0x4d000000,
t(new String[]{"#000000","#ff5555","#50fa7b","#f1fa8c","#6272a4","#ff79c6","#8be9fd","#bfbfbf","#4d4d4d","#ff6e6e","#69ff94","#ffffa5","#d6acff","#ff92df","#a4ffff","#ffffff","#f8f8f2","#282a36","#bd93f9"})),
e("pop-gruvbox-dark", "Gruvbox 暖夜", 0xff282828, 0xff3c3836, 0xfffe8019, 0x4d000000,
t(new String[]{"#282828","#cc241d","#98971a","#d79921","#458588","#b16286","#689d6a","#a89984","#928374","#fb4934","#b8bb26","#fabd2f","#83a598","#d3869b","#8ec07c","#ebdbb2","#ebdbb2","#282828","#fe8019"})),
e("pop-catppuccin-mocha", "Catppuccin 摩卡", 0xff1e1e2e, 0xff313244, 0xffcba6f7, 0x4d000000,
t(new String[]{"#45475a","#f38ba8","#a6e3a1","#f9e2af","#89b4fa","#f5c2e7","#94e2d5","#bac2de","#585b70","#f38ba8","#a6e3a1","#f9e2af","#89b4fa","#f5c2e7","#94e2d5","#a6adc8","#cdd6f4","#1e1e2e","#cba6f7"})),
e("pop-tokyo-night", "Tokyo Night", 0xff1a1b26, 0xff24283b, 0xff7aa2f7, 0x4d000000,
t(new String[]{"#15161e","#f7768e","#9ece6a","#e0af68","#7aa2f7","#bb9af7","#7dcfff","#a9b1d6","#414868","#ff9e9e","#b9f27c","#ff9e64","#89ddff","#c0a5ff","#9ae6ff","#c0caf5","#a9b1d6","#1a1b26","#7aa2f7"})),
e("pop-nord", "Nord 极光", 0xff2e3440, 0xff3b4252, 0xff88c0d0, 0x4d000000,
t(new String[]{"#3b4252","#bf616a","#a3be8c","#ebcb8b","#81a1c1","#b48ead","#88c0d0","#e5e9f0","#4c566a","#bf616a","#a3be8c","#ebcb8b","#81a1c1","#b48ead","#8fbcbb","#eceff4","#d8dee9","#2e3440","#88c0d0"})),
e("pop-solarized-dark", "Solarized 暗夜", 0xff002b36, 0xff073642, 0xffb58900, 0x4d000000,
t(new String[]{"#073642","#dc322f","#859900","#b58900","#268bd2","#d33682","#2aa198","#eee8d5","#002b36","#cb4b16","#586e75","#657b83","#839496","#6c71c4","#93a1a1","#fdf6e3","#839496","#002b36","#b58900"})),
/* ===== 深色 3 组 · 科学版 sci-*（正文≥13:1、彩色 5~6:1、黑块 2.6:1） ===== */
e("sci-gray-dark", "科学灰黑", 0xff18181a, 0xff222224, 0xff7fb4d8, SCRIM_DARK,
t(new String[] {"#5b5b62", "#d8645e", "#529764", "#b98f3f", "#5292bc", "#c866a7", "#35968a", "#ccccc8", "#6f6f76", "#e69d99", "#90c39d", "#d6ba86", "#93bbd5", "#dc9ec7", "#74cec3", "#fafafa", "#e6e6e4", "#18181a", "#7fb4d8"})),
e("sci-warm-dark", "科学暖咖", 0xff1e1a15, 0xff29241d, 0xffc69a63, SCRIM_DARK,
t(new String[] {"#635b53", "#d46b60", "#60966a", "#bd903e", "#6492b3", "#b07a98", "#44978f", "#d8cdb7", "#6e6455", "#e4a19a", "#9bbfa2", "#d7ba86", "#9ebbcf", "#cdabbe", "#83c7c1", "#fbf7ee", "#e8e2d6", "#1e1a15", "#c69a63"})),
e("sci-ink-dark", "科学墨绿", 0xff141c17, 0xff1e2821, 0xff6cb183, SCRIM_DARK,
t(new String[] {"#545e56", "#d06c65", "#549864", "#b99144", "#5a94af", "#ab7c93", "#3a988c", "#c6d0c6", "#59655c", "#e1a29d", "#92c39d", "#d4bb8a", "#98bccd", "#caacbb", "#79ccc1", "#f4f8f4", "#dfe6df", "#141c17", "#6cb183"})),
/* ===== 深色 18 组 · 护眼暖调原版（非纯黑背景、降蓝降饱和） ===== */
e("matcha-deep", "浓抹茶夜", 0xff14201a, 0xff1c2c23, 0xff6cb183, SCRIM_DARK,
t(new String[]{"#0e1612","#cf8078","#79b487","#c9ab6e","#74a6c4","#a58cbe","#6bb3a6","#c4d4c8",
"#4a5a50","#dc938a","#8fc499","#d7b982","#86b0cc","#b9a2cc","#77bfb2","#d8e6da",
"#cddccf","#14201a","#6cb183"})),
e("latte-dark", "拿铁暖咖", 0xff1c1712, 0xff26201a, 0xffc69a63, SCRIM_DARK,
t(new String[]{"#16110d","#cf857a","#8fb393","#cda86a","#84a6c0","#ac93bd","#74aba3","#d8ccb8",
"#574c40","#dc988a","#9dc2a3","#d7b578","#96b4c9","#bfa6cc","#7fb8b0","#e4dac6",
"#dcd0bb","#1c1712","#c69a63"})),
e("black-sesame-dark", "黑芝麻夜", 0xff1c1c1a, 0xff262623, 0xff93b4d8, SCRIM_DARK,
t(new String[]{"#20201d","#cf8f88","#8cba95","#c9b06e","#8aa8c4","#b09ac4","#7caeac","#d6d6cf",
"#55554e","#dc9d94","#9cc4a3","#d3ba7a","#96b0c9","#baa6cc","#84b8b6","#e2e2da",
"#d8d8d0","#1c1c1a","#93b4d8"})),
e("blueberry-dark", "蓝莓暗夜", 0xff232830, 0xff2d333d, 0xff86b0b8, SCRIM_DARK,
t(new String[]{"#2b313b","#bd8078","#93b083","#c9ad6e","#6f92ac","#a68fa0","#77a8a6","#cdd4da",
"#4e5866","#c98d80","#9fb894","#d1b678","#7f9cb2","#b09aa6","#82b0ac","#dbe1e6",
"#d2d9df","#232830","#86b0b8"})),
e("rose-lychee-dark", "玫瑰荔枝", 0xff241d20, 0xff2e252a, 0xffd89aa6, SCRIM_DARK,
t(new String[]{"#1d1619","#cf7d84","#8fb793","#c9ac72","#82a2c0","#b893ac","#78b0a8","#ddd0d4",
"#514347","#dc9298","#9cc2a0","#d3b67c","#8ca8c4","#bfa0b4","#80b8b0","#e6dbdf",
"#ddd1d5","#241d20","#d89aa6"})),
e("caramel-dark", "焦糖暗夜", 0xff00252e, 0xff07323d, 0xff4f9dbf, SCRIM_DARK,
t(new String[]{"#07323d","#c67a72","#8f9e3f","#b5983a","#4f9dbf","#bb7c96","#4f9e97","#d7cfb0",
"#00414f","#c98a4a","#808f62","#8f9a62","#7899a8","#8f86a8","#83a89f","#e6dcc0",
"#d7cfb0","#00252e","#4f9dbf"})),
e("blood-orange-dark", "血橙暗夜", 0xff24262e, 0xff2e313d, 0xffb79cf0, SCRIM_DARK,
t(new String[]{"#1e2027","#d47a7a","#7fd69a","#d9d99a","#b79cf0","#e591c4","#a0d8e8","#e0e0e6",
"#6b7392","#dc8f8f","#8fdca6","#e0e0a8","#c0a6f0","#eaa0cf","#aee0ec","#ececf0",
"#e0e0e6","#24262e","#b79cf0"})),
e("mango-tea-dark", "芒果茶夜", 0xff23241d, 0xff2d2e26, 0xffa8c863, SCRIM_DARK,
t(new String[]{"#23241d","#cf7d84","#9dc272","#c9a866","#7fb8c8","#a892c0","#8fc4b8","#dedbd0",
"#757154","#d68a90","#a4c878","#d1b072","#86bcc9","#b098c8","#96c8bc","#e6e2d8",
"#dedbd0","#23241d","#a8c863"})),
e("walnut-dark", "核桃暖夜", 0xff242424, 0xff32302f, 0xffd9a05f, SCRIM_DARK,
t(new String[]{"#262524","#d0736a","#9c9a3f","#c9983f","#6f9c8f","#b08296","#7d9e6e","#a89e88",
"#8a8078","#cf7368","#a8b055","#cda850","#7fa89a","#b58a9c","#88ac78","#d8c8a8",
"#d8c8a8","#242424","#d9a05f"})),
e("indigo-soda-dark", "靛蓝苏打", 0xff191b22, 0xff22242e, 0xff8aa6e0, SCRIM_DARK,
t(new String[]{"#1a1c24","#cf8b90","#9dc47e","#c9a86e","#8aa6e0","#a99ae0","#86c4d8","#a8afc0",
"#4a5060","#d89a9a","#a8cf88","#d1b478","#96b0e0","#b6a4e0","#92c8d8","#c0c6d4",
"#c0c6d4","#191b22","#8aa6e0"})),
e("mocha-dark", "摩卡可可", 0xff1e1e28, 0xff2a2a36, 0xffc0a8e0, SCRIM_DARK,
t(new String[]{"#42434f","#d4869a","#9cc49a","#d4c49a","#96b0d8","#c0a8e0","#9ccfc4","#b8bcc8",
"#5a5c68","#dc92a4","#a4cca2","#d8c8a2","#9cb8dc","#c8b0e4","#a4d4c8","#c8c0d0",
"#c8ccd6","#1e1e28","#c0a8e0"})),
e("charcoal-dark", "炭焙暗夜", 0xff24272c, 0xff2c2f35, 0xff6fa8c8, SCRIM_DARK,
t(new String[]{"#24272c","#cf8b8c","#9cc47e","#c9b478","#6fa8c8","#b093c0","#72b0ac","#a8afba",
"#5c626c","#d89a9a","#a4c888","#d1bc80","#7fb0c9","#b89ec8","#7cb8b4","#e0e0e0",
"#b8bfc8","#24272c","#6fa8c8"})),
e("orange-peel-dark", "橘皮暖夜", 0xff2c0f22, 0xff381528, 0xffcf7d50, SCRIM_DARK,
t(new String[]{"#28001d","#cf7d50","#9c7f96","#cf7d50","#9c88a8","#9c7f96","#6f9c94","#a89fa0",
"#8a7098","#d98f60","#a48fa0","#d98f60","#948098","#a48fa0","#7aa89e","#d8cfd0",
"#b8b0b0","#2c0f22","#cf7d50"})),
e("berry-yogurt-dark", "莓果酸奶", 0xff1e1430, 0xff271a3a, 0xff9f88c8, SCRIM_DARK,
t(new String[]{"#160a24","#c9738a","#6fa877","#c19a52","#7f9cc0","#9f88c8","#62b0ac","#d4cfd6",
"#4a3a60","#d4849a","#78b482","#c9a85e","#88a8c8","#a898d0","#6cb8b4","#e0dbe2",
"#d4cfd6","#1e1430","#9f88c8"})),
e("graphite-tea-dark", "石墨茗茶", 0xff1e1e1e, 0xff292929, 0xff4f9ce0, SCRIM_DARK,
t(new String[]{"#1e1e1e","#d4757c","#6fc47e","#c9b04a","#4f9ce0","#b58cc0","#69b8c8","#dfe0e2",
"#545456","#dc8f94","#7fc88c","#d1b85a","#66a4e0","#bd98c8","#74c4d0","#e8e8ea",
"#dfe0e2","#1e1e1e","#4f9ce0"})),
e("dark-choco-berry", "黑巧莓果", 0xff241b22,0xff2e232b,0xffd9828a,SCRIM_DARK,
t(new String[]{"#1d1619","#d9828a","#8fb793","#c9a86e","#86a8c8","#b893ac","#78b0a8","#ddd0d4",
"#514347","#e2959a","#9cc2a0","#d3b67c","#96b8d4","#bfa0b4","#80b8b0","#e6dbdf",
"#ecdfe4","#241b22","#d9828a"})),
e("matcha-raw-choco", "抹茶生巧", 0xff1b221c,0xff242d24,0xff8fc49a,SCRIM_DARK,
t(new String[]{"#141a14","#cf8078","#8fc49a","#c9b06e","#7fa8c0","#a0b892","#6fb8a8","#cdd8cb",
"#465446","#dc938a","#9cc8a4","#d3b678","#8fb0c8","#b0c49e","#77bcac","#dae4d8",
"#dde8dc","#1b221c","#8fc49a"})),
e("toffee-almond-dark", "太妃杏仁", 0xff1c2226,0xff252c30,0xff74b0ac,SCRIM_DARK,
t(new String[]{"#151a1d","#cf8580","#8cba9a","#c9b274","#7fa8c4","#a89ac0","#74b0ac","#cfd8da",
"#475258","#dc938c","#9cc2a4","#d3b87c","#8fb0cc","#b0a2c4","#7cb8b4","#dde4e6",
"#dbe4e6","#1c2226","#74b0ac"})),
};
/** 兜底：永远不递归，DEFAULT_SCHEME 拼错也只会落到豆绿浅色 */
private static final ThemeColors FALLBACK = ALL[10]; // 科学纸白；ALL[0] 是透明底，不宜兜底
public final String key;
public final String displayName;
public final int bg;
public final int surface;
public final int accent;
public final int scrim;
private final String[] terminal;
private ThemeColors(String key, String displayName, int bg, int surface,
int accent, int scrim, String[] terminal) {
this.key = key;
this.displayName = displayName;
this.bg = bg;
this.surface = surface;
this.accent = accent;
this.scrim = scrim;
this.terminal = terminal;
}
private static int clamp(int i) {
if (i < 0) return 0;
if (i >= ALL.length) return ALL.length - 1;
return i;
}
/* ============ 取数入口：无任何 switch，加配色不用改这里 ============ */
public static ThemeColors at(int i) { return ALL[clamp(i)]; }
public static int count() { return ALL.length; }
public static ThemeColors of(String k) {
if (k != null) {
for (ThemeColors c : ALL) if (c.key.equals(k)) return c;
}
return FALLBACK;
}
public static boolean hasScheme(String k) {
if (k == null) return false;
for (ThemeColors c : ALL) if (c.key.equals(k)) return true;
return false;
}
/** 给旧调用点：需要 String[] key 列表时 */
public static String[] keyList() {
String[] k = new String[ALL.length];
for (int i = 0; i < ALL.length; i++) k[i] = ALL[i].key;
return k;
}
public static String displayNameOf(String k) { return of(k).displayName; }
public static String keyOfDisplayName(String n) {
if (n != null) {
for (ThemeColors c : ALL) if (c.displayName.equals(n)) return c.key;
}
return FALLBACK.key;
}
/* ---- 兼容别名：ThemeStore / TerminalColorsWriter 在用 ---- */
/** 按 index 取（ThemeStore.colorNameOf(int) 误传 int 时走这里） */
public static ThemeColors of(int i) { return at(i); }
public int surfaceOf() { return surface; }
public int scrimOf() { return scrim; }
public int accentOf() { return accent; }
/** 终端 19 色拼成 "i:#AARRGGBB|..." （TerminalColorsWriter 在用） */
public String terminalBody() {
if (terminal == null || terminal.length == 0) return "";
StringBuilder sb = new StringBuilder();
for (int i = 0; i < terminal.length; i++) {
if (i > 0) sb.append('|');
sb.append(i).append(':').append(terminal[i]);
}
return sb.toString();
}
/* ============ 实例方法 ============ */
public int bgColor() { return bg; }
public int surfaceColor() { return surface; }
public int bgForShape(int shapeKind) { return bg; }
public int surfaceForShape(int shapeKind) { return surface; }
public int scrimForShape(int shapeKind) { return scrim; }
public boolean isTransparent() { return bg == BG_TRANSPARENT; }
public int terminalColor(int index) {
if (terminal == null || terminal.length == 0) return 0xff000000;
int i = index;
if (i < 0) i = 0;
if (i >= terminal.length) i = terminal.length - 1;
String hex = terminal[i];
if (hex == null || hex.length() != 9 || hex.charAt(0) != '#') return 0xff000000;
try {
long v = Long.parseLong(hex.substring(1), 16);
if (hex.length() == 9 && (v & 0xFF000000L) == 0L) v |= 0xFF000000L;
return (int) v;
} catch (NumberFormatException ignored) {
return 0xff000000;
}
}
public int terminalColorCount() { return terminal == null ? 0 : terminal.length; }
public int schemeCursorColor() { return accent; }
}
