package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadEntity
import com.example.model.SortOrder
import com.example.ui.viewmodel.FinishedUiState
import com.example.util.FormatUtils

@Composable
fun FinishedScreen(
  downloads: List<DownloadEntity>,
  uiState: FinishedUiState,
  onSearchQueryChanged: (String) -> Unit,
  onSortOrderChanged: (SortOrder) -> Unit,
  onToggleGridView: () -> Unit,
  onPlayVideo: (DownloadEntity) -> Unit,
  onRenameVideo: (DownloadEntity, String) -> Unit,
  onDeleteVideo: (DownloadEntity) -> Unit,
  onGetShareUri: (DownloadEntity) -> android.net.Uri?,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  var showSortMenu by remember { mutableStateOf(false) }
  var deleteTarget by remember { mutableStateOf<DownloadEntity?>(null) }
  var renameTarget by remember { mutableStateOf<DownloadEntity?>(null) }
  var detailsTarget by remember { mutableStateOf<DownloadEntity?>(null) }

  // Lightweight inline mini-player controller for direct Play/Pause preview inside library
  var inlinePlayingEntity by remember { mutableStateOf<DownloadEntity?>(null) }
  var inlineIsPlaying by remember { mutableStateOf(false) }
  val inlinePlayer = remember { ExoPlayer.Builder(context).build() }

  DisposableEffect(inlinePlayer) {
    val listener =
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          inlineIsPlaying = isPlaying
        }
      }
    inlinePlayer.addListener(listener)
    onDispose {
      inlinePlayer.removeListener(listener)
      inlinePlayer.release()
    }
  }

  fun toggleInlinePlayPause(entity: DownloadEntity) {
    val path = entity.filePath ?: return
    if (inlinePlayingEntity?.id == entity.id) {
      if (inlinePlayer.isPlaying) {
        inlinePlayer.pause()
      } else {
        inlinePlayer.play()
      }
    } else {
      val uri =
        if (path.startsWith("content://")) android.net.Uri.parse(path)
        else android.net.Uri.fromFile(java.io.File(path))
      inlinePlayer.setMediaItem(MediaItem.fromUri(uri))
      inlinePlayer.prepare()
      inlinePlayer.playWhenReady = true
      inlinePlayingEntity = entity
    }
  }

  fun shareVideo(entity: DownloadEntity) {
    val shareUri = onGetShareUri(entity) ?: return
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "video/*"
        putExtra(Intent.EXTRA_STREAM, shareUri)
        putExtra(Intent.EXTRA_SUBJECT, entity.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(shareIntent, "Share Video"))
  }

  Column(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth().widthIn(max = 680.dp).padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
      // Header + Storage Info + View/Sort Buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Downloaded Library",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          uiState.storageStats?.let { stats ->
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text =
                  "${downloads.size} videos • ${FormatUtils.formatBytes(stats.availableBytes)} free",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onToggleGridView,
            modifier = Modifier.testTag("toggle_grid_list_button"),
          ) {
            Icon(
              imageVector =
                if (uiState.isGridView) Icons.AutoMirrored.Rounded.ViewList
                else Icons.Rounded.GridView,
              contentDescription = if (uiState.isGridView) "Switch to List View" else "Switch to Grid View",
            )
          }

          Box {
            IconButton(
              onClick = { showSortMenu = true },
              modifier = Modifier.testTag("sort_menu_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Sort,
                contentDescription = "Sort Videos",
              )
            }
            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
              SortOrder.entries.forEach { order ->
                DropdownMenuItem(
                  text = { Text(order.label) },
                  trailingIcon = {
                    if (uiState.sortOrder == order) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                  },
                  onClick = {
                    onSortOrderChanged(order)
                    showSortMenu = false
                  },
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Search Box
      OutlinedTextField(
        value = uiState.searchQuery,
        onValueChange = onSearchQueryChanged,
        modifier = Modifier.fillMaxWidth().testTag("finished_search_input"),
        placeholder = { Text("Search downloaded videos") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
        trailingIcon = {
          if (uiState.searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchQueryChanged("") }) {
              Icon(Icons.Rounded.Close, contentDescription = "Clear Search")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
          ),
      )

      // Active inline Play/Pause bar if user toggled preview playback
      inlinePlayingEntity?.let { active ->
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = { toggleInlinePlayPause(active) },
              modifier = Modifier.testTag("mini_player_play_pause"),
            ) {
              Icon(
                imageVector = if (inlineIsPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (inlineIsPlaying) "Pause" else "Play",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = active.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (inlineIsPlaying) "Playing audio preview" else "Paused",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = {
                inlinePlayer.pause()
                inlinePlayingEntity = null
                onPlayVideo(active)
              }
            ) {
              Icon(
                imageVector = Icons.Rounded.Fullscreen,
                contentDescription = "Open Full Video Player",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            IconButton(
              onClick = {
                inlinePlayer.stop()
                inlinePlayingEntity = null
              }
            ) {
              Icon(Icons.Rounded.Close, contentDescription = "Close Mini Player")
            }
          }
        }
      }
    }

    if (downloads.isEmpty()) {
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
            contentDescription = "No finished downloads",
            modifier = Modifier.size(180.dp).clip(RoundedCornerShape(24.dp)),
            contentScale = ContentScale.Fit,
          )
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text =
              if (uiState.searchQuery.isBlank()) "No Downloaded Videos Yet"
              else "No Matching Videos",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text =
              if (uiState.searchQuery.isBlank())
                "Completed videos will appear here automatically ready for offline playback."
              else "Try a different search keyword.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
    } else if (uiState.isGridView) {
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 165.dp),
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(downloads, key = { it.id }) { item ->
          FinishedVideoGridCard(
            item = item,
            isInlinePlaying = inlinePlayingEntity?.id == item.id && inlineIsPlaying,
            onPlay = {
              inlinePlayer.pause()
              onPlayVideo(item)
            },
            onToggleQuickPlayPause = { toggleInlinePlayPause(item) },
            onShare = { shareVideo(item) },
            onRename = { renameTarget = item },
            onDetails = { detailsTarget = item },
            onDelete = { deleteTarget = item },
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        items(downloads, key = { it.id }) { item ->
          FinishedVideoListCard(
            item = item,
            isInlinePlaying = inlinePlayingEntity?.id == item.id && inlineIsPlaying,
            onPlay = {
              inlinePlayer.pause()
              onPlayVideo(item)
            },
            onToggleQuickPlayPause = { toggleInlinePlayPause(item) },
            onShare = { shareVideo(item) },
            onRename = { renameTarget = item },
            onDetails = { detailsTarget = item },
            onDelete = { deleteTarget = item },
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
          )
        }
      }
    }
  }

  // Delete Confirmation Dialog
  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete Video?") },
      text = {
        Text(
          "This will permanently delete \"${target.title}\" from your device storage and download library."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (inlinePlayingEntity?.id == target.id) {
              inlinePlayer.stop()
              inlinePlayingEntity = null
            }
            onDeleteVideo(target)
            deleteTarget = null
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = Color.White,
            ),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
      },
    )
  }

  // Rename Dialog
  renameTarget?.let { target ->
    var editedTitle by remember(target.id) { mutableStateOf(target.title) }
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename Video") },
      text = {
        OutlinedTextField(
          value = editedTitle,
          onValueChange = { editedTitle = it },
          singleLine = true,
          label = { Text("Video title") },
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRenameVideo(target, editedTitle)
            renameTarget = null
          },
          enabled = editedTitle.isNotBlank(),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
      },
    )
  }

  // Video Details Dialog
  detailsTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { detailsTarget = null },
      title = { Text("Video Details") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          DetailRow("Title", target.title)
          DetailRow("Format", "${target.format} • ${target.resolution}")
          DetailRow("File Size", FormatUtils.formatBytes(target.fileSize))
          if (target.durationMs > 0L) {
            DetailRow("Duration", FormatUtils.formatDuration(target.durationMs))
          }
          DetailRow("Source", target.sourcePlatform)
          DetailRow("Downloaded", FormatUtils.formatDate(target.completedAt ?: target.createdAt))
          DetailRow("Location", target.filePath ?: "Unavailable")
        }
      },
      confirmButton = {
        TextButton(onClick = { detailsTarget = null }) { Text("Close") }
      },
    )
  }
}

