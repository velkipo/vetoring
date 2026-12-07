package dev.velkipo.vetoring.ui.screens

import android.app.TimePickerDialog
import android.widget.NumberPicker
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.velkipo.vetoring.R
import dev.velkipo.vetoring.core.data.db.AppConfigEntity
import dev.velkipo.vetoring.core.data.db.FilterMode
import dev.velkipo.vetoring.core.data.db.ScheduleWindowEntity
import dev.velkipo.vetoring.core.data.db.ScopeIds
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import dev.velkipo.vetoring.core.data.db.VetoAction
import dev.velkipo.vetoring.core.permissions.SystemHealthState
import dev.velkipo.vetoring.core.screening.CallScreeningEngine
import dev.velkipo.vetoring.core.screening.ScreeningDecision
import dev.velkipo.vetoring.core.telephony.SimDiscoveryState
import dev.velkipo.vetoring.ui.components.SplitChoiceOption
import dev.velkipo.vetoring.ui.components.StatusPill
import dev.velkipo.vetoring.ui.components.VrCard
import dev.velkipo.vetoring.ui.components.VrFilterChip
import dev.velkipo.vetoring.ui.components.VrSplitChoiceRow
import dev.velkipo.vetoring.ui.components.VrSwitch
import dev.velkipo.vetoring.ui.components.formatScopeDisplayName
import dev.velkipo.vetoring.ui.components.formatScreeningReason
import dev.velkipo.vetoring.ui.components.rememberVerdictStyle
import dev.velkipo.vetoring.ui.components.simAccentColor
import dev.velkipo.vetoring.ui.components.vrExpressiveSizeSpring
import dev.velkipo.vetoring.ui.theme.LocalVetoRingSemantics
import dev.velkipo.vetoring.ui.theme.TabularNumberStyle
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.util.Locale

