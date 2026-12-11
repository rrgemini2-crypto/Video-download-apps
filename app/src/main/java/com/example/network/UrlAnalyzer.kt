package com.example.network

import android.net.Uri
import com.example.model.VideoPlatform

object UrlAnalyzer {

  private val directVideoExtensions = setOf("mp4", "webm", "mkv", "mov", "m4v", "3gp")

  fun normalizeUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
      trimmed.startsWith("https://", ignoreCase = true)
    ) {
      trimmed
    } else {
      "https://$trimmed"
    }
  }

  fun isValidHttpUrl(url: String): Boolean {
    if (url.isBlank()) return false
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val scheme = parsed.scheme?.lowercase() ?: return false
    val host = parsed.host?.lowercase() ?: return false
    return (scheme == "http" || scheme == "https") && host.contains('.') && !host.contains(' ')
  }

  fun getPathExtension(url: String): String {
    val path = runCatching { Uri.parse(url).path?.lowercase() }.getOrNull() ?: return ""
    return path.substringAfterLast('.', "")
  }

  fun isDirectMp4Url(url: String): Boolean {
    val ext = getPathExtension(url)
    return ext == "mp4" || ext == "m4v"
  }

  fun isDirectWebmUrl(url: String): Boolean {
    return getPathExtension(url) == "webm"
  }

  fun isDirectMediaFileUrl(url: String): Boolean {
    return getPathExtension(url) in directVideoExtensions
  }

  fun identifyPlatform(url: String): VideoPlatform {
    if (isDirectMp4Url(url)) return VideoPlatform.DIRECT_MP4
    if (isDirectWebmUrl(url)) return VideoPlatform.DIRECT_WEBM
    if (isDirectMediaFileUrl(url)) return VideoPlatform.DIRECT_MEDIA

    val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull().orEmpty()
    return when {
      host == "youtu.be" || host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com") ->
        VideoPlatform.YOUTUBE
      host.endsWith("facebook.com") || host == "fb.watch" || host.endsWith("fb.com") ->
        VideoPlatform.FACEBOOK
      host.endsWith("instagram.com") || host == "instagr.am" -> VideoPlatform.INSTAGRAM
      host.endsWith("tiktok.com") -> VideoPlatform.TIKTOK
      host.endsWith("vimeo.com") -> VideoPlatform.VIMEO
      host.endsWith("dailymotion.com") || host == "dai.ly" -> VideoPlatform.DAILYMOTION
      host == "x.com" || host.endsWith(".x.com") || host.endsWith("twitter.com") ->
        VideoPlatform.X_TWITTER
      host.endsWith("archive.org") -> VideoPlatform.ARCHIVE_ORG
      host.endsWith("wikimedia.org") -> VideoPlatform.WIKIMEDIA
      else -> VideoPlatform.DIRECT_MEDIA
    }
  }

  fun extractArchiveIdentifier(url: String): String? {
    val segments = runCatching { Uri.parse(url).pathSegments }.getOrNull().orEmpty()
    val detailsIndex = segments.indexOfFirst { it == "details" || it == "download" }
    return if (detailsIndex >= 0 && detailsIndex + 1 < segments.size) {
      segments[detailsIndex + 1]
    } else {
      null
    }
  }

  fun extractWikimediaFileTitle(url: String): String? {
    val segments = runCatching { Uri.parse(url).pathSegments }.getOrNull().orEmpty()
    val fileSeg = segments.firstOrNull { it.startsWith("File:", ignoreCase = true) }
    return fileSeg?.let { Uri.decode(it) }
  }
}
