package com.termux.app.terminal.theme;

import android.view.MotionEvent;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Set;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;

/**
 * 终端主题动效：不可变预设 + 一个幅度标量（0~100）。
 *
 * <p>★★ v9 幅度实时生效：listener 不再把 motion 快照拷进闭包，而是在每次
 * press/release 时通过 {@link #liveSource()} 问活源要「当前幅度」。
 * 这解决了"拖滑块没反应"的根因 —— attach 抓的是旧 Theme 的 motion 实例，
 * 滑块只改 Store 待应用值，两者不是同一个对象。
 *
 * <p>链路：滑块 → ThemeStore.setMotionPct → ThemeMotion.setLiveAmplitude
 * （活源 + 已 attach 的 View 全部实时刷新）→ 下次按压立刻按新幅度执行。
 *
 * <p>幅度语义（绝对值）：滑块百分比直接决定位移量级。摇摆 0%=0° 100%=90°。
 * 正向（旋转/位移）与负向（缩放/变淡）分量程，避免缩放翻转。
 */
public final class ThemeMotion {

    public static final int NONE = 0;
    public static final int SCALE = 1;
    public static final int JELLY = 2;
    public static final int STRETCH = 3;
    public static final int ROTATE = 4;
    public static final int BOUNCE = 5;
    public static final int SPIN = 6;
    public static final int ALPHA = 7;

    static final int[] EFFECTS = {NONE, SCALE, JELLY, STRETCH, ROTATE, BOUNCE, SPIN, ALPHA};

    /* ===== 幅度量程常量：唯一可调旋钮 ===== */
    /** 正向位移满量程（°/dp/果冻比） */
    static final float SWAY_MAX = 90f;
    /** 负向位移满量程（缩小/下沉/变淡） */
    static final float SWAY_NEG_MAX = 0.20f;
    static final float DUR_MIN_K = 0.60f;
    static final float DUR_MAX_K = 1.55f;
    /** 低于此幅度视为"静默"：跳过 overshoot 回弹，直接归位 */
    static final float SILENT_EPS = 0.01f;

    public int effect = SCALE;
    public float pressedScale = 0.92f;
    public float pressedAlpha = 0.6f;
    /** 摇摆满量程角度（预设性格，默认 45°）；实际位移由幅度决定 */
    public float rotateDeg = 45f;
    /** 弹跳满量程 dp（预设性格，默认 5dp） */
    public float bounceDip = 5f;
    public float stretchXDip = 0f;
    public float stretchYDip = 0f;
    public int pressDurationMs = 150;
    public int releaseDurationMs = 220;
    public boolean animateThemeSwitch = true;
    public int themeSwitchDurationMs = 220;
    /** 幅度 0~100，唯一的用户可调量 */
    public int amplitudePct = 50;

    /* ===== 插值器复用 ===== */
    static final Interpolator ACCEL_DECEL = new AccelerateDecelerateInterpolator();
    static final Interpolator OVERSHOOT = new OvershootInterpolator(1.4f);
    static final Interpolator OVERSHOOT_SOFT = new OvershootInterpolator(0.8f);

    /* ===== ★ 活源：幅度实时生效的关键 ===== */
    private static volatile ThemeMotion sLive;
    /** 已 attach 的 View，幅度变化时批量同步（弱引用避免泄漏） */
    private static final Set<View> sBound =
            Collections.newSetFromMap(new WeakHashMap<View, Boolean>());
    /** View -> 该按钮实时幅度(0~100)。IdentityHashMap 按对象同一性判定，不依赖 View.equals。 */
    private static final Map<View, Integer> sAmp =
            Collections.synchronizedMap(new IdentityHashMap<View, Integer>());
    /** ★活源幅度：唯一权威值。滑块只写这里，执行层只读这里，快照不再参与 */
    private static volatile int sLivePct = 50;
    /** 传给 motionAt 表示“不改活源幅度” */
    public static final int LIVE = -1;

    public ThemeMotion() { }

    public ThemeMotion(int effect, float pressedScale, float pressedAlpha,
                       float rotateDeg, float bounceDip,
                       float stretchXDip, float stretchYDip,
                       int pressDurationMs, int releaseDurationMs) {
        this.effect = effect;
        this.pressedScale = pressedScale;
        this.pressedAlpha = pressedAlpha;
        this.rotateDeg = rotateDeg;
        this.bounceDip = bounceDip;
        this.stretchXDip = stretchXDip;
        this.stretchYDip = stretchYDip;
        this.pressDurationMs = pressDurationMs;
        this.releaseDurationMs = releaseDurationMs;
    }

