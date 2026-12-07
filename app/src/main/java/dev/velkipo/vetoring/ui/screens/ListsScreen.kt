package dev.velkipo.vetoring.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.velkipo.vetoring.R
import dev.velkipo.vetoring.core.data.db.AppConfigEntity
import dev.velkipo.vetoring.core.data.db.CallHistoryEntity
import dev.velkipo.vetoring.core.data.db.FilterListEntryEntity
import dev.velkipo.vetoring.core.data.db.ListType
import dev.velkipo.vetoring.core.data.db.PatternMatchType
import dev.velkipo.vetoring.core.data.db.ScopeIds
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import dev.velkipo.vetoring.core.screening.CountryDialCodeResolver
import dev.velkipo.vetoring.core.screening.PhoneNumberMatcher
import dev.velkipo.vetoring.core.telephony.ContactPhoneEntry
import dev.velkipo.vetoring.core.telephony.PhoneNumberNormalizer
import dev.velkipo.vetoring.ui.components.SplitChoiceOption
import dev.velkipo.vetoring.ui.components.StatusPill
import dev.velkipo.vetoring.ui.components.VrCard
import dev.velkipo.vetoring.ui.components.VrFilterChip
import dev.velkipo.vetoring.ui.components.VrSplitChoiceRow
import dev.velkipo.vetoring.ui.components.VrSwitch
import dev.velkipo.vetoring.ui.components.formatScopeDisplayName
import dev.velkipo.vetoring.ui.components.rememberVerdictStyle
import dev.velkipo.vetoring.ui.theme.LocalVetoRingSemantics
import dev.velkipo.vetoring.ui.theme.TabularNumberStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ListsScreen(
    appConfig: AppConfigEntity,
    scopeSettingsMap: Map<String, ScopeSettingsEntity>,
    allEntries: List<FilterListEntryEntity>,
    callHistory: List<CallHistoryEntity>,
    contactPhones: List<ContactPhoneEntry>,
    hasContactsPermission: Boolean,
    onToggleSharedLists: (Boolean) -> Unit,
    onAddEntry: (scopeId: String, listType: ListType, pattern: String, matchType: PatternMatchType, label: String) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onLoadContactsForImport: () -> Unit,
    onImportContacts: (scopeId: String, listType: ListType, entries: List<ContactPhoneEntry>) -> Unit,
    onImportHistory: (scopeId: String, listType: ListType, entries: List<CallHistoryEntity>) -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    val eSimScopes = remember(scopeSettingsMap) {
        scopeSettingsMap.keys.filter { ScopeIds.isSubscriptionScope(it) }.sorted()
    }
    val visibleScopes = remember(appConfig.useSharedListsForAllSims, eSimScopes) {
        if (appConfig.useSharedListsForAllSims) {
            listOf(ScopeIds.GLOBAL)
        } else {
            listOf(ScopeIds.SIM_1, ScopeIds.SIM_2) + eSimScopes
        }
    }

    var selectedScopeId by remember {
        mutableStateOf(if (appConfig.useSharedListsForAllSims) ScopeIds.GLOBAL else ScopeIds.SIM_1)
    }

    LaunchedEffect(visibleScopes) {
        if (selectedScopeId !in visibleScopes) {
            selectedScopeId = visibleScopes.first()
        }
    }

    var selectedListType by remember { mutableStateOf(ListType.BLACKLIST) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showContactsDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    val scopeEntries = remember(allEntries, selectedScopeId) {
        allEntries.filter { it.scopeId == selectedScopeId }
    }
    val blacklistCount = scopeEntries.count { it.listType == ListType.BLACKLIST }
    val whitelistCount = scopeEntries.count { it.listType == ListType.WHITELIST }
    val visibleEntries = remember(scopeEntries, selectedListType) {
        scopeEntries.filter { it.listType == selectedListType }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text(
                text = stringResource(R.string.lists_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.lists_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Global shared lists toggle (hides SIM tabs when ON; hides Global tab when OFF)
        VrCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.lists_shared_global_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            if (appConfig.useSharedListsForAllSims) {
                                R.string.lists_shared_global_desc_on
                            } else {
                                R.string.lists_shared_global_desc_off
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VrSwitch(
                    checked = appConfig.useSharedListsForAllSims,
                    onCheckedChange = { enabled ->
                        onToggleSharedLists(enabled)
                        selectedScopeId = if (enabled) ScopeIds.GLOBAL else ScopeIds.SIM_1
                    }
                )
            }
        }

        // Per-SIM / eSIM Scope Selector ONLY shown when Global lists is OFF
        if (!appConfig.useSharedListsForAllSims) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                visibleScopes.forEach { scopeId ->
                    val accent = when {
                        scopeId == ScopeIds.SIM_1 -> semantics.sim1
                        scopeId == ScopeIds.SIM_2 -> semantics.sim2
                        ScopeIds.isSubscriptionScope(scopeId) -> semantics.allow
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val label = when {
                        scopeId == ScopeIds.SIM_1 -> stringResource(R.string.scope_sim_1)
                        scopeId == ScopeIds.SIM_2 -> stringResource(R.string.scope_sim_2)
                        ScopeIds.isSubscriptionScope(scopeId) -> {
                            val subId = scopeId.removePrefix("SUB_").toIntOrNull() ?: 0
                            stringResource(R.string.esim_profile_badge, subId)
                        }
                        else -> stringResource(R.string.scope_global)
                    }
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

        // Expressive Blacklist vs Whitelist Switcher
        VrSplitChoiceRow(
            options = listOf(
                SplitChoiceOption(
                    value = ListType.BLACKLIST,
                    label = stringResource(R.string.lists_blacklist_tab, blacklistCount),
                    accentColor = semantics.veto,
                    containerColor = semantics.vetoContainer
                ),
                SplitChoiceOption(
                    value = ListType.WHITELIST,
                    label = stringResource(R.string.lists_whitelist_tab, whitelistCount),
                    accentColor = semantics.allow,
                    containerColor = semantics.allowContainer
                )
            ),
            selected = selectedListType,
            onSelect = { selectedListType = it }
        )

        // Action Buttons Row: Add | Contacts | History
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isBlacklist = selectedListType == ListType.BLACKLIST
            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBlacklist) MaterialTheme.colorScheme.primary else semantics.allow,
                    contentColor = if (isBlacklist) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.lists_add_manual_btn),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = {
                    if (hasContactsPermission) {
                        onLoadContactsForImport()
                        showContactsDialog = true
                    } else {
                        onRequestContactsPermission()
                    }
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.Contacts, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.lists_import_contacts_btn),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = { showHistoryDialog = true },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.lists_import_history_btn),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
        }

        // Entries List
        if (visibleEntries.isEmpty()) {
            VrCard {
                Text(
                    text = stringResource(R.string.lists_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.lists_empty_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(visibleEntries, key = { it.id }) { entry ->
                    ListEntryRow(
                        entry = entry,
                        onDelete = { onDeleteEntry(entry.id) }
                    )
                }
            }
        }
    }

    val oppositeEntries = remember(scopeEntries, selectedListType) {
        scopeEntries.filter { it.listType != selectedListType }
    }

    if (showAddDialog) {
        AddPatternDialog(
            listType = selectedListType,
            sameEntries = visibleEntries,
            oppositeEntries = oppositeEntries,
            onDismiss = { showAddDialog = false },
            onSave = { pattern, matchType, label ->
                onAddEntry(selectedScopeId, selectedListType, pattern, matchType, label)
                showAddDialog = false
            }
        )
    }

    if (showContactsDialog) {
        ContactsImportDialog(
            listType = selectedListType,
            contacts = contactPhones,
            sameEntries = visibleEntries,
            oppositeEntries = oppositeEntries,
            onDismiss = { showContactsDialog = false },
            onConfirm = { chosen ->
                onImportContacts(selectedScopeId, selectedListType, chosen)
                showContactsDialog = false
            }
        )
    }

    if (showHistoryDialog) {
        HistoryImportDialog(
            listType = selectedListType,
            history = callHistory,
            sameEntries = visibleEntries,
            oppositeEntries = oppositeEntries,
            onDismiss = { showHistoryDialog = false },
            onConfirm = { chosen ->
                onImportHistory(selectedScopeId, selectedListType, chosen)
                showHistoryDialog = false
            }
        )
    }
}

@Composable
private fun ListEntryRow(
    entry: FilterListEntryEntity,
    onDelete: () -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    val isBlacklist = entry.listType == ListType.BLACKLIST
    val accent = if (isBlacklist) semantics.veto else semantics.allow
    val container = if (isBlacklist) semantics.vetoContainer else semantics.allowContainer
    VrCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.pattern,
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusPill(
                        label = matchTypeLabel(entry.matchType),
                        accentColor = accent,
                        containerColor = container
                    )
                }
                if (entry.label.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.lists_delete_desc),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AddPatternDialog(
    listType: ListType,
    sameEntries: List<FilterListEntryEntity>,
    oppositeEntries: List<FilterListEntryEntity>,
    onDismiss: () -> Unit,
    onSave: (pattern: String, matchType: PatternMatchType, label: String) -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    var pattern by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var sampleNumber by remember { mutableStateOf("") }
    var matchType by remember { mutableStateOf(PatternMatchType.EXACT) }
    val isBlacklist = listType == ListType.BLACKLIST
    val accent = if (isBlacklist) semantics.veto else semantics.allow
    val context = LocalContext.current
    val countryCode = remember(context) { CountryDialCodeResolver.resolveCallingCode(context) }

    val normalized = remember(pattern, matchType) {
        PhoneNumberMatcher.normalizePattern(pattern, matchType)
    }
    val sampleNormalized = remember(sampleNumber) {
        PhoneNumberNormalizer.normalize(sampleNumber)
    }
    val sampleMatches = remember(normalized, matchType, sampleNormalized) {
        normalized.isNotBlank() &&
            sampleNormalized != null &&
            PhoneNumberMatcher.matches(sampleNormalized, normalized, matchType)
    }
    val conflictsWithOpposite = remember(normalized, matchType, oppositeEntries) {
        normalized.isNotBlank() && oppositeEntries.any {
            PhoneNumberMatcher.hasConflict(normalized, matchType, it)
        }
    }
    val alreadyInCurrent = remember(normalized, matchType, sameEntries) {
        normalized.isNotBlank() && sameEntries.any {
            PhoneNumberMatcher.hasConflict(normalized, matchType, it)
        }
    }

    val matchOptions = listOf(
        Triple(
            PatternMatchType.EXACT,
            stringResource(R.string.match_option_exact_title),
            stringResource(R.string.match_option_exact_desc, countryCode)
        ),
        Triple(
            PatternMatchType.PREFIX,
            stringResource(R.string.match_option_prefix_title),
            stringResource(R.string.match_option_prefix_desc, countryCode)
        ),
        Triple(
            PatternMatchType.SUFFIX,
            stringResource(R.string.match_option_suffix_title),
            stringResource(R.string.match_option_suffix_desc)
        ),
        Triple(
            PatternMatchType.CONTAINS,
            stringResource(R.string.match_option_contains_title),
            stringResource(R.string.match_option_contains_desc)
        ),
        Triple(
            PatternMatchType.WILDCARD,
            stringResource(R.string.match_option_wildcard_title),
            stringResource(R.string.match_option_wildcard_desc)
        )
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.wizard_title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.wizard_helper),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.wizard_intl_note, countryCode),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text(stringResource(R.string.wizard_pattern_label)) },
                    placeholder = { Text(stringResource(R.string.wizard_pattern_placeholder, countryCode)) },
                    singleLine = true,
                    isError = conflictsWithOpposite,
                    shape = MaterialTheme.shapes.small,
                    colors = vrTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (conflictsWithOpposite || alreadyInCurrent) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = semantics.vetoContainer,
                        border = BorderStroke(1.dp, semantics.veto.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(
                                when {
                                    conflictsWithOpposite && listType == ListType.BLACKLIST -> R.string.lists_conflict_in_whitelist
                                    conflictsWithOpposite -> R.string.lists_conflict_in_blacklist
                                    else -> R.string.lists_already_in_current
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = semantics.veto,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (matchType == PatternMatchType.WILDCARD) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pattern += "*" },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = stringResource(R.string.wizard_insert_star),
                                color = accent,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        OutlinedButton(
                            onClick = { pattern += "?" },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = stringResource(R.string.wizard_insert_qmark),
                                color = accent,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.wizard_label_label)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    colors = vrTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(R.string.wizard_how_to_match),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    matchOptions.forEach { (type, titleText, descText) ->
                        val selected = matchType == type
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { matchType = type }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { matchType = type },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = accent,
                                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                Text(
                                    text = titleText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = descText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.wizard_live_tester_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = sampleNumber,
                            onValueChange = { sampleNumber = it },
                            label = { Text(stringResource(R.string.wizard_live_tester_label)) },
                            placeholder = { Text(stringResource(R.string.wizard_live_tester_placeholder, countryCode)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = MaterialTheme.shapes.small,
                            colors = vrTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (normalized.isNotBlank() && sampleNormalized != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (sampleMatches) semantics.allowContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(
                                        if (sampleMatches) R.string.wizard_live_tester_match else R.string.wizard_live_tester_no_match,
                                        sampleNormalized
                                    ),
                                    style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                                    fontWeight = FontWeight.Medium,
                                    color = if (sampleMatches) semantics.allow else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(pattern, matchType, label) },
                enabled = normalized.isNotBlank() && !conflictsWithOpposite && !alreadyInCurrent,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBlacklist) MaterialTheme.colorScheme.primary else semantics.allow,
                    contentColor = if (isBlacklist) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Text(stringResource(R.string.wizard_save_btn))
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
private fun ContactsImportDialog(
    listType: ListType,
    contacts: List<ContactPhoneEntry>,
    sameEntries: List<FilterListEntryEntity>,
    oppositeEntries: List<FilterListEntryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (List<ContactPhoneEntry>) -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<ContactPhoneEntry>() }
    val filtered = remember(contacts, query) {
        if (query.isBlank()) {
            contacts
        } else {
            val q = query.trim().lowercase()
            contacts.filter {
                it.name.lowercase().contains(q) ||
                    it.number.lowercase().contains(q) ||
                    it.normalizedNumber.lowercase().contains(q)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.import_contacts_title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.import_search_label)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    colors = vrTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = stringResource(R.string.import_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(filtered, key = { it.normalizedNumber }) { entry ->
                            val inOpposite = oppositeEntries.any {
                                PhoneNumberMatcher.hasConflict(entry.normalizedNumber, PatternMatchType.EXACT, it)
                            }
                            val inSame = !inOpposite && sameEntries.any {
                                PhoneNumberMatcher.hasConflict(entry.normalizedNumber, PatternMatchType.EXACT, it)
                            }
                            val disabled = inOpposite || inSame
                            val isChecked = !disabled && selected.contains(entry)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !disabled) {
                                        if (isChecked) selected.remove(entry) else selected.add(entry)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    enabled = !disabled,
                                    onCheckedChange = { checked ->
                                        if (checked && !selected.contains(entry)) selected.add(entry)
                                        if (!checked) selected.remove(entry)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        entry.name,
                                        color = if (disabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        entry.normalizedNumber,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle)
                                    )
                                }
                                if (inOpposite || inSame) {
                                    val badgeRes = when {
                                        inOpposite && listType == ListType.BLACKLIST -> R.string.lists_badge_in_whitelist
                                        inOpposite -> R.string.lists_badge_in_blacklist
                                        else -> R.string.lists_badge_in_current
                                    }
                                    StatusPill(
                                        label = stringResource(badgeRes),
                                        accentColor = if (inOpposite) semantics.veto else MaterialTheme.colorScheme.onSurfaceVariant,
                                        containerColor = if (inOpposite) semantics.vetoContainer else MaterialTheme.colorScheme.surfaceContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selected.toList()) },
                enabled = selected.isNotEmpty(),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(stringResource(R.string.import_add_selected, selected.size))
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
private fun HistoryImportDialog(
    listType: ListType,
    history: List<CallHistoryEntity>,
    sameEntries: List<FilterListEntryEntity>,
    oppositeEntries: List<FilterListEntryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (List<CallHistoryEntity>) -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<CallHistoryEntity>() }
    val formatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    val uniqueHistory = remember(history) {
        val seen = mutableSetOf<String>()
        history.filter { item ->
            val key = item.normalizedNumber ?: item.rawHandle
            !key.isNullOrBlank() && seen.add(key)
        }
    }
    val filtered = remember(uniqueHistory, query) {
        if (query.isBlank()) {
            uniqueHistory
        } else {
            val q = query.trim().lowercase()
            uniqueHistory.filter {
                (it.normalizedNumber ?: "").lowercase().contains(q) ||
                    (it.contactName ?: "").lowercase().contains(q)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.import_history_title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.import_search_label)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    colors = vrTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = stringResource(R.string.import_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(filtered, key = { it.id }) { item ->
                            val number = item.normalizedNumber ?: item.rawHandle.orEmpty()
                            val inOpposite = oppositeEntries.any {
                                PhoneNumberMatcher.hasConflict(number, PatternMatchType.EXACT, it)
                            }
                            val inSame = !inOpposite && sameEntries.any {
                                PhoneNumberMatcher.hasConflict(number, PatternMatchType.EXACT, it)
                            }
                            val disabled = inOpposite || inSame
                            val isChecked = !disabled && selected.contains(item)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !disabled) {
                                        if (isChecked) selected.remove(item) else selected.add(item)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    enabled = !disabled,
                                    onCheckedChange = { checked ->
                                        if (checked && !selected.contains(item)) selected.add(item)
                                        if (!checked) selected.remove(item)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    val scopeLabel = formatScopeDisplayName(item.appliedScopeId)
                                    val verdictLabel = rememberVerdictStyle(item.verdict).title
                                    Text(
                                        text = if (!item.contactName.isNullOrBlank()) "${item.contactName} · $number" else number,
                                        color = if (disabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "$scopeLabel · $verdictLabel · ${formatter.format(Date(item.timestampEpochMs))}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle)
                                    )
                                }
                                if (inOpposite || inSame) {
                                    val badgeRes = when {
                                        inOpposite && listType == ListType.BLACKLIST -> R.string.lists_badge_in_whitelist
                                        inOpposite -> R.string.lists_badge_in_blacklist
                                        else -> R.string.lists_badge_in_current
                                    }
                                    StatusPill(
                                        label = stringResource(badgeRes),
                                        accentColor = if (inOpposite) semantics.veto else MaterialTheme.colorScheme.onSurfaceVariant,
                                        containerColor = if (inOpposite) semantics.vetoContainer else MaterialTheme.colorScheme.surfaceContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selected.toList()) },
                enabled = selected.isNotEmpty(),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(stringResource(R.string.import_add_selected, selected.size))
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
private fun matchTypeLabel(type: PatternMatchType): String = when (type) {
    PatternMatchType.EXACT -> stringResource(R.string.match_type_exact)
    PatternMatchType.PREFIX -> stringResource(R.string.match_type_prefix)
    PatternMatchType.SUFFIX -> stringResource(R.string.match_type_suffix)
    PatternMatchType.CONTAINS -> stringResource(R.string.match_type_contains)
    PatternMatchType.WILDCARD -> stringResource(R.string.match_type_wildcard)
}

@Composable
private fun vrTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = MaterialTheme.colorScheme.primary
)
