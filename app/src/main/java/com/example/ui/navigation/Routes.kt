package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable data object HomeRoute

@Serializable data object ProgressRoute

@Serializable data object FinishedRoute

@Serializable data object VideoPreviewRoute

@Serializable data class VideoPlayerRoute(val downloadId: String)

@Serializable data object SettingsRoute
