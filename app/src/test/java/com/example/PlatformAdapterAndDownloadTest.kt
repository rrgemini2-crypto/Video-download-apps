package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.example.model.AppError
import com.example.model.AppSettings
import com.example.model.UrlAnalysisResult
import com.example.model.VideoMetadata
import com.example.model.VideoPlatform
import com.example.model.VideoQualityOption
import com.example.network.MediaMetadataResolver
import com.example.network.UrlAnalyzer
import com.example.network.adapters.AdapterNetworkHelper
import com.example.network.adapters.DailymotionSourceAdapter
import com.example.network.adapters.DirectMp4SourceAdapter
import com.example.network.adapters.DirectWebmSourceAdapter
import com.example.network.adapters.FacebookSourceAdapter
import com.example.network.adapters.InstagramSourceAdapter
import com.example.network.adapters.TikTokSourceAdapter
import com.example.network.adapters.VimeoSourceAdapter
import com.example.network.adapters.XTwitterSourceAdapter
import com.example.network.adapters.YouTubeSourceAdapter
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.ClipVaultTheme
import com.example.ui.viewmodel.HomeUiState
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlatformAdapterAndDownloadTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `url analyzer routes all 9 supported platforms accurately`() {
    assertEquals(VideoPlatform.YOUTUBE, UrlAnalyzer.identifyPlatform("https://youtu.be/abc123"))
    assertEquals(
      VideoPlatform.FACEBOOK,
      UrlAnalyzer.identifyPlatform("https://www.facebook.com/watch/?v=123"),
    )
    assertEquals(
      VideoPlatform.INSTAGRAM,
      UrlAnalyzer.identifyPlatform("https://www.instagram.com/reel/xyz/"),
    )
    assertEquals(
      VideoPlatform.TIKTOK,
      UrlAnalyzer.identifyPlatform("https://www.tiktok.com/@user/video/123"),
    )
    assertEquals(VideoPlatform.VIMEO, UrlAnalyzer.identifyPlatform("https://vimeo.com/123456"))
    assertEquals(
      VideoPlatform.DAILYMOTION,
      UrlAnalyzer.identifyPlatform("https://www.dailymotion.com/video/x8abc"),
    )
    assertEquals(
      VideoPlatform.X_TWITTER,
      UrlAnalyzer.identifyPlatform("https://x.com/user/status/12345"),
    )
    assertEquals(
      VideoPlatform.DIRECT_MP4,
      UrlAnalyzer.identifyPlatform("https://cdn.example.com/sample/clip.mp4"),
    )
    assertEquals(
      VideoPlatform.DIRECT_WEBM,
      UrlAnalyzer.identifyPlatform("https://cdn.example.com/sample/clip.webm"),
    )
  }

  @Test
  fun `protected platform adapters return exact compliant bilingual error messages`() = runTest {
    val client = OkHttpClient()

    val yt = YouTubeSourceAdapter(client).resolve("https://youtu.be/invalid_test_id")
    assertTrue(yt is UrlAnalysisResult.Failure)
    assertEquals(
      "This YouTube video does not have an authorized downloadable source.",
      (yt as UrlAnalysisResult.Failure).error.messageEn,
    )

    val fb = FacebookSourceAdapter().resolve("https://www.facebook.com/watch/?v=123")
    assertTrue(fb is UrlAnalysisResult.Failure)
    assertEquals(
      "Unable to access an authorized downloadable media source.",
      (fb as UrlAnalysisResult.Failure).error.messageEn,
    )

    val ig = InstagramSourceAdapter().resolve("https://www.instagram.com/reel/abc/")
    assertTrue(ig is UrlAnalysisResult.Failure)
    assertEquals(
      "This media is unavailable for authorized downloading.",
      (ig as UrlAnalysisResult.Failure).error.messageEn,
    )

    val tt = TikTokSourceAdapter(client).resolve("https://www.tiktok.com/@user/video/1")
    assertTrue(tt is UrlAnalysisResult.Failure)
    assertEquals(
      "No permitted downloadable media source is available.",
      (tt as UrlAnalysisResult.Failure).error.messageEn,
    )

    val vm = VimeoSourceAdapter(client).resolve("https://vimeo.com/000000000")
    assertTrue(vm is UrlAnalysisResult.Failure)
    assertEquals(VideoPlatform.VIMEO, (vm as UrlAnalysisResult.Failure).detectedPlatform)

    val dm = DailymotionSourceAdapter(client).resolve("https://www.dailymotion.com/video/x0")
    assertTrue(dm is UrlAnalysisResult.Failure)
    assertEquals(VideoPlatform.DAILYMOTION, (dm as UrlAnalysisResult.Failure).detectedPlatform)

    val x = XTwitterSourceAdapter().resolve("https://x.com/user/status/1")
    assertTrue(x is UrlAnalysisResult.Failure)
    assertEquals(VideoPlatform.X_TWITTER, (x as UrlAnalysisResult.Failure).detectedPlatform)
  }

  @Test
  fun `direct mp4 and direct webm adapters probe real headers and file sizes`() = runTest {
    val mp4Payload = ByteArray(4096) { 0x2A }
    val webmPayload = ByteArray(2048) { 0x1A }

    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/video/sample.mp4") { exchange ->
      exchange.responseHeaders.add("Content-Type", "video/mp4")
      exchange.responseHeaders.add("Accept-Ranges", "bytes")
      if (exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
        exchange.responseHeaders.add("Content-Length", mp4Payload.size.toString())
        exchange.sendResponseHeaders(200, -1)
      } else {
        exchange.sendResponseHeaders(200, mp4Payload.size.toLong())
        exchange.responseBody.use { it.write(mp4Payload) }
      }
      exchange.close()
    }
    server.createContext("/video/clip.webm") { exchange ->
      exchange.responseHeaders.add("Content-Type", "video/webm")
      exchange.responseHeaders.add("Accept-Ranges", "bytes")
      if (exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
        exchange.responseHeaders.add("Content-Length", webmPayload.size.toString())
        exchange.sendResponseHeaders(200, -1)
      } else {
        exchange.sendResponseHeaders(200, webmPayload.size.toLong())
        exchange.responseBody.use { it.write(webmPayload) }
      }
      exchange.close()
    }
    server.start()

    try {
      val port = server.address.port
      val client = MediaMetadataResolver.createDefaultOkHttpClient()

      val mp4Res =
        DirectMp4SourceAdapter(client).resolve("http://127.0.0.1:$port/video/sample.mp4")
      assertTrue(mp4Res is UrlAnalysisResult.Success)
      val mp4Meta = (mp4Res as UrlAnalysisResult.Success).metadata
      assertEquals(VideoPlatform.DIRECT_MP4, mp4Meta.platform)
      assertEquals(1, mp4Meta.qualities.size)
      assertEquals("MP4", mp4Meta.qualities.first().format)
      assertEquals(4096L, mp4Meta.qualities.first().fileSizeBytes)
      assertTrue(mp4Meta.qualities.first().supportsRange)

      val webmRes =
        DirectWebmSourceAdapter(client).resolve("http://127.0.0.1:$port/video/clip.webm")
      assertTrue(webmRes is UrlAnalysisResult.Success)
      val webmMeta = (webmRes as UrlAnalysisResult.Success).metadata
      assertEquals(VideoPlatform.DIRECT_WEBM, webmMeta.platform)
      assertEquals(1, webmMeta.qualities.size)
      assertEquals("WEBM", webmMeta.qualities.first().format)
      assertEquals(2048L, webmMeta.qualities.first().fileSizeBytes)
      assertTrue(webmMeta.qualities.first().supportsRange)
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `resolution label normalizer maps standard tiers`() {
    assertEquals("144P", AdapterNetworkHelper.normalizeResolutionLabel(144))
    assertEquals("240P", AdapterNetworkHelper.normalizeResolutionLabel(240))
    assertEquals("360P", AdapterNetworkHelper.normalizeResolutionLabel(360))
    assertEquals("480P", AdapterNetworkHelper.normalizeResolutionLabel(480))
    assertEquals("720P", AdapterNetworkHelper.normalizeResolutionLabel(720))
    assertEquals("1080P", AdapterNetworkHelper.normalizeResolutionLabel(1080))
  }

  @Test
  fun `home screen shows inline video preview and download options only when resolved`() {
    val sampleMetadata =
      VideoMetadata(
        sourceUrl = "https://cdn.example.com/sample.mp4",
        title = "Sample Verified Video",
        thumbnailUrl = null,
        durationMs = 65_000L,
        sourceName = "cdn.example.com",
        platform = VideoPlatform.DIRECT_MP4,
        qualities =
          listOf(
            VideoQualityOption(
              id = "mp4_720p",
              format = "MP4",
              resolution = "720P",
              width = 1280,
              height = 720,
              fileSizeBytes = 12_500_000L,
              downloadUrl = "https://cdn.example.com/sample_720.mp4",
              supportsRange = true,
            )
          ),
      )

    composeTestRule.setContent {
      ClipVaultTheme {
        HomeScreen(
          uiState =
            HomeUiState(
              urlInput = sampleMetadata.sourceUrl,
              detectedInputPlatform = VideoPlatform.DIRECT_MP4,
              resolvedMetadata = sampleMetadata,
            ),
          existingDownloads = emptyList(),
          settings = AppSettings(),
          onUrlChanged = {},
          onPasteUrl = {},
          onClearUrl = {},
          onProcessUrl = {},
          onRefresh = {},
          onOpenSettings = {},
          onPlatformClick = {},
          onDownloadQuality = { _, _ -> },
          onOpenFullPreview = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_inline_preview_section").assertExists()
    composeTestRule.onNodeWithText("Sample Verified Video").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("download_options_header").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_download_quality_mp4_720p").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `home screen hides download options and shows platform error when unauthorized`() {
    composeTestRule.setContent {
      ClipVaultTheme {
        HomeScreen(
          uiState =
            HomeUiState(
              urlInput = "https://youtube.com/watch?v=123",
              detectedInputPlatform = VideoPlatform.YOUTUBE,
              resolvedMetadata = null,
              error =
                AppError.PlatformNotAuthorized(
                  platformName = "YouTube",
                  customMessageEn =
                    "This YouTube video does not have an authorized downloadable source.",
                  customMessageBn = "অনুমোদিত ডাউনলোডযোগ্য উৎস পাওয়া যায়নি।",
                ),
              detectedPlatformForError = VideoPlatform.YOUTUBE,
            ),
          existingDownloads = emptyList(),
          settings = AppSettings(),
          onUrlChanged = {},
          onPasteUrl = {},
          onClearUrl = {},
          onProcessUrl = {},
          onRefresh = {},
          onOpenSettings = {},
          onPlatformClick = {},
          onDownloadQuality = { _, _ -> },
          onOpenFullPreview = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_error_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_inline_preview_section").assertDoesNotExist()
  }
}
