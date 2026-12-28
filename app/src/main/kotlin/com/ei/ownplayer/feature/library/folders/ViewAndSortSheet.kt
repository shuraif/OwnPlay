package com.ei.ownplayer.feature.library.folders

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.data.settings.FolderHierarchyMode
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.FolderSortField
import com.ei.ownplayer.domain.model.SortDirection
import com.ei.ownplayer.feature.library.components.PopupColumnDivider
import com.ei.ownplayer.feature.library.components.PopupOptionItem
import com.ei.ownplayer.feature.library.components.PopupSectionColumn
import com.ei.ownplayer.feature.library.components.icon
import com.ei.ownplayer.feature.library.components.labelRes
import com.ei.ownplayer.ui.components.BlackDivider
import com.ei.ownplayer.ui.components.BlackSidePanel

/**
 * Compact unified View & Sort popup for the homescreen:
 * - Row 1: Layout (List/Grid) and View mode (Flat/Tree/Videos) as two side-by-side columns.
 * - Row 2: Sort by (2x2) and Order (Ascending/Descending toggle) as separate side-by-side columns.
 */
@Composable
fun ViewAndSortSheet(
    viewMode: LibraryViewMode,
    hierarchyMode: FolderHierarchyMode,
    sort: FolderSort,
    onViewModeChange: (LibraryViewMode) -> Unit,
    onHierarchyModeChange: (FolderHierarchyMode) -> Unit,
    onSortChange: (FolderSort) -> Unit,
    onDismiss: () -> Unit,
) {
    BlackSidePanel(
        title = stringResource(R.string.view_and_sort_title),
        onDismiss = onDismiss,
        alignment = Alignment.TopEnd,
        topPadding = 52.dp,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                PopupSectionColumn(
                    title = stringResource(R.string.view_sort_layout),
                    modifier = Modifier.weight(2f),
                ) {
                    Row(Modifier.fillMaxWidth()) {
                        PopupOptionItem(
                            selected = viewMode == LibraryViewMode.LIST,
                            label = stringResource(R.string.view_sort_layout_list),
                            icon = Icons.AutoMirrored.Filled.ViewList,
                            onClick = { onViewModeChange(LibraryViewMode.LIST) },
                        )
                        PopupOptionItem(
                            selected = viewMode == LibraryViewMode.GRID,
                            label = stringResource(R.string.view_sort_layout_grid),
                            icon = Icons.Filled.GridView,
                            onClick = { onViewModeChange(LibraryViewMode.GRID) },
                        )
                    }
                }
                PopupColumnDivider()
                PopupSectionColumn(
                    title = stringResource(R.string.view_sort_hierarchy),
                    modifier = Modifier.weight(3f),
                ) {
                    Row(Modifier.fillMaxWidth()) {
                        PopupOptionItem(
                            selected = hierarchyMode == FolderHierarchyMode.FLAT,
                            label = stringResource(R.string.view_sort_hierarchy_flat),
                            icon = Icons.Filled.Folder,
                            onClick = { onHierarchyModeChange(FolderHierarchyMode.FLAT) },
                        )
                        PopupOptionItem(
                            selected = hierarchyMode == FolderHierarchyMode.TREE,
                            label = stringResource(R.string.view_sort_hierarchy_tree),
                            icon = Icons.Filled.AccountTree,
                            onClick = { onHierarchyModeChange(FolderHierarchyMode.TREE) },
                        )
                        PopupOptionItem(
                            selected = hierarchyMode == FolderHierarchyMode.ALL_VIDEOS,
                            label = stringResource(R.string.view_sort_hierarchy_videos),
                            icon = Icons.Filled.VideoLibrary,
                            onClick = { onHierarchyModeChange(FolderHierarchyMode.ALL_VIDEOS) },
                        )
                    }
                }
            }

            BlackDivider()

            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                PopupSectionColumn(
                    title = stringResource(R.string.sort_title),
                    modifier = Modifier.weight(2f),
                ) {
                    FolderSortField.entries.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth()) {
                            pair.forEach { field ->
                                val isSelected = field == sort.field
                                PopupOptionItem(
                                    selected = isSelected,
                                    label = stringResource(field.labelRes()),
                                    icon = field.icon(),
                                    onClick = {
                                        val nextDirection = if (isSelected) sort.direction.toggled() else field.defaultDirection
                                        onSortChange(FolderSort(field, nextDirection))
                                    },
                                )
                            }
                        }
                    }
                }
                PopupColumnDivider()
                PopupSectionColumn(
                    title = stringResource(R.string.sort_order),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    val isAsc = sort.direction == SortDirection.ASC
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        PopupOptionItem(
                            selected = true,
                            label = stringResource(if (isAsc) R.string.sort_ascending else R.string.sort_descending),
                            icon = if (isAsc) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onSortChange(sort.copy(direction = sort.direction.toggled())) },
                        )
                    }
                }
            }
        }
    }
}
