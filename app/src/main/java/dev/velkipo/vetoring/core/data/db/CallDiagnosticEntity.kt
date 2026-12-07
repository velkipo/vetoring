package dev.velkipo.vetoring.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "call_diagnostics")
data class CallDiagnosticEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestampEpochMs: Long,
    val direction: String,
    val rawHandle: String?,
    val normalizedNumber: String?,
    val handlePresentation: String,
    val accountComponent: String?,
    val accountId: String?,
    val resolvedSubscriptionId: Int?,
    val resolvedSlotIndex: Int?,
    val resolvedSimName: String?,
    val isEmbeddedSim: Boolean?,
    val resolutionMethod: String,
    val elapsedMs: Long,
    val verdict: String
)
