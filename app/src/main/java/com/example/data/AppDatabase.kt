package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "win_containers")
data class WinContainerEntity(
  @PrimaryKey val id: String,
  val name: String,
  val windowsVersion: String,
  val graphicsBackend: String,
  val translator: String,
  val resolution: String,
  val audioDriver: String,
  val launchArgs: String = "",
  val networkEnabled: Boolean = true,
  val networkMode: String = "NAT Virtual",
  val dnsServers: String = "8.8.8.8, 1.1.1.1",
  val proxyUrl: String = "",
  val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "installed_exes")
data class InstalledExeEntity(
  @PrimaryKey val id: String,
  val containerId: String,
  val displayName: String,
  val fileName: String,
  val absolutePath: String,
  val virtualWindowsPath: String,
  val architecture: String,
  val peFormat: String,
  val subsystem: String,
  val fileSizeBytes: Long,
  val sha256: String,
  val compatibilityScore: Int,
  val installerType: String?,
  val launchArgs: String = "",
  val lastOpenedMs: Long = 0L,
  val installedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface WinContainerDao {
  @Query("SELECT * FROM win_containers ORDER BY createdAtMs ASC")
  fun observeAll(): Flow<List<WinContainerEntity>>

  @Query("SELECT * FROM win_containers ORDER BY createdAtMs ASC")
  suspend fun getAllOnce(): List<WinContainerEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(container: WinContainerEntity)

  @Update
  suspend fun update(container: WinContainerEntity)

  @Query("DELETE FROM win_containers WHERE id = :id")
  suspend fun deleteById(id: String)
}

@Dao
interface InstalledExeDao {
  @Query("SELECT * FROM installed_exes ORDER BY installedAtMs DESC")
  fun observeAll(): Flow<List<InstalledExeEntity>>

  @Query("SELECT * FROM installed_exes WHERE containerId = :containerId ORDER BY installedAtMs DESC")
  fun observeByContainer(containerId: String): Flow<List<InstalledExeEntity>>

  @Query("SELECT * FROM installed_exes WHERE absolutePath = :path LIMIT 1")
  suspend fun findByPath(path: String): InstalledExeEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(exe: InstalledExeEntity)

  @Query("UPDATE installed_exes SET lastOpenedMs = :timestampMs WHERE id = :id")
  suspend fun updateLastOpened(id: String, timestampMs: Long)

  @Query("DELETE FROM installed_exes WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM installed_exes WHERE containerId = :containerId")
  suspend fun deleteByContainer(containerId: String)
}

@Database(
  entities = [WinContainerEntity::class, InstalledExeEntity::class],
  version = 2,
  exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun containerDao(): WinContainerDao
  abstract fun installedExeDao(): InstalledExeDao

  companion object {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          AppDatabase::class.java,
          "winbox_local.db"
        ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
      }
    }
  }
}
