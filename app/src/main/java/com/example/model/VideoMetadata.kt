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
    complianceNoteEn =
      "YouTube streams are protected by platform terms and technical restrictions. Unauthorized stream extraction is disabled. Use direct MP4/WebM links or open-access media archives.",
    complianceNoteBn =
      "YouTube ভিডিও প্ল্যাটফর্মের নীতিমালা ও সুরক্ষার কারণে সরাসরি ডাউনলোড সমর্থিত নয়। অনুমোদিত ওপেন-অ্যাক্সেস বা সরাসরি MP4 লিংক ব্যবহার করুন।",
  ),
  FACEBOOK(
    displayName = "Facebook",
    permitsDirectExtraction = false,
    complianceNoteEn =
      "Facebook protects media streams behind authentication and platform rules. Unauthorized extraction is not permitted.",
    complianceNoteBn =
      "Facebook মিডিয়া স্ট্রিম প্ল্যাটফর্মের নীতিমালা দ্বারা সুরক্ষিত। অনুমোদনহীন ডাউনলোড সমর্থিত নয়।",
  ),
  INSTAGRAM(
    displayName = "Instagram",
    permitsDirectExtraction = false,
    complianceNoteEn =
      "Instagram reels and posts require platform authorization and cannot be extracted without permission.",
    complianceNoteBn =
      "Instagram রিল ও পোস্ট অনুমোদন ছাড়া সরাসরি ডাউনলোড করা যায় না।",
  ),
  TIKTOK(
    displayName = "TikTok",
    permitsDirectExtraction = false,
    complianceNoteEn =
      "TikTok restricts automated stream extraction without official partner access.",
    complianceNoteBn =
      "TikTok অনুমোদিত API ছাড়া সরাসরি ভিডিও ডাউনলোড সমর্থন করে না।",
  ),
  VIMEO(
    displayName = "Vimeo",
    permitsDirectExtraction = false,
    complianceNoteEn =
      "Vimeo videos are protected unless the creator provides an authorized direct download MP4 link.",
    complianceNoteBn =
      "Vimeo ভিডিও সরাসরি ডাউনলোড করার জন্য নির্মাতার অনুমোদিত MP4 লিংক প্রয়োজন।",
  ),
  DAILYMOTION(
    displayName = "Dailymotion",
    permitsDirectExtraction = false,
    complianceNoteEn =
      "Dailymotion streams are protected by platform policies and cannot be extracted directly.",
    complianceNoteBn =
      "Dailymotion স্ট্রিম প্ল্যাটফর্মের নীতিমালার কারণে সরাসরি ডাউনলোডযোগ্য নয়।",
  ),
  X_TWITTER(
    displayName = "X",
    permitsDirectExtraction = false,
    complianceNoteEn =
      "X (Twitter) media streams require authorized API access and are not extracted directly.",
    complianceNoteBn =
      "X (Twitter) মিডিয়া সরাসরি ডাউনলোড করতে অনুমোদিত API অ্যাক্সেস প্রয়োজন।",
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
    complianceNoteEn = "Direct authorized downloadable media URL verified via HTTP headers.",
    complianceNoteBn = "HTTP হেডারের মাধ্যমে যাচাইকৃত সরাসরি ডাউনলোডযোগ্য ভিডিও লিংক।",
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
)

sealed interface UrlAnalysisResult {
  data class Success(val metadata: VideoMetadata) : UrlAnalysisResult

  data class Failure(
    val error: AppError,
    val detectedPlatform: VideoPlatform? = null,
    val previewTitle: String? = null,
    val previewThumbnail: String? = null,
  ) : UrlAnalysisResult
}
