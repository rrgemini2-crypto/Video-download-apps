package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
  fun formatBytes(bytes: Long): String {
    if (bytes < 0L) return "Unknown size"
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
  }

  fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "0 KB/s"
    return "${formatBytes(bytesPerSec)}/s"
  }

  fun formatEta(seconds: Long): String {
    if (seconds < 0L) return "Calculating..."
    if (seconds < 60L) return "${seconds}s left"
    val mins = seconds / 60L
    val remSecs = seconds % 60L
    if (mins < 60L) return "${mins}m ${remSecs}s left"
    val hrs = mins / 60L
    val remMins = mins % 60L
    return "${hrs}h ${remMins}m left"
  }

  fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "--:--"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
      String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
  }

  fun formatDate(timestampMs: Long): String {
    val sdf = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
    return sdf.format(Date(timestampMs))
  }

  fun sanitizeFilename(name: String): String {
    val cleaned =
      name.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().replace(Regex("\\s+"), "_")
    return cleaned.ifBlank { "ClipVault_Video" }.take(64)
  }
}
