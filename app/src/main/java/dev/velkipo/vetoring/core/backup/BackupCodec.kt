package dev.velkipo.vetoring.core.backup

import dev.velkipo.vetoring.core.data.db.AppConfigEntity
import dev.velkipo.vetoring.core.data.db.FilterListEntryEntity
import dev.velkipo.vetoring.core.data.db.FilterMode
import dev.velkipo.vetoring.core.data.db.ListType
import dev.velkipo.vetoring.core.data.db.PatternMatchType
import dev.velkipo.vetoring.core.data.db.ScheduleWindowEntity
import dev.velkipo.vetoring.core.data.db.ScopeIds
import dev.velkipo.vetoring.core.data.db.ScopeSettingsEntity
import dev.velkipo.vetoring.core.data.db.VetoAction
import dev.velkipo.vetoring.core.screening.CallScreeningEngine
import dev.velkipo.vetoring.core.screening.PhoneNumberMatcher

data class VetoRingBackup(
    val schemaVersion: Int = BackupCodec.CURRENT_SCHEMA_VERSION,
    val appVersion: String = "",
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val appConfig: AppConfigEntity = AppConfigEntity(),
    val scopeSettings: List<ScopeSettingsEntity> = emptyList(),
    val scheduleWindows: List<ScheduleWindowEntity> = emptyList(),
    val listEntries: List<FilterListEntryEntity> = emptyList()
)

/**
 * Encodes and validates local JSON backups of VetoRing configuration, schedules, and filter lists.
 */
object BackupCodec {

    const val CURRENT_SCHEMA_VERSION = 1
    private val VALID_RETENTION_DAYS = setOf(0, 7, 30, 90, 365)

    fun encode(backup: VetoRingBackup): String {
        val root = linkedMapOf<String, Any?>(
            "schemaVersion" to backup.schemaVersion,
            "appVersion" to backup.appVersion,
            "exportedAtEpochMs" to backup.exportedAtEpochMs,
            "appConfig" to linkedMapOf(
                "useGlobalConfigForAllSims" to backup.appConfig.useGlobalConfigForAllSims,
                "useSharedListsForAllSims" to backup.appConfig.useSharedListsForAllSims,
                "historyRetentionDays" to backup.appConfig.historyRetentionDays,
                "useDynamicColor" to backup.appConfig.useDynamicColor
            ),
            "scopeSettings" to backup.scopeSettings
                .sortedBy { it.scopeId }
                .map { s ->
                    linkedMapOf<String, Any?>(
                        "scopeId" to s.scopeId,
                        "filterMode" to s.filterMode.name,
                        "vetoAction" to s.vetoAction.name,
                        "skipSystemNotification" to s.skipSystemNotification,
                        "skipSystemCallLog" to s.skipSystemCallLog,
                        "blockHiddenNumbers" to s.blockHiddenNumbers,
                        "useSharedLists" to s.useSharedLists,
                        "repeatCallExceptionEnabled" to s.repeatCallExceptionEnabled,
                        "repeatCallWindowSeconds" to s.repeatCallWindowSeconds,
                        "repeatCallMinCount" to s.repeatCallMinCount,
                        "scheduleEnabled" to s.scheduleEnabled,
                        "scheduleInvert" to s.scheduleInvert,
                        "scheduleDaysMask" to s.scheduleDaysMask,
                        "scheduleStartMinute" to s.scheduleStartMinute,
                        "scheduleEndMinute" to s.scheduleEndMinute,
                        "linkedSubscriptionId" to s.linkedSubscriptionId,
                        "priorityOrder" to s.priorityOrder,
                        "customUseWhitelist" to s.customUseWhitelist,
                        "customUseBlacklist" to s.customUseBlacklist,
                        "customUseContacts" to s.customUseContacts,
                        "customBlockUnknown" to s.customBlockUnknown
                    )
                },
            "scheduleWindows" to backup.scheduleWindows.map { w ->
                linkedMapOf<String, Any?>(
                    "scopeId" to w.scopeId,
                    "daysMask" to w.daysMask,
                    "startMinute" to w.startMinute,
                    "endMinute" to w.endMinute,
                    "enabled" to w.enabled
                )
            },
            "listEntries" to backup.listEntries.map { e ->
                linkedMapOf<String, Any?>(
                    "scopeId" to e.scopeId,
                    "listType" to e.listType.name,
                    "pattern" to e.pattern,
                    "matchType" to e.matchType.name,
                    "label" to e.label,
                    "createdAtEpochMs" to e.createdAtEpochMs
                )
            }
        )
        return BackupJson.stringify(root)
    }

