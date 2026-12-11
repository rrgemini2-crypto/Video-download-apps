package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.DownloadStatus

@Entity(tableName = "downloads")
data class DownloadEntity(
  @PrimaryKey val id: String,
  val url: String,
  val sourceUrl: String,
  val title: String,
  val thumbnail: String?,
  val resolution: String,
  val format: String,
  val sourcePlatform: String,
  val durationMs: Long,
  val fileSize: Long,
  val downloadedBytes: Long,
  val progress: Int,
  val downloadSpeed: Long,
  val etaSeconds: Long,
  val status: DownloadStatus,
  val filePath: String?,
  val partialFilePath: String?,
  val supportsResume: Boolean,
  val lastPositionMs: Long = 0L,
  val errorCode: String? = null,
  val errorMessageEn: String? = null,
  val errorMessageBn: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val completedAt: Long? = null,
)
