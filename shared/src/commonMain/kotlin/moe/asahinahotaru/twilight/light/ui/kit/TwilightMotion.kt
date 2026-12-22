/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.kit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import moe.asahinahotaru.twilight.light.ui.theme.LocalReduceMotion

/**
 * Animates a [Color] using Material 3 Expressive [MaterialTheme.motionScheme] effects specs.
 * Automatically snaps when `reduceMotion` is active because `TwilightTheme` injects `InstantMotionScheme`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun animateTwilightColorAsState(
    targetValue: Color,
    fast: Boolean = true,
    slow: Boolean = false,
    label: String = "twilightColor",
): State<Color> = animateColorAsState(
    targetValue = targetValue,
    animationSpec = when {
        slow -> MaterialTheme.motionScheme.slowEffectsSpec()
        fast -> MaterialTheme.motionScheme.fastEffectsSpec()
        else -> MaterialTheme.motionScheme.defaultEffectsSpec()
    },
    label = label,
)

/**
 * Animates a [Dp] using Material 3 Expressive [MaterialTheme.motionScheme] spatial specs.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun animateTwilightDpAsState(
    targetValue: Dp,
    fast: Boolean = true,
    label: String = "twilightDp",
): State<Dp> = animateDpAsState(
    targetValue = targetValue,
    animationSpec = if (fast) {
        MaterialTheme.motionScheme.fastSpatialSpec()
    } else {
        MaterialTheme.motionScheme.defaultSpatialSpec()
    },
    label = label,
)

/**
 * Animates a [Float] using Material 3 Expressive [MaterialTheme.motionScheme] spatial specs.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun animateTwilightFloatAsState(
    targetValue: Float,
    fast: Boolean = true,
    label: String = "twilightFloat",
): State<Float> = animateFloatAsState(
    targetValue = targetValue,
    animationSpec = if (fast) {
        MaterialTheme.motionScheme.fastSpatialSpec()
    } else {
        MaterialTheme.motionScheme.defaultSpatialSpec()
    },
    label = label,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun twilightFadeEnter(fast: Boolean = true): EnterTransition =
    if (LocalReduceMotion.current) {
        EnterTransition.None
    } else {
        fadeIn(
            animationSpec = if (fast) {
                MaterialTheme.motionScheme.fastEffectsSpec()
            } else {
                MaterialTheme.motionScheme.defaultEffectsSpec()
            },
        )
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun twilightFadeExit(fast: Boolean = true): ExitTransition =
    if (LocalReduceMotion.current) {
        ExitTransition.None
    } else {
        fadeOut(
            animationSpec = if (fast) {
                MaterialTheme.motionScheme.fastEffectsSpec()
            } else {
                MaterialTheme.motionScheme.defaultEffectsSpec()
            },
        )
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun twilightExpandEnter(fast: Boolean = false): EnterTransition =
    if (LocalReduceMotion.current) {
        EnterTransition.None
    } else {
        val spatialSpec = if (fast) {
            MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()
        } else {
            MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
        }
        expandVertically(animationSpec = spatialSpec) + twilightFadeEnter(fast = fast)
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun twilightShrinkExit(fast: Boolean = false): ExitTransition =
    if (LocalReduceMotion.current) {
        ExitTransition.None
    } else {
        val spatialSpec = if (fast) {
            MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()
        } else {
            MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
        }
        shrinkVertically(animationSpec = spatialSpec) + twilightFadeExit(fast = fast)
    }

/**
 * Reduce-motion-aware [AnimatedVisibility] wired to [MaterialTheme.motionScheme].
 */
@Composable
fun TwilightAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    expandVertically: Boolean = false,
    fast: Boolean = false,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    val enter = if (expandVertically) twilightExpandEnter(fast = fast) else twilightFadeEnter(fast = fast)
    val exit = if (expandVertically) twilightShrinkExit(fast = fast) else twilightFadeExit(fast = fast)
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
        content = content,
    )
}

/**
 * Dynamic rounded shape driven by [animateTwilightDpAsState] for morphing squircle controls
 * (e.g. ServerRail icons and stacked dock cards).
 */
fun twilightMorphingShape(
    topStart: Dp,
    topEnd: Dp = topStart,
    bottomEnd: Dp = topStart,
    bottomStart: Dp = topStart,
): Shape = RoundedCornerShape(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart,
)

/**
 * Material 3 Expressive Modal Side Sheet container shape:
 * rounded `28.dp` start corners flush against the trailing viewport edge.
 */
fun twilightSideSheetShape(): Shape = RoundedCornerShape(
    topStart = 28.dp,
    bottomStart = 28.dp,
    topEnd = 0.dp,
    bottomEnd = 0.dp,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun twilightSlideInFromEnd(): EnterTransition =
    if (LocalReduceMotion.current) {
        EnterTransition.None
    } else {
        val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        slideInHorizontally(animationSpec = spatialSpec) { fullWidth -> fullWidth } +
            twilightFadeEnter(fast = true)
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun twilightSlideOutToEnd(): ExitTransition =
    if (LocalReduceMotion.current) {
        ExitTransition.None
    } else {
        val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
        slideOutHorizontally(animationSpec = spatialSpec) { fullWidth -> fullWidth } +
            twilightFadeExit(fast = true)
    }
