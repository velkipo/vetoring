package dev.velkipo.vetoring.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.velkipo.vetoring.R
import dev.velkipo.vetoring.core.data.db.AppConfigEntity
import dev.velkipo.vetoring.core.data.db.CallHistoryEntity
import dev.velkipo.vetoring.core.data.db.CallVerdict
import dev.velkipo.vetoring.core.data.db.FilterListEntryEntity
import dev.velkipo.vetoring.core.data.db.ListType
import dev.velkipo.vetoring.core.data.db.PatternMatchType
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import dev.velkipo.vetoring.core.screening.CallScreeningEngine
import dev.velkipo.vetoring.core.screening.PhoneNumberMatcher
import dev.velkipo.vetoring.ui.components.StatusPill
import dev.velkipo.vetoring.ui.components.VrCard
import dev.velkipo.vetoring.ui.components.VrFilterChip
import dev.velkipo.vetoring.ui.components.formatScreeningReason
import dev.velkipo.vetoring.ui.components.rememberVerdictStyle
import dev.velkipo.vetoring.ui.components.simAccentColor
import dev.velkipo.vetoring.ui.theme.LocalVetoRingSemantics
import dev.velkipo.vetoring.ui.theme.TabularNumberStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryVerdictFilter {
    ALL,
    VETOED,
    ALLOWED
}

