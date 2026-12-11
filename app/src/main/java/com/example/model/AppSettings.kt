package com.example.model

enum class DefaultQualityOption(val label: String, val targetHeight: Int) {
  HIGHEST("Highest Available", Int.MAX_VALUE),
  Q1080P("1080p Full HD", 1080),
  Q720P("720p HD", 720),
  Q480P("480p SD", 480),
  Q360P("360p Compact", 360),
}

enum class DownloadLocationOption(val label: String, val description: String) {
  MEDIA_STORE("Movies / ClipVault (Public Gallery)", "Saved via MediaStore in Movies/ClipVault"),
  APP_PRIVATE("App Private Vault", "Stored privately inside ClipVault app storage"),
}

enum class DarkModeOption(val label: String) {
  SYSTEM("System Default"),
  LIGHT("Light (Red & White)"),
  DARK("Dark Mode"),
}

enum class SortOrder(val label: String) {
  NEWEST("Newest First"),
  OLDEST("Oldest First"),
  SIZE_DESC("Largest Size"),
  SIZE_ASC("Smallest Size"),
}

data class AppSettings(
  val defaultQuality: DefaultQualityOption = DefaultQualityOption.Q720P,
  val downloadLocation: DownloadLocationOption = DownloadLocationOption.MEDIA_STORE,
  val maxSimultaneousDownloads: Int = 2,
  val wifiOnlyDownloads: Boolean = false,
  val backgroundDownloadsEnabled: Boolean = true,
  val darkMode: DarkModeOption = DarkModeOption.LIGHT,
)
