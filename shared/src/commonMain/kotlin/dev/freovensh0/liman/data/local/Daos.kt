package dev.freovensh0.liman.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices WHERE scopeId = :scopeId AND isDeleted = 0 ORDER BY name COLLATE NOCASE")
    fun observeAll(scopeId: String): Flow<List<DeviceEntity>>

    @Query("SELECT * FROM devices WHERE scopeId = :scopeId AND id = :id AND isDeleted = 0 LIMIT 1")
    fun observeById(scopeId: String, id: String): Flow<DeviceEntity?>

    @Query("SELECT * FROM devices WHERE scopeId = :scopeId AND id = :id AND isDeleted = 0 LIMIT 1")
    suspend fun getById(scopeId: String, id: String): DeviceEntity?

    @Query("SELECT * FROM devices WHERE scopeId = :scopeId AND host = :host AND port = :port AND isDeleted = 0 LIMIT 1")
    suspend fun findByAddress(scopeId: String, host: String, port: Int): DeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DeviceEntity)

    @Query("UPDATE devices SET isDeleted = 1, updatedAt = :updatedAt WHERE scopeId = :scopeId AND id = :id")
    suspend fun softDelete(scopeId: String, id: String, updatedAt: Long)
}

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfers WHERE scopeId = :scopeId AND isDeleted = 0 ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(scopeId: String, limit: Int): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfers WHERE scopeId = :scopeId AND deviceId = :deviceId AND isDeleted = 0 ORDER BY createdAt DESC LIMIT :limit")
    fun observeForDevice(scopeId: String, deviceId: String, limit: Int): Flow<List<TransferEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TransferEntity)
}

@Dao
interface SettingDao {
    @Query("SELECT value FROM settings WHERE `key` = :key LIMIT 1")
    fun observe(key: String): Flow<String?>

    @Query("SELECT value FROM settings WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: SettingEntity)
}
