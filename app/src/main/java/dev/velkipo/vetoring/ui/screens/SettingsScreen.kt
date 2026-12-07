package dev.velkipo.vetoring.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.velkipo.vetoring.BuildConfig
import dev.velkipo.vetoring.R
import dev.velkipo.vetoring.core.locale.AppLocaleOption
import dev.velkipo.vetoring.core.permissions.OemVendor
import dev.velkipo.vetoring.core.permissions.SystemHealthState
import dev.velkipo.vetoring.ui.components.SplitChoiceOption
import dev.velkipo.vetoring.ui.components.StatusPill
import dev.velkipo.vetoring.ui.components.VrCard
import dev.velkipo.vetoring.ui.components.VrFilterChip
import dev.velkipo.vetoring.ui.components.VrSplitChoiceRow
import dev.velkipo.vetoring.ui.components.VrSwitch
import dev.velkipo.vetoring.ui.theme.LocalVetoRingSemantics
import java.util.Locale

enum class SettingsSubPage {
    MAIN,
    PERMISSIONS,
    BATTERY
}

@Composable
fun SettingsScreen(
    subPage: SettingsSubPage,
    onSubPageChange: (SettingsSubPage) -> Unit,
    healthState: SystemHealthState,
    hasOemAutostartScreen: Boolean,
    useDynamicColor: Boolean,
    availableLocales: List<AppLocaleOption>,
    selectedLocaleTag: String?,
    historyRetentionDays: Int,
    hasCallHistory: Boolean,
    debugLoggingEnabled: Boolean,
    debugLogBytes: Long,
    onRequestRole: () -> Unit,
    onRequestPhonePermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenOemAutostart: () -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectLocale: (String?) -> Unit,
    onChangeHistoryRetentionDays: (Int) -> Unit,
    onClearHistory: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onReopenOnboarding: () -> Unit,
    onToggleDebugLogging: (Boolean) -> Unit,
    onExportDebugLog: () -> Unit,
    onShareDebugLog: () -> Unit,
    onFactoryReset: () -> Unit
) {
    BackHandler(enabled = subPage != SettingsSubPage.MAIN) {
        onSubPageChange(SettingsSubPage.MAIN)
    }

    var showResetConfirm by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    Crossfade(targetState = subPage, label = "settingsSubPage") { page ->
        when (page) {
            SettingsSubPage.MAIN -> SettingsMainContent(
                healthState = healthState,
                useDynamicColor = useDynamicColor,
                availableLocales = availableLocales,
                selectedLocaleTag = selectedLocaleTag,
                historyRetentionDays = historyRetentionDays,
                hasCallHistory = hasCallHistory,
                debugLoggingEnabled = debugLoggingEnabled,
                debugLogBytes = debugLogBytes,
                onOpenPermissions = { onSubPageChange(SettingsSubPage.PERMISSIONS) },
                onOpenBattery = { onSubPageChange(SettingsSubPage.BATTERY) },
                onToggleDynamicColor = onToggleDynamicColor,
                onOpenLanguagePicker = { showLanguageDialog = true },
                onChangeHistoryRetentionDays = onChangeHistoryRetentionDays,
                onRequestClearHistory = { showClearHistoryConfirm = true },
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onReopenOnboarding = onReopenOnboarding,
                onToggleDebugLogging = onToggleDebugLogging,
                onExportDebugLog = onExportDebugLog,
                onShareDebugLog = onShareDebugLog,
                onRequestReset = { showResetConfirm = true }
            )

            SettingsSubPage.PERMISSIONS -> SettingsPermissionsContent(
                healthState = healthState,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) },
                onRequestRole = onRequestRole,
                onRequestPhonePermission = onRequestPhonePermission,
                onRequestContactsPermission = onRequestContactsPermission,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onOpenAppDetails = onOpenAppDetails
            )

            SettingsSubPage.BATTERY -> SettingsBatteryContent(
                healthState = healthState,
                hasOemAutostartScreen = hasOemAutostartScreen,
                onBack = { onSubPageChange(SettingsSubPage.MAIN) },
                onOpenBatterySettings = onOpenBatterySettings,
                onOpenAppDetails = onOpenAppDetails,
                onOpenOemAutostart = onOpenOemAutostart
            )
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            availableLocales = availableLocales,
            selectedLocaleTag = selectedLocaleTag,
            onSelectLocale = { tag ->
                showLanguageDialog = false
                onSelectLocale(tag)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = stringResource(R.string.history_clear_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.history_clear_confirm_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearHistoryConfirm = false
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(stringResource(R.string.diag_clear_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) {
                    Text(
                        text = stringResource(R.string.wizard_cancel_btn),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = stringResource(R.string.settings_reset_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_reset_confirm_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFactoryReset()
                        showResetConfirm = false
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.settings_reset_confirm_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(
                        text = stringResource(R.string.wizard_cancel_btn),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }
}

@Composable
private fun SettingsMainContent(
    healthState: SystemHealthState,
    useDynamicColor: Boolean,
    availableLocales: List<AppLocaleOption>,
    selectedLocaleTag: String?,
    historyRetentionDays: Int,
    hasCallHistory: Boolean,
    debugLoggingEnabled: Boolean,
    debugLogBytes: Long,
    onOpenPermissions: () -> Unit,
    onOpenBattery: () -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onChangeHistoryRetentionDays: (Int) -> Unit,
    onRequestClearHistory: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onReopenOnboarding: () -> Unit,
    onToggleDebugLogging: (Boolean) -> Unit,
    onExportDebugLog: () -> Unit,
    onShareDebugLog: () -> Unit,
    onRequestReset: () -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val optionalTotal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 3 else 2
    val optionalGranted = listOfNotNull(
        healthState.hasPhoneStatePermission,
        healthState.hasContactsPermission,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) healthState.hasNotificationPermission else null
    ).count { it }
    val batteryProtected = healthState.isIgnoringBatteryOptimizations && healthState.isAutoRevokeWhitelisted

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Sub-pages: Permissions & Battery
        SettingsNavigationCard(
            icon = Icons.Outlined.VerifiedUser,
            title = stringResource(R.string.settings_permissions_nav_title),
            subtitle = if (healthState.isCallScreeningRoleHeld) {
                stringResource(R.string.settings_permissions_summary_ok, optionalGranted, optionalTotal)
            } else {
                stringResource(R.string.settings_permissions_summary_missing)
            },
            pillText = stringResource(
                if (healthState.isCallScreeningRoleHeld) R.string.perm_status_granted else R.string.perm_status_missing
            ),
            pillAccent = if (healthState.isCallScreeningRoleHeld) semantics.allow else semantics.veto,
            pillContainer = if (healthState.isCallScreeningRoleHeld) semantics.allowContainer else semantics.vetoContainer,
            onClick = onOpenPermissions
        )

        SettingsNavigationCard(
            icon = Icons.Outlined.BatteryChargingFull,
            title = stringResource(R.string.settings_battery_nav_title),
            subtitle = stringResource(R.string.settings_battery_nav_summary),
            pillText = stringResource(
                if (batteryProtected) R.string.settings_battery_status_ok else R.string.settings_battery_status_review
            ),
            pillAccent = if (batteryProtected) semantics.allow else semantics.warn,
            pillContainer = if (batteryProtected) semantics.allowContainer else semantics.warnContainer,
            onClick = onOpenBattery
        )

        // Appearance, Theme & Language section
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_appearance_section),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        VrCard {
            Text(
                text = stringResource(R.string.settings_dynamic_color_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_dynamic_color_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VrSplitChoiceRow(
                    options = listOf(
                        SplitChoiceOption(
                            value = false,
                            label = stringResource(R.string.settings_dynamic_color_palette_vetoring),
                            accentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        SplitChoiceOption(
                            value = true,
                            label = stringResource(R.string.settings_dynamic_color_palette_system),
                            accentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ),
                    selected = useDynamicColor,
                    onSelect = onToggleDynamicColor
                )
            } else {
                Text(
                    text = stringResource(R.string.settings_dynamic_color_android12_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val currentLocaleLabel = availableLocales
            .firstOrNull { it.languageTag.equals(selectedLocaleTag, ignoreCase = true) }
            ?.nativeLabel
            ?: stringResource(R.string.settings_language_system)

        Surface(
            onClick = onOpenLanguagePicker,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Translate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_language_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = currentLocaleLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // History Retention section
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_history_section),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        VrCard {
            Text(
                text = stringResource(R.string.settings_retention_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_retention_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            val retentionChoices = listOf(
                7 to R.string.settings_retention_7d,
                30 to R.string.settings_retention_30d,
                90 to R.string.settings_retention_90d,
                365 to R.string.settings_retention_1y,
                0 to R.string.settings_retention_unlimited
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                retentionChoices.forEach { (days, labelRes) ->
                    VrFilterChip(
                        label = stringResource(labelRes),
                        selected = historyRetentionDays == days,
                        onClick = { onChangeHistoryRetentionDays(days) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onRequestClearHistory,
                enabled = hasCallHistory,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    1.dp,
                    if (hasCallHistory) semantics.veto.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.settings_clear_history_btn),
                    color = if (hasCallHistory) semantics.veto else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Local JSON Backup section
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_backup_section),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        VrCard {
            Text(
                text = stringResource(R.string.settings_backup_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_backup_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExportBackup,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.settings_backup_export_btn),
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onImportBackup,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.settings_backup_import_btn),
                        maxLines = 1
                    )
                }
            }
        }

        // Debug Logging section
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_debug_section),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        VrCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_debug_toggle_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_debug_toggle_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VrSwitch(
                    checked = debugLoggingEnabled,
                    onCheckedChange = onToggleDebugLogging
                )
            }

            if (debugLoggingEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                val formattedSize = if (debugLogBytes < 1024) {
                    "$debugLogBytes B"
                } else {
                    String.format(Locale.US, "%.1f KB", debugLogBytes / 1024.0)
                }
                Text(
                    text = stringResource(R.string.settings_debug_size_format, formattedSize),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onExportDebugLog,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.settings_debug_export_btn))
                    }
                    OutlinedButton(
                        onClick = onShareDebugLog,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_debug_share_btn),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Data & Reset section
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_reset_section),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        VrCard {
            Text(
                text = stringResource(R.string.settings_reset_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_reset_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onRequestReset,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, semantics.veto.copy(alpha = 0.6f))
            ) {
                Text(
                    text = stringResource(R.string.settings_reset_btn),
                    color = semantics.veto
                )
            }
        }

        // About section
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_about_section),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        VrCard {
            Text(
                text = stringResource(
                    R.string.about_version_format,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE
                ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.about_privacy_summary),
                style = MaterialTheme.typography.bodySmall,
                color = semantics.allow
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onReopenOnboarding,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.settings_reopen_onboarding_btn))
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://vetoring.app/"))
                    runCatching { context.startActivity(intent) }
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.Language,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.settings_website_btn))
            }
        }
    }
}

@Composable
private fun LanguagePickerDialog(
    availableLocales: List<AppLocaleOption>,
    selectedLocaleTag: String?,
    onSelectLocale: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val options: List<Pair<String?, String>> = listOf(
        null to stringResource(R.string.settings_language_system)
    ) + availableLocales.map { it.languageTag to it.nativeLabel }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.settings_language_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_language_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(options, key = { it.first ?: "__system__" }) { (tag, label) ->
                        val isSelected = if (tag == null) {
                            selectedLocaleTag == null
                        } else {
                            selectedLocaleTag.equals(tag, ignoreCase = true)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectLocale(tag) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectLocale(tag) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.wizard_cancel_btn),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun SettingsPermissionsContent(
    healthState: SystemHealthState,
    onBack: () -> Unit,
    onRequestRole: () -> Unit,
    onRequestPhonePermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAppDetails: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsSubPageHeader(
            title = stringResource(R.string.settings_permissions_nav_title),
            subtitle = stringResource(R.string.settings_permissions_section),
            onBack = onBack
        )

        PermissionCard(
            title = stringResource(R.string.perm_role_title),
            description = if (healthState.isCallScreeningRoleAvailable) {
                stringResource(R.string.perm_role_desc)
            } else {
                stringResource(R.string.perm_role_unavailable)
            },
            granted = healthState.isCallScreeningRoleHeld,
            required = true,
            enabled = healthState.isCallScreeningRoleAvailable,
            onAction = onRequestRole
        )

        PermissionCard(
            title = stringResource(R.string.perm_phone_title),
            description = stringResource(R.string.perm_phone_desc),
            granted = healthState.hasPhoneStatePermission,
            required = false,
            onAction = if (healthState.hasPhoneStatePermission) onOpenAppDetails else onRequestPhonePermission,
            actionLabel = if (healthState.hasPhoneStatePermission) {
                stringResource(R.string.perm_action_open_settings)
            } else {
                stringResource(R.string.perm_action_configure)
            }
        )

        PermissionCard(
            title = stringResource(R.string.perm_contacts_title),
            description = stringResource(R.string.perm_contacts_desc),
            granted = healthState.hasContactsPermission,
            required = false,
            onAction = if (healthState.hasContactsPermission) onOpenAppDetails else onRequestContactsPermission,
            actionLabel = if (healthState.hasContactsPermission) {
                stringResource(R.string.perm_action_open_settings)
            } else {
                stringResource(R.string.perm_action_configure)
            }
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermissionCard(
                title = stringResource(R.string.perm_notif_title),
                description = stringResource(R.string.perm_notif_desc),
                granted = healthState.hasNotificationPermission,
                required = false,
                onAction = if (healthState.hasNotificationPermission) onOpenAppDetails else onRequestNotificationPermission,
                actionLabel = if (healthState.hasNotificationPermission) {
                    stringResource(R.string.perm_action_open_settings)
                } else {
                    stringResource(R.string.perm_action_configure)
                }
            )
        }
    }
}

@Composable
private fun SettingsBatteryContent(
    healthState: SystemHealthState,
    hasOemAutostartScreen: Boolean,
    onBack: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenOemAutostart: () -> Unit
) {
    val semantics = LocalVetoRingSemantics.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsSubPageHeader(
            title = stringResource(R.string.settings_battery_nav_title),
            subtitle = stringResource(R.string.settings_battery_section),
            onBack = onBack
        )

        // 1. Battery optimization
        SystemCheckCard(
            title = stringResource(R.string.battery_status_title),
            pillText = stringResource(
                if (healthState.isIgnoringBatteryOptimizations) {
                    R.string.battery_status_unrestricted
                } else {
                    R.string.battery_status_restricted
                }
            ),
            pillAccent = if (healthState.isIgnoringBatteryOptimizations) semantics.allow else semantics.warn,
            pillContainer = if (healthState.isIgnoringBatteryOptimizations) semantics.allowContainer else semantics.warnContainer,
            description = stringResource(R.string.battery_card_desc),
            buttonLabel = stringResource(R.string.battery_open_settings),
            highlightAction = !healthState.isIgnoringBatteryOptimizations,
            onAction = onOpenBatterySettings
        )

        // 2. Unused app pause / auto-revoke
        SystemCheckCard(
            title = stringResource(R.string.unused_app_status_title),
            pillText = stringResource(
                if (healthState.isAutoRevokeWhitelisted) {
                    R.string.unused_app_status_protected
                } else {
                    R.string.unused_app_status_at_risk
                }
            ),
            pillAccent = if (healthState.isAutoRevokeWhitelisted) semantics.allow else semantics.warn,
            pillContainer = if (healthState.isAutoRevokeWhitelisted) semantics.allowContainer else semantics.warnContainer,
            description = stringResource(R.string.unused_app_hint),
            buttonLabel = stringResource(R.string.battery_open_app_info),
            highlightAction = !healthState.isAutoRevokeWhitelisted,
            onAction = onOpenAppDetails
        )

        // 3. OEM background autostart (cannot be queried via Android API)
        SystemCheckCard(
            title = stringResource(R.string.oem_autostart_card_title),
            pillText = stringResource(R.string.oem_autostart_status_manual),
            pillAccent = MaterialTheme.colorScheme.onSurfaceVariant,
            pillContainer = MaterialTheme.colorScheme.surfaceContainerHigh,
            subtitle = stringResource(R.string.oem_detected_format, healthState.manufacturerName),
            description = "${oemGuideText(healthState.oemVendor)}\n\n${stringResource(R.string.oem_autostart_unreadable_note)}",
            buttonLabel = stringResource(
                if (hasOemAutostartScreen) R.string.oem_autostart_btn else R.string.battery_open_app_info
            ),
            highlightAction = false,
            onAction = if (hasOemAutostartScreen) onOpenOemAutostart else onOpenAppDetails
        )
    }
}

@Composable
private fun SettingsSubPageHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.settings_back_desc),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsNavigationCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    pillText: String,
    pillAccent: Color,
    pillContainer: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = pillText,
                accentColor = pillAccent,
                containerColor = pillContainer
            )
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SystemCheckCard(
    title: String,
    pillText: String,
    pillAccent: Color,
    pillContainer: Color,
    description: String,
    buttonLabel: String,
    highlightAction: Boolean,
    onAction: () -> Unit,
    subtitle: String? = null
) {
    VrCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            StatusPill(
                label = pillText,
                accentColor = pillAccent,
                containerColor = pillContainer
            )
        }
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onAction,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(
                1.dp,
                if (highlightAction) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Text(
                text = buttonLabel,
                color = if (highlightAction) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    required: Boolean,
    enabled: Boolean = true,
    actionLabel: String = stringResource(R.string.perm_action_configure),
    onAction: () -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    val pillText = when {
        granted -> stringResource(R.string.perm_status_granted)
        required -> stringResource(R.string.perm_status_missing)
        else -> stringResource(R.string.perm_status_optional)
    }
    val pillAccent: Color
    val pillContainer: Color
    when {
        granted -> {
            pillAccent = semantics.allow
            pillContainer = semantics.allowContainer
        }
        required -> {
            pillAccent = semantics.veto
            pillContainer = semantics.vetoContainer
        }
        else -> {
            pillAccent = MaterialTheme.colorScheme.onSurfaceVariant
            pillContainer = MaterialTheme.colorScheme.surfaceContainerHigh
        }
    }

    VrCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                label = pillText,
                accentColor = pillAccent,
                containerColor = pillContainer
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!granted || !required) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onAction,
                enabled = enabled,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    1.dp,
                    if (required && !granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Text(
                    text = actionLabel,
                    color = if (required && !granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun oemGuideText(vendor: OemVendor): String = when (vendor) {
    OemVendor.XIAOMI -> stringResource(R.string.oem_guide_xiaomi)
    OemVendor.SAMSUNG -> stringResource(R.string.oem_guide_samsung)
    OemVendor.OPPO_REALME_ONEPLUS -> stringResource(R.string.oem_guide_oppo)
    OemVendor.VIVO_IQOO -> stringResource(R.string.oem_guide_vivo)
    OemVendor.HUAWEI_HONOR -> stringResource(R.string.oem_guide_huawei)
    OemVendor.GENERIC -> stringResource(R.string.oem_guide_generic)
}
