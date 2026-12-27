package com.ei.ownplayer.domain.model

object FolderActionPolicy {
    /** IDs of videos affected by a folder selection. Each MediaStore row is included once. */
    fun videoIds(selectedFolderIds: Set<Long>, videos: Collection<VideoItem>): Set<Long> =
        videos.asSequence()
            .filter { it.folderId in selectedFolderIds }
            .map { it.id }
            .toSet()

    fun renameAllowed(selectedCount: Int): Boolean = selectedCount == 1
    fun infoAllowed(selectedCount: Int): Boolean = selectedCount == 1
}
