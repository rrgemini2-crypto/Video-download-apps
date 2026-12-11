package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadEntity
import com.example.model.AppSettings
import com.example.model.DownloadStatus
import com.example.model.VideoMetadata
import com.example.model.VideoPlatform
import com.example.model.VideoQualityOption
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.HomeUiState
import com.example.util.FormatUtils

private data class PlatformShortcut(
  val platform: VideoPlatform,
  val label: String,
  val badgeText: String,
  val brandColor: Color,
)

private val homePlatforms =
  listOf(
    PlatformShortcut(VideoPlatform.YOUTUBE, "YouTube", "YT", Color(0xFFFF0000)),
    PlatformShortcut(VideoPlatform.FACEBOOK, "Facebook", "FB", Color(0xFF1877F2)),
    PlatformShortcut(VideoPlatform.INSTAGRAM, "Instagram", "IG", Color(0xFFE4405F)),
    PlatformShortcut(VideoPlatform.TIKTOK, "TikTok", "TT", Color(0xFF111111)),
    PlatformShortcut(VideoPlatform.VIMEO, "Vimeo", "VM", Color(0xFF1AB7EA)),
    PlatformShortcut(VideoPlatform.DAILYMOTION, "Dailymotion", "DM", Color(0xFF0066DC)),
    PlatformShortcut(VideoPlatform.X_TWITTER, "X", "X", Color(0xFF14171A)),
    PlatformShortcut(VideoPlatform.DIRECT_MP4, "Direct MP4", "MP4", Color(0xFFE32620)),
    PlatformShortcut(VideoPlatform.DIRECT_WEBM, "Direct WebM", "WEBM", Color(0xFF0F766E)),
  )

private data class OpenSampleLink(val title: String, val url: String, val badge: String)

