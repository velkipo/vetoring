package dev.velkipo.vetoring

import android.Manifest
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.velkipo.vetoring.core.backup.VetoRingBackup
import dev.velkipo.vetoring.core.locale.AppLocaleManager
import dev.velkipo.vetoring.ui.MainViewModel
import dev.velkipo.vetoring.ui.components.PermissionRationaleDialog
import dev.velkipo.vetoring.ui.components.PermissionRationaleRequest
import dev.velkipo.vetoring.ui.screens.DiagnosticsScreen
import dev.velkipo.vetoring.ui.screens.ListsScreen
import dev.velkipo.vetoring.ui.screens.OnboardingScreen
import dev.velkipo.vetoring.ui.screens.SettingsScreen
import dev.velkipo.vetoring.ui.screens.SettingsSubPage
import dev.velkipo.vetoring.ui.screens.StatusScreen
import dev.velkipo.vetoring.ui.theme.VetoRingTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

private enum class TopTab(
    val labelRes: Int,
    val icon: ImageVector
) {
    STATUS(R.string.nav_status, Icons.Outlined.Shield),
    LISTS(R.string.nav_lists, Icons.Outlined.FilterList),
    DIAGNOSTICS(R.string.nav_diagnostics, Icons.Outlined.History),
    SETTINGS(R.string.nav_settings, Icons.Outlined.Settings)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
            VetoRingTheme(
                darkTheme = isSystemInDarkTheme(),
                dynamicColor = appConfig.useDynamicColor
            ) {
                VetoRingRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun VetoRingRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val healthState by viewModel.healthState.collectAsStateWithLifecycle()
    val simState by viewModel.simState.collectAsStateWithLifecycle()
    val loadedAppConfig by viewModel.loadedAppConfig.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val callHistory by viewModel.callHistory.collectAsStateWithLifecycle()
    val scopeSettingsMap by viewModel.scopeSettingsMap.collectAsStateWithLifecycle()
    val allScheduleWindows by viewModel.allScheduleWindows.collectAsStateWithLifecycle()
    val allListEntries by viewModel.allListEntries.collectAsStateWithLifecycle()
    val contactPhones by viewModel.contactPhones.collectAsStateWithLifecycle()
    val debugLogBytes by viewModel.debugLogBytes.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(TopTab.STATUS) }
    var settingsSubPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }
    val availableLocales = remember(context) { AppLocaleManager.getAvailableLocales(context) }
    var selectedLocaleTag by remember(context) { mutableStateOf(AppLocaleManager.getSelectedLocaleTag(context)) }
    var pendingRationale by remember { mutableStateOf<PermissionRationaleRequest?>(null) }
    var pendingImportBackup by remember { mutableStateOf<VetoRingBackup?>(null) }

    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.toastMessageRes.collect { resId ->
            android.widget.Toast.makeText(
                context,
                context.getString(resId),
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemState()
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshSystemState()
    }

    val exportLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val saved = viewModel.exportDebugLogToUri(uri)
            android.widget.Toast.makeText(
                context,
                context.getString(
                    if (saved) R.string.settings_debug_exported_ok else R.string.settings_debug_exported_err
                ),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    val launchExportDebugLog: () -> Unit = {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US)
            .format(java.util.Date())
        exportLogLauncher.launch("vetoring-debug-$stamp.txt")
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val saved = viewModel.exportBackupToUri(uri)
                android.widget.Toast.makeText(
                    context,
                    context.getString(
                        if (saved) R.string.settings_backup_export_ok else R.string.settings_backup_export_err
                    ),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val parsed = viewModel.parseBackupFromUri(uri)
                parsed.onSuccess { backup ->
                    pendingImportBackup = backup
                }.onFailure {
                    android.widget.Toast.makeText(
                        context,
                        context.getString(R.string.settings_backup_import_err),
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    val launchExportBackup: () -> Unit = {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
            .format(java.util.Date())
        exportBackupLauncher.launch("vetoring-backup-$stamp.json")
    }

    val launchImportBackup: () -> Unit = {
        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    val launchShareDebugLog: () -> Unit = {
        viewModel.appendExportSnapshot("SHARE_INTENT")
        val file = viewModel.debugLogger.getLogFileForShare()
        if (file == null) {
            android.widget.Toast.makeText(
                context,
                context.getString(R.string.settings_debug_exported_err),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        } else {
            runCatching {
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    android.content.Intent.createChooser(
                        shareIntent,
                        context.getString(R.string.settings_debug_share_chooser)
                    )
                )
            }
        }
    }

    val requestRoleWithRationale: () -> Unit = {
        val intent = viewModel.healthManager.createCallScreeningRoleIntent()
        if (intent != null) {
            pendingRationale = PermissionRationaleRequest(
                title = context.getString(R.string.perm_role_title),
                description = context.getString(R.string.perm_role_desc),
                onConfirm = { roleLauncher.launch(intent) }
            )
        }
    }

    val requestPhonePermissionsWithRationale: () -> Unit = {
        pendingRationale = PermissionRationaleRequest(
            title = context.getString(R.string.perm_phone_title),
            description = context.getString(R.string.perm_phone_desc),
            onConfirm = {
                permissionsLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_PHONE_STATE,
                        Manifest.permission.READ_PHONE_NUMBERS
                    )
                )
            }
        )
    }

    val requestContactsWithRationale: () -> Unit = {
        pendingRationale = PermissionRationaleRequest(
            title = context.getString(R.string.perm_contacts_title),
            description = context.getString(R.string.perm_contacts_desc),
            onConfirm = {
                permissionsLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
            }
        )
    }

    val requestNotificationsWithRationale: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingRationale = PermissionRationaleRequest(
                title = context.getString(R.string.perm_notif_title),
                description = context.getString(R.string.perm_notif_desc),
                onConfirm = {
                    permissionsLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                }
            )
        }
    }

    val oemAutostartIntent = remember(healthState.oemVendor) {
        viewModel.healthManager.createOemAutostartIntentOrNull(healthState.oemVendor)
    }
    val openPerAppBatterySettings: () -> Unit = {
        viewModel.healthManager.createPerAppBatterySettingsIntents().firstOrNull { intent ->
            runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }

    val currentLoadedConfig = loadedAppConfig
    when {
        currentLoadedConfig == null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
        }

        !currentLoadedConfig.onboardingCompleted -> {
            Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    OnboardingScreen(
                        healthState = healthState,
                        hasOemAutostartScreen = oemAutostartIntent != null,
                        onRequestRole = requestRoleWithRationale,
                        onRequestPhonePermission = requestPhonePermissionsWithRationale,
                        onRequestContactsPermission = requestContactsWithRationale,
                        onRequestNotificationPermission = requestNotificationsWithRationale,
                        onOpenBatterySettings = openPerAppBatterySettings,
                        onOpenAppDetails = {
                            runCatching {
                                context.startActivity(viewModel.healthManager.createAppDetailsIntent())
                            }
                        },
                        onOpenOemAutostart = {
                            oemAutostartIntent?.let { intent ->
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        onComplete = { viewModel.setOnboardingCompleted(true) }
                    )
                }
            }
        }

        else -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                    ) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 0.dp
                        ) {
                            TopTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab == TopTab.SETTINGS && currentTab == TopTab.SETTINGS) {
                                            settingsSubPage = SettingsSubPage.MAIN
                                        }
                                        currentTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Crossfade(targetState = currentTab, label = "tabCrossfade") { tab ->
                        when (tab) {
                            TopTab.STATUS -> StatusScreen(
                                healthState = healthState,
                                simState = simState,
                                appConfig = appConfig,
                                scopeSettingsMap = scopeSettingsMap,
                                allScheduleWindows = allScheduleWindows,
                                onRequestRole = requestRoleWithRationale,
                                onRequestPhonePermission = requestPhonePermissionsWithRationale,
                                onRequestContactsPermission = requestContactsWithRationale,
                                onRequestNotificationPermission = requestNotificationsWithRationale,
                                onOpenSettingsTab = {
                                    settingsSubPage = when {
                                        !healthState.isCallScreeningRoleHeld -> SettingsSubPage.PERMISSIONS
                                        !healthState.isIgnoringBatteryOptimizations || !healthState.isAutoRevokeWhitelisted -> SettingsSubPage.BATTERY
                                        else -> SettingsSubPage.MAIN
                                    }
                                    currentTab = TopTab.SETTINGS
                                },
                                onToggleGlobalConfig = viewModel::setGlobalConfigEnabled,
                                onCreateSubscriptionProfile = viewModel::createOrEnsureSubscriptionScope,
                                onDeleteSubscriptionProfile = viewModel::deleteSubscriptionScope,
                                onUpdateScopeSettings = viewModel::updateScopeSettings,
                                onAddScheduleWindow = viewModel::addScheduleWindow,
                                onUpdateScheduleWindow = viewModel::updateScheduleWindow,
                                onDeleteScheduleWindow = viewModel::deleteScheduleWindow,
                                onSimulateCall = viewModel::simulateCall
                            )

                            TopTab.LISTS -> ListsScreen(
                                appConfig = appConfig,
                                scopeSettingsMap = scopeSettingsMap,
                                allEntries = allListEntries,
                                callHistory = callHistory,
                                contactPhones = contactPhones,
                                hasContactsPermission = healthState.hasContactsPermission,
                                onToggleSharedLists = viewModel::setGlobalSharedListsEnabled,
                                onAddEntry = viewModel::addListEntry,
                                onDeleteEntry = viewModel::deleteListEntry,
                                onRequestContactsPermission = requestContactsWithRationale,
                                onLoadContactsForImport = viewModel::loadContactsForImport,
                                onImportContacts = viewModel::importContactsToList,
                                onImportHistory = viewModel::importHistoryToList
                            )

                            TopTab.DIAGNOSTICS -> DiagnosticsScreen(
                                history = callHistory,
                                appConfig = appConfig,
                                scopeSettingsMap = scopeSettingsMap,
                                allListEntries = allListEntries,
                                onQuickAddToList = viewModel::quickAddHistoryEntryToList,
                                onRemoveListEntry = viewModel::deleteListEntry,
                                onClear = viewModel::clearHistory
                            )

                            TopTab.SETTINGS -> SettingsScreen(
                                subPage = settingsSubPage,
                                onSubPageChange = { settingsSubPage = it },
                                healthState = healthState,
                                hasOemAutostartScreen = oemAutostartIntent != null,
                                useDynamicColor = appConfig.useDynamicColor,
                                availableLocales = availableLocales,
                                selectedLocaleTag = selectedLocaleTag,
                                historyRetentionDays = appConfig.historyRetentionDays,
                                hasCallHistory = callHistory.isNotEmpty(),
                                debugLoggingEnabled = appConfig.debugLoggingEnabled,
                                debugLogBytes = debugLogBytes,
                                onRequestRole = requestRoleWithRationale,
                                onRequestPhonePermission = requestPhonePermissionsWithRationale,
                                onRequestContactsPermission = requestContactsWithRationale,
                                onRequestNotificationPermission = requestNotificationsWithRationale,
                                onOpenBatterySettings = openPerAppBatterySettings,
                                onOpenAppDetails = {
                                    runCatching {
                                        context.startActivity(viewModel.healthManager.createAppDetailsIntent())
                                    }
                                },
                                onOpenOemAutostart = {
                                    oemAutostartIntent?.let { intent ->
                                        runCatching { context.startActivity(intent) }
                                    }
                                },
                                onToggleDynamicColor = viewModel::setDynamicColorEnabled,
                                onSelectLocale = { tag ->
                                    selectedLocaleTag = tag
                                    val needsManualRecreate = AppLocaleManager.setSelectedLocaleTag(context, tag)
                                    if (needsManualRecreate) {
                                        (context as? Activity)?.recreate()
                                    }
                                },
                                onChangeHistoryRetentionDays = viewModel::setHistoryRetentionDays,
                                onClearHistory = viewModel::clearHistory,
                                onExportBackup = launchExportBackup,
                                onImportBackup = launchImportBackup,
                                onReopenOnboarding = { viewModel.setOnboardingCompleted(false) },
                                onToggleDebugLogging = viewModel::setDebugLoggingEnabled,
                                onExportDebugLog = launchExportDebugLog,
                                onShareDebugLog = launchShareDebugLog,
                                onFactoryReset = viewModel::factoryReset
                            )
                        }
                    }
                }
            }
        }
    }

    pendingImportBackup?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingImportBackup = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = stringResource(R.string.settings_backup_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                val scopesText = pluralStringResource(
                    R.plurals.backup_count_scopes,
                    backup.scopeSettings.size,
                    backup.scopeSettings.size
                )
                val schedulesText = pluralStringResource(
                    R.plurals.backup_count_schedules,
                    backup.scheduleWindows.size,
                    backup.scheduleWindows.size
                )
                val entriesText = pluralStringResource(
                    R.plurals.backup_count_list_entries,
                    backup.listEntries.size,
                    backup.listEntries.size
                )
                Text(
                    text = stringResource(
                        R.string.settings_backup_confirm_body,
                        scopesText,
                        schedulesText,
                        entriesText
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.applyImportedBackup(backup)
                        pendingImportBackup = null
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(stringResource(R.string.settings_backup_confirm_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportBackup = null }) {
                    Text(
                        text = stringResource(R.string.wizard_cancel_btn),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }

    pendingRationale?.let { request ->
        PermissionRationaleDialog(
            request = request,
            onDismiss = { pendingRationale = null }
        )
    }
}
