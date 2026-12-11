package com.example.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.ClipVaultApplication
import com.example.model.AppError
import com.example.model.DownloadStatus
import com.example.network.MediaMetadataResolver
import java.io.FileOutputStream
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import okhttp3.Request

class DownloadWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  companion object {
    const val KEY_DOWNLOAD_ID = "download_id"
  }

  override suspend fun doWork(): Result {
    val downloadId = inputData.getString(KEY_DOWNLOAD_ID) ?: return Result.failure()
    val app = applicationContext as ClipVaultApplication
    val repository = app.repository
    val storageManager = app.storageManager
    val networkMonitor = app.networkMonitor
    val notificationHelper = app.notificationHelper
    val engine = app.downloadManagerEngine
    val okHttpClient = app.okHttpClient

    val entity = repository.getById(downloadId) ?: return Result.failure()
    if (entity.status == DownloadStatus.COMPLETED || entity.status == DownloadStatus.CANCELLED) {
      return Result.success()
    }

    val settings = repository.getCurrentSettings()
    if (!networkMonitor.isOnline()) {
      failTask(downloadId, entity.title, AppError.NoInternet)
      engine.scheduleNextQueuedDownloads()
      return Result.failure()
    }
    if (settings.wifiOnlyDownloads && !networkMonitor.isOnWifi()) {
      repository.updateStatus(downloadId, DownloadStatus.QUEUED)
      engine.scheduleNextQueuedDownloads()
      return Result.retry()
    }

    val stagingFile = storageManager.getStagingFile(downloadId)
    var existingBytes = if (stagingFile.exists()) stagingFile.length() else 0L

    if (!storageManager.hasEnoughSpace(entity.fileSize - existingBytes)) {
      failTask(downloadId, entity.title, AppError.InsufficientStorage)
      engine.scheduleNextQueuedDownloads()
      return Result.failure()
    }

    repository.updateStatus(downloadId, DownloadStatus.DOWNLOADING)

    if (settings.backgroundDownloadsEnabled) {
      runCatching {
        setForeground(
          notificationHelper.createForegroundInfo(
            downloadId = downloadId,
            workerId = id,
            title = entity.title,
            progress = entity.progress,
            speedBytesPerSec = 0L,
            etaSeconds = -1L,
            indeterminate = true,
          )
        )
      }
    }

    try {
      val reqBuilder =
        Request.Builder().url(entity.url).header("User-Agent", MediaMetadataResolver.USER_AGENT)
      if (existingBytes > 0L) {
        reqBuilder.header("Range", "bytes=$existingBytes-")
      }

      okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
        when (response.code) {
          401, 403, 410 -> {
            failTask(downloadId, entity.title, AppError.ExpiredMediaUrl)
            engine.scheduleNextQueuedDownloads()
            return Result.failure()
          }
          416 -> {
            // Range not satisfiable: check if file is already complete or restart from 0
            if (entity.fileSize > 0L && existingBytes >= entity.fileSize) {
              return finalizeCompletedDownload(
                downloadId = downloadId,
                title = entity.title,
                format = entity.format,
                knownDurationMs = entity.durationMs,
                stagingFile = stagingFile,
                locationOption = settings.downloadLocation,
              )
            } else {
              stagingFile.delete()
              existingBytes = 0L
              failTask(downloadId, entity.title, AppError.ResumeNotSupported)
              engine.scheduleNextQueuedDownloads()
              return Result.failure()
            }
          }
          !in 200..299 -> {
            val err =
              if (response.code >= 500 || response.code == 404) {
                AppError.ServerUnavailable
              } else {
                AppError.HttpError(response.code)
              }
            failTask(downloadId, entity.title, err)
            engine.scheduleNextQueuedDownloads()
            return Result.failure()
          }
        }

        val isPartial = response.code == 206
        var resumeSupported =
          isPartial || response.header("Accept-Ranges").orEmpty().contains("bytes", ignoreCase = true)

        if (existingBytes > 0L && !isPartial) {
          // Server ignored Range header and sent 200 OK from byte 0
          stagingFile.delete()
          existingBytes = 0L
          resumeSupported = false
          repository.updateStatus(
            id = downloadId,
            status = DownloadStatus.DOWNLOADING,
            errorCode = AppError.ResumeNotSupported.code,
            errorEn = AppError.ResumeNotSupported.messageEn,
            errorBn = AppError.ResumeNotSupported.messageBn,
          )
        }

        val body = response.body
        if (body == null) {
          failTask(downloadId, entity.title, AppError.ServerUnavailable)
          engine.scheduleNextQueuedDownloads()
          return Result.failure()
        }

        val contentLength = body.contentLength()
        val totalBytes =
          when {
            isPartial && contentLength > 0L -> existingBytes + contentLength
            !isPartial && contentLength > 0L -> contentLength
            entity.fileSize > 0L -> entity.fileSize
            else -> -1L
          }

        if (totalBytes > 0L && !storageManager.hasEnoughSpace(totalBytes - existingBytes)) {
          failTask(downloadId, entity.title, AppError.InsufficientStorage)
          engine.scheduleNextQueuedDownloads()
          return Result.failure()
        }

        val buffer = ByteArray(64 * 1024)
        var downloaded = existingBytes
        var lastUiUpdateMs = System.currentTimeMillis()
        var lastNotifUpdateMs = System.currentTimeMillis()
        var windowStartMs = System.currentTimeMillis()
        var windowBytes = 0L
        var currentSpeed = 0L

        body.byteStream().use { inputStream ->
          FileOutputStream(stagingFile, isPartial && existingBytes > 0L).use { outputStream ->
            while (true) {
              if (isStopped) {
                outputStream.flush()
                handleWorkerStopped(downloadId, downloaded, totalBytes, resumeSupported)
                engine.scheduleNextQueuedDownloads()
                return Result.success()
              }

              val latest = repository.getById(downloadId)
              if (latest == null || latest.status == DownloadStatus.CANCELLED) {
                outputStream.flush()
                storageManager.deleteStagingFile(downloadId)
                notificationHelper.cancelProgressNotification(downloadId)
                engine.scheduleNextQueuedDownloads()
                return Result.success()
              }
              if (latest.status == DownloadStatus.PAUSED) {
                outputStream.flush()
                val pct = computeProgress(downloaded, totalBytes)
                repository.updateProgress(
                  id = downloadId,
                  downloadedBytes = downloaded,
                  fileSize = totalBytes,
                  progress = pct,
                  speed = 0L,
                  etaSeconds = -1L,
                  supportsResume = resumeSupported,
                )
                notificationHelper.cancelProgressNotification(downloadId)
                engine.scheduleNextQueuedDownloads()
                return Result.success()
              }

              val read = inputStream.read(buffer)
              if (read == -1) break

              outputStream.write(buffer, 0, read)
              downloaded += read
              windowBytes += read

              val now = System.currentTimeMillis()
              val windowElapsed = now - windowStartMs
              if (windowElapsed >= 800L) {
                currentSpeed = (windowBytes * 1000L) / windowElapsed.coerceAtLeast(1L)
                windowStartMs = now
                windowBytes = 0L
              }

              if (now - lastUiUpdateMs >= 400L) {
                lastUiUpdateMs = now
                val pct = computeProgress(downloaded, totalBytes)
                val eta =
                  if (totalBytes > 0L && currentSpeed > 0L) {
                    (totalBytes - downloaded).coerceAtLeast(0L) / currentSpeed
                  } else {
                    -1L
                  }
                repository.updateProgress(
                  id = downloadId,
                  downloadedBytes = downloaded,
                  fileSize = totalBytes,
                  progress = pct,
                  speed = currentSpeed,
                  etaSeconds = eta,
                  supportsResume = resumeSupported,
                )

                if (settings.backgroundDownloadsEnabled && now - lastNotifUpdateMs >= 900L) {
                  lastNotifUpdateMs = now
                  runCatching {
                    setForeground(
                      notificationHelper.createForegroundInfo(
                        downloadId = downloadId,
                        workerId = id,
                        title = entity.title,
                        progress = pct,
                        speedBytesPerSec = currentSpeed,
                        etaSeconds = eta,
                        indeterminate = totalBytes <= 0L,
                      )
                    )
                  }
                }
              }
            }
            outputStream.flush()
          }
        }

        // Verify downloaded file integrity before completion
        val actualLength = stagingFile.length()
        if (actualLength <= 0L || (totalBytes > 0L && actualLength < totalBytes)) {
          failTask(downloadId, entity.title, AppError.DownloadInterrupted)
          engine.scheduleNextQueuedDownloads()
          return Result.failure()
        }

        val result =
          finalizeCompletedDownload(
            downloadId = downloadId,
            title = entity.title,
            format = entity.format,
            knownDurationMs = entity.durationMs,
            stagingFile = stagingFile,
            locationOption = settings.downloadLocation,
          )
        engine.scheduleNextQueuedDownloads()
        return result
      }
    } catch (ce: CancellationException) {
      handleWorkerStopped(downloadId, stagingFile.length(), entity.fileSize, entity.supportsResume)
      engine.scheduleNextQueuedDownloads()
      throw ce
    } catch (_: UnknownHostException) {
      failTask(downloadId, entity.title, AppError.NoInternet)
      engine.scheduleNextQueuedDownloads()
      return Result.failure()
    } catch (_: SocketTimeoutException) {
      failTask(downloadId, entity.title, AppError.ServerUnavailable)
      engine.scheduleNextQueuedDownloads()
      return Result.failure()
    } catch (t: Throwable) {
      val err =
        if (!networkMonitor.isOnline()) AppError.NoInternet
        else AppError.DownloadInterrupted
      failTask(downloadId, entity.title, err)
      engine.scheduleNextQueuedDownloads()
      return Result.failure()
    }
  }

  private suspend fun finalizeCompletedDownload(
    downloadId: String,
    title: String,
    format: String,
    knownDurationMs: Long,
    stagingFile: java.io.File,
    locationOption: com.example.model.DownloadLocationOption,
  ): Result {
    val app = applicationContext as ClipVaultApplication
    val finalSize = stagingFile.length()
    val exportResult = app.storageManager.exportToLibrary(stagingFile, title, format, locationOption)
    val savedPath =
      exportResult.getOrElse {
        failTask(downloadId, title, AppError.InsufficientStorage)
        return Result.failure()
      }

    if (knownDurationMs <= 0L) {
      val duration = app.storageManager.extractDurationMs(savedPath)
      if (duration > 0L) {
        app.repository.updateDuration(downloadId, duration)
      }
    }

    app.repository.markCompleted(downloadId, finalSize, savedPath)
    app.notificationHelper.cancelProgressNotification(downloadId)
    app.notificationHelper.showCompletionNotification(downloadId, title, finalSize)
    return Result.success()
  }

  private suspend fun handleWorkerStopped(
    downloadId: String,
    downloadedBytes: Long,
    totalBytes: Long,
    supportsResume: Boolean,
  ) {
    val app = applicationContext as ClipVaultApplication
    val latest = app.repository.getById(downloadId) ?: return
    when (latest.status) {
      DownloadStatus.CANCELLED -> {
        app.storageManager.deleteStagingFile(downloadId)
      }
      DownloadStatus.PAUSED -> {
        app.repository.updateProgress(
          id = downloadId,
          downloadedBytes = downloadedBytes,
          fileSize = totalBytes,
          progress = computeProgress(downloadedBytes, totalBytes),
          speed = 0L,
          etaSeconds = -1L,
          supportsResume = supportsResume,
        )
      }
      DownloadStatus.DOWNLOADING -> {
        app.repository.updateProgress(
          id = downloadId,
          downloadedBytes = downloadedBytes,
          fileSize = totalBytes,
          progress = computeProgress(downloadedBytes, totalBytes),
          speed = 0L,
          etaSeconds = -1L,
          supportsResume = supportsResume,
        )
        app.repository.updateStatus(downloadId, DownloadStatus.PAUSED)
      }
      else -> Unit
    }
    app.notificationHelper.cancelProgressNotification(downloadId)
  }

  private suspend fun failTask(downloadId: String, title: String, error: AppError) {
    val app = applicationContext as ClipVaultApplication
    val current = app.repository.getById(downloadId)
    if (current?.status == DownloadStatus.PAUSED || current?.status == DownloadStatus.CANCELLED) {
      return
    }
    app.repository.updateStatus(
      id = downloadId,
      status = DownloadStatus.FAILED,
      errorCode = error.code,
      errorEn = error.messageEn,
      errorBn = error.messageBn,
    )
    app.notificationHelper.cancelProgressNotification(downloadId)
    app.notificationHelper.showFailureNotification(downloadId, title, error.messageEn)
  }

  private fun computeProgress(downloaded: Long, total: Long): Int {
    if (total <= 0L) return 0
    return ((downloaded * 100L) / total).toInt().coerceIn(0, 99)
  }
}