    public ThemeMotion(int effect, float pressedScale, float pressedAlpha,
                       float rotateDeg, float bounceDip,
                       int pressDurationMs, int releaseDurationMs) {
        this(effect, pressedScale, pressedAlpha, rotateDeg, bounceDip,
                0f, 0f, pressDurationMs, releaseDurationMs);
    }

    /* ============ ★ 活源管理 ============ */

    /** 主题应用后调用：把当前 motion 设为活源，并把幅度刷到已绑定的 View 上 */
    public static synchronized void setLive(ThemeMotion m) {
        sLive = m;
        if (m == null) return;
        int pct = clampPctInt(m.amplitudePct);
        for (View v : sBound) {
            if (v != null && v.isAttachedToWindow()) {
                sAmp.put(v, pct);
            }
        }
    }

    /** 滑块拖动时调用：只改幅度，不动预设。已绑定 View 立即拿到新值 */
    public static synchronized void setLiveAmplitude(int pct) {
        int p = clampPctInt(pct);
        sLivePct = p;   // ★先落权威值，再刷已绑定View
        if (sLive == null) sLive = standard();
        sLive.amplitudePct = p;
        for (View v : sBound) {
            if (v != null && v.isAttachedToWindow()) {
                sAmp.put(v, p);
            }
        }
    }

    /**
     * 切换预设并指定幅度：更新活源的 effect 类型，同时把新预设的位移特性
     * 刷到所有已绑定 View（否则旧 View 闭包里的 effect 不跟手，要重新 attach 才生效）。
     * 只改类型字段，幅度仍以每 View 的 sAmp 为准。
     */
    public static synchronized void setLive(ThemeMotion preset, int pct) {
        if (preset != null) {
            if (sLive == null) {
                sLive = preset;
            } else {
                sLive.effect = preset.effect;
                sLive.pressedScale = preset.pressedScale;
                sLive.stretchXDip = preset.stretchXDip;
                sLive.stretchYDip = preset.stretchYDip;
                sLive.rotateDeg = preset.rotateDeg;
                sLive.bounceDip = preset.bounceDip;
                sLive.pressedAlpha = preset.pressedAlpha;
                sLive.pressDurationMs = preset.pressDurationMs;
                sLive.releaseDurationMs = preset.releaseDurationMs;
            }
        }
        setLiveAmplitude(pct);
    }

    /** listener 每次按压时问它要「当前该用的 motion」 */
    public static ThemeMotion liveSource() {
        ThemeMotion l = sLive;
        return l != null ? l : standard();
    }

    /** 取某个 View 的实时幅度（优先 View 上的 tag，回落活源） */
    static int ampOf(View v, ThemeMotion fallback) {
        // ★活源优先：滑块只写 sLivePct，这里是唯一读取口。
        // 不再优先读 sAmp（attach 时会被快照幅度污染，导致滑块值被冲回 50）。
        if (sLivePct >= 0) return clampPctInt(sLivePct);
        ThemeMotion l = sLive;
        if (l != null) return clampPctInt(l.amplitudePct);
        if (v != null) {
            Integer tag = sAmp.get(v);
            if (tag instanceof Integer) return clampPctInt((Integer) tag);
        }
        return fallback != null ? clampPctInt(fallback.amplitudePct) : 50;
    }

    static int clampPctInt(int p) { return p < 0 ? 0 : (p > 100 ? 100 : p); }

    /* ============ 预设工厂 ============ */

    public static ThemeMotion none() {
        return new ThemeMotion(NONE, 1f, 1f, 0f, 0f, 0, 0);
    }

    public static ThemeMotion standard() {
        return new ThemeMotion(SCALE, 0.92f, 0.6f, 45f, 5f, 150, 220);
    }

    /** 轻快反馈 = 标准缩放（时长更短）。原 snappy 预设已并入 SCALE 效果族。 */
    public static ThemeMotion snappy() {
        return new ThemeMotion(SCALE, 0.94f, 0.65f, 30f, 3f, 90, 130);
    }

    /** 弹跳的轻版，位移更小回弹更快 */
    public static ThemeMotion bounceAlt() {
        return new ThemeMotion(BOUNCE, 1f, 1f, 20f, 3f, 110, 170);
    }

    public static ThemeMotion jelly() {
        return new ThemeMotion(JELLY, 0.94f, 1f, 20f, 4f, 160, 240);
    }

    public static ThemeMotion stretch() {
        return new ThemeMotion(STRETCH, 1f, 1f, 0f, 0f, 6f, -2f, 140, 200);
    }

