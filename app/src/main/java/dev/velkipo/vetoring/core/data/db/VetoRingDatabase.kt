package dev.velkipo.vetoring.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

class VetoRingConverters {
    @TypeConverter
    fun fromFilterMode(value: FilterMode): String = value.name

    @TypeConverter
    fun toFilterMode(value: String): FilterMode =
        runCatching { FilterMode.valueOf(value) }.getOrDefault(FilterMode.DISABLED)

    @TypeConverter
    fun fromVetoAction(value: VetoAction): String = value.name

    @TypeConverter
    fun toVetoAction(value: String): VetoAction =
        runCatching { VetoAction.valueOf(value) }.getOrDefault(VetoAction.REJECT)

    @TypeConverter
    fun fromListType(value: ListType): String = value.name

    @TypeConverter
    fun toListType(value: String): ListType =
        runCatching { ListType.valueOf(value) }.getOrDefault(ListType.BLACKLIST)

    @TypeConverter
    fun fromPatternMatchType(value: PatternMatchType): String = value.name

    @TypeConverter
    fun toPatternMatchType(value: String): PatternMatchType =
        runCatching { PatternMatchType.valueOf(value) }.getOrDefault(PatternMatchType.EXACT)

    @TypeConverter
    fun fromCallVerdict(value: CallVerdict): String = value.name

    @TypeConverter
    fun toCallVerdict(value: String): CallVerdict =
        runCatching { CallVerdict.valueOf(value) }.getOrDefault(CallVerdict.ALLOW)

    @TypeConverter
    fun fromScreeningReason(value: ScreeningReason): String = value.name

    @TypeConverter
    fun toScreeningReason(value: String): ScreeningReason =
        runCatching { ScreeningReason.valueOf(value) }.getOrDefault(ScreeningReason.DEFAULT_ALLOW)
}

@Database(
    entities = [
        CallDiagnosticEntity::class,
        ScopeSettingsEntity::class,
        AppConfigEntity::class,
        FilterListEntryEntity::class,
        CallHistoryEntity::class,
        ScheduleWindowEntity::class
    ],
    version = 8,
    exportSchema = true
)
@TypeConverters(VetoRingConverters::class)
abstract class VetoRingDatabase : RoomDatabase() {
    abstract fun dao(): VetoRingDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_config` (
                        `id` INTEGER NOT NULL,
                        `useGlobalConfigForAllSims` INTEGER NOT NULL,
                        `useSharedListsForAllSims` INTEGER NOT NULL,
                        `historyRetentionDays` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `filter_list_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `scopeId` TEXT NOT NULL,
                        `listType` TEXT NOT NULL,
                        `pattern` TEXT NOT NULL,
                        `matchType` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_filter_list_entries_scopeId_listType` ON `filter_list_entries` (`scopeId`, `listType`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `call_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampEpochMs` INTEGER NOT NULL,
                        `rawHandle` TEXT,
                        `normalizedNumber` TEXT,
                        `contactName` TEXT,
                        `handlePresentation` TEXT NOT NULL,
                        `resolvedSubscriptionId` INTEGER,
                        `resolvedSlotIndex` INTEGER,
                        `resolvedSimName` TEXT,
                        `appliedScopeId` TEXT NOT NULL,
                        `verdict` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `matchedPattern` TEXT,
                        `elapsedMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_call_history_timestampEpochMs` ON `call_history` (`timestampEpochMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_call_history_normalizedNumber_timestampEpochMs` ON `call_history` (`normalizedNumber`, `timestampEpochMs`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `scope_settings` ADD COLUMN `priorityOrder` TEXT")
                db.execSQL("ALTER TABLE `scope_settings` ADD COLUMN `customUseWhitelist` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `scope_settings` ADD COLUMN `customUseBlacklist` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `scope_settings` ADD COLUMN `customUseContacts` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `scope_settings` ADD COLUMN `customBlockUnknown` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `scope_settings` ADD COLUMN `scheduleInvert` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `schedule_windows` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `scopeId` TEXT NOT NULL,
                        `daysMask` INTEGER NOT NULL,
                        `startMinute` INTEGER NOT NULL,
                        `endMinute` INTEGER NOT NULL,
                        `enabled` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_schedule_windows_scopeId` ON `schedule_windows` (`scopeId`)"
                )
                db.execSQL(
                    """
                    INSERT INTO `schedule_windows` (`scopeId`, `daysMask`, `startMinute`, `endMinute`, `enabled`)
                    SELECT `scopeId`, `scheduleDaysMask`, `scheduleStartMinute`, `scheduleEndMinute`, 1
                    FROM `scope_settings`
                    WHERE `scheduleEnabled` = 1
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `app_config` ADD COLUMN `debugLoggingEnabled` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `scope_settings` ADD COLUMN `repeatCallMinCount` INTEGER NOT NULL DEFAULT 2")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `app_config` ADD COLUMN `onboardingCompleted` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `app_config` ADD COLUMN `useDynamicColor` INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VetoRingDatabase =
        Room.databaseBuilder(
            context,
            VetoRingDatabase::class.java,
            "vetoring.db"
        )
            .addMigrations(
                VetoRingDatabase.MIGRATION_1_2,
                VetoRingDatabase.MIGRATION_2_3,
                VetoRingDatabase.MIGRATION_3_4,
                VetoRingDatabase.MIGRATION_4_5,
                VetoRingDatabase.MIGRATION_5_6,
                VetoRingDatabase.MIGRATION_6_7,
                VetoRingDatabase.MIGRATION_7_8
            )
            .build()

    @Provides
    fun provideDao(db: VetoRingDatabase): VetoRingDao = db.dao()
}
