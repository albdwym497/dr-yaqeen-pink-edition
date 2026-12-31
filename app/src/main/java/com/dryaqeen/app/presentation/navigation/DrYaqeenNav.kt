package com.dryaqeen.app.presentation.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.document.IncomingFileEvent
import com.dryaqeen.app.core.document.IncomingFileHandler
import com.dryaqeen.app.domain.model.DisplayMode
import com.dryaqeen.app.domain.model.Subject
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.presentation.cloud.CloudSyncScreen
import com.dryaqeen.app.presentation.components.DrYaqeenLogo
import com.dryaqeen.app.presentation.dashboard.DashboardScreen
import com.dryaqeen.app.presentation.dictionary.DictionaryScreen
import com.dryaqeen.app.presentation.flashcards.FlashcardsScreen
import com.dryaqeen.app.presentation.library.LibraryScreen
import com.dryaqeen.app.presentation.library.SubjectDetailScreen
import com.dryaqeen.app.presentation.mcq.McqScreen
import com.dryaqeen.app.presentation.medicaltools.MedicalToolsScreen
import com.dryaqeen.app.presentation.notebook.SummariesScreen
import com.dryaqeen.app.presentation.planner.PlannerScreen
import com.dryaqeen.app.presentation.reader.ReaderScreen
import com.dryaqeen.app.presentation.settings.SettingsScreen
import com.dryaqeen.app.presentation.spiritual.ZadYaqeenScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class Route(val path: String) {
    data object Dashboard : Route("dashboard")
    data object Library : Route("library")
    data object SubjectDetail : Route("subject/{subjectId}") {
        fun build(subjectId: Long) = "subject/$subjectId"
    }
    data object Planner : Route("planner?tab={tab}") {
        fun build(tab: Int = 0) = "planner?tab=$tab"
    }
    data object ZadYaqeen : Route("zad_yaqeen")
    data object CloudSync : Route("cloud_sync")
    data object YaqeenMedicalEngine : Route("yaqeen_medical_engine")
    data object YaqeenGuide : Route("yaqeen_guide")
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
    val matchPrefix: String,
    val labelAr: String,
    val icon: ImageVector,
)

private val primaryItems = listOf(
    NavItem(Route.Dashboard.path, "dashboard", "الرئيسية", Icons.Rounded.Dashboard),
    NavItem(Route.Library.path, "library", "المكتبة", Icons.Rounded.LocalLibrary),
    NavItem(Route.Planner.build(0), "planner", "الجدول", Icons.Rounded.CalendarMonth),
    NavItem(Route.ZadYaqeen.path, "zad_yaqeen", "زاد يقين", Icons.Rounded.AutoAwesome),
    NavItem(Route.Settings.path, "settings", "الإعدادات", Icons.Rounded.Settings),
    NavItem(Route.YaqeenMedicalEngine.path, "yaqeen_medical_engine", "الاستوديو", Icons.Rounded.Style),
    NavItem(Route.CloudSync.path, "cloud_sync", "السحابة", Icons.Rounded.Cloud),
    NavItem(Route.Flashcards.path, "flashcards", "البطاقات", Icons.Rounded.Style),
    NavItem(Route.Summaries.path, "summaries", "الملخصات", Icons.Rounded.Bookmark),
    NavItem(Route.Mcq.path, "mcq", "الأسئلة", Icons.Rounded.Quiz),
    NavItem(Route.Dictionary.path, "dictionary", "القاموس", Icons.Rounded.MenuBook),
    NavItem(Route.MedicalTools.path, "medical_tools", "الأدوات", Icons.Rounded.Calculate),
)

data class IncomingUiState(
    val pending: IncomingFileEvent? = null,
    val subjects: List<Subject> = emptyList(),
    val isImporting: Boolean = false,
    val errorMessage: String? = null,
    val openDocumentId: Long? = null,
)

