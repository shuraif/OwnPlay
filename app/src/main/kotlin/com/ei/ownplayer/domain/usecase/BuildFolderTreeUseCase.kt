package com.ei.ownplayer.domain.usecase

import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.FolderSortField
import com.ei.ownplayer.domain.model.FolderTreeEntry
import com.ei.ownplayer.domain.model.FolderTreeNode
import com.ei.ownplayer.domain.model.SortDirection
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.domain.model.VideoItem
import java.text.Collator
import javax.inject.Inject

/** Reconstructs only video-containing branches from MediaStore relative paths. */
class BuildFolderTreeUseCase @Inject constructor() {
    operator fun invoke(folders: List<VideoFolder>, sort: FolderSort): List<FolderTreeNode> {
        val roots = linkedMapOf<String, MutableNode>()
        folders.forEach { folder ->
            val segments = folder.path.trim('/').split('/').filter(String::isNotBlank)
                .ifEmpty { listOf(folder.name) }
            var siblings = roots
            var path = ""
            var leaf: MutableNode? = null
            segments.forEach { segment ->
                path += "$segment/"
                val node = siblings.getOrPut(segment) { MutableNode(segment, path) }
                leaf = node
                siblings = node.children
            }
            leaf?.directFolders?.add(folder)
        }
        val collator = nameCollator()
        return roots.values.map { it.freeze(sort, collator) }.sortedWith(nodeComparator(sort, collator))
    }

    private fun MutableNode.freeze(sort: FolderSort, collator: Collator): FolderTreeNode {
        val sortedChildren = children.values.map { it.freeze(sort, collator) }
            .sortedWith(nodeComparator(sort, collator))
        val folders = directFolders.sortedWith(folderComparator(sort, collator))
        return FolderTreeNode(
            name = name,
            path = path,
            directFolders = folders,
            children = sortedChildren,
            videoCount = folders.sumOf(VideoFolder::videoCount) + sortedChildren.sumOf(FolderTreeNode::videoCount),
            newCount = folders.sumOf(VideoFolder::newCount) + sortedChildren.sumOf(FolderTreeNode::newCount),
            totalSizeBytes = folders.sumOf(VideoFolder::totalSizeBytes) + sortedChildren.sumOf(FolderTreeNode::totalSizeBytes),
            newestDateAddedSec = maxOf(
                folders.maxOfOrNull(VideoFolder::newestDateAddedSec) ?: 0L,
                sortedChildren.maxOfOrNull(FolderTreeNode::newestDateAddedSec) ?: 0L,
            ),
        )
    }

    private fun nodeComparator(sort: FolderSort, collator: Collator): Comparator<FolderTreeNode> {
        val base = when (sort.field) {
            FolderSortField.NAME -> Comparator<FolderTreeNode> { a, b -> collator.compare(a.name, b.name) }
            FolderSortField.DATE_ADDED -> compareBy<FolderTreeNode> { it.newestDateAddedSec }
                .then(Comparator { a, b -> collator.compare(a.name, b.name) })
            FolderSortField.VIDEO_COUNT -> compareBy<FolderTreeNode> { it.videoCount }
                .then(Comparator { a, b -> collator.compare(a.name, b.name) })
            FolderSortField.TOTAL_SIZE -> compareBy<FolderTreeNode> { it.totalSizeBytes }
                .then(Comparator { a, b -> collator.compare(a.name, b.name) })
        }
        return if (sort.direction == SortDirection.ASC) base else base.reversed()
    }

    private fun folderComparator(sort: FolderSort, collator: Collator): Comparator<VideoFolder> {
        val byName = Comparator<VideoFolder> { a, b -> collator.compare(a.name, b.name) }
        val base = when (sort.field) {
            FolderSortField.NAME -> byName
            FolderSortField.DATE_ADDED -> compareBy<VideoFolder> { it.newestDateAddedSec }.then(byName)
            FolderSortField.VIDEO_COUNT -> compareBy<VideoFolder> { it.videoCount }.then(byName)
            FolderSortField.TOTAL_SIZE -> compareBy<VideoFolder> { it.totalSizeBytes }.then(byName)
        }
        return if (sort.direction == SortDirection.ASC) base else base.reversed()
    }

    private class MutableNode(val name: String, val path: String) {
        val children = linkedMapOf<String, MutableNode>()
        val directFolders = mutableListOf<VideoFolder>()
    }
}

/**
 * Merges and sorts subfolders and direct video files together using the active [FolderSort],
 * so files and folders are interleaved according to the selected criterion and direction.
 */
fun sortTreeEntries(
    folders: List<FolderTreeNode>,
    videos: List<VideoItem>,
    sort: FolderSort,
): List<FolderTreeEntry> {
    if (videos.isEmpty()) return folders.map(FolderTreeEntry::Folder)
    val collator = nameCollator()
    val byName = Comparator<FolderTreeEntry> { a, b -> collator.compare(a.name, b.name) }
    val base = when (sort.field) {
        FolderSortField.NAME -> byName
        FolderSortField.DATE_ADDED -> compareBy<FolderTreeEntry> { it.dateAddedSec }.then(byName)
        FolderSortField.VIDEO_COUNT -> compareBy<FolderTreeEntry> { it.videoCount }.then(byName)
        FolderSortField.TOTAL_SIZE -> compareBy<FolderTreeEntry> { it.totalSizeBytes }.then(byName)
    }
    val comparator = if (sort.direction == SortDirection.ASC) base else base.reversed()
    return buildList(folders.size + videos.size) {
        folders.forEach { add(FolderTreeEntry.Folder(it)) }
        videos.forEach { add(FolderTreeEntry.Video(it)) }
    }.sortedWith(comparator)
}
