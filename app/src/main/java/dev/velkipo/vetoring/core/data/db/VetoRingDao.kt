package dev.velkipo.vetoring.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VetoRingDao {
    // --- Diagnostics ---
    @Query("SELECT * FROM call_diagnostics ORDER BY timestampEpochMs DESC LIMIT 200")
    fun observeDiagnostics(): Flow<List<CallDiagnosticEntity>>

    @Insert
    suspend fun insertDiagnostic(entry: CallDiagnosticEntity)

    @Query("DELETE FROM call_diagnostics")
    suspend fun clearDiagnostics()

    // --- App Config ---
    @Query("SELECT * FROM app_config WHERE id = 1 LIMIT 1")
    fun observeAppConfig(): Flow<AppConfigEntity?>

    @Query("SELECT * FROM app_config WHERE id = 1 LIMIT 1")
    suspend fun getAppConfig(): AppConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppConfig(config: AppConfigEntity)

    // --- Scope Settings ---
    @Query("SELECT * FROM scope_settings ORDER BY scopeId ASC")
    fun observeAllScopeSettings(): Flow<List<ScopeSettingsEntity>>

    @Query("SELECT * FROM scope_settings")
    suspend fun getAllScopeSettings(): List<ScopeSettingsEntity>

    @Query("SELECT * FROM scope_settings WHERE scopeId = :scopeId LIMIT 1")
    suspend fun getScopeSettings(scopeId: String): ScopeSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScopeSettings(settings: ScopeSettingsEntity)

    @Query("DELETE FROM scope_settings WHERE scopeId = :scopeId")
    suspend fun deleteScopeSettings(scopeId: String)

    @Query("DELETE FROM scope_settings")
    suspend fun deleteAllScopeSettings()

    // --- Schedule Windows ---
    @Query("SELECT * FROM schedule_windows ORDER BY id ASC")
    fun observeAllScheduleWindows(): Flow<List<ScheduleWindowEntity>>

    @Query("SELECT * FROM schedule_windows WHERE scopeId = :scopeId ORDER BY id ASC")
    suspend fun getScheduleWindowsForScope(scopeId: String): List<ScheduleWindowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduleWindow(window: ScheduleWindowEntity): Long

    @Query("DELETE FROM schedule_windows WHERE id = :id")
    suspend fun deleteScheduleWindowById(id: Long)

    @Query("DELETE FROM schedule_windows WHERE scopeId = :scopeId")
    suspend fun deleteScheduleWindowsForScope(scopeId: String)

    @Query("DELETE FROM schedule_windows")
    suspend fun deleteAllScheduleWindows()

    // --- Filter Lists ---
    @Query("SELECT * FROM filter_list_entries ORDER BY createdAtEpochMs DESC")
    fun observeAllListEntries(): Flow<List<FilterListEntryEntity>>

    @Query("SELECT * FROM filter_list_entries WHERE scopeId = :scopeId AND listType = :listType")
    suspend fun getListEntries(scopeId: String, listType: ListType): List<FilterListEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListEntry(entry: FilterListEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListEntries(entries: List<FilterListEntryEntity>)

    @Query("DELETE FROM filter_list_entries WHERE id = :id")
    suspend fun deleteListEntryById(id: Long)

    @Query("DELETE FROM filter_list_entries WHERE scopeId = :scopeId")
    suspend fun deleteListEntriesForScope(scopeId: String)

    @Query("DELETE FROM filter_list_entries")
    suspend fun deleteAllListEntries()

    // --- Call History ---
    @Query("SELECT * FROM call_history ORDER BY timestampEpochMs DESC LIMIT 500")
    fun observeCallHistory(): Flow<List<CallHistoryEntity>>

    @Query("SELECT * FROM call_history WHERE timestampEpochMs >= :sinceEpochMs ORDER BY timestampEpochMs DESC LIMIT 500")
    suspend fun getRecentCallHistory(sinceEpochMs: Long): List<CallHistoryEntity>

    @Insert
    suspend fun insertCallHistory(entry: CallHistoryEntity)

    @Query("DELETE FROM call_history WHERE timestampEpochMs < :beforeEpochMs")
    suspend fun deleteCallHistoryBefore(beforeEpochMs: Long)

    @Query("DELETE FROM call_history")
    suspend fun clearCallHistory()

    // --- Backup Restore (atomic) ---
    @Transaction
    suspend fun replaceConfigurationBackup(
        config: AppConfigEntity,
        scopes: List<ScopeSettingsEntity>,
        windows: List<ScheduleWindowEntity>,
        listEntries: List<FilterListEntryEntity>
    ) {
        deleteAllListEntries()
        deleteAllScheduleWindows()
        deleteAllScopeSettings()
        upsertAppConfig(config)
        scopes.forEach { upsertScopeSettings(it) }
        windows.forEach { upsertScheduleWindow(it) }
        if (listEntries.isNotEmpty()) {
            insertListEntries(listEntries)
        }
    }
}
