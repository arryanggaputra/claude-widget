package co.swipey.claudewidget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import co.swipey.claudewidget.data.AnthropicClient
import co.swipey.claudewidget.data.AuthRepository
import co.swipey.claudewidget.data.UsageRepository
import co.swipey.claudewidget.ui.dashboard.DashboardScreen
import co.swipey.claudewidget.ui.login.LoginScreen
import co.swipey.claudewidget.ui.onboarding.OnboardingScreen
import co.swipey.claudewidget.ui.theme.ClaudeWidgetTheme
import co.swipey.claudewidget.widget.UsageWidget

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        UsageWidget.scheduleUpdates(applicationContext)
        setContent {
            ClaudeWidgetTheme {
                ClaudeWidgetNav(applicationContext)
            }
        }
    }
}

@Composable
private fun ClaudeWidgetNav(context: android.content.Context) {
    val navController = rememberNavController()
    val authRepository = remember { AuthRepository(context) }
    val anthropicClient = remember { AnthropicClient(authRepository) }
    val usageRepository = remember { UsageRepository(anthropicClient) }
    val startDest = remember {
        when {
            authRepository.hasKey() -> "dashboard"
            authRepository.hasSeenOnboarding() -> "login"
            else -> "onboarding"
        }
    }

    NavHost(navController = navController, startDestination = startDest) {
        composable("onboarding") {
            SideEffect { authRepository.markOnboardingSeen() }
            OnboardingScreen(
                onGetApiKey = {
                    navController.navigate("login") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                },
                onAlreadyHaveKey = {
                    navController.navigate("login") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                }
            )
        }
        composable("login") {
            LoginScreen(
                authRepository = authRepository,
                anthropicClient = anthropicClient,
                onLoginSuccess = {
                    navController.navigate("dashboard") {
                        popUpTo("login") { inclusive = true }
                    }
                },
                onNeedApiKey = {
                    navController.navigate("onboarding")
                }
            )
        }
        composable("dashboard") {
            DashboardScreen(
                usageRepository = usageRepository,
                onLogout = {
                    authRepository.clearKey()
                    navController.navigate("login") {
                        popUpTo("dashboard") { inclusive = true }
                    }
                }
            )
        }
    }
}
