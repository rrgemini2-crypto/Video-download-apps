package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ClipVaultApplication
import com.example.data.local.DownloadEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProgressViewModel(private val app: ClipVaultApplication) : ViewModel() {

  val activeDownloads: StateFlow<List<DownloadEntity>> =
    app.repository.activeDownloads.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  fun pauseDownload(id: String) {
    viewModelScope.launch { app.downloadManagerEngine.pauseDownload(id) }
  }

  fun resumeDownload(id: String) {
    viewModelScope.launch { app.downloadManagerEngine.resumeDownload(id) }
  }

  fun retryDownload(id: String) {
    viewModelScope.launch { app.downloadManagerEngine.retryDownload(id) }
  }

  fun cancelDownload(id: String) {
    viewModelScope.launch { app.downloadManagerEngine.cancelDownload(id) }
  }
}
