package com.example.agenticlender

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.agenticlender.navigation.Screen
import com.example.agenticlender.navigation.navItems
import com.example.agenticlender.ui.screens.*
import com.example.agenticlender.ui.theme.AgenticLenderTheme
import com.example.agenticlender.ui.viewmodel.ApplicationViewModel
import com.stripe.android.PaymentConfiguration

// Main entry point for the app. Sets up edge-to-edge UI, initializes Stripe,
// makes sure the user is signed into Firebase, and sets up our Compose theme.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Make the content draw edge-to-edge under status and navigation bars
        enableEdgeToEdge()

        // Setup Stripe test environment for fast-track payments
        PaymentConfiguration.init(
            applicationContext,
            "pk_test_51Mz0000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
        )

        // Make sure we have a logged-in Firebase user (signs in anonymously if not logged in yet)
        val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
        if (auth.currentUser == null) {
            auth.signInAnonymously()
        }

        // Set up Jetpack Compose view tree with dark/light mode support
        setContent {
            AgenticLenderTheme(darkTheme = com.example.agenticlender.ui.theme.ThemeState.isDarkTheme.value) {
                MainFunction()
            }
        }
    }
}

// Main composable function that sets up our bottom navigation bar and links all screens together.
@Composable
fun MainFunction(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val applicationViewModel: ApplicationViewModel = viewModel()

    // Screens where we want to hide the bottom nav bar (login, register, onboarding)
    val authRoutes = listOf(
        Screen.LandingScreen.route,
        Screen.RegisterScreen.route,
        Screen.LoginScreen.route,
        Screen.VerifyEmailScreen.route,
        Screen.ResetPasswordScreen.route,
        Screen.SelectApplicationTypeScreen.route
    )
    val showBottomBar = currentRoute != null && (currentRoute !in authRoutes)

    fun isTabSelected(currentRoute: String?, tabRoute: String): Boolean {
        if (currentRoute == null) return false
        return when (tabRoute) {
            Screen.UserDashboard.route -> currentRoute == Screen.UserDashboard.route
            // All 10 application steps light up the "Application" tab
            Screen.ApplicationScreen.route -> currentRoute in listOf(
                Screen.ApplicationScreen.route,
                Screen.PersonalDetailsScreen.route,
                Screen.EmploymentAndIncomeScreen.route,
                Screen.DebtsAndCommitmentsScreen.route,
                Screen.DepositAndAssetsScreen.route,
                Screen.LoanRequestScreen.route,
                Screen.PropertyDetailsScreen.route,
                Screen.DocumentUploadScreen.route,
                Screen.ConsentAndDeclarationsScreen.route,
                Screen.ReviewApplicationScreen.route
            )
            Screen.DocumentsScreen.route -> currentRoute == Screen.DocumentsScreen.route
            Screen.MessageScreen.route -> currentRoute == Screen.MessageScreen.route
            // Profile, Settings, Help, Payments, and Tracker light up the "More" tab
            Screen.MoreScreen.route -> currentRoute in listOf(
                Screen.MoreScreen.route,
                Screen.ProfileScreen.route,
                Screen.SettingsScreen.route,
                Screen.HelpScreen.route,
                Screen.PaymentScreen.route,
                Screen.ApplicationTrackerScreen.route
            )
            else -> currentRoute == tabRoute
        }
    }

    // Main app container with bottom navigation bar and page content
    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 8.dp
                ) {
                    navItems.forEach { item ->
                        val isSelected = isTabSelected(currentRoute, item.route)
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                if (currentRoute != item.route) {
                                    navController.navigate(item.route) {
                                        popUpTo(Screen.UserDashboard.route) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = item.iconId,
                                    contentDescription = item.label
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        // Navigation Map: connects each route string to its screen composable
        NavHost(
            navController = navController,
            startDestination = Screen.LandingScreen.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            // Auth & Onboarding Flow
            composable(Screen.LandingScreen.route) {
                LandingScreen(
                    onNavigateToRegister = { navController.navigate(Screen.RegisterScreen.route) },
                    onNavigateToLogin = { navController.navigate(Screen.LoginScreen.route) }
                )
            }
            composable(Screen.RegisterScreen.route) {
                RegisterScreen(
                    onNavigateToLogin = { navController.navigate(Screen.LoginScreen.route) },
                    onNavigateToResetPassword = { navController.navigate(Screen.ResetPasswordScreen.route) },
                    onNavigateToVerifyEmail = {
                        navController.navigate(Screen.SelectApplicationTypeScreen.route) {
                            popUpTo(Screen.LandingScreen.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.VerifyEmailScreen.route) {
                VerifyEmailScreen(
                    onVerified = {
                        navController.navigate(Screen.SelectApplicationTypeScreen.route) {
                            popUpTo(Screen.LandingScreen.route) { inclusive = true }
                        }
                    },
                    onBackToLogin = {
                        navController.navigate(Screen.LoginScreen.route) {
                            popUpTo(Screen.LandingScreen.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.ResetPasswordScreen.route) {
                ResetPasswordScreen(
                    onNavigateToLogin = {
                        navController.navigate(Screen.LoginScreen.route) {
                            popUpTo(Screen.LandingScreen.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.SelectApplicationTypeScreen.route) {
                SelectApplicationTypeScreen(
                    onTypeSelected = {
                        navController.navigate(Screen.PersonalDetailsScreen.route) {
                            popUpTo(Screen.UserDashboard.route)
                        }
                    }
                )
            }
            composable(Screen.LoginScreen.route) {
                LoginScreen(
                    onNavigateToRegister = { navController.navigate(Screen.RegisterScreen.route) },
                    onNavigateToResetPassword = { navController.navigate(Screen.ResetPasswordScreen.route) },
                    onNavigateToVerifyEmail = { navController.navigate(Screen.VerifyEmailScreen.route) },
                    onNavigateToSelectApplicationType = {
                        navController.navigate(Screen.SelectApplicationTypeScreen.route) {
                            popUpTo(Screen.LandingScreen.route) { inclusive = true }
                        }
                    },
                    onNavigateToSignIn = { role ->
                        navController.navigate(Screen.UserDashboard.route) {
                            popUpTo(Screen.LandingScreen.route) { inclusive = true }
                        }
                    }
                )
            }

            // Dashboard & Tracker
            composable(Screen.UserDashboard.route) {
                UserDashboard(
                    onNavigateToApplication = { navController.navigate(Screen.ApplicationScreen.route) },
                    onNavigateToStartNewApplication = { navController.navigate(Screen.SelectApplicationTypeScreen.route) },
                    onNavigateToPersonalDetails = { navController.navigate(Screen.PersonalDetailsScreen.route) },
                    onNavigateToLoanRequest = { navController.navigate(Screen.LoanRequestScreen.route) },
                    onNavigateToPropertyDetails = { navController.navigate(Screen.PropertyDetailsScreen.route) },
                    onNavigateToMessages = { navController.navigate(Screen.MessageScreen.route) },
                    onNavigateToDocuments = { navController.navigate(Screen.DocumentsScreen.route) },
                    onNavigateToProfile = { navController.navigate(Screen.ProfileScreen.route) },
                    onNavigateToPayment = { navController.navigate(Screen.PaymentScreen.route) }
                )
            }
            composable(Screen.ApplicationTrackerScreen.route) {
                ApplicationTrackerScreen(
                    viewModel = applicationViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.ApplicationScreen.route) {
                ApplicationScreen(
                    viewModel = applicationViewModel,
                    onNavigateToPersonalDetails = { navController.navigate(Screen.PersonalDetailsScreen.route) },
                    onNavigateToEmployment = { navController.navigate(Screen.EmploymentAndIncomeScreen.route) },
                    onNavigateToDebtsAndCommitments = { navController.navigate(Screen.DebtsAndCommitmentsScreen.route) },
                    onNavigateToDepositAndAssets = { navController.navigate(Screen.DepositAndAssetsScreen.route) },
                    onNavigateToLoanRequest = { navController.navigate(Screen.LoanRequestScreen.route) },
                    onNavigateToPropertyDetails = { navController.navigate(Screen.PropertyDetailsScreen.route) },
                    onNavigateToUpload = { navController.navigate(Screen.DocumentUploadScreen.route) },
                    onNavigateToConsent = { navController.navigate(Screen.ConsentAndDeclarationsScreen.route) },
                    onNavigateToReview = { navController.navigate(Screen.ReviewApplicationScreen.route) },
                    onNavigateToSelectApplicationType = { navController.navigate(Screen.SelectApplicationTypeScreen.route) }
                )
            }
            composable(Screen.ReviewApplicationScreen.route) {
                ReviewApplicationScreen(
                    viewModel = applicationViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToConsent = { navController.navigate(Screen.ConsentAndDeclarationsScreen.route) },
                    onEditPersonalDetails = { navController.navigate(Screen.PersonalDetailsScreen.route) },
                    onEditEmployment = { navController.navigate(Screen.EmploymentAndIncomeScreen.route) },
                    onEditDebts = { navController.navigate(Screen.DebtsAndCommitmentsScreen.route) },
                    onEditDeposit = { navController.navigate(Screen.DepositAndAssetsScreen.route) },
                    onEditLoanRequest = { navController.navigate(Screen.LoanRequestScreen.route) },
                    onEditPropertyDetails = { navController.navigate(Screen.PropertyDetailsScreen.route) },
                    onEditDocuments = { navController.navigate(Screen.DocumentUploadScreen.route) }
                )
            }

            // Documents & Messaging
            composable(Screen.DocumentsScreen.route) {
                DocumentsScreen(
                    onNavigateBack = {
                        if (navController.previousBackStackEntry != null) {
                            navController.popBackStack()
                        }
                    }
                )
            }
            composable(Screen.MessageScreen.route) { MessageScreen() }

            // Profile, Settings, Help & Payments
            composable(Screen.MoreScreen.route) {
                MoreScreen(
                    onNavigateToProfile = { navController.navigate(Screen.ProfileScreen.route) },
                    onNavigateToDocuments = { navController.navigate(Screen.DocumentsScreen.route) },
                    onNavigateToSettings = { navController.navigate(Screen.SettingsScreen.route) },
                    onNavigateToHelp = { navController.navigate(Screen.HelpScreen.route) },
                    onNavigateToPayment = { navController.navigate(Screen.PaymentScreen.route) },
                    onNavigateToTracker = { navController.navigate(Screen.ApplicationTrackerScreen.route) },
                    onLogout = {
                        navController.navigate(Screen.LandingScreen.route) {
                            popUpTo(Screen.UserDashboard.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.ProfileScreen.route) { ProfileScreen(onNavigateBack = { navController.popBackStack() }) }
            composable(Screen.SettingsScreen.route) {
                SettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onLogout = {
                        navController.navigate(Screen.LandingScreen.route) {
                            popUpTo(Screen.UserDashboard.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.HelpScreen.route) { HelpScreen(onNavigateBack = { navController.popBackStack() }) }
            composable(Screen.PaymentScreen.route) {
                PaymentScreen(
                    viewModel = applicationViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            // Mortgage Application Steps Flow
            composable(Screen.PersonalDetailsScreen.route) {
                PersonalDetailsScreen(
                    viewModel = applicationViewModel,
                    onNavigateNext = { navController.navigate(Screen.EmploymentAndIncomeScreen.route) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.EmploymentAndIncomeScreen.route) {
                EmploymentAndIncomeScreen(
                    viewModel = applicationViewModel,
                    onNavigateNext = { navController.navigate(Screen.DebtsAndCommitmentsScreen.route) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.DebtsAndCommitmentsScreen.route) {
                DebtsAndCommitmentsScreen(
                    viewModel = applicationViewModel,
                    onNavigateNext = { navController.navigate(Screen.DepositAndAssetsScreen.route) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.DepositAndAssetsScreen.route) {
                DepositAndAssetsScreen(
                    viewModel = applicationViewModel,
                    onNavigateNext = { navController.navigate(Screen.LoanRequestScreen.route) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.LoanRequestScreen.route) {
                LoanRequestScreen(
                    viewModel = applicationViewModel,
                    onNavigateNext = { navController.navigate(Screen.PropertyDetailsScreen.route) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.PropertyDetailsScreen.route) {
                PropertyDetailsScreen(
                    viewModel = applicationViewModel,
                    onNavigateNext = { navController.navigate(Screen.DocumentUploadScreen.route) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.DocumentUploadScreen.route) {
                DocumentUploadScreen(
                    viewModel = applicationViewModel,
                    onNavigateNext = { navController.navigate(Screen.ConsentAndDeclarationsScreen.route) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.ConsentAndDeclarationsScreen.route) {
                ConsentAndDeclarationsScreen(
                    viewModel = applicationViewModel,
                    onSubmitApplication = {
                        navController.navigate(Screen.UserDashboard.route) {
                            popUpTo(Screen.UserDashboard.route) { inclusive = true }
                        }
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
