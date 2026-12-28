package com.ei.ownplayer.feature.library.folders

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.core.common.SizeFormat
import com.ei.ownplayer.core.common.TimeFormat
import com.ei.ownplayer.domain.model.FolderNameResult
import com.ei.ownplayer.domain.model.FolderNameValidator
import com.ei.ownplayer.domain.model.FolderTransferMode
import com.ei.ownplayer.domain.model.TransferKind
import com.ei.ownplayer.feature.library.components.DestinationPanel
import com.ei.ownplayer.feature.library.components.TransferProgressDialog
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.ErrorRed
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted
import com.ei.ownplayer.ui.theme.Surface1
import kotlinx.coroutines.flow.Flow

@Composable
fun FolderActionsHost(
    state: FolderActionsUiState,
    visibleIds: Set<Long>,
    effects: Flow<FolderActionsEffect>,
    snackbar: SnackbarHostState,
    onAction: (FolderActionsAction) -> Unit,
) {
    val context = LocalContext.current
    val renameConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        onAction(FolderActionsAction.RenameConsentResult(result.resultCode == Activity.RESULT_OK))
    }
    val deleteConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        onAction(FolderActionsAction.DeleteResult(result.resultCode == Activity.RESULT_OK))
    }
    val transferConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        onAction(FolderActionsAction.TransferConsentResult(result.resultCode == Activity.RESULT_OK))
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        onAction(FolderActionsAction.FolderPicked(tree))
    }
    LaunchedEffect(state.pickingFolder) { if (state.pickingFolder) folderPicker.launch(null) }
    val moveDelete = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        onAction(FolderActionsAction.MoveDeleteResult(result.resultCode == Activity.RESULT_OK))
    }
    LaunchedEffect(state.pendingMoveDelete) {
        state.pendingMoveDelete?.let { moveDelete.launch(IntentSenderRequest.Builder(it.intentSender).build()) }
    }
    LaunchedEffect(state.pendingTransferConsent) {
        state.pendingTransferConsent?.let { transferConsent.launch(IntentSenderRequest.Builder(it.intentSender).build()) }
    }
    LaunchedEffect(state.pendingRenameConsent) {
        state.pendingRenameConsent?.let { renameConsent.launch(IntentSenderRequest.Builder(it.intentSender).build()) }
    }
    LaunchedEffect(state.pendingDelete) {
        state.pendingDelete?.let { deleteConsent.launch(IntentSenderRequest.Builder(it.intentSender).build()) }
    }
    LaunchedEffect(visibleIds) { onAction(FolderActionsAction.Prune(visibleIds)) }
    BackHandler(enabled = state.selection.isActive) { onAction(FolderActionsAction.ClearSelection) }

    val resources = context.resources
    val shareTitle = stringResource(R.string.share_title)
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                is FolderActionsEffect.Deleted ->
                    snackbar.showSnackbar(resources.getString(R.string.folder_delete_done, effect.count))
                is FolderActionsEffect.Renamed ->
                    snackbar.showSnackbar(resources.getString(R.string.folder_rename_done, effect.name))
                is FolderActionsEffect.Share -> context.startActivity(folderShareIntent(effect.uris, shareTitle))
                FolderActionsEffect.NoContents ->
                    snackbar.showSnackbar(resources.getString(R.string.folder_empty_actions))
                is FolderActionsEffect.Transferred ->
                    snackbar.showSnackbar(transferredFolderText(resources, effect))
                is FolderActionsEffect.MoveKeptOriginals ->
                    snackbar.showSnackbar(resources.getString(R.string.folder_move_kept_originals, effect.count, effect.folderName))
                FolderActionsEffect.TransferNoSpace ->
                    snackbar.showSnackbar(resources.getString(R.string.copy_no_space))
                is FolderActionsEffect.TransferFailed ->
                    snackbar.showSnackbar(resources.getString(if (effect.kind == TransferKind.COPY) R.string.copy_failed else R.string.move_failed))
                is FolderActionsEffect.TransferCancelled ->
                    snackbar.showSnackbar(resources.getString(R.string.folder_transfer_cancelled, effect.done))
            }
        }
    }

    state.chooseDestinationFor?.let { kind ->
        DestinationPanel(
            kind = kind,
            count = state.transferCount,
            folders = state.destinations,
            onChoose = { onAction(FolderActionsAction.ChooseDestination(it)) },
            onOtherLocation = { onAction(FolderActionsAction.PickOtherLocation) },
            onDismiss = { onAction(FolderActionsAction.DismissDialog) },
        )
    }
    state.chooseTransferModeFor?.let { kind ->
        FolderTransferModeDialog(
            kind = kind,
            onChoose = { onAction(FolderActionsAction.ChooseTransferMode(it)) },
            onDismiss = { onAction(FolderActionsAction.DismissDialog) },
        )
    }
    state.transfer?.let { TransferProgressDialog(it, onCancel = { onAction(FolderActionsAction.CancelTransfer) }) }
    state.infoFor?.let { FolderInfoDialog(state.info, onDismiss = { onAction(FolderActionsAction.DismissDialog) }) }
    state.renameFor?.let { folder ->
        val error = when (state.renameError) {
            FolderRenameError.NAME_TAKEN -> stringResource(R.string.folder_rename_error_exists)
            FolderRenameError.FAILED -> stringResource(R.string.folder_rename_error_failed)
            null -> null
        }
        FolderRenameDialog(
            originalName = folder.name,
            serverError = error,
            onRename = { onAction(FolderActionsAction.Rename(folder, it)) },
            onDismiss = { onAction(FolderActionsAction.DismissDialog) },
        )
    }
}

