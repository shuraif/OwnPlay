package com.ei.ownplayer.feature.library.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import com.ei.ownplayer.data.settings.LibraryViewMode

private const val FADE_IN_MS = 200
private const val FADE_OUT_MS = 120

/**
 * The scopes a list row or a grid cell needs to take part in the switch animation. Both are `null` outside a
 * [ViewModeTransition] (previews, tests), and then [sharedInViewSwitch] does nothing.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
internal class ViewSwitchScope(val shared: SharedTransitionScope, val content: AnimatedContentScope)

internal val LocalViewSwitchScope = compositionLocalOf<ViewSwitchScope?> { null }

private data class ViewModeTransitionTarget<T>(val viewMode: LibraryViewMode, val transitionKey: T)

/**
 * Makes this element glide and resize from where it is in the list to where it is in the grid (or back) when the view
 * mode switches, as long as the row and the cell give it the same [key]. Everything not marked this way cross-fades.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.sharedInViewSwitch(key: Any): Modifier {
    val scope = LocalViewSwitchScope.current ?: return this
    return with(scope.shared) {
        this@sharedInViewSwitch.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = scope.content,
            boundsTransform = { _, _ -> spring(dampingRatio = 0.85f, stiffness = 380f) },
            enter = fadeIn(tween(FADE_IN_MS)),
            exit = fadeOut(tween(FADE_OUT_MS)),
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(),
        )
    }
}

/**
 * Switches between the list and the grid when [viewMode] changes. The overload with [transitionKey] also animates
 * changes to another part of the presented mode (such as Flat/Tree hierarchy). Elements marked with
 * [sharedInViewSwitch] (a folder's icon, a video's thumbnail and each one's title) move and resize between states.
 * The rest of each row or cell fades. When [transitionKey] changes, unmatched folders also slide and fade as the
 * browser switches between different hierarchies.
 *
 * Like every Compose animation it follows the system animation scale, so it is skipped when animations are off.
 * Scroll position is not carried between the two layouts.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ViewModeTransition(
    viewMode: LibraryViewMode,
    modifier: Modifier = Modifier,
    content: @Composable (LibraryViewMode) -> Unit,
) {
    ViewModeTransition(viewMode, modifier, viewMode) { mode, _ -> content(mode) }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun <T> ViewModeTransition(
    viewMode: LibraryViewMode,
    modifier: Modifier = Modifier,
    transitionKey: T,
    content: @Composable (LibraryViewMode, T) -> Unit,
) {
    SharedTransitionLayout(modifier) {
        AnimatedContent(
            targetState = ViewModeTransitionTarget(viewMode, transitionKey),
            transitionSpec = {
                if (initialState.transitionKey != targetState.transitionKey) {
                    (fadeIn(tween(FADE_IN_MS)) +
                        slideInVertically(tween(FADE_IN_MS)) { height -> height / 12 })
                        .togetherWith(
                            fadeOut(tween(FADE_OUT_MS)) +
                                slideOutVertically(tween(FADE_OUT_MS)) { height -> -height / 12 },
                        )
                } else {
                    fadeIn(tween(FADE_IN_MS)).togetherWith(fadeOut(tween(FADE_OUT_MS)))
                }
            },
            label = "viewMode",
        ) { target ->
            androidx.compose.runtime.CompositionLocalProvider(
                LocalViewSwitchScope provides ViewSwitchScope(this@SharedTransitionLayout, this),
            ) { content(target.viewMode, target.transitionKey) }
        }
    }
}
