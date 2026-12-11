package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ClipVaultApplication
import com.example.data.local.DownloadEntity
import com.example.data.storage.StorageStats
import com.example.model.SortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FinishedUiState(
  val searchQuery: String = "",
  val sortOrder: SortOrder = SortOrder.NEWEST,
  val isGridView: Boolean = false,
  val storageStats: StorageStats? = null,
)

class FinishedViewModel(private val app: ClipVaultApplication) : ViewModel() {

  private val _uiState = MutableStateFlow(FinishedUiState())
  val uiState: StateFlow<FinishedUiState> = _uiState.asStateFlow()

  val filteredDownloads: StateFlow<List<DownloadEntity>> =
    combine(app.repository.completedDownloads, _uiState) { list, state ->
        val query = state.searchQuery.trim()
        val searched =
          if (query.isEmpty()) list
          else list.filter { it.title.contains(query, ignoreCase = true) }

        when (state.sortOrder) {
          SortOrder.NEWEST -> searched.sortedByDescending { it.completedAt ?: it.createdAt }
          SortOrder.OLDEST -> searched.sortedBy { it.completedAt ?: it.createdAt }
          SortOrder.SIZE_DESC -> searched.sortedByDescending { it.fileSize }
          SortOrder.SIZE_ASC -> searched.sortedBy { it.fileSize }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
      )

  init {
    refreshLibraryAndStorage()
  }

  fun refreshLibraryAndStorage() {
    viewModelScope.launch {
      app.repository.synchronizeLibraryWithStorage()
      val stats = app.repository.getStorageStats()
      _uiState.update { it.copy(storageStats = stats) }
    }
  }

  fun onSearchQueryChanged(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun onSortOrderChanged(order: SortOrder) {
    _uiState.update { it.copy(sortOrder = order) }
  }

  fun toggleGridView() {
    _uiState.update { it.copy(isGridView = !it.isGridView) }
  }

  fun renameVideo(entity: DownloadEntity, newTitle: String) {
    viewModelScope.launch {
      app.repository.renameVideo(entity, newTitle)
      refreshLibraryAndStorage()
    }
  }

  fun deleteVideo(entity: DownloadEntity) {
    viewModelScope.launch {
      app.repository.deleteCompletedVideo(entity)
      refreshLibraryAndStorage()
    }
  }

  fun getShareUri(entity: DownloadEntity): Uri? {
    val path = entity.filePath ?: return null
    return runCatching { app.storageManager.getShareableUri(path) }.getOrNull()
  }
}
