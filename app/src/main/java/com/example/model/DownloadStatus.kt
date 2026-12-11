package com.example.model

enum class DownloadStatus {
  QUEUED,
  DOWNLOADING,
  PAUSED,
  FAILED,
  CANCELLED,
  COMPLETED;

  val isActiveOrPending: Boolean
    get() = this == QUEUED || this == DOWNLOADING || this == PAUSED || this == FAILED
}
