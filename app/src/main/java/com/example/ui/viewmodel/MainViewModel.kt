package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ClipVaultApplication
import com.example.data.local.DownloadEntity
import com.example.model.AppSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class MainViewModel(app: ClipVaultApplication) : ViewModel() {
  val settings: StateFlow<AppSettings> =
    app.repository.settings.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = AppSettings(),
    )

  val activeDownloads: StateFlow<List<DownloadEntity>> =
    app.repository.activeDownloads.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val completedDownloads: StateFlow<List<DownloadEntity>> =
    app.repository.completedDownloads.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )
}

class AppViewModelFactory(private val app: ClipVaultApplication) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    return when {
      modelClass.isAssignableFrom(MainViewModel::class.java) -> MainViewModel(app) as T
      modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(app) as T
      modelClass.isAssignableFrom(ProgressViewModel::class.java) -> ProgressViewModel(app) as T
      modelClass.isAssignableFrom(FinishedViewModel::class.java) -> FinishedViewModel(app) as T
      modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(app) as T
      else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
