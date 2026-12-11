package com.example.network.adapters

import android.net.Uri
import com.example.model.AppError
import com.example.model.UrlAnalysisResult
import com.example.model.VideoPlatform
import com.example.network.UrlAnalyzer
import okhttp3.OkHttpClient

class YouTubeSourceAdapter(private val client: OkHttpClient) : PlatformSourceAdapter {
  override val platform = VideoPlatform.YOUTUBE

  override fun matches(url: String): Boolean =
    !UrlAnalyzer.isDirectMediaFileUrl(url) && UrlAnalyzer.identifyPlatform(url) == platform

  override suspend fun resolve(url: String): UrlAnalysisResult {
    val oembed =
      AdapterNetworkHelper.fetchOEmbed(
        client,
        "https://www.youtube.com/oembed?url=${Uri.encode(url)}&format=json",
      )
    return UrlAnalysisResult.Failure(
      error =
        AppError.PlatformNotAuthorized(
          platformName = platform.displayName,
          customMessageEn = platform.complianceNoteEn,
          customMessageBn = platform.complianceNoteBn,
        ),
      detectedPlatform = platform,
      previewTitle = oembed?.title,
      previewThumbnail = oembed?.thumbnailUrl,
      previewDurationMs = oembed?.durationMs ?: 0L,
    )
  }
}

class FacebookSourceAdapter : PlatformSourceAdapter {
  override val platform = VideoPlatform.FACEBOOK

  override fun matches(url: String): Boolean =
    !UrlAnalyzer.isDirectMediaFileUrl(url) && UrlAnalyzer.identifyPlatform(url) == platform

  override suspend fun resolve(url: String): UrlAnalysisResult {
    return UrlAnalysisResult.Failure(
      error =
        AppError.PlatformNotAuthorized(
          platformName = platform.displayName,
          customMessageEn = platform.complianceNoteEn,
          customMessageBn = platform.complianceNoteBn,
        ),
      detectedPlatform = platform,
    )
  }
}

class InstagramSourceAdapter : PlatformSourceAdapter {
  override val platform = VideoPlatform.INSTAGRAM

  override fun matches(url: String): Boolean =
    !UrlAnalyzer.isDirectMediaFileUrl(url) && UrlAnalyzer.identifyPlatform(url) == platform

  override suspend fun resolve(url: String): UrlAnalysisResult {
    return UrlAnalysisResult.Failure(
      error =
        AppError.PlatformNotAuthorized(
          platformName = platform.displayName,
          customMessageEn = platform.complianceNoteEn,
          customMessageBn = platform.complianceNoteBn,
        ),
      detectedPlatform = platform,
    )
  }
}

class TikTokSourceAdapter(private val client: OkHttpClient) : PlatformSourceAdapter {
  override val platform = VideoPlatform.TIKTOK

  override fun matches(url: String): Boolean =
    !UrlAnalyzer.isDirectMediaFileUrl(url) && UrlAnalyzer.identifyPlatform(url) == platform

  override suspend fun resolve(url: String): UrlAnalysisResult {
    val oembed =
      AdapterNetworkHelper.fetchOEmbed(
        client,
        "https://www.tiktok.com/oembed?url=${Uri.encode(url)}",
      )
    return UrlAnalysisResult.Failure(
      error =
        AppError.PlatformNotAuthorized(
          platformName = platform.displayName,
          customMessageEn = platform.complianceNoteEn,
          customMessageBn = platform.complianceNoteBn,
        ),
      detectedPlatform = platform,
      previewTitle = oembed?.title,
      previewThumbnail = oembed?.thumbnailUrl,
    )
  }
}

class VimeoSourceAdapter(private val client: OkHttpClient) : PlatformSourceAdapter {
  override val platform = VideoPlatform.VIMEO

  override fun matches(url: String): Boolean =
    !UrlAnalyzer.isDirectMediaFileUrl(url) && UrlAnalyzer.identifyPlatform(url) == platform

  override suspend fun resolve(url: String): UrlAnalysisResult {
    val oembed =
      AdapterNetworkHelper.fetchOEmbed(
        client,
        "https://vimeo.com/api/oembed.json?url=${Uri.encode(url)}",
      )
    return UrlAnalysisResult.Failure(
      error =
        AppError.PlatformNotAuthorized(
          platformName = platform.displayName,
          customMessageEn = platform.complianceNoteEn,
          customMessageBn = platform.complianceNoteBn,
        ),
      detectedPlatform = platform,
      previewTitle = oembed?.title,
      previewThumbnail = oembed?.thumbnailUrl,
      previewDurationMs = oembed?.durationMs ?: 0L,
    )
  }
}

class DailymotionSourceAdapter(private val client: OkHttpClient) : PlatformSourceAdapter {
  override val platform = VideoPlatform.DAILYMOTION

  override fun matches(url: String): Boolean =
    !UrlAnalyzer.isDirectMediaFileUrl(url) && UrlAnalyzer.identifyPlatform(url) == platform

  override suspend fun resolve(url: String): UrlAnalysisResult {
    val oembed =
      AdapterNetworkHelper.fetchOEmbed(
        client,
        "https://www.dailymotion.com/services/oembed?url=${Uri.encode(url)}&format=json",
      )
    return UrlAnalysisResult.Failure(
      error =
        AppError.PlatformNotAuthorized(
          platformName = platform.displayName,
          customMessageEn = platform.complianceNoteEn,
          customMessageBn = platform.complianceNoteBn,
        ),
      detectedPlatform = platform,
      previewTitle = oembed?.title,
      previewThumbnail = oembed?.thumbnailUrl,
    )
  }
}

class XTwitterSourceAdapter : PlatformSourceAdapter {
  override val platform = VideoPlatform.X_TWITTER

  override fun matches(url: String): Boolean =
    !UrlAnalyzer.isDirectMediaFileUrl(url) && UrlAnalyzer.identifyPlatform(url) == platform

  override suspend fun resolve(url: String): UrlAnalysisResult {
    return UrlAnalysisResult.Failure(
      error =
        AppError.PlatformNotAuthorized(
          platformName = platform.displayName,
          customMessageEn = platform.complianceNoteEn,
          customMessageBn = platform.complianceNoteBn,
        ),
      detectedPlatform = platform,
    )
  }
}
