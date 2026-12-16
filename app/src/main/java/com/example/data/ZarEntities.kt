package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_commands")
data class CustomCommandEntity(
    @PrimaryKey val trigger: String,
    val expansion: String,
    val description: String = "",
    val isPinned: Boolean = false,
    val pinOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "usage_stats")
data class UsageStatEntity(
    @PrimaryKey val targetKey: String,
    val useCount: Int = 0,
    val lastUsedAt: Long = 0L,
    val firstSeenAt: Long = System.currentTimeMillis(),
    val lastHourOfDay: Int = -1
)

@Entity(tableName = "mounted_folders")
data class MountedFolderEntity(
    @PrimaryKey val uri: String,
    val label: String,
    val mountedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "quick_notes")
data class QuickNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val commandText: String,
    val executedAt: Long = System.currentTimeMillis()
)
