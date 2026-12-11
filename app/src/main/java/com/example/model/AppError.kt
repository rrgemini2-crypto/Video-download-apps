package com.example.model

sealed class AppError(
  val code: String,
  val messageEn: String,
  val messageBn: String,
) {
  data object InvalidUrl :
    AppError(
      code = "INVALID_URL",
      messageEn = "Invalid URL. Please enter a valid http/https video link.",
      messageBn = "অবৈধ লিংক। অনুগ্রহ করে একটি সঠিক http/https ভিডিও লিংক দিন।",
    )

  data class PlatformNotAuthorized(
    val platformName: String,
    val customMessageEn: String,
    val customMessageBn: String,
  ) :
    AppError(
      code = "PLATFORM_NOT_AUTHORIZED_${platformName.uppercase().replace(" ", "_")}",
      messageEn = customMessageEn,
      messageBn = customMessageBn,
    )

  data class UnsupportedPlatform(val platformName: String) :
    AppError(
      code = "UNSUPPORTED_PLATFORM",
      messageEn =
        "$platformName restricts unauthorized video stream downloads. Only authorized sources or direct MP4/WebM links are supported.",
      messageBn =
        "$platformName সরাসরি ভিডিও ডাউনলোড সীমাবদ্ধ করে। শুধুমাত্র অনুমোদিত উৎস বা সরাসরি MP4/WebM লিংক সমর্থিত।",
    )

  data object NoInternet :
    AppError(
      code = "NO_INTERNET",
      messageEn = "No internet connection. Check Wi-Fi or mobile data and try again.",
      messageBn = "ইন্টারনেট সংযোগ নেই। ওয়াই-ফাই বা মোবাইল ডেটা পরীক্ষা করে আবার চেষ্টা করুন।",
    )

  data object ServerUnavailable :
    AppError(
      code = "SERVER_UNAVAILABLE",
      messageEn = "Media server is unreachable or timed out. Please try again later.",
      messageBn = "সার্ভার পাওয়া যাচ্ছে না বা সংযোগ বিচ্ছিন্ন হয়েছে। অনুগ্রহ করে পরে আবার চেষ্টা করুন।",
    )

  data object DownloadInterrupted :
    AppError(
      code = "DOWNLOAD_INTERRUPTED",
      messageEn = "Download was interrupted. Tap Resume or Retry to continue.",
      messageBn = "ডাউনলোড বিঘ্নিত হয়েছে। পুনরায় শুরু করতে রিজিউম বা রিট্রাই চাপুন।",
    )

  data object InsufficientStorage :
    AppError(
      code = "INSUFFICIENT_STORAGE",
      messageEn = "Insufficient storage space on device to save this video.",
      messageBn = "এই ভিডিওটি সংরক্ষণ করার জন্য ডিভাইসে পর্যাপ্ত স্টোরেজ জায়গা নেই।",
    )

  data object PermissionDenied :
    AppError(
      code = "PERMISSION_DENIED",
      messageEn =
        "Required permission was denied. Enable notifications in Settings for background alerts.",
      messageBn =
        "প্রয়োজনীয় অনুমতি প্রত্যাখ্যান করা হয়েছে। ব্যাকগ্রাউন্ড নোটিফিকেশনের জন্য সেটিংস থেকে অনুমতি দিন।",
    )

  data class HttpError(val httpCode: Int) :
    AppError(
      code = "HTTP_$httpCode",
      messageEn = "Server returned HTTP error $httpCode while accessing the media.",
      messageBn = "মিডিয়া অ্যাক্সেস করার সময় সার্ভার HTTP ত্রুটি $httpCode দিয়েছে।",
    )

  data object ExpiredMediaUrl :
    AppError(
      code = "EXPIRED_URL",
      messageEn = "Media URL has expired or access is forbidden. Re-process the source link.",
      messageBn = "মিডিয়া লিংকের মেয়াদ শেষ হয়েছে বা অ্যাক্সেস নিষিদ্ধ। মূল লিংকটি আবার প্রসেস করুন।",
    )

  data object UnsupportedFormat :
    AppError(
      code = "UNSUPPORTED_FORMAT",
      messageEn = "Unsupported file format or non-downloadable stream (such as DRM/HLS playlist).",
      messageBn = "অসমর্থিত ফাইল ফরম্যাট অথবা DRM সুরক্ষিত স্ট্রিম ডাউনলোডযোগ্য নয়।",
    )

  data object ResumeNotSupported :
    AppError(
      code = "RESUME_NOT_SUPPORTED",
      messageEn = "Server does not support byte-range resume. Restarting download from 0%.",
      messageBn = "সার্ভার রিজিউম সমর্থন করে না। ডাউনলোড ০% থেকে পুনরায় শুরু হচ্ছে।",
    )

  data object DuplicateDownload :
    AppError(
      code = "DUPLICATE_DOWNLOAD",
      messageEn = "This video and quality is already in your active queue or finished library.",
      messageBn = "এই ভিডিও ও কোয়ালিটি ইতিমধ্যেই ডাউনলোড তালিকায় বা লাইব্রেরিতে রয়েছে।",
    )

  data class UnknownError(val detail: String) :
    AppError(
      code = "UNKNOWN_ERROR",
      messageEn = detail.ifBlank { "An unexpected error occurred." },
      messageBn = "একটি অপ্রত্যাশিত ত্রুটি ঘটেছে।",
    )
}
