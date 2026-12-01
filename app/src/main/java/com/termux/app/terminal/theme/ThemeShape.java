package com.termux.app.terminal.theme;

/**
 * 皮肤的形状：<b>连续量（圆角 / 描边）</b>。
 *
 * <p>★★ v7 改造：胶囊不再是独立开关，而是<b>圆角滑块的 100 端点</b>。
 *
 * <ul>
 *   <li>{@link #radiusScale} 圆角倍率（0=直角，1=基准圆角；{@link #RADIUS_PILL} = 胶囊哨兵）
 *   <li>{@link #strokeDp} 描边粗细(dp)，0=无描边
 * </ul>
 *
 * <p>为什么把 v6 的 {@code pillButtons} 布尔删掉：胶囊本来就是圆角的极端值，
 * 做成开关等于引入第二份状态，必须与 radiusScale 手工同步（开胶囊要钉住圆角、
 * 置灰滑块），双数据源必然漂移。合成后只剩一条语义轴：
 * <b>0 = 直角 → 50 = 经典 → 100 = 胶囊</b>，随机 / 恢复 / 落盘都不用再同步两份。
 *
 * <p>代价：胶囊的几何算法（半径钉到短边一半 / 99dp）与 radiusScale 的相对缩放
 * 不是同一条曲线，因此用哨兵值 {@link #RADIUS_PILL} 标记“走胶囊分支”，
 * 而不是硬塞一个巨大的倍率——倍率语义保持诚实。
 *
 * <p>★ 五个静态预设（classic/manga/flat/pill/soft）<b>保留</b>，仅用于：
 * 旧档位数据迁移、随机预设、内部基准。UI 不再以网格方式罗列它们。
 *
 * <p>已移除的无效档位（有条目但无独立视觉效果）：
 * 毛玻璃 8 档（blurRadiusDp 未被 Renderer 消费）、材质 6 档（走独立材质维度）、
 * 硬边描边（与扁平/漫画差异极弱）。
 *
 * <p>字段 blurRadiusDp / textureTileDp 保留（构造与旧调用兼容），但当前不参与渲染。
 */
public final class ThemeShape {

    /** 圆角倍率：1 = 基准圆角，0 = 直角 */
    public final float radiusScale;
    /** 描边宽度(dp)；0 = 无描边 */
    public final float strokeDp;
    /** 保留字段：毛玻璃模糊半径(dp)。当前 Renderer 未消费，恒 0。 */
    public final float blurRadiusDp;
    /** 保留字段：材质格子尺寸(dp)。当前 Renderer 未消费，恒 0（材质走独立维度）。 */
    public final float textureTileDp;

    /* ================= v7：圆角区间与胶囊哨兵 ================= */

    /** 圆角倍率的合法区间（滑块 0..99 线性映射到 0..2） */
    public static final float MIN_RADIUS = 0f;
    public static final float MAX_RADIUS = 2f;
    /** ★v7 胶囊哨兵：radiusScale 取此值表示“半径 = 短边一半”，走胶囊算法而非倍率缩放 */
    public static final float RADIUS_PILL = -1f;
    /** ★v7 胶囊对应的圆角百分比（滑块端点） */
    public static final int CORNER_PILL = 100;
    /** 描边宽度的合法区间(dp) */
    public static final float MIN_STROKE = 0f;
    public static final float MAX_STROKE = 4f;
    /** 胶囊算法用的钉死半径(dp)，由系统钳到短边一半形成半圆 */
    public static final float PILL_RADIUS_DP = 99f;

    public ThemeShape(
            float radiusScale,
            float strokeDp,
            float blurRadiusDp,
            float textureTileDp) {
        // ★v7：RADIUS_PILL(-1) 是合法哨兵，不能被“负数归零”吞掉。
        // 其余负值才视为非法 → 归零。哨兵必须原样保留，否则胶囊态在构造期就丢失，
        // 表现为“圆角拉到 100 没生效”（退化成 MAX_RADIUS=2.0 的普通大圆角）。
        this.radiusScale = radiusScale == RADIUS_PILL ? RADIUS_PILL
                : (radiusScale < 0f ? 0f : radiusScale);
        this.strokeDp = Math.max(0f, strokeDp);
        this.blurRadiusDp = Math.max(0f, blurRadiusDp);
        this.textureTileDp = Math.max(0f, textureTileDp);
    }

    public ThemeShape(float radiusScale, float strokeDp) {
        this(radiusScale, strokeDp, 0f, 0f);
    }

    /**
     * ★兼容壳：v6 三参（含 pillButtons）签名保留，避免旧调用方编译断裂。
     * pillButtons=true 等价于圆角拖到端点 → 落成胶囊哨兵。
     */
    public ThemeShape(float radiusScale, float strokeDp, boolean pillButtons) {
        this(pillButtons ? RADIUS_PILL : radiusScale, strokeDp, 0f, 0f);
    }

