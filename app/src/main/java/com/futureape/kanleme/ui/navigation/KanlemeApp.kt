package com.futureape.kanleme.ui.navigation

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NamedNavArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.components.FloatingGlassRail
import com.futureape.kanleme.ui.components.PrimaryRailSpace
import com.futureape.kanleme.ui.components.windowUsesNavigationRail
import com.futureape.kanleme.ui.components.windowUsesTabletLayout
import com.futureape.kanleme.ui.components.FloatingGlassNav
import com.futureape.kanleme.ui.components.LiquidBackground
import com.futureape.kanleme.ui.components.LocalMorphRegistry
import com.futureape.kanleme.ui.components.LocalMorphOwner
import com.futureape.kanleme.ui.components.LocalMorphAnimationsEnabled
import com.futureape.kanleme.data.settings.PhotoCleanMode
import com.futureape.kanleme.ui.components.MorphRegistry
import com.futureape.kanleme.ui.components.MorphDestination
import com.futureape.kanleme.ui.components.MorphMotion
import com.futureape.kanleme.ui.screens.CleanHomeScreen
import com.futureape.kanleme.ui.screens.FavoritesScreen
import com.futureape.kanleme.ui.screens.MeScreen
import com.futureape.kanleme.ui.screens.AdvancedFeaturesScreen
import com.futureape.kanleme.ui.screens.AdvancedVideoScreen
import com.futureape.kanleme.ui.screens.RandomVideoFolderScreen
import com.futureape.kanleme.ui.screens.AdvancedPhotoScreen
import com.futureape.kanleme.ui.screens.AdvancedLicensesScreen
import com.futureape.kanleme.ui.screens.MediaPermissionGate
import com.futureape.kanleme.ui.screens.OnboardingScreen
import com.futureape.kanleme.ui.screens.PhotoHistoryScreen
import com.futureape.kanleme.ui.screens.PhotoCleanScreen
import com.futureape.kanleme.ui.screens.PhotoViewerScreen
import com.futureape.kanleme.ui.screens.SettingsScreen
import com.futureape.kanleme.ui.screens.SimilarPhotosScreen
import com.futureape.kanleme.ui.screens.TimelineScreen
import com.futureape.kanleme.ui.screens.TrashScreen
import com.futureape.kanleme.ui.screens.TodayInHistoryScreen
import com.futureape.kanleme.ui.screens.AnnualReportScreen
import com.futureape.kanleme.ui.screens.AchievementsScreen
import com.futureape.kanleme.ui.screens.VideoCleanScreen
import com.futureape.kanleme.ui.screens.VideoReelDockContentPadding
import com.futureape.kanleme.ui.i18n.asString
import com.futureape.kanleme.ui.i18n.uiText
import com.futureape.kanleme.ui.util.rememberHapticKit
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@Composable
fun KanlemeApp(
    initialShortcutTarget: String?,
    shortcutNonce: Long = 0L,
    viewModel: KanlemeViewModel = hiltViewModel(),
    onShortcutHandled: (Long) -> Unit = {},
) {
    val navController = rememberNavController()
    val morphRegistry = remember { MorphRegistry() }
    val message by viewModel.message.collectAsStateWithLifecycle()
    val pendingMediaAuthorization by viewModel.pendingMediaAuthorization.collectAsStateWithLifecycle()
    MediaAuthorizationEffect(viewModel, pendingMediaAuthorization)
    val messageText = message?.asString()
    var visibleMessage by remember { mutableStateOf<String?>(null) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val validatedCatalogAccessKey by viewModel.validatedCatalogAccessKey.collectAsStateWithLifecycle()
    val catalogRefreshing by viewModel.mediaLibraryRefreshing.collectAsStateWithLifecycle()
    val animationsEnabled = settings.photoCleanMode != PhotoCleanMode.PERFORMANCE
    val todayInHistoryPhotos by viewModel.todayInHistoryPhotos.collectAsStateWithLifecycle()
    val todayInHistoryVideos by viewModel.todayInHistoryVideos.collectAsStateWithLifecycle()
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination?.route ?: Destinations.HOME
    val activeEntryId = remember(navController) { mutableStateOf<String?>(null) }
    val layoutDirection = LocalLayoutDirection.current
    if (current in darkRoutes) {
        DarkSystemBars()
    }
    val navIndex = NavigationContract.primaryRoutes.indexOf(current)
    var lastNavIndex by remember { mutableIntStateOf(0) }
    SideEffect { if (navIndex >= 0) lastNavIndex = navIndex }
    val useSideRail = windowUsesNavigationRail()
    val tablet = windowUsesTabletLayout()
    val homeBottomPadding = if (useSideRail) 30.dp else 108.dp
    val haptic = rememberHapticKit(settings)
    fun openVideoCleaning() {
        viewModel.startVideoCleaningSession()
        navController.selectPrimaryDestination(Destinations.VIDEO)
    }
    val openTodayInHistory = {
        if (todayInHistoryPhotos.isNotEmpty() || todayInHistoryVideos.isNotEmpty()) {
            navController.navigate(Destinations.TODAY) { launchSingleTop = true }
        } else {
            viewModel.showMessage(uiText(R.string.message_today_history_empty))
        }
    }
    val transitionBackdrop = Color.Black
    val popMotion: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        val sourceIsPrimary = initialState.destination.route in NavigationContract.primaryRoutes
        if (!animationsEnabled) ExitTransition.None
        else primaryTabPopExit(layoutDirection) ?: when {
            !sourceIsPrimary && morphRegistry.hasOrigin(targetState.id, initialState.id) -> ExitTransition.None
            else -> fadeOut(tween(MorphMotion.PageMillis, easing = MorphMotion.Easing)) +
                slideOutVertically(tween(MorphMotion.PageMillis, easing = MorphMotion.Easing)) { it / 60 }
        }
    }

    DisposableEffect(navController, viewModel, morphRegistry) {
        var photoSessionOpen = false
        var videoSessionOpen = false
        val listener = NavController.OnDestinationChangedListener { controller, destination, _ ->
            // Publish visibility before the leaving session clears its live screen data.
            val entryId = controller.currentBackStackEntry?.id
            activeEntryId.value = entryId
            entryId?.let(morphRegistry::navigateTo)
            val photoStillOpen = destination.route == Destinations.PHOTO ||
                runCatching { controller.getBackStackEntry(Destinations.PHOTO) }.isSuccess
            if (photoSessionOpen && !photoStillOpen) {
                viewModel.resetPhotoSessionDateMode()
                viewModel.finishPhotoCleaningSession()
            }
            photoSessionOpen = photoStillOpen
            val videoNowOpen = destination.route == Destinations.VIDEO
            if (videoSessionOpen && !videoNowOpen) viewModel.finishVideoCleaningSession()
            videoSessionOpen = videoNowOpen
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    LaunchedEffect(messageText) {
        val text = messageText ?: return@LaunchedEffect
        visibleMessage = text
        delay(2100)
        if (visibleMessage == text) visibleMessage = null
        viewModel.clearMessage()
    }

    LiquidBackground(
        modifier = Modifier.fillMaxSize().background(transitionBackdrop),
        backgroundColor = transitionBackdrop,
    ) {
        if (!settings.onboardingShown) {
            OnboardingScreen(onFinish = { viewModel.markOnboardingShown() })
        } else {
            MediaPermissionGate(
                onPermissionReady = viewModel::onMediaAccessReady,
                validatedCatalogAccessKey = validatedCatalogAccessKey,
                catalogRefreshing = catalogRefreshing,
                onRetryCatalog = { viewModel.refreshLibrary() },
            ) {
            LaunchedEffect(initialShortcutTarget, shortcutNonce) {
                val route = NavigationContract.routeForShortcut(initialShortcutTarget)
                if (route != null) {
                    navController.currentBackStackEntryFlow.first()
                    viewModel.organizerScopesReady.first { it }
                    when (route) {
                        Destinations.PHOTO -> {
                            viewModel.startPhotoCleaningSession()
                            navController.navigate(route) { launchSingleTop = true }
                        }
                        Destinations.VIDEO -> openVideoCleaning()
                    }
                }
                if (initialShortcutTarget != null) onShortcutHandled(shortcutNonce)
            }
            LaunchedEffect(current) {
                if (current == Destinations.PHOTO || current == Destinations.VIDEO) {
                    viewModel.organizerScopesReady.first { it }
                    if (current == Destinations.PHOTO) viewModel.ensurePhotoCleaningSession()
                    else viewModel.startVideoCleaningSession()
                }
            }
            CompositionLocalProvider(LocalMorphRegistry provides morphRegistry, LocalMorphOwner provides (backStack?.id ?: "root"),
                LocalMorphAnimationsEnabled provides animationsEnabled) {
            Box(Modifier.fillMaxSize().background(transitionBackdrop)) {
            NavHost(
                navController = navController,
                startDestination = Destinations.HOME,
                modifier = Modifier.fillMaxSize()
                    .background(transitionBackdrop),
                enterTransition = {
                    val targetIsPrimary = targetState.destination.route in NavigationContract.primaryRoutes
                    if (!animationsEnabled) EnterTransition.None
                    else primaryTabEnter(layoutDirection) ?: when {
                        !targetIsPrimary && morphRegistry.hasOrigin(initialState.id, targetState.id) -> EnterTransition.None
                        else -> fadeIn(tween(MorphMotion.PageMillis, easing = MorphMotion.Easing)) +
                            slideInVertically(tween(MorphMotion.PageMillis, easing = MorphMotion.Easing)) {
                                it / 60
                            }
                    }
                },
                exitTransition = {
                    when {
                        !animationsEnabled -> ExitTransition.None
                        targetState.destination.route !in NavigationContract.primaryRoutes &&
                            morphRegistry.hasOrigin(initialState.id, targetState.id) -> MorphMotion.anchoredExit()
                        else -> ExitTransition.KeepUntilTransitionsFinished
                    }
                },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = popMotion,
                predictivePopEnterTransition = { _ -> EnterTransition.None },
                predictivePopExitTransition = { _ -> popMotion(this) },
            ) {
                morphComposable(Destinations.HOME, morphEnabled = false) { entry ->
                    CleanHomeScreen(
                        viewModel = viewModel,
                        contentPadding = PaddingValues(bottom = homeBottomPadding),
                        isActive = activeEntryId.value.let { it == null || it == entry.id },
                        onPhoto = {
                            viewModel.startPhotoCleaningSession()
                            navController.navigate(Destinations.PHOTO)
                        },
                        onVideo = ::openVideoCleaning,
                        onTimeline = { navController.navigate(Destinations.TIMELINE) },
                        onTrash = { navController.navigate(Destinations.TRASH) },
                        onFavorites = { navController.navigate(Destinations.FAVORITES) },
                        onToday = openTodayInHistory,
                        onSettings = { navController.navigate(Destinations.SETTINGS) },
                    )
                }
                morphComposable(Destinations.PHOTO) {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        PhotoCleanScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenPhoto = { photo -> navController.navigate(Destinations.photoViewer(photo.id, Destinations.PHOTO)) },
                            onBatchFinished = {
                                navController.navigate(Destinations.TRASH) {
                                    popUpTo(Destinations.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                }
                morphComposable(Destinations.VIDEO, morphEnabled = false) { entry ->
                    VideoCleanScreen(
                        viewModel,
                        bottomContentPadding = if (useSideRail) 28.dp else VideoReelDockContentPadding,
                        isActive = activeEntryId.value == entry.id,
                        onBack = {
                            viewModel.setHomeMediaTab("photo")
                            navController.popBackStack(Destinations.HOME, false)
                        },
                    )
                }
                morphComposable(Destinations.TIMELINE) {
                    TimelineScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenPhoto = { photo -> navController.navigate(Destinations.photoViewer(photo.id, Destinations.TIMELINE)) },
                    )
                }
                morphComposable(
                    route = Destinations.VIEWER,
                    arguments = listOf(
                        navArgument(Destinations.VIEWER_ARG_PHOTO_ID) { type = NavType.LongType },
                        navArgument(Destinations.VIEWER_ARG_SOURCE) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                        navArgument(Destinations.VIEWER_ARG_GROUP) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    PhotoViewerScreen(
                        viewModel = viewModel,
                        initialPhotoId = entry.arguments?.getLong(Destinations.VIEWER_ARG_PHOTO_ID) ?: 0L,
                        onBack = { navController.popBackStack() },
                        source = entry.arguments?.getString(Destinations.VIEWER_ARG_SOURCE),
                        similarGroupId = entry.arguments?.getString(Destinations.VIEWER_ARG_GROUP),
                    )
                }
                morphComposable(Destinations.SIMILAR) {
                    SimilarPhotosScreen(viewModel, onBack = { navController.popBackStack() }, onOpenPhoto = { groupId, photoId ->
                        navController.navigate(Destinations.photoViewer(photoId, Destinations.SIMILAR, groupId))
                    })
                }
                morphComposable(Destinations.ME, morphEnabled = false) {
                    MeScreen(
                        viewModel = viewModel,
                        contentPadding = PaddingValues(bottom = homeBottomPadding),
                        onFavorites = { navController.navigate(Destinations.FAVORITES) },
                        onTrash = { navController.navigate(Destinations.TRASH) },
                        onHistory = { navController.navigate(Destinations.PHOTO_HISTORY) },
                        onAdvanced = { navController.navigate(Destinations.ADVANCED) },
                        onSettings = { navController.navigate(Destinations.SETTINGS) },
                        onSimilar = { navController.navigate(Destinations.SIMILAR) },
                        onAchievements = { navController.navigate(Destinations.ACHIEVEMENTS) },
                        onAnnualReport = { navController.navigate(Destinations.ANNUAL) },
                        onHelp = { navController.navigate(Destinations.settingsPage("HELP")) },
                        onPrivacy = { navController.navigate(Destinations.settingsPage("PRIVACY")) },
                        onChangelog = { navController.navigate(Destinations.settingsPage("CHANGELOG")) },
                        onDiagnosis = { navController.navigate(Destinations.settingsPage("DIAGNOSIS")) },
                    )
                }
                morphComposable(Destinations.FAVORITES) { FavoritesScreen(viewModel, onBack = { navController.popBackStack() }, onToday = openTodayInHistory) }
                morphComposable(Destinations.ADVANCED) {
                    AdvancedFeaturesScreen(
                        onBack = { navController.popBackStack() },
                        onPhotos = { navController.navigate(Destinations.ADVANCED_PHOTO) },
                        onSimilar = { navController.navigate(Destinations.SIMILAR) },
                        onVideos = { navController.navigate(Destinations.ADVANCED_VIDEO) },
                        onRandomVideos = { navController.navigate(Destinations.ADVANCED_RANDOM_VIDEO) },
                        onLicenses = { navController.navigate(Destinations.OPEN_SOURCE) },
                    )
                }
                morphComposable(Destinations.ADVANCED_PHOTO) {
                    AdvancedPhotoScreen(viewModel, onBack = { navController.popBackStack() })
                }
                morphComposable(Destinations.ADVANCED_VIDEO) {
                    AdvancedVideoScreen(viewModel, onBack = { navController.popBackStack() })
                }
                morphComposable(Destinations.ADVANCED_RANDOM_VIDEO) {
                    RandomVideoFolderScreen(viewModel, onBack = { navController.popBackStack() })
                }
                morphComposable(Destinations.OPEN_SOURCE) {
                    AdvancedLicensesScreen(onBack = { navController.popBackStack() })
                }
                morphComposable(Destinations.TRASH) { TrashScreen(viewModel, onBack = { navController.popBackStack() }, onToday = openTodayInHistory) }
                morphComposable(Destinations.PHOTO_HISTORY) {
                    PhotoHistoryScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenPhoto = { photo -> navController.navigate(Destinations.photoViewer(photo.id, Destinations.PHOTO_HISTORY)) },
                    )
                }
                morphComposable(Destinations.SETTINGS) {
                    Box(Modifier.fillMaxSize().background(transitionBackdrop)) {
                        SettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                    }
                }
                morphComposable(
                    route = Destinations.SETTINGS_WITH_PAGE,
                    arguments = listOf(navArgument(Destinations.SETTINGS_PAGE_ARG) { type = NavType.StringType }),
                ) { entry ->
                    Box(Modifier.fillMaxSize().background(transitionBackdrop)) {
                        SettingsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            initialPage = entry.arguments?.getString(Destinations.SETTINGS_PAGE_ARG),
                        )
                    }
                }
                morphComposable(Destinations.TODAY) {
                    TodayInHistoryScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenPhoto = { photo -> navController.navigate(Destinations.photoViewer(photo.id, Destinations.TODAY)) },
                    )
                }
                morphComposable(Destinations.ACHIEVEMENTS) { AchievementsScreen(viewModel, onBack = { navController.popBackStack() }) }
                morphComposable(Destinations.ANNUAL) { AnnualReportScreen(viewModel, onBack = { navController.popBackStack() }) }
            }

            val showPrimaryNavigation = navIndex >= 0 && morphRegistry.modalDepth == 0
            val showRail = showPrimaryNavigation && useSideRail
            val showDock = showPrimaryNavigation && !useSideRail
            val chromeDuration = if (animationsEnabled) MorphMotion.PeerMillis else 0
            val navItems = primaryNavItems()
            val selectedNavIndex = if (navIndex >= 0) navIndex else lastNavIndex
            val onNavSelected: (Int) -> Unit = select@{ index ->
                val target = NavigationContract.primaryRoutes[index]
                val activeRoute = navController.currentDestination?.route
                val resetPhotoTab = target == Destinations.HOME && settings.homeMediaTab != "photo"
                if (target == activeRoute && !resetPhotoTab) return@select
                haptic.tick()
                if (resetPhotoTab) viewModel.setHomeMediaTab("photo")
                if (target == Destinations.VIDEO) {
                    openVideoCleaning()
                } else {
                    navController.selectPrimaryDestination(target)
                }
            }
            AnimatedVisibility(
                visible = showRail,
                modifier = Modifier.align(Alignment.CenterStart).zIndex(100f),
                enter = fadeIn(tween(chromeDuration)),
                exit = fadeOut(tween(chromeDuration)),
            ) {
                FloatingGlassRail(
                    selectedIndex = selectedNavIndex,
                    items = navItems,
                    onSelected = onNavSelected,
                    enabled = showRail,
                    modifier = Modifier.safeDrawingPadding().padding(start = 10.dp).heightIn(max = 300.dp)
                        .then(if (showRail) Modifier else Modifier.clearAndSetSemantics {}),
                )
            }
            AnimatedVisibility(
                visible = showDock,
                modifier = Modifier.align(Alignment.BottomCenter).zIndex(100f),
                enter = fadeIn(tween(chromeDuration)),
                exit = fadeOut(tween(chromeDuration)),
            ) {
                FloatingGlassNav(
                    tablet = tablet,
                    selectedIndex = selectedNavIndex,
                    items = navItems,
                    onSelected = onNavSelected,
                    enabled = showDock,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = PrimaryDockBottomPadding)
                        .then(if (showDock) Modifier else Modifier.clearAndSetSemantics {}),
                )
            }
            NonBlockingStatusChip(
                message = visibleMessage,
                onDismiss = {
                    visibleMessage = null
                    viewModel.clearMessage()
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp),
            )
        }
            }
            }
        }
    }
}

internal val PrimaryDockBottomPadding = 18.dp

@Composable
internal fun primaryNavItems() = listOf(
    stringResource(R.string.nav_photos) to Icons.Rounded.PhotoLibrary,
    stringResource(R.string.nav_videos) to Icons.Rounded.Movie,
    stringResource(R.string.nav_me) to Icons.Rounded.Person,
)

@Composable
private fun NonBlockingStatusChip(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var shownMessage by remember { mutableStateOf("") }
    LaunchedEffect(message) {
        if (message != null) shownMessage = message
    }
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(tween(180)) { -it } + fadeIn(tween(140)),
        exit = slideOutVertically(tween(160)) { -it } + fadeOut(tween(120)),
        modifier = modifier,
    ) {
        if (shownMessage.isNotBlank()) {
            Surface(
                modifier = Modifier.clickable(onClick = onDismiss),
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 8.dp,
            ) {
                Text(
                    text = shownMessage,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

private fun NavGraphBuilder.morphComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    morphEnabled: Boolean = true,
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(route = route, arguments = arguments) { entry ->
        val animatedScope = this
        val background = if (route in darkRoutes)
            Color.Black else MaterialTheme.colorScheme.background
        val primary = route in NavigationContract.primaryRoutes
        val useRail = primary && windowUsesNavigationRail()
        val tablet = primary && route != Destinations.HOME && windowUsesTabletLayout()
        // Keep the morph's coordinate space fixed when a destination changes navigation chrome.
        MorphDestination(entry.id, animatedScope, background, imageDestination = route == Destinations.VIEWER,
            morphEnabled = morphEnabled, entryLifecycle = entry.lifecycle) {
            val insetPadding = if (useRail || tablet) Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(start = if (useRail) PrimaryRailSpace else 0.dp) else Modifier
            Box(Modifier.fillMaxSize().then(insetPadding)) { content(animatedScope, entry) }
        }
    }
}

private val darkRoutes = NavigationContract.primaryRoutes + setOf(
    Destinations.PHOTO,
    Destinations.VIEWER,
    Destinations.FAVORITES,
    Destinations.TRASH,
    Destinations.SETTINGS,
    Destinations.SETTINGS_WITH_PAGE,
    Destinations.ADVANCED,
    Destinations.ADVANCED_PHOTO,
    Destinations.SIMILAR,
    Destinations.ADVANCED_VIDEO,
    Destinations.ADVANCED_RANDOM_VIDEO,
    Destinations.OPEN_SOURCE,
)

@Composable
internal fun DarkSystemBars() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val lightStatusBar = controller.isAppearanceLightStatusBars
        val lightNavigationBar = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = lightStatusBar
            controller.isAppearanceLightNavigationBars = lightNavigationBar
        }
    }
}
