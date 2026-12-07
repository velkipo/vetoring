package dev.velkipo.vetoring.core.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "schedule_windows",
    indices = [
        Index(value = ["scopeId"])
    ]
)
data class ScheduleWindowEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val scopeId: String,
    val daysMask: Int = 0b1111111, // Mon (bit 0) .. Sun (bit 6)
    val startMinute: Int = 8 * 60,
    val endMinute: Int = 20 * 60,
    val enabled: Boolean = true
)
