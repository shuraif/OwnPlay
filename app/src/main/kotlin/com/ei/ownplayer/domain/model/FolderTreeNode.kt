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

sealed interface FolderTreeEntry {
    val name: String
    val dateAddedSec: Long
    val videoCount: Int
    val totalSizeBytes: Long

    data class Folder(val node: FolderTreeNode) : FolderTreeEntry {
        override val name: String get() = node.name
        override val dateAddedSec: Long get() = node.newestDateAddedSec
        override val videoCount: Int get() = node.videoCount
        override val totalSizeBytes: Long get() = node.totalSizeBytes
    }

    data class Video(val item: VideoItem) : FolderTreeEntry {
        override val name: String get() = item.name
        override val dateAddedSec: Long get() = item.dateAddedSec
        override val videoCount: Int get() = 1
        override val totalSizeBytes: Long get() = item.sizeBytes
    }
}