    fun decode(rawJson: String): Result<VetoRingBackup> = runCatching {
        require(rawJson.isNotBlank()) { "Backup file is empty" }
        val root = BackupJson.parseObject(rawJson)

        val schemaVersion = root.reqInt("schemaVersion")
        require(schemaVersion in 1..CURRENT_SCHEMA_VERSION) {
            "Unsupported backup schemaVersion=$schemaVersion"
        }

        val appVersion = root.optString("appVersion").orEmpty()
        val exportedAtEpochMs = root.optLong("exportedAtEpochMs") ?: System.currentTimeMillis()

        val configMap = root.reqObject("appConfig")
        val rawRetention = configMap.optInt("historyRetentionDays") ?: 90
        val safeRetention = if (rawRetention in VALID_RETENTION_DAYS) rawRetention else rawRetention.coerceAtLeast(0)
        val appConfig = AppConfigEntity(
            id = 1,
            useGlobalConfigForAllSims = configMap.optBoolean("useGlobalConfigForAllSims") ?: true,
            useSharedListsForAllSims = configMap.optBoolean("useSharedListsForAllSims") ?: true,
            historyRetentionDays = safeRetention,
            debugLoggingEnabled = false,
            onboardingCompleted = true,
            useDynamicColor = configMap.optBoolean("useDynamicColor") ?: false
        )

        val now = System.currentTimeMillis()
        val rawScopes = root.reqArray("scopeSettings").map { item ->
            val obj = item.asObject("scopeSettings entry")
            val scopeId = obj.reqString("scopeId").trim()
            require(scopeId.isNotEmpty()) { "scopeSettings entry has blank scopeId" }
            ScopeSettingsEntity(
                scopeId = scopeId,
                filterMode = obj.optEnum("filterMode", FilterMode.DISABLED),
                vetoAction = obj.optEnum("vetoAction", VetoAction.REJECT),
                skipSystemNotification = obj.optBoolean("skipSystemNotification") ?: true,
                skipSystemCallLog = obj.optBoolean("skipSystemCallLog") ?: false,
                blockHiddenNumbers = obj.optBoolean("blockHiddenNumbers") ?: false,
                useSharedLists = obj.optBoolean("useSharedLists") ?: false,
                repeatCallExceptionEnabled = obj.optBoolean("repeatCallExceptionEnabled") ?: false,
                repeatCallWindowSeconds = (obj.optInt("repeatCallWindowSeconds") ?: 180).coerceIn(5, 3659),
                repeatCallMinCount = (obj.optInt("repeatCallMinCount") ?: CallScreeningEngine.MIN_REPEAT_CALL_COUNT)
                    .coerceIn(CallScreeningEngine.MIN_REPEAT_CALL_COUNT, CallScreeningEngine.MAX_REPEAT_CALL_COUNT),
                scheduleEnabled = obj.optBoolean("scheduleEnabled") ?: false,
                scheduleInvert = obj.optBoolean("scheduleInvert") ?: false,
                scheduleDaysMask = (obj.optInt("scheduleDaysMask") ?: 0b1111111) and 0b1111111,
                scheduleStartMinute = (obj.optInt("scheduleStartMinute") ?: 0).coerceIn(0, 1439),
                scheduleEndMinute = (obj.optInt("scheduleEndMinute") ?: 1439).coerceIn(0, 1439),
                linkedSubscriptionId = obj.optInt("linkedSubscriptionId"),
                priorityOrder = obj.optString("priorityOrder"),
                customUseWhitelist = obj.optBoolean("customUseWhitelist") ?: true,
                customUseBlacklist = obj.optBoolean("customUseBlacklist") ?: true,
                customUseContacts = obj.optBoolean("customUseContacts") ?: true,
                customBlockUnknown = obj.optBoolean("customBlockUnknown") ?: false,
                updatedAtEpochMs = now
            )
        }

        val scopeMap = linkedMapOf<String, ScopeSettingsEntity>()
        rawScopes.forEach { scopeMap[it.scopeId] = it }
        listOf(ScopeIds.GLOBAL, ScopeIds.SIM_1, ScopeIds.SIM_2).forEach { requiredScope ->
            scopeMap.putIfAbsent(requiredScope, ScopeSettingsEntity(scopeId = requiredScope, updatedAtEpochMs = now))
        }

        val windows = root.optArray("scheduleWindows").orEmpty().map { item ->
            val obj = item.asObject("scheduleWindows entry")
            val scopeId = obj.reqString("scopeId").trim()
            require(scopeId.isNotEmpty()) { "scheduleWindows entry has blank scopeId" }
            ScheduleWindowEntity(
                id = 0L,
                scopeId = scopeId,
                daysMask = (obj.optInt("daysMask") ?: 0b1111111) and 0b1111111,
                startMinute = (obj.optInt("startMinute") ?: 0).coerceIn(0, 1439),
                endMinute = (obj.optInt("endMinute") ?: 1439).coerceIn(0, 1439),
                enabled = obj.optBoolean("enabled") ?: true
            )
        }

        val cleanEntries = mutableListOf<FilterListEntryEntity>()
        val rawEntries = root.reqArray("listEntries")
        for (item in rawEntries) {
            val obj = item.asObject("listEntries entry")
            val scopeId = obj.reqString("scopeId").trim()
            require(scopeId.isNotEmpty()) { "listEntries entry has blank scopeId" }
            val listType = obj.reqEnum<ListType>("listType")
            val matchType = obj.optEnum("matchType", PatternMatchType.EXACT)
            val normalizedPattern = PhoneNumberMatcher.normalizePattern(obj.reqString("pattern"), matchType)
            if (normalizedPattern.isBlank()) continue

            // Prevent duplicates and opposite-list conflicts inside the same scope.
            val sameScopeEntries = cleanEntries.filter { it.scopeId == scopeId }
            val hasConflictOrDup = sameScopeEntries.any { existing ->
                PhoneNumberMatcher.hasConflict(normalizedPattern, matchType, existing)
            }
            if (!hasConflictOrDup) {
                cleanEntries.add(
                    FilterListEntryEntity(
                        id = 0L,
                        scopeId = scopeId,
                        listType = listType,
                        pattern = normalizedPattern,
                        matchType = matchType,
                        label = obj.optString("label").orEmpty().trim(),
                        createdAtEpochMs = obj.optLong("createdAtEpochMs") ?: now
                    )
                )
            }
        }

        VetoRingBackup(
            schemaVersion = schemaVersion,
            appVersion = appVersion,
            exportedAtEpochMs = exportedAtEpochMs,
            appConfig = appConfig,
            scopeSettings = scopeMap.values.toList(),
            scheduleWindows = windows,
            listEntries = cleanEntries
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun Any?.asObject(label: String): Map<String, Any?> =
        this as? Map<String, Any?> ?: throw IllegalArgumentException("Expected JSON object for $label")

    private fun Map<String, Any?>.reqObject(key: String): Map<String, Any?> =
        this[key].asObject(key)

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.reqArray(key: String): List<Any?> =
        this[key] as? List<Any?> ?: throw IllegalArgumentException("Missing JSON array '$key'")

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.optArray(key: String): List<Any?>? =
        this[key] as? List<Any?>

    private fun Map<String, Any?>.reqString(key: String): String =
        this[key] as? String ?: throw IllegalArgumentException("Missing string '$key'")

    private fun Map<String, Any?>.optString(key: String): String? =
        this[key] as? String

    private fun Map<String, Any?>.reqInt(key: String): Int =
        (this[key] as? Number)?.toInt() ?: throw IllegalArgumentException("Missing integer '$key'")

    private fun Map<String, Any?>.optInt(key: String): Int? =
        (this[key] as? Number)?.toInt()

    private fun Map<String, Any?>.optLong(key: String): Long? =
        (this[key] as? Number)?.toLong()

    private fun Map<String, Any?>.optBoolean(key: String): Boolean? =
        this[key] as? Boolean

    private inline fun <reified T : Enum<T>> Map<String, Any?>.optEnum(key: String, default: T): T {
        val raw = this[key] as? String ?: return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    private inline fun <reified T : Enum<T>> Map<String, Any?>.reqEnum(key: String): T {
        val raw = reqString(key)
        return enumValueOf(raw)
    }
}
