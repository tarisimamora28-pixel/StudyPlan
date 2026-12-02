package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.ScheduleImportService
import com.example.ai.configureAppCheck
import com.example.alarm.AlarmScheduler
import com.example.alarm.NotificationHelper
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.local.LocalPreferencesAndOfflineStore
import com.example.data.model.UiState
import com.example.data.repository.KuliahKuRepository
import com.example.ui.KuliahKuViewModel
import com.example.ui.components.formatDeadlineBadge
import com.example.ui.components.openExternalTaskUrl
import com.example.ui.screens.AlarmAndSettingsScreen
import com.example.ui.screens.AnalyticsProgressScreen
import com.example.ui.screens.AppRoutes
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ForumScreen
import com.example.ui.screens.GamificationScreen
import com.example.ui.screens.InAppBrowserScreen
import com.example.ui.screens.LinksHubScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.ScheduleCalendarScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.KuliahKuTheme
import com.example.ui.theme.LocalStudyPlanDarkTheme
import com.example.ui.theme.StudyPastels
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private data class FeatureHubItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val colorIndex: Int,
    val onClick: () -> Unit
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        NotificationHelper.ensureChannels(this)
        setContent {
            AppRoot()
        }
    }
}

@Composable
fun AppRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val localStore = remember(context) { LocalPreferencesAndOfflineStore(context.applicationContext) }
    val localPrefs by localStore.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = com.example.data.local.LocalAppPreferences()
    )
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    KuliahKuTheme(darkTheme = localPrefs.darkMode) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = {})
        } else {
            val uid = user.uid
            val displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Mahasiswa"
            key(uid) {
                val vm: KuliahKuViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val repo = KuliahKuRepository(app.applicationContext)
                            val store = LocalPreferencesAndOfflineStore(app.applicationContext)
                            val importer = ScheduleImportService(app.applicationContext)
                            KuliahKuViewModel(
                                repository = repo,
                                localStore = store,
                                scheduleImportService = importer,
                                currentUserId = uid,
                                initialDisplayName = displayName
                            )
                        }
                    }
                )
                MainAppShell(
                    viewModel = vm,
                    userDisplayName = displayName,
                    userEmail = user.email
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
    viewModel: KuliahKuViewModel,
    userDisplayName: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val coursesState by viewModel.coursesState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val offlineFallbackNotes by viewModel.offlineFallbackNotes.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val studyLogsState by viewModel.studyLogsState.collectAsStateWithLifecycle()
    val calendarEventsState by viewModel.calendarEventsState.collectAsStateWithLifecycle()
    val activeBrowserTarget by viewModel.activeBrowserTarget.collectAsStateWithLifecycle()
    val forumPostsState by viewModel.forumPostsState.collectAsStateWithLifecycle()
    val selectedPostRepliesState by viewModel.selectedPostRepliesState.collectAsStateWithLifecycle()
    val campusLocation by viewModel.campusLocation.collectAsStateWithLifecycle()
    val scheduleImportState by viewModel.scheduleImportState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var openAddTaskDialog by remember { mutableStateOf(false) }
    var openImportScheduleDialog by remember { mutableStateOf(false) }
    var showFeatureHubSheet by remember { mutableStateOf(false) }
    val featureSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.postMessage(
            if (granted) "Notifikasi pengingat tugas & ujian diaktifkan"
            else "Izin notifikasi ditolak — aktifkan di pengaturan HP agar pengingat muncul"
        )
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val profile = (profileState as? UiState.Success)?.data
    val courses = (coursesState as? UiState.Success)?.data ?: emptyList()
    val tasks = (tasksState as? UiState.Success)?.data ?: emptyList()
    val notes = (notesState as? UiState.Success)?.data ?: emptyList()
    val attendance = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val studyLogs = (studyLogsState as? UiState.Success)?.data ?: emptyList()
    val calendarEvents = (calendarEventsState as? UiState.Success)?.data ?: emptyList()
    val forumPosts = (forumPostsState as? UiState.Success)?.data ?: emptyList()
    val replies = (selectedPostRepliesState as? UiState.Success)?.data ?: emptyList()

    val connectedLink = profile?.connectedLink?.takeIf { it.isNotBlank() }
        ?: localPrefs.connectedLink

    // Automatically synchronize AlarmManager schedules whenever tasks/events/daily preferences update
    LaunchedEffect(tasks, calendarEvents, localPrefs.dailyReminderEnabled, localPrefs.dailyReminderHour, localPrefs.dailyReminderMinute) {
        AlarmScheduler.scheduleTaskAlarms(context, tasks)
        AlarmScheduler.scheduleEventAlarms(context, calendarEvents)
        AlarmScheduler.scheduleDailyStudyReminder(
            context = context,
            enabled = localPrefs.dailyReminderEnabled,
            hour = localPrefs.dailyReminderHour,
            minute = localPrefs.dailyReminderMinute
        )
    }

    val greetingText = profile?.greetingText?.takeIf { it.isNotBlank() }
        ?: localPrefs.greetingOverride.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.default_greeting)

    val primaryNavItems = remember {
        listOf(
            NavDestinationItem(AppRoutes.DASHBOARD, "Beranda", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
            NavDestinationItem(AppRoutes.SCHEDULE, "Jadwal", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
            NavDestinationItem(AppRoutes.TASKS, "Tugas", Icons.Filled.TaskAlt, Icons.Outlined.TaskAlt),
            NavDestinationItem(AppRoutes.NOTES, "Catatan", Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
            NavDestinationItem(AppRoutes.FORUM, "Forum", Icons.Filled.Forum, Icons.Outlined.Forum)
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppRoutes.DASHBOARD
    val isPrimaryRoute = primaryNavItems.any { it.route == currentRoute }

    val screenTitle = when (currentRoute) {
        AppRoutes.DASHBOARD -> "StudyPlan"
        AppRoutes.SCHEDULE -> "Jadwal & Kalender"
        AppRoutes.TASKS -> "Tugas & Tenggat"
        AppRoutes.NOTES -> "Catatan Cloud"
        AppRoutes.FORUM -> "Forum Komunitas"
        AppRoutes.ANALYTICS -> "Analitik & Progres"
        AppRoutes.GAMIFICATION -> "Poin & Lencana"
        AppRoutes.SETTINGS_ALARM -> "Alarm & Pengaturan"
        AppRoutes.LINKS -> "Link Kuliah"
        AppRoutes.WEB_VIEWER -> activeBrowserTarget?.first ?: "Browser StudyPlan"
        else -> "StudyPlan"
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openLinkInsideApp(title: String, rawUrl: String) {
        if (viewModel.openInAppLink(title, rawUrl)) {
            navController.navigate(AppRoutes.WEB_VIEWER) {
                launchSingleTop = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text(screenTitle, style = MaterialTheme.typography.titleLarge) },
                    navigationIcon = {
                        if (!isPrimaryRoute) {
                            IconButton(
                                onClick = {
                                    if (currentRoute == AppRoutes.WEB_VIEWER) {
                                        viewModel.closeInAppLink()
                                    }
                                    navController.popBackStack()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("top_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                            }
                        } else {
                            IconButton(
                                onClick = { showFeatureHubSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("top_features_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GridView,
                                    contentDescription = "Buka menu fitur StudyPlan",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    actions = {
                        val nearestPendingTask = remember(tasks) {
                            tasks.filter { !it.completed }.minByOrNull { it.dueAtMillis }
                        }
                        val isNearDeadline = nearestPendingTask != null &&
                            (nearestPendingTask.dueAtMillis - System.currentTimeMillis()) <= 72L * 3_600_000L

                        IconButton(
                            onClick = {
                                if (nearestPendingTask != null) {
                                    val (badgeText, _) = formatDeadlineBadge(nearestPendingTask.dueAtMillis)
                                    AlarmScheduler.triggerTestLoudAlarm(
                                        context = context,
                                        title = "Alarm Deadline Dekat: ${nearestPendingTask.title}",
                                        subtitle = "${nearestPendingTask.courseName.ifBlank { "Tugas Kuliah" }} • Tenggat $badgeText — Segera selesaikan!"
                                    )
                                } else {
                                    AlarmScheduler.triggerTestLoudAlarm(
                                        context = context,
                                        title = "Uji Suara Alarm Deadline",
                                        subtitle = "Suara alarm keras aktif otomatis saat tugas mendekati tenggat H-3 hari sampai H-3 jam."
                                    )
                                }
                            },
                            modifier = Modifier.testTag("top_alarm_bell_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (isNearDeadline) {
                                        Badge(containerColor = MaterialTheme.colorScheme.error)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = "Uji suara alarm deadline tugas",
                                    tint = if (isNearDeadline) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        }
                        IconButton(
                            onClick = { navigateTo(AppRoutes.SETTINGS_ALARM) },
                            modifier = Modifier.testTag("top_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Pengaturan & Alarm")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail && currentRoute != AppRoutes.WEB_VIEWER) {
                    NavigationBar {
                        primaryNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("bottom_nav_${item.route}")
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
                if (useRail && currentRoute != AppRoutes.WEB_VIEWER) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        primaryNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.DASHBOARD,
                        modifier = Modifier
                            .widthIn(max = 860.dp)
                            .fillMaxSize()
                    ) {
                        composable(AppRoutes.DASHBOARD) {
                            DashboardScreen(
                                profile = profile,
                                greetingText = greetingText,
                                darkMode = localPrefs.darkMode,
                                offlineMode = localPrefs.offlineMode,
                                courses = courses,
                                tasks = tasks,
                                studyLogs = studyLogs,
                                connectedLink = connectedLink,
                                onEditGreeting = { viewModel.updateGreeting(it) },
                                onToggleDarkMode = { viewModel.toggleDarkMode(it) },
                                onToggleOfflineMode = { viewModel.toggleOfflineMode(it) },
                                onToggleTask = { task, done ->
                                    viewModel.toggleTaskCompleted(task, done, tasks.count { it.completed })
                                },
                                onNavigate = { route -> navigateTo(route) },
                                onSaveConnectedLink = { url -> viewModel.saveConnectedLink(url) },
                                onClearConnectedLink = { viewModel.clearConnectedLink() },
                                onOpenInAppLink = { title, url -> openLinkInsideApp(title, url) },
                                onOpenQuickAddTask = {
                                    openAddTaskDialog = true
                                    navigateTo(AppRoutes.TASKS)
                                },
                                onMessage = { viewModel.postMessage(it) }
                            )
                        }
                        composable(AppRoutes.SCHEDULE) {
                            ScheduleCalendarScreen(
                                courses = courses,
                                tasks = tasks,
                                events = calendarEvents,
                                campusLocation = campusLocation,
                                scheduleImportState = scheduleImportState,
                                openImportDialogInitially = openImportScheduleDialog,
                                onConsumeOpenImportDialog = { openImportScheduleDialog = false },
                                onLocationUpdated = { viewModel.updateCampusLocation(it) },
                                onAddCourse = { viewModel.addCourse(it) },
                                onDeleteCourse = { viewModel.deleteCourse(it) },
                                onAddEvent = { viewModel.addCalendarEvent(it) },
                                onDeleteEvent = { viewModel.deleteCalendarEvent(it) },
                                onImportScheduleFromUri = { viewModel.importScheduleFromUri(it) },
                                onImportScheduleFromText = { viewModel.importScheduleFromText(it) },
                                onRemoveImportedPreviewCourse = { viewModel.removeImportedPreviewCourse(it) },
                                onConfirmImportedCourses = { viewModel.confirmImportedCourses(it) },
                                onResetScheduleImport = { viewModel.resetScheduleImportState() },
                                onMessage = { viewModel.postMessage(it) }
                            )
                        }
                        composable(AppRoutes.TASKS) {
                            TasksScreen(
                                tasks = tasks,
                                courses = courses,
                                openAddDialogInitially = openAddTaskDialog,
                                onConsumeOpenAddDialog = { openAddTaskDialog = false },
                                onAddTask = { viewModel.addTask(it) },
                                onToggleTask = { task, done ->
                                    viewModel.toggleTaskCompleted(task, done, tasks.count { it.completed })
                                },
                                onSyncTaskCalendar = { task -> viewModel.markTaskCalendarSynced(task.id) },
                                onDeleteTask = { viewModel.deleteTask(it) },
                                onOpenInAppLink = { title, url -> openLinkInsideApp(title, url) },
                                onMessage = { viewModel.postMessage(it) }
                            )
                        }
                        composable(AppRoutes.NOTES) {
                            NotesScreen(
                                notes = notes,
                                offlineFallbackNotes = offlineFallbackNotes,
                                courses = courses,
                                offlineMode = localPrefs.offlineMode,
                                onToggleOfflineMode = { viewModel.toggleOfflineMode(it) },
                                onSaveNote = { viewModel.saveNote(it) },
                                onDeleteNote = { viewModel.deleteNote(it) },
                                onOpenInAppLink = { title, url -> openLinkInsideApp(title, url) },
                                onMessage = { viewModel.postMessage(it) }
                            )
                        }
                        composable(AppRoutes.LINKS) {
                            LinksHubScreen(
                                connectedLink = connectedLink,
                                onSaveConnectedLink = { url -> viewModel.saveConnectedLink(url) },
                                onClearConnectedLink = { viewModel.clearConnectedLink() },
                                onOpenInApp = { title, url -> openLinkInsideApp(title, url) },
                                onMessage = { viewModel.postMessage(it) }
                            )
                        }
                        composable(AppRoutes.WEB_VIEWER) {
                            val target = activeBrowserTarget
                            if (target != null) {
                                InAppBrowserScreen(
                                    title = target.first,
                                    url = target.second,
                                    onOpenExternal = { externalUrl ->
                                        if (!openExternalTaskUrl(context, externalUrl)) {
                                            viewModel.postMessage("Gagal membuka link di browser luar")
                                        }
                                    },
                                    onInvalidUrl = { viewModel.postMessage("Link tidak valid") },
                                    onClose = {
                                        viewModel.closeInAppLink()
                                        navController.popBackStack()
                                    }
                                )
                            } else {
                                LaunchedEffect(Unit) {
                                    navController.popBackStack()
                                }
                            }
                        }
                        composable(AppRoutes.FORUM) {
                            ForumScreen(
                                posts = forumPosts,
                                selectedPostReplies = replies,
                                authorName = userDisplayName,
                                currentUserId = viewModel.currentUserId,
                                onSelectPost = { viewModel.selectForumPost(it) },
                                onCreatePost = { tag, title, body ->
                                    viewModel.createForumPost(userDisplayName, tag, title, body)
                                },
                                onUpvotePost = { viewModel.upvoteForumPost(it) },
                                onAddReply = { postId, body ->
                                    viewModel.addForumReply(postId, userDisplayName, body)
                                },
                                onDeletePost = { viewModel.deleteForumPost(it) },
                                onDeleteReply = { postId, replyId ->
                                    viewModel.deleteForumReply(postId, replyId)
                                }
                            )
                        }
                        composable(AppRoutes.ANALYTICS) {
                            AnalyticsProgressScreen(
                                courses = courses,
                                tasks = tasks,
                                attendanceRecords = attendance,
                                studyLogs = studyLogs,
                                onAddStudyLog = { course, topic, mins, score ->
                                    viewModel.addStudyLog(course, topic, mins, score)
                                }
                            )
                        }
                        composable(AppRoutes.GAMIFICATION) {
                            GamificationScreen(profile = profile)
                        }
                        composable(AppRoutes.SETTINGS_ALARM) {
                            AlarmAndSettingsScreen(
                                darkMode = localPrefs.darkMode,
                                offlineMode = localPrefs.offlineMode,
                                dailyReminderEnabled = localPrefs.dailyReminderEnabled,
                                dailyReminderHour = localPrefs.dailyReminderHour,
                                dailyReminderMinute = localPrefs.dailyReminderMinute,
                                userEmail = userEmail,
                                onToggleDarkMode = { viewModel.toggleDarkMode(it) },
                                onToggleOfflineMode = { viewModel.toggleOfflineMode(it) },
                                onUpdateDailyReminder = { enabled, h, m ->
                                    viewModel.updateDailyReminder(enabled, h, m)
                                },
                                onTriggerTestLoudAlarm = { AlarmScheduler.triggerTestLoudAlarm(context) },
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.postMessage("Notifikasi sudah aktif di perangkat ini")
                                    }
                                },
                                onSignOut = { signOut(credentialManager, scope) }
                            )
                        }
                    }
                }
            }
        }

        if (showFeatureHubSheet) {
            val isDark = LocalStudyPlanDarkTheme.current
            val featureItems = remember(courses.size, tasks.size, notes.size) {
                listOf(
                    FeatureHubItem(
                        id = "schedule",
                        title = "Jadwal & Lokasi",
                        subtitle = "${courses.size} mata kuliah • GPS kampus",
                        icon = Icons.Filled.CalendarMonth,
                        colorIndex = 0,
                        onClick = { navigateTo(AppRoutes.SCHEDULE) }
                    ),
                    FeatureHubItem(
                        id = "import_file",
                        title = "Impor Soft File",
                        subtitle = "Auto-isi jadwal PDF/Foto/Docx",
                        icon = Icons.Filled.UploadFile,
                        colorIndex = 5,
                        onClick = {
                            openImportScheduleDialog = true
                            navigateTo(AppRoutes.SCHEDULE)
                        }
                    ),
                    FeatureHubItem(
                        id = "tasks",
                        title = "Semua Tugas",
                        subtitle = "${tasks.count { !it.completed }} aktif • Tenggat & alarm",
                        icon = Icons.Filled.TaskAlt,
                        colorIndex = 1,
                        onClick = { navigateTo(AppRoutes.TASKS) }
                    ),
                    FeatureHubItem(
                        id = "notes",
                        title = "Catatan Cloud",
                        subtitle = "${notes.size} catatan • Mode offline",
                        icon = Icons.Filled.MenuBook,
                        colorIndex = 2,
                        onClick = { navigateTo(AppRoutes.NOTES) }
                    ),
                    FeatureHubItem(
                        id = "analytics",
                        title = "Analitik & Fokus",
                        subtitle = "Grafik belajar & sesi fokus",
                        icon = Icons.Filled.Analytics,
                        colorIndex = 3,
                        onClick = { navigateTo(AppRoutes.ANALYTICS) }
                    ),
                    FeatureHubItem(
                        id = "gamification",
                        title = "Poin & Lencana",
                        subtitle = "${profile?.xpPoints ?: 0} XP • Streak belajar",
                        icon = Icons.Filled.EmojiEvents,
                        colorIndex = 4,
                        onClick = { navigateTo(AppRoutes.GAMIFICATION) }
                    ),
                    FeatureHubItem(
                        id = "links",
                        title = "Link Kuliah",
                        subtitle = "Portal e-learning & browser",
                        icon = Icons.Filled.Link,
                        colorIndex = 6,
                        onClick = { navigateTo(AppRoutes.LINKS) }
                    ),
                    FeatureHubItem(
                        id = "forum",
                        title = "Forum Diskusi",
                        subtitle = "Tanya jawab & catatan kelas",
                        icon = Icons.Filled.Forum,
                        colorIndex = 7,
                        onClick = { navigateTo(AppRoutes.FORUM) }
                    ),
                    FeatureHubItem(
                        id = "alarm",
                        title = "Alarm & Pengaturan",
                        subtitle = "Uji alarm keras & tema",
                        icon = Icons.Filled.Alarm,
                        colorIndex = 0,
                        onClick = { navigateTo(AppRoutes.SETTINGS_ALARM) }
                    )
                )
            }

            ModalBottomSheet(
                onDismissRequest = { showFeatureHubSheet = false },
                sheetState = featureSheetState,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Menu Fitur StudyPlan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pilih modul kuliah atau alat bantu belajar yang ingin dibuka.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    featureItems.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { item ->
                                val swatch = StudyPastels.swatch(item.colorIndex, isDark)
                                Surface(
                                    color = swatch.cardBg,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable {
                                            showFeatureHubSheet = false
                                            item.onClick()
                                        }
                                        .testTag("sheet_feature_${item.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = swatch.iconBg,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = item.title,
                                                    tint = swatch.content,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = swatch.content,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = swatch.content.copy(alpha = 0.85f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
