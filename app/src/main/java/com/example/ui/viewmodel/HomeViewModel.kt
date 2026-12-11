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
import com.example.network.UrlAnalyzer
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
  val detectedInputPlatform: VideoPlatform? = null,
  val isProcessing: Boolean = false,
  val resolvedMetadata: VideoMetadata? = null,
  val error: AppError? = null,
  val detectedPlatformForError: VideoPlatform? = null,
  val previewTitleForError: String? = null,
  val previewThumbForError: String? = null,
  val previewDurationMsForError: Long = 0L,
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
    val detected = detectPlatformIfValid(newUrl)
    _uiState.update {
      it.copy(
        urlInput = newUrl,
        detectedInputPlatform = detected,
        resolvedMetadata = if (newUrl.trim() != it.urlInput.trim()) null else it.resolvedMetadata,
        error = null,
        detectedPlatformForError = null,
        previewTitleForError = null,
        previewThumbForError = null,
        previewDurationMsForError = 0L,
      )
    }
  }

  fun onPasteUrl(pastedText: String) {
    if (pastedText.isBlank()) {
      viewModelScope.launch { _events.emit(HomeEvent.ShowToast("Clipboard is empty")) }
      return
    }
    val trimmed = pastedText.trim()
    _uiState.update {
      it.copy(
        urlInput = trimmed,
        detectedInputPlatform = detectPlatformIfValid(trimmed),
        resolvedMetadata = null,
        error = null,
        detectedPlatformForError = null,
        previewTitleForError = null,
        previewThumbForError = null,
        previewDurationMsForError = 0L,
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
      _uiState.update {
        it.copy(
          urlInput = targetUrl,
          detectedInputPlatform = detectPlatformIfValid(targetUrl),
        )
      }
    }
    if (targetUrl.isBlank()) {
      _uiState.update { it.copy(error = AppError.InvalidUrl, resolvedMetadata = null) }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isProcessing = true,
          resolvedMetadata = null,
          error = null,
          detectedPlatformForError = null,
          previewTitleForError = null,
          previewThumbForError = null,
          previewDurationMsForError = 0L,
        )
      }
      when (val result = app.mediaMetadataResolver.resolve(targetUrl)) {
        is UrlAnalysisResult.Success -> {
          _uiState.update {
            it.copy(
              isProcessing = false,
              detectedInputPlatform = result.metadata.platform,
              resolvedMetadata = result.metadata,
              error = null,
            )
          }
        }
        is UrlAnalysisResult.Failure -> {
          _uiState.update {
            it.copy(
              isProcessing = false,
              detectedInputPlatform = result.detectedPlatform ?: it.detectedInputPlatform,
              resolvedMetadata = null,
              error = result.error,
              detectedPlatformForError = result.detectedPlatform,
              previewTitleForError = result.previewTitle,
              previewThumbForError = result.previewThumbnail,
              previewDurationMsForError = result.previewDurationMs,
            )
          }
        }
      }
    }
  }

  fun openFullPreview() {
    if (_uiState.value.resolvedMetadata != null) {
      viewModelScope.launch { _events.emit(HomeEvent.NavigateToPreview) }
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
      when (val result = app.videoDownloadManager.enqueueDownload(metadata, quality)) {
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

  private fun detectPlatformIfValid(raw: String): VideoPlatform? {
    val normalized = UrlAnalyzer.normalizeUrl(raw)
    return if (UrlAnalyzer.isValidHttpUrl(normalized)) {
      UrlAnalyzer.identifyPlatform(normalized)
    } else {
      null
    }
  }
}
