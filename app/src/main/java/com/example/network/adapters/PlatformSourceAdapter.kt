package com.example.network.adapters

import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.model.AppError
import com.example.model.UrlAnalysisResult
import com.example.model.VideoPlatform
import com.example.network.UrlAnalyzer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

interface PlatformSourceAdapter {
  val platform: VideoPlatform

  fun matches(url: String): Boolean

  suspend fun resolve(url: String): UrlAnalysisResult
}

internal data class HeaderProbeResult(
  val httpCode: Int,
  val finalUrl: String,
  val contentType: String,
  val contentLength: Long,
  val supportsRange: Boolean,
)

internal data class RemoteVideoInfo(
  val width: Int = 0,
  val height: Int = 0,
  val durationMs: Long = 0L,
  val title: String? = null,
)

internal data class OEmbedPreview(
  val title: String? = null,
  val thumbnailUrl: String? = null,
  val durationMs: Long = 0L,
)

internal object AdapterNetworkHelper {
  const val USER_AGENT = "ClipVault-Android/1.0 (AuthorizedMediaDownloader)"
  val json = Json { ignoreUnknownKeys = true }

  fun normalizeResolutionLabel(height: Int): String {
    return when {
      height <= 0 -> "Original"
      height <= 144 -> "144P"
      height <= 240 -> "240P"
      height <= 360 -> "360P"
      height <= 480 -> "480P"
      height <= 720 -> "720P"
      height <= 1080 -> "1080P"
      else -> "${height}P"
    }
  }

  fun probeDirectVideoHeaders(client: OkHttpClient, url: String): HeaderProbeResult? {
    val headReq = Request.Builder().url(url).head().header("User-Agent", USER_AGENT).build()
    runCatching {
      client.newCall(headReq).execute().use { resp ->
        if (resp.code == 405 || resp.code == 501) {
          return probeWithRangeGet(client, url)
        }
        return parseProbeResponse(resp)
      }
    }
    return probeWithRangeGet(client, url)
  }

  private fun probeWithRangeGet(client: OkHttpClient, url: String): HeaderProbeResult? {
    return runCatching {
        val getReq =
          Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Range", "bytes=0-0")
            .build()
        client.newCall(getReq).execute().use { resp -> parseProbeResponse(resp) }
      }
      .getOrNull()
  }

  private fun parseProbeResponse(resp: Response): HeaderProbeResult {
    val contentType = resp.header("Content-Type").orEmpty().substringBefore(';').trim().lowercase()
    val acceptRanges = resp.header("Accept-Ranges").orEmpty().lowercase()
    val contentRange = resp.header("Content-Range").orEmpty()
    val contentLength =
      if (contentRange.contains('/')) {
        contentRange.substringAfterLast('/').toLongOrNull() ?: -1L
      } else {
        resp.header("Content-Length")?.toLongOrNull() ?: -1L
      }
    val supportsRange = acceptRanges.contains("bytes") || contentRange.startsWith("bytes")
    return HeaderProbeResult(
      httpCode = resp.code,
      finalUrl = resp.request.url.toString(),
      contentType = contentType,
      contentLength = contentLength,
      supportsRange = supportsRange,
    )
  }

  fun isVideoContentType(contentType: String, url: String): Boolean {
    if (contentType.startsWith("video/")) return true
    if (contentType == "application/octet-stream" && UrlAnalyzer.isDirectMediaFileUrl(url)) return true
    if (contentType.isBlank() && UrlAnalyzer.isDirectMediaFileUrl(url)) return true
    return false
  }

  fun inspectRemoteVideoMetadata(url: String): RemoteVideoInfo {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(url, mapOf("User-Agent" to USER_AGENT))
      val width =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
          ?: 0
      val height =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
          ?: 0
      val duration =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
          ?: 0L
      val title =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf {
          it.isNotBlank()
        }
      RemoteVideoInfo(width = width, height = height, durationMs = duration, title = title)
    } catch (_: Throwable) {
      RemoteVideoInfo()
    } finally {
      runCatching { retriever.release() }
    }
  }

  fun fetchOEmbed(client: OkHttpClient, endpoint: String): OEmbedPreview? {
    return runCatching {
        val req = Request.Builder().url(endpoint).header("User-Agent", USER_AGENT).build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          val body = resp.body?.string() ?: return@use null
          val obj = json.parseToJsonElement(body).jsonObject
          val title = obj["title"]?.jsonPrimitive?.content
          val thumb = obj["thumbnail_url"]?.jsonPrimitive?.content
          val durationSec = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
          OEmbedPreview(
            title = title,
            thumbnailUrl = thumb,
            durationMs = durationSec * 1000L,
          )
        }
      }
      .getOrNull()
  }

  fun extractMetaContent(html: String, property: String): String? {
    val p1 =
      Regex(
          """<meta[^>]+(?:property|name)=["']$property["'][^>]+content=["']([^"']+)["']""",
          RegexOption.IGNORE_CASE,
        )
        .find(html)
        ?.groupValues
        ?.getOrNull(1)
    if (!p1.isNullOrBlank()) return p1.trim()
    val p2 =
      Regex(
          """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']$property["']""",
          RegexOption.IGNORE_CASE,
        )
        .find(html)
        ?.groupValues
        ?.getOrNull(1)
    return p2?.trim()?.takeIf { it.isNotBlank() }
  }

  fun resolveRelativeUrl(baseUrl: String, candidate: String): String? {
    if (candidate.startsWith("http://") || candidate.startsWith("https://")) return candidate
    if (candidate.startsWith("//")) return "https:$candidate"
    val base = runCatching { java.net.URI(baseUrl) }.getOrNull() ?: return null
    return runCatching { base.resolve(candidate).toString() }.getOrNull()
  }

  fun mapHttpFailure(code: Int, platform: VideoPlatform): UrlAnalysisResult.Failure {
    val error =
      when (code) {
        401, 403, 410 -> AppError.ExpiredMediaUrl
        404, in 500..599 -> AppError.ServerUnavailable
        else -> AppError.HttpError(code)
      }
    return UrlAnalysisResult.Failure(error, platform)
  }

  fun deriveTitleFromUrl(url: String, fallback: String): String {
    return Uri.decode(Uri.parse(url).lastPathSegment ?: fallback)
      .substringBeforeLast('.')
      .replace('_', ' ')
      .replace('-', ' ')
      .ifBlank { fallback }
  }
}
