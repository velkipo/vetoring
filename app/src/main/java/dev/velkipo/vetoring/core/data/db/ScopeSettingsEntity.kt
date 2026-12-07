package dev.velkipo.vetoring.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scope_settings")
data class ScopeSettingsEntity(
    @PrimaryKey
    val scopeId: String,
    val filterMode: FilterMode = FilterMode.DISABLED,
    val vetoAction: VetoAction = VetoAction.REJECT,
    val skipSystemNotification: Boolean = true,
    val skipSystemCallLog: Boolean = false,
    val blockHiddenNumbers: Boolean = false,
    val useSharedLists: Boolean = false,
    val repeatCallExceptionEnabled: Boolean = false,
    val repeatCallWindowSeconds: Int = 180,
    val repeatCallMinCount: Int = 2,
    val scheduleEnabled: Boolean = false,
    val scheduleInvert: Boolean = false,
    val scheduleDaysMask: Int = 0b1111111,
    val scheduleStartMinute: Int = 0,
    val scheduleEndMinute: Int = 1439,
    val linkedSubscriptionId: Int? = null,
    val priorityOrder: String? = null,
    val customUseWhitelist: Boolean = true,
    val customUseBlacklist: Boolean = true,
    val customUseContacts: Boolean = true,
    val customBlockUnknown: Boolean = false,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)
