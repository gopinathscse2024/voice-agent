package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.AssistantViewModel
import com.example.viewmodel.AssistantViewModelFactory

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        enableEdgeToEdge()

        // Get shared database and repository references from application class
        val app = application as AuraApplication
        val viewModel: AssistantViewModel by viewModels {
            AssistantViewModelFactory(app, app.repository)
        }

        setContent {
            MyApplicationTheme {
                val navController = rememberNavController()

                // State collections
                val isListening by viewModel.isListening.collectAsState()
                val speechText by viewModel.speechText.collectAsState()
                val rmsDb by viewModel.audioRmsDb.collectAsState()
                val isLoading by viewModel.isLoading.collectAsState()
                val errorState by viewModel.errorState.collectAsState()
                val userSession by viewModel.userSession.collectAsState()
                val chatHistory by viewModel.chatHistory.collectAsState()
                val commandHistory by viewModel.commandHistory.collectAsState()
                val reminders by viewModel.reminders.collectAsState()
                val isContinuousListening by viewModel.isContinuousListening.collectAsState()
                val nvidiaApiKey by viewModel.nvidiaApiKey.collectAsState()
                val selectedModel by viewModel.selectedModel.collectAsState()

                // Toast fallback handler for background error states
                errorState?.let {
                    Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0F0C1B) // Sleek slate space canvas background
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = "splash"
                    ) {
                        // 1. Splash Destination
                        composable("splash") {
                            SplashScreen(
                                isUserLoggedIn = userSession != null,
                                onNavigateNext = { route ->
                                    navController.navigate(route) {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                }
                            )
                        }

                        // 2. Login Destination
                        composable("login") {
                            LoginScreen(
                                onLoginClick = { email, name ->
                                    viewModel.loginUser(email, name) { success ->
                                        if (success) {
                                            navController.navigate("main") {
                                                popUpTo("login") { inclusive = true }
                                            }
                                        }
                                    }
                                },
                                onNavigateToRegister = {
                                    navController.navigate("register")
                                },
                                isLoading = isLoading,
                                error = errorState
                            )
                        }

                        // 3. Register Destination
                        composable("register") {
                            RegisterScreen(
                                onRegisterClick = { email, fullName ->
                                    viewModel.registerUser(email, fullName) { success ->
                                        if (success) {
                                            navController.navigate("main") {
                                                popUpTo("register") { inclusive = true }
                                            }
                                        }
                                    }
                                },
                                onNavigateToLogin = {
                                    navController.navigate("login")
                                },
                                isLoading = isLoading,
                                error = errorState
                            )
                        }

                        // 4. Main Dashboard Destination
                        composable("main") {
                            MainDashboardScreen(
                                userName = userSession?.fullName ?: "AURA User",
                                isListening = isListening,
                                speechText = speechText,
                                rmsDb = rmsDb,
                                onMicClick = {
                                    if (isListening) {
                                        viewModel.stopVoiceListening()
                                    } else {
                                        viewModel.startVoiceListening(this@MainActivity)
                                    }
                                },
                                onNavigateToChat = { navController.navigate("chat") },
                                onNavigateToHistory = { navController.navigate("history") },
                                onNavigateToSettings = { navController.navigate("settings") },
                                onNavigateToReminders = { navController.navigate("reminder") },
                                onLogout = {
                                    viewModel.logoutUser()
                                    navController.navigate("login") {
                                        popUpTo("main") { inclusive = true }
                                    }
                                },
                                onCommandSelect = { commandText ->
                                    viewModel.sendAssistantMessage(this@MainActivity, commandText)
                                }
                            )
                        }

                        // 5. Chat View Destination
                        composable("chat") {
                            ChatScreen(
                                chatHistory = chatHistory,
                                isLoading = isLoading,
                                isContinuousListening = isContinuousListening,
                                onSendMessage = { text ->
                                    viewModel.sendAssistantMessage(this@MainActivity, text)
                                },
                                onBackClick = { navController.popBackStack() },
                                onMicClick = {
                                    if (isListening) {
                                        viewModel.stopVoiceListening()
                                    } else {
                                        viewModel.startVoiceListening(this@MainActivity)
                                    }
                                },
                                onToggleContinuousListening = { viewModel.toggleContinuousListening() },
                                onSpeakMessage = { message -> viewModel.speak(message) }
                            )
                        }

                        // 6. Database History Logs Destination
                        composable("history") {
                            HistoryScreen(
                                chatHistory = chatHistory,
                                commandHistory = commandHistory,
                                onClearAll = { viewModel.clearHistory() },
                                onBackClick = { navController.popBackStack() }
                            )
                        }

                        // 7. Settings Destination
                        composable("settings") {
                            SettingsScreen(
                                userSession = userSession,
                                nvidiaApiKey = nvidiaApiKey,
                                selectedModel = selectedModel,
                                isContinuousListening = isContinuousListening,
                                onApiKeyChange = { viewModel.updateApiKey(it) },
                                onModelSelect = { viewModel.updateModel(it) },
                                onToggleContinuousListening = { viewModel.toggleContinuousListening() },
                                onClearAllLogs = { viewModel.clearHistory() },
                                onBackClick = { navController.popBackStack() }
                            )
                        }

                        // 8. Reminders Destination
                        composable("reminder") {
                            ReminderScreen(
                                reminders = reminders,
                                onAddReminder = { title, time, isAlarm ->
                                    viewModel.addReminder(title, time, isAlarm)
                                },
                                onDeleteReminder = { id ->
                                    viewModel.deleteReminder(id)
                                },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