    public static ThemeMotion rotate() {
        return new ThemeMotion(ROTATE, 1f, 1f, 45f, 0f, 140, 200);
    }

    public static ThemeMotion bounce() {
        return new ThemeMotion(BOUNCE, 1f, 1f, 0f, 5f, 150, 230);
    }

    public static ThemeMotion spin() {
        return new ThemeMotion(SPIN, 1f, 1f, 180f, 0f, 160, 260);
    }

    public static ThemeMotion alphaOnly() {
        return new ThemeMotion(ALPHA, 1f, 0.55f, 0f, 0f, 120, 180);
    }

    public static ThemeMotion at(int index) {
        int i = index;
        if (i < 0 || i >= EFFECTS.length) i = 0;
        switch (EFFECTS[i]) {
            case SCALE:   return standard();
            case JELLY:   return jelly();
            case STRETCH: return stretch();
            case ROTATE:  return rotate();
            case BOUNCE:  return bounce();
            case SPIN:    return spin();
            case ALPHA:   return alphaOnly();
            default:      return none();
        }
    }

    public static int indexOf(int effect) {
        for (int i = 0; i < EFFECTS.length; i++) if (EFFECTS[i] == effect) return i;
        return 0;
    }

    /* ========================================================= */
    /* ★★ 统一幅度接口：Magnitude 是 press/release 唯一数据源    */
    /* ========================================================= */

    /**
     * 幅度快照：一次算清，press/release 只读字段，不再回调换算方法。
     *
     * @param pct 本次按压实际的幅度（0~100），由 {@link #ampOf} 实时取得
     */
    public Magnitude magnitude(int pct) {
        float raw = clampPct(pct) / 100f;
        // 1~100% 映射到 0.12~1.00，避免低幅度段看不出差别
        float k = raw <= 0.005f ? 0f : (0.12f + 0.88f * raw);
        boolean silent = k <= 0.005f;   // 仅 0% 真静默，其余均有可见反馈

        float pos = k * SWAY_MAX;          // 正向 0 → 90
        float neg = k * SWAY_NEG_MAX;      // 负向 0 → 0.20

        float rotate = 0f, bounce = 0f, sx = 0f, sy = 0f;
        float scaleX = 1f, scaleY = 1f, alpha = 1f;

        switch (effect) {
            case SCALE:
                scaleX = scaleY = 1f - neg;
                break;
            case JELLY:
                scaleX = 1f + neg * 0.6f;
                scaleY = 1f - neg;
                break;
            case STRETCH:
                sx = pos;
                sy = -neg * 20f;
                break;
            case ROTATE:
            case SPIN:
                rotate = pos;
                break;
            case BOUNCE:
                bounce = pos;
                break;
            case ALPHA:
                alpha = 1f - (k * 0.95f);
                break;
            default:
                break;
        }
        return new Magnitude(k, silent, rotate, bounce, sx, sy, scaleX, scaleY, alpha,
                ampDuration(pressDurationMs, pct), ampDuration(releaseDurationMs, pct));
    }

    /** 便捷重载：用本实例自己的 amplitudePct */
    public Magnitude magnitude() {
        return magnitude(amplitudePct);
    }

    public static final class Magnitude {
        /** 归一化幅度 0~1 */
        public final float k;
        /** 是否静默（幅度≈0，跳过回弹） */
        public final boolean silent;
        public final float rotate;
        public final float bounce;
        public final float stretchX;
        public final float stretchY;
        public final float scaleX;
        public final float scaleY;
        public final float alpha;
        public final long pressDur;
        public final long releaseDur;

        Magnitude(float k, boolean silent,
                  float rotate, float bounce, float stretchX, float stretchY,
                  float scaleX, float scaleY, float alpha,
                  long pressDur, long releaseDur) {
            this.k = k;
            this.silent = silent;
            this.rotate = rotate;
            this.bounce = bounce;
            this.stretchX = stretchX;
            this.stretchY = stretchY;
            this.scaleX = scaleX;
            this.scaleY = scaleY;
            this.alpha = alpha;
            this.pressDur = pressDur;
            this.releaseDur = releaseDur;
        }
    }

    /** 兼容保留：需要"相对预设倍数"语义的外部调用方仍可用 */
    public float amp() {
        float f = clampPct(amplitudePct) / 100f;
        if (f <= 0.5f) return 0.22f + (1.20f - 0.22f) * (f / 0.5f);
        return 1.20f + (2.60f - 1.20f) * ((f - 0.5f) / 0.5f);
    }

