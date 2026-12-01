package com.termux.app.terminal.theme;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.LruCache;
/**
* 已解析主题：不可变快照。控件只调语义入口，不做任何推导：
*   color(角色) / page() / card() / tab() / button() / radius() / stroke()
*
* ★ 哨兵约定：{@link #UNSET} = 未设置，交由本类推导；
*   {@link ThemeColors#SCRIM_NONE} = 显式无蒙层。
*
* <p>★ 预设数组已并入 {@link ThemeStore#ALL}；本类仅在 preset 为 null 时回退
* {@code ThemeStore.ALL[0]}。哨兵 {@link #UNSET} 保持本地定义（与 ThemeStore.UNSET
* 同值 0xff000000），避免 Theme ↔ ThemeStore 类加载期相互引用形成初始化环。
*
* <p>★★ 合并说明：原 {@code ThemeRenderer} 已并入本类（作为内部静态 Renderer）。
* 渲染层是全项目唯一构造 Drawable 的地方；缓存键 = 快照身份(instanceId) + 层级 + 圆角基准 + 形态。
* 主题切换 new 新 Theme（新 id），旧快照可通过 {@link #release()} 精确回收。
*
* <p>★★★ v7 变更：胶囊不再是独立开关，而是「圆角」滑块顶到 100 的派生态。
* 形态由 {@link ThemeShape#isPill()} 判定（内部 = radiusScale == RADIUS_PILL 哨兵）。
* 半径一律通过 {@link #cornerRadius(Context, float, float)} 换算，胶囊取
* min(短边, 长边) / 2 → 横长条得两端半圆，正方形得整圆（数学正确，非 bug）。
*/
public final class Theme {
/* ================= 颜色角色 ================= */
public static final int
BG = 0, SURFACE = 1, RAISED = 2, OVERLAY = 3,
TEXT = 4, TEXT_SEC = 5, TEXT_DIS = 6,
ICON = 7, ICON_ACTIVE = 8,
ACCENT = 9, ACCENT_SOFT = 10, ON_ACCENT = 11,
DIVIDER = 12, OUTLINE = 13,
WALLPAPER = 14, SCRIM = 15,
DANGER = 16;
/* ================= 状态 ================= */
public static final int
STATE_NONE = 0, STATE_SELECTED = 1, STATE_PRESSED = 2, STATE_DISABLED = 3;
/** 圆角层级基准 dp */
private static final float
R_PAGE_DP = 14f, R_CARD_DP = 12f, R_TAB_DP = 10f, R_BTN_DP = 8f;
public static final float RADIUS_LARGE = R_PAGE_DP;
public static final float RADIUS_SMALL = R_BTN_DP;
private static final float TEXTURE_TILE_DP = 24f;
/** 胶囊缺省半径(dp)：调用方拿不到具体尺寸时的兜底（真实胶囊应钳到短边一半） */
public static final float PILL_RADIUS_DP = 99f;
/** 未设置哨兵：与 ThemeColors 的 UNSET 同值 */
static final int UNSET = 0xff000000;
/** 显式「不要蒙层」：与 ThemeColors.SCRIM_NONE 同值 */
private static final int SCRIM_NONE_VAL = ThemeColors.SCRIM_NONE;
/* ================= 字段（全不可变） ================= */
private static final java.util.concurrent.atomic.AtomicLong ID_GEN =
new java.util.concurrent.atomic.AtomicLong();
private final long id;
private final String name;
private final String terminalScheme;
private final int bgRaw;
private final int surfaceRaw;
private final Boolean forceDark;
private final ThemeShape shape;
private final ThemeTexture texture;
private final ThemeMotion motion;
private final Renderer renderer;
private final boolean dark;
private final int bg;
private final int surface;
private final int accent;
private final int text;
private final int scrim;
private final int raised, overlay, textSec, textDis, icon, accentSoft, divider, outline, onAccent;
private Bitmap tileCache;
private int tileCacheFg = 0xffffffff;
private int tileCachePx = -1;
public Theme(String name, int bg, int surface, int accent, int scrim,
String terminalScheme, ThemeShape shape, ThemeTexture texture,
ThemeMotion motion, Boolean forceDark) {
this(name, bg, surface, accent, scrim, terminalScheme, shape, texture, motion,
forceDark, Renderer.INSTANCE);
}
Theme(String name, int bg, int surface, int accent, int scrim,
String terminalScheme, ThemeShape shape, ThemeTexture texture,
ThemeMotion motion, Boolean forceDark, Renderer renderer) {
this.id = ID_GEN.incrementAndGet();
this.name = name != null ? name : "theme";
this.terminalScheme = terminalScheme;
this.bgRaw = bg;
this.surfaceRaw = surface;
this.forceDark = forceDark;
// ★v7：shape 为 null 时不能无脑 classic()——那会把用户拖到 100 的胶囊态
// 冲成经典圆角，表现就是“拉到 100 没生效”。改为按当前强度现场构造。
this.shape = shape != null ? shape : defaultShape();
this.texture = texture != null ? texture : ThemeTexture.none();
this.motion = motion != null ? motion : ThemeMotion.standard();
this.renderer = renderer != null ? renderer : Renderer.INSTANCE;
this.bg = bg;
this.surface = (surface != UNSET) ? surface : bg;
boolean translucent = Color.alpha(this.bg) < 0xff;
this.dark = forceDark != null ? forceDark : (translucent || isDark(this.bg));
// ★护眼：深色模式下压制高蓝高亮强调色（降蓝+降饱和），浅色不动。须在 final accent 赋值前定稿
this.accent = this.dark ? warmAccent(accent) : accent;
int s = scrim;
if (s == UNSET) {
this.scrim = this.dark ? 0x59000000 : 0xe6000000;
} else if (s == SCRIM_NONE_VAL) {
this.scrim = 0x00000000;
} else {
this.scrim = s;
}
// ★护眼：深色正文用暖灰白（降蓝、非冷白），浅色正文用暖深灰（ink 已暖化）
this.text = this.dark ? TEXT_DARK_WARM : ink(this.surface);
// ★护眼：抬层/遮罩混入暖调灰，避免中性冷灰破坏暖色体系
this.raised = mix(this.surface, this.dark ? RAISE_DARK_WARM : RAISE_LIGHT_WARM, 0.5f);
this.overlay = mix(this.surface, this.dark ? OVERLAY_DARK_WARM : OVERLAY_LIGHT_WARM, 0.5f);
this.textSec = alpha(this.text, 0xcc);
this.textDis = alpha(this.text, 0x66);
this.icon = alpha(this.text, 0xcc);
this.accentSoft = alpha(this.accent, this.dark ? 0x33 : 0x22);
this.divider = alpha(this.text, this.dark ? 0x22 : 0x18);
this.outline = alpha(this.text, this.dark ? 0x40 : 0x30);
this.onAccent = inkOn(this.accent);
}
/* ================= ★护眼常量（UI 推导暖化） ================= */
/** 深色模式正文：暖灰白（原 #e6e6e6 冷白 → 降蓝提暖，减夜读蓝刺激） */
static final int TEXT_DARK_WARM = 0xffe8e4da;
/** 抬层混入色：深/浅均为暖调灰（原中性 #141414 / #f2f2f2） */
static final int RAISE_DARK_WARM = 0xff1c1a16;
static final int RAISE_LIGHT_WARM = 0xfff2ede2;
/** 遮罩混入色：暖调灰（原中性 #202020 / #e8e8e8） */
static final int OVERLAY_DARK_WARM = 0xff262420;
static final int OVERLAY_LIGHT_WARM = 0xffebe4d6;
/** 危险色：柔和暖红（原 #e05050 偏亮红） */
static final int DANGER_WARM = 0xffcf6a5a;
/**
* ★护眼：压蓝降饱和。把高蓝高亮强调色往暖里拉一档，
* 保留色相识别度，避免夜间大面积冷蓝。仅作用于深色模式。
*/
static int warmAccent(int c) {
int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
// 蓝明显主导（冷蓝/霓虹蓝）才压：蓝比红高 40+ 且比绿高 20+
if (b - r > 40 && b - g > 20) {
// 降蓝提暖，同时整体提亮补偿对比度（深底上保 ≥4.5:1）
r = Math.min(255, (int) (r * 1.18f) + 24);
g = Math.min(255, (int) (g * 1.12f) + 16);
b = Math.min(255, (int) (b * 0.80f) + 10);
}
return 0xff000000 | (r << 16) | (g << 8) | b;
}
public long instanceId()      { return id; }
public String name()          { return name; }
public String terminalScheme(){ return terminalScheme; }
public int bgRaw()            { return bgRaw; }
public int surfaceRaw()       { return surfaceRaw; }
/* ================= 颜色 ================= */
public int color(int role) {
switch (role) {
case BG:          return bg;
case SURFACE:     return surface;
case RAISED:      return raised;
case OVERLAY:     return overlay;
case TEXT:        return text;
case TEXT_SEC:    return textSec;
case TEXT_DIS:    return textDis;
case ICON:        return icon;
case ICON_ACTIVE: return accent;
case ACCENT:      return accent;
case ACCENT_SOFT: return accentSoft;
case ON_ACCENT:   return onAccent;
case DIVIDER:     return divider;
case OUTLINE:     return outline;
case SCRIM:       return scrim;
case WALLPAPER:   return Color.TRANSPARENT;
case DANGER:      return DANGER_WARM;
default:          return surface;
}
}
public int color(int role, int state) {
int base = color(role);
switch (state) {
case STATE_SELECTED: return mix(base, accent, dark ? 0.18f : 0.12f);
case STATE_PRESSED:  return tint(base, dark ? 0xffffff : 0x000000, 0.08f);
case STATE_DISABLED: return alpha(base, 0x66);
default:             return base;
}
}
public int textPrimary()   { return text; }
public int textSecondary() { return textSec; }
public int accent()        { return accent; }
public int onAccent()      { return onAccent; }
public int icon()          { return icon; }
public int iconActive()    { return accent; }
/* ================= 形状 ================= */
/**
* ★v7：调用方没给 shape 时的兜底。优先按 ThemeStore 里已落盘的强度现场构造，
* 保证胶囊（cornerPct=100 → 哨兵）不被 classic() 冲掉；ThemeStore 不可用时退 classic()。
*/
private static ThemeShape defaultShape() {
    try {
        int c = ThemeStore.cornerPct(null);
        int s = ThemeStore.strokePct(null);
        return ThemeShape.of(ThemeShape.pctToRadius(c), ThemeShape.pctToStroke(s), c >= ThemeShape.CORNER_PILL);
    } catch (Throwable ignored) {
        return ThemeShape.classic();
    }
}

/**
* 普通圆角半径（px）。★胶囊场景请勿直接乘 radiusScale —— 哨兵为负值，
* 会算出负半径。请用 {@link #cornerRadius(Context, float, float)} 或
* 先判 {@link #isPill()}。
*/
public float radius(Context ctx, float baseDp) {
if (isPill()) return PILL_RADIUS_DP * density(ctx);
float dp = baseDp * shape.radiusScale;
if (dp < 0) dp = 0;
return dp * density(ctx);
}
public int stroke(Context ctx) {
float dp = shape.strokeDp;
if (dp <= 0) return 0;
return Math.round(dp * density(ctx));
}
/**
* ★v7 统一半径入口：胶囊 = min(w,h)/2（横长条→两端半圆，正方形→整圆）；
* 非胶囊 = baseDp × radiusScale。拿不到尺寸时退化为 PILL_RADIUS_DP。
*
* @param ctx       密度来源，可 null（按 1.0 处理）
* @param baseDp    层级基准（page 14 / card 12 / tab 10 / btn 8）
* @param sizeDpF   目标视图尺寸(dp)；未知传 &lt;=0。w/h 取较小值参与钳制
*/
public float cornerRadius(Context ctx, float baseDp, float sizeDpF) {
float d = density(ctx);
if (isPill()) {
float s = sizeDpF > 0f ? sizeDpF : PILL_RADIUS_DP * 2f;
return (s / 2f) * d;
}
float dp = baseDp * shape.radiusScale;
if (dp < 0) dp = 0;
return dp * d;
}
/** ★v7 胶囊判定：圆角滑块顶到 100 即为胶囊（唯一判据，不再有独立布尔） */
public boolean isPill() { return shape != null && shape.isPill(); }
/**
* @deprecated v7 起胶囊是圆角的派生态，请用 {@link #isPill()}。
* 保留仅为兼容尚未迁移的调用方，语义等价。
*/
@Deprecated
public boolean pillButtons() { return isPill(); }
public ThemeShape shape()    { return shape; }
/* ================= 层级背景 ================= */
public Drawable page(Context ctx)   { return renderer.layer(this, ctx, Renderer.LAYER_PAGE, R_PAGE_DP, false); }
public Drawable card(Context ctx)   { return renderer.layer(this, ctx, Renderer.LAYER_CARD, R_CARD_DP, false); }
public Drawable tab(Context ctx)    { return renderer.layer(this, ctx, Renderer.LAYER_TAB, R_TAB_DP,  false); }
public Drawable button(Context ctx) { return renderer.layer(this, ctx, Renderer.LAYER_BTN, R_BTN_DP,  true); }
public Drawable surface(Context ctx, float radiusBaseDp) {
return renderer.buildSurface(this, ctx, radiusBaseDp);
}
public Drawable button(Context ctx, float radiusBaseDp) {
if (Math.abs(radiusBaseDp - R_BTN_DP) < 0.01f) return button(ctx);
return renderer.buildButton(this, ctx, radiusBaseDp);
}
public Drawable panel(Context ctx, float radiusBaseDp) {
return Math.abs(radiusBaseDp - R_PAGE_DP) < 0.01f
? page(ctx) : renderer.buildSurface(this, ctx, radiusBaseDp);
}
public Drawable card(Context ctx, float radiusBaseDp) {
return Math.abs(radiusBaseDp - R_CARD_DP) < 0.01f
? card(ctx) : renderer.buildSurface(this, ctx, radiusBaseDp);
}
public Drawable tab(Context ctx, float radiusBaseDp) {
return Math.abs(radiusBaseDp - R_TAB_DP) < 0.01f
? tab(ctx) : renderer.buildSurface(this, ctx, radiusBaseDp);
}
public Drawable accentBg(Context ctx) {
return renderer.layer(this, ctx, Renderer.LAYER_ACCENT, R_BTN_DP, false);
}
/* ================= 材质 / 动效 ================= */
public ThemeTexture texture() { return texture; }
public int textureFg()        { return texture == null ? 0 : alpha(text, dark ? 0x14 : 0x10); }
public Bitmap textureTile(Context ctx) {
if (texture == null || ctx == null) return null;
if (texture.kind() == ThemeTexture.NONE) return null;
float dp = shape.textureTileDp > 0f ? shape.textureTileDp : TEXTURE_TILE_DP;
int px = Math.round(dp * density(ctx));
if (px < 8) px = 8;
if (px > 4096) px = 4096;
int fg = textureFg();
if (tileCache != null && tileCacheFg == fg && tileCachePx == px && !tileCache.isRecycled()) {
return tileCache;
}
tileCache = texture.tile(fg, px);
tileCacheFg = fg;
tileCachePx = px;
return tileCache;
}
public ThemeMotion motion() { return motion; }
/* ================= 状态 ================= */
public boolean isDark()        { return dark; }
public boolean isTranslucent() { return Color.alpha(bg) < 0xff; }
public int     scrimAlpha()    { return scrim; }
public void release() {
if (tileCache != null && !tileCache.isRecycled()) tileCache.recycle();
tileCache = null;
renderer.clear(id);
}
/* ================= 推导规则 ================= */
static int ink(int surface) {
float k = 0.14f, t = 0x08;
int r = (int) (Color.red(surface) * k + t * (1 - k));
int g = (int) (Color.green(surface) * k + t * (1 - k));
int b = (int) (Color.blue(surface) * k + t * (1 - k));
// ★护眼：红略提、蓝略压 → 暖深灰（原为中性近黑），保留原 k/t 强度骨架
r = Math.min(255, (int) (r * 1.06f) + 3);
b = Math.max(0, (int) (b * 0.86f));
return 0xff000000 | (r << 16) | (g << 8) | b;
}
static int inkOn(int accent) {
return lum(Color.red(accent), Color.green(accent), Color.blue(accent)) < 0x60
? 0xffffffff : 0xff1f2328;
}
static boolean isDark(int c) {
int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
int a = Color.alpha(c);
if (a != 0xff) {
float k = a / 255f;
r = (int) (r * k + 0x14 * (1 - k));
g = (int) (g * k + 0x14 * (1 - k));
b = (int) (b * k + 0x14 * (1 - k));
}
return lum(r, g, b) < 0x60;
}
static float lum(int r, int g, int b) { return 0.299f * r + 0.587f * g + 0.114f * b; }
static int mix(int a, int b, float k) {
int aa = Color.alpha(a), ba = Color.alpha(b);
int mixedA = (int) (aa + (ba - aa) * k);
return mixedA << 24
| ((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * k)) << 16
| ((int) (Color.green(a) + (Color.green(b) - Color.green(a)) * k)) << 8
| (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k);
}
/** 只调 RGB、保留原 alpha：半透明面板按下不会变实 */
static int tint(int c, int rgb, float k) {
return (Color.alpha(c) << 24)
| ((int) (Color.red(c) + (Color.red(rgb) - Color.red(c)) * k)) << 16
| ((int) (Color.green(c) + (Color.green(rgb) - Color.green(c)) * k)) << 8
| (int) (Color.blue(c) + (Color.blue(rgb) - Color.blue(c)) * k);
}
static int alpha(int c, int a) { return (c & 0x00ffffff) | (a << 24); }
static float density(Context ctx) {
return ctx != null ? ctx.getResources().getDisplayMetrics().density : 1f;
}
/* ========================================================= */
/* ★ 渲染层（原 ThemeRenderer，已并入）：全项目唯一构造 Drawable */
/* ========================================================= */
static final class Renderer {
static final Renderer INSTANCE = new Renderer();
private static final int MAX_CACHE_ENTRIES = 64;
static final char LAYER_PAGE = 'p';
static final char LAYER_CARD = 'c';
static final char LAYER_TAB  = 't';
static final char LAYER_BTN  = 'b';
static final char LAYER_ACCENT = 'a';
private final LruCache<String, Drawable> cache = new LruCache<>(MAX_CACHE_ENTRIES);
private Renderer() {}
Drawable layer(Theme t, Context ctx, char layerTag, float radiusBaseDp, boolean asButton) {
String key = keyOf(t, layerTag, radiusBaseDp, asButton);
synchronized (cache) {
Drawable hit = cache.get(key);
if (hit != null) return copy(hit);
}
Drawable d;
if (asButton) {
d = buildButton(t, ctx, radiusBaseDp);
} else if (layerTag == LAYER_ACCENT) {
d = buildAccent(t, ctx, radiusBaseDp);
} else {
d = buildSurface(t, ctx, radiusBaseDp);
}
synchronized (cache) {
cache.put(key, d);
}
return copy(d);
}
void clear(long instanceId) {
String prefix = instanceId + "/";
synchronized (cache) {
java.util.Iterator<String> it = cache.snapshot().keySet().iterator();
while (it.hasNext()) {
String k = it.next();
if (k.startsWith(prefix)) cache.remove(k);
}
}
}
void clearAll() {
synchronized (cache) { cache.evictAll(); }
}
private static String keyOf(Theme t, char layerTag, float radiusBaseDp, boolean asButton) {
return t.instanceId() + "/" + layerTag + "/" + radiusBaseDp + "/" + (asButton ? 1 : 0);
}
private static Drawable copy(Drawable d) {
if (d == null) return null;
Drawable.ConstantState cs = d.getConstantState();
return cs != null ? cs.newDrawable() : d;
}
/* ================= 构造实现 ================= */
Drawable buildSurface(Theme t, Context ctx, float radiusBaseDp) {
GradientDrawable g = solid(t, ctx, radiusBaseDp, t.color(Theme.SURFACE));
Bitmap tile = t.textureTile(ctx);
if (tile == null) return g;
return new LayerDrawable(new Drawable[]{g, tiled(ctx, tile)});
}
Drawable buildButton(Theme t, Context ctx, float radiusBaseDp) {
GradientDrawable g = new GradientDrawable();
g.setShape(GradientDrawable.RECTANGLE);
g.setColor(t.color(Theme.SURFACE, Theme.STATE_PRESSED));
g.setCornerRadius(corner(t, ctx, radiusBaseDp));
int sw = t.stroke(ctx);
if (sw > 0) g.setStroke(sw, t.color(Theme.OUTLINE));
Bitmap tile = t.textureTile(ctx);
if (tile == null) return g;
return new LayerDrawable(new Drawable[]{g, tiled(ctx, tile)});
}
private Drawable buildAccent(Theme t, Context ctx, float radiusBaseDp) {
GradientDrawable g = new GradientDrawable();
g.setShape(GradientDrawable.RECTANGLE);
g.setColor(t.accent());
g.setCornerRadius(corner(t, ctx, radiusBaseDp));
Bitmap tile = t.textureTile(ctx);
if (tile == null) return g;
return new LayerDrawable(new Drawable[]{g, tiled(ctx, tile)});
}
/**
* ★v7 半径换算：胶囊取兜底大半径（Drawable 无尺寸上下文，
* 由 GradientDrawable 自身钳到短边一半 → 半圆）；非胶囊走倍率。
* 需要精确 min(w,h)/2 的场合请用 {@link Theme#cornerRadius(Context,float,float)}。
*/
private static float corner(Theme t, Context ctx, float radiusBaseDp) {
if (t.isPill()) return PILL_RADIUS_DP * Theme.density(ctx);
return t.radius(ctx, radiusBaseDp);
}
private static GradientDrawable solid(Theme t, Context ctx, float radiusBaseDp, int color) {
GradientDrawable g = new GradientDrawable();
g.setShape(GradientDrawable.RECTANGLE);
g.setColor(color);
g.setCornerRadius(corner(t, ctx, radiusBaseDp));
int sw = t.stroke(ctx);
if (sw > 0) g.setStroke(sw, t.color(Theme.OUTLINE));
return g;
}
private static BitmapDrawable tiled(Context ctx, Bitmap tile) {
BitmapDrawable td = new BitmapDrawable(ctx.getResources(), tile);
td.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
return td;
}
}
}
