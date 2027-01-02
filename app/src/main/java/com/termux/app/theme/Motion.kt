package com.termux.app.theme

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.Composable

@OptIn(ExperimentalAnimationApi::class, ExperimentalAnimationSpecApi::class)
object AppMotion {

    const val DURATION_FAST = 150
    const val DURATION_NORMAL = 300
    const val DURATION_SLOW = 500

    val fadeInFast: EnterTransition
        @Composable get() = fadeIn(tween(DURATION_FAST))

    val fadeOutFast: ExitTransition
        @Composable get() = fadeOut(tween(DURATION_FAST))

    val slideUpIn: EnterTransition
        @Composable get() = slideInVertically(
            animationSpec = tween(DURATION_NORMAL, easing = EaseOutCubic),
            initialOffsetY = { it }
        ) + fadeIn(tween(DURATION_NORMAL))

    val slideDownOut: ExitTransition
        @Composable get() = slideOutVertically(
            animationSpec = tween(DURATION_NORMAL, easing = EaseInCubic),
            targetOffsetY = { it }
        ) + fadeOut(tween(DURATION_FAST))

    val slideRightIn: EnterTransition
        @Composable get() = slideInHorizontally(
            animationSpec = tween(DURATION_NORMAL, easing = EaseOutCubic),
            initialOffsetX = { -it }
        ) + fadeIn(tween(DURATION_NORMAL))

    val slideLeftOut: ExitTransition
        @Composable get() = slideOutHorizontally(
            animationSpec = tween(DURATION_NORMAL, easing = EaseInCubic),
            targetOffsetX = { it }
        ) + fadeOut(tween(DURATION_FAST))

    val scaleInSpring: EnterTransition
        @Composable get() = scaleIn(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            initialScale = 0.8f
        ) + fadeIn(tween(DURATION_FAST))

    val scaleOutFast: ExitTransition
        @Composable get() = scaleOut(tween(DURATION_FAST)) + fadeOut(tween(DURATION_FAST))

    val pageTransition: ContentTransform
        @Composable get() = slideInVertically(
            animationSpec = tween(DURATION_NORMAL, easing = EaseOutCubic),
            initialOffsetY = { it / 3 }
        ) + fadeIn(tween(DURATION_NORMAL)) togetherWith
            slideOutVertically(
                animationSpec = tween(DURATION_NORMAL, easing = EaseInCubic),
                targetOffsetY = { -it / 3 }
            ) + fadeOut(tween(DURATION_FAST))
}
