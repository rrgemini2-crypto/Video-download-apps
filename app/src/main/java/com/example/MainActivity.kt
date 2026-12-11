package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.navigation.FinishedRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.ProgressRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.VideoPlayerRoute
import com.example.ui.navigation.VideoPreviewRoute
import com.example.ui.screens.FinishedScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VideoPreviewScreen
import com.example.ui.theme.ClipVaultTheme
import com.example.ui.viewmodel.AppViewModelFactory
import com.example.ui.viewmodel.FinishedViewModel
import com.example.ui.viewmodel.HomeEvent
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ProgressViewModel
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.flow.collectLatest

private data class BottomTabItem(
  val labelRes: Int,
  val route: Any,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val targetTab = intent?.getStringExtra("target_tab")
    val app = applicationContext as ClipVaultApplication
    val factory = AppViewModelFactory(app)

    setContent {
      ClipVaultAppRoot(factory = factory, initialTargetTab = targetTab)
    }
  }
}

@Composable
fun ClipVaultAppRoot(
  factory: AppViewModelFactory,
  initialTargetTab: String? = null,
) {
  val mainViewModel: MainViewModel = viewModel(factory = factory)
  val homeViewModel: HomeViewModel = viewModel(factory = factory)
  val progressViewModel: ProgressViewModel = viewModel(factory = factory)
  val finishedViewModel: FinishedViewModel = viewModel(factory = factory)
  val settingsViewModel: SettingsViewModel = viewModel(factory = factory)

  val settings by mainViewModel.settings.collectAsStateWithLifecycle()
  val activeDownloads by progressViewModel.activeDownloads.collectAsStateWithLifecycle()
  val completedDownloads by mainViewModel.completedDownloads.collectAsStateWithLifecycle()

  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(initialTargetTab) {
    when (initialTargetTab) {
      "progress" ->
        navController.navigate(ProgressRoute) {
          popUpTo(navController.graph.findStartDestination().id) { saveState = true }
          launchSingleTop = true
          restoreState = true
        }
      "finished" ->
        navController.navigate(FinishedRoute) {
          popUpTo(navController.graph.findStartDestination().id) { saveState = true }
          launchSingleTop = true
          restoreState = true
        }
    }
  }

  LaunchedEffect(homeViewModel) {
    homeViewModel.events.collectLatest { event ->
      when (event) {
        HomeEvent.NavigateToPreview -> navController.navigate(VideoPreviewRoute)
        HomeEvent.NavigateToProgress -> {
          navController.navigate(ProgressRoute) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
          }
        }
        is HomeEvent.ShowToast -> snackbarHostState.showSnackbar(event.message)
      }
    }
  }

  LaunchedEffect(settingsViewModel) {
    settingsViewModel.messages.collectLatest { msg -> snackbarHostState.showSnackbar(msg) }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDest = navBackStackEntry?.destination
  val showBottomBar =
    currentDest?.hasRoute<HomeRoute>() == true ||
      currentDest?.hasRoute<ProgressRoute>() == true ||
      currentDest?.hasRoute<FinishedRoute>() == true ||
      currentDest == null

  val tabs =
    remember {
      listOf(
        BottomTabItem(
          labelRes = R.string.tab_home,
          route = HomeRoute,
          selectedIcon = Icons.Rounded.Home,
          unselectedIcon = Icons.Outlined.Home,
          testTag = "nav_home",
        ),
        BottomTabItem(
          labelRes = R.string.tab_progress,
          route = ProgressRoute,
          selectedIcon = Icons.Rounded.DownloadForOffline,
          unselectedIcon = Icons.Outlined.DownloadForOffline,
          testTag = "nav_progress",
        ),
        BottomTabItem(
          labelRes = R.string.tab_finished,
          route = FinishedRoute,
          selectedIcon = Icons.Rounded.VideoLibrary,
          unselectedIcon = Icons.Outlined.VideoLibrary,
          testTag = "nav_finished",
        ),
      )
    }

  ClipVaultTheme(darkModeOption = settings.darkMode) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      bottomBar = {
        if (showBottomBar) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            windowInsets = WindowInsets.navigationBars,
          ) {
            tabs.forEach { tab ->
              val isSelected =
                when (tab.route) {
                  is HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
                  is ProgressRoute -> currentDest?.hasRoute<ProgressRoute>() == true
                  is FinishedRoute -> currentDest?.hasRoute<FinishedRoute>() == true
                  else -> false
                }
              val badgeCount =
                when (tab.route) {
                  is ProgressRoute -> activeDownloads.size
                  is FinishedRoute -> completedDownloads.size
                  else -> 0
                }

              NavigationBarItem(
                selected = isSelected,
                onClick = {
                  navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                modifier = Modifier.testTag(tab.testTag),
                icon = {
                  BadgedBox(
                    badge = {
                      if (badgeCount > 0) {
                        Badge(
                          containerColor = MaterialTheme.colorScheme.primary,
                          contentColor = Color.White,
                        ) {
                          Text(text = badgeCount.toString())
                        }
                      }
                    }
                  ) {
                    Icon(
                      imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = stringResource(tab.labelRes),
                    )
                  }
                },
                label = {
                  Text(
                    text = stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  )
                },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      val contentModifier =
        if (showBottomBar) {
          Modifier.fillMaxSize().padding(innerPadding).statusBarsPadding()
        } else {
          Modifier.fillMaxSize()
        }

      NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = contentModifier,
      ) {
        composable<HomeRoute> {
          val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
          val allDownloads by homeViewModel.allDownloads.collectAsStateWithLifecycle()
          HomeScreen(
            uiState = homeState,
            existingDownloads = allDownloads,
            settings = settings,
            onUrlChanged = homeViewModel::onUrlChanged,
            onPasteUrl = homeViewModel::onPasteUrl,
            onClearUrl = homeViewModel::onClearUrl,
            onProcessUrl = homeViewModel::processUrl,
            onRefresh = homeViewModel::refreshCurrentState,
            onOpenSettings = { navController.navigate(SettingsRoute) },
            onPlatformClick = homeViewModel::onPlatformShortcutClicked,
            onDownloadQuality = homeViewModel::startDownload,
            onOpenFullPreview = homeViewModel::openFullPreview,
          )
        }

        composable<ProgressRoute> {
          ProgressScreen(
            activeDownloads = activeDownloads,
            settings = settings,
            onPause = progressViewModel::pauseDownload,
            onResume = progressViewModel::resumeDownload,
            onRetry = progressViewModel::retryDownload,
            onCancel = progressViewModel::cancelDownload,
          )
        }

        composable<FinishedRoute> {
          val finishedState by finishedViewModel.uiState.collectAsStateWithLifecycle()
          val filtered by finishedViewModel.filteredDownloads.collectAsStateWithLifecycle()
          LaunchedEffect(Unit) { finishedViewModel.refreshLibraryAndStorage() }
          FinishedScreen(
            downloads = filtered,
            uiState = finishedState,
            onSearchQueryChanged = finishedViewModel::onSearchQueryChanged,
            onSortOrderChanged = finishedViewModel::onSortOrderChanged,
            onToggleGridView = finishedViewModel::toggleGridView,
            onPlayVideo = { entity -> navController.navigate(VideoPlayerRoute(entity.id)) },
            onRenameVideo = finishedViewModel::renameVideo,
            onDeleteVideo = finishedViewModel::deleteVideo,
            onGetShareUri = finishedViewModel::getShareUri,
          )
        }

        composable<VideoPreviewRoute> {
          val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
          val allDownloads by homeViewModel.allDownloads.collectAsStateWithLifecycle()
          VideoPreviewScreen(
            metadata = homeState.resolvedMetadata,
            existingDownloads = allDownloads,
            settings = settings,
            onDownloadQuality = homeViewModel::startDownload,
            onBack = { navController.popBackStack() },
          )
        }

        composable<VideoPlayerRoute> { entry ->
          val route = entry.toRoute<VideoPlayerRoute>()
          VideoPlayerScreen(
            initialDownloadId = route.downloadId,
            playlist = completedDownloads,
            onBack = { navController.popBackStack() },
          )
        }

        composable<SettingsRoute> {
          val stats by settingsViewModel.storageStats.collectAsStateWithLifecycle()
          LaunchedEffect(Unit) { settingsViewModel.refreshStorageStats() }
          SettingsScreen(
            settings = settings,
            storageStats = stats,
            onSetDefaultQuality = settingsViewModel::setDefaultQuality,
            onSetDownloadLocation = settingsViewModel::setDownloadLocation,
            onSetMaxConcurrent = settingsViewModel::setMaxSimultaneousDownloads,
            onSetWifiOnly = settingsViewModel::setWifiOnlyDownloads,
            onSetBackgroundDownload = settingsViewModel::setBackgroundDownloadsEnabled,
            onSetDarkMode = settingsViewModel::setDarkMode,
            onClearHistory = settingsViewModel::clearCompletedHistory,
            onClearCache = settingsViewModel::clearCache,
            onBack = { navController.popBackStack() },
          )
        }
      }
    }
  }
}
