package com.viralcut.ai.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.viralcut.ai.core.designsystem.theme.ViralCutColors
import com.viralcut.ai.feature.captions.CaptionStudioRoute
import com.viralcut.ai.feature.create.CreateClipsRoute
import com.viralcut.ai.feature.create.YouTubeInputRoute
import com.viralcut.ai.feature.editor.ProjectWorkspaceRoute
import com.viralcut.ai.feature.home.HomeRoute
import com.viralcut.ai.feature.models.ModelsRoute
import com.viralcut.ai.feature.projects.ProjectsRoute
import com.viralcut.ai.feature.settings.SettingsRoute

enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    CREATE("create", "Create", Icons.Rounded.AddCircle),
    PROJECTS("projects", "Projects", Icons.Rounded.Folder),
    MODELS("models", "Models", Icons.Rounded.SmartToy),
    CAPTIONS("captions", "Captions", Icons.Rounded.ClosedCaption),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

object AppRoutes {
    const val YOUTUBE_INPUT = "youtube_input"
    const val PROJECT_WORKSPACE = "project_workspace/{projectId}"

    fun projectWorkspace(projectId: String): String = "project_workspace/$projectId"
}

@Composable
fun ViralCutAppShell() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isTopLevel = TopLevelDestination.entries.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ViralCutColors.DeepNavy,
            bottomBar = {
                if (isTopLevel && !useNavigationRail) {
                    NavigationBar(
                        containerColor = ViralCutColors.CharcoalSurface,
                        contentColor = ViralCutColors.TextPrimary
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.route == destination.route
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(navController, destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = destination.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = destination.label,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ViralCutColors.ElectricPurple,
                                    selectedTextColor = ViralCutColors.SoftLilac,
                                    indicatorColor = ViralCutColors.ElectricViolet.copy(alpha = 0.2f),
                                    unselectedIconColor = ViralCutColors.TextSecondary,
                                    unselectedTextColor = ViralCutColors.TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevel && useNavigationRail) {
                    NavigationRail(
                        containerColor = ViralCutColors.CharcoalSurface,
                        contentColor = ViralCutColors.TextPrimary
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.route == destination.route
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(navController, destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = destination.label
                                    )
                                },
                                label = { Text(destination.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    ViralCutNavHost(navController = navController)
                }
            }
        }
    }
}

@Composable
private fun ViralCutNavHost(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = TopLevelDestination.HOME.route
    ) {
        composable(TopLevelDestination.HOME.route) {
            HomeRoute(
                onNewProjectClick = {
                    navigateTopLevel(navController, TopLevelDestination.CREATE.route)
                },
                onPasteYouTubeLinkClick = {
                    navController.navigate(AppRoutes.YOUTUBE_INPUT)
                },
                onImportVideoClick = {
                    navigateTopLevel(navController, TopLevelDestination.CREATE.route)
                },
                onOpenProject = { projectId ->
                    navController.navigate(AppRoutes.projectWorkspace(projectId))
                },
                onOpenModels = {
                    navigateTopLevel(navController, TopLevelDestination.MODELS.route)
                }
            )
        }

        composable(TopLevelDestination.CREATE.route) {
            CreateClipsRoute(
                onOpenYouTubeInput = {
                    navController.navigate(AppRoutes.YOUTUBE_INPUT)
                },
                onProjectCreated = { projectId ->
                    navController.navigate(AppRoutes.projectWorkspace(projectId))
                }
            )
        }

        composable(TopLevelDestination.PROJECTS.route) {
            ProjectsRoute(
                onOpenProject = { projectId ->
                    navController.navigate(AppRoutes.projectWorkspace(projectId))
                }
            )
        }

        composable(TopLevelDestination.MODELS.route) {
            ModelsRoute()
        }

        composable(TopLevelDestination.CAPTIONS.route) {
            CaptionStudioRoute()
        }

        composable(TopLevelDestination.SETTINGS.route) {
            SettingsRoute()
        }

        composable(AppRoutes.YOUTUBE_INPUT) {
            YouTubeInputRoute(
                onBack = { navController.popBackStack() },
                onProjectSaved = { projectId ->
                    navController.navigate(AppRoutes.projectWorkspace(projectId)) {
                        popUpTo(AppRoutes.YOUTUBE_INPUT) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = AppRoutes.PROJECT_WORKSPACE,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
        ) {
            ProjectWorkspaceRoute(
                onBack = { navController.popBackStack() }
            )
        }
    }
}

private fun navigateTopLevel(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
