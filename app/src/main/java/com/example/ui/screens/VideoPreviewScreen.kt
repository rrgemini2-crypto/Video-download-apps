package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.local.DownloadEntity
import com.example.model.AppSettings
import com.example.model.DownloadStatus
import com.example.model.VideoMetadata
import com.example.model.VideoQualityOption
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPreviewScreen(
  metadata: VideoMetadata?,
  existingDownloads: List<DownloadEntity>,
  settings: AppSettings,
  onDownloadQuality: (VideoMetadata, VideoQualityOption) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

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

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Video Preview", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("preview_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back",
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
          ),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (metadata == null) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        Text("No video metadata loaded.", style = MaterialTheme.typography.bodyLarge)
      }
      return@Scaffold
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      item {
        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp)) {
          // Video Preview Card (Screenshot 1 inspired)
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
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
                if (!metadata.thumbnailUrl.isNullOrBlank()) {
                  AsyncImage(
                    model = metadata.thumbnailUrl,
                    contentDescription = metadata.title,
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
                      modifier = Modifier.size(56.dp),
                    )
                  }
                }

                // Gradient scrim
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
                  modifier = Modifier.size(52.dp),
                )

                // Source Badge
                Surface(
                  modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.primary,
                ) {
                  Text(
                    text = metadata.sourceName,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                  )
                }

                // Duration Pill
                if (metadata.durationMs > 0L) {
                  Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.75f),
                  ) {
                    Text(
                      text = FormatUtils.formatDuration(metadata.durationMs),
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      style = MaterialTheme.typography.labelMedium,
                      color = Color.White,
                    )
                  }
                }
              }

              Column(modifier = Modifier.padding(16.dp)) {
                Text(
                  text = metadata.title,
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = metadata.sourceUrl,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(18.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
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
                text = "Available Formats & Qualities",
                style = MaterialTheme.typography.titleMedium,
              )
            }
            Text(
              text = "${metadata.qualities.size} found",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      items(metadata.qualities, key = { it.id }) { quality ->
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
          modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
          shape = RoundedCornerShape(16.dp),
          colors =
            CardDefaults.cardColors(
              containerColor =
                if (isPreferred) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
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
                      append(" • Resume supported")
                    }
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            Spacer(modifier = Modifier.width(12.dp))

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
                    text = matching.status.name.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelMedium,
                  )
                }
              }
            } else {
              Button(
                onClick = { triggerDownload(metadata, quality) },
                modifier = Modifier.testTag("download_quality_${quality.id}"),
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
