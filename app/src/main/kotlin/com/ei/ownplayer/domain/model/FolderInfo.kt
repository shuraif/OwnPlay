package com.ei.ownplayer.domain.model

data class FolderInfo(
    val name: String,
    val path: String,
    val videoCount: Int,
    val sizeBytes: Long,
    val newestDateAddedSec: Long,
)
