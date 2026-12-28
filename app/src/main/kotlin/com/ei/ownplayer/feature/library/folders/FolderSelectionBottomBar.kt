package com.ei.ownplayer.feature.library.folders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ei.ownplayer.R
import com.ei.ownplayer.domain.model.TransferKind
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.ErrorRed
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.Surface1

@Composable
fun FolderSelectionBottomBar(
    count: Int,
    onAction: (FolderActionsAction) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().background(Surface1)) {
        HorizontalDivider(color = Divider, thickness = 1.dp)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val itemWidth = maxOf(64.dp, (maxWidth - 8.dp) / 6)
            Row(
                Modifier.horizontalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FolderBarAction(Icons.Filled.Share, R.string.action_share, itemWidth) { onAction(FolderActionsAction.Share) }
                FolderBarAction(Icons.Filled.Delete, R.string.action_delete, itemWidth, ErrorRed) { onAction(FolderActionsAction.Delete) }
                FolderBarAction(Icons.AutoMirrored.Filled.DriveFileMove, R.string.action_move, itemWidth) {
                    onAction(FolderActionsAction.StartTransfer(TransferKind.MOVE))
                }
                FolderBarAction(Icons.Filled.ContentCopy, R.string.action_copy, itemWidth) {
                    onAction(FolderActionsAction.StartTransfer(TransferKind.COPY))
                }
                FolderBarAction(Icons.Filled.DriveFileRenameOutline, R.string.action_rename, itemWidth, enabled = count == 1) {
                    onAction(FolderActionsAction.StartRename)
                }
                FolderBarAction(Icons.Filled.Info, R.string.action_info_short, itemWidth, enabled = count == 1) {
                    onAction(FolderActionsAction.ShowInfo)
                }
            }
        }
    }
}

@Composable
private fun FolderBarAction(
    icon: ImageVector,
    label: Int,
    width: androidx.compose.ui.unit.Dp,
    tint: Color = OnBlack,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val color = if (enabled) tint else OnBlack.copy(alpha = 0.5f)
    Column(
        Modifier
            .width(width)
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Text(stringResource(label), color = color, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}
