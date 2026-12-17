package dev.freovensh0.liman.data.repository

import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.PlatformKind
import dev.freovensh0.liman.core.model.ScopeIds
import dev.freovensh0.liman.core.model.TransferDirection
import dev.freovensh0.liman.core.model.TransferKind
import dev.freovensh0.liman.core.model.TransferRecord
import dev.freovensh0.liman.core.model.TransferStatus
import dev.freovensh0.liman.data.local.DeviceDao
import dev.freovensh0.liman.data.local.DeviceEntity
import dev.freovensh0.liman.data.local.SettingDao
import dev.freovensh0.liman.data.local.SettingEntity
import dev.freovensh0.liman.data.local.TransferDao
import dev.freovensh0.liman.data.local.TransferEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DeviceRepository(private val dao: DeviceDao) {
    fun observeDevices(scopeId: String = ScopeIds.LOCAL): Flow<List<Device>> =
        dao.observeAll(scopeId).map { list -> list.map { it.toDomain() } }

    fun observeDevice(id: String, scopeId: String = ScopeIds.LOCAL): Flow<Device?> =
        dao.observeById(scopeId, id).map { it?.toDomain() }

    suspend fun getDevice(id: String, scopeId: String = ScopeIds.LOCAL): Device? =
        dao.getById(scopeId, id)?.toDomain()

    suspend fun findByAddress(host: String, port: Int, scopeId: String = ScopeIds.LOCAL): Device? =
        dao.findByAddress(scopeId, host, port)?.toDomain()

    suspend fun save(device: Device, scopeId: String = ScopeIds.LOCAL) {
        dao.upsert(device.toEntity(scopeId))
    }

    suspend fun delete(id: String, now: Long, scopeId: String = ScopeIds.LOCAL) {
        dao.softDelete(scopeId, id, now)
    }
}

class TransferRepository(private val dao: TransferDao) {
    fun observeRecent(limit: Int = 50, scopeId: String = ScopeIds.LOCAL): Flow<List<TransferRecord>> =
        dao.observeRecent(scopeId, limit).map { list -> list.map { it.toDomain() } }

    fun observeForDevice(deviceId: String, limit: Int = 50, scopeId: String = ScopeIds.LOCAL): Flow<List<TransferRecord>> =
        dao.observeForDevice(scopeId, deviceId, limit).map { list -> list.map { it.toDomain() } }

    suspend fun save(record: TransferRecord, scopeId: String = ScopeIds.LOCAL) {
        dao.upsert(record.toEntity(scopeId))
    }
}

class SettingsRepository(private val dao: SettingDao) {
    fun observe(key: String): Flow<String?> = dao.observe(key)

    suspend fun get(key: String): String? = dao.get(key)

    suspend fun put(key: String, value: String) {
        dao.put(SettingEntity(key = key, value = value))
    }
}

fun DeviceEntity.toDomain(): Device = Device(
    id = id,
    name = name,
    kind = runCatching { DeviceKind.valueOf(kind) }.getOrDefault(DeviceKind.COMPANION),
    platform = runCatching { PlatformKind.valueOf(platform) }.getOrDefault(PlatformKind.UNKNOWN),
    host = host,
    port = port,
    token = token,
    opencodeUrl = opencodeUrl,
    sshUser = sshUser,
    sshPort = sshPort,
    lastSeenAt = lastSeenAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Device.toEntity(scopeId: String): DeviceEntity = DeviceEntity(
    id = id,
    scopeId = scopeId,
    name = name,
    kind = kind.name,
    platform = platform.name,
    host = host,
    port = port,
    token = token,
    opencodeUrl = opencodeUrl,
    sshUser = sshUser,
    sshPort = sshPort,
    lastSeenAt = lastSeenAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = false,
)

fun TransferEntity.toDomain(): TransferRecord = TransferRecord(
    id = id,
    deviceId = deviceId,
    direction = runCatching { TransferDirection.valueOf(direction) }.getOrDefault(TransferDirection.SENT),
    kind = runCatching { TransferKind.valueOf(kind) }.getOrDefault(TransferKind.FILE),
    displayName = displayName,
    byteCount = byteCount,
    status = runCatching { TransferStatus.valueOf(status) }.getOrDefault(TransferStatus.FAILED),
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun TransferRecord.toEntity(scopeId: String): TransferEntity = TransferEntity(
    id = id,
    scopeId = scopeId,
    deviceId = deviceId,
    direction = direction.name,
    kind = kind.name,
    displayName = displayName,
    byteCount = byteCount,
    status = status.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = false,
)
