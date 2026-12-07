package dev.velkipo.vetoring.core.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "filter_list_entries",
    indices = [
        Index(value = ["scopeId", "listType"])
    ]
)
data class FilterListEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val scopeId: String,
    val listType: ListType,
    val pattern: String,
    val matchType: PatternMatchType,
    val label: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis()
)
