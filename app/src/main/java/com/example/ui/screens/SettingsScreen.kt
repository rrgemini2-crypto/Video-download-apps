package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.storage.StorageStats
import com.example.model.AppSettings
import com.example.model.DarkModeOption
import com.example.model.DefaultQualityOption
import com.example.model.DownloadLocationOption
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  settings: AppSettings,
  storageStats: StorageStats?,
  onSetDefaultQuality: (DefaultQualityOption) -> Unit,
  onSetDownloadLocation: (DownloadLocationOption) -> Unit,
  onSetMaxConcurrent: (Int) -> Unit,
  onSetWifiOnly: (Boolean) -> Unit,
  onSetBackgroundDownload: (Boolean) -> Unit,
  onSetDarkMode: (DarkModeOption) -> Unit,
  onClearHistory: (Boolean) -> Unit,
  onClearCache: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  var showQualityDialog by remember { mutableStateOf(false) }
  var showLocationDialog by remember { mutableStateOf(false) }
  var showDarkModeDialog by remember { mutableStateOf(false) }
  var showClearHistoryDialog by remember { mutableStateOf(false) }

  var notificationGranted by remember {
    mutableStateOf(
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        true
      }
    )
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      notificationGranted = granted
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Settings", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("settings_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Download Preferences
      item {
        SettingsSectionCard(title = "Download Preferences") {
          SettingsActionRow(
            icon = Icons.Rounded.HighQuality,
            title = "Default Download Quality",
            subtitle = settings.defaultQuality.label,
            onClick = { showQualityDialog = true },
            modifier = Modifier.testTag("setting_default_quality"),
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          SettingsActionRow(
            icon = Icons.Rounded.Folder,
            title = "Download Location",
            subtitle = settings.downloadLocation.label,
            onClick = { showLocationDialog = true },
            modifier = Modifier.testTag("setting_download_location"),
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Max Simultaneous Downloads", style = MaterialTheme.typography.titleSmall)
              Text(
                text = "Up to ${settings.maxSimultaneousDownloads} active streams",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              FilledTonalIconButton(
                onClick = { onSetMaxConcurrent(settings.maxSimultaneousDownloads - 1) },
                enabled = settings.maxSimultaneousDownloads > 1,
                modifier = Modifier.testTag("setting_concurrency_minus"),
              ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
              }
              Text(
                text = "${settings.maxSimultaneousDownloads}",
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              FilledTonalIconButton(
                onClick = { onSetMaxConcurrent(settings.maxSimultaneousDownloads + 1) },
                enabled = settings.maxSimultaneousDownloads < 5,
                modifier = Modifier.testTag("setting_concurrency_plus"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase")
              }
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          SettingsToggleRow(
            icon = Icons.Rounded.Wifi,
            title = "Wi-Fi Only Downloads",
            subtitle = "Pause or queue downloads on mobile data",
            checked = settings.wifiOnlyDownloads,
            onCheckedChange = onSetWifiOnly,
            modifier = Modifier.testTag("setting_wifi_only"),
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          SettingsToggleRow(
            icon = Icons.Rounded.Sync,
            title = "Background Download Service",
            subtitle = "Continue downloading via persistent foreground notification",
            checked = settings.backgroundDownloadsEnabled,
            onCheckedChange = onSetBackgroundDownload,
            modifier = Modifier.testTag("setting_background_download"),
          )
        }
      }

      // Appearance & Permissions
      item {
        SettingsSectionCard(title = "Appearance & Permissions") {
          SettingsActionRow(
            icon = Icons.Rounded.DarkMode,
            title = "Theme Mode",
            subtitle = settings.darkMode.label,
            onClick = { showDarkModeDialog = true },
            modifier = Modifier.testTag("setting_dark_mode"),
          )
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                  imageVector = Icons.Rounded.Notifications,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                  Text("Download Notifications", style = MaterialTheme.typography.titleSmall)
                  Text(
                    text = if (notificationGranted) "Granted" else "Permission needed for alerts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (!notificationGranted) {
                OutlinedButton(
                  onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                ) {
                  Text("Allow")
                }
              }
            }
          }
        }
      }

      // Storage Management
      item {
        SettingsSectionCard(title = "Storage & Cleanup") {
          storageStats?.let { stats ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = "${FormatUtils.formatBytes(stats.availableBytes)} Available",
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text =
                    "Library: ${FormatUtils.formatBytes(stats.vaultUsedBytes)} • Cache: ${FormatUtils.formatBytes(stats.cacheBytes)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }

          SettingsActionRow(
            icon = Icons.Rounded.CleaningServices,
            title = "Clear Cache",
            subtitle =
              storageStats?.let { "Currently ${FormatUtils.formatBytes(it.cacheBytes)}" }
                ?: "Remove temporary image & staging cache",
            onClick = onClearCache,
            modifier = Modifier.testTag("setting_clear_cache"),
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          SettingsActionRow(
            icon = Icons.Rounded.DeleteSweep,
            title = "Clear Completed History",
            subtitle = "Remove completed records from library",
            onClick = { showClearHistoryDialog = true },
            modifier = Modifier.testTag("setting_clear_history"),
          )
        }
      }

      // App Information
      item {
        SettingsSectionCard(title = "About ClipVault") {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Rounded.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "ClipVault Video Downloader",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text =
                  "Built with Jetpack Compose, Room, WorkManager Foreground Service, MediaStore, and Media3 ExoPlayer. Supports authorized direct MP4/WebM streams and open-access media archives.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }

  // Quality Picker Dialog
  if (showQualityDialog) {
    AlertDialog(
      onDismissRequest = { showQualityDialog = false },
      title = { Text("Default Download Quality") },
      text = {
        Column {
          DefaultQualityOption.entries.forEach { opt ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    onSetDefaultQuality(opt)
                    showQualityDialog = false
                  }
                  .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = settings.defaultQuality == opt,
                onClick = {
                  onSetDefaultQuality(opt)
                  showQualityDialog = false
                },
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(opt.label, style = MaterialTheme.typography.bodyLarge)
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showQualityDialog = false }) { Text("Close") } },
    )
  }

  // Download Location Dialog
  if (showLocationDialog) {
    AlertDialog(
      onDismissRequest = { showLocationDialog = false },
      title = { Text("Download Location") },
      text = {
        Column {
          DownloadLocationOption.entries.forEach { opt ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    onSetDownloadLocation(opt)
                    showLocationDialog = false
                  }
                  .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = settings.downloadLocation == opt,
                onClick = {
                  onSetDownloadLocation(opt)
                  showLocationDialog = false
                },
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(opt.label, style = MaterialTheme.typography.titleSmall)
                Text(
                  opt.description,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showLocationDialog = false }) { Text("Close") } },
    )
  }

  // Dark Mode Dialog
  if (showDarkModeDialog) {
    AlertDialog(
      onDismissRequest = { showDarkModeDialog = false },
      title = { Text("Theme Mode") },
      text = {
        Column {
          DarkModeOption.entries.forEach { opt ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    onSetDarkMode(opt)
                    showDarkModeDialog = false
                  }
                  .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = settings.darkMode == opt,
                onClick = {
                  onSetDarkMode(opt)
                  showDarkModeDialog = false
                },
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(opt.label, style = MaterialTheme.typography.bodyLarge)
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showDarkModeDialog = false }) { Text("Close") } },
    )
  }

  // Clear Completed History Dialog
  if (showClearHistoryDialog) {
    AlertDialog(
      onDismissRequest = { showClearHistoryDialog = false },
      title = { Text("Clear Completed History") },
      text = {
        Text("Do you want to remove only the database history entries, or also delete the saved video files?")
      },
      confirmButton = {
        Button(
          onClick = {
            onClearHistory(true)
            showClearHistoryDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Delete Files Too")
        }
      },
      dismissButton = {
        Row {
          TextButton(
            onClick = {
              onClearHistory(false)
              showClearHistoryDialog = false
            }
          ) {
            Text("History Only")
          }
          TextButton(onClick = { showClearHistoryDialog = false }) { Text("Cancel") }
        }
      },
    )
  }
}

@Composable
private fun SettingsSectionCard(
  title: String,
  content: @Composable () -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
    )
    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Column { content() }
    }
  }
}

@Composable
private fun SettingsActionRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SettingsToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
      Spacer(modifier = Modifier.width(12.dp))
      Column {
        Text(text = title, style = MaterialTheme.typography.titleSmall)
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Spacer(modifier = Modifier.width(10.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = Color.White,
          checkedTrackColor = MaterialTheme.colorScheme.primary,
        ),
    )
  }
}
