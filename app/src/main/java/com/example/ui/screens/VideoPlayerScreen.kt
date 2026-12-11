package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.ClipVaultApplication
import com.example.data.local.DownloadEntity
import com.example.util.FormatUtils
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val speedOptions = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)

@Composable
fun VideoPlayerScreen(
  initialDownloadId: String,
  playlist: List<DownloadEntity>,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val app = context.applicationContext as ClipVaultApplication
  val activity = context as? Activity
  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

  val initialIndex =
    remember(initialDownloadId, playlist) {
      playlist.indexOfFirst { it.id == initialDownloadId }.coerceAtLeast(0)
    }
  var currentIndex by remember { mutableIntStateOf(initialIndex) }
  val currentVideo = playlist.getOrNull(currentIndex)

  var isPlaying by remember { mutableStateOf(true) }
  var currentPositionMs by remember { mutableLongStateOf(0L) }
  var totalDurationMs by remember { mutableLongStateOf(0L) }
  var isFullscreenLandscape by remember { mutableStateOf(false) }
  var showControls by remember { mutableStateOf(true) }
  var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
  var showSpeedMenu by remember { mutableStateOf(false) }
  var isUserSeeking by remember { mutableStateOf(false) }
  var seekPreviewMs by remember { mutableLongStateOf(0L) }

  val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
  var volumeRatio by remember {
    mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVol.toFloat())
  }
  var brightnessRatio by remember {
    val current = activity?.window?.attributes?.screenBrightness ?: -1f
    mutableFloatStateOf(if (current in 0f..1f) current else 0.55f)
  }
  var gestureOverlayText by remember { mutableStateOf<String?>(null) }

  val exoPlayer = remember {
    ExoPlayer.Builder(context).build().apply { playWhenReady = true }
  }

  fun restoreSystemUiAndOrientation() {
    activity?.let { act ->
      act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
      controller.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  fun applyFullscreen(landscape: Boolean) {
    isFullscreenLandscape = landscape
    activity?.let { act ->
      act.requestedOrientation =
        if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
      controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      if (landscape) {
        controller.hide(WindowInsetsCompat.Type.systemBars())
      } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  BackHandler {
    if (isFullscreenLandscape) {
      applyFullscreen(false)
    } else {
      restoreSystemUiAndOrientation()
      onBack()
    }
  }

  // Load media item & resume from saved position
  LaunchedEffect(currentVideo?.id) {
    val video = currentVideo ?: return@LaunchedEffect
    val path = video.filePath ?: return@LaunchedEffect
    val uri =
      if (path.startsWith("content://")) Uri.parse(path) else Uri.fromFile(File(path))
    exoPlayer.setMediaItem(MediaItem.fromUri(uri))
    exoPlayer.prepare()
    val savedPos = video.lastPositionMs
    if (savedPos > 1000L && (video.durationMs <= 0L || savedPos < video.durationMs - 3000L)) {
      exoPlayer.seekTo(savedPos)
    }
    exoPlayer.setPlaybackSpeed(playbackSpeed)
    exoPlayer.playWhenReady = true
  }

  // Periodic position polling + saving resume position to Room
  LaunchedEffect(exoPlayer, currentVideo?.id) {
    while (true) {
      if (!isUserSeeking) {
        currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
      }
      totalDurationMs = exoPlayer.duration.coerceAtLeast(0L)
      isPlaying = exoPlayer.isPlaying
      currentVideo?.id?.let { id ->
        if (exoPlayer.currentPosition > 0L) {
          app.repository.updateLastPosition(id, exoPlayer.currentPosition)
        }
      }
      delay(350L)
    }
  }

  // Auto-hide gesture indicator
  LaunchedEffect(gestureOverlayText) {
    if (gestureOverlayText != null) {
      delay(1000L)
      gestureOverlayText = null
    }
  }

  DisposableEffect(exoPlayer) {
    val listener =
      object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
          isPlaying = playing
        }
      }
    exoPlayer.addListener(listener)
    onDispose {
      val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
      currentVideo?.id?.let { id ->
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
          app.repository.updateLastPosition(id, pos)
        }
      }
      exoPlayer.removeListener(listener)
      exoPlayer.release()
      restoreSystemUiAndOrientation()
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black)
        .pointerInput(Unit) {
          detectTapGestures(onTap = { showControls = !showControls })
        }
        .pointerInput(Unit) {
          detectVerticalDragGestures { change, dragAmount ->
            val width = size.width.toFloat().coerceAtLeast(1f)
            val delta = -dragAmount / (size.height.toFloat().coerceAtLeast(1f))
            if (change.position.x < width / 2f) {
              // Left side: brightness control
              brightnessRatio = (brightnessRatio + delta).coerceIn(0.05f, 1.0f)
              activity?.window?.let { win ->
                val lp: WindowManager.LayoutParams = win.attributes
                lp.screenBrightness = brightnessRatio
                win.attributes = lp
              }
              gestureOverlayText = "Brightness ${(brightnessRatio * 100).toInt()}%"
            } else {
              // Right side: volume control
              volumeRatio = (volumeRatio + delta).coerceIn(0f, 1f)
              val targetVol = (volumeRatio * maxVol).toInt().coerceIn(0, maxVol)
              audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
              gestureOverlayText = "Volume ${(volumeRatio * 100).toInt()}%"
            }
          }
        }
  ) {
    AndroidView(
      factory = { ctx ->
        PlayerView(ctx).apply {
          player = exoPlayer
          useController = false
          layoutParams =
            ViewGroup.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
      },
      modifier = Modifier.fillMaxSize(),
    )

    // Gesture feedback pill
    gestureOverlayText?.let { text ->
      Surface(
        modifier = Modifier.align(Alignment.Center),
        shape = RoundedCornerShape(14.dp),
        color = Color.Black.copy(alpha = 0.72f),
      ) {
        Text(
          text = text,
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
          color = Color.White,
          style = MaterialTheme.typography.titleMedium,
        )
      }
    }

    // Player Controls Overlay
    AnimatedVisibility(
      visible = showControls,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                listOf(
                  Color.Black.copy(alpha = 0.72f),
                  Color.Transparent,
                  Color.Black.copy(alpha = 0.8f),
                )
              )
            )
            .safeDrawingPadding()
            .padding(16.dp)
      ) {
        // Top Bar
        Row(
          modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            IconButton(
              onClick = {
                restoreSystemUiAndOrientation()
                onBack()
              },
              modifier = Modifier.testTag("player_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
              )
            }
            Column {
              Text(
                text = currentVideo?.title ?: "Video Player",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (currentVideo != null) {
                Text(
                  text = "${currentVideo.format} ${currentVideo.resolution}",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White.copy(alpha = 0.75f),
                )
              }
            }
          }

          // Playback Speed Selector
          Box {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = Color.White.copy(alpha = 0.16f),
            ) {
              IconButton(
                onClick = { showSpeedMenu = true },
                modifier = Modifier.testTag("player_speed_button"),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = "Playback Speed",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
            DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
              speedOptions.forEach { spd ->
                DropdownMenuItem(
                  text = {
                    Text(
                      text = "${spd}x",
                      fontWeight = if (playbackSpeed == spd) FontWeight.Bold else FontWeight.Normal,
                      color =
                        if (playbackSpeed == spd) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                    )
                  },
                  onClick = {
                    playbackSpeed = spd
                    exoPlayer.setPlaybackSpeed(spd)
                    showSpeedMenu = false
                  },
                )
              }
            }
          }
        }

        // Center Transport Controls
        Row(
          modifier = Modifier.align(Alignment.Center),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
          IconButton(
            onClick = {
              if (currentIndex > 0) {
                currentIndex -= 1
              }
            },
            enabled = currentIndex > 0,
            modifier = Modifier.testTag("player_prev_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipPrevious,
              contentDescription = "Previous Video",
              tint = if (currentIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
              modifier = Modifier.size(34.dp),
            )
          }

          IconButton(
            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) }
          ) {
            Icon(
              imageVector = Icons.Rounded.Replay10,
              contentDescription = "Rewind 10s",
              tint = Color.White,
              modifier = Modifier.size(34.dp),
            )
          }

          IconButton(
            onClick = {
              if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
            },
            modifier =
              Modifier.size(68.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .testTag("player_play_pause_button"),
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = Color.White,
              modifier = Modifier.size(38.dp),
            )
          }

          IconButton(
            onClick = {
              val dur = exoPlayer.duration.coerceAtLeast(0L)
              val nextPos = exoPlayer.currentPosition + 10_000L
              exoPlayer.seekTo(if (dur > 0L) nextPos.coerceAtMost(dur) else nextPos)
            }
          ) {
            Icon(
              imageVector = Icons.Rounded.Forward10,
              contentDescription = "Forward 10s",
              tint = Color.White,
              modifier = Modifier.size(34.dp),
            )
          }

          IconButton(
            onClick = {
              if (currentIndex < playlist.lastIndex) {
                currentIndex += 1
              }
            },
            enabled = currentIndex < playlist.lastIndex,
            modifier = Modifier.testTag("player_next_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipNext,
              contentDescription = "Next Video",
              tint =
                if (currentIndex < playlist.lastIndex) Color.White
                else Color.White.copy(alpha = 0.35f),
              modifier = Modifier.size(34.dp),
            )
          }
        }

        // Bottom Seekbar + Volume + Brightness + Fullscreen
        Column(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
          val displayedPos = if (isUserSeeking) seekPreviewMs else currentPositionMs
          val sliderMax = totalDurationMs.coerceAtLeast(1L).toFloat()

          Slider(
            value = displayedPos.toFloat().coerceIn(0f, sliderMax),
            onValueChange = { value ->
              isUserSeeking = true
              seekPreviewMs = value.toLong()
            },
            onValueChangeFinished = {
              exoPlayer.seekTo(seekPreviewMs)
              currentPositionMs = seekPreviewMs
              isUserSeeking = false
            },
            valueRange = 0f..sliderMax,
            colors =
              SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
              ),
            modifier = Modifier.fillMaxWidth().testTag("player_seekbar"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text =
                "${FormatUtils.formatDuration(displayedPos)} / ${FormatUtils.formatDuration(totalDurationMs)}",
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
              // Quick Brightness Slider/Toggle
              Icon(
                imageVector = Icons.Rounded.BrightnessHigh,
                contentDescription = "Brightness",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp),
              )
              Slider(
                value = brightnessRatio,
                onValueChange = { v ->
                  brightnessRatio = v
                  activity?.window?.let { win ->
                    val lp = win.attributes
                    lp.screenBrightness = v
                    win.attributes = lp
                  }
                },
                modifier = Modifier.width(72.dp).height(28.dp),
                colors =
                  SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                  ),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "Volume",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp),
              )
              Slider(
                value = volumeRatio,
                onValueChange = { v ->
                  volumeRatio = v
                  val targetVol = (v * maxVol).toInt().coerceIn(0, maxVol)
                  audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                },
                modifier = Modifier.width(72.dp).height(28.dp),
                colors =
                  SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                  ),
              )

              Spacer(modifier = Modifier.width(6.dp))
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White.copy(alpha = 0.16f),
              ) {
                Text(
                  text = "${playbackSpeed}x",
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                )
              }

              IconButton(
                onClick = { applyFullscreen(!isFullscreenLandscape) },
                modifier = Modifier.testTag("player_fullscreen_button"),
              ) {
                Icon(
                  imageVector =
                    if (isFullscreenLandscape) Icons.Rounded.FullscreenExit
                    else Icons.Rounded.Fullscreen,
                  contentDescription = "Toggle Fullscreen",
                  tint = Color.White,
                )
              }
            }
          }
        }
      }
    }
  }
}
