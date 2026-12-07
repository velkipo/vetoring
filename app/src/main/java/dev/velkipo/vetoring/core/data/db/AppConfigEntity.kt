package dev.velkipo.vetoring.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_config")
data class AppConfigEntity(
    @PrimaryKey
    val id: Int = 1,
    val useGlobalConfigForAllSims: Boolean = true,
    val useSharedListsForAllSims: Boolean = true,
    val historyRetentionDays: Int = 90,
    val debugLoggingEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val useDynamicColor: Boolean = false
)
