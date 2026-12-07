package dev.velkipo.vetoring.core.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "call_history",
    indices = [
        Index(value = ["timestampEpochMs"]),
        Index(value = ["normalizedNumber", "timestampEpochMs"])
    ]
)
data class CallHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestampEpochMs: Long,
    val rawHandle: String?,
    val normalizedNumber: String?,
    val contactName: String?,
    val handlePresentation: String,
    val resolvedSubscriptionId: Int?,
    val resolvedSlotIndex: Int?,
    val resolvedSimName: String?,
    val appliedScopeId: String,
    val verdict: CallVerdict,
    val reason: ScreeningReason,
    val matchedPattern: String? = null,
    val elapsedMs: Long
)
