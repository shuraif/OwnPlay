package com.ei.ownplayer.domain.model

data class FolderTreeNode(
    val name: String,
    /** Normalized MediaStore relative path, including the trailing slash. */
    val path: String,
    val directFolders: List<VideoFolder>,
    val children: List<FolderTreeNode>,
    val videoCount: Int,
    val newCount: Int,
    val totalSizeBytes: Long,
    val newestDateAddedSec: Long,
) {
    val hasNew: Boolean get() = newCount > 0
}
