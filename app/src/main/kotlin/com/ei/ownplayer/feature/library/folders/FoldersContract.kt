package com.ei.ownplayer.feature.library.folders

import androidx.compose.runtime.Immutable
import com.ei.ownplayer.data.settings.FolderHierarchyMode
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.FolderTreeNode
import com.ei.ownplayer.domain.model.VideoFolder

@Immutable
data class FoldersUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val folders: List<VideoFolder> = emptyList(),
    val sort: FolderSort = FolderSort(),
    val viewMode: LibraryViewMode = LibraryViewMode.LIST,
    val hierarchyMode: FolderHierarchyMode = FolderHierarchyMode.FLAT,
    val folderTree: List<FolderTreeNode> = emptyList(),
    val selectionBarHintSeen: Boolean = true,
)

sealed interface FoldersAction {
    data object Refresh : FoldersAction
    data class SortChanged(val sort: FolderSort) : FoldersAction
    data object ToggleViewMode : FoldersAction
    data object ToggleHierarchyMode : FoldersAction
    data object SelectionBarHintSeen : FoldersAction
}
