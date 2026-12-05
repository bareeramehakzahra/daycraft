package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.DailyTask
import com.example.data.TaskRepository
import com.example.ui.ProfileScreen
import com.example.ui.RhythmScreen
import com.example.ui.TaskEditorSheet
import com.example.ui.TaskViewModel
import com.example.ui.TodayScreen
import com.example.ui.UiState
import com.example.ui.theme.DaycraftTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class DaycraftTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    TODAY(
        labelRes = R.string.nav_today,
        selectedIcon = Icons.Filled.CalendarToday,
        unselectedIcon = Icons.Outlined.CalendarToday,
        testTag = "nav_tab_today"
    ),
    RHYTHM(
        labelRes = R.string.nav_rhythm,
        selectedIcon = Icons.Filled.Insights,
        unselectedIcon = Icons.Outlined.Insights,
        testTag = "nav_tab_rhythm"
    ),
    PROFILE(
        labelRes = R.string.nav_profile,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_tab_profile"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DaycraftTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedDaycraftApp(user = user)
        }
    }
}

@Composable
private fun AuthenticatedDaycraftApp(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Planner"
    val firstName = displayName.substringBefore(" ")

    val taskViewModel: TaskViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TaskViewModel(
                    repository = TaskRepository(db),
                    currentUserId = user.uid,
                    initialDisplayName = displayName
                )
            }
        }
    )

    val dashboardUiState by taskViewModel.dashboardState.collectAsStateWithLifecycle()
    val isSaving by taskViewModel.isSaving.collectAsStateWithLifecycle()
    val feedbackMessage by taskViewModel.feedbackMessage.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(DaycraftTab.TODAY) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<DailyTask?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            taskViewModel.consumeFeedback()
        }
    }

    // System back button returns to Today tab from secondary tabs
    BackHandler(enabled = currentTab != DaycraftTab.TODAY) {
        currentTab = DaycraftTab.TODAY
    }

    val msgAdded = stringResource(R.string.feedback_task_added)
    val msgUpdated = stringResource(R.string.feedback_task_updated)
    val msgDeleted = stringResource(R.string.feedback_task_deleted)
    val msgMovedToday = stringResource(R.string.feedback_moved_today)
    val msgMovedTomorrow = stringResource(R.string.feedback_moved_tomorrow)
    val msgCleared = stringResource(R.string.feedback_cleared_done)
    val msgPrefsSaved = stringResource(R.string.profile_preferences_saved)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        val openCreateEditor = {
            editingTask = null
            showEditorSheet = true
        }
        val openEditEditor: (DailyTask) -> Unit = { task ->
            editingTask = task
            showEditorSheet = true
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentTab == DaycraftTab.TODAY && dashboardUiState is UiState.Success) {
                    ExtendedFloatingActionButton(
                        onClick = openCreateEditor,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null
                            )
                        },
                        text = { Text(stringResource(R.string.new_task_fab)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("add_task_fab")
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        DaycraftTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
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
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        DaycraftTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val uiState = dashboardUiState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("loading_indicator")
                                )
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = uiState.message,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        is UiState.Success -> {
                            val state = uiState.data
                            when (currentTab) {
                                DaycraftTab.TODAY -> {
                                    TodayScreen(
                                        state = state,
                                        userFirstName = state.profile?.displayName
                                            ?.takeIf { it.isNotBlank() }
                                            ?.substringBefore(" ")
                                            ?: firstName,
                                        onSelectDate = taskViewModel::selectDate,
                                        onJumpToToday = taskViewModel::jumpToToday,
                                        onSelectCategory = taskViewModel::selectCategory,
                                        onToggleShowCompleted = taskViewModel::toggleShowCompleted,
                                        onClearCompletedForDay = {
                                            taskViewModel.clearCompletedForSelectedDay(msgCleared)
                                        },
                                        onToggleTask = taskViewModel::toggleTaskCompleted,
                                        onEditTask = openEditEditor,
                                        onMoveToTomorrow = { task ->
                                            taskViewModel.moveTaskToTomorrow(task, msgMovedTomorrow)
                                        },
                                        onDeleteTask = { task ->
                                            taskViewModel.deleteTask(task.id, msgDeleted)
                                        }
                                    )
                                }

                                DaycraftTab.RHYTHM -> {
                                    RhythmScreen(
                                        rhythm = state.rhythm,
                                        onMoveOverdueToToday = { task ->
                                            taskViewModel.moveTaskToToday(task, msgMovedToday)
                                        },
                                        onEditTask = openEditEditor
                                    )
                                }

                                DaycraftTab.PROFILE -> {
                                    ProfileScreen(
                                        displayName = displayName,
                                        email = user.email,
                                        profile = state.profile,
                                        totalTasks = state.rhythm.totalAllTimeTasks,
                                        totalCompleted = state.rhythm.totalAllTimeCompleted,
                                        isSaving = isSaving,
                                        onSavePreferences = { name, goal, intention ->
                                            taskViewModel.saveProfilePreferences(
                                                displayName = name,
                                                dailyGoal = goal,
                                                dailyIntention = intention,
                                                successMessage = msgPrefsSaved
                                            )
                                        },
                                        onSignOut = {
                                            signOut(
                                                credentialManager = credentialManager,
                                                scope = scope
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showEditorSheet) {
            val activeDateKey = (dashboardUiState as? UiState.Success)?.data?.selectedDateKey
                ?: taskViewModel.selectedDateKey.value
            TaskEditorSheet(
                editingTask = editingTask,
                defaultDateKey = activeDateKey,
                isSaving = isSaving,
                onDismiss = { showEditorSheet = false },
                onSave = { draft ->
                    val message = if (draft.id.isNullOrBlank()) msgAdded else msgUpdated
                    taskViewModel.saveTask(
                        draft = draft,
                        successMessage = message,
                        onComplete = { showEditorSheet = false }
                    )
                },
                onDelete = editingTask?.let { task ->
                    { taskId ->
                        taskViewModel.deleteTask(
                            taskId = taskId,
                            successMessage = msgDeleted,
                            onComplete = { showEditorSheet = false }
                        )
                    }
                }
            )
        }
    }
}
