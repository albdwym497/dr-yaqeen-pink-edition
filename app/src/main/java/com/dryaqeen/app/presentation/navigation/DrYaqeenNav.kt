package com.dryaqeen.app.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dryaqeen.app.presentation.components.DrYaqeenLogo
import com.dryaqeen.app.presentation.dashboard.DashboardScreen
import com.dryaqeen.app.presentation.dictionary.DictionaryScreen
import com.dryaqeen.app.presentation.flashcards.FlashcardsScreen
import com.dryaqeen.app.presentation.library.LibraryScreen
import com.dryaqeen.app.presentation.mcq.McqScreen
import com.dryaqeen.app.presentation.medicaltools.MedicalToolsScreen
import com.dryaqeen.app.presentation.notebook.SummariesScreen
import com.dryaqeen.app.presentation.reader.ReaderScreen
import com.dryaqeen.app.presentation.settings.SettingsScreen

sealed class Route(val path: String) {
    data object Dashboard : Route("dashboard")
    data object Library : Route("library")
    data object Summaries : Route("summaries")
    data object Flashcards : Route("flashcards")
    data object Mcq : Route("mcq")
    data object Dictionary : Route("dictionary")
    data object MedicalTools : Route("medical_tools")
    data object Settings : Route("settings")
    data object Reader : Route("reader/{documentId}?pageIndex={pageIndex}") {
        fun build(documentId: Long, pageIndex: Int = 0) = "reader/$documentId?pageIndex=$pageIndex"
    }
}

private data class NavItem(
    val route: String,
    val labelAr: String,
    val icon: ImageVector,
)

private val primaryItems = listOf(
    NavItem(Route.Dashboard.path, "الرئيسية", Icons.Rounded.Dashboard),
    NavItem(Route.Library.path, "المكتبة", Icons.Rounded.LocalLibrary),
    NavItem(Route.Summaries.path, "الملخصات", Icons.Rounded.Bookmark),
    NavItem(Route.Flashcards.path, "البطاقات", Icons.Rounded.Style),
    NavItem(Route.Mcq.path, "الأسئلة", Icons.Rounded.Quiz),
    NavItem(Route.Dictionary.path, "القاموس", Icons.Rounded.MenuBook),
    NavItem(Route.MedicalTools.path, "الأدوات", Icons.Rounded.Calculate),
    NavItem(Route.Settings.path, "الإعدادات", Icons.Rounded.Settings),
)

@Composable
fun DrYaqeenAppScaffold() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val isReader = currentRoute?.startsWith("reader/") == true

    // Adaptive Tablet Navigation Rail (>= 600dp width) vs Phone Bottom Navigation Bar
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val useRail = screenWidthDp >= 600

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!useRail && !isReader) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    primaryItems.take(5).forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(Route.Dashboard.path) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.labelAr) },
                            label = { Text(item.labelAr) },
                            colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { paddingValues ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            if (useRail && !isReader) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    header = {
                        DrYaqeenLogo(compact = true, modifier = Modifier.padding(vertical = 10.dp))
                    },
                ) {
                    primaryItems.forEach { item ->
                        NavigationRailItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(Route.Dashboard.path) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.labelAr) },
                            label = { Text(item.labelAr) },
                            colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Route.Dashboard.path,
                ) {
                    composable(Route.Dashboard.path) {
                        DashboardScreen(
                            onOpenLibrary = { navController.navigate(Route.Library.path) { launchSingleTop = true } },
                            onOpenReader = { docId, pageIdx -> navController.navigate(Route.Reader.build(docId, pageIdx)) },
                            onOpenSummaries = { navController.navigate(Route.Summaries.path) { launchSingleTop = true } },
                            onOpenFlashcards = { navController.navigate(Route.Flashcards.path) { launchSingleTop = true } },
                            onOpenMcq = { navController.navigate(Route.Mcq.path) { launchSingleTop = true } },
                            onOpenDictionary = { navController.navigate(Route.Dictionary.path) { launchSingleTop = true } },
                            onOpenMedicalTools = { navController.navigate(Route.MedicalTools.path) { launchSingleTop = true } },
                            onOpenSettings = { navController.navigate(Route.Settings.path) { launchSingleTop = true } },
                        )
                    }
                    composable(Route.Library.path) {
                        LibraryScreen(
                            onOpenReader = { docId, pageIdx -> navController.navigate(Route.Reader.build(docId, pageIdx)) },
                        )
                    }
                    composable(Route.Summaries.path) { SummariesScreen() }
                    composable(Route.Flashcards.path) { FlashcardsScreen() }
                    composable(Route.Mcq.path) { McqScreen() }
                    composable(Route.Dictionary.path) { DictionaryScreen() }
                    composable(Route.MedicalTools.path) { MedicalToolsScreen() }
                    composable(Route.Settings.path) { SettingsScreen() }
                    composable(
                        route = Route.Reader.path,
                        arguments = listOf(
                            navArgument("documentId") { type = NavType.LongType },
                            navArgument("pageIndex") { type = NavType.IntType; defaultValue = -1 },
                        ),
                    ) {
                        ReaderScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}
