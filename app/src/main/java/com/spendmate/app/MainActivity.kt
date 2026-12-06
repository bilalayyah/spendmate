package com.spendmate.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.spendmate.app.ads.AdManager
import com.spendmate.app.backup.BackupManager
import com.spendmate.app.data.AppDatabase
import com.spendmate.app.data.Settings as AppSettings
import com.spendmate.app.domain.Finance
import com.spendmate.app.domain.TimeUtils
import com.spendmate.app.security.AppLock
import com.spendmate.app.ui.SpendMateViewModel
import com.spendmate.app.ui.screens.HomeScreen
import com.spendmate.app.ui.screens.OnboardingScreen
import com.spendmate.app.ui.screens.ReportsScreen
import com.spendmate.app.ui.screens.SavingsScreen
import com.spendmate.app.ui.screens.SettingsScreen
import com.spendmate.app.ui.screens.TransactionsScreen
import com.spendmate.app.ui.theme.SpendMateTheme
import com.spendmate.app.widget.BubbleService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("transactions", "Transactions", Icons.Filled.List),
    Tab("savings", "Savings", Icons.Filled.Savings),
    Tab("reports", "Reports", Icons.Filled.BarChart),
    Tab("settings", "Settings", Icons.Filled.Settings)
)

class MainActivity : FragmentActivity() {
    private val viewModel: SpendMateViewModel by viewModels()
    private lateinit var backupManager: BackupManager
    private val app get() = application as SpendMateApp

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
        uri ?: return@registerForActivityResult
        val kind = pendingExport
        lifecycleScope.launch(Dispatchers.IO) {
            val dash = viewModel.dashboard.value
            val currency = viewModel.settings.value?.currency ?: "AED"
            when (kind) {
                "json" -> backupManager.exportJson(uri)
                "csv" -> backupManager.exportCsv(uri, currency)
                "pdf" -> backupManager.exportPdf(uri, currency, dash.spentMonthMinor, dash.incomeMonthMinor)
            }
        }
    }
    private var pendingExport: String = "json"

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@registerForActivityResult
        lifecycleScope.launch(Dispatchers.IO) {
            backupManager.importJson(uri)
            withContext(Dispatchers.Main) { viewModel.settings.value?.let { viewModel.refreshDashboard(it) } }
        }
    }

    private val overlayLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && AndroidSettings.canDrawOverlays(this)) {
            setBubbleEnabled(true)
        }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        backupManager = BackupManager(this)

        // UMP consent on launch; ads only when permitted.
        lifecycleScope.launch {
            app.consentManager.updateAndShowIfRequired(this@MainActivity)
            app.setCanRequestAds(app.consentManager.canRequestAds())
            if (app.canRequestAds) {
                AdManager.preloadInterstitial(this@MainActivity, true, BuildConfig.DEBUG)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val settings by viewModel.settings.collectAsState()
            val s = settings
            if (s == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Loading…") }
                return@setContent
            }
            SpendMateTheme(themeMode = s.themeMode) {
                if (!s.onboardingDone) {
                    OnboardingScreen(onFinish = { built ->
                        viewModel.updateSettings { built }
                    })
                } else if (s.pinHash.isNotEmpty() && !unlocked) {
                    PinUnlockScreen(
                        settings = s,
                        onUnlocked = { unlocked = true },
                        activity = this
                    )
                } else {
                    MainScaffold(s)
                }
            }
        }
    }

    private var unlocked: Boolean by androidx.compose.runtime.mutableStateOf(false)

    private fun setBubbleEnabled(enabled: Boolean) {
        viewModel.updateSettings { it.copy(bubbleEnabled = enabled) }
        if (enabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !AndroidSettings.canDrawOverlays(this)) {
                overlayLauncher.launch(
                    Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
            } else {
                startService(Intent(this, BubbleService::class.java))
            }
        } else {
            stopService(Intent(this, BubbleService::class.java))
        }
    }

    @Composable
    private fun MainScaffold(s: AppSettings) {
        val navController = rememberNavController()
        val dashboard by viewModel.dashboard.collectAsState()
        val recent by viewModel.recentTransactions.collectAsState(initial = emptyList())
        val allTx by viewModel.let { (application as SpendMateApp).repository.allTransactions }
            .collectAsState(initial = emptyList())
        val categories by viewModel.categories.collectAsState(initial = emptyList())
        val goals by viewModel.savingsGoals.collectAsState(initial = emptyList())
        val categoryNames = remember(categories) { categories.associate { it.id to it.name } }
        val snackbarHost = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        var balances by remember { mutableStateOf<Map<Long, Long>>(emptyMap()) }

        LaunchedEffect(goals) {
            val map = mutableMapOf<Long, Long>()
            goals.forEach { map[it.id] = viewModel.goalBalance(it.id) }
            balances = map
        }
        LaunchedEffect(Unit) {
            viewModel.messages.collect { message ->
                val result = snackbarHost.showSnackbar(
                    message = message,
                    actionLabel = if (message.contains("Undo")) "Undo" else null,
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete()
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHost) },
            bottomBar = {
                val entry by navController.currentBackStackEntryAsState()
                val route = entry?.destination?.route ?: "home"
                NavigationBar {
                    TABS.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                // Interstitial only at a natural break: leaving Reports.
                                if (route == "reports" && tab.route != "reports") {
                                    AdManager.maybeShowInterstitial(this@MainActivity, app.canRequestAds)
                                }
                                navController.navigate(tab.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier.padding(padding)
            ) {
                composable("home") {
                    HomeScreen(
                        dashboard = dashboard,
                        currency = s.currency,
                        recent = recent,
                        categoryNames = categoryNames,
                        onQuickAdd = { viewModel.quickAdd(it) },
                        onDelete = { viewModel.deleteTransaction(it) }
                    )
                }
                composable("transactions") {
                    Column {
                        TransactionsScreen(
                            transactions = allTx,
                            categoryNames = categoryNames,
                            currency = s.currency,
                            onDelete = { viewModel.deleteTransaction(it) },
                            onUpdate = { tx ->
                                scope.launch {
                                    (application as SpendMateApp).repository.updateTransaction(tx)
                                    viewModel.refreshDashboard(s)
                                }
                            },
                            onExportCsv = { pendingExport = "csv"; exportLauncher.launch("spendmate-transactions.csv") },
                            onExportPdf = { pendingExport = "pdf"; exportLauncher.launch("spendmate-report.pdf") },
                            modifier = Modifier.weight(1f)
                        )
                        // Banner lives at the bottom of transaction history — never near Add.
                        AdManager.BannerAd(app.canRequestAds, BuildConfig.DEBUG)
                    }
                }
                composable("savings") {
                    SavingsScreen(
                        goals = goals,
                        balances = balances,
                        currency = s.currency,
                        onAddGoal = { name, target ->
                            scope.launch {
                                (application as SpendMateApp).repository.addSavingsGoal(name, target, null)
                            }
                        },
                        onTransfer = { goalId, amount ->
                            viewModel.transferToSavings(goalId, amount)
                            scope.launch {
                                balances = balances + (goalId to viewModel.goalBalance(goalId))
                            }
                        }
                    )
                }
                composable("reports") {
                    Column {
                        ReportsScreen(
                            transactions = allTx,
                            categoryNames = categoryNames,
                            currency = s.currency,
                            dailyLimitMinor = dashboard.dailyLimitMinor,
                            modifier = Modifier.weight(1f)
                        )
                        AdManager.BannerAd(app.canRequestAds, BuildConfig.DEBUG)
                    }
                }
                composable("settings") {
                    SettingsScreen(
                        settings = s,
                        onUpdate = { newSettings -> viewModel.updateSettings { newSettings } },
                        onExportBackup = { pendingExport = "json"; exportLauncher.launch("spendmate-backup.json") },
                        onImportBackup = { importLauncher.launch(arrayOf("application/json")) },
                        onDeleteAll = {
                            scope.launch(Dispatchers.IO) {
                                AppDatabase.get(this@MainActivity).clearAllTables()
                                viewModel.updateSettings { AppSettings(onboardingDone = false) }
                            }
                        },
                        onShowPrivacyOptions = {
                            app.consentManager.showPrivacyOptions(this@MainActivity) {
                                app.setCanRequestAds(app.consentManager.canRequestAds())
                            }
                        },
                        onToggleBubble = { setBubbleEnabled(it) },
                        onSetPin = { pin ->
                            val salt = AppLock.newSaltHex()
                            val hash = AppLock.hashPin(pin, salt)
                            viewModel.updateSettings { it.copy(pinHash = hash, pinSalt = salt) }
                        }
                    )
                }
            }
        }
    }

    @Composable
    private fun PinUnlockScreen(settings: AppSettings, onUnlocked: () -> Unit, activity: FragmentActivity) {
        var pin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf(false) }
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
        ) {
            Text("SpendMate is locked", modifier = Modifier.padding(bottom = 16.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6) },
                label = { Text("Enter PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
            )
            if (error) Text("Wrong PIN — try again", color = androidx.compose.ui.graphics.Color.Red)
            Button(
                onClick = {
                    if (AppLock.verify(pin, settings.pinSalt, settings.pinHash)) onUnlocked()
                    else error = true
                },
                modifier = Modifier.padding(top = 12.dp)
            ) { Text("Unlock") }
            if (settings.biometricEnabled && AppLock.canUseBiometric(activity)) {
                Button(
                    onClick = {
                        AppLock.promptBiometric(activity, onSuccess = onUnlocked, onFailure = {})
                    },
                    modifier = Modifier.padding(top = 8.dp)
                ) { Text("Use biometric") }
            }
        }
    }
}