private val openAccessSamples =
  listOf(
    OpenSampleLink(
      title = "Big Buck Bunny (MP4)",
      url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
      badge = "Direct MP4",
    ),
    OpenSampleLink(
      title = "For Bigger Blazes (MP4)",
      url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
      badge = "Direct MP4",
    ),
    OpenSampleLink(
      title = "Wikimedia Open WebM",
      url =
        "https://commons.wikimedia.org/wiki/File:Big_Buck_Bunny_4K.webm",
      badge = "WebM / API",
    ),
    OpenSampleLink(
      title = "Archive.org Multi-Quality",
      url = "https://archive.org/details/Popeye_forPresident",
      badge = "Archive.org",
    ),
  )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
  uiState: HomeUiState,
  existingDownloads: List<DownloadEntity>,
  settings: AppSettings,
  onUrlChanged: (String) -> Unit,
  onPasteUrl: (String) -> Unit,
  onClearUrl: () -> Unit,
  onProcessUrl: (String?) -> Unit,
  onRefresh: () -> Unit,
  onOpenSettings: () -> Unit,
  onPlatformClick: (VideoPlatform) -> Unit,
  onDownloadQuality: (VideoMetadata, VideoQualityOption) -> Unit,
  onOpenFullPreview: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val context = LocalContext.current

  var pendingDownload by remember { mutableStateOf<Pair<VideoMetadata, VideoQualityOption>?>(null) }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
      pendingDownload?.let { (meta, quality) ->
        onDownloadQuality(meta, quality)
        pendingDownload = null
      }
    }

  fun triggerDownload(meta: VideoMetadata, quality: VideoQualityOption) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        settings.backgroundDownloadsEnabled &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      pendingDownload = meta to quality
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      onDownloadQuality(meta, quality)
    }
  }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp)) {
      // Top App Bar Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier =
              Modifier.size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                  Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                  )
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.ArrowDownward,
              contentDescription = "ClipVault Logo",
              tint = Color.White,
              modifier = Modifier.size(24.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "HD Video Downloader & Vault",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("home_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Refresh",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("home_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = "Settings",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      // Primary URL Input Card
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors =
          CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Download Video by URL",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            uiState.detectedInputPlatform?.let { detected ->
              Surface(
                modifier = Modifier.testTag("detected_platform_badge"),
                shape = RoundedCornerShape(8.dp),
                color =
                  if (detected.permitsDirectExtraction) SuccessGreen.copy(alpha = 0.14f)
                  else MaterialTheme.colorScheme.primaryContainer,
              ) {
                Text(
                  text = detected.displayName,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (detected.permitsDirectExtraction) SuccessGreen
                    else MaterialTheme.colorScheme.primary,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          OutlinedTextField(
            value = uiState.urlInput,
            onValueChange = onUrlChanged,
            modifier = Modifier.fillMaxWidth().testTag("url_input"),
            placeholder = {
              Text(
                text = stringResource(R.string.url_placeholder),
                style = MaterialTheme.typography.bodyMedium,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "URL Search",
                tint = MaterialTheme.colorScheme.primary,
              )
            },
            trailingIcon = {
              if (uiState.urlInput.isNotEmpty()) {
                IconButton(
                  onClick = onClearUrl,
                  modifier = Modifier.testTag("clear_url_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.clear),
                  )
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions =
              KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go,
              ),
            keyboardActions =
              KeyboardActions(
                onGo = {
                  keyboardController?.hide()
                  onProcessUrl(null)
                }
              ),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
              ),
          )

          Spacer(modifier = Modifier.height(14.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = {
                val clipText = clipboardManager.getText()?.text.orEmpty()
                onPasteUrl(clipText)
              },
              modifier = Modifier.weight(1f).height(50.dp).testTag("paste_url_button"),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
              contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ContentPaste,
                contentDescription = stringResource(R.string.paste),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.paste),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
              )
            }

            Button(
              onClick = {
                keyboardController?.hide()
                onProcessUrl(null)
              },
              enabled = !uiState.isProcessing,
              modifier = Modifier.weight(1.45f).height(50.dp).testTag("process_url_button"),
              shape = RoundedCornerShape(14.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
              if (uiState.isProcessing) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = Color.White,
                  strokeWidth = 2.2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Analyzing...", style = MaterialTheme.typography.labelLarge)
              } else {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.process_url),
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }
          }
        }
      }

      // Inline Video Preview & Download Options Section (when authorized formats resolved)
      AnimatedVisibility(visible = uiState.resolvedMetadata != null) {
        uiState.resolvedMetadata?.let { meta ->
          Column(modifier = Modifier.fillMaxWidth().testTag("home_inline_preview_section")) {
            Spacer(modifier = Modifier.height(18.dp))

            // Video Preview Card
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(22.dp),
              colors =
                CardDefaults.cardColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Column {
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .aspectRatio(16f / 9f)
                      .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                      .background(Color(0xFF1A1A20)),
                  contentAlignment = Alignment.Center,
                ) {
                  if (!meta.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                      model = meta.thumbnailUrl,
                      contentDescription = meta.title,
                      modifier = Modifier.fillMaxSize(),
                      contentScale = ContentScale.Crop,
                    )
                  } else {
                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .background(
                            Brush.linearGradient(
                              listOf(Color(0xFF281517), Color(0xFF16161B))
                            )
                          ),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(52.dp),
                      )
                    }
                  }

                  Box(
                    modifier =
                      Modifier.fillMaxSize()
                        .background(
                          Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                          )
                        )
                  )

                  Icon(
                    imageVector = Icons.Rounded.PlayCircle,
                    contentDescription = "Preview Video",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(48.dp),
                  )

                  Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary,
                  ) {
                    Text(
                      text = meta.platform.displayName,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      style = MaterialTheme.typography.labelSmall,
                      color = Color.White,
                    )
                  }

                  if (meta.durationMs > 0L) {
                    Surface(
                      modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                      shape = RoundedCornerShape(8.dp),
                      color = Color.Black.copy(alpha = 0.75f),
                    ) {
                      Text(
                        text = FormatUtils.formatDuration(meta.durationMs),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                      )
                    }
                  }
                }

                Column(modifier = Modifier.padding(16.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = meta.title,
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenFullPreview) {
                      Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Full Preview",
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Expand", style = MaterialTheme.typography.labelMedium)
                    }
                  }

                  Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = SuccessGreen.copy(alpha = 0.1f),
                  ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                      Text(
                        text = meta.statusMessageEn,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = SuccessGreen,
                      )
                      Text(
                        text = meta.statusMessageBn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }

            if (meta.qualities.isNotEmpty()) {
              Spacer(modifier = Modifier.height(16.dp))

              // Download Options Section
              Row(
                modifier = Modifier.fillMaxWidth().testTag("download_options_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Rounded.HighQuality,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Download Options",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                }
                Text(
                  text = "${meta.qualities.size} available",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Spacer(modifier = Modifier.height(10.dp))

              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                meta.qualities.forEach { quality ->
                  val matching =
                    existingDownloads.firstOrNull {
                      it.url == quality.downloadUrl &&
                        it.resolution == quality.resolution &&
                        it.status != DownloadStatus.CANCELLED
                    }
                  val sizeText =
                    if (quality.fileSizeBytes > 0L) FormatUtils.formatBytes(quality.fileSizeBytes)
                    else "Available size"
                  val isPreferred =
                    settings.defaultQuality.targetHeight == quality.height && quality.height > 0

                  Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors =
                      CardDefaults.cardColors(
                        containerColor =
                          if (isPreferred)
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                          else MaterialTheme.colorScheme.surfaceContainerLow
                      ),
                    border =
                      BorderStroke(
                        1.dp,
                        if (isPreferred) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outlineVariant,
                      ),
                  ) {
                    Row(
                      modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                          ) {
                            Text(
                              text = quality.format,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                              style = MaterialTheme.typography.labelMedium,
                              color = MaterialTheme.colorScheme.primary,
                              fontWeight = FontWeight.Bold,
                            )
                          }
                          Spacer(modifier = Modifier.width(8.dp))
                          Text(
                            text = quality.resolution,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                          )
                          if (isPreferred) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                              shape = RoundedCornerShape(6.dp),
                              color = MaterialTheme.colorScheme.primary,
                            ) {
                              Text(
                                text = "Default",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                              )
                            }
                          }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                          text =
                            buildString {
                              append(sizeText)
                              if (quality.width > 0 && quality.height > 0) {
                                append(" • ${quality.width}x${quality.height}")
                              }
                              if (quality.supportsRange) {
                                append(" • Resume OK")
                              }
                            },
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }

                      Spacer(modifier = Modifier.width(10.dp))

                      if (matching != null) {
                        Surface(
                          shape = RoundedCornerShape(12.dp),
                          color = MaterialTheme.colorScheme.surfaceContainer,
                          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                          ) {
                            Icon(
                              imageVector = Icons.Rounded.Check,
                              contentDescription = null,
                              tint = MaterialTheme.colorScheme.primary,
                              modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                              text =
                                matching.status.name.lowercase().replaceFirstChar { it.uppercase() },
                              style = MaterialTheme.typography.labelMedium,
                            )
                          }
                        }
                      } else {
                        Button(
                          onClick = { triggerDownload(meta, quality) },
                          modifier = Modifier.testTag("home_download_quality_${quality.id}"),
                          shape = RoundedCornerShape(12.dp),
                          colors =
                            ButtonDefaults.buttonColors(
                              containerColor = MaterialTheme.colorScheme.primary,
                              contentColor = Color.White,
                            ),
                          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download",
                            modifier = Modifier.size(18.dp),
                          )
                          Spacer(modifier = Modifier.width(6.dp))
                          Text("Download", style = MaterialTheme.typography.labelLarge)
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Error / Compliance Alert Card
      AnimatedVisibility(visible = uiState.error != null) {
        uiState.error?.let { err ->
          Spacer(modifier = Modifier.height(16.dp))
          Card(
            modifier = Modifier.fillMaxWidth().testTag("home_error_card"),
            shape = RoundedCornerShape(18.dp),
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
              ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Rounded.ErrorOutline,
                  contentDescription = "Error",
                  tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text =
                    uiState.detectedPlatformForError?.let { "${it.displayName} Notice" }
                      ?: "Unable to Process Link",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }

              if (!uiState.previewTitleForError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(12.dp))
                      .background(MaterialTheme.colorScheme.surface)
                      .padding(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (!uiState.previewThumbForError.isNullOrBlank()) {
                    AsyncImage(
                      model = uiState.previewThumbForError,
                      contentDescription = uiState.previewTitleForError,
                      modifier = Modifier.size(64.dp, 42.dp).clip(RoundedCornerShape(8.dp)),
                      contentScale = ContentScale.Crop,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = uiState.previewTitleForError,
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (uiState.previewDurationMsForError > 0L) {
                      Text(
                        text = FormatUtils.formatDuration(uiState.previewDurationMsForError),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }

              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = err.messageEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = err.messageBn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))

      // Supported Platforms Section
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Supported Platforms",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "Authorized Only",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        maxItemsInEachRow = 5,
      ) {
        homePlatforms.forEach { item ->
          val isSelected = uiState.selectedPlatformShortcut == item.platform
          Column(
            modifier =
              Modifier.width(68.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onPlatformClick(item.platform) }
                .padding(vertical = 6.dp)
                .testTag("platform_${item.platform.name.lowercase()}"),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box(
              modifier =
                Modifier.size(52.dp)
                  .clip(CircleShape)
                  .background(
                    if (isSelected) item.brandColor else item.brandColor.copy(alpha = 0.12f)
                  )
                  .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) item.brandColor else item.brandColor.copy(alpha = 0.28f),
                    shape = CircleShape,
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = item.badgeText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) Color.White else item.brandColor,
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = item.label,
              style = MaterialTheme.typography.bodySmall,
              fontSize = 11.sp,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
            )
          }
        }
      }

      // Platform info banner when tapped
      AnimatedVisibility(visible = uiState.selectedPlatformShortcut != null) {
        uiState.selectedPlatformShortcut?.let { platform ->
          Spacer(modifier = Modifier.height(10.dp))
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
              Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "${platform.displayName} Adapter Info",
                  style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = platform.complianceNoteEn,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = platform.complianceNoteBn,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))

      // Authorized Open-Access Sample Streams
      Text(
        text = "Authorized Open-Access Sources",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Supports direct MP4/WebM links, Internet Archive, and Wikimedia Commons.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        openAccessSamples.forEachIndexed { idx, sample ->
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onProcessUrl(sample.url) }
                .testTag("sample_source_$idx"),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(
                    text = sample.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = sample.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              Spacer(modifier = Modifier.width(8.dp))
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Text(
                  text = sample.badge,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }
  }
}
