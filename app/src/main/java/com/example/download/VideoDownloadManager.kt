package com.example.download

import com.example.model.VideoMetadata
import com.example.model.VideoQualityOption

interface VideoDownloadManager {
  suspend fun enqueueDownload(metadata: VideoMetadata, quality: VideoQualityOption): EnqueueResult

  suspend fun pauseDownload(downloadId: String)

  suspend fun resumeDownload(downloadId: String)

  suspend fun retryDownload(downloadId: String)

  suspend fun cancelDownload(downloadId: String)

  suspend fun scheduleNextQueuedDownloads()

  suspend fun recoverOnStartup()
}
