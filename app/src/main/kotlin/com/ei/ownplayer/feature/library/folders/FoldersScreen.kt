package com.ei.ownplayer.feature.library.folders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewQuilt
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ei.ownplayer.R
import com.ei.ownplayer.core.common.SizeFormat
import com.ei.ownplayer.data.settings.FolderHierarchyMode
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.domain.model.FolderKindPolicy
import com.ei.ownplayer.domain.model.FolderSelection
import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.FolderTreeEntry
import com.ei.ownplayer.domain.model.FolderTreeNode
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.domain.usecase.sortTreeEntries
import com.ei.ownplayer.feature.library.components.FolderGridCell
import com.ei.ownplayer.feature.library.components.FolderIcon
import com.ei.ownplayer.feature.library.components.FolderRow
import com.ei.ownplayer.feature.library.components.SelectionBarSlot
import com.ei.ownplayer.feature.library.components.SelectionTopBar
import com.ei.ownplayer.feature.library.components.VideoGridCell
import com.ei.ownplayer.feature.library.components.VideoRow
import com.ei.ownplayer.feature.library.components.ViewModeTransition
import com.ei.ownplayer.feature.library.components.description
import com.ei.ownplayer.feature.library.components.sharedInViewSwitch
import com.ei.ownplayer.ui.components.BlackScaffold
import com.ei.ownplayer.ui.components.BlackTopBar
import com.ei.ownplayer.ui.components.EmptyState
import com.ei.ownplayer.ui.components.StateCrossfade
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted

