package com.ei.ownplayer.feature.library.components

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.ui.graphics.vector.ImageVector
import com.ei.ownplayer.R
import com.ei.ownplayer.domain.model.FolderSortField
import com.ei.ownplayer.domain.model.VideoSortField

@StringRes
fun FolderSortField.labelRes(): Int = when (this) {
    FolderSortField.NAME -> R.string.sort_name
    FolderSortField.DATE_ADDED -> R.string.sort_date_added
    FolderSortField.VIDEO_COUNT -> R.string.sort_video_count
    FolderSortField.TOTAL_SIZE -> R.string.sort_total_size
}

@StringRes
fun VideoSortField.labelRes(): Int = when (this) {
    VideoSortField.NAME -> R.string.sort_name
    VideoSortField.DATE -> R.string.sort_date
    VideoSortField.SIZE -> R.string.sort_size
    VideoSortField.DURATION -> R.string.sort_duration
    VideoSortField.RESOLUTION -> R.string.sort_resolution
    VideoSortField.LAST_PLAYED -> R.string.sort_last_played
}

fun FolderSortField.icon(): ImageVector = when (this) {
    FolderSortField.NAME -> Icons.Filled.SortByAlpha
    FolderSortField.DATE_ADDED -> Icons.Filled.CalendarToday
    FolderSortField.VIDEO_COUNT -> Icons.Filled.Numbers
    FolderSortField.TOTAL_SIZE -> Icons.Filled.Storage
}

fun VideoSortField.icon(): ImageVector = when (this) {
    VideoSortField.NAME -> Icons.Filled.SortByAlpha
    VideoSortField.DATE -> Icons.Filled.CalendarToday
    VideoSortField.SIZE -> Icons.Filled.Storage
    VideoSortField.DURATION -> Icons.Filled.Timer
    VideoSortField.RESOLUTION -> Icons.Filled.HighQuality
    VideoSortField.LAST_PLAYED -> Icons.Filled.History
}
