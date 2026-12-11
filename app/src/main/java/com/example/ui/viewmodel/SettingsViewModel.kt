package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ClipVaultApplication
import com.example.data.storage.StorageStats
import com.example.model.AppSettings
import com.example.model.DarkModeOption
import com.example.model.DefaultQualityOption
import com.example.model.DownloadLocationOption
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val app: ClipVaultApplication) : ViewModel() {

  val settings: StateFlow<AppSettings> =
    app.repository.settings.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = AppSettings(),
    )

  private val _storageStats = MutableStateFlow<StorageStats?>(null)
  val storageStats: StateFlow<StorageStats?> = _storageStats.asStateFlow()

  private val _messages = MutableSharedFlow<String>()
  val messages = _messages.asSharedFlow()

  init {
    refreshStorageStats()
  }

  fun refreshStorageStats() {
    viewModelScope.launch { _storageStats.value = app.repository.getStorageStats() }
  }

  fun setDefaultQuality(option: DefaultQualityOption) {
    viewModelScope.launch { app.repository.setDefaultQuality(option) }
  }

  fun setDownloadLocation(option: DownloadLocationOption) {
    viewModelScope.launch { app.repository.setDownloadLocation(option) }
  }

  fun setMaxSimultaneousDownloads(count: Int) {
    viewModelScope.launch {
      app.repository.setMaxSimultaneousDownloads(count)
      app.downloadManagerEngine.scheduleNextQueuedDownloads()
    }
  }

  fun setWifiOnlyDownloads(enabled: Boolean) {
    viewModelScope.launch { app.repository.setWifiOnlyDownloads(enabled) }
  }

  fun setBackgroundDownloadsEnabled(enabled: Boolean) {
    viewModelScope.launch { app.repository.setBackgroundDownloadsEnabled(enabled) }
  }

  fun setDarkMode(option: DarkModeOption) {
    viewModelScope.launch { app.repository.setDarkMode(option) }
  }

  fun clearCompletedHistory(deleteFilesToo: Boolean) {
    viewModelScope.launch {
      app.repository.clearCompletedHistory(deleteFilesToo)
      refreshStorageStats()
      _messages.emit(
        if (deleteFilesToo) "Completed history and files deleted"
        else "Completed download history cleared"
      )
    }
  }

  fun clearCache() {
    viewModelScope.launch {
      val freed = app.repository.clearCache()
      refreshStorageStats()
      _messages.emit("Cache cleared (${com.example.util.FormatUtils.formatBytes(freed)} freed)")
    }
  }
}
