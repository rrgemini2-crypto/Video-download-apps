package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.model.DownloadStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
  @Query(
    "SELECT * FROM downloads WHERE status IN ('QUEUED', 'DOWNLOADING', 'PAUSED', 'FAILED') ORDER BY createdAt DESC"
  )
  fun observeActiveDownloads(): Flow<List<DownloadEntity>>

  @Query("SELECT * FROM downloads WHERE status = 'COMPLETED' ORDER BY completedAt DESC")
  fun observeCompletedDownloads(): Flow<List<DownloadEntity>>

  @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
  fun observeAllDownloads(): Flow<List<DownloadEntity>>

  @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): DownloadEntity?

  @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
  fun observeById(id: String): Flow<DownloadEntity?>

  @Query(
    "SELECT * FROM downloads WHERE url = :url AND resolution = :resolution AND status != 'CANCELLED' LIMIT 1"
  )
  suspend fun findExisting(url: String, resolution: String): DownloadEntity?

  @Query("SELECT * FROM downloads WHERE status = 'DOWNLOADING'")
  suspend fun getDownloadingList(): List<DownloadEntity>

  @Query("SELECT * FROM downloads WHERE status = 'QUEUED' ORDER BY createdAt ASC")
  suspend fun getQueuedList(): List<DownloadEntity>

  @Query("SELECT * FROM downloads WHERE status = 'COMPLETED'")
  suspend fun getCompletedList(): List<DownloadEntity>

  @Query("SELECT COUNT(*) FROM downloads WHERE status = 'DOWNLOADING'")
  suspend fun getActiveDownloadingCount(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: DownloadEntity)

  @Update
  suspend fun update(entity: DownloadEntity)

  @Query(
    "UPDATE downloads SET downloadedBytes = :downloadedBytes, fileSize = :fileSize, progress = :progress, downloadSpeed = :speed, etaSeconds = :etaSeconds, supportsResume = :supportsResume WHERE id = :id"
  )
  suspend fun updateProgress(
    id: String,
    downloadedBytes: Long,
    fileSize: Long,
    progress: Int,
    speed: Long,
    etaSeconds: Long,
    supportsResume: Boolean,
  )

  @Query(
    "UPDATE downloads SET status = :status, errorCode = :errorCode, errorMessageEn = :errorEn, errorMessageBn = :errorBn, downloadSpeed = 0, etaSeconds = -1 WHERE id = :id"
  )
  suspend fun updateStatus(
    id: String,
    status: DownloadStatus,
    errorCode: String? = null,
    errorEn: String? = null,
    errorBn: String? = null,
  )

  @Query(
    "UPDATE downloads SET status = 'COMPLETED', progress = 100, downloadedBytes = :finalSize, fileSize = :finalSize, filePath = :filePath, partialFilePath = NULL, downloadSpeed = 0, etaSeconds = 0, completedAt = :completedAt, errorCode = NULL, errorMessageEn = NULL, errorMessageBn = NULL WHERE id = :id"
  )
  suspend fun markCompleted(
    id: String,
    finalSize: Long,
    filePath: String,
    completedAt: Long,
  )

  @Query("UPDATE downloads SET title = :newTitle WHERE id = :id")
  suspend fun updateTitle(id: String, newTitle: String)

  @Query("UPDATE downloads SET lastPositionMs = :positionMs WHERE id = :id")
  suspend fun updateLastPosition(id: String, positionMs: Long)

  @Query("UPDATE downloads SET durationMs = :durationMs WHERE id = :id")
  suspend fun updateDuration(id: String, durationMs: Long)

  @Query("DELETE FROM downloads WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM downloads WHERE status = 'COMPLETED'")
  suspend fun deleteAllCompleted()
}