@Composable
fun StatusScreen(
    healthState: SystemHealthState,
    simState: SimDiscoveryState,
    appConfig: AppConfigEntity,
    scopeSettingsMap: Map<String, ScopeSettingsEntity>,
    allScheduleWindows: List<ScheduleWindowEntity>,
    onRequestRole: () -> Unit,
    onRequestPhonePermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onToggleGlobalConfig: (Boolean) -> Unit,
    onCreateSubscriptionProfile: (Int) -> Unit,
    onDeleteSubscriptionProfile: (String) -> Unit,
    onUpdateScopeSettings: (scopeId: String, (ScopeSettingsEntity) -> ScopeSettingsEntity) -> Unit,
    onAddScheduleWindow: (scopeId: String) -> Unit,
    onUpdateScheduleWindow: (ScheduleWindowEntity) -> Unit,
    onDeleteScheduleWindow: (Long) -> Unit,
    onSimulateCall: (
        rawNumber: String,
        isHiddenNumber: Boolean,
        slotIndex: Int?,
        subscriptionId: Int?,
        isInContacts: Boolean,
        hasRecentRepeatCall: Boolean,
        simulatedDayOfWeek: DayOfWeek,
        simulatedMinuteOfDay: Int
    ) -> ScreeningDecision
) {
    val context = LocalContext.current
    val semantics = LocalVetoRingSemantics.current
    val scrollState = rememberScrollState()

    val eSimScopes = remember(scopeSettingsMap) {
        scopeSettingsMap.keys.filter { ScopeIds.isSubscriptionScope(it) }.sorted()
    }
    val visibleScopes = remember(appConfig.useGlobalConfigForAllSims, eSimScopes) {
        if (appConfig.useGlobalConfigForAllSims) {
            listOf(ScopeIds.GLOBAL)
        } else {
            listOf(ScopeIds.SIM_1, ScopeIds.SIM_2) + eSimScopes
        }
    }

    var selectedScopeId by remember {
        mutableStateOf(if (appConfig.useGlobalConfigForAllSims) ScopeIds.GLOBAL else ScopeIds.SIM_1)
    }

    LaunchedEffect(visibleScopes) {
        if (selectedScopeId !in visibleScopes) {
            selectedScopeId = visibleScopes.first()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Veto",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Ring",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Persistent Health / Onboarding Banner
        if (!healthState.isCallScreeningRoleHeld) {
            VrCard(
                borderColor = semantics.veto.copy(alpha = 0.55f),
                backgroundColor = semantics.vetoContainer.copy(alpha = 0.7f)
            ) {
                Text(
                    text = stringResource(R.string.onboarding_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.onboarding_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRequestRole,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_start_btn),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else if (healthState.needsAttention) {
            VrCard(
                borderColor = semantics.warn.copy(alpha = 0.5f),
                backgroundColor = semantics.warnContainer.copy(alpha = 0.7f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = semantics.warn,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.health_card_title_warning),
                        style = MaterialTheme.typography.titleSmall,
                        color = semantics.warn
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.health_card_desc_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenSettingsTab,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, semantics.warn.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = stringResource(R.string.health_fix_button),
                        color = semantics.warn
                    )
                }
            }
        } else {
            VrCard(
                borderColor = semantics.allow.copy(alpha = 0.45f),
                backgroundColor = semantics.allowContainer.copy(alpha = 0.7f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = semantics.allow,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.health_card_title_ok),
                        style = MaterialTheme.typography.titleSmall,
                        color = semantics.allow
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.health_card_desc_ok),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Global Rule Mode Switch (hides per-SIM when ON; hides Global when OFF)
        VrCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.global_config_toggle_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            if (appConfig.useGlobalConfigForAllSims) {
                                R.string.global_config_toggle_desc_on
                            } else {
                                R.string.global_config_toggle_desc_off
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VrSwitch(
                    checked = appConfig.useGlobalConfigForAllSims,
                    onCheckedChange = { enabled ->
                        onToggleGlobalConfig(enabled)
                        selectedScopeId = if (enabled) ScopeIds.GLOBAL else ScopeIds.SIM_1
                    }
                )
            }
        }

        // Detected SIMs Card & Per-SIM / eSIM Scope Tabs ONLY shown when Global mode is OFF
        AnimatedVisibility(
            visible = !appConfig.useGlobalConfigForAllSims,
            enter = expandVertically(animationSpec = vrExpressiveSizeSpring()) + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                VrCard {
                    Text(
                        text = stringResource(R.string.sims_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    when (simState) {
                        SimDiscoveryState.PermissionMissing -> {
                            Text(
                                text = stringResource(R.string.sims_permission_needed_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = semantics.warn
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.sims_permission_needed_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onRequestPhonePermission,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, semantics.sim1.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = stringResource(R.string.sims_grant_permission_btn),
                                    color = semantics.sim1
                                )
                            }
                        }

                        is SimDiscoveryState.Ready -> {
                            if (simState.sims.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.sims_none_found),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    simState.sims.forEach { sim ->
                                        val accent = simAccentColor(sim.slotIndex)
                                        val subScopeId = ScopeIds.forSubscription(sim.subscriptionId)
                                        val hasSubProfile = scopeSettingsMap.containsKey(subScopeId)
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.SimCard,
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "${stringResource(R.string.scope_sim_slot_format, sim.slotIndex + 1)} · ${sim.displayName}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    StatusPill(
                                                        label = stringResource(
                                                            if (sim.isEmbedded) R.string.scope_esim_badge else R.string.scope_physical_badge
                                                        ),
                                                        accentColor = accent,
                                                        containerColor = accent.copy(alpha = 0.14f)
                                                    )
                                                    if (sim.isEmbedded) {
                                                        Surface(
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = accent.copy(alpha = 0.16f),
                                                            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                                                            modifier = Modifier.clickable {
                                                                if (!hasSubProfile) {
                                                                    onCreateSubscriptionProfile(sim.subscriptionId)
                                                                }
                                                                selectedScopeId = subScopeId
                                                            }
                                                        ) {
                                                            Text(
                                                                text = if (hasSubProfile) {
                                                                    stringResource(R.string.esim_profile_badge, sim.subscriptionId)
                                                                } else {
                                                                    stringResource(R.string.esim_link_btn)
                                                                },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = accent,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visibleScopes.forEach { scopeId ->
                        val accent = scopeAccentColor(scopeId)
                        val label = scopeLabel(scopeId)
                        VrFilterChip(
                            label = label,
                            selected = selectedScopeId == scopeId,
                            accentColor = accent,
                            modifier = Modifier.width(108.dp),
                            onClick = { selectedScopeId = scopeId }
                        )
                    }
                }
            }
        }

        val currentScopeLabel = scopeLabel(selectedScopeId)
        val activeSettings = scopeSettingsMap[selectedScopeId] ?: ScopeSettingsEntity(scopeId = selectedScopeId)
        val scopeWindows = remember(allScheduleWindows, selectedScopeId) {
            allScheduleWindows.filter { it.scopeId == selectedScopeId }
        }

        // Main Rule Configuration Card
        VrCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.scope_preview_title, currentScopeLabel),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (ScopeIds.isSubscriptionScope(selectedScopeId)) {
                    TextButton(onClick = {
                        onDeleteSubscriptionProfile(selectedScopeId)
                        selectedScopeId = ScopeIds.SIM_1
                    }) {
                        Text(
                            text = stringResource(R.string.esim_unlink_btn),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            val isFilterActive = activeSettings.filterMode != FilterMode.DISABLED
            val effectiveWhitelist = activeSettings.effectiveUsesWhitelist()
            val effectiveBlacklist = activeSettings.effectiveUsesBlacklist()
            val effectiveContacts = activeSettings.effectiveUsesContacts()
            val effectiveBlockUnknown = activeSettings.effectiveBlocksUnknown()
            val effectiveBlockHidden = isFilterActive && activeSettings.blockHiddenNumbers

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.rules_block_section_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusPill(
                    label = stringResource(
                        if (isFilterActive) R.string.rule_status_active else R.string.rule_status_inactive
                    ),
                    accentColor = if (isFilterActive) semantics.allow else MaterialTheme.colorScheme.onSurfaceVariant,
                    containerColor = if (isFilterActive) semantics.allowContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }
            Spacer(modifier = Modifier.height(4.dp))

            CustomCheckRow(
                label = stringResource(R.string.rule_hidden_numbers),
                checked = effectiveBlockHidden,
                onCheckedChange = { checked ->
                    onUpdateScopeSettings(selectedScopeId) {
                        it.withCustomRuleFlags(
                            whitelist = if (effectiveBlockUnknown) effectiveWhitelist else false,
                            blacklist = effectiveBlacklist,
                            contacts = if (effectiveBlockUnknown) effectiveContacts else false,
                            blockUnknown = effectiveBlockUnknown,
                            blockHidden = checked
                        )
                    }
                }
            )
            CustomCheckRow(
                label = stringResource(R.string.custom_use_blacklist),
                checked = effectiveBlacklist,
                onCheckedChange = { checked ->
                    onUpdateScopeSettings(selectedScopeId) {
                        it.withCustomRuleFlags(
                            whitelist = if (effectiveBlockUnknown) effectiveWhitelist else false,
                            blacklist = checked,
                            contacts = if (effectiveBlockUnknown) effectiveContacts else false,
                            blockUnknown = effectiveBlockUnknown,
                            blockHidden = effectiveBlockHidden
                        )
                    }
                }
            )
            CustomCheckRow(
                label = stringResource(R.string.custom_block_unknown),
                checked = effectiveBlockUnknown,
                onCheckedChange = { checked ->
                    onUpdateScopeSettings(selectedScopeId) {
                        it.withCustomRuleFlags(
                            whitelist = if (checked) effectiveWhitelist else false,
                            blacklist = effectiveBlacklist,
                            contacts = if (checked) effectiveContacts else false,
                            blockUnknown = checked,
                            blockHidden = effectiveBlockHidden
                        )
                    }
                }
            )

            AnimatedVisibility(
                visible = effectiveBlockUnknown,
                enter = expandVertically(animationSpec = vrExpressiveSizeSpring()) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.rules_exceptions_section_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    CustomCheckRow(
                        label = stringResource(R.string.custom_use_contacts),
                        checked = effectiveContacts,
                        onCheckedChange = { checked ->
                            onUpdateScopeSettings(selectedScopeId) {
                                it.withCustomRuleFlags(
                                    whitelist = effectiveWhitelist,
                                    blacklist = effectiveBlacklist,
                                    contacts = checked,
                                    blockUnknown = effectiveBlockUnknown,
                                    blockHidden = effectiveBlockHidden
                                )
                            }
                        }
                    )
                    CustomCheckRow(
                        label = stringResource(R.string.custom_use_whitelist),
                        checked = effectiveWhitelist,
                        onCheckedChange = { checked ->
                            onUpdateScopeSettings(selectedScopeId) {
                                it.withCustomRuleFlags(
                                    whitelist = checked,
                                    blacklist = effectiveBlacklist,
                                    contacts = effectiveContacts,
                                    blockUnknown = effectiveBlockUnknown,
                                    blockHidden = effectiveBlockHidden
                                )
                            }
                        }
                    )
                }
            }

            // Live plain-language rule summary
            Spacer(modifier = Modifier.height(8.dp))
            val blockingParts = buildList {
                if (effectiveBlockHidden) add(stringResource(R.string.rule_summary_hidden))
                if (effectiveBlacklist) add(stringResource(R.string.rule_summary_blacklist))
                if (effectiveBlockUnknown) add(stringResource(R.string.rule_summary_unknown))
            }
            val allowingParts = buildList {
                if (effectiveBlockUnknown && effectiveContacts) add(stringResource(R.string.rule_summary_contacts))
                if (effectiveBlockUnknown && effectiveWhitelist) add(stringResource(R.string.rule_summary_whitelist))
            }
            val summaryText = if (blockingParts.isEmpty()) {
                stringResource(R.string.rule_summary_disabled)
            } else {
                val base = stringResource(
                    R.string.rule_summary_blocking_format,
                    blockingParts.joinToString(", ")
                )
                if (allowingParts.isEmpty()) {
                    base
                } else {
                    stringResource(
                        R.string.rule_summary_allowing_format,
                        base,
                        allowingParts.joinToString(", ")
                    )
                }
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (blockingParts.isEmpty()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(12.dp)
                )
            }

            if (isFilterActive) {
                if (effectiveBlockUnknown && effectiveContacts && !healthState.hasContactsPermission) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = semantics.warnContainer,
                        border = BorderStroke(1.dp, semantics.warn.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.rule_contacts_perm_warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = semantics.warn,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            OutlinedButton(
                                onClick = onRequestContactsPermission,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, semantics.warn.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = stringResource(R.string.rule_contacts_grant_btn),
                                    color = semantics.warn,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                if (effectiveWhitelist || effectiveBlacklist) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.rule_lists_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = activeSettings.filterMode != FilterMode.DISABLED,
            enter = expandVertically(animationSpec = vrExpressiveSizeSpring()) + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Veto Action & System Behavior Card (Expressive Split Choice)
                VrCard {
                    Text(
                        text = stringResource(R.string.rule_action_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    VrSplitChoiceRow(
                        options = listOf(
                            SplitChoiceOption(
                                value = VetoAction.REJECT,
                                label = stringResource(R.string.rule_action_reject),
                                accentColor = semantics.veto,
                                containerColor = semantics.vetoContainer
                            ),
                            SplitChoiceOption(
                                value = VetoAction.SILENCE,
                                label = stringResource(R.string.rule_action_silence),
                                accentColor = semantics.warn,
                                containerColor = semantics.warnContainer
                            )
                        ),
                        selected = activeSettings.vetoAction,
                        onSelect = { action ->
                            onUpdateScopeSettings(selectedScopeId) { it.copy(vetoAction = action) }
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val notifyOnVeto = !activeSettings.skipSystemNotification
                    SettingSwitchRow(
                        title = stringResource(R.string.rule_notify_on_veto),
                        checked = notifyOnVeto,
                        onCheckedChange = { shouldNotify ->
                            onUpdateScopeSettings(selectedScopeId) {
                                it.copy(skipSystemNotification = !shouldNotify)
                            }
                            if (shouldNotify && !healthState.hasNotificationPermission) {
                                onRequestNotificationPermission()
                            }
                        }
                    )
                }

                // Repeat Call Exemption Card (count 2..10 + MM:SS picker)
                VrCard {
                    Text(
                        text = stringResource(R.string.rule_repeat_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingSwitchRow(
                        title = stringResource(R.string.rule_repeat_enable),
                        checked = activeSettings.repeatCallExceptionEnabled,
                        onCheckedChange = { checked ->
                            onUpdateScopeSettings(selectedScopeId) { it.copy(repeatCallExceptionEnabled = checked) }
                        }
                    )
                    AnimatedVisibility(
                        visible = activeSettings.repeatCallExceptionEnabled,
                        enter = expandVertically(animationSpec = vrExpressiveSizeSpring()) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            val minCount = activeSettings.repeatCallMinCount.coerceIn(
                                CallScreeningEngine.MIN_REPEAT_CALL_COUNT,
                                CallScreeningEngine.MAX_REPEAT_CALL_COUNT
                            )
                            val minutes = (activeSettings.repeatCallWindowSeconds / 60).coerceIn(0, 60)
                            val seconds = (activeSettings.repeatCallWindowSeconds % 60).coerceIn(0, 59)
                            var showRepeatPicker by remember { mutableStateOf(false) }

                            val formattedMmSs = remember(minutes, seconds) {
                                String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(R.string.rule_repeat_count_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            val canDecrease = minCount > CallScreeningEngine.MIN_REPEAT_CALL_COUNT
                                            val canIncrease = minCount < CallScreeningEngine.MAX_REPEAT_CALL_COUNT
                                            Surface(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clickable(enabled = canDecrease) {
                                                        onUpdateScopeSettings(selectedScopeId) {
                                                            it.copy(
                                                                repeatCallMinCount = (minCount - 1).coerceIn(
                                                                    CallScreeningEngine.MIN_REPEAT_CALL_COUNT,
                                                                    CallScreeningEngine.MAX_REPEAT_CALL_COUNT
                                                                )
                                                            )
                                                        }
                                                    },
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHighest
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Remove,
                                                        contentDescription = stringResource(R.string.rule_repeat_count_decrease),
                                                        tint = if (canDecrease) {
                                                            MaterialTheme.colorScheme.onSurface
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                                        },
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }

                                            Text(
                                                text = stringResource(R.string.rule_repeat_count_value, minCount),
                                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )

                                            Surface(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clickable(enabled = canIncrease) {
                                                        onUpdateScopeSettings(selectedScopeId) {
                                                            it.copy(
                                                                repeatCallMinCount = (minCount + 1).coerceIn(
                                                                    CallScreeningEngine.MIN_REPEAT_CALL_COUNT,
                                                                    CallScreeningEngine.MAX_REPEAT_CALL_COUNT
                                                                )
                                                            )
                                                        }
                                                    },
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Add,
                                                        contentDescription = stringResource(R.string.rule_repeat_count_increase),
                                                        tint = if (canIncrease) {
                                                            MaterialTheme.colorScheme.onPrimaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                                        },
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { showRepeatPicker = true },
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.rule_repeat_window_label),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = formattedMmSs,
                                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.rule_repeat_combined_summary, minCount, formattedMmSs),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (showRepeatPicker) {
                                MmSsPickerDialog(
                                    initialMinutes = minutes,
                                    initialSeconds = seconds,
                                    onDismiss = { showRepeatPicker = false },
                                    onConfirm = { pickedMin, pickedSec ->
                                        val total = (pickedMin * 60 + pickedSec).coerceIn(5, 3659)
                                        onUpdateScopeSettings(selectedScopeId) {
                                            it.copy(repeatCallWindowSeconds = total)
                                        }
                                        showRepeatPicker = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Multiple Schedules Card + Expressive Split Choice Inside vs Outside
                VrCard {
                    Text(
                        text = stringResource(R.string.rule_schedule_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingSwitchRow(
                        title = stringResource(R.string.rule_schedule_enable),
                        checked = activeSettings.scheduleEnabled,
                        onCheckedChange = { checked ->
                            onUpdateScopeSettings(selectedScopeId) { it.copy(scheduleEnabled = checked) }
                        }
                    )

                    AnimatedVisibility(
                        visible = activeSettings.scheduleEnabled,
                        enter = expandVertically(animationSpec = vrExpressiveSizeSpring()) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            VrSplitChoiceRow(
                                options = listOf(
                                    SplitChoiceOption(
                                        value = false,
                                        label = stringResource(R.string.rule_schedule_mode_inside),
                                        accentColor = semantics.allow,
                                        containerColor = semantics.allowContainer
                                    ),
                                    SplitChoiceOption(
                                        value = true,
                                        label = stringResource(R.string.rule_schedule_mode_outside),
                                        accentColor = semantics.warn,
                                        containerColor = semantics.warnContainer
                                    )
                                ),
                                selected = activeSettings.scheduleInvert,
                                onSelect = { invert ->
                                    onUpdateScopeSettings(selectedScopeId) { it.copy(scheduleInvert = invert) }
                                }
                            )

                            val dayLabels = listOf(
                                R.string.day_mon,
                                R.string.day_tue,
                                R.string.day_wed,
                                R.string.day_thu,
                                R.string.day_fri,
                                R.string.day_sat,
                                R.string.day_sun
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                scopeWindows.forEachIndexed { idx, window ->
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.rule_schedule_window_title, idx + 1),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (scopeWindows.size > 1) {
                                                    IconButton(
                                                        onClick = { onDeleteScheduleWindow(window.id) },
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.DeleteOutline,
                                                            contentDescription = stringResource(R.string.rule_schedule_delete_desc),
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                dayLabels.forEachIndexed { dayIndex, resId ->
                                                    val bit = 1 shl dayIndex
                                                    val isDaySelected = (window.daysMask and bit) != 0
                                                    DayChip(
                                                        label = stringResource(resId),
                                                        selected = isDaySelected,
                                                        modifier = Modifier.weight(1f),
                                                        onClick = {
                                                            onUpdateScheduleWindow(window.copy(daysMask = window.daysMask xor bit))
                                                        }
                                                    )
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                TimePickerChip(
                                                    label = stringResource(R.string.rule_schedule_start),
                                                    minuteOfDay = window.startMinute,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = {
                                                        val h = window.startMinute / 60
                                                        val m = window.startMinute % 60
                                                        TimePickerDialog(
                                                            context,
                                                            { _, newHour, newMin ->
                                                                onUpdateScheduleWindow(
                                                                    window.copy(startMinute = newHour * 60 + newMin)
                                                                )
                                                            },
                                                            h,
                                                            m,
                                                            true
                                                        ).show()
                                                    }
                                                )
                                                TimePickerChip(
                                                    label = stringResource(R.string.rule_schedule_end),
                                                    minuteOfDay = window.endMinute,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = {
                                                        val h = window.endMinute / 60
                                                        val m = window.endMinute % 60
                                                        TimePickerDialog(
                                                            context,
                                                            { _, newHour, newMin ->
                                                                onUpdateScheduleWindow(
                                                                    window.copy(endMinute = newHour * 60 + newMin)
                                                                )
                                                            },
                                                            h,
                                                            m,
                                                            true
                                                        ).show()
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { onAddScheduleWindow(selectedScopeId) },
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.rule_schedule_add_btn),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Rule Simulator
                RuleSimulatorCard(
                    simState = simState,
                    scopeSettingsMap = scopeSettingsMap,
                    useGlobalConfig = appConfig.useGlobalConfigForAllSims,
                    currentSelectedScopeId = selectedScopeId,
                    onSimulateCall = onSimulateCall
                )
            }
        }
    }
}

@Composable
private fun RuleSimulatorCard(
    simState: SimDiscoveryState,
    scopeSettingsMap: Map<String, ScopeSettingsEntity>,
    useGlobalConfig: Boolean,
    currentSelectedScopeId: String,
    onSimulateCall: (
        rawNumber: String,
        isHiddenNumber: Boolean,
        slotIndex: Int?,
        subscriptionId: Int?,
        isInContacts: Boolean,
        hasRecentRepeatCall: Boolean,
        simulatedDayOfWeek: DayOfWeek,
        simulatedMinuteOfDay: Int
    ) -> ScreeningDecision
) {
    val context = LocalContext.current
    val semantics = LocalVetoRingSemantics.current
    var expanded by remember { mutableStateOf(false) }
    var number by remember { mutableStateOf("+34910123456") }
    var isHidden by remember { mutableStateOf(false) }
    var isInContacts by remember { mutableStateOf(false) }
    var isRepeat by remember { mutableStateOf(false) }

    val initialNow = remember { LocalDateTime.now() }
    var simDayOfWeek by remember { mutableStateOf(initialNow.dayOfWeek) }
    var simMinuteOfDay by remember { mutableIntStateOf(initialNow.hour * 60 + initialNow.minute) }

    var selectedTarget by remember { mutableStateOf<Pair<Int?, Int?>>(0 to null) }
    var lastDecision by remember { mutableStateOf<ScreeningDecision?>(null) }

    LaunchedEffect(currentSelectedScopeId) {
        selectedTarget = when {
            currentSelectedScopeId == ScopeIds.SIM_1 -> 0 to null
            currentSelectedScopeId == ScopeIds.SIM_2 -> 1 to null
            ScopeIds.isSubscriptionScope(currentSelectedScopeId) -> {
                val subId = currentSelectedScopeId.removePrefix("SUB_").toIntOrNull()
                if (subId != null) null to subId else 0 to null
            }
            else -> selectedTarget
        }
    }

    val simTargets: List<Triple<String, Pair<Int?, Int?>, Color>> = remember(simState, scopeSettingsMap, semantics) {
        val list = mutableListOf<Triple<String, Pair<Int?, Int?>, Color>>()
        list.add(Triple("SIM 1", 0 to null, semantics.sim1))
        list.add(Triple("SIM 2", 1 to null, semantics.sim2))
        if (simState is SimDiscoveryState.Ready) {
            simState.sims.filter { it.isEmbedded }.forEach { sim ->
                list.add(Triple("eSIM #${sim.subscriptionId}", sim.slotIndex to sim.subscriptionId, semantics.allow))
            }
        } else {
            scopeSettingsMap.keys.filter { ScopeIds.isSubscriptionScope(it) }.forEach { scopeId ->
                val subId = scopeId.removePrefix("SUB_").toIntOrNull()
                if (subId != null) {
                    list.add(Triple("eSIM #$subId", null to subId, semantics.allow))
                }
            }
        }
        list.distinctBy { it.first }
    }

    val dayChips = listOf(
        DayOfWeek.MONDAY to R.string.day_mon,
        DayOfWeek.TUESDAY to R.string.day_tue,
        DayOfWeek.WEDNESDAY to R.string.day_wed,
        DayOfWeek.THURSDAY to R.string.day_thu,
        DayOfWeek.FRIDAY to R.string.day_fri,
        DayOfWeek.SATURDAY to R.string.day_sat,
        DayOfWeek.SUNDAY to R.string.day_sun
    )

    VrCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = stringResource(R.string.sim_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.sim_card_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = vrExpressiveSizeSpring()) + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!useGlobalConfig) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        simTargets.forEach { (label, pair, accent) ->
                            VrFilterChip(
                                label = label,
                                selected = selectedTarget == pair,
                                accentColor = accent,
                                onClick = { selectedTarget = pair }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    enabled = !isHidden,
                    label = { Text(stringResource(R.string.sim_number_label)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                CustomCheckRow(
                    label = stringResource(R.string.sim_hidden_toggle),
                    checked = isHidden,
                    onCheckedChange = { isHidden = it }
                )
                CustomCheckRow(
                    label = stringResource(R.string.sim_in_contacts_toggle),
                    checked = isInContacts,
                    onCheckedChange = { isInContacts = it }
                )
                CustomCheckRow(
                    label = stringResource(R.string.sim_repeat_toggle),
                    checked = isRepeat,
                    onCheckedChange = { isRepeat = it }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = stringResource(R.string.sim_day_time_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    dayChips.forEach { (day, labelRes) ->
                        DayChip(
                            label = stringResource(labelRes),
                            selected = simDayOfWeek == day,
                            modifier = Modifier.weight(1f),
                            onClick = { simDayOfWeek = day }
                        )
                    }
                }
                TimePickerChip(
                    label = stringResource(R.string.sim_time_label),
                    minuteOfDay = simMinuteOfDay,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val h = simMinuteOfDay / 60
                        val m = simMinuteOfDay % 60
                        TimePickerDialog(
                            context,
                            { _, newHour, newMin ->
                                simMinuteOfDay = newHour * 60 + newMin
                            },
                            h,
                            m,
                            true
                        ).show()
                    }
                )

                Button(
                    onClick = {
                        lastDecision = onSimulateCall(
                            number,
                            isHidden,
                            selectedTarget.first,
                            selectedTarget.second,
                            isInContacts,
                            isRepeat,
                            simDayOfWeek,
                            simMinuteOfDay
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sim_run_btn), fontWeight = FontWeight.SemiBold)
                }

                lastDecision?.let { decision ->
                    val verdictStyle = rememberVerdictStyle(decision.verdict)
                    val reasonText = formatScreeningReason(decision.reason, decision.matchedPattern)
                    val scopeLabel = formatScopeDisplayName(decision.appliedScopeId)
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = verdictStyle.container,
                        border = BorderStroke(1.dp, verdictStyle.accent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = verdictStyle.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = verdictStyle.accent
                            )
                            Text(
                                text = reasonText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.sim_result_scope_note, scopeLabel),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun ScopeSettingsEntity.effectiveUsesWhitelist(): Boolean = when (filterMode) {
    FilterMode.WHITELIST_ONLY, FilterMode.CONTACTS_AND_WHITELIST -> true
    FilterMode.CUSTOM -> customUseWhitelist
    else -> false
}

private fun ScopeSettingsEntity.effectiveUsesBlacklist(): Boolean = when (filterMode) {
    FilterMode.BLACKLIST, FilterMode.BLACKLIST_ALLOW_CONTACTS, FilterMode.CONTACTS_EXCEPT_BLACKLIST -> true
    FilterMode.CUSTOM -> customUseBlacklist
    else -> false
}

private fun ScopeSettingsEntity.effectiveUsesContacts(): Boolean = when (filterMode) {
    FilterMode.BLACKLIST_ALLOW_CONTACTS, FilterMode.CONTACTS_ONLY,
    FilterMode.CONTACTS_AND_WHITELIST, FilterMode.CONTACTS_EXCEPT_BLACKLIST -> true
    FilterMode.CUSTOM -> customUseContacts
    else -> false
}

private fun ScopeSettingsEntity.effectiveBlocksUnknown(): Boolean = when (filterMode) {
    FilterMode.BLOCK_ALL, FilterMode.WHITELIST_ONLY, FilterMode.CONTACTS_ONLY,
    FilterMode.CONTACTS_AND_WHITELIST, FilterMode.CONTACTS_EXCEPT_BLACKLIST -> true
    FilterMode.CUSTOM -> customBlockUnknown
    else -> false
}

private fun ScopeSettingsEntity.withCustomRuleFlags(
    whitelist: Boolean,
    blacklist: Boolean,
    contacts: Boolean,
    blockUnknown: Boolean,
    blockHidden: Boolean
): ScopeSettingsEntity {
    val allEmpty = !whitelist && !blacklist && !contacts && !blockUnknown && !blockHidden
    val matchedPreset: FilterMode? = when {
        allEmpty -> FilterMode.DISABLED
        !whitelist && !blacklist && contacts && blockUnknown -> FilterMode.CONTACTS_ONLY
        whitelist && !blacklist && contacts && blockUnknown -> FilterMode.CONTACTS_AND_WHITELIST
        whitelist && !blacklist && !contacts && blockUnknown -> FilterMode.WHITELIST_ONLY
        !whitelist && blacklist && !contacts && !blockUnknown -> FilterMode.BLACKLIST
        !whitelist && !blacklist && !contacts && blockUnknown -> FilterMode.BLOCK_ALL
        else -> null
    }
    return copy(
        filterMode = matchedPreset ?: FilterMode.CUSTOM,
        blockHiddenNumbers = blockHidden,
        customUseWhitelist = whitelist,
        customUseBlacklist = blacklist,
        customUseContacts = contacts,
        customBlockUnknown = blockUnknown
    )
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        VrSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun TimePickerChip(
    label: String,
    minuteOfDay: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val formatted = remember(minuteOfDay) {
        String.format(Locale.getDefault(), "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60)
    }
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DayChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        } else {
            null
        }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier
                .padding(vertical = 10.dp, horizontal = 4.dp)
                .fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun scopeAccentColor(scopeId: String): Color {
    val semantics = LocalVetoRingSemantics.current
    return when {
        scopeId == ScopeIds.SIM_1 -> semantics.sim1
        scopeId == ScopeIds.SIM_2 -> semantics.sim2
        ScopeIds.isSubscriptionScope(scopeId) -> semantics.allow
        else -> MaterialTheme.colorScheme.primary
    }
}

@Composable
private fun scopeLabel(scopeId: String): String = when {
    scopeId == ScopeIds.SIM_1 -> stringResource(R.string.scope_sim_1)
    scopeId == ScopeIds.SIM_2 -> stringResource(R.string.scope_sim_2)
    ScopeIds.isSubscriptionScope(scopeId) -> {
        val subId = scopeId.removePrefix("SUB_").toIntOrNull() ?: 0
        stringResource(R.string.esim_profile_badge, subId)
    }
    else -> stringResource(R.string.scope_global)
}

@Composable
private fun MmSsPickerDialog(
    initialMinutes: Int,
    initialSeconds: Int,
    onDismiss: () -> Unit,
    onConfirm: (minutes: Int, seconds: Int) -> Unit
) {
    var pickedMinutes by remember { mutableIntStateOf(initialMinutes.coerceIn(0, 60)) }
    var pickedSeconds by remember { mutableIntStateOf(initialSeconds.coerceIn(0, 59)) }
    val pickerTextArgb = MaterialTheme.colorScheme.onSurface.toArgb()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.rule_repeat_picker_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.rule_repeat_minutes_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AndroidView(
                        factory = { ctx ->
                            NumberPicker(ctx).apply {
                                minValue = 0
                                maxValue = 60
                                value = pickedMinutes
                                setFormatter { v -> String.format(Locale.getDefault(), "%02d", v) }
                                textColor = pickerTextArgb
                                setOnValueChangedListener { _, _, newVal ->
                                    pickedMinutes = newVal
                                }
                            }
                        }
                    )
                }

                Text(
                    text = ":",
                    style = MaterialTheme.typography.headlineSmall.merge(TabularNumberStyle),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 16.dp)
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.rule_repeat_seconds_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AndroidView(
                        factory = { ctx ->
                            NumberPicker(ctx).apply {
                                minValue = 0
                                maxValue = 59
                                value = pickedSeconds
                                setFormatter { v -> String.format(Locale.getDefault(), "%02d", v) }
                                textColor = pickerTextArgb
                                setOnValueChangedListener { _, _, newVal ->
                                    pickedSeconds = newVal
                                }
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pickedMinutes, pickedSeconds) },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(stringResource(R.string.rationale_continue))
            }
        },
        dismissButton = {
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
private fun CustomCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
