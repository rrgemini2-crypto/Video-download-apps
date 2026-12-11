package com.example.data.local

import androidx.room.TypeConverter
import com.example.model.DownloadStatus

class DownloadConverters {
  @TypeConverter
  fun fromStatus(status: DownloadStatus): String = status.name

  @TypeConverter
  fun toStatus(value: String): DownloadStatus =
    runCatching { DownloadStatus.valueOf(value) }.getOrDefault(DownloadStatus.FAILED)
}
