package com.example.data

import com.example.data.db.CommandHistoryDao
import com.example.data.db.CommandHistoryEntity
import com.example.domain.CommandHistoryItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CommandHistoryRepository(
    private val dao: CommandHistoryDao,
) {
    fun observeRecent(limit: Int = 5): Flow<List<CommandHistoryItem>> {
        return dao.observeRecent(limit).map { list -> list.map { it.toDomain() } }
    }

    fun observeAll(): Flow<List<CommandHistoryItem>> {
        return dao.observeAll().map { list -> list.map { it.toDomain() } }
    }

    suspend fun record(
        rawText: String,
        commandLabel: String,
        responseText: String,
        category: String,
        languageCode: String,
        succeeded: Boolean,
        timestamp: Long = System.currentTimeMillis(),
    ): Long {
        return dao.insert(
            CommandHistoryEntity(
                rawText = rawText.trim(),
                commandLabel = commandLabel,
                responseText = responseText,
                category = category,
                languageCode = languageCode,
                timestamp = timestamp,
                succeeded = succeeded,
            ),
        )
    }

    suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }

    private fun CommandHistoryEntity.toDomain(): CommandHistoryItem {
        return CommandHistoryItem(
            id = id,
            rawText = rawText,
            commandLabel = commandLabel,
            responseText = responseText,
            category = category,
            languageCode = languageCode,
            timestamp = timestamp,
            succeeded = succeeded,
        )
    }
}
