package com.example.network.adapters

import android.net.Uri
import com.example.model.AppError
import com.example.model.UrlAnalysisResult
import com.example.model.VideoMetadata
import com.example.model.VideoPlatform
import com.example.model.VideoQualityOption
import com.example.network.UrlAnalyzer
import okhttp3.OkHttpClient

class DirectMp4SourceAdapter(private val client: OkHttpClient) : PlatformSourceAdapter {
  override val platform = VideoPlatform.DIRECT_MP4

  override fun matches(url: String): Boolean = UrlAnalyzer.isDirectMp4Url(url)

  override suspend fun resolve(url: String): UrlAnalysisResult {
    val probe =
      AdapterNetworkHelper.probeDirectVideoHeaders(client, url)
        ?: return UrlAnalysisResult.Failure(AppError.ServerUnavailable, platform)

    if (probe.httpCode !in 200..299) {
      return AdapterNetworkHelper.mapHttpFailure(probe.httpCode, platform)
    }

    if (!AdapterNetworkHelper.isVideoContentType(probe.contentType, url)) {
      return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, platform)
    }

    val mediaInfo = AdapterNetworkHelper.inspectRemoteVideoMetadata(probe.finalUrl)
    val resolutionLabel = AdapterNetworkHelper.normalizeResolutionLabel(mediaInfo.height)
    val title = mediaInfo.title ?: AdapterNetworkHelper.deriveTitleFromUrl(url, "Direct MP4 Video")

    return UrlAnalysisResult.Success(
      VideoMetadata(
        sourceUrl = url,
        title = title,
        thumbnailUrl = null,
        durationMs = mediaInfo.durationMs,
        sourceName = Uri.parse(url).host ?: "Direct MP4",
        platform = platform,
        qualities =
          listOf(
            VideoQualityOption(
              id = "MP4_$resolutionLabel",
              format = "MP4",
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
}

class DirectWebmSourceAdapter(private val client: OkHttpClient) : PlatformSourceAdapter {
  override val platform = VideoPlatform.DIRECT_WEBM

  override fun matches(url: String): Boolean = UrlAnalyzer.isDirectWebmUrl(url)

  override suspend fun resolve(url: String): UrlAnalysisResult {
    val probe =
      AdapterNetworkHelper.probeDirectVideoHeaders(client, url)
        ?: return UrlAnalysisResult.Failure(AppError.ServerUnavailable, platform)

    if (probe.httpCode !in 200..299) {
      return AdapterNetworkHelper.mapHttpFailure(probe.httpCode, platform)
    }

    if (!AdapterNetworkHelper.isVideoContentType(probe.contentType, url)) {
      return UrlAnalysisResult.Failure(AppError.UnsupportedFormat, platform)
    }

    val mediaInfo = AdapterNetworkHelper.inspectRemoteVideoMetadata(probe.finalUrl)
    val resolutionLabel = AdapterNetworkHelper.normalizeResolutionLabel(mediaInfo.height)
    val title = mediaInfo.title ?: AdapterNetworkHelper.deriveTitleFromUrl(url, "Direct WebM Video")

    return UrlAnalysisResult.Success(
      VideoMetadata(
        sourceUrl = url,
        title = title,
        thumbnailUrl = null,
        durationMs = mediaInfo.durationMs,
        sourceName = Uri.parse(url).host ?: "Direct WebM",
        platform = platform,
        qualities =
          listOf(
            VideoQualityOption(
              id = "WEBM_$resolutionLabel",
              format = "WEBM",
              resolution = resolutionLabel,
              width = mediaInfo.width,
              height = mediaInfo.height,
              fileSizeBytes = probe.contentLength,
              downloadUrl = probe.finalUrl,
              mimeType = probe.contentType.ifBlank { "video/webm" },
              supportsRange = probe.supportsRange,
            )
          ),
      )
    )
  }
}
