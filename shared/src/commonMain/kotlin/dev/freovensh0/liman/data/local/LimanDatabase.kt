package dev.freovensh0.liman.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor

@Database(
    entities = [DeviceEntity::class, TransferEntity::class, SettingEntity::class],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(LimanDatabaseConstructor::class)
abstract class LimanDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao

    abstract fun transferDao(): TransferDao

    abstract fun settingDao(): SettingDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object LimanDatabaseConstructor : RoomDatabaseConstructor<LimanDatabase>

interface DatabaseProvider {
    fun build(): LimanDatabase
}
