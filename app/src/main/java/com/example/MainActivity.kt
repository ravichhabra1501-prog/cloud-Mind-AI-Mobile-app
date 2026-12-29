package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.data.AppTab
import com.example.data.CloudMindRepository
import com.example.data.GeminiAiService
import com.example.data.PlannerPrefsStore
import com.example.data.UiState
import com.example.data.configureAppCheck
import com.example.data.formatAppCheckDiagnostic
import com.example.ui.AccountSheet
import com.example.ui.AuthScreen
import com.example.ui.CloudMindAppViewModel
import com.example.ui.DashboardScreen
import com.example.ui.PlannerScreen
import com.example.ui.QuizScreen
import com.example.ui.SyllabusScreen
import com.example.ui.TutorScreen
import com.example.ui.performSignOut
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkTheme by rememberSaveable { mutableStateOf(systemDark) }

            MyApplicationTheme(darkTheme = isDarkTheme) {
                CloudMindRoot(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { isDarkTheme = !isDarkTheme }
                )
            }
        }
    }
}

@Composable
private fun CloudMindRoot(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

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
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedCloudMindApp(
                user = user,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedCloudMindApp(
    user: FirebaseUser,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CloudMindAppViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CloudMindAppViewModel(
                    repository = CloudMindRepository(db),
                    aiService = GeminiAiService(),
                    userId = user.uid,
                    userDisplayName = user.displayName ?: "CloudMind Learner",
                    userEmail = user.email,
                    userPhotoUrl = user.photoUrl?.toString(),
                    plannerPrefsStore = PlannerPrefsStore(app, user.uid),
                    appCheckDiagnosticProvider = { raw -> formatAppCheckDiagnostic(app, raw) }
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val questionsState by viewModel.questionsState.collectAsStateWithLifecycle()
    val attemptsState by viewModel.attemptsState.collectAsStateWithLifecycle()
    val uploadState by viewModel.uploadState.collectAsStateWithLifecycle()
    val quizState by viewModel.quizState.collectAsStateWithLifecycle()
    val moduleQuizGenState by viewModel.moduleQuizGenState.collectAsStateWithLifecycle()
    val referenceNotesState by viewModel.referenceNotesState.collectAsStateWithLifecycle()
    val cachedNoteSessionIds by viewModel.cachedNoteSessionIds.collectAsStateWithLifecycle()
    val flashcardDeckState by viewModel.flashcardDeckState.collectAsStateWithLifecycle()
    val flashcardGenState by viewModel.flashcardGenState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatStreaming by viewModel.chatStreaming.collectAsStateWithLifecycle()
    val fastAiMode by viewModel.fastAiMode.collectAsStateWithLifecycle()
    val plannerState by viewModel.plannerState.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    var quizShowsFlashcards by rememberSaveable { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val goalSavedMessage = stringResource(R.string.goal_saved_message)

    LaunchedEffect(actionError) {
        val err = actionError
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearActionError()
        }
    }

    if (activeTab != AppTab.DASHBOARD) {
        BackHandler { activeTab = AppTab.DASHBOARD }
    }

    val destinations = remember {
        listOf(
            NavDestination(AppTab.DASHBOARD, R.string.nav_dashboard, Icons.Rounded.Dashboard),
            NavDestination(AppTab.SYLLABUS, R.string.nav_syllabus, Icons.Rounded.MenuBook),
            NavDestination(AppTab.QUIZ, R.string.nav_quiz, Icons.Rounded.Quiz),
            NavDestination(AppTab.TUTOR, R.string.nav_tutor, Icons.Rounded.AutoAwesome),
            NavDestination(AppTab.PLANNER, R.string.nav_planner, Icons.Rounded.CalendarMonth)
        )
    }

    val activeSyllabus = (dashboardState as? UiState.Success)?.data?.activeSyllabus
    val activeSessions = (dashboardState as? UiState.Success)?.data?.activeSessions ?: emptyList()
    val activeQuestions = remember(questionsState, activeSyllabus?.id) {
        val all = (questionsState as? UiState.Success)?.data ?: emptyList()
        val sylId = activeSyllabus?.id
        if (sylId != null) all.filter { it.syllabusId == sylId } else emptyList()
    }
    val allAttempts = (attemptsState as? UiState.Success)?.data ?: emptyList()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (!useRail) 84.dp else 0.dp)
                    )
                },
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_cloud_mind_logo),
                                    contentDescription = stringResource(R.string.app_name),
                                    modifier = Modifier
                                        .size(width = 38.dp, height = 30.dp)
                                        .testTag("top_bar_brand_logo")
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = buildAnnotatedString {
                                        append("Cloud Mind ")
                                        withStyle(
                                            SpanStyle(
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        ) {
                                            append("AI")
                                        }
                                    },
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.testTag("top_bar_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = stringResource(R.string.toggle_theme_cd)
                                )
                            }
                            IconButton(
                                onClick = { showAccountSheet = true },
                                modifier = Modifier.testTag("top_bar_account_button")
                            ) {
                                val photo = user.photoUrl?.toString()
                                if (!photo.isNullOrBlank()) {
                                    AsyncImage(
                                        model = photo,
                                        contentDescription = stringResource(R.string.open_account_cd),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = (user.displayName ?: "C").take(1).uppercase(),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            destinations.forEach { dest ->
                                val label = stringResource(dest.labelRes)
                                NavigationRailItem(
                                    selected = activeTab == dest.tab,
                                    onClick = { activeTab = dest.tab },
                                    icon = { Icon(dest.icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_rail_${dest.tab.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (activeTab) {
                            AppTab.DASHBOARD -> DashboardScreen(
                                state = dashboardState,
                                userName = user.displayName ?: "Learner",
                                onSelectSyllabus = viewModel::selectSyllabus,
                                onNavigateToUpload = { activeTab = AppTab.SYLLABUS },
                                onNavigateToQuiz = {
                                    quizShowsFlashcards = false
                                    activeTab = AppTab.QUIZ
                                },
                                onNavigateToFlashcards = {
                                    quizShowsFlashcards = true
                                    activeTab = AppTab.QUIZ
                                },
                                onNavigateToTutor = { activeTab = AppTab.TUTOR },
                                onAskAiAboutNode = { prompt ->
                                    activeTab = AppTab.TUTOR
                                    viewModel.setFastAiMode(true)
                                    viewModel.sendTutorMessage(activeSyllabus, prompt)
                                },
                                flashcardMasteredCount = flashcardDeckState.masteredIds.size,
                                flashcardTotalCount = flashcardDeckState.totalCards,
                                onUpdateStudyGoals = { daily, weekly, milestone ->
                                    viewModel.updateStudyGoals(daily, weekly, milestone) {
                                        snackbarScope.launch {
                                            snackbarHostState.showSnackbar(goalSavedMessage)
                                        }
                                    }
                                },
                                onRetry = viewModel::retryWorkspace
                            )
                            AppTab.SYLLABUS -> SyllabusScreen(
                                dashboardState = dashboardState,
                                uploadState = uploadState,
                                moduleQuizGenState = moduleQuizGenState,
                                referenceNotesState = referenceNotesState,
                                cachedNoteSessionIds = cachedNoteSessionIds,
                                onUploadUri = { uri -> viewModel.uploadSyllabusFromUri(context, uri) },
                                onDismissUploadState = viewModel::dismissUploadState,
                                onSelectSyllabus = viewModel::selectSyllabus,
                                onToggleSession = viewModel::toggleSession,
                                onResetProgress = viewModel::resetActiveSyllabusProgress,
                                onDeleteSyllabus = viewModel::deleteSyllabus,
                                onGenerateModuleQuiz = { syl, session, count, diff ->
                                    viewModel.generateModulePracticeQuiz(syl, session, count, diff) {
                                        viewModel.resetModuleQuizGenState()
                                        activeTab = AppTab.QUIZ
                                    }
                                },
                                onResetModuleQuizGenState = viewModel::resetModuleQuizGenState,
                                onOpenReferenceNotes = viewModel::openReferenceNotes,
                                onDismissReferenceNotes = viewModel::dismissReferenceNotes,
                                onAskAiAboutTopic = { prompt ->
                                    activeTab = AppTab.TUTOR
                                    viewModel.setFastAiMode(true)
                                    viewModel.sendTutorMessage(activeSyllabus, prompt)
                                },
                                onRetry = viewModel::retryWorkspace
                            )
                            AppTab.QUIZ -> QuizScreen(
                                activeSyllabus = activeSyllabus,
                                sessions = activeSessions,
                                questions = activeQuestions,
                                attempts = allAttempts,
                                quizState = quizState,
                                moduleQuizGenState = moduleQuizGenState,
                                showFlashcardsInitially = quizShowsFlashcards,
                                flashcardDeckState = flashcardDeckState,
                                flashcardGenState = flashcardGenState,
                                onModeChanged = { quizShowsFlashcards = it },
                                onStartQuizIfNeeded = viewModel::startQuizIfNeeded,
                                onRestartFullQuiz = viewModel::startNewQuiz,
                                onRetakeCurrentQuiz = viewModel::retakeCurrentQuiz,
                                onGenerateModuleQuiz = { syl, session, count, diff ->
                                    viewModel.generateModulePracticeQuiz(syl, session, count, diff) { }
                                },
                                onResetModuleQuizGenState = viewModel::resetModuleQuizGenState,
                                onSelectOption = viewModel::selectQuizOption,
                                onAdvance = viewModel::advanceQuiz,
                                onFlipFlashcard = viewModel::flipFlashcard,
                                onToggleFlashcardHint = viewModel::toggleFlashcardHint,
                                onRateFlashcard = viewModel::rateFlashcard,
                                onShuffleFlashcards = viewModel::shuffleFlashcards,
                                onRestartFlashcards = viewModel::restartFlashcards,
                                onGenerateFlashcardDeck = { focus, count, diff ->
                                    viewModel.generateFlashcardDeck(focus, activeSyllabus, count, diff)
                                },
                                onResetFlashcardGenState = viewModel::resetFlashcardGenState,
                                onAskTutorAboutCard = { prompt ->
                                    activeTab = AppTab.TUTOR
                                    viewModel.setFastAiMode(true)
                                    viewModel.sendTutorMessage(activeSyllabus, prompt)
                                }
                            )
                            AppTab.TUTOR -> TutorScreen(
                                activeSyllabus = activeSyllabus,
                                messages = chatMessages,
                                isStreaming = chatStreaming,
                                fastAiMode = fastAiMode,
                                onToggleFastMode = viewModel::setFastAiMode,
                                onSendMessage = { text -> viewModel.sendTutorMessage(activeSyllabus, text) }
                            )
                            AppTab.PLANNER -> PlannerScreen(
                                activeSyllabus = activeSyllabus,
                                upcomingSessions = activeSessions.filter { !it.completed },
                                plannerState = plannerState,
                                onUpdatePlanner = viewModel::updatePlanner
                            )
                        }
                    }
                }
            }

            // Sleek Floating Pill Bottom Navigation Bar on compact screens
            if (!useRail) {
                FloatingPillNavBar(
                    destinations = destinations,
                    activeTab = activeTab,
                    onSelectTab = { activeTab = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }

        if (showAccountSheet) {
            AccountSheet(
                displayName = user.displayName ?: "CloudMind Learner",
                email = user.email,
                photoUrl = user.photoUrl?.toString(),
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onDismiss = { showAccountSheet = false },
                onConfirmSignOut = {
                    showAccountSheet = false
                    performSignOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onComplete = onSignedOut
                    )
                }
            )
        }
    }
}

@Composable
private fun FloatingPillNavBar(
    destinations: List<NavDestination>,
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, CircleShape, clip = false)
            .height(68.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEach { dest ->
                val selected = activeTab == dest.tab
                val label = stringResource(dest.labelRes)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        )
                        .clickable { onSelectTab(dest.tab) }
                        .testTag("nav_tab_${dest.tab.route}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = label,
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