    /** @deprecated 请用 {@link #magnitude()} */
    @Deprecated
    public float toward(float neutral, float target) {
        float pct = clampPct(amplitudePct);
        if (target == 0f || pct <= 0f) return neutral;
        return target > 0f ? neutral + pct * SWAY_MAX / 100f
                           : neutral - pct * SWAY_NEG_MAX / 100f;
    }

    public long ampDuration(long base) {
        return ampDuration(base, amplitudePct);
    }

    public long ampDuration(long base, int pct) {
        if (base <= 0) return 0;
        float k = DUR_MIN_K + (DUR_MAX_K - DUR_MIN_K) * (clampPct(pct) / 100f);
        return Math.max(40L, Math.round(base * k));
    }

    static float clampPct(float p) { return p < 0f ? 0f : (p > 100f ? 100f : p); }

    /* ============ 绑定（调用方契约，签名不可改） ============ */

    public static void attach(View v, Theme t) {
        if (v == null) return;
        if (t == null) { reset(v); return; }
        attach(v, t.motion());
    }

    public static void attach(final View v, final ThemeMotion m) {
        if (v == null) return;
        if (m != null && m.effect == NONE) { reset(v); return; }
        // 登记到绑定表，幅度变化时可批量刷新
        sBound.add(v);
        // ★不再用快照幅度覆盖活源，否则每次 attach 都会把滑块值冲回 50
        if (m != null && sLivePct < 0) sAmp.put(v, clampPctInt(m.amplitudePct));
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                if (view == null || !view.isEnabled()) return false;
                int action = e.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    press(view, resolve(view, m));
                    return false;
                } else if (action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_CANCEL
                        || action == MotionEvent.ACTION_OUTSIDE) {
                    release(view, resolve(view, m));
                    return false;
                }
                return false;
            }
        });
    }

    /**
     * ★★ 可点击格子专用：只做「几何不变」的按压反馈（仅透明度变化），
     * 绝不缩放/位移/旋转，因此按下时点击落点不会漂移，onClick 不会丢。
     *
     * <p>背景：{@link #attach(View, ThemeMotion)} 的 SCALE/JELLY 会在 ACTION_DOWN
     * 时把 View 缩到 0.8~0.92，Android 缩放围绕中心点，可点击区域随之收缩——
     * 手指按在格子边缘时，缩小后触点可能滑出边界，抬手被判为“不在 View 内”，
     * onClick 不触发，表现为“要点好几下才选中”。STRETCH/BOUNCE/ROTATE 的位移
     * 与 overshoot 回弹同样会让触点漂移。网格格子需要即时、可靠的选中，
     * 故用本方法替代 attach：观感仍在（按压变淡），但几何恒定、点击必达。
     *
     * <p>onTouch 全程 return false，不拦截事件，onClick/onLongClick 照常工作。
     */
    public static void attachClickSafe(final View v) {
        if (v == null) return;
        sBound.add(v);
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                if (view == null || !view.isEnabled()) return false;
                int action = e.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    // 只变淡，不动 scale/translation/rotation
                    view.animate().cancel();
                    view.setScaleX(1f); view.setScaleY(1f);
                    view.setTranslationX(0f); view.setTranslationY(0f);
                    view.setRotation(0f);
                    view.animate().setInterpolator(ACCEL_DECEL)
                            .setDuration(90).alpha(0.55f).start();
                    return false;
                } else if (action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_CANCEL
                        || action == MotionEvent.ACTION_OUTSIDE) {
                    view.animate().cancel();
                    view.animate().setInterpolator(ACCEL_DECEL)
                            .setDuration(130).alpha(1f).start();
                    return false;
                }
                return false;
            }
        });
    }

    /**
     * ★ 解析本次按压真正该用的 motion：
     * 以活源为基准（effect 等预设字段跟主题走），幅度取 View tag / 活源实时值。
     * 这样滑块改幅度无需重新 attach 立刻生效。
     */
    static ThemeMotion resolve(View v, ThemeMotion bound) {
        ThemeMotion base = liveSource();
        if (base == bound || bound == null) {
            int p = ampOf(v, base);
            if (base.amplitudePct == p) return base;
            ThemeMotion copy = copyOf(base);
            copy.amplitudePct = p;
            return copy;
        }
        // 绑定的是另一个预设（如预览按钮指定某一档）：保留它的 effect，幅度仍取实时
        ThemeMotion copy = copyOf(bound);
        copy.amplitudePct = ampOf(v, bound);
        return copy;
    }

    static ThemeMotion copyOf(ThemeMotion s) {
        ThemeMotion d = new ThemeMotion();
        d.effect = s.effect;
        d.pressedScale = s.pressedScale;
        d.pressedAlpha = s.pressedAlpha;
        d.rotateDeg = s.rotateDeg;
        d.bounceDip = s.bounceDip;
        d.stretchXDip = s.stretchXDip;
        d.stretchYDip = s.stretchYDip;
        d.pressDurationMs = s.pressDurationMs;
        d.releaseDurationMs = s.releaseDurationMs;
        d.animateThemeSwitch = s.animateThemeSwitch;
        d.themeSwitchDurationMs = s.themeSwitchDurationMs;
        d.amplitudePct = s.amplitudePct;
        return d;
    }

    /** 兼容旧调用：仅包裹按下/松开，不接管触摸 */
    public static void wrap(final View v, final ThemeMotion m,
                            final Runnable onClick, final Runnable onLongClick) {
        attach(v, m);
        if (onClick != null) v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { onClick.run(); }
        });
        if (onLongClick != null) v.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View view) { onLongClick.run(); return true; }
        });
    }

    /** 复位所有被动效改过的属性。快速连点/列表复用时必须调用 */
    public static void reset(View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.setAlpha(1f);
        v.setTranslationX(0f);
        v.setTranslationY(0f);
        v.setRotation(0f);
    }

    /* ============ 执行：只读 Magnitude，不做任何换算 ============ */

    public static void press(View v, ThemeMotion m) {
        if (v == null || m == null) return;
        Magnitude g = m.magnitude(ampOf(v, m));
        if (g.silent) { reset(v); return; }
        android.view.ViewPropertyAnimator a = v.animate();
        a.setInterpolator(ACCEL_DECEL).setDuration(g.pressDur);
        switch (m.effect) {
            case SCALE:
            case JELLY:
                a.scaleX(g.scaleX).scaleY(g.scaleY);
                break;
            case STRETCH:
                a.translationX(dp(v, g.stretchX)).translationY(dp(v, g.stretchY));
                break;
            case ROTATE:
                a.rotation(g.rotate);
                break;
            case SPIN:
                a.rotationBy(g.rotate);
                break;
            case BOUNCE:
                a.translationY(-dp(v, g.bounce));
                break;
            case ALPHA:
                a.alpha(g.alpha);
                break;
            default:
                reset(v);
                return;
        }
        a.start();
    }

    /**
     * ★试播：自动播放一次「按下→回弹」，无需手指按住。
     * 用于设置页拖动幅度滑块后即时验证效果——按住式交互很难看清瞬态位移。
     *
     * @param v   目标 View（通常会先 {@link #reset} 再播，避免叠加）
     * @param m   动效配置
     * @param pct 本次试播使用的幅度（0~100），覆盖 View 绑定值
     */
    public static void playDemo(View v, ThemeMotion m, int pct) {
        if (v == null || m == null) return;
        reset(v);
        int saved = ampOf(v, m);
        sAmp.put(v, clampPctInt(pct));
        try {
            final ThemeMotion copy = resolve(v, m);
            press(v, copy);
            v.postDelayed(new Runnable() {
                @Override public void run() { release(v, copy); }
            }, Math.max(60L, copy.magnitude(pct).pressDur));
        } catch (RuntimeException ignore) {
            reset(v);
        }
        sAmp.put(v, saved);
    }

    public static void release(View v, ThemeMotion m) {
        if (v == null || m == null) return;
        Magnitude g = m.magnitude(ampOf(v, m));
        if (g.silent) { reset(v); return; }
        android.view.ViewPropertyAnimator a = v.animate();
        a.setDuration(g.releaseDur);
        switch (m.effect) {
            case SCALE:
            case JELLY:
                a.setInterpolator(OVERSHOOT).scaleX(1f).scaleY(1f);
                break;
            case STRETCH:
                a.setInterpolator(OVERSHOOT).translationX(0f).translationY(0f);
                break;
            case ROTATE:
                // 幅度 0 已在 silent 分支拦掉，此处必然有位移，故保留弹性归位
                a.setInterpolator(OVERSHOOT).rotation(0f);
                break;
            case SPIN:
                a.setInterpolator(ACCEL_DECEL).rotationBy(g.rotate).withEndAction(new Runnable() {
                    @Override public void run() { reset(v); }
                });
                break;
            case BOUNCE:
                a.setInterpolator(OVERSHOOT_SOFT).translationY(0f);
                break;
            case ALPHA:
                a.setInterpolator(ACCEL_DECEL).alpha(1f);
                break;
            default:
                reset(v);
                return;
        }
        a.start();
    }

    static float dp(View v, float dp) {
        if (dp == 0f || v == null) return 0f;
        return dp * v.getResources().getDisplayMetrics().density;
    }
}
