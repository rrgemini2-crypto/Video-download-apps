package com.example.network.adapters

import android.net.Uri
import com.example.model.AppError
import com.example.model.UrlAnalysisResult
import com.example.model.VideoMetadata
import com.example.model.VideoPlatform
import com.example.model.VideoQualityOption
import com.example.network.UrlAnalyzer
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

class ArchiveOrgSourceAdapter(private val client: OkHttpClient) : PlatformSourceAdapter {
  override val platform = VideoPlatform.ARCHIVE_ORG

  override fun matches(url: String): Boolean =
    !UrlAnalyzer.isDirectMediaFileUrl(url) && UrlAnalyzer.identifyPlatform(url) == platform

  override suspend fun resolve(url: String): UrlAnalysisResult {
    val identifier =
      UrlAnalyzer.extractArchiveIdentifier(url)
        ?: return DirectOrOpenGraphFallbackAdapter(client).resolve(url)

    val apiUrl = "https://archive.org/metadata/$identifier"
    val request =
      Request.Builder().url(apiUrl).header("User-Agent", AdapterNetworkHelper.USER_AGENT).build()
    client.newCall(request).execute().use { resp ->
      if (!resp.isSuccessful) {
        return AdapterNetworkHelper.mapHttpFailure(resp.code, platform)
      }
      val body = resp.body?.string() ?: return UrlAnalysisResult.Failure(AppError.ServerUnavailable)
      val root = AdapterNetworkHelper.json.parseToJsonElement(body).jsonObject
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
          lower.endsWith(".mp4") ||
            lower.endsWith(".webm") ||
            format.contains("MPEG4", ignoreCase = true)
        if (!isVideo || lower.endsWith(".ogv")) continue

        val size = f["size"]?.jsonPrimitive?.longOrNull ?: -1L
        val width = f["width"]?.jsonPrimitive?.intOrNull ?: 0
        val height = f["height"]?.jsonPrimitive?.intOrNull ?: 0
        val lengthSec = f["length"]?.jsonPrimitive?.content?.toDoubleOrNull()?.toLong() ?: 0L
        if (lengthSec > maxDurationSec) maxDurationSec = lengthSec

        val ext = if (lower.endsWith(".webm")) "WEBM" else "MP4"
        val resLabel =
          when {
            height > 0 -> AdapterNetworkHelper.normalizeResolutionLabel(height)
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
        return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, platform)
      }

      val sorted =
        qualities.sortedWith(compareBy<VideoQualityOption> { it.height }.thenBy { it.fileSizeBytes })
      return UrlAnalysisResult.Success(
        VideoMetadata(
          sourceUrl = url,
          title = title,
          thumbnailUrl = "https://archive.org/services/img/$identifier",
          durationMs = maxDurationSec * 1000L,
          sourceName = "Internet Archive",
          platform = platform,
          qualities = sorted,
        )
      )
    }
  }
}

class WikimediaSourceAdapter(private val client: OkHttpClient) : PlatformSourceAdapter {
  override val platform = VideoPlatform.WIKIMEDIA

  override fun matches(url: String): Boolean =
    !UrlAnalyzer.isDirectMediaFileUrl(url) && UrlAnalyzer.identifyPlatform(url) == platform

  override suspend fun resolve(url: String): UrlAnalysisResult {
    val fileTitle =
      UrlAnalyzer.extractWikimediaFileTitle(url)
        ?: return DirectOrOpenGraphFallbackAdapter(client).resolve(url)

    val apiUrl =
      "https://commons.wikimedia.org/w/api.php?action=query&titles=${Uri.encode(fileTitle)}&prop=videoinfo&viprop=url|size|mime|dimensions|derivatives|thumburl&viurlwidth=800&format=json"
    val request =
      Request.Builder().url(apiUrl).header("User-Agent", AdapterNetworkHelper.USER_AGENT).build()
    client.newCall(request).execute().use { resp ->
      if (!resp.isSuccessful) {
        return AdapterNetworkHelper.mapHttpFailure(resp.code, platform)
      }
      val body = resp.body?.string() ?: return UrlAnalysisResult.Failure(AppError.ServerUnavailable)
      val root = AdapterNetworkHelper.json.parseToJsonElement(body).jsonObject
      val pages =
        root["query"]?.jsonObject?.get("pages")?.jsonObject
          ?: return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, platform)
      val page =
        pages.values.firstOrNull()?.jsonObject
          ?: return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, platform)
      val videoInfo =
        page["videoinfo"]?.jsonArray?.firstOrNull()?.jsonObject
          ?: return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, platform)

      val title = fileTitle.removePrefix("File:").substringBeforeLast('.')
      val thumb = videoInfo["thumburl"]?.jsonPrimitive?.content
      val durationSec =
        videoInfo["duration"]?.jsonPrimitive?.content?.toDoubleOrNull()?.toLong() ?: 0L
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
        val probed = AdapterNetworkHelper.probeDirectVideoHeaders(client, src)
        val ext = if (type.contains("webm", true)) "WEBM" else "MP4"
        qualities.add(
          VideoQualityOption(
            id = "${ext}_${shortName}_$height",
            format = ext,
            resolution =
              if (height > 0) AdapterNetworkHelper.normalizeResolutionLabel(height) else shortName,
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
              resolution = AdapterNetworkHelper.normalizeResolutionLabel(height),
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
        return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, platform)
      }

      return UrlAnalysisResult.Success(
        VideoMetadata(
          sourceUrl = url,
          title = title,
          thumbnailUrl = thumb,
          durationMs = durationSec * 1000L,
          sourceName = "Wikimedia Commons",
          platform = platform,
          qualities = qualities.sortedBy { it.height },
        )
      )
    }
  }
}

