package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ClipVaultApplication
import com.example.data.local.DownloadEntity
import com.example.download.EnqueueResult
import com.example.model.AppError
import com.example.model.UrlAnalysisResult
import com.example.model.VideoMetadata
import com.example.model.VideoPlatform
import com.example.model.VideoQualityOption
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
  val urlInput: String = "",
  val isProcessing: Boolean = false,
  val resolvedMetadata: VideoMetadata? = null,
  val error: AppError? = null,
  val detectedPlatformForError: VideoPlatform? = null,
  val previewTitleForError: String? = null,
  val previewThumbForError: String? = null,
  val selectedPlatformShortcut: VideoPlatform? = null,
)

sealed interface HomeEvent {
  data object NavigateToPreview : HomeEvent

  data class ShowToast(val message: String) : HomeEvent

  data object NavigateToProgress : HomeEvent
}

class HomeViewModel(private val app: ClipVaultApplication) : ViewModel() {

  private val _uiState = MutableStateFlow(HomeUiState())
  val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

  private val _events = MutableSharedFlow<HomeEvent>()
  val events = _events.asSharedFlow()

  val allDownloads: StateFlow<List<DownloadEntity>> =
    app.repository.allDownloads.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  fun onUrlChanged(newUrl: String) {
    _uiState.update {
      it.copy(
        urlInput = newUrl,
        error = null,
        detectedPlatformForError = null,
        previewTitleForError = null,
        previewThumbForError = null,
      )
    }
  }

  fun onPasteUrl(pastedText: String) {
    if (pastedText.isBlank()) {
      viewModelScope.launch { _events.emit(HomeEvent.ShowToast("Clipboard is empty")) }
      return
    }
    _uiState.update {
      it.copy(
        urlInput = pastedText.trim(),
        error = null,
        detectedPlatformForError = null,
        previewTitleForError = null,
        previewThumbForError = null,
      )
    }
  }

  fun onClearUrl() {
    _uiState.update {
      HomeUiState(selectedPlatformShortcut = it.selectedPlatformShortcut)
    }
  }

  fun onPlatformShortcutClicked(platform: VideoPlatform) {
    _uiState.update {
      it.copy(
        selectedPlatformShortcut =
          if (it.selectedPlatformShortcut == platform) null else platform
      )
    }
  }

  fun processUrl(overrideUrl: String? = null) {
    val targetUrl = (overrideUrl ?: _uiState.value.urlInput).trim()
    if (overrideUrl != null) {
      _uiState.update { it.copy(urlInput = targetUrl) }
    }
    if (targetUrl.isBlank()) {
      _uiState.update { it.copy(error = AppError.InvalidUrl) }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isProcessing = true,
          error = null,
          detectedPlatformForError = null,
          previewTitleForError = null,
          previewThumbForError = null,
        )
      }
      when (val result = app.mediaMetadataResolver.resolve(targetUrl)) {
        is UrlAnalysisResult.Success -> {
          _uiState.update {
            it.copy(
              isProcessing = false,
              resolvedMetadata = result.metadata,
              error = null,
            )
          }
          _events.emit(HomeEvent.NavigateToPreview)
        }
        is UrlAnalysisResult.Failure -> {
          _uiState.update {
            it.copy(
              isProcessing = false,
              error = result.error,
              detectedPlatformForError = result.detectedPlatform,
              previewTitleForError = result.previewTitle,
              previewThumbForError = result.previewThumbnail,
            )
          }
        }
      }
    }
  }

  fun refreshCurrentState() {
    val current = _uiState.value.urlInput.trim()
    if (current.isNotEmpty()) {
      processUrl(current)
    } else {
      _uiState.update { HomeUiState() }
      viewModelScope.launch {
        _events.emit(HomeEvent.ShowToast("Ready to process a video URL"))
      }
    }
  }

  fun startDownload(metadata: VideoMetadata, quality: VideoQualityOption) {
    viewModelScope.launch {
      when (val result = app.downloadManagerEngine.enqueueDownload(metadata, quality)) {
        is EnqueueResult.Enqueued -> {
          _events.emit(HomeEvent.ShowToast("Added ${quality.format} ${quality.resolution} to Progress"))
          _events.emit(HomeEvent.NavigateToProgress)
        }
        is EnqueueResult.Rejected -> {
          _events.emit(HomeEvent.ShowToast(result.error.messageEn))
        }
      }
    }
  }
}
