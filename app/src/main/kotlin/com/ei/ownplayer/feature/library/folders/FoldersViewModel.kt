package com.ei.ownplayer.feature.library.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.ei.ownplayer.core.common.Clock
import com.ei.ownplayer.data.settings.FolderHierarchyMode
import com.ei.ownplayer.data.settings.SettingsRepository
import com.ei.ownplayer.data.media.MediaFileActions
import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.FolderSortField
import com.ei.ownplayer.domain.model.NewVideoPolicy
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.domain.model.VideoSort
import com.ei.ownplayer.domain.model.VideoSortField
import com.ei.ownplayer.domain.repository.ProgressRepository
import com.ei.ownplayer.domain.usecase.BuildFolderTreeUseCase
import com.ei.ownplayer.domain.usecase.GetFoldersUseCase
import com.ei.ownplayer.domain.usecase.ObserveLibraryUseCase
import com.ei.ownplayer.domain.usecase.RefreshLibraryUseCase
import com.ei.ownplayer.domain.usecase.videoComparator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FoldersViewModel @Inject constructor(
    observeLibrary: ObserveLibraryUseCase,
    private val refreshLibrary: RefreshLibraryUseCase,
    private val getFolders: GetFoldersUseCase,
    private val buildFolderTree: BuildFolderTreeUseCase,
    private val settings: SettingsRepository,
    private val clock: Clock,
    fileActions: MediaFileActions,
    progress: ProgressRepository,
) : ViewModel() {

    private val refreshing = MutableStateFlow(false)
    private val library = observeLibrary().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val state: StateFlow<FoldersUiState> =
        combine(library, settings.settings, refreshing) { videos, prefs, isRefreshing ->
            val now = clock.nowSec()
            val folders = getFolders(videos, now, prefs.newBadgeDays, prefs.folderSort)
            val isTree = prefs.folderHierarchyMode == FolderHierarchyMode.TREE
            val isAllVideos = prefs.folderHierarchyMode == FolderHierarchyMode.ALL_VIDEOS
            val videosByFolderId = if (isTree) {
                val comparator = videoComparator(prefs.videoSort)
                videos.groupBy(VideoItem::folderId).mapValues { (_, list) -> list.sortedWith(comparator) }
            } else {
                emptyMap()
            }
            val allVideos = if (isAllVideos) {
                videos.sortedWith(videoComparator(prefs.folderSort.toVideoSort()))
            } else {
                emptyList()
            }
            val newVideoIds = if (isTree || isAllVideos) {
                videos.filter { NewVideoPolicy.isNew(it, now, prefs.newBadgeDays) }.map { it.id }.toSet()
            } else {
                emptySet()
            }
            FoldersUiState(
                isLoading = false,
                isRefreshing = isRefreshing,
                folders = folders,
                sort = prefs.folderSort,
                viewMode = prefs.folderViewMode,
                hierarchyMode = prefs.folderHierarchyMode,
                folderTree = buildFolderTree(folders, prefs.folderSort),
                videosByFolderId = videosByFolderId,
                allVideos = allVideos,
                newVideoIds = newVideoIds,
                selectionBarHintSeen = prefs.selectionBarHintSeen,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FoldersUiState())

    val actions = FolderActionsController(
        scope = viewModelScope,
        files = fileActions,
        progress = progress,
        visibleFolders = { state.value.folders },
        allVideos = { library.value },
    )

    fun onAction(action: FoldersAction) {
        when (action) {
            FoldersAction.Refresh -> viewModelScope.launch {
                refreshing.update { true }
                try {
                    refreshLibrary()
                } finally {
                    refreshing.update { false }
                }
            }
            is FoldersAction.SortChanged -> viewModelScope.launch { settings.setFolderSort(action.sort) }
            is FoldersAction.ViewModeChanged -> viewModelScope.launch { settings.setFolderViewMode(action.mode) }
            is FoldersAction.HierarchyModeChanged -> viewModelScope.launch { settings.setFolderHierarchyMode(action.mode) }
            FoldersAction.SelectionBarHintSeen -> viewModelScope.launch { settings.setSelectionBarHintSeen(true) }
        }
    }
}

private fun FolderSort.toVideoSort(): VideoSort {
    val videoField = when (field) {
        FolderSortField.NAME, FolderSortField.VIDEO_COUNT -> VideoSortField.NAME
        FolderSortField.DATE_ADDED -> VideoSortField.DATE
        FolderSortField.TOTAL_SIZE -> VideoSortField.SIZE
    }
    return VideoSort(videoField, direction)
}
