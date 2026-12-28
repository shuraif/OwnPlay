package com.ei.ownplayer.feature.library.folders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.data.settings.FolderHierarchyMode
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.FolderSortField
import com.ei.ownplayer.domain.model.SortDirection
import com.ei.ownplayer.feature.library.components.labelRes
import com.ei.ownplayer.ui.components.BlackDivider
import com.ei.ownplayer.ui.components.BlackSidePanel
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.OnBlackMuted

/**
 * Compact unified View & Sort popup for the homescreen:
 * - Row 1: Layout (List/Grid) and Folder hierarchy (Flat/Tree) as two side-by-side columns.
 * - Row 2: Sort by (2x2) and Order (Ascending/Descending) as separate side-by-side columns.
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
                SectionColumn(
                    title = stringResource(R.string.view_sort_layout),
                    modifier = Modifier.weight(2f),
                ) {
                    Row(Modifier.fillMaxWidth()) {
                        OptionItem(
                            selected = viewMode == LibraryViewMode.LIST,
                            label = stringResource(R.string.view_sort_layout_list),
                            icon = Icons.AutoMirrored.Filled.ViewList,
                            onClick = { onViewModeChange(LibraryViewMode.LIST) },
                        )
                        OptionItem(
                            selected = viewMode == LibraryViewMode.GRID,
                            label = stringResource(R.string.view_sort_layout_grid),
                            icon = Icons.Filled.GridView,
                            onClick = { onViewModeChange(LibraryViewMode.GRID) },
                        )
                    }
                }
                ColumnDivider()
                SectionColumn(
                    title = stringResource(R.string.view_sort_hierarchy),
                    modifier = Modifier.weight(3f),
                ) {
                    Row(Modifier.fillMaxWidth()) {
                        OptionItem(
                            selected = hierarchyMode == FolderHierarchyMode.FLAT,
                            label = stringResource(R.string.view_sort_hierarchy_flat),
                            icon = Icons.Filled.Folder,
                            onClick = { onHierarchyModeChange(FolderHierarchyMode.FLAT) },
                        )
                        OptionItem(
                            selected = hierarchyMode == FolderHierarchyMode.TREE,
                            label = stringResource(R.string.view_sort_hierarchy_tree),
                            icon = Icons.Filled.AccountTree,
                            onClick = { onHierarchyModeChange(FolderHierarchyMode.TREE) },
                        )
                        OptionItem(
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
                SectionColumn(
                    title = stringResource(R.string.sort_title),
                    modifier = Modifier.weight(2f),
                ) {
                    FolderSortField.entries.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth()) {
                            pair.forEach { field ->
                                val isSelected = field == sort.field
                                OptionItem(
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
                ColumnDivider()
                SectionColumn(
                    title = stringResource(R.string.sort_order),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    val isAsc = sort.direction == SortDirection.ASC
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        OptionItem(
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

@Composable
private fun SectionColumn(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = Accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
        )
        content()
    }
}

@Composable
private fun ColumnDivider() {
    VerticalDivider(
        modifier = Modifier.fillMaxHeight().padding(vertical = 4.dp),
        thickness = 1.dp,
        color = Divider,
    )
}

@Composable
private fun RowScope.OptionItem(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) = OptionItem(
    selected = selected,
    label = label,
    icon = icon,
    modifier = Modifier.weight(1f),
    onClick = onClick,
)

@Composable
private fun OptionItem(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tint = if (selected) Accent else OnBlackMuted
    Column(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun FolderSortField.icon(): ImageVector = when (this) {
    FolderSortField.NAME -> Icons.Filled.SortByAlpha
    FolderSortField.DATE_ADDED -> Icons.Filled.CalendarToday
    FolderSortField.VIDEO_COUNT -> Icons.Filled.Numbers
    FolderSortField.TOTAL_SIZE -> Icons.Filled.Storage
}
