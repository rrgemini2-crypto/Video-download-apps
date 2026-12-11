package com.example.model

import kotlinx.serialization.Serializable

enum class VideoPlatform(
  val displayName: String,
  val permitsDirectExtraction: Boolean,
  val complianceNoteEn: String,
  val complianceNoteBn: String,
) {
  YOUTUBE(
    displayName = "YouTube",
    permitsDirectExtraction = false,
    complianceNoteEn = "This YouTube video does not have an authorized downloadable source.",
    complianceNoteBn = "এই YouTube ভিডিওটির জন্য কোনো অনুমোদিত ডাউনলোডযোগ্য উৎস পাওয়া যায়নি।",
  ),
  FACEBOOK(
    displayName = "Facebook",
    permitsDirectExtraction = false,
    complianceNoteEn = "Unable to access an authorized downloadable media source.",
    complianceNoteBn = "অনুমোদিত ডাউনলোডযোগ্য মিডিয়া উৎসে প্রবেশ করা যায়নি।",
  ),
  INSTAGRAM(
    displayName = "Instagram",
    permitsDirectExtraction = false,
    complianceNoteEn = "This media is unavailable for authorized downloading.",
    complianceNoteBn = "এই মিডিয়াটি অনুমোদিত ডাউনলোডের জন্য উপলব্ধ নয়।",
  ),
  TIKTOK(
    displayName = "TikTok",
    permitsDirectExtraction = false,
    complianceNoteEn = "No permitted downloadable media source is available.",
    complianceNoteBn = "কোনো অনুমোদিত ডাউনলোডযোগ্য মিডিয়া উৎস উপলব্ধ নেই।",
  ),
  VIMEO(
    displayName = "Vimeo",
    permitsDirectExtraction = false,
    complianceNoteEn =
      "This Vimeo video does not provide an authorized downloadable stream via public API.",
    complianceNoteBn =
      "এই Vimeo ভিডিওটির জন্য অনুমোদিত সরাসরি ডাউনলোড লিংক পাওয়া যায়নি।",
  ),
  DAILYMOTION(
    displayName = "Dailymotion",
    permitsDirectExtraction = false,
    complianceNoteEn =
      "This Dailymotion video does not have an authorized downloadable source.",
    complianceNoteBn =
      "এই Dailymotion ভিডিওটির কোনো অনুমোদিত ডাউনলোডযোগ্য উৎস নেই।",
  ),
  X_TWITTER(
    displayName = "X (Twitter)",
    permitsDirectExtraction = false,
    complianceNoteEn =
      "This X (Twitter) post does not provide an authorized direct media download.",
    complianceNoteBn =
      "এই X (Twitter) পোস্টে অনুমোদিত সরাসরি ডাউনলোডযোগ্য মিডিয়া পাওয়া যায়নি।",
  ),
  DIRECT_MP4(
    displayName = "Direct MP4",
    permitsDirectExtraction = true,
    complianceNoteEn = "Download source detected. Select your preferred available quality.",
    complianceNoteBn = "ডাউনলোড উৎস শনাক্ত হয়েছে। আপনার পছন্দের উপলব্ধ কোয়ালিটি নির্বাচন করুন।",
  ),
  DIRECT_WEBM(
    displayName = "Direct WebM",
    permitsDirectExtraction = true,
    complianceNoteEn = "Download source detected. Select your preferred available quality.",
    complianceNoteBn = "WebM ডাউনলোড উৎস শনাক্ত হয়েছে। আপনার পছন্দের উপলব্ধ কোয়ালিটি নির্বাচন করুন।",
  ),
  ARCHIVE_ORG(
    displayName = "Internet Archive",
    permitsDirectExtraction = true,
    complianceNoteEn = "Open-access media resolved via official Archive.org Metadata API.",
    complianceNoteBn = "অফিসিয়াল Archive.org API থেকে অনুমোদিত ওপেন-অ্যাক্সেস ভিডিও।",
  ),
  WIKIMEDIA(
    displayName = "Wikimedia Commons",
    permitsDirectExtraction = true,
    complianceNoteEn = "Open-license media resolved via official Wikimedia Commons API.",
    complianceNoteBn = "অফিসিয়াল Wikimedia Commons API থেকে ওপেন-লাইসেন্স ভিডিও।",
  ),
  DIRECT_MEDIA(
    displayName = "Direct Media",
    permitsDirectExtraction = true,
    complianceNoteEn = "Download source detected. Select your preferred available quality.",
    complianceNoteBn = "ডাউনলোড উৎস শনাক্ত হয়েছে। আপনার পছন্দের উপলব্ধ কোয়ালিটি নির্বাচন করুন।",
  ),
}

@Serializable
data class VideoQualityOption(
  val id: String,
  val format: String,
  val resolution: String,
  val width: Int = 0,
  val height: Int = 0,
  val fileSizeBytes: Long = -1L,
  val downloadUrl: String,
  val mimeType: String = "video/mp4",
  val supportsRange: Boolean = false,
)

@Serializable
data class VideoMetadata(
  val sourceUrl: String,
  val title: String,
  val thumbnailUrl: String?,
  val durationMs: Long,
  val sourceName: String,
  val platform: VideoPlatform,
  val qualities: List<VideoQualityOption>,
  val statusMessageEn: String = platform.complianceNoteEn,
  val statusMessageBn: String = platform.complianceNoteBn,
)

sealed interface UrlAnalysisResult {
  data class Success(val metadata: VideoMetadata) : UrlAnalysisResult

  data class Failure(
    val error: AppError,
    val detectedPlatform: VideoPlatform? = null,
    val previewTitle: String? = null,
    val previewThumbnail: String? = null,
    val previewDurationMs: Long = 0L,
  ) : UrlAnalysisResult
}