@Composable
internal fun FolderTransferModeDialog(
    kind: TransferKind,
    onChoose: (FolderTransferMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        titleContentColor = OnBlack,
        title = {
            Text(stringResource(if (kind == TransferKind.COPY) R.string.folder_copy_mode_title else R.string.folder_move_mode_title))
        },
        text = { Text(stringResource(R.string.folder_transfer_mode_message), color = OnBlackMuted) },
        confirmButton = {
            TextButton(onClick = { onChoose(FolderTransferMode.FOLDERS) }) {
                Text(stringResource(R.string.folder_transfer_mode_folders), color = Accent)
            }
        },
        dismissButton = {
            TextButton(onClick = { onChoose(FolderTransferMode.VIDEOS) }) {
                Text(stringResource(R.string.folder_transfer_mode_videos), color = Accent)
            }
        },
    )
}

private fun folderShareIntent(uris: List<String>, title: String): Intent {
    val parsed = uris.map(Uri::parse)
    val intent = if (parsed.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, parsed.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(parsed))
    }
    return Intent.createChooser(intent.apply {
        type = "*/*"
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }, title)
}

private fun transferredFolderText(resources: android.content.res.Resources, effect: FolderActionsEffect.Transferred): String {
    if (effect.failed > 0) return resources.getString(R.string.folder_transfer_partial, effect.done, effect.failed)
    return resources.getString(
        if (effect.kind == TransferKind.COPY) R.string.folder_copied_done else R.string.folder_moved_done,
        effect.done,
        effect.folderName,
    )
}

@Composable
private fun FolderRenameDialog(
    originalName: String,
    serverError: String?,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(originalName) { mutableStateOf(originalName) }
    val result = FolderNameValidator.validate(name)
    val error = when (result) {
        FolderNameResult.InvalidCharacters -> stringResource(R.string.folder_rename_error_invalid)
        FolderNameResult.TooLong -> stringResource(R.string.folder_rename_error_too_long)
        else -> serverError
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        tonalElevation = 0.dp,
        titleContentColor = OnBlack,
        title = { Text(stringResource(R.string.folder_rename_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.folder_rename_label)) },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { (result as? FolderNameResult.Ok)?.let { onRename(it.name) } }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = OnBlack,
                        unfocusedTextColor = OnBlack,
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Divider,
                        focusedLabelColor = Accent,
                        unfocusedLabelColor = OnBlackMuted,
                        cursorColor = Accent,
                        errorBorderColor = ErrorRed,
                        errorLabelColor = ErrorRed,
                    ),
                    modifier = Modifier.focusRequester(focus),
                )
                if (error != null) Text(error, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
            }
        },
        confirmButton = {
            val ok = result as? FolderNameResult.Ok
            TextButton(onClick = { ok?.let { onRename(it.name) } }, enabled = ok != null) {
                Text(stringResource(R.string.action_rename), color = if (ok != null) Accent else OnBlackMuted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = Accent) } },
    )
}

@Composable
private fun FolderInfoDialog(info: com.ei.ownplayer.domain.model.FolderInfo?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text(stringResource(R.string.folder_info_title)) },
        text = {
            if (info != null) {
                Column {
                    Text(info.name, style = MaterialTheme.typography.titleMedium, color = OnBlack)
                    Text(info.path, style = MaterialTheme.typography.bodySmall, color = OnBlackMuted)
                    Text(
                        stringResource(R.string.folder_info_summary, info.videoCount, SizeFormat.bytes(info.sizeBytes)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnBlack,
                    )
                    Text(
                        stringResource(R.string.folder_info_date, TimeFormat.date(info.newestDateAddedSec)),
                        style = MaterialTheme.typography.bodySmall,
                        color = OnBlackMuted,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok), color = Accent) } },
    )
}
