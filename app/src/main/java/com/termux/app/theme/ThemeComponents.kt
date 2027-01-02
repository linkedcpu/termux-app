package com.termux.app.theme

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/* ═══════════════════════════════════════════
   全局边框扩展
   ═══════════════════════════════════════════ */

fun Modifier.globalBorder(width: Float, color: Color, radius: Int): Modifier {
    return if (width <= 0f) this else this.border(width.dp, color, RoundedCornerShape(radius.dp))
}

/* ═══════════════════════════════════════════
   间距常量
   ═══════════════════════════════════════════ */

object ThemeSpacings {
    val pageHorizontal = 12.dp
    val pageTop = 12.dp
    val pageBottom = 16.dp
    val sectionGap = 10.dp
    val itemGap = 2.dp
    val cardInner = 10.dp
    val itemHeight = 32.dp
    val itemInnerH = 6.dp
    val tabBarPadH = 4.dp
    val tabBarPadV = 4.dp
    val tabInnerV = 5.dp
    val tabInnerH = 2.dp
}

/* ═══════════════════════════════════════════
   全局 Card 组合
   ═══════════════════════════════════════════ */

@Composable
fun GlobalCard(
    prefs: ThemePrefs,
    onSurface: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.globalBorder(prefs.borderWidth, onSurface.copy(alpha = 0.12f), prefs.cornerRadius),
        shape = RoundedCornerShape(prefs.cornerRadius.dp),
        color = containerColor
    ) {
        content()
    }
}

/* ═══════════════════════════════════════════
   全局动效扩展
   ═══════════════════════════════════════════ */

fun getMotionEnterTransition(style: String): EnterTransition {
    return when (style) {
        "弹入" -> scaleIn(animationSpec = spring(dampingRatio = 0.4f, stiffness = 300f), initialScale = 0.85f) + fadeIn()
        "滑入" -> slideInHorizontally(animationSpec = tween(350)) { it / 3 } + fadeIn()
        "淡入" -> fadeIn(animationSpec = tween(400))
        "缩放" -> scaleIn(animationSpec = tween(350, easing = FastOutSlowInEasing), initialScale = 0.92f) + fadeIn()
        else -> fadeIn(animationSpec = tween(250))
    }
}

fun getMotionExitTransition(style: String): ExitTransition {
    return when (style) {
        "弹入" -> scaleOut(animationSpec = tween(200), targetScale = 0.95f) + fadeOut()
        "滑入" -> slideOutHorizontally(animationSpec = tween(250)) { it / 3 } + fadeOut()
        "淡入" -> fadeOut(animationSpec = tween(250))
        "缩放" -> scaleOut(animationSpec = tween(250), targetScale = 0.95f) + fadeOut()
        else -> fadeOut(animationSpec = tween(200))
    }
}