class DirectOrOpenGraphFallbackAdapter(private val client: OkHttpClient) : PlatformSourceAdapter {
  override val platform = VideoPlatform.DIRECT_MEDIA

  override fun matches(url: String): Boolean = true

  override suspend fun resolve(url: String): UrlAnalysisResult {
    val probe = AdapterNetworkHelper.probeDirectVideoHeaders(client, url)
    if (probe != null && probe.httpCode !in 200..299) {
      return AdapterNetworkHelper.mapHttpFailure(probe.httpCode, platform)
    }

    if (probe != null && AdapterNetworkHelper.isVideoContentType(probe.contentType, url)) {
      val mediaInfo = AdapterNetworkHelper.inspectRemoteVideoMetadata(probe.finalUrl)
      val ext =
        when {
          probe.contentType.contains("webm", true) || url.endsWith(".webm", true) -> "WEBM"
          probe.contentType.contains("matroska", true) || url.endsWith(".mkv", true) -> "MKV"
          probe.contentType.contains("quicktime", true) || url.endsWith(".mov", true) -> "MOV"
          else -> "MP4"
        }
      val resolvedPlatform =
        when (ext) {
          "MP4" -> VideoPlatform.DIRECT_MP4
          "WEBM" -> VideoPlatform.DIRECT_WEBM
          else -> VideoPlatform.DIRECT_MEDIA
        }
      val resolutionLabel = AdapterNetworkHelper.normalizeResolutionLabel(mediaInfo.height)
      val title = mediaInfo.title ?: AdapterNetworkHelper.deriveTitleFromUrl(url, "Direct Video")

      return UrlAnalysisResult.Success(
        VideoMetadata(
          sourceUrl = url,
          title = title,
          thumbnailUrl = null,
          durationMs = mediaInfo.durationMs,
          sourceName = Uri.parse(url).host ?: resolvedPlatform.displayName,
          platform = resolvedPlatform,
          qualities =
            listOf(
              VideoQualityOption(
                id = "${ext}_$resolutionLabel",
                format = ext,
                resolution = resolutionLabel,
                width = mediaInfo.width,
                height = mediaInfo.height,
                fileSizeBytes = probe.contentLength,
                downloadUrl = probe.finalUrl,
                mimeType = probe.contentType.ifBlank { "video/mp4" },
                supportsRange = probe.supportsRange,
              )
            ),
        )
      )
    }

    val req =
      Request.Builder().url(url).header("User-Agent", AdapterNetworkHelper.USER_AGENT).build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return AdapterNetworkHelper.mapHttpFailure(resp.code, platform)
      val cType = resp.header("Content-Type").orEmpty().lowercase()
      if (!cType.contains("text/html") && !cType.contains("application/xhtml")) {
        return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, platform)
      }
      val html = resp.body?.string()?.take(512_000).orEmpty()
      val ogTitle =
        AdapterNetworkHelper.extractMetaContent(html, "og:title")
          ?: Regex("<title>(.*?)</title>", RegexOption.IGNORE_CASE)
            .find(html)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
          ?: Uri.parse(url).host
          ?: "Web Video"
      val ogThumb = AdapterNetworkHelper.extractMetaContent(html, "og:image")
      val candidateUrls = linkedSetOf<String>()
      AdapterNetworkHelper.extractMetaContent(html, "og:video:secure_url")?.let {
        candidateUrls.add(it)
      }
      AdapterNetworkHelper.extractMetaContent(html, "og:video:url")?.let { candidateUrls.add(it) }
      AdapterNetworkHelper.extractMetaContent(html, "og:video")?.let { candidateUrls.add(it) }

      val sourceRegex =
        Regex(
          """<(?:source|video)[^>]+src=["']([^"']+\.(?:mp4|webm|m4v|mov)(?:\?[^"']*)?)["']""",
          RegexOption.IGNORE_CASE,
        )
      sourceRegex.findAll(html).forEach { match ->
        match.groupValues.getOrNull(1)?.let { src ->
          val resolved = AdapterNetworkHelper.resolveRelativeUrl(url, src)
          if (resolved != null) candidateUrls.add(resolved)
        }
      }

      val qualities = mutableListOf<VideoQualityOption>()
      var durationMs = 0L
      for ((idx, candidate) in candidateUrls.take(6).withIndex()) {
        val header = AdapterNetworkHelper.probeDirectVideoHeaders(client, candidate) ?: continue
        if (header.httpCode !in 200..299) continue
        if (!AdapterNetworkHelper.isVideoContentType(header.contentType, candidate)) continue
        val info =
          if (idx == 0) AdapterNetworkHelper.inspectRemoteVideoMetadata(header.finalUrl)
          else RemoteVideoInfo()
        if (info.durationMs > durationMs) durationMs = info.durationMs
        val ext =
          if (header.contentType.contains("webm", true) || candidate.contains(".webm", true)) "WEBM"
          else "MP4"
        val resLabel =
          if (info.height > 0) AdapterNetworkHelper.normalizeResolutionLabel(info.height)
          else "Stream ${idx + 1}"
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
}