@Composable
fun FoldersRoute(
    onOpenFolder: (id: Long, name: String) -> Unit,
    onPlay: (VideoItem) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: FoldersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actionsState by viewModel.actions.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    FoldersScreen(
        state = state,
        selection = actionsState.selection,
        onAction = viewModel::onAction,
        onSelection = viewModel.actions::onAction,
        onOpenFolder = onOpenFolder,
        onPlay = onPlay,
        onOpenSearch = onOpenSearch,
        onOpenSettings = onOpenSettings,
        snackbar = snackbar,
    )
    FolderActionsHost(
        state = actionsState,
        visibleIds = remember(state.folders) { state.folders.map { it.id }.toSet() },
        effects = viewModel.actions.effects,
        snackbar = snackbar,
        onAction = viewModel.actions::onAction,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    state: FoldersUiState,
    onAction: (FoldersAction) -> Unit,
    onOpenFolder: (id: Long, name: String) -> Unit,
    onPlay: (VideoItem) -> Unit = {},
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    selection: FolderSelection = FolderSelection(),
    onSelection: (FolderActionsAction) -> Unit = {},
    snackbar: SnackbarHostState? = null,
) {
    var showViewAndSort by rememberSaveable { mutableStateOf(false) }
    var currentTreePath by rememberSaveable { mutableStateOf("") }
    val isTree = state.hierarchyMode == FolderHierarchyMode.TREE
    val currentTreeNode = findTreeNode(state.folderTree, currentTreePath)

    LaunchedEffect(state.folderTree, currentTreePath, isTree) {
        if (isTree && currentTreePath.isNotEmpty() && currentTreeNode == null) currentTreePath = ""
    }

    BackHandler(enabled = isTree && currentTreePath.isNotEmpty() && !selection.isActive) {
        val parent = currentTreePath.trimEnd('/').substringBeforeLast('/', missingDelimiterValue = "")
        currentTreePath = if (parent.isEmpty()) "" else "$parent/"
    }

    BlackScaffold(
        snackbarHostState = snackbar,
        bottomBar = {
            SelectionBarSlot(if (selection.isActive) selection.count else null) { count ->
                FolderSelectionBottomBar(count = count, onAction = onSelection)
            }
        },
        topBar = {
            if (selection.isActive) {
                SelectionTopBar(
                    count = selection.count,
                    allSelected = selection.allSelected(state.folders.map { it.id }),
                    onClear = { onSelection(FolderActionsAction.ClearSelection) },
                    onToggleAll = {
                        onSelection(
                            if (selection.allSelected(state.folders.map { it.id })) {
                                FolderActionsAction.ClearSelection
                            } else {
                                FolderActionsAction.SelectAll
                            },
                        )
                    },
                )
            } else {
                BlackTopBar(title = stringResource(R.string.app_name), actions = {
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.action_search))
                    }
                    IconButton(onClick = { showViewAndSort = true }) {
                        Icon(Icons.AutoMirrored.Filled.ViewQuilt, contentDescription = stringResource(R.string.action_view_and_sort))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.action_settings))
                    }
                })
            }
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onAction(FoldersAction.Refresh) },
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            StateCrossfade(state = !state.isLoading && state.folders.isEmpty(), modifier = Modifier.fillMaxSize()) { empty ->
                if (empty) {
                    EmptyState(stringResource(R.string.empty_folders))
                } else {
                    ViewModeTransition(
                        viewMode = state.viewMode,
                        modifier = Modifier.fillMaxSize(),
                        transitionKey = state.hierarchyMode,
                    ) { mode, hierarchyMode ->
                        when {
                            hierarchyMode == FolderHierarchyMode.ALL_VIDEOS -> if (mode == LibraryViewMode.GRID) {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 160.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    gridItems(state.allVideos, key = { it.id }, contentType = { "video" }) { video ->
                                        VideoGridCell(
                                            video = video,
                                            isNew = video.id in state.newVideoIds,
                                            onClick = { onPlay(video) },
                                            modifier = Modifier.animateItem(),
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(Modifier.fillMaxSize()) {
                                    items(state.allVideos, key = { it.id }, contentType = { "video" }) { video ->
                                        VideoRow(
                                            video = video,
                                            isNew = video.id in state.newVideoIds,
                                            onClick = { onPlay(video) },
                                            modifier = Modifier.animateItem(),
                                        )
                                    }
                                }
                            }
                            hierarchyMode == FolderHierarchyMode.TREE -> FolderTreeBrowser(
                                roots = state.folderTree,
                                currentNode = currentTreeNode,
                                currentPath = currentTreePath,
                                sort = state.sort,
                                isGrid = mode == LibraryViewMode.GRID,
                                selection = selection,
                                videosByFolderId = state.videosByFolderId,
                                newVideoIds = state.newVideoIds,
                                onNavigate = { currentTreePath = it },
                                onSelectFolder = { folder ->
                                    if (selection.isActive) onSelection(FolderActionsAction.Toggle(folder))
                                    else onOpenFolder(folder.id, folder.name)
                                },
                                onPlayVideo = { video ->
                                    if (!selection.isActive) onPlay(video)
                                },
                                onLongPress = { onSelection(FolderActionsAction.LongPress(it)) },
                            )
                            mode == LibraryViewMode.GRID -> LazyVerticalGrid(
                                columns = FolderGridColumns,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                gridItems(state.folders, key = { it.id }, contentType = { "folder" }) { folder ->
                                    FolderGridCell(
                                        folder,
                                        onClick = {
                                            if (selection.isActive) onSelection(FolderActionsAction.Toggle(folder))
                                            else onOpenFolder(folder.id, folder.name)
                                        },
                                        onLongClick = { onSelection(FolderActionsAction.LongPress(folder)) },
                                        selected = if (selection.isActive) folder.id in selection else null,
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                            else -> LazyColumn(Modifier.fillMaxSize()) {
                                items(state.folders, key = { it.id }, contentType = { "folder" }) { folder ->
                                    FolderRow(
                                        folder,
                                        onClick = {
                                            if (selection.isActive) onSelection(FolderActionsAction.Toggle(folder))
                                            else onOpenFolder(folder.id, folder.name)
                                        },
                                        onLongClick = { onSelection(FolderActionsAction.LongPress(folder)) },
                                        selected = if (selection.isActive) folder.id in selection else null,
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showViewAndSort) {
        ViewAndSortSheet(
            viewMode = state.viewMode,
            hierarchyMode = state.hierarchyMode,
            sort = state.sort,
            onViewModeChange = { onAction(FoldersAction.ViewModeChanged(it)) },
            onHierarchyModeChange = { onAction(FoldersAction.HierarchyModeChanged(it)) },
            onSortChange = { onAction(FoldersAction.SortChanged(it)) },
            onDismiss = { showViewAndSort = false },
        )
    }
}

@Composable
private fun FolderTreeBrowser(
    roots: List<FolderTreeNode>,
    currentNode: FolderTreeNode?,
    currentPath: String,
    sort: FolderSort,
    isGrid: Boolean,
    selection: FolderSelection,
    videosByFolderId: Map<Long, List<VideoItem>>,
    newVideoIds: Set<Long>,
    onNavigate: (String) -> Unit,
    onSelectFolder: (VideoFolder) -> Unit,
    onPlayVideo: (VideoItem) -> Unit,
    onLongPress: (VideoFolder) -> Unit,
) {
    val chain = remember(roots, currentPath) { findTreeChain(roots, currentPath) }
    val entries = remember(roots, currentNode, videosByFolderId, sort) {
        val childFolders = currentNode?.children ?: roots
        val directVideos = currentNode?.directFolders.orEmpty().flatMap { videosByFolderId[it.id].orEmpty() }
        sortTreeEntries(childFolders, directVideos, sort)
    }
    Column(Modifier.fillMaxSize()) {
        if (chain.isNotEmpty()) FolderBreadcrumbs(chain, onNavigate)
        if (isGrid) {
            LazyVerticalGrid(columns = FolderGridColumns, modifier = Modifier.fillMaxSize()) {
                gridItems(
                    entries,
                    key = { entry ->
                        when (entry) {
                            is FolderTreeEntry.Folder -> "tree-${entry.node.path}"
                            is FolderTreeEntry.Video -> "video-${entry.item.id}"
                        }
                    },
                    contentType = { entry ->
                        when (entry) {
                            is FolderTreeEntry.Folder -> "tree-folder"
                            is FolderTreeEntry.Video -> "video"
                        }
                    },
                ) { entry ->
                    when (entry) {
                        is FolderTreeEntry.Folder -> {
                            val node = entry.node
                            val leafFolder = node.directFolders.singleOrNull()?.takeIf { node.children.isEmpty() }
                            FolderTreeCell(
                                node = node,
                                onClick = { if (leafFolder != null) onSelectFolder(leafFolder) else onNavigate(node.path) },
                                onLongClick = leafFolder?.let { folder -> ({ onLongPress(folder) }) },
                                selected = leafFolder?.takeIf { selection.isActive }?.let { it.id in selection },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        is FolderTreeEntry.Video -> {
                            VideoGridCell(
                                video = entry.item,
                                isNew = entry.item.id in newVideoIds,
                                onClick = { onPlayVideo(entry.item) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(
                    entries,
                    key = { entry ->
                        when (entry) {
                            is FolderTreeEntry.Folder -> "tree-${entry.node.path}"
                            is FolderTreeEntry.Video -> "video-${entry.item.id}"
                        }
                    },
                    contentType = { entry ->
                        when (entry) {
                            is FolderTreeEntry.Folder -> "tree-folder"
                            is FolderTreeEntry.Video -> "video"
                        }
                    },
                ) { entry ->
                    when (entry) {
                        is FolderTreeEntry.Folder -> {
                            val node = entry.node
                            val leafFolder = node.directFolders.singleOrNull()?.takeIf { node.children.isEmpty() }
                            FolderTreeRow(
                                node = node,
                                onClick = { if (leafFolder != null) onSelectFolder(leafFolder) else onNavigate(node.path) },
                                onLongClick = leafFolder?.let { folder -> ({ onLongPress(folder) }) },
                                selected = leafFolder?.takeIf { selection.isActive }?.let { it.id in selection },
                            )
                        }
                        is FolderTreeEntry.Video -> {
                            VideoRow(
                                video = entry.item,
                                isNew = entry.item.id in newVideoIds,
                                onClick = { onPlayVideo(entry.item) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderBreadcrumbs(chain: List<FolderTreeNode>, onNavigate: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.folder_hierarchy_root),
            color = OnBlack,
            modifier = Modifier.clickable { onNavigate("") }.padding(vertical = 8.dp),
        )
        chain.forEach { node ->
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = OnBlackMuted,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = node.name,
                color = OnBlack,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onNavigate(node.path) }.padding(vertical = 8.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTreeRow(
    node: FolderTreeNode,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    selected: Boolean?,
) {
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .background(if (selected == true) Accent.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val kind = remember(node.path, node.name) { FolderKindPolicy.of(node.path, node.name) }
        val sharedKey = node.sharedFolderKey()
        FolderIcon(
            kind,
            stringResource(kind.description()),
            modifier = Modifier.sharedInViewSwitch("folder-icon-$sharedKey"),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                node.name,
                style = MaterialTheme.typography.bodyLarge,
                color = OnBlack,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.sharedInViewSwitch("folder-name-$sharedKey"),
            )
            Text(node.path, style = MaterialTheme.typography.bodySmall, color = OnBlackMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(
                    R.string.meta_separator,
                    pluralStringResource(R.plurals.video_count, node.videoCount, node.videoCount),
                    SizeFormat.bytes(node.totalSizeBytes),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = OnBlackMuted,
            )
        }
        if (selected != null) {
            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = stringResource(if (selected) R.string.cd_selected else R.string.cd_not_selected),
                tint = if (selected) Accent else OnBlack,
                modifier = Modifier.size(24.dp),
            )
        } else {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = OnBlackMuted)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTreeCell(
    node: FolderTreeNode,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    selected: Boolean?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val kind = remember(node.path, node.name) { FolderKindPolicy.of(node.path, node.name) }
        val sharedKey = node.sharedFolderKey()
        FolderIcon(
            kind,
            stringResource(kind.description()),
            modifier = Modifier.sharedInViewSwitch("folder-icon-$sharedKey"),
            size = 72.dp,
        )
        Text(
            node.name,
            style = MaterialTheme.typography.bodyMedium,
            color = OnBlack,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.sharedInViewSwitch("folder-name-$sharedKey"),
        )
        Text(
            pluralStringResource(R.plurals.video_count, node.videoCount, node.videoCount),
            style = MaterialTheme.typography.bodySmall,
            color = OnBlackMuted,
            textAlign = TextAlign.Center,
        )
        Text(
            SizeFormat.bytes(node.totalSizeBytes),
            style = MaterialTheme.typography.bodySmall,
            color = OnBlackMuted,
            textAlign = TextAlign.Center,
        )
        if (selected != null) {
            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = stringResource(if (selected) R.string.cd_selected else R.string.cd_not_selected),
                tint = if (selected) Accent else OnBlack,
                modifier = Modifier.align(Alignment.End).size(24.dp),
            )
        }
    }
}

private fun FolderTreeNode.sharedFolderKey(): String =
    directFolders.singleOrNull()?.id?.toString() ?: "tree-$path"

private fun findTreeNode(roots: List<FolderTreeNode>, path: String): FolderTreeNode? {
    if (path.isEmpty()) return null
    roots.forEach { node ->
        if (node.path == path) return node
        findTreeNode(node.children, path)?.let { return it }
    }
    return null
}

private fun findTreeChain(roots: List<FolderTreeNode>, path: String): List<FolderTreeNode> {
    if (path.isEmpty()) return emptyList()
    roots.forEach { node ->
        if (node.path == path) return listOf(node)
        val nested = findTreeChain(node.children, path)
        if (nested.isNotEmpty()) return listOf(node) + nested
    }
    return emptyList()
}

/** Three columns on phones in portrait; wider windows get more columns without cramped cells. */
private val FolderGridColumns = object : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val minCell = FOLDER_CELL_MIN.roundToPx()
        val count = maxOf(PHONE_COLUMNS, (availableSize + spacing) / (minCell + spacing))
        val cell = (availableSize - spacing * (count - 1)) / count
        val extra = (availableSize - spacing * (count - 1)) % count
        return List(count) { i -> cell + if (i < extra) 1 else 0 }
    }
}

private const val PHONE_COLUMNS = 3
private val FOLDER_CELL_MIN = 140.dp
