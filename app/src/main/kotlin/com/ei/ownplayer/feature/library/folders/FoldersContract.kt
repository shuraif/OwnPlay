package com.ei.ownplayer.feature.library.folders

import androidx.compose.runtime.Immutable
import com.ei.ownplayer.data.settings.FolderHierarchyMode
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.FolderTreeNode
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.domain.model.VideoItem

@Immutable
data class FoldersUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val folders: List<VideoFolder> = emptyList(),
    val sort: FolderSort = FolderSort(),
    val viewMode: LibraryViewMode = LibraryViewMode.LIST,
    val hierarchyMode: FolderHierarchyMode = FolderHierarchyMode.FLAT,
    val folderTree: List<FolderTreeNode> = emptyList(),
    val videosByFolderId: Map<Long, List<VideoItem>> = emptyMap(),
    val allVideos: List<VideoItem> = emptyList(),
    val newVideoIds: Set<Long> = emptySet(),
    val selectionBarHintSeen: Boolean = true,
)

sealed interface FoldersAction {
    data object Refresh : FoldersAction
    data class SortChanged(val sort: FolderSort) : FoldersAction
    data class ViewModeChanged(val mode: LibraryViewMode) : FoldersAction
    data class HierarchyModeChanged(val mode: FolderHierarchyMode) : FoldersAction
    data object SelectionBarHintSeen : FoldersAction
}
