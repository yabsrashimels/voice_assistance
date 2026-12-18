package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val rawText: String,
    val commandLabel: String,
    val responseText: String,
    val category: String,
    val languageCode: String,
    val timestamp: Long,
    val succeeded: Boolean,
)
