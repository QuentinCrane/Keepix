package com.futureape.kanleme.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import com.futureape.kanleme.ui.components.MorphMotion

/**
 * Stable entry mapping for external shortcuts and the primary navigation shell.
 *
 * The shortcut target is an intent-level value; callers must use a real route
 * returned here instead of inventing an intermediate start destination.
 */
object NavigationContract {
    val primaryRoutes = listOf(
        Destinations.HOME,
        Destinations.VIDEO,
        Destinations.ME,
    )

    fun routeForShortcut(target: String?): String? = when (target) {
        "photo" -> Destinations.PHOTO
        "video" -> Destinations.VIDEO
        else -> null
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.primaryTabEnter(
    layoutDirection: LayoutDirection,
): EnterTransition? {
    val direction = primaryTabDirection(layoutDirection) ?: return null
    // The incoming page is above the retained source when navigating forward.
    return fadeIn(tween(MorphMotion.PageMillis, easing = FastOutSlowInEasing)) +
        slideInHorizontally(tween(MorphMotion.PageMillis, easing = FastOutSlowInEasing)) { width ->
            direction * width / 18
        }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.primaryTabPopExit(
    layoutDirection: LayoutDirection,
): ExitTransition? {
    val direction = primaryTabDirection(layoutDirection) ?: return null
    // A pop reverses the stack order. Fade and slide the top page off the revealed destination.
    return fadeOut(tween(MorphMotion.PageMillis, easing = FastOutSlowInEasing)) +
        slideOutHorizontally(tween(MorphMotion.PageMillis, easing = FastOutSlowInEasing)) { width ->
            -direction * width / 18
        }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.primaryTabDirection(
    layoutDirection: LayoutDirection,
): Int? {
    val routes = NavigationContract.primaryRoutes
    val source = routes.indexOf(initialState.destination.route)
    val target = routes.indexOf(targetState.destination.route)
    if (source < 0 || target < 0 || source == target) return null
    return if ((target > source) == (layoutDirection == LayoutDirection.Ltr)) 1 else -1
}

internal fun NavController.selectPrimaryDestination(route: String) {
    val previousRoute = currentDestination?.route
    if (previousRoute == route) return
    if (previousRoute == Destinations.VIDEO && popBackStack(route, inclusive = false)) return

    navigate(route) {
        popUpTo(Destinations.HOME) { saveState = previousRoute == Destinations.ME }
        launchSingleTop = true
        restoreState = route == Destinations.ME
    }
    // Older saved stacks can restore the video page above Profile.
    if (route == Destinations.ME && currentDestination?.route != route) {
        popBackStack(route, inclusive = false)
    }
}
