package com.example.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.repository.DownloadRepository
import com.example.data.storage.VideoStorageManager
import com.example.model.AppError
import com.example.model.DownloadStatus
import com.example.model.VideoMetadata
import com.example.model.VideoQualityOption
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface EnqueueResult {
  data class Enqueued(val downloadId: String) : EnqueueResult

  data class Rejected(val error: AppError) : EnqueueResult
}

class DownloadManagerEngine(
  private val context: Context,
  private val dao: DownloadDao,
  private val repository: DownloadRepository,
  private val storageManager: VideoStorageManager,
  private val notificationHelper: DownloadNotificationHelper,
) : VideoDownloadManager {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val schedulerMutex = Mutex()
  private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

  override suspend fun enqueueDownload(
    metadata: VideoMetadata,
    quality: VideoQualityOption,
  ): EnqueueResult {
    val existing = repository.findExisting(quality.downloadUrl, quality.resolution)
    if (existing != null) {
      if (existing.status == DownloadStatus.COMPLETED && !storageManager.isFileAccessible(existing.filePath)) {
        dao.deleteById(existing.id)
      } else {
        return EnqueueResult.Rejected(AppError.DuplicateDownload)
      }
    }

    if (!storageManager.hasEnoughSpace(quality.fileSizeBytes)) {
      return EnqueueResult.Rejected(AppError.InsufficientStorage)
    }

    val id = UUID.randomUUID().toString()
    val entity =
      DownloadEntity(
        id = id,
        url = quality.downloadUrl,
        sourceUrl = metadata.sourceUrl,
        title = metadata.title,
        thumbnail = metadata.thumbnailUrl,
        resolution = quality.resolution,
        format = quality.format,
        sourcePlatform = metadata.sourceName,
        durationMs = metadata.durationMs,
        fileSize = quality.fileSizeBytes,
        downloadedBytes = 0L,
        progress = 0,
        downloadSpeed = 0L,
        etaSeconds = -1L,
        status = DownloadStatus.QUEUED,
        filePath = null,
        partialFilePath = storageManager.getStagingFile(id).absolutePath,
        supportsResume = quality.supportsRange,
        createdAt = System.currentTimeMillis(),
      )
    repository.insert(entity)
    scheduleNextQueuedDownloads()
    return EnqueueResult.Enqueued(id)
  }

  override suspend fun pauseDownload(downloadId: String) {
    repository.updateStatus(downloadId, DownloadStatus.PAUSED)
    workManager.cancelUniqueWork(uniqueWorkName(downloadId))
    notificationHelper.cancelProgressNotification(downloadId)
    scheduleNextQueuedDownloads()
  }

  override suspend fun resumeDownload(downloadId: String) {
    val entity = repository.getById(downloadId) ?: return
    if (!storageManager.hasEnoughSpace((entity.fileSize - entity.downloadedBytes).coerceAtLeast(0L))) {
      repository.updateStatus(
        downloadId,
        DownloadStatus.FAILED,
        AppError.InsufficientStorage.code,
        AppError.InsufficientStorage.messageEn,
        AppError.InsufficientStorage.messageBn,
      )
      return
    }
    repository.updateStatus(downloadId, DownloadStatus.QUEUED)
    scheduleNextQueuedDownloads()
  }

  override suspend fun retryDownload(downloadId: String) {
    resumeDownload(downloadId)
  }

  override suspend fun cancelDownload(downloadId: String) {
    repository.updateStatus(downloadId, DownloadStatus.CANCELLED)
    workManager.cancelUniqueWork(uniqueWorkName(downloadId))
    notificationHelper.cancelProgressNotification(downloadId)
    storageManager.deleteStagingFile(downloadId)
    dao.deleteById(downloadId)
    scheduleNextQueuedDownloads()
  }

  fun scheduleNextQueuedDownloadsAsync() {
    scope.launch { scheduleNextQueuedDownloads() }
  }

  override suspend fun scheduleNextQueuedDownloads() =
    schedulerMutex.withLock {
      val settings = repository.getCurrentSettings()
      val maxConcurrent = settings.maxSimultaneousDownloads.coerceIn(1, 5)
      val activeCount = dao.getActiveDownloadingCount()
      val availableSlots = (maxConcurrent - activeCount).coerceAtLeast(0)
      if (availableSlots <= 0) return@withLock

      val queued = dao.getQueuedList().take(availableSlots)
      for (item in queued) {
        startWorkerFor(item.id, settings.wifiOnlyDownloads)
      }
    }

  override suspend fun recoverOnStartup() {
    repository.synchronizeLibraryWithStorage()

    val downloading = dao.getDownloadingList()
    for (item in downloading) {
      val infos = runCatching { workManager.getWorkInfosForUniqueWork(uniqueWorkName(item.id)).get() }.getOrNull()
      val isRunning =
        infos?.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED } == true
      if (!isRunning) {
        val staging = storageManager.getStagingFile(item.id)
        val savedBytes = if (staging.exists()) staging.length() else item.downloadedBytes
        val pct =
          if (item.fileSize > 0L) ((savedBytes * 100L) / item.fileSize).toInt().coerceIn(0, 99) else item.progress
        repository.updateProgress(
          id = item.id,
          downloadedBytes = savedBytes,
          fileSize = item.fileSize,
          progress = pct,
          speed = 0L,
          etaSeconds = -1L,
          supportsResume = item.supportsResume,
        )
        repository.updateStatus(item.id, DownloadStatus.PAUSED)
      }
    }
    scheduleNextQueuedDownloads()
  }

  private suspend fun startWorkerFor(downloadId: String, wifiOnly: Boolean) {
    repository.updateStatus(downloadId, DownloadStatus.DOWNLOADING)
    val networkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
    val constraints = Constraints.Builder().setRequiredNetworkType(networkType).build()
    val input = Data.Builder().putString(DownloadWorker.KEY_DOWNLOAD_ID, downloadId).build()

    val request =
      OneTimeWorkRequestBuilder<DownloadWorker>()
        .setConstraints(constraints)
        .setInputData(input)
        .addTag("clipvault_download")
        .build()

    workManager.enqueueUniqueWork(
      uniqueWorkName(downloadId),
      ExistingWorkPolicy.REPLACE,
      request,
    )
  }

  private fun uniqueWorkName(downloadId: String): String = "download_$downloadId"
}
