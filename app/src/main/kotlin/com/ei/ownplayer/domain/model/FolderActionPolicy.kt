package com.ei.ownplayer.domain.model

object FolderActionPolicy {
    /** IDs of videos affected by a folder selection. Each MediaStore row is included once. */
    fun videoIds(selectedFolderIds: Set<Long>, videos: Collection<VideoItem>): Set<Long> =
        videos.asSequence()
            .filter { it.folderId in selectedFolderIds }
            .map { it.id }
            .toSet()

    /** Includes videos in descendant folders when a parent folder is selected. */
    fun videoIds(selectedFolders: Collection<VideoFolder>, videos: Collection<VideoItem>): Set<Long> {
        val selectedIds = selectedFolders.map { it.id }.toSet()
        val selectedPaths = selectedFolders
            .map { it.path.trim().trimEnd('/') }
            .filter { it.isNotBlank() }
            .map { "$it/" }
        val ids = videos.asSequence()
            .filter { video ->
                video.folderId in selectedIds ||
                    selectedPaths.any { prefix -> video.folderPath.normalizePath().startsWith(prefix.normalizePath()) }
            }
            .map { it.id }
            .toSet()
        return ids
    }

    fun hasContents(selectedFolders: Collection<VideoFolder>): Boolean =
        selectedFolders.any { it.videoCount > 0 }

    fun renameAllowed(selectedCount: Int): Boolean = selectedCount == 1
    fun infoAllowed(selectedCount: Int): Boolean = selectedCount == 1

    private fun String.normalizePath(): String = trim().trimEnd('/') + "/"
}
