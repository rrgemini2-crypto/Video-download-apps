package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.repository.DownloadRepository
import com.example.data.storage.VideoStorageManager
import com.example.download.DownloadManagerEngine
import com.example.download.DownloadNotificationHelper
import com.example.download.VideoDownloadManager
import com.example.network.MediaMetadataResolver
import com.example.network.NetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ClipVaultApplication : Application() {

  private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
  val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
  val storageManager: VideoStorageManager by lazy { VideoStorageManager(this) }
  val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(this) }
  val notificationHelper: DownloadNotificationHelper by lazy { DownloadNotificationHelper(this) }
  val okHttpClient by lazy { MediaMetadataResolver.createDefaultOkHttpClient() }
  val mediaMetadataResolver: MediaMetadataResolver by lazy {
    MediaMetadataResolver(okHttpClient, networkMonitor)
  }
  val repository: DownloadRepository by lazy {
    DownloadRepository(database.downloadDao(), storageManager, settingsDataStore)
  }
  val downloadManagerEngine: DownloadManagerEngine by lazy {
    DownloadManagerEngine(
      context = this,
      dao = database.downloadDao(),
      repository = repository,
      storageManager = storageManager,
      notificationHelper = notificationHelper,
    )
  }
  val videoDownloadManager: VideoDownloadManager
    get() = downloadManagerEngine

  override fun onCreate() {
    super.onCreate()
    notificationHelper.ensureChannels()
    applicationScope.launch { videoDownloadManager.recoverOnStartup() }
  }
}
