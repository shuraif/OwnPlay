package com.ei.ownplayer.feature.library.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.core.common.SizeFormat
import com.ei.ownplayer.domain.model.FolderKindPolicy
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.navigation.folderNameKey
import com.ei.ownplayer.navigation.sharedAcrossScreens
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted
import com.ei.ownplayer.ui.theme.Accent

/**
 * A folder as a grid cell: the same kind icon as [FolderRow], larger and centred, the name under it (two lines at most),
 * then the video count and total size. The NEW badge sits in the top-right corner of the cell.
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun FolderGridCell(
    folder: VideoFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean? = null,
) {
    val kind = remember(folder.path, folder.name) { FolderKindPolicy.of(folder.path, folder.name) }
    Box(modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = stringResource(R.string.action_select))) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FolderIcon(
                kind = kind,
                description = stringResource(kind.description()),
                size = 72.dp,
                modifier = Modifier.sharedInViewSwitch("folder-icon-${folder.id}"),
            )
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyMedium,
                color = OnBlack,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp).sharedInViewSwitch("folder-name-${folder.id}").sharedAcrossScreens(folderNameKey(folder.id)),
            )
            Text(
                text = pluralStringResource(R.plurals.video_count, folder.videoCount, folder.videoCount),
                style = MaterialTheme.typography.bodySmall,
                color = OnBlackMuted,
                textAlign = TextAlign.Center,
            )
            Text(
                text = SizeFormat.bytes(folder.totalSizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = OnBlackMuted,
                textAlign = TextAlign.Center,
            )
        }
        if (folder.hasNew) NewBadge(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp))
        if (selected != null) {
            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = stringResource(if (selected) R.string.cd_selected else R.string.cd_not_selected),
                tint = if (selected) Accent else OnBlack,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(24.dp),
            )
        }
    }
}
