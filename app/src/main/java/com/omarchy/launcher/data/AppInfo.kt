package com.omarchy.launcher.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

@Immutable
data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap? = null,
)

@Immutable
data class ReminderItem(
    val id: String,
    val text: String,
    val createdAtLabel: String,
)

@Immutable
data class WebAppItem(
    val id: String,
    val name: String,
    val url: String,
)