@Composable
private fun DetailRow(label: String, value: String) {
  Column {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun FinishedVideoListCard(
  item: DownloadEntity,
  isInlinePlaying: Boolean,
  onPlay: () -> Unit,
  onToggleQuickPlayPause: () -> Unit,
  onShare: () -> Unit,
  onRename: () -> Unit,
  onDetails: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Card(
    modifier = modifier.clickable(onClick = onPlay).testTag("finished_card_${item.id}"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(width = 112.dp, height = 74.dp)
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
        Box(
          modifier =
            Modifier.size(34.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Play Video",
            tint = Color.White,
            modifier = Modifier.size(20.dp),
          )
        }
        if (item.durationMs > 0L) {
          Surface(
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.75f),
          ) {
            Text(
              text = FormatUtils.formatDuration(item.durationMs),
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
            )
          }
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
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "${item.format} ${item.resolution} • ${FormatUtils.formatBytes(item.fileSize)}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = FormatUtils.formatDate(item.completedAt ?: item.createdAt),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        FilledIconButton(
          onClick = onToggleQuickPlayPause,
          modifier = Modifier.size(38.dp).testTag("quick_play_pause_${item.id}"),
          colors =
            IconButtonDefaults.filledIconButtonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
          Icon(
            imageVector = if (isInlinePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isInlinePlaying) "Pause Video" else "Play Video",
            modifier = Modifier.size(20.dp),
          )
        }

        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.testTag("finished_menu_${item.id}"),
          ) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "More Actions")
          }
          VideoActionsMenu(
            expanded = menuExpanded,
            isInlinePlaying = isInlinePlaying,
            onDismiss = { menuExpanded = false },
            onPlay = onPlay,
            onTogglePause = onToggleQuickPlayPause,
            onShare = onShare,
            onRename = onRename,
            onDetails = onDetails,
            onDelete = onDelete,
          )
        }
      }
    }
  }
}

