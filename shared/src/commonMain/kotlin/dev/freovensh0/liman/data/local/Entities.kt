package dev.freovensh0.liman.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val id: String,
    val scopeId: String,
    val name: String,
    val kind: String,
    val platform: String,
    val host: String,
    val port: Int,
    val token: String?,
    val opencodeUrl: String?,
    val sshUser: String?,
    val sshPort: Int?,
    val lastSeenAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
)

@Entity(tableName = "transfers")
data class TransferEntity(
    @PrimaryKey val id: String,
    val scopeId: String,
    val deviceId: String,
    val direction: String,
    val kind: String,
    val displayName: String,
    val byteCount: Long,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)
