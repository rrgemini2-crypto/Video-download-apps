package com.example.network

import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.model.AppError
import com.example.model.UrlAnalysisResult
import com.example.model.VideoMetadata
import com.example.model.VideoPlatform
import com.example.model.VideoQualityOption
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

class MediaMetadataResolver(
  private val client: OkHttpClient,
  private val networkMonitor: NetworkMonitor,
) {
  private val json = Json { ignoreUnknownKeys = true }

  suspend fun resolve(rawUrl: String): UrlAnalysisResult =
    withContext(Dispatchers.IO) {
      val url = UrlAnalyzer.normalizeUrl(rawUrl)
      if (!UrlAnalyzer.isValidHttpUrl(url)) {
        return@withContext UrlAnalysisResult.Failure(AppError.InvalidUrl)
      }

      if (!networkMonitor.isOnline()) {
        return@withContext UrlAnalysisResult.Failure(AppError.NoInternet)
      }

      val platform = UrlAnalyzer.identifyPlatform(url)
      if (!platform.permitsDirectExtraction) {
        val oembed = tryFetchPublicOEmbedPreview(url, platform)
        return@withContext UrlAnalysisResult.Failure(
          error = AppError.UnsupportedPlatform(platform.displayName),
          detectedPlatform = platform,
          previewTitle = oembed?.first,
          previewThumbnail = oembed?.second,
        )
      }

      try {
        when (platform) {
          VideoPlatform.ARCHIVE_ORG -> resolveArchiveOrg(url)
          VideoPlatform.WIKIMEDIA -> resolveWikimediaCommons(url)
          else -> resolveDirectOrOpenGraph(url, platform)
        }
      } catch (_: UnknownHostException) {
        UrlAnalysisResult.Failure(AppError.ServerUnavailable, platform)
      } catch (_: SocketTimeoutException) {
        UrlAnalysisResult.Failure(AppError.ServerUnavailable, platform)
      } catch (t: Throwable) {
        UrlAnalysisResult.Failure(
          AppError.UnknownError(t.message ?: "Failed to inspect media URL"),
          platform,
        )
      }
    }

  private fun tryFetchPublicOEmbedPreview(url: String, platform: VideoPlatform): Pair<String?, String?>? {
    val endpoint =
      when (platform) {
        VideoPlatform.YOUTUBE ->
          "https://www.youtube.com/oembed?url=${Uri.encode(url)}&format=json"
        VideoPlatform.VIMEO ->
          "https://vimeo.com/api/oembed.json?url=${Uri.encode(url)}"
        else -> return null
      }
    return runCatching {
        val req = Request.Builder().url(endpoint).header("User-Agent", USER_AGENT).build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          val body = resp.body?.string() ?: return@use null
          val obj = json.parseToJsonElement(body).jsonObject
          val title = obj["title"]?.jsonPrimitive?.content
          val thumb = obj["thumbnail_url"]?.jsonPrimitive?.content
          title to thumb
        }
      }
      .getOrNull()
  }

  private fun resolveArchiveOrg(url: String): UrlAnalysisResult {
    val identifier =
      UrlAnalyzer.extractArchiveIdentifier(url)
        ?: return resolveDirectOrOpenGraph(url, VideoPlatform.ARCHIVE_ORG)

    val apiUrl = "https://archive.org/metadata/$identifier"
    val request = Request.Builder().url(apiUrl).header("User-Agent", USER_AGENT).build()
    client.newCall(request).execute().use { resp ->
      if (!resp.isSuccessful) {
        return mapHttpFailure(resp.code, VideoPlatform.ARCHIVE_ORG)
      }
      val body = resp.body?.string() ?: return UrlAnalysisResult.Failure(AppError.ServerUnavailable)
      val root = json.parseToJsonElement(body).jsonObject
      val meta = root["metadata"]?.jsonObject
      val title = meta?.get("title")?.jsonPrimitive?.content ?: identifier
      val files = root["files"]?.jsonArray.orEmpty()

      val qualities = mutableListOf<VideoQualityOption>()
      var maxDurationSec = 0L

      for (el in files) {
        val f = el.jsonObject
        val name = f["name"]?.jsonPrimitive?.content ?: continue
        val format = f["format"]?.jsonPrimitive?.content ?: ""
        val lower = name.lowercase()
        val isVideo =
          lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".ogv") ||
            format.contains("MPEG4", ignoreCase = true)
        if (!isVideo) continue
        if (lower.endsWith(".ogv")) continue

        val size = f["size"]?.jsonPrimitive?.longOrNull ?: -1L
        val width = f["width"]?.jsonPrimitive?.intOrNull ?: 0
        val height = f["height"]?.jsonPrimitive?.intOrNull ?: 0
        val lengthSec = f["length"]?.jsonPrimitive?.content?.toDoubleOrNull()?.toLong() ?: 0L
        if (lengthSec > maxDurationSec) maxDurationSec = lengthSec

        val ext = if (lower.endsWith(".webm")) "WEBM" else "MP4"
        val resLabel =
          when {
            height > 0 -> "${height}P"
            format.contains("512Kb", ignoreCase = true) -> "360P"
            else -> "HD"
          }
        val encodedName = Uri.encode(name).replace("%2F", "/")
        val dlUrl = "https://archive.org/download/$identifier/$encodedName"
        qualities.add(
          VideoQualityOption(
            id = "${ext}_${resLabel}_$name",
            format = ext,
            resolution = resLabel,
            width = width,
            height = height,
            fileSizeBytes = size,
            downloadUrl = dlUrl,
            mimeType = if (ext == "WEBM") "video/webm" else "video/mp4",
            supportsRange = true,
          )
        )
      }

      if (qualities.isEmpty()) {
        return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, VideoPlatform.ARCHIVE_ORG)
      }

      val sorted = qualities.sortedWith(compareBy<VideoQualityOption> { it.height }.thenBy { it.fileSizeBytes })
      return UrlAnalysisResult.Success(
        VideoMetadata(
          sourceUrl = url,
          title = title,
          thumbnailUrl = "https://archive.org/services/img/$identifier",
          durationMs = maxDurationSec * 1000L,
          sourceName = "Internet Archive",
          platform = VideoPlatform.ARCHIVE_ORG,
          qualities = sorted,
        )
      )
    }
  }

  private fun resolveWikimediaCommons(url: String): UrlAnalysisResult {
    val fileTitle =
      UrlAnalyzer.extractWikimediaFileTitle(url)
        ?: return resolveDirectOrOpenGraph(url, VideoPlatform.WIKIMEDIA)

    val apiUrl =
      "https://commons.wikimedia.org/w/api.php?action=query&titles=${Uri.encode(fileTitle)}&prop=videoinfo&viprop=url|size|mime|dimensions|derivatives|thumburl&viurlwidth=800&format=json"
    val request = Request.Builder().url(apiUrl).header("User-Agent", USER_AGENT).build()
    client.newCall(request).execute().use { resp ->
      if (!resp.isSuccessful) {
        return mapHttpFailure(resp.code, VideoPlatform.WIKIMEDIA)
      }
      val body = resp.body?.string() ?: return UrlAnalysisResult.Failure(AppError.ServerUnavailable)
      val root = json.parseToJsonElement(body).jsonObject
      val pages = root["query"]?.jsonObject?.get("pages")?.jsonObject ?: return UrlAnalysisResult.Failure(AppError.UnsupportedFormat)
      val page = pages.values.firstOrNull()?.jsonObject ?: return UrlAnalysisResult.Failure(AppError.UnsupportedFormat)
      val videoInfo = page["videoinfo"]?.jsonArray?.firstOrNull()?.jsonObject
        ?: return UrlAnalysisResult.Failure(AppError.UnsupportedFormat)

      val title = fileTitle.removePrefix("File:").substringBeforeLast('.')
      val thumb = videoInfo["thumburl"]?.jsonPrimitive?.content
      val durationSec = videoInfo["duration"]?.jsonPrimitive?.content?.toDoubleOrNull()?.toLong() ?: 0L
      val derivatives = videoInfo["derivatives"]?.jsonArray.orEmpty()

      val qualities = mutableListOf<VideoQualityOption>()
      for (el in derivatives) {
        val d = el.jsonObject
        val src = d["src"]?.jsonPrimitive?.content ?: continue
        val type = d["type"]?.jsonPrimitive?.content ?: "video/mp4"
        if (!type.startsWith("video/")) continue
        val width = d["width"]?.jsonPrimitive?.intOrNull ?: 0
        val height = d["height"]?.jsonPrimitive?.intOrNull ?: 0
        val shortName = d["shorttitle"]?.jsonPrimitive?.content ?: "${height}P"
        val probed = probeDirectVideoHeaders(src)
        val ext = if (type.contains("webm", true)) "WEBM" else "MP4"
        qualities.add(
          VideoQualityOption(
            id = "${ext}_${shortName}_$height",
            format = ext,
            resolution = if (height > 0) "${height}P" else shortName,
            width = width,
            height = height,
            fileSizeBytes = probed?.contentLength ?: -1L,
            downloadUrl = src,
            mimeType = type.substringBefore(';'),
            supportsRange = probed?.supportsRange ?: true,
          )
        )
      }

      if (qualities.isEmpty()) {
        val directUrl = videoInfo["url"]?.jsonPrimitive?.content
        val size = videoInfo["size"]?.jsonPrimitive?.longOrNull ?: -1L
        val height = videoInfo["height"]?.jsonPrimitive?.intOrNull ?: 0
        val width = videoInfo["width"]?.jsonPrimitive?.intOrNull ?: 0
        val mime = videoInfo["mime"]?.jsonPrimitive?.content ?: "video/webm"
        if (directUrl != null) {
          qualities.add(
            VideoQualityOption(
              id = "orig_$height",
              format = if (mime.contains("webm", true)) "WEBM" else "MP4",
              resolution = if (height > 0) "${height}P" else "Original",
              width = width,
              height = height,
              fileSizeBytes = size,
              downloadUrl = directUrl,
              mimeType = mime,
              supportsRange = true,
            )
          )
        }
      }

      if (qualities.isEmpty()) {
        return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, VideoPlatform.WIKIMEDIA)
      }

      return UrlAnalysisResult.Success(
        VideoMetadata(
          sourceUrl = url,
          title = title,
          thumbnailUrl = thumb,
          durationMs = durationSec * 1000L,
          sourceName = "Wikimedia Commons",
          platform = VideoPlatform.WIKIMEDIA,
          qualities = qualities.sortedBy { it.height },
        )
      )
    }
  }

  private fun resolveDirectOrOpenGraph(url: String, platform: VideoPlatform): UrlAnalysisResult {
    val probe = probeDirectVideoHeaders(url)
    if (probe != null && probe.httpCode !in 200..299) {
      return mapHttpFailure(probe.httpCode, platform)
    }

    if (probe != null && isVideoContentType(probe.contentType, url)) {
      val mediaInfo = inspectRemoteVideoMetadata(url)
      val titleFromUrl =
        Uri.decode(Uri.parse(url).lastPathSegment ?: "Direct Video")
          .substringBeforeLast('.')
          .replace('_', ' ')
          .replace('-', ' ')
          .ifBlank { "Direct Video" }

      val ext =
        when {
          probe.contentType.contains("webm", true) || url.endsWith(".webm", true) -> "WEBM"
          probe.contentType.contains("matroska", true) || url.endsWith(".mkv", true) -> "MKV"
          probe.contentType.contains("quicktime", true) || url.endsWith(".mov", true) -> "MOV"
          else -> "MP4"
        }
      val height = mediaInfo.height
      val resolutionLabel = if (height > 0) "${height}P" else "Original"

      return UrlAnalysisResult.Success(
        VideoMetadata(
          sourceUrl = url,
          title = mediaInfo.title ?: titleFromUrl,
          thumbnailUrl = null,
          durationMs = mediaInfo.durationMs,
          sourceName = Uri.parse(url).host ?: "Direct MP4",
          platform = platform,
          qualities =
            listOf(
              VideoQualityOption(
                id = "${ext}_$resolutionLabel",
                format = ext,
                resolution = resolutionLabel,
                width = mediaInfo.width,
                height = height,
                fileSizeBytes = probe.contentLength,
                downloadUrl = probe.finalUrl,
                mimeType = probe.contentType.ifBlank { "video/mp4" },
                supportsRange = probe.supportsRange,
              )
            ),
        )
      )
    }

    // Try HTML OpenGraph / HTML5 <video> inspection
    val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return mapHttpFailure(resp.code, platform)
      val cType = resp.header("Content-Type").orEmpty().lowercase()
      if (!cType.contains("text/html") && !cType.contains("application/xhtml")) {
        return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, platform)
      }
      val html = resp.body?.string()?.take(512_000).orEmpty()
      val ogTitle =
        extractMetaContent(html, "og:title")
          ?: Regex("<title>(.*?)</title>", RegexOption.IGNORE_CASE).find(html)?.groupValues?.getOrNull(1)?.trim()
          ?: Uri.parse(url).host
          ?: "Web Video"
      val ogThumb = extractMetaContent(html, "og:image")
      val candidateUrls = linkedSetOf<String>()
      extractMetaContent(html, "og:video:secure_url")?.let { candidateUrls.add(it) }
      extractMetaContent(html, "og:video:url")?.let { candidateUrls.add(it) }
      extractMetaContent(html, "og:video")?.let { candidateUrls.add(it) }

      val sourceRegex = Regex("""<(?:source|video)[^>]+src=["']([^"']+\.(?:mp4|webm|m4v|mov)(?:\?[^"']*)?)["']""", RegexOption.IGNORE_CASE)
      sourceRegex.findAll(html).forEach { match ->
        match.groupValues.getOrNull(1)?.let { src ->
          val resolved = resolveRelativeUrl(url, src)
          if (resolved != null) candidateUrls.add(resolved)
        }
      }

      val qualities = mutableListOf<VideoQualityOption>()
      var durationMs = 0L
      for ((idx, candidate) in candidateUrls.take(6).withIndex()) {
        val header = probeDirectVideoHeaders(candidate) ?: continue
        if (header.httpCode !in 200..299) continue
        if (!isVideoContentType(header.contentType, candidate)) continue
        val info = if (idx == 0) inspectRemoteVideoMetadata(header.finalUrl) else RemoteVideoInfo()
        if (info.durationMs > durationMs) durationMs = info.durationMs
        val ext = if (header.contentType.contains("webm", true) || candidate.contains(".webm", true)) "WEBM" else "MP4"
        val resLabel = if (info.height > 0) "${info.height}P" else "Stream ${idx + 1}"
        qualities.add(
          VideoQualityOption(
            id = "${ext}_${resLabel}_$idx",
            format = ext,
            resolution = resLabel,
            width = info.width,
            height = info.height,
            fileSizeBytes = header.contentLength,
            downloadUrl = header.finalUrl,
            mimeType = header.contentType.ifBlank { "video/mp4" },
            supportsRange = header.supportsRange,
          )
        )
      }

      if (qualities.isEmpty()) {
        return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, platform, ogTitle, ogThumb)
      }

      return UrlAnalysisResult.Success(
        VideoMetadata(
          sourceUrl = url,
          title = ogTitle,
          thumbnailUrl = ogThumb,
          durationMs = durationMs,
          sourceName = Uri.parse(url).host ?: "Open Video",
          platform = platform,
          qualities = qualities,
        )
      )
    }
  }

  private fun probeDirectVideoHeaders(url: String): HeaderProbeResult? {
    val headReq = Request.Builder().url(url).head().header("User-Agent", USER_AGENT).build()
    runCatching {
      client.newCall(headReq).execute().use { resp ->
        if (resp.code == 405 || resp.code == 501) {
          return probeWithRangeGet(url)
        }
        return parseProbeResponse(resp)
      }
    }
    return probeWithRangeGet(url)
  }

  private fun probeWithRangeGet(url: String): HeaderProbeResult? {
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

  private fun isVideoContentType(contentType: String, url: String): Boolean {
    if (contentType.startsWith("video/")) return true
    if (contentType == "application/octet-stream" && UrlAnalyzer.isDirectMediaFileUrl(url)) return true
    if (contentType.isBlank() && UrlAnalyzer.isDirectMediaFileUrl(url)) return true
    return false
  }

  private fun inspectRemoteVideoMetadata(url: String): RemoteVideoInfo {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(url, mapOf("User-Agent" to USER_AGENT))
      val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
      val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
      val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
      val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
      RemoteVideoInfo(width = width, height = height, durationMs = duration, title = title)
    } catch (_: Throwable) {
      RemoteVideoInfo()
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun extractMetaContent(html: String, property: String): String? {
    val p1 =
      Regex("""<meta[^>]+(?:property|name)=["']$property["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        .find(html)
        ?.groupValues
        ?.getOrNull(1)
    if (!p1.isNullOrBlank()) return p1.trim()
    val p2 =
      Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']$property["']""", RegexOption.IGNORE_CASE)
        .find(html)
        ?.groupValues
        ?.getOrNull(1)
    return p2?.trim()?.takeIf { it.isNotBlank() }
  }

  private fun resolveRelativeUrl(baseUrl: String, candidate: String): String? {
    if (candidate.startsWith("http://") || candidate.startsWith("https://")) return candidate
    if (candidate.startsWith("//")) return "https:$candidate"
    val base = runCatching { java.net.URI(baseUrl) }.getOrNull() ?: return null
    return runCatching { base.resolve(candidate).toString() }.getOrNull()
  }

  private fun mapHttpFailure(code: Int, platform: VideoPlatform): UrlAnalysisResult.Failure {
    val error =
      when (code) {
        401, 403, 410 -> AppError.ExpiredMediaUrl
        404, in 500..599 -> AppError.ServerUnavailable
        else -> AppError.HttpError(code)
      }
    return UrlAnalysisResult.Failure(error, platform)
  }

  private data class HeaderProbeResult(
    val httpCode: Int,
    val finalUrl: String,
    val contentType: String,
    val contentLength: Long,
    val supportsRange: Boolean,
  )

  private data class RemoteVideoInfo(
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val title: String? = null,
  )

  companion object {
    const val USER_AGENT = "ClipVault-Android/1.0 (MediaDownloader)"

    fun createDefaultOkHttpClient(): OkHttpClient {
      return OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    }
  }
}
