package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomCommandDao {
    @Query("SELECT * FROM custom_commands ORDER BY isPinned DESC, pinOrder ASC, trigger ASC")
    fun observeAll(): Flow<List<CustomCommandEntity>>

    @Query("SELECT * FROM custom_commands")
    suspend fun getAllOnce(): List<CustomCommandEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(command: CustomCommandEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(commands: List<CustomCommandEntity>)

    @Query("DELETE FROM custom_commands WHERE trigger = :trigger")
    suspend fun deleteByTrigger(trigger: String)

    @Query("DELETE FROM custom_commands")
    suspend fun clearAll()
}

@Dao
interface UsageStatDao {
    @Query("SELECT * FROM usage_stats")
    fun observeAll(): Flow<List<UsageStatEntity>>

    @Query("SELECT * FROM usage_stats")
    suspend fun getAllOnce(): List<UsageStatEntity>

    @Query("SELECT * FROM usage_stats WHERE targetKey = :key LIMIT 1")
    suspend fun getByKey(key: String): UsageStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: UsageStatEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(stats: List<UsageStatEntity>)

    @Query("DELETE FROM usage_stats")
    suspend fun clearAll()
}

@Dao
interface MountedFolderDao {
    @Query("SELECT * FROM mounted_folders ORDER BY mountedAt DESC")
    fun observeAll(): Flow<List<MountedFolderEntity>>

    @Query("SELECT * FROM mounted_folders ORDER BY mountedAt DESC")
    suspend fun getAllOnce(): List<MountedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: MountedFolderEntity)

    @Query("DELETE FROM mounted_folders WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)
}

@Dao
interface QuickNoteDao {
    @Query("SELECT * FROM quick_notes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<QuickNoteEntity>>

    @Query("SELECT * FROM quick_notes ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<QuickNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: QuickNoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<QuickNoteEntity>)

    @Query("DELETE FROM quick_notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM quick_notes")
    suspend fun clearAll()
}

@Dao
interface CommandHistoryDao {
    @Query("SELECT * FROM command_history ORDER BY executedAt DESC LIMIT 80")
    fun observeRecent(): Flow<List<CommandHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: CommandHistoryEntity)

    @Query("DELETE FROM command_history WHERE id NOT IN (SELECT id FROM command_history ORDER BY executedAt DESC LIMIT 80)")
    suspend fun trimOld()

    @Query("DELETE FROM command_history")
    suspend fun clearAll()
}
