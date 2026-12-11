package com.example.data.repository

import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.local.SettingsDataStore
import com.example.data.storage.StorageStats
import com.example.data.storage.VideoStorageManager
import com.example.model.AppSettings
import com.example.model.DarkModeOption
import com.example.model.DefaultQualityOption
import com.example.model.DownloadLocationOption
import com.example.model.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class DownloadRepository(
  private val dao: DownloadDao,
  private val storageManager: VideoStorageManager,
  private val settingsDataStore: SettingsDataStore,
) {
  val activeDownloads: Flow<List<DownloadEntity>> = dao.observeActiveDownloads()
  val completedDownloads: Flow<List<DownloadEntity>> = dao.observeCompletedDownloads()
  val allDownloads: Flow<List<DownloadEntity>> = dao.observeAllDownloads()
  val settings: Flow<AppSettings> = settingsDataStore.settingsFlow

  fun observeById(id: String): Flow<DownloadEntity?> = dao.observeById(id)

  suspend fun getById(id: String): DownloadEntity? = dao.getById(id)

  suspend fun findExisting(url: String, resolution: String): DownloadEntity? =
    dao.findExisting(url, resolution)

  suspend fun insert(entity: DownloadEntity) = dao.insert(entity)

  suspend fun updateStatus(
    id: String,
    status: DownloadStatus,
    errorCode: String? = null,
    errorEn: String? = null,
    errorBn: String? = null,
  ) = dao.updateStatus(id, status, errorCode, errorEn, errorBn)

  suspend fun updateProgress(
    id: String,
    downloadedBytes: Long,
    fileSize: Long,
    progress: Int,
    speed: Long,
    etaSeconds: Long,
    supportsResume: Boolean,
  ) = dao.updateProgress(id, downloadedBytes, fileSize, progress, speed, etaSeconds, supportsResume)

  suspend fun markCompleted(id: String, finalSize: Long, filePath: String) =
    dao.markCompleted(id, finalSize, filePath, System.currentTimeMillis())

  suspend fun updateLastPosition(id: String, positionMs: Long) =
    dao.updateLastPosition(id, positionMs)

  suspend fun updateDuration(id: String, durationMs: Long) =
    dao.updateDuration(id, durationMs)

  suspend fun renameVideo(entity: DownloadEntity, newTitle: String) =
    withContext(Dispatchers.IO) {
      val trimmed = newTitle.trim()
      if (trimmed.isBlank()) return@withContext
      val updatedPath = storageManager.renameStoredFile(entity.filePath, trimmed)
      dao.update(entity.copy(title = trimmed, filePath = updatedPath ?: entity.filePath))
    }

  suspend fun deleteCompletedVideo(entity: DownloadEntity) =
    withContext(Dispatchers.IO) {
      storageManager.deleteStoredFile(entity.filePath)
      dao.deleteById(entity.id)
    }

  suspend fun clearCompletedHistory(deleteFilesToo: Boolean) =
    withContext(Dispatchers.IO) {
      if (deleteFilesToo) {
        dao.getCompletedList().forEach { storageManager.deleteStoredFile(it.filePath) }
      }
      dao.deleteAllCompleted()
    }

  suspend fun synchronizeLibraryWithStorage() =
    withContext(Dispatchers.IO) {
      val completed = dao.getCompletedList()
      completed.forEach { item ->
        if (!storageManager.isFileAccessible(item.filePath)) {
          dao.deleteById(item.id)
        } else if (item.durationMs <= 0L && item.filePath != null) {
          val extracted = storageManager.extractDurationMs(item.filePath)
          if (extracted > 0L) {
            dao.updateDuration(item.id, extracted)
          }
        }
      }
    }

  suspend fun getStorageStats(): StorageStats =
    withContext(Dispatchers.IO) {
      val completedBytes = dao.getCompletedList().sumOf { it.fileSize.coerceAtLeast(0L) }
      storageManager.computeStorageStats(completedBytes)
    }

  suspend fun clearCache(): Long =
    withContext(Dispatchers.IO) {
      val activeIds =
        (dao.getDownloadingList() + dao.getQueuedList()).map { it.id }.toSet()
      storageManager.clearCache(activeIds)
    }

  suspend fun getCurrentSettings(): AppSettings = settingsDataStore.settingsFlow.first()

  suspend fun setDefaultQuality(option: DefaultQualityOption) =
    settingsDataStore.setDefaultQuality(option)

  suspend fun setDownloadLocation(option: DownloadLocationOption) =
    settingsDataStore.setDownloadLocation(option)

  suspend fun setMaxSimultaneousDownloads(count: Int) =
    settingsDataStore.setMaxSimultaneousDownloads(count)

  suspend fun setWifiOnlyDownloads(enabled: Boolean) =
    settingsDataStore.setWifiOnlyDownloads(enabled)

  suspend fun setBackgroundDownloadsEnabled(enabled: Boolean) =
    settingsDataStore.setBackgroundDownloadsEnabled(enabled)

  suspend fun setDarkMode(option: DarkModeOption) = settingsDataStore.setDarkMode(option)
}
