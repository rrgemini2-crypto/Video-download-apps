package com.example.data.storage

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.model.DownloadLocationOption
import com.example.util.FormatUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class StorageStats(
  val availableBytes: Long,
  val totalBytes: Long,
  val vaultUsedBytes: Long,
  val cacheBytes: Long,
)

class VideoStorageManager(private val context: Context) {

  private val stagingDir: File
    get() = File(context.filesDir, "downloads_staging").apply { if (!exists()) mkdirs() }

  private val privateVaultDir: File
    get() {
      val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
      return File(base, "ClipVault").apply { if (!exists()) mkdirs() }
    }

  fun getStagingFile(downloadId: String): File = File(stagingDir, "$downloadId.part")

  fun getAvailableStorageBytes(): Long {
    return runCatching {
        val stat = StatFs(context.filesDir.absolutePath)
        stat.availableBytes
      }
      .getOrDefault(0L)
  }

  fun hasEnoughSpace(requiredBytes: Long): Boolean {
    if (requiredBytes <= 0L) return getAvailableStorageBytes() > 10L * 1024L * 1024L
    val safetyBuffer = 5L * 1024L * 1024L
    return getAvailableStorageBytes() > (requiredBytes + safetyBuffer)
  }

  fun exportToLibrary(
    stagingFile: File,
    title: String,
    format: String,
    locationOption: DownloadLocationOption,
  ): Result<String> = runCatching {
    require(stagingFile.exists() && stagingFile.length() > 0L) {
      "Downloaded file is empty or missing"
    }
    val ext = format.lowercase().takeIf { it in listOf("mp4", "webm", "mkv", "mov", "m4v") } ?: "mp4"
    val mimeType =
      when (ext) {
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "mov" -> "video/quicktime"
        else -> "video/mp4"
      }
    val safeName = "${FormatUtils.sanitizeFilename(title)}_${System.currentTimeMillis() % 10000}.$ext"

    if (locationOption == DownloadLocationOption.MEDIA_STORE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val resolver = context.contentResolver
      val values =
        ContentValues().apply {
          put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
          put(MediaStore.Video.Media.MIME_TYPE, mimeType)
          put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ClipVault")
          put(MediaStore.Video.Media.IS_PENDING, 1)
        }
      val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
      val itemUri =
        resolver.insert(collection, values)
          ?: error("Failed to create MediaStore video entry")

      try {
        resolver.openOutputStream(itemUri)?.use { outStream ->
          FileInputStream(stagingFile).use { inStream ->
            inStream.copyTo(outStream, bufferSize = 64 * 1024)
          }
        } ?: error("Unable to open MediaStore output stream")

        val publishValues = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
        resolver.update(itemUri, publishValues, null, null)
        stagingFile.delete()
        return@runCatching itemUri.toString()
      } catch (t: Throwable) {
        resolver.delete(itemUri, null, null)
        throw t
      }
    } else {
      val destFile = File(privateVaultDir, safeName)
      FileInputStream(stagingFile).use { input ->
        FileOutputStream(destFile).use { output ->
          input.copyTo(output, bufferSize = 64 * 1024)
        }
      }
      if (destFile.length() != stagingFile.length()) {
        destFile.delete()
        error("File copy verification failed")
      }
      stagingFile.delete()
      return@runCatching destFile.absolutePath
    }
  }

  fun extractDurationMs(filePath: String): Long {
    val retriever = MediaMetadataRetriever()
    return try {
      if (filePath.startsWith("content://")) {
        retriever.setDataSource(context, Uri.parse(filePath))
      } else {
        retriever.setDataSource(filePath)
      }
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Throwable) {
      0L
    } finally {
      runCatching { retriever.release() }
    }
  }

  fun isFileAccessible(filePath: String?): Boolean {
    if (filePath.isNullOrBlank()) return false
    return try {
      if (filePath.startsWith("content://")) {
        context.contentResolver
          .query(Uri.parse(filePath), arrayOf(OpenableColumns.SIZE), null, null, null)
          ?.use { cursor -> cursor.moveToFirst() } ?: false
      } else {
        val f = File(filePath)
        f.exists() && f.length() > 0L
      }
    } catch (_: Throwable) {
      false
    }
  }

  fun deleteStoredFile(filePath: String?): Boolean {
    if (filePath.isNullOrBlank()) return true
    return try {
      if (filePath.startsWith("content://")) {
        val rows = context.contentResolver.delete(Uri.parse(filePath), null, null)
        rows > 0 || !isFileAccessible(filePath)
      } else {
        val file = File(filePath)
        !file.exists() || file.delete()
      }
    } catch (_: Throwable) {
      false
    }
  }

  fun renameStoredFile(filePath: String?, newTitle: String): String? {
    if (filePath.isNullOrBlank()) return null
    val safeBase = FormatUtils.sanitizeFilename(newTitle)
    return try {
      if (filePath.startsWith("content://")) {
        val uri = Uri.parse(filePath)
        val values = ContentValues().apply { put(MediaStore.Video.Media.DISPLAY_NAME, "$safeBase.mp4") }
        context.contentResolver.update(uri, values, null, null)
        filePath
      } else {
        val oldFile = File(filePath)
        if (!oldFile.exists()) return filePath
        val ext = oldFile.extension.ifBlank { "mp4" }
        val newFile = File(oldFile.parentFile, "$safeBase.$ext")
        if (oldFile.renameTo(newFile)) newFile.absolutePath else filePath
      }
    } catch (_: Throwable) {
      filePath
    }
  }

  fun getPlayableUri(filePath: String): Uri {
    return if (filePath.startsWith("content://")) {
      Uri.parse(filePath)
    } else {
      Uri.fromFile(File(filePath))
    }
  }

  fun getShareableUri(filePath: String): Uri {
    return if (filePath.startsWith("content://")) {
      Uri.parse(filePath)
    } else {
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(filePath))
    }
  }

  fun deleteStagingFile(downloadId: String) {
    runCatching { getStagingFile(downloadId).delete() }
  }

  fun computeStorageStats(completedSizeSum: Long): StorageStats {
    val stat =
      runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull()
    val avail = stat?.availableBytes ?: 0L
    val total = stat?.totalBytes ?: 0L
    val cacheBytes = dirSize(context.cacheDir)
    return StorageStats(
      availableBytes = avail,
      totalBytes = total,
      vaultUsedBytes = completedSizeSum,
      cacheBytes = cacheBytes,
    )
  }

  fun clearCache(activeIds: Set<String>): Long {
    val before = dirSize(context.cacheDir)
    context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    var stagingFreed = 0L
    stagingDir.listFiles()?.forEach { file ->
      val id = file.nameWithoutExtension
      if (id !in activeIds) {
        stagingFreed += file.length()
        file.delete()
      }
    }
    return before + stagingFreed
  }

  private fun dirSize(dir: File): Long {
    if (!dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
  }
}
