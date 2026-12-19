package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TargetDeviceDao {
    @Query("SELECT * FROM target_devices ORDER BY lastConnectedAt DESC, id DESC")
    fun observeAllDevices(): Flow<List<TargetDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(device: TargetDeviceEntity): Long

    @Query("UPDATE target_devices SET lastConnectedAt = :timestamp WHERE id = :id")
    suspend fun touchLastConnected(id: Long, timestamp: Long)

    @Query("UPDATE target_devices SET name = :name WHERE id = :id")
    suspend fun renameDevice(id: Long, name: String)

    @Query("DELETE FROM target_devices WHERE id = :id")
    suspend fun deleteDeviceById(id: Long)
}

@Dao
interface AppShortcutDao {
    @Query("SELECT * FROM app_shortcuts ORDER BY isBuiltIn DESC, id ASC")
    fun observeAllShortcuts(): Flow<List<AppShortcutEntity>>

    @Query("SELECT COUNT(*) FROM app_shortcuts")
    suspend fun countShortcuts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(shortcut: AppShortcutEntity): Long

    @Update
    suspend fun updateShortcut(shortcut: AppShortcutEntity)

    @Query("DELETE FROM app_shortcuts WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomShortcut(id: Long)
}

@Dao
interface SessionLogDao {
    @Query("SELECT * FROM session_logs ORDER BY timestampMs DESC LIMIT 60")
    fun observeRecentLogs(): Flow<List<SessionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: SessionLogEntity)

    @Query("DELETE FROM session_logs")
    suspend fun clearLogs()
}
