package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadEntity
import com.example.model.AppSettings
import com.example.model.DownloadStatus
import com.example.ui.theme.WarningAmber
import com.example.util.FormatUtils

@Composable
fun ProgressScreen(
  activeDownloads: List<DownloadEntity>,
  settings: AppSettings,
  onPause: (String) -> Unit,
  onResume: (String) -> Unit,
  onRetry: (String) -> Unit,
  onCancel: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth().widthIn(max = 620.dp).padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text(
            text = "Active Downloads",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text =
              "Max ${settings.maxSimultaneousDownloads} simultaneous" +
                if (settings.wifiOnlyDownloads) " • Wi-Fi Only" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text = "${activeDownloads.size} Tasks",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }
    }

    if (activeDownloads.isEmpty()) {
      Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.widthIn(max = 360.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_empty_vault),
            contentDescription = "No active downloads",
            modifier = Modifier.size(180.dp).clip(RoundedCornerShape(24.dp)),
            contentScale = ContentScale.Fit,
          )
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = stringResource(R.string.no_active_downloads),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Paste a supported video URL on the Home tab to start downloading.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        items(activeDownloads, key = { it.id }) { item ->
          ActiveDownloadCard(
            item = item,
            onPause = { onPause(item.id) },
            onResume = { onResume(item.id) },
            onRetry = { onRetry(item.id) },
            onCancel = { onCancel(item.id) },
            modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ActiveDownloadCard(
  item: DownloadEntity,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onRetry: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val animatedProgress by
    animateFloatAsState(
      targetValue = (item.progress / 100f).coerceIn(0f, 1f),
      label = "download_progress_${item.id}",
    )

  Card(
    modifier = modifier.testTag("progress_card_${item.id}"),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        // Thumbnail
        Box(
          modifier =
            Modifier.size(width = 88.dp, height = 62.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0xFF1A1A20)),
          contentAlignment = Alignment.Center,
        ) {
          if (!item.thumbnail.isNullOrBlank()) {
            AsyncImage(
              model = item.thumbnail,
              contentDescription = item.title,
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop,
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.Movie,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.7f),
            )
          }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            ) {
              Text(
                text = "${item.format} ${item.resolution}",
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            StatusBadge(status = item.status)
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Progress bar
      if (item.status == DownloadStatus.DOWNLOADING && item.fileSize <= 0L) {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(99.dp)),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.outlineVariant,
          strokeCap = StrokeCap.Round,
        )
      } else {
        LinearProgressIndicator(
          progress = { animatedProgress },
          modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(99.dp)),
          color =
            if (item.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.outlineVariant,
          strokeCap = StrokeCap.Round,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Size, Percentage, Speed, Remaining Time
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val totalText =
          if (item.fileSize > 0L) FormatUtils.formatBytes(item.fileSize) else "Unknown"
        Text(
          text = "${FormatUtils.formatBytes(item.downloadedBytes)} / $totalText",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "${item.progress}%",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (item.status == DownloadStatus.DOWNLOADING) {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = FormatUtils.formatSpeed(item.downloadSpeed),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = FormatUtils.formatEta(item.etaSeconds),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Bilingual error / notice banner
      if (!item.errorMessageEn.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        ) {
          Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
            Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = item.errorMessageEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (!item.errorMessageBn.isNullOrBlank()) {
                Text(
                  text = item.errorMessageBn,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Controls Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        when (item.status) {
          DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
            OutlinedButton(
              onClick = onPause,
              modifier = Modifier.weight(1f).testTag("pause_${item.id}"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Pause,
                contentDescription = "Pause",
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Pause")
            }
          }
          DownloadStatus.PAUSED -> {
            Button(
              onClick = onResume,
              modifier = Modifier.weight(1f).testTag("resume_${item.id}"),
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = Color.White,
                ),
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Resume",
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Resume")
            }
          }
          DownloadStatus.FAILED -> {
            Button(
              onClick = onRetry,
              modifier = Modifier.weight(1f).testTag("retry_${item.id}"),
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = Color.White,
                ),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Retry",
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Retry")
            }
          }
          else -> Unit
        }

        FilledTonalIconButton(
          onClick = onCancel,
          modifier = Modifier.size(48.dp).testTag("cancel_${item.id}"),
          colors =
            IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainer,
              contentColor = MaterialTheme.colorScheme.error,
            ),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Cancel Download",
          )
        }
      }
    }
  }
}

@Composable
private fun StatusBadge(status: DownloadStatus) {
  val (label, bg, fg) =
    when (status) {
      DownloadStatus.DOWNLOADING ->
        Triple("Downloading", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
      DownloadStatus.QUEUED ->
        Triple("Queued", MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurfaceVariant)
      DownloadStatus.PAUSED ->
        Triple("Paused", WarningAmber.copy(alpha = 0.14f), WarningAmber)
      DownloadStatus.FAILED ->
        Triple("Failed", MaterialTheme.colorScheme.error.copy(alpha = 0.12f), MaterialTheme.colorScheme.error)
      else ->
        Triple(status.name, MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurface)
    }

  Surface(shape = RoundedCornerShape(6.dp), color = bg) {
    Text(
      text = label,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      style = MaterialTheme.typography.labelSmall,
      color = fg,
    )
  }
}