@Composable
private fun FinishedVideoGridCard(
  item: DownloadEntity,
  isInlinePlaying: Boolean,
  onPlay: () -> Unit,
  onToggleQuickPlayPause: () -> Unit,
  onShare: () -> Unit,
  onRename: () -> Unit,
  onDetails: () -> Unit,
  onDelete: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Card(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay).testTag("finished_grid_card_${item.id}"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column {
      Box(
        modifier =
          Modifier.fillMaxWidth().aspectRatio(16f / 10f).background(Color(0xFF1A1A20)),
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

        Surface(
          modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
          shape = RoundedCornerShape(6.dp),
          color = MaterialTheme.colorScheme.primary,
        ) {
          Text(
            text = item.resolution,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
          )
        }

        if (item.durationMs > 0L) {
          Surface(
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.75f),
          ) {
            Text(
              text = FormatUtils.formatDuration(item.durationMs),
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
            )
          }
        }
      }

      Column(modifier = Modifier.padding(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Box {
            IconButton(
              onClick = { menuExpanded = true },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Actions",
                modifier = Modifier.size(18.dp),
              )
            }
            VideoActionsMenu(
              expanded = menuExpanded,
              isInlinePlaying = isInlinePlaying,
              onDismiss = { menuExpanded = false },
              onPlay = onPlay,
              onTogglePause = onToggleQuickPlayPause,
              onShare = onShare,
              onRename = onRename,
              onDetails = onDetails,
              onDelete = onDelete,
            )
          }
        }
        Text(
          text = FormatUtils.formatBytes(item.fileSize),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun VideoActionsMenu(
  expanded: Boolean,
  isInlinePlaying: Boolean,
  onDismiss: () -> Unit,
  onPlay: () -> Unit,
  onTogglePause: () -> Unit,
  onShare: () -> Unit,
  onRename: () -> Unit,
  onDetails: () -> Unit,
  onDelete: () -> Unit,
) {
  DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
    DropdownMenuItem(
      text = { Text("Play Video") },
      leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
      onClick = {
        onDismiss()
        onPlay()
      },
    )
    DropdownMenuItem(
      text = { Text(if (isInlinePlaying) "Pause Video" else "Quick Play / Pause") },
      leadingIcon = {
        Icon(
          if (isInlinePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = null,
        )
      },
      onClick = {
        onDismiss()
        onTogglePause()
      },
    )
    DropdownMenuItem(
      text = { Text("Share Video") },
      leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
      onClick = {
        onDismiss()
        onShare()
      },
    )
    DropdownMenuItem(
      text = { Text("Rename Video") },
      leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
      onClick = {
        onDismiss()
        onRename()
      },
    )
    DropdownMenuItem(
      text = { Text("View Video Details") },
      leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
      onClick = {
        onDismiss()
        onDetails()
      },
    )
    DropdownMenuItem(
      text = { Text("Delete Video", color = MaterialTheme.colorScheme.error) },
      leadingIcon = {
        Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
      },
      onClick = {
        onDismiss()
        onDelete()
      },
    )
  }
}