    /** ★兼容壳：v6 四参签名 */
    public ThemeShape(float radiusScale, float strokeDp, boolean pillButtons, float blurRadiusDp) {
        this(pillButtons ? RADIUS_PILL : radiusScale, strokeDp, blurRadiusDp, 0f);
    }

    /** ★兼容壳：v6 五参主构造 */
    public ThemeShape(
            float radiusScale,
            float strokeDp,
            boolean pillButtons,
            float blurRadiusDp,
            float textureTileDp) {
        this(pillButtons ? RADIUS_PILL : radiusScale, strokeDp, blurRadiusDp, textureTileDp);
    }

    /* ================= ★ 连续值主工厂 ================= */

    /**
     * ★ 连续值构造：UI 滑块的唯一出口。
     *
     * @param radiusScale 圆角倍率（自动钳到 {@link #MIN_RADIUS}..{@link #MAX_RADIUS}；
     *                    传 {@link #RADIUS_PILL} 表示胶囊）
     * @param strokeDp 描边 dp（自动钳到 {@link #MIN_STROKE}..{@link #MAX_STROKE}）
     */
    public static ThemeShape of(float radiusScale, float strokeDp) {
        return new ThemeShape(
                radiusScale == RADIUS_PILL ? RADIUS_PILL
                        : Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, radiusScale)),
                Math.max(MIN_STROKE, Math.min(MAX_STROKE, strokeDp)));
    }

    /**
     * ★兼容壳：v6 三参 of(..., pillButtons)。
     * 新代码请直接用 {@link #of(float, float)}，胶囊靠 radiusScale = RADIUS_PILL 表达。
     */
    public static ThemeShape of(float radiusScale, float strokeDp, boolean pillButtons) {
        return of(pillButtons ? RADIUS_PILL : radiusScale, strokeDp);
    }

    /** 是否胶囊态：唯一判据 = radiusScale 为哨兵值 */
    public boolean isPill() {
        return radiusScale == RADIUS_PILL;
    }

    /**
     * 滑块百分比 → 圆角倍率。0% → 直角，50% → 基准(1.0)，99% → 2.0 倍基准，100% → 胶囊哨兵。
     * 50% 对应 1.0 是为了让「经典」正好落在滑块中点，左右都有调节余地。
     */
    public static float pctToRadius(int pct) {
        if (pct >= CORNER_PILL) return RADIUS_PILL;
        float p = Math.max(0f, Math.min(100f, pct)) / 100f;
        return MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * p;
    }

    /** 圆角倍率 → 滑块百分比（回显用，{@link #pctToRadius} 的逆运算；哨兵回 100） */
    public static int radiusToPct(float radiusScale) {
        if (radiusScale == RADIUS_PILL) return CORNER_PILL;
        float r = Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, radiusScale));
        return Math.round((r - MIN_RADIUS) / (MAX_RADIUS - MIN_RADIUS) * 100f);
    }

    /** 滑块百分比 → 描边 dp。0% → 0(无描边)，100% → 4dp */
    public static float pctToStroke(int pct) {
        float p = Math.max(0f, Math.min(100f, pct)) / 100f;
        return MIN_STROKE + (MAX_STROKE - MIN_STROKE) * p;
    }

    /** 描边 dp → 滑块百分比（回显用） */
    public static int strokeToPct(float strokeDp) {
        float s = Math.max(MIN_STROKE, Math.min(MAX_STROKE, strokeDp));
        return Math.round((s - MIN_STROKE) / (MAX_STROKE - MIN_STROKE) * 100f);
    }

    /**
     * 由旧档位下标反解出连续值二元组（迁移用）。
     *
     * @return int[2] = {圆角%, 描边%}；胶囊档映射为圆角 100
     */
    public static int[] decomposePreset(int shapeIndex) {
        ThemeShape s = presetOf(shapeIndex);
        return new int[]{
                radiusToPct(s.radiusScale),
                strokeToPct(s.strokeDp)
        };
    }

    /* ================= 预设（仅迁移 / 随机 / 基准用） ================= */

    /** 按旧档位下标取预设，顺序同 ThemeStore.SHAPE_NAMES */
    public static ThemeShape presetOf(int i) {
        switch (Math.max(0, Math.min(4, i))) {
            case 0:
                return classic();
            case 1:
                return manga();
            case 2:
                return flat();
            case 3:
                return pill();
            default:
                return soft();
        }
    }

    /** 经典：中等圆角、细描边 */
    public static ThemeShape classic() {
        return new ThemeShape(1.0f, 1f);
    }

    /** 漫画：直角、粗描边 */
    public static ThemeShape manga() {
        return new ThemeShape(0.0f, 2.5f);
    }

    /** 扁平：直角、无描边 */
    public static ThemeShape flat() {
        return new ThemeShape(0.0f, 0f);
    }

    /** 胶囊：圆角端点、无描边（★v7 不再是独立开关，只是圆角=100 的别名） */
    public static ThemeShape pill() {
        return new ThemeShape(RADIUS_PILL, 0f);
    }

    /** 微圆：小圆角、细描边 */
    public static ThemeShape soft() {
        return new ThemeShape(0.5f, 1f);
    }
}