@Composable
fun DiagnosticsScreen(
    history: List<CallHistoryEntity>,
    appConfig: AppConfigEntity,
    scopeSettingsMap: Map<String, ScopeSettingsEntity>,
    allListEntries: List<FilterListEntryEntity>,
    onQuickAddToList: (CallHistoryEntity, ListType) -> Unit,
    onRemoveListEntry: (Long) -> Unit,
    onClear: () -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    val formatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    var searchQuery by remember { mutableStateOf("") }
    var verdictFilter by remember { mutableStateOf(HistoryVerdictFilter.ALL) }
    var simSlotFilter by remember { mutableStateOf<Int?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val availableSlots = remember(history) {
        history.mapNotNull { it.resolvedSlotIndex }.distinct().sorted()
    }

    val filteredHistory = remember(history, searchQuery, verdictFilter, simSlotFilter) {
        val rawQuery = searchQuery.trim()
        val digitQuery = rawQuery.filter { it.isDigit() }
        history.filter { item ->
            val matchesVerdict = when (verdictFilter) {
                HistoryVerdictFilter.ALL -> true
                HistoryVerdictFilter.VETOED -> item.verdict != CallVerdict.ALLOW
                HistoryVerdictFilter.ALLOWED -> item.verdict == CallVerdict.ALLOW
            }
            val matchesSlot = simSlotFilter == null || item.resolvedSlotIndex == simSlotFilter
            val matchesSearch = if (rawQuery.isEmpty()) {
                true
            } else {
                val matchesName = item.contactName?.contains(rawQuery, ignoreCase = true) == true
                val matchesNumberText = item.normalizedNumber?.contains(rawQuery, ignoreCase = true) == true ||
                    item.rawHandle?.contains(rawQuery, ignoreCase = true) == true
                val matchesDigits = digitQuery.isNotEmpty() && (
                    item.normalizedNumber?.filter { it.isDigit() }?.contains(digitQuery) == true ||
                        item.rawHandle?.filter { it.isDigit() }?.contains(digitQuery) == true
                    )
                matchesName || matchesNumberText || matchesDigits
            }
            matchesVerdict && matchesSlot && matchesSearch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.diag_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.diag_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (history.isNotEmpty()) {
                TextButton(onClick = { showClearConfirm = true }) {
                    Text(
                        text = stringResource(R.string.diag_clear_btn),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (history.isEmpty()) {
            VrCard {
                Text(
                    text = stringResource(R.string.diag_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.diag_empty_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.history_search_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VrFilterChip(
                    label = stringResource(R.string.history_filter_all),
                    selected = verdictFilter == HistoryVerdictFilter.ALL,
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    onClick = { verdictFilter = HistoryVerdictFilter.ALL }
                )
                VrFilterChip(
                    label = stringResource(R.string.history_filter_vetoed),
                    selected = verdictFilter == HistoryVerdictFilter.VETOED,
                    accentColor = semantics.veto,
                    containerColor = semantics.vetoContainer,
                    onClick = { verdictFilter = HistoryVerdictFilter.VETOED }
                )
                VrFilterChip(
                    label = stringResource(R.string.history_filter_allowed),
                    selected = verdictFilter == HistoryVerdictFilter.ALLOWED,
                    accentColor = semantics.allow,
                    containerColor = semantics.allowContainer,
                    onClick = { verdictFilter = HistoryVerdictFilter.ALLOWED }
                )

                if (availableSlots.size > 1 || (availableSlots.isNotEmpty() && simSlotFilter != null)) {
                    VrFilterChip(
                        label = stringResource(R.string.history_filter_sim_all),
                        selected = simSlotFilter == null,
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        onClick = { simSlotFilter = null }
                    )
                    availableSlots.forEach { slot ->
                        val slotAccent = simAccentColor(slot)
                        VrFilterChip(
                            label = stringResource(R.string.scope_sim_slot_format, slot + 1),
                            selected = simSlotFilter == slot,
                            accentColor = slotAccent,
                            onClick = { simSlotFilter = if (simSlotFilter == slot) null else slot }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredHistory.isEmpty()) {
                VrCard {
                    Text(
                        text = stringResource(R.string.history_filter_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.history_filter_empty_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val listState = rememberLazyListState()
                val topEntryId = filteredHistory.firstOrNull()?.id
                var previousTopId by remember { mutableStateOf<Long?>(null) }
                LaunchedEffect(topEntryId) {
                    val prev = previousTopId
                    previousTopId = topEntryId
                    if (prev != null && topEntryId != null && topEntryId != prev && listState.firstVisibleItemIndex <= 1) {
                        listState.animateScrollToItem(0)
                    }
                }
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredHistory, key = { it.id }) { item ->
                        HistoryRow(
                            item = item,
                            formatter = formatter,
                            appConfig = appConfig,
                            scopeSettingsMap = scopeSettingsMap,
                            allListEntries = allListEntries,
                            onQuickAddToList = onQuickAddToList,
                            onRemoveListEntry = onRemoveListEntry
                        )
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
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
                        onClear()
                        showClearConfirm = false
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
                TextButton(onClick = { showClearConfirm = false }) {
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
private fun HistoryRow(
    item: CallHistoryEntity,
    formatter: SimpleDateFormat,
    appConfig: AppConfigEntity,
    scopeSettingsMap: Map<String, ScopeSettingsEntity>,
    allListEntries: List<FilterListEntryEntity>,
    onQuickAddToList: (CallHistoryEntity, ListType) -> Unit,
    onRemoveListEntry: (Long) -> Unit
) {
    val semantics = LocalVetoRingSemantics.current
    val verdictStyle = rememberVerdictStyle(item.verdict)
    val reasonText = formatScreeningReason(item.reason, item.matchedPattern)

    val rawNumber = item.normalizedNumber ?: item.rawHandle
    val primaryCaller = when {
        !item.contactName.isNullOrBlank() -> item.contactName
        !rawNumber.isNullOrBlank() -> rawNumber
        else -> stringResource(R.string.history_hidden_number)
    }
    val secondaryNumber = if (!item.contactName.isNullOrBlank() && !rawNumber.isNullOrBlank()) {
        rawNumber
    } else {
        null
    }

    val simAccent = simAccentColor(item.resolvedSlotIndex)
    val simLabel = when {
        item.resolvedSlotIndex != null -> {
            val base = stringResource(R.string.scope_sim_slot_format, item.resolvedSlotIndex + 1)
            val suffix = item.resolvedSimName?.let { " · $it" }.orEmpty()
            "$base$suffix"
        }
        else -> stringResource(R.string.history_sim_unknown)
    }

    val targetListsScopeId = remember(item.resolvedSlotIndex, item.resolvedSubscriptionId, appConfig, scopeSettingsMap) {
        val resolved = CallScreeningEngine.resolveEffectiveScopes(
            appConfig = appConfig,
            slotIndex = item.resolvedSlotIndex,
            subscriptionId = item.resolvedSubscriptionId,
            existingSettingsScopes = scopeSettingsMap.keys
        )
        val settings = scopeSettingsMap[resolved.settingsScopeId]
            ?: ScopeSettingsEntity(scopeId = resolved.settingsScopeId)
        CallScreeningEngine.resolveListsScopeId(appConfig, settings)
    }

    val existingEntry = remember(rawNumber, targetListsScopeId, allListEntries) {
        val normalizedPattern = rawNumber
            ?.let { PhoneNumberMatcher.normalizePattern(it, PatternMatchType.EXACT) }
            ?.takeIf { it.isNotBlank() }
            ?: return@remember null
        allListEntries.firstOrNull { entry ->
            entry.scopeId == targetListsScopeId &&
                PhoneNumberMatcher.hasConflict(normalizedPattern, PatternMatchType.EXACT, entry)
        }
    }

    VrCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = primaryCaller,
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (secondaryNumber != null) {
                    Text(
                        text = secondaryNumber,
                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusPill(
                label = verdictStyle.title,
                accentColor = verdictStyle.accent,
                containerColor = verdictStyle.container
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = reasonText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.resolvedSlotIndex != null) {
                StatusPill(
                    label = simLabel,
                    accentColor = simAccent,
                    containerColor = simAccent.copy(alpha = 0.14f)
                )
            }
            Text(
                text = formatter.format(Date(item.timestampEpochMs)),
                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!rawNumber.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            if (existingEntry != null) {
                val isWhitelist = existingEntry.listType == ListType.WHITELIST
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = stringResource(
                            if (isWhitelist) R.string.lists_badge_in_whitelist else R.string.lists_badge_in_blacklist
                        ),
                        accentColor = if (isWhitelist) semantics.allow else semantics.veto,
                        containerColor = if (isWhitelist) semantics.allowContainer else semantics.vetoContainer
                    )
                    IconButton(
                        onClick = { onRemoveListEntry(existingEntry.id) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.history_remove_from_list),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onQuickAddToList(item, ListType.WHITELIST) },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, semantics.allow.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.history_quick_whitelist),
                            style = MaterialTheme.typography.labelMedium,
                            color = semantics.allow
                        )
                    }
                    OutlinedButton(
                        onClick = { onQuickAddToList(item, ListType.BLACKLIST) },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, semantics.veto.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.history_quick_blacklist),
                            style = MaterialTheme.typography.labelMedium,
                            color = semantics.veto
                        )
                    }
                }
            }
        }
    }
}
