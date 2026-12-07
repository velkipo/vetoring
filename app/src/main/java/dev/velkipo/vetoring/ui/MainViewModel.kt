package dev.velkipo.vetoring.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.velkipo.vetoring.BuildConfig
import dev.velkipo.vetoring.R
import dev.velkipo.vetoring.core.backup.BackupCodec
import dev.velkipo.vetoring.core.backup.VetoRingBackup
import dev.velkipo.vetoring.core.data.db.AppConfigEntity
import dev.velkipo.vetoring.core.data.db.CallDiagnosticEntity
import dev.velkipo.vetoring.core.data.db.CallHistoryEntity
import dev.velkipo.vetoring.core.data.db.FilterListEntryEntity
import dev.velkipo.vetoring.core.data.db.FilterMode
import dev.velkipo.vetoring.core.data.db.ListType
import dev.velkipo.vetoring.core.data.db.PatternMatchType
import dev.velkipo.vetoring.core.data.db.ScheduleWindowEntity
import dev.velkipo.vetoring.core.data.db.ScopeIds
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import dev.velkipo.vetoring.core.data.db.VetoRingDao
import dev.velkipo.vetoring.core.logging.DebugLogger
import dev.velkipo.vetoring.core.permissions.SystemHealthManager
import dev.velkipo.vetoring.core.permissions.SystemHealthState
import dev.velkipo.vetoring.core.screening.CallScreeningEngine
import dev.velkipo.vetoring.core.screening.PhoneNumberMatcher
import dev.velkipo.vetoring.core.screening.ScreeningDecision
import dev.velkipo.vetoring.core.screening.ScreeningInput
import dev.velkipo.vetoring.core.telephony.ContactLookup
import dev.velkipo.vetoring.core.telephony.ContactPhoneEntry
import dev.velkipo.vetoring.core.telephony.PhoneNumberNormalizer
import dev.velkipo.vetoring.core.telephony.SimDiscoveryState
import dev.velkipo.vetoring.core.telephony.SimManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val dao: VetoRingDao,
    private val simManager: SimManager,
    val healthManager: SystemHealthManager,
    private val contactLookup: ContactLookup,
    val debugLogger: DebugLogger
) : ViewModel() {

    private val _healthState = MutableStateFlow(healthManager.getHealthState())
    val healthState: StateFlow<SystemHealthState> = _healthState.asStateFlow()

    private val _simState = MutableStateFlow(simManager.getActiveSims())
    val simState: StateFlow<SimDiscoveryState> = _simState.asStateFlow()

    private val _contactPhones = MutableStateFlow<List<ContactPhoneEntry>>(emptyList())
    val contactPhones: StateFlow<List<ContactPhoneEntry>> = _contactPhones.asStateFlow()

    private val _debugLogBytes = MutableStateFlow(debugLogger.getLogSizeBytes())
    val debugLogBytes: StateFlow<Long> = _debugLogBytes.asStateFlow()

    private val _toastMessageRes = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val toastMessageRes: SharedFlow<Int> = _toastMessageRes.asSharedFlow()

    val loadedAppConfig: StateFlow<AppConfigEntity?> = dao.observeAppConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val appConfig: StateFlow<AppConfigEntity> = loadedAppConfig
        .map { it ?: AppConfigEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppConfigEntity())

    val diagnostics: StateFlow<List<CallDiagnosticEntity>> = dao.observeDiagnostics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val callHistory: StateFlow<List<CallHistoryEntity>> = dao.observeCallHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val scopeSettingsMap: StateFlow<Map<String, ScopeSettingsEntity>> = dao.observeAllScopeSettings()
        .map { list -> list.associateBy { it.scopeId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val allScheduleWindows: StateFlow<List<ScheduleWindowEntity>> = dao.observeAllScheduleWindows()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allListEntries: StateFlow<List<FilterListEntryEntity>> = dao.observeAllListEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        ensureDefaultsExist()
    }

    private var lastSystemSignature: String? = null

    fun refreshSystemState() {
        val health = healthManager.getHealthState()
        val sims = simManager.getActiveSims()
        _healthState.value = health
        _simState.value = sims
        if (debugLogger.isEnabled()) {
            val sig = formatHealthAndSims(health, sims)
            if (sig != lastSystemSignature) {
                lastSystemSignature = sig
                debugLogger.log("SystemState", sig)
            }
        }
        _debugLogBytes.value = debugLogger.getLogSizeBytes()
    }

    fun setGlobalConfigEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val current = dao.getAppConfig() ?: AppConfigEntity()
            dao.upsertAppConfig(current.copy(useGlobalConfigForAllSims = enabled))
            logUiEvent("AppConfig", "useGlobalConfigForAllSims=$enabled")
        }
    }

    fun setGlobalSharedListsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val current = dao.getAppConfig() ?: AppConfigEntity()
            dao.upsertAppConfig(current.copy(useSharedListsForAllSims = enabled))
            logUiEvent("AppConfig", "useSharedListsForAllSims=$enabled")
        }
    }

    fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch {
            val current = dao.getAppConfig() ?: AppConfigEntity()
            dao.upsertAppConfig(current.copy(onboardingCompleted = completed))
            logUiEvent("Onboarding", "onboardingCompleted=$completed")
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val current = dao.getAppConfig() ?: AppConfigEntity()
            dao.upsertAppConfig(current.copy(useDynamicColor = enabled))
            logUiEvent("Theme", "useDynamicColor=$enabled")
        }
    }

    fun setHistoryRetentionDays(days: Int) {
        val safeDays = days.coerceAtLeast(0)
        viewModelScope.launch {
            val current = dao.getAppConfig() ?: AppConfigEntity()
            dao.upsertAppConfig(current.copy(historyRetentionDays = safeDays))
            if (safeDays > 0) {
                val cutoffMs = System.currentTimeMillis() - (safeDays.toLong() * 86_400_000L)
                dao.deleteCallHistoryBefore(cutoffMs)
            }
            logUiEvent("History", "historyRetentionDays=$safeDays")
        }
    }

    fun resolveListsScopeForHistory(item: CallHistoryEntity): String {
        val currentConfig = appConfig.value
        val allSettings = scopeSettingsMap.value
        val resolved = CallScreeningEngine.resolveEffectiveScopes(
            appConfig = currentConfig,
            slotIndex = item.resolvedSlotIndex,
            subscriptionId = item.resolvedSubscriptionId,
            existingSettingsScopes = allSettings.keys
        )
        val effectiveSettings = allSettings[resolved.settingsScopeId]
            ?: ScopeSettingsEntity(scopeId = resolved.settingsScopeId)
        return CallScreeningEngine.resolveListsScopeId(currentConfig, effectiveSettings)
    }

    fun quickAddHistoryEntryToList(item: CallHistoryEntity, targetListType: ListType) {
        val rawNumber = item.normalizedNumber ?: item.rawHandle ?: return
        val scopeId = resolveListsScopeForHistory(item)
        addListEntry(
            scopeId = scopeId,
            listType = targetListType,
            rawPattern = rawNumber,
            matchType = PatternMatchType.EXACT,
            label = item.contactName.orEmpty()
        )
    }

    fun createOrEnsureSubscriptionScope(subscriptionId: Int) {
        viewModelScope.launch {
            val scopeId = ScopeIds.forSubscription(subscriptionId)
            if (dao.getScopeSettings(scopeId) == null) {
                dao.upsertScopeSettings(
                    ScopeSettingsEntity(
                        scopeId = scopeId,
                        linkedSubscriptionId = subscriptionId
                    )
                )
                logUiEvent("Scope", "Created scopeId=$scopeId linkedSubscriptionId=$subscriptionId")
            }
        }
    }

    fun deleteSubscriptionScope(scopeId: String) {
        if (!ScopeIds.isSubscriptionScope(scopeId)) return
        viewModelScope.launch {
            dao.deleteScopeSettings(scopeId)
            dao.deleteListEntriesForScope(scopeId)
            dao.deleteScheduleWindowsForScope(scopeId)
            logUiEvent("Scope", "Deleted scopeId=$scopeId (rules, lists, schedules)")
        }
    }

    fun updateFilterMode(scopeId: String, mode: FilterMode) {
        updateScopeSettings(scopeId) { it.copy(filterMode = mode) }
    }

    fun updateScopeSettings(scopeId: String, transform: (ScopeSettingsEntity) -> ScopeSettingsEntity) {
        viewModelScope.launch {
            val current = dao.getScopeSettings(scopeId) ?: ScopeSettingsEntity(scopeId = scopeId)
            val updated = transform(current).copy(updatedAtEpochMs = System.currentTimeMillis())
            dao.upsertScopeSettings(updated)
            var createdDefaultWindow = false
            if (updated.scheduleEnabled && dao.getScheduleWindowsForScope(scopeId).isEmpty()) {
                dao.upsertScheduleWindow(ScheduleWindowEntity(scopeId = scopeId))
                createdDefaultWindow = true
            }
            logUiEvent(
                "Rules",
                "Updated ${formatScopeSummary(updated)}, autoCreatedWindow=$createdDefaultWindow"
            )
        }
    }

    fun addScheduleWindow(scopeId: String) {
        viewModelScope.launch {
            val window = ScheduleWindowEntity(
                scopeId = scopeId,
                daysMask = 0b0011111, // Mon..Fri default for new windows
                startMinute = 9 * 60,
                endMinute = 18 * 60
            )
            val id = dao.upsertScheduleWindow(window)
            logUiEvent("Schedule", "Added id=$id ${formatWindowSummary(window)}")
        }
    }

    fun updateScheduleWindow(window: ScheduleWindowEntity) {
        viewModelScope.launch {
            dao.upsertScheduleWindow(window)
            logUiEvent("Schedule", "Updated id=${window.id} ${formatWindowSummary(window)}")
        }
    }

    fun deleteScheduleWindow(id: Long) {
        viewModelScope.launch {
            dao.deleteScheduleWindowById(id)
            logUiEvent("Schedule", "Deleted id=$id")
        }
    }

    fun addListEntry(
        scopeId: String,
        listType: ListType,
        rawPattern: String,
        matchType: PatternMatchType,
        label: String = ""
    ) {
        val normalized = PhoneNumberMatcher.normalizePattern(rawPattern, matchType)
        if (normalized.isBlank()) return

        viewModelScope.launch {
            val oppositeType = if (listType == ListType.BLACKLIST) ListType.WHITELIST else ListType.BLACKLIST
            val existingSame = dao.getListEntries(scopeId, listType)
            val existingOpposite = dao.getListEntries(scopeId, oppositeType)
            val conflictsOpposite = existingOpposite.any {
                PhoneNumberMatcher.hasConflict(normalized, matchType, it)
            }
            val alreadyExists = existingSame.any {
                PhoneNumberMatcher.hasConflict(normalized, matchType, it)
            }
            when {
                conflictsOpposite -> {
                    logUiEvent(
                        "List",
                        "Blocked cross-list conflict scope=$scopeId target=$listType existing=$oppositeType match=$matchType pattern='$normalized'"
                    )
                    _toastMessageRes.tryEmit(R.string.lists_toast_conflict_skipped)
                }
                alreadyExists -> {
                    logUiEvent(
                        "List",
                        "Skipped duplicate scope=$scopeId type=$listType match=$matchType pattern='$normalized'"
                    )
                }
                else -> {
                    val id = dao.insertListEntry(
                        FilterListEntryEntity(
                            scopeId = scopeId,
                            listType = listType,
                            pattern = normalized,
                            matchType = matchType,
                            label = label.trim()
                        )
                    )
                    logUiEvent(
                        "List",
                        "Added id=$id scope=$scopeId type=$listType match=$matchType pattern='$normalized' labelPresent=${label.isNotBlank()}"
                    )
                }
            }
        }
    }

    fun deleteListEntry(id: Long) {
        viewModelScope.launch {
            dao.deleteListEntryById(id)
            logUiEvent("List", "Deleted id=$id")
        }
    }

    fun loadContactsForImport() {
        viewModelScope.launch(Dispatchers.IO) {
            _contactPhones.value = contactLookup.loadContactPhones()
        }
    }

    fun importContactsToList(
        scopeId: String,
        listType: ListType,
        selectedContacts: List<ContactPhoneEntry>
    ) {
        if (selectedContacts.isEmpty()) return
        viewModelScope.launch {
            val oppositeType = if (listType == ListType.BLACKLIST) ListType.WHITELIST else ListType.BLACKLIST
            val existingSame = dao.getListEntries(scopeId, listType)
            val existingOpposite = dao.getListEntries(scopeId, oppositeType)
            val now = System.currentTimeMillis()
            val toInsert = mutableListOf<FilterListEntryEntity>()
            var conflictCount = 0

            for (contact in selectedContacts) {
                val pattern = PhoneNumberMatcher.normalizePattern(contact.normalizedNumber, PatternMatchType.EXACT)
                if (pattern.isBlank()) continue
                if (existingOpposite.any { PhoneNumberMatcher.hasConflict(pattern, PatternMatchType.EXACT, it) }) {
                    conflictCount++
                    continue
                }
                val dupSame = existingSame.any { PhoneNumberMatcher.hasConflict(pattern, PatternMatchType.EXACT, it) } ||
                    toInsert.any { PhoneNumberMatcher.hasConflict(pattern, PatternMatchType.EXACT, it) }
                if (!dupSame) {
                    toInsert.add(
                        FilterListEntryEntity(
                            scopeId = scopeId,
                            listType = listType,
                            pattern = pattern,
                            matchType = PatternMatchType.EXACT,
                            label = contact.name,
                            createdAtEpochMs = now
                        )
                    )
                }
            }
            if (toInsert.isNotEmpty()) {
                dao.insertListEntries(toInsert)
            }
            if (conflictCount > 0) {
                _toastMessageRes.tryEmit(R.string.lists_toast_conflict_skipped)
            }
            logUiEvent(
                "List",
                "Imported contacts scope=$scopeId type=$listType requested=${selectedContacts.size} inserted=${toInsert.size} skippedConflicts=$conflictCount"
            )
        }
    }

    fun importHistoryToList(
        scopeId: String,
        listType: ListType,
        selectedHistory: List<CallHistoryEntity>
    ) {
        if (selectedHistory.isEmpty()) return
        viewModelScope.launch {
            val oppositeType = if (listType == ListType.BLACKLIST) ListType.WHITELIST else ListType.BLACKLIST
            val existingSame = dao.getListEntries(scopeId, listType)
            val existingOpposite = dao.getListEntries(scopeId, oppositeType)
            val now = System.currentTimeMillis()
            val toInsert = mutableListOf<FilterListEntryEntity>()
            var conflictCount = 0

            for (item in selectedHistory) {
                val source = item.normalizedNumber ?: item.rawHandle ?: continue
                val pattern = PhoneNumberMatcher.normalizePattern(source, PatternMatchType.EXACT)
                if (pattern.isBlank()) continue
                if (existingOpposite.any { PhoneNumberMatcher.hasConflict(pattern, PatternMatchType.EXACT, it) }) {
                    conflictCount++
                    continue
                }
                val dupSame = existingSame.any { PhoneNumberMatcher.hasConflict(pattern, PatternMatchType.EXACT, it) } ||
                    toInsert.any { PhoneNumberMatcher.hasConflict(pattern, PatternMatchType.EXACT, it) }
                if (!dupSame) {
                    toInsert.add(
                        FilterListEntryEntity(
                            scopeId = scopeId,
                            listType = listType,
                            pattern = pattern,
                            matchType = PatternMatchType.EXACT,
                            label = item.contactName.orEmpty(),
                            createdAtEpochMs = now
                        )
                    )
                }
            }
            if (toInsert.isNotEmpty()) {
                dao.insertListEntries(toInsert)
            }
            if (conflictCount > 0) {
                _toastMessageRes.tryEmit(R.string.lists_toast_conflict_skipped)
            }
            logUiEvent(
                "List",
                "Imported history scope=$scopeId type=$listType requested=${selectedHistory.size} inserted=${toInsert.size} skippedConflicts=$conflictCount"
            )
        }
    }

    fun simulateCall(
        rawNumber: String,
        isHiddenNumber: Boolean,
        slotIndex: Int?,
        subscriptionId: Int?,
        isInContacts: Boolean,
        hasRecentRepeatCall: Boolean,
        simulatedDayOfWeek: java.time.DayOfWeek = java.time.LocalDateTime.now().dayOfWeek,
        simulatedMinuteOfDay: Int = java.time.LocalDateTime.now().let { it.hour * 60 + it.minute }
    ): ScreeningDecision {
        val currentAppConfig = appConfig.value
        val allSettings = scopeSettingsMap.value
        val resolvedScopes = CallScreeningEngine.resolveEffectiveScopes(
            appConfig = currentAppConfig,
            slotIndex = slotIndex,
            subscriptionId = subscriptionId,
            existingSettingsScopes = allSettings.keys
        )
        val settings = allSettings[resolvedScopes.settingsScopeId]
            ?: ScopeSettingsEntity(scopeId = resolvedScopes.settingsScopeId)
        val listsScopeId = CallScreeningEngine.resolveListsScopeId(currentAppConfig, settings)

        val entries = allListEntries.value
        val whitelist = entries.filter { it.scopeId == listsScopeId && it.listType == ListType.WHITELIST }
        val blacklist = entries.filter { it.scopeId == listsScopeId && it.listType == ListType.BLACKLIST }
        val windows = allScheduleWindows.value.filter { it.scopeId == settings.scopeId }

        val normalized = if (isHiddenNumber) {
            null
        } else {
            PhoneNumberNormalizer.normalize(rawNumber)
                ?.let { PhoneNumberMatcher.normalizeDoubleZero(it) }
                ?.ifBlank { null }
        }

        val simulatedNow = java.time.LocalDateTime.now()
            .with(java.time.temporal.TemporalAdjusters.nextOrSame(simulatedDayOfWeek))
            .withHour((simulatedMinuteOfDay / 60).coerceIn(0, 23))
            .withMinute((simulatedMinuteOfDay % 60).coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)

        return CallScreeningEngine.evaluate(
            input = ScreeningInput(
                isIncoming = true,
                normalizedNumber = normalized,
                isHiddenNumber = isHiddenNumber || normalized.isNullOrBlank(),
                slotIndex = slotIndex,
                subscriptionId = subscriptionId
            ),
            settings = settings,
            whitelist = whitelist,
            blacklist = blacklist,
            isInContacts = isInContacts && !isHiddenNumber,
            hasRecentRepeatCall = hasRecentRepeatCall && !isHiddenNumber,
            scheduleWindows = windows,
            now = simulatedNow
        )
    }

    fun setDebugLoggingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val updatedConfig = (dao.getAppConfig() ?: AppConfigEntity()).copy(debugLoggingEnabled = enabled)
            dao.upsertAppConfig(updatedConfig)
            if (enabled) {
                val health = healthManager.getHealthState()
                val sims = simManager.getActiveSims()
                val scopes = dao.getAllScopeSettings()
                val windows = scopes.flatMap { dao.getScheduleWindowsForScope(it.scopeId) }
                val snapshot = buildFullStateSnapshot(
                    health = health,
                    sims = sims,
                    config = updatedConfig,
                    scopes = scopes,
                    windows = windows,
                    lists = allListEntries.value,
                    diagnosticsList = diagnostics.value,
                    historyCount = callHistory.value.size
                )
                lastSystemSignature = formatHealthAndSims(health, sims)
                debugLogger.setEnabled(true, snapshot)
            } else {
                lastSystemSignature = null
                debugLogger.setEnabled(false)
            }
            _debugLogBytes.value = debugLogger.getLogSizeBytes()
        }
    }

    fun appendExportSnapshot(reason: String) {
        if (!debugLogger.isEnabled()) return
        val snapshot = buildFullStateSnapshot(
            health = healthManager.getHealthState(),
            sims = simManager.getActiveSims(),
            config = appConfig.value,
            scopes = scopeSettingsMap.value.values.sortedBy { it.scopeId },
            windows = allScheduleWindows.value,
            lists = allListEntries.value,
            diagnosticsList = diagnostics.value,
            historyCount = callHistory.value.size
        )
        debugLogger.log("Snapshot:$reason", "\n$snapshot")
        _debugLogBytes.value = debugLogger.getLogSizeBytes()
    }

    fun exportDebugLogToUri(uri: Uri): Boolean {
        appendExportSnapshot("EXPORT_FILE")
        val ok = debugLogger.writeToUri(uri)
        _debugLogBytes.value = debugLogger.getLogSizeBytes()
        return ok
    }

    suspend fun exportBackupToUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val config = dao.getAppConfig() ?: AppConfigEntity()
            val scopes = dao.getAllScopeSettings()
            val windows = scopes.flatMap { dao.getScheduleWindowsForScope(it.scopeId) }
            val lists = allListEntries.value.ifEmpty {
                scopes.flatMap { scope ->
                    dao.getListEntries(scope.scopeId, ListType.BLACKLIST) +
                        dao.getListEntries(scope.scopeId, ListType.WHITELIST)
                }
            }
            val backup = VetoRingBackup(
                appVersion = BuildConfig.VERSION_NAME,
                exportedAtEpochMs = System.currentTimeMillis(),
                appConfig = config,
                scopeSettings = scopes,
                scheduleWindows = windows,
                listEntries = lists
            )
            val json = BackupCodec.encode(backup)
            val stream = appContext.contentResolver.openOutputStream(uri)
                ?: error("Could not open output stream for backup")
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(json)
            }
            logUiEvent(
                "Backup",
                "Exported scopes=${scopes.size} windows=${windows.size} lists=${lists.size}"
            )
            true
        }.getOrElse { err ->
            debugLogger.log("Backup", "Export failed", err)
            false
        }
    }

    suspend fun parseBackupFromUri(uri: Uri): Result<VetoRingBackup> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = appContext.contentResolver.openInputStream(uri)
                ?: error("Could not open backup input stream")
            val rawJson = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            BackupCodec.decode(rawJson).getOrThrow()
        }
    }

    fun applyImportedBackup(backup: VetoRingBackup) {
        viewModelScope.launch {
            val current = dao.getAppConfig() ?: AppConfigEntity()
            val mergedConfig = backup.appConfig.copy(
                id = 1,
                debugLoggingEnabled = current.debugLoggingEnabled,
                onboardingCompleted = true
            )
            dao.replaceConfigurationBackup(
                config = mergedConfig,
                scopes = backup.scopeSettings,
                windows = backup.scheduleWindows,
                listEntries = backup.listEntries
            )
            logUiEvent(
                "Backup",
                "Imported scopes=${backup.scopeSettings.size} windows=${backup.scheduleWindows.size} lists=${backup.listEntries.size}"
            )
            _toastMessageRes.tryEmit(R.string.settings_backup_import_ok)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            dao.clearCallHistory()
            logUiEvent("History", "Cleared call history")
        }
    }

    fun clearDiagnostics() {
        viewModelScope.launch {
            dao.clearDiagnostics()
            logUiEvent("Diagnostics", "Cleared recent diagnostics log")
        }
    }

    fun factoryReset() {
        viewModelScope.launch {
            dao.deleteAllListEntries()
            dao.deleteAllScheduleWindows()
            dao.deleteAllScopeSettings()
            dao.clearCallHistory()
            dao.clearDiagnostics()
            dao.upsertAppConfig(AppConfigEntity())
            listOf(ScopeIds.GLOBAL, ScopeIds.SIM_1, ScopeIds.SIM_2).forEach { scopeId ->
                dao.upsertScopeSettings(ScopeSettingsEntity(scopeId = scopeId))
            }
            lastSystemSignature = null
            debugLogger.setEnabled(false)
            _debugLogBytes.value = 0L
        }
    }

    private fun ensureDefaultsExist() {
        viewModelScope.launch {
            val config = dao.getAppConfig() ?: AppConfigEntity().also {
                dao.upsertAppConfig(it)
            }
            if (config.debugLoggingEnabled != debugLogger.isEnabled()) {
                if (config.debugLoggingEnabled) {
                    val health = healthManager.getHealthState()
                    val sims = simManager.getActiveSims()
                    val scopes = dao.getAllScopeSettings()
                    val windows = scopes.flatMap { dao.getScheduleWindowsForScope(it.scopeId) }
                    val snapshot = buildFullStateSnapshot(
                        health = health,
                        sims = sims,
                        config = config,
                        scopes = scopes,
                        windows = windows,
                        lists = allListEntries.value,
                        diagnosticsList = diagnostics.value,
                        historyCount = callHistory.value.size
                    )
                    lastSystemSignature = formatHealthAndSims(health, sims)
                    debugLogger.setEnabled(true, snapshot)
                } else {
                    debugLogger.setEnabled(false)
                }
                _debugLogBytes.value = debugLogger.getLogSizeBytes()
            }
            listOf(ScopeIds.GLOBAL, ScopeIds.SIM_1, ScopeIds.SIM_2).forEach { scopeId ->
                if (dao.getScopeSettings(scopeId) == null) {
                    dao.upsertScopeSettings(ScopeSettingsEntity(scopeId = scopeId))
                }
            }
        }
    }

    private fun logUiEvent(tag: String, message: String) {
        if (!debugLogger.isEnabled()) return
        debugLogger.log(tag, message)
        _debugLogBytes.value = debugLogger.getLogSizeBytes()
    }

    private fun formatHealthAndSims(health: SystemHealthState, sims: SimDiscoveryState): String {
        val simSummary = when (sims) {
            is SimDiscoveryState.Ready -> if (sims.sims.isEmpty()) {
                "none"
            } else {
                sims.sims.joinToString("; ") {
                    "slot${it.slotIndex + 1}/sub${it.subscriptionId}(name=${it.displayName},carrier=${it.carrierName},eSIM=${it.isEmbedded})"
                }
            }
            SimDiscoveryState.PermissionMissing -> "permission_missing"
        }
        return "health[role=${health.isCallScreeningRoleHeld}, phone=${health.hasPhoneStatePermission}, contacts=${health.hasContactsPermission}, notif=${health.hasNotificationPermission}, unrestrictedBat=${health.isIgnoringBatteryOptimizations}, autoRevokeExempt=${health.isAutoRevokeWhitelisted}, oem=${health.oemVendor}] | sims[$simSummary]"
    }

    private fun formatScopeSummary(s: ScopeSettingsEntity): String {
        return "${s.scopeId}(mode=${s.filterMode}, whitelist=${s.customUseWhitelist}, blacklist=${s.customUseBlacklist}, contacts=${s.customUseContacts}, blockAll=${s.customBlockUnknown}, blockHidden=${s.blockHiddenNumbers}, priority=${s.priorityOrder ?: "default"}, sharedLists=${s.useSharedLists}, action=${s.vetoAction}, skipNotif=${s.skipSystemNotification}, skipLog=${s.skipSystemCallLog}, repeat=${s.repeatCallExceptionEnabled}/${s.repeatCallMinCount}x/${s.repeatCallWindowSeconds}s, sched=${s.scheduleEnabled}/invert=${s.scheduleInvert}, sub=${s.linkedSubscriptionId})"
    }

    private fun formatWindowSummary(w: ScheduleWindowEntity): String {
        return "scope=${w.scopeId} enabled=${w.enabled} daysMask=0x${w.daysMask.toString(16)} time=${"%02d:%02d".format(w.startMinute / 60, w.startMinute % 60)}-${"%02d:%02d".format(w.endMinute / 60, w.endMinute % 60)}"
    }

    private fun buildFullStateSnapshot(
        health: SystemHealthState,
        sims: SimDiscoveryState,
        config: AppConfigEntity,
        scopes: List<ScopeSettingsEntity>,
        windows: List<ScheduleWindowEntity>,
        lists: List<FilterListEntryEntity>,
        diagnosticsList: List<CallDiagnosticEntity>,
        historyCount: Int
    ): String = buildString {
        appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} | Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
        appendLine(formatHealthAndSims(health, sims))
        appendLine("AppConfig: useGlobalConfigForAllSims=${config.useGlobalConfigForAllSims}, useSharedListsForAllSims=${config.useSharedListsForAllSims}, debugLoggingEnabled=${config.debugLoggingEnabled}")
        appendLine("Scopes (${scopes.size}):")
        scopes.forEach { appendLine("  - ${formatScopeSummary(it)}") }
        appendLine("ScheduleWindows (${windows.size}):")
        if (windows.isEmpty()) {
            appendLine("  - none")
        } else {
            windows.forEach { appendLine("  - id=${it.id} ${formatWindowSummary(it)}") }
        }
        val listsByScope = lists.groupBy { it.scopeId to it.listType }
        appendLine("FilterLists (total=${lists.size}):")
        if (listsByScope.isEmpty()) {
            appendLine("  - empty")
        } else {
            listsByScope.entries
                .sortedBy { "${it.key.first}:${it.key.second}" }
                .forEach { (key, entries) ->
                    val byMatch = entries.groupingBy { it.matchType }.eachCount()
                    appendLine("  - ${key.first} ${key.second}: count=${entries.size} ($byMatch)")
                }
        }
        appendLine("DB Counts: history=$historyCount, recentDiagnostics=${diagnosticsList.size}")
        if (diagnosticsList.isNotEmpty()) {
            appendLine("Latest Diagnostics (up to 5):")
            diagnosticsList.take(5).forEach { d ->
                appendLine("  - ts=${d.timestampEpochMs} dir=${d.direction} sim=slot${d.resolvedSlotIndex?.plus(1)}/sub${d.resolvedSubscriptionId}(${d.resolvedSimName},eSIM=${d.isEmbeddedSim}) method=${d.resolutionMethod} elapsed=${d.elapsedMs}ms verdict=${d.verdict} account=${d.accountComponent}/${d.accountId}")
            }
        }
    }.trimEnd()
}