@HiltViewModel
class IncomingFileViewModel @Inject constructor(
    private val handler: IncomingFileHandler,
    private val libraryRepo: LibraryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(IncomingUiState())
    val uiState: StateFlow<IncomingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            handler.pendingFile.collect { evt ->
                _uiState.update { it.copy(pending = evt) }
            }
        }
        viewModelScope.launch {
            libraryRepo.observeSubjects().collect { list ->
                _uiState.update { it.copy(subjects = list) }
            }
        }
    }

    fun importIncomingToSubject(subjectId: Long) {
        val evt = _uiState.value.pending ?: return
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            when (val res = libraryRepo.importDocumentFromUri(evt.uriString, subjectId, null)) {
                is AppResult.Success -> {
                    handler.consume()
                    _uiState.update { it.copy(isImporting = false, openDocumentId = res.value.id) }
                }
                is AppResult.Error -> {
                    handler.consume()
                    _uiState.update { it.copy(isImporting = false, errorMessage = res.messageAr) }
                }
            }
        }
    }

    fun dismissIncoming() = handler.consume()
    fun clearOpenDocument() = _uiState.update { it.copy(openDocumentId = null) }
    fun clearError() = _uiState.update { it.copy(errorMessage = null) }
}

@Composable
fun DrYaqeenAppScaffold(
    displayMode: DisplayMode = DisplayMode.AUTO,
    incomingVm: IncomingFileViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val isReader = currentRoute?.startsWith("reader/") == true
    val isSubjectDetail = currentRoute?.startsWith("subject/") == true
    val incomingState by incomingVm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(incomingState.openDocumentId) {
        val docId = incomingState.openDocumentId ?: return@LaunchedEffect
        incomingVm.clearOpenDocument()
        navController.navigate(Route.Reader.build(docId, 0)) { launchSingleTop = true }
    }

    LaunchedEffect(incomingState.errorMessage) {
        val err = incomingState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        incomingVm.clearError()
    }

    // Real Dual-Device Experience: respects user's explicit Phone / Tablet / Auto choice live!
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val useRail = when (displayMode) {
        DisplayMode.AUTO -> screenWidthDp >= 600
        DisplayMode.PHONE -> false
        DisplayMode.TABLET -> true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!useRail && !isReader) {
                NavigationBar(
                    modifier = Modifier.shadow(10.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    primaryItems.take(5).forEach { item ->
                        val selected = currentRoute?.startsWith(item.matchPrefix) == true ||
                            (item.matchPrefix == "library" && isSubjectDetail)
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(Route.Dashboard.path) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.labelAr) },
                            label = { Text(item.labelAr) },
                            colors = NavigationBarItemDefaults.colors(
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
                    modifier = Modifier.shadow(8.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    header = {
                        DrYaqeenLogo(compact = true, modifier = Modifier.padding(vertical = 10.dp))
                    },
                ) {
                    primaryItems.take(9).forEach { item ->
                        val selected = currentRoute?.startsWith(item.matchPrefix) == true ||
                            (item.matchPrefix == "library" && isSubjectDetail)
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(Route.Dashboard.path) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.labelAr) },
                            label = { Text(item.labelAr) },
                            colors = NavigationRailItemDefaults.colors(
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
                            onOpenSubject = { subjId -> navController.navigate(Route.SubjectDetail.build(subjId)) },
                            onOpenReader = { docId, pageIdx -> navController.navigate(Route.Reader.build(docId, pageIdx)) },
                            onOpenPlanner = { tab -> navController.navigate(Route.Planner.build(tab)) { launchSingleTop = true } },
                            onOpenZadYaqeen = { navController.navigate(Route.ZadYaqeen.path) { launchSingleTop = true } },
                            onOpenCloudSync = { navController.navigate(Route.CloudSync.path) { launchSingleTop = true } },
                            onOpenSummaries = { navController.navigate(Route.Summaries.path) { launchSingleTop = true } },
                            onOpenFlashcards = { navController.navigate(Route.Flashcards.path) { launchSingleTop = true } },
                            onOpenMcq = { navController.navigate(Route.Mcq.path) { launchSingleTop = true } },
                            onOpenDictionary = { navController.navigate(Route.Dictionary.path) { launchSingleTop = true } },
                            onOpenMedicalTools = { navController.navigate(Route.MedicalTools.path) { launchSingleTop = true } },
                            onOpenMedicalStudio = { navController.navigate(Route.YaqeenMedicalEngine.path) { launchSingleTop = true } },
                            onOpenGuide = { navController.navigate(Route.YaqeenGuide.path) { launchSingleTop = true } },
                            onOpenSettings = { navController.navigate(Route.Settings.path) { launchSingleTop = true } },
                        )
                    }
                    composable(Route.Library.path) {
                        LibraryScreen(
                            onOpenReader = { docId, pageIdx -> navController.navigate(Route.Reader.build(docId, pageIdx)) },
                            onOpenSubject = { subjId -> navController.navigate(Route.SubjectDetail.build(subjId)) },
                        )
                    }
                    composable(
                        route = Route.SubjectDetail.path,
                        arguments = listOf(navArgument("subjectId") { type = NavType.LongType }),
                    ) {
                        SubjectDetailScreen(
                            onBack = { navController.popBackStack() },
                            onOpenReader = { docId, pageIdx -> navController.navigate(Route.Reader.build(docId, pageIdx)) },
                            onOpenFlashcards = { navController.navigate(Route.Flashcards.path) { launchSingleTop = true } },
                            onOpenMcq = { navController.navigate(Route.Mcq.path) { launchSingleTop = true } },
                        )
                    }
                    composable(
                        route = Route.Planner.path,
                        arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 }),
                    ) { entry ->
                        PlannerScreen(initialTab = entry.arguments?.getInt("tab") ?: 0)
                    }
                    composable(Route.ZadYaqeen.path) { ZadYaqeenScreen() }
                    composable(Route.CloudSync.path) { CloudSyncScreen() }
                    composable(Route.YaqeenMedicalEngine.path) {
                        com.dryaqeen.app.presentation.medicalstudio.YaqeenMedicalEngineScreen(
                            onOpenReader = { docId, pageIdx -> navController.navigate(Route.Reader.build(docId, pageIdx)) },
                            onOpenMcq = { navController.navigate(Route.Mcq.path) { launchSingleTop = true } },
                            onOpenSettings = { navController.navigate(Route.Settings.path) { launchSingleTop = true } },
                        )
                    }
                    composable(Route.YaqeenGuide.path) {
                        com.dryaqeen.app.presentation.guide.YaqeenGuideScreen(
                            onOpenLibrary = { navController.navigate(Route.Library.path) { launchSingleTop = true } },
                            onOpenSettings = { navController.navigate(Route.Settings.path) { launchSingleTop = true } },
                        )
                    }
                    composable(Route.Summaries.path) { SummariesScreen() }
                    composable(Route.Flashcards.path) { FlashcardsScreen() }
                    composable(Route.Mcq.path) { McqScreen() }
                    composable(Route.Dictionary.path) { DictionaryScreen() }
                    composable(Route.MedicalTools.path) { MedicalToolsScreen() }
                    composable(Route.Settings.path) {
                        SettingsScreen(
                            onOpenCloudSync = { navController.navigate(Route.CloudSync.path) { launchSingleTop = true } },
                            onOpenGuide = { navController.navigate(Route.YaqeenGuide.path) { launchSingleTop = true } },
                        )
                    }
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

    // Global Dialog for files opened via Android File Manager ("Open with Dr. Yaqeen" / Share)
    incomingState.pending?.let { event ->
        AlertDialog(
            onDismissRequest = { if (!incomingState.isImporting) incomingVm.dismissIncoming() },
            title = { Text("فتح الملف داخل «د. يقين»") },
            text = {
                if (incomingState.isImporting) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text("جارٍ قراءة وتحويل \"${event.displayName}\"…")
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "اختاري المادة لحفظ الملف \"${event.displayName}\" ثم فتحه مباشرة في القارئ للكتابة والتظليل:",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        LazyColumn(modifier = Modifier.height(220.dp)) {
                            items(incomingState.subjects, key = { it.id }) { subj ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { incomingVm.importIncomingToSubject(subj.id) }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(subj.colorHex)))
                                    Text("${subj.nameAr} (${subj.nameEn})", style = MaterialTheme.typography.bodyLarge)
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !incomingState.isImporting, onClick = { incomingVm.dismissIncoming() }) { Text("إلغاء") }
            },
        )
    }
}
