package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AppDatabase
import com.example.data.repository.CivicRepository
import com.example.ui.CivicViewModel
import com.example.ui.CivicViewModelFactory
import com.example.ui.screens.CreateReportScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IssueDetailScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.MainContainerScreen
import com.example.ui.theme.MyApplicationTheme
import android.speech.tts.TextToSpeech
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize TextToSpeech
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
            }
        }

        // Initialize Local SQLite Room DB
        val database = AppDatabase.getDatabase(this)
        val repository = CivicRepository(
            issueDao = database.issueDao(),
            citizenDao = database.citizenDao(),
            commentDao = database.commentDao()
        )
        val viewModelFactory = CivicViewModelFactory(repository)
        val viewModel = ViewModelProvider(this, viewModelFactory)[CivicViewModel::class.java]

        viewModel.onSpeakRequested = { text ->
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        }

        setContent {
            val prefs = remember { getSharedPreferences("civic_prefs", MODE_PRIVATE) }
            val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()

            // Load initial theme preference from shared prefs
            LaunchedEffect(Unit) {
                val savedTheme = prefs.getString("theme_pref", "Light") ?: "Light"
                viewModel.setThemePreference(savedTheme)
            }

            // Save to shared prefs when changed
            LaunchedEffect(themePreference) {
                prefs.edit().putString("theme_pref", themePreference).apply()
            }

            val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val darkTheme = when (themePreference) {
                "Dark" -> true
                "Light" -> false
                else -> isSystemDark
            }

            MyApplicationTheme(darkTheme = darkTheme) {
                var completedOnboarding by remember { mutableStateOf(prefs.getBoolean("completed_onboarding", false)) }

                if (!completedOnboarding) {
                    OnboardingScreen(
                        onOnboardingFinished = {
                            prefs.edit().putBoolean("completed_onboarding", true).apply()
                            completedOnboarding = true
                        }
                    )
                } else {
                    val navController = rememberNavController()

                    // State collections with lifecycle awareness
                    val issues by viewModel.issuesState.collectAsStateWithLifecycle()
                    val profile by viewModel.profileState.collectAsStateWithLifecycle()
                    val selectedIssue by viewModel.selectedIssue.collectAsStateWithLifecycle()
                    val comments by viewModel.activeComments.collectAsStateWithLifecycle()
                    val predictiveInsights by viewModel.predictiveInsights.collectAsStateWithLifecycle()

                    NavHost(
                        navController = navController,
                        startDestination = "main_container",
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // 1. Dashboard container (5 tabs)
                        composable("main_container") {
                            MainContainerScreen(
                                viewModel = viewModel,
                                issues = issues,
                                profile = profile,
                                onIssueSelected = { issue ->
                                    viewModel.selectIssue(issue.id)
                                    navController.navigate("detail")
                                },
                                onLogout = {
                                    prefs.edit().putBoolean("completed_onboarding", false).apply()
                                    completedOnboarding = false
                                }
                            )
                        }

                        // 2. Issue Detail Panel
                        composable("detail") {
                            selectedIssue?.let { issue ->
                                IssueDetailScreen(
                                    issue = issue,
                                    comments = comments,
                                    predictiveInsights = predictiveInsights,
                                    viewModel = viewModel,
                                    onNavigateBack = {
                                        viewModel.selectIssue(null)
                                        navController.popBackStack()
                                    }
                                )
                            } ?: run {
                                // Safe fallback in case detail was loaded without active selection
                                LaunchedEffect(Unit) {
                                    navController.popBackStack()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
