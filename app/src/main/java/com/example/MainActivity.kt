package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SolioDatabase
import com.example.data.TransactionRepository
import com.example.ui.MainViewModel
import com.example.ui.MainViewModelFactory
import com.example.ui.screens.AddExpenseScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.AdvancedScreen
import com.example.ui.components.PdfExporter
import com.example.ui.components.BiometricOverlay
import com.example.ui.components.ErrorBoundary
import com.example.ui.components.LocalErrorReporter
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.SolioTheme

enum class Screen {
    Dashboard,
    AnalyticsAdd,
    Advanced
}

class MainActivity : ComponentActivity() {

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val database = SolioDatabase.getDatabase(this)
        val repository = TransactionRepository(database.transactionDao())
        val viewModelFactory = MainViewModelFactory(repository, application)
        val viewModel = ViewModelProvider(this, viewModelFactory)[MainViewModel::class.java]
        handleIncomingIntent(intent, viewModel)
    }

    private fun handleIncomingIntent(intent: Intent?, viewModel: MainViewModel) {
        if (intent == null) return
        val action = intent.action
        val type = intent.type
        if (Intent.ACTION_SEND == action && type != null) {
            if (type.startsWith("text/")) {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!sharedText.isNullOrBlank()) {
                    viewModel.setSharedSmsText(sharedText)
                }
            } else if (type.startsWith("image/")) {
                val imageUri = intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
                if (imageUri != null) {
                    viewModel.setSharedImageUri(imageUri.toString())
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Init Room Database and Repository
        val database = SolioDatabase.getDatabase(this)
        val repository = TransactionRepository(database.transactionDao())
        val viewModelFactory = MainViewModelFactory(repository, application)
        val viewModel = ViewModelProvider(this, viewModelFactory)[MainViewModel::class.java]

        handleIncomingIntent(intent, viewModel)

        // Request notification runtime permission on Android 13+ (API 33+)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }

        setContent {
            val selectedTheme by viewModel.selectedTheme.collectAsStateWithLifecycle()
            val selectedFont by viewModel.selectedFont.collectAsStateWithLifecycle()
            
            MyApplicationTheme(theme = selectedTheme, font = selectedFont) {
                ErrorBoundary(onRetry = { viewModel.clearCriticalError() }) {
                    val criticalError by viewModel.criticalError.collectAsStateWithLifecycle()
                    val errorReporter = LocalErrorReporter.current
                    
                    LaunchedEffect(criticalError) {
                        criticalError?.let {
                            errorReporter(it)
                        }
                    }

                    val colors = SolioTheme.colors
                val focusManager = LocalFocusManager.current
                val keyboardController = LocalSoftwareKeyboardController.current

                // Collect Quick Add Intent status
                val startingScreen = remember(intent) {
                    val openAdd = intent?.getBooleanExtra("open_add_expense", false) ?: false
                    if (openAdd) Screen.AnalyticsAdd else Screen.Dashboard
                }
                var currentScreen by remember { mutableStateOf(startingScreen) }

                LaunchedEffect(intent) {
                    val openAdd = intent?.getBooleanExtra("open_add_expense", false) ?: false
                    if (openAdd) {
                        currentScreen = Screen.AnalyticsAdd
                    }
                }

                val transactions by viewModel.unarchivedTransactions.collectAsStateWithLifecycle()
                val budgetSetting by viewModel.budgetSetting.collectAsStateWithLifecycle()
                val inputAmount by viewModel.inputAmount.collectAsStateWithLifecycle()
                val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
                val inputNote by viewModel.inputNote.collectAsStateWithLifecycle()
                val isIncome by viewModel.isIncome.collectAsStateWithLifecycle()
                
                val profileName by viewModel.profileName.collectAsStateWithLifecycle()
                val upiId by viewModel.upiId.collectAsStateWithLifecycle()
                val selectedPaymentMode by viewModel.selectedPaymentMode.collectAsStateWithLifecycle()
                val selectedCurrencyCode by viewModel.selectedCurrencyCode.collectAsStateWithLifecycle()

                // Split Feature states
                val isSplit by viewModel.isSplit.collectAsStateWithLifecycle()
                val splitPeopleCount by viewModel.splitPeopleCount.collectAsStateWithLifecycle()
                val splitWith by viewModel.splitWith.collectAsStateWithLifecycle()
                val splitStatus by viewModel.splitStatus.collectAsStateWithLifecycle()

                // Savings Goals states
                val savingsGoals by viewModel.allSavingsGoals.collectAsStateWithLifecycle()
                val recurringTransactions by viewModel.allRecurringTransactions.collectAsStateWithLifecycle()

                // Custom Categories states
                val customExpenseCategories by viewModel.customExpenseCategories.collectAsStateWithLifecycle()
                val customIncomeCategories by viewModel.customIncomeCategories.collectAsStateWithLifecycle()

                // Backup states
                val backupStatus by viewModel.backupStatus.collectAsStateWithLifecycle()
                val lastBackupDate by viewModel.lastBackupDate.collectAsStateWithLifecycle()
                val backupSize by viewModel.backupSize.collectAsStateWithLifecycle()
                val geminiInsightState by viewModel.geminiInsightState.collectAsStateWithLifecycle()

                val biometricEnabled by viewModel.biometricEnabled.collectAsStateWithLifecycle()
                val appPasscode by viewModel.appPasscode.collectAsStateWithLifecycle()
                var isAppLocked by remember { mutableStateOf(false) }
                var isInitialized by remember { mutableStateOf(false) }

                if (!isInitialized) {
                    isAppLocked = biometricEnabled
                    isInitialized = true
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
                ) {
                    // Page Content Switcher
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = currentScreen,
                            transitionSpec = {
                                if (targetState.ordinal > initialState.ordinal) {
                                    // Slide left and fade in with spring
                                    slideInHorizontally(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) { width -> width } + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                            slideOutHorizontally(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) { width -> -width } + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                } else {
                                    // Slide right and fade in with spring
                                    slideInHorizontally(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) { width -> -width } + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                            slideOutHorizontally(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) { width -> width } + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            },
                            label = "ScreenTransition"
                        ) { targetScreen ->
                            when (targetScreen) {
                                Screen.Dashboard -> {
                                    DashboardScreen(
                                        transactions = transactions,
                                        onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                        viewModel = viewModel,
                                        profileName = profileName,
                                        onProfileNameChanged = { viewModel.updateProfileName(it) },
                                        upiId = upiId,
                                        onUpiIdChanged = { viewModel.updateUpiId(it) },
                                        currentTheme = selectedTheme,
                                        onThemeChanged = { viewModel.selectTheme(it) },
                                        selectedFont = selectedFont,
                                        onFontChanged = { viewModel.selectFont(it) },
                                        appPasscode = appPasscode,
                                        onPasscodeChanged = { viewModel.setAppPasscode(it) },
                                        budgetSetting = budgetSetting,

                                        // New attributes
                                        savingsGoals = savingsGoals,
                                        backupStatus = backupStatus,
                                        lastBackupDate = lastBackupDate,
                                        backupSize = backupSize,
                                        onSaveSavingsGoal = { viewModel.saveSavingsGoal(it) },
                                        onDeleteSavingsGoal = { viewModel.deleteSavingsGoal(it) },
                                        onAddMoneyToGoal = { goal, amt -> viewModel.addMoneyToSavingsGoal(goal, amt) },
                                        getEstimatedCompletionString = { viewModel.getEstimatedCompletionString(it) },
                                        getSpendingInsights = { viewModel.getSpendingInsights() },
                                        onExportJson = { viewModel.exportBackupJson() },
                                        onExportCsv = { viewModel.exportBackupCsv() },
                                        onImportJson = { viewModel.importBackupJson(it) },
                                        onImportCsv = { viewModel.importBackupCsv(it) },
                                        onExportPdf = { PdfExporter.generateAndSharePdf(this@MainActivity, transactions, budgetSetting?.monthlyLimit ?: 50000.0, savingsGoals) },
                                        onExportTxt = { com.example.ui.components.TextExporter.generateAndShareTxt(this@MainActivity, transactions, savingsGoals) },
                                        biometricEnabled = biometricEnabled,
                                        onBiometricEnabledChanged = { viewModel.setBiometricEnabled(it) },
                                        recurringTransactions = recurringTransactions,
                                        onSaveRecurringTransaction = { amt, cat, note, mode, day, isInc, startCurr ->
                                            viewModel.saveRecurringTransaction(amt, cat, note, mode, day, isInc, startCurr)
                                        },
                                        onToggleRecurringActive = { viewModel.toggleRecurringTransactionActive(it) },
                                        onDeleteRecurring = { viewModel.deleteRecurringTransaction(it) },
                                        onQuickAddTransaction = { amount, cat, note, mode, isInc ->
                                            viewModel.quickAddTransaction(amount, cat, note, mode, isInc)
                                        },
                                        geminiInsightState = geminiInsightState,
                                        onGenerateGeminiInsight = { viewModel.generateGeminiSpendingInsight() }
                                    )
                                }
                                Screen.AnalyticsAdd -> {
                                    AddExpenseScreen(
                                        transactions = transactions,
                                        selectedCurrencyCode = selectedCurrencyCode,
                                        budgetSetting = budgetSetting,
                                        inputAmount = inputAmount,
                                        selectedCategory = selectedCategory,
                                        inputNote = inputNote,
                                        isIncome = isIncome,
                                        selectedPaymentMode = selectedPaymentMode,
                                        
                                        // Custom Categories parameters
                                        customExpenseCategories = customExpenseCategories,
                                        customIncomeCategories = customIncomeCategories,
                                        onAddCustomCategory = { isInc, name -> viewModel.addCustomCategory(isInc, name) },

                                        // Split properties
                                        isSplit = isSplit,
                                        splitPeopleCount = splitPeopleCount,
                                        splitWith = splitWith,
                                        splitStatus = splitStatus,
                                        onIsSplitChanged = { viewModel.setIsSplit(it) },
                                        onSplitPeopleCountChanged = { viewModel.setSplitPeopleCount(it) },
                                        onSplitWithChanged = { viewModel.setSplitWith(it) },
                                        onSplitStatusChanged = { viewModel.setSplitStatus(it) },

                                        onKeyPressed = { viewModel.onKeyPressed(it) },
                                        onAmountChanged = { viewModel.setInputAmount(it) },
                                        onCategoryChanged = { viewModel.setCategory(it) },
                                        onNoteChanged = { viewModel.setNote(it) },
                                        onIsIncomeChanged = { viewModel.setIsIncome(it) },
                                        onPaymentModeChanged = { viewModel.setPaymentMode(it) },
                                        onSaveTransaction = { viewModel.saveTransaction() },
                                        onBudgetUpdated = { viewModel.updateBudget(it) }
                                    )
                                }
                                Screen.Advanced -> {
                                    AdvancedScreen(
                                        transactions = transactions,
                                        viewModel = viewModel,
                                        savingsGoals = savingsGoals
                                    )
                                }
                            }
                        }
                    }

                    // Floating Premium Navigation Dock (Inherits active theme colors perfectly!)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 24.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .width(340.dp)
                                .height(64.dp)
                                .shadow(24.dp, RoundedCornerShape(32.dp))
                                .background(colors.card.copy(alpha = 0.90f), RoundedCornerShape(32.dp))
                                .border(1.2.dp, colors.divider, RoundedCornerShape(32.dp))
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // Dashboard Tab
                            val isDashboard = currentScreen == Screen.Dashboard
                            val dashboardTint = if (isDashboard) colors.success else colors.secondaryText
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        currentScreen = Screen.Dashboard
                                    }
                                    .testTag("nav_dashboard_tab"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Wallet,
                                        contentDescription = "Dashboard",
                                        tint = dashboardTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "WALLET",
                                        color = dashboardTint,
                                        fontSize = 9.sp,
                                        fontWeight = if (isDashboard) FontWeight.Black else FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }

                            // Divider line
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(colors.divider)
                             )

                            // Analytics Tab
                            val isAnalytics = currentScreen == Screen.AnalyticsAdd
                            val analyticsTint = if (isAnalytics) colors.accent else colors.secondaryText
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        currentScreen = Screen.AnalyticsAdd
                                    }
                                    .testTag("nav_analytics_tab"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.BarChart,
                                        contentDescription = "Analytics & Add",
                                        tint = analyticsTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "ANALYTICS",
                                        color = analyticsTint,
                                        fontSize = 9.sp,
                                        fontWeight = if (isAnalytics) FontWeight.Black else FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }

                            // Divider line
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(colors.divider)
                             )

                            // Advanced / Pro Tools Tab
                            val isAdvanced = currentScreen == Screen.Advanced
                            val advancedTint = if (isAdvanced) colors.accent else colors.secondaryText
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        currentScreen = Screen.Advanced
                                    }
                                    .testTag("nav_advanced_tab"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "Pro Tools",
                                        tint = advancedTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "PRO TOOLS",
                                        color = advancedTint,
                                        fontSize = 9.sp,
                                        fontWeight = if (isAdvanced) FontWeight.Black else FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }
                        }
                    }

                    // Simulated Biometric Overlay Lock Guard
                    if (isAppLocked) {
                        BiometricOverlay(
                            correctPasscode = appPasscode,
                            onUnlockSuccess = { isAppLocked = false }
                        )
                    }
                }
                }
            }
        }
    }
}
