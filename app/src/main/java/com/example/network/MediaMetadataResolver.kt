package com.example.network

import com.example.model.AppError
import com.example.model.UrlAnalysisResult
import com.example.network.adapters.AdapterNetworkHelper
import com.example.network.adapters.ArchiveOrgSourceAdapter
import com.example.network.adapters.DailymotionSourceAdapter
import com.example.network.adapters.DirectMp4SourceAdapter
import com.example.network.adapters.DirectOrOpenGraphFallbackAdapter
import com.example.network.adapters.DirectWebmSourceAdapter
import com.example.network.adapters.FacebookSourceAdapter
import com.example.network.adapters.InstagramSourceAdapter
import com.example.network.adapters.PlatformSourceAdapter
import com.example.network.adapters.TikTokSourceAdapter
import com.example.network.adapters.VimeoSourceAdapter
import com.example.network.adapters.WikimediaSourceAdapter
import com.example.network.adapters.XTwitterSourceAdapter
import com.example.network.adapters.YouTubeSourceAdapter
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

class MediaMetadataResolver(
  private val client: OkHttpClient,
  private val networkMonitor: NetworkMonitor,
  private val adapters: List<PlatformSourceAdapter> = defaultAdapters(client),
) {

  suspend fun resolve(rawUrl: String): UrlAnalysisResult =
    withContext(Dispatchers.IO) {
      val url = UrlAnalyzer.normalizeUrl(rawUrl)
      if (!UrlAnalyzer.isValidHttpUrl(url)) {
        return@withContext UrlAnalysisResult.Failure(AppError.InvalidUrl)
      }

      if (!networkMonitor.isOnline()) {
        return@withContext UrlAnalysisResult.Failure(AppError.NoInternet)
      }

      val adapter = adapters.firstOrNull { it.matches(url) }
      if (adapter == null) {
        return@withContext UrlAnalysisResult.Failure(AppError.UnsupportedFormat)
      }

      try {
        adapter.resolve(url)
      } catch (_: UnknownHostException) {
        UrlAnalysisResult.Failure(AppError.ServerUnavailable, adapter.platform)
      } catch (_: SocketTimeoutException) {
        UrlAnalysisResult.Failure(AppError.ServerUnavailable, adapter.platform)
      } catch (t: Throwable) {
        UrlAnalysisResult.Failure(
          AppError.UnknownError(t.message ?: "Failed to inspect media URL"),
          adapter.platform,
        )
      }
    }

  companion object {
    const val USER_AGENT = AdapterNetworkHelper.USER_AGENT

    fun defaultAdapters(client: OkHttpClient): List<PlatformSourceAdapter> =
      listOf(
        DirectMp4SourceAdapter(client),
        DirectWebmSourceAdapter(client),
        YouTubeSourceAdapter(client),
        FacebookSourceAdapter(),
        InstagramSourceAdapter(),
        TikTokSourceAdapter(client),
        VimeoSourceAdapter(client),
        DailymotionSourceAdapter(client),
        XTwitterSourceAdapter(),
        ArchiveOrgSourceAdapter(client),
        WikimediaSourceAdapter(client),
        DirectOrOpenGraphFallbackAdapter(client),
      )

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
