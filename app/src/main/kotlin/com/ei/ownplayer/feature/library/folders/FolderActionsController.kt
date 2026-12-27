package com.ei.ownplayer.feature.library.folders

import android.app.PendingIntent
import android.net.Uri
import com.ei.ownplayer.data.media.MediaFileActions
import com.ei.ownplayer.data.media.RenameOutcome
import com.ei.ownplayer.data.media.TransferOutcome
import com.ei.ownplayer.domain.model.DestinationPolicy
import com.ei.ownplayer.domain.model.FolderInfo
import com.ei.ownplayer.domain.model.FolderActionPolicy
import com.ei.ownplayer.domain.model.FolderSelection
import com.ei.ownplayer.domain.model.MediaKeys
import com.ei.ownplayer.domain.model.TransferKind
import com.ei.ownplayer.domain.model.TransferProgress
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.domain.repository.ProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FolderActionsUiState(
    val selection: FolderSelection = FolderSelection(),
    val pendingDelete: PendingIntent? = null,
    val renameFor: VideoFolder? = null,
    val renameError: FolderRenameError? = null,
    val pendingRenameConsent: PendingIntent? = null,
    val infoFor: VideoFolder? = null,
    val info: FolderInfo? = null,
    val chooseDestinationFor: TransferKind? = null,
    val destinations: List<com.ei.ownplayer.domain.model.DestinationFolder> = emptyList(),
    val transfer: TransferProgress? = null,
    val pendingTransferConsent: PendingIntent? = null,
    val pickingFolder: Boolean = false,
    val pendingMoveDelete: PendingIntent? = null,
)

enum class FolderRenameError { NAME_TAKEN, FAILED }

sealed interface FolderActionsAction {
    data class LongPress(val folder: VideoFolder) : FolderActionsAction
    data class Toggle(val folder: VideoFolder) : FolderActionsAction
    data object SelectAll : FolderActionsAction
    data object ClearSelection : FolderActionsAction
    data class Prune(val visibleIds: Set<Long>) : FolderActionsAction
    data object Share : FolderActionsAction
    data object Delete : FolderActionsAction
    data class DeleteResult(val confirmed: Boolean) : FolderActionsAction
    data object ShowInfo : FolderActionsAction
    data object StartRename : FolderActionsAction
    data class Rename(val folder: VideoFolder, val newName: String) : FolderActionsAction
    data class RenameConsentResult(val granted: Boolean) : FolderActionsAction
    data object DismissDialog : FolderActionsAction
    data class StartTransfer(val kind: TransferKind) : FolderActionsAction
    data class ChooseDestination(val path: String) : FolderActionsAction
    data object PickOtherLocation : FolderActionsAction
    data class FolderPicked(val tree: Uri?) : FolderActionsAction
    data class MoveDeleteResult(val confirmed: Boolean) : FolderActionsAction
    data object CancelTransfer : FolderActionsAction
    data class TransferConsentResult(val granted: Boolean) : FolderActionsAction
}

sealed interface FolderActionsEffect {
    data class Deleted(val count: Int) : FolderActionsEffect
    data class Renamed(val name: String) : FolderActionsEffect
    data class Share(val uris: List<String>) : FolderActionsEffect
    data object NoContents : FolderActionsEffect
    data class Transferred(val kind: TransferKind, val done: Int, val failed: Int, val folderName: String) : FolderActionsEffect
    data class MoveKeptOriginals(val count: Int, val folderName: String) : FolderActionsEffect
    data object TransferNoSpace : FolderActionsEffect
    data class TransferFailed(val kind: TransferKind) : FolderActionsEffect
    data class TransferCancelled(val kind: TransferKind, val done: Int) : FolderActionsEffect
}

class FolderActionsController(
    private val scope: CoroutineScope,
    private val files: MediaFileActions,
    private val progress: ProgressRepository,
    private val visibleFolders: () -> List<VideoFolder>,
    private val allVideos: () -> List<VideoItem>,
) {
    private val _state = MutableStateFlow(FolderActionsUiState())
    val state: StateFlow<FolderActionsUiState> = _state.asStateFlow()
    private val _effects = Channel<FolderActionsEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var pendingDeleteItems: List<VideoItem> = emptyList()
    private var pendingRename: Pair<VideoFolder, String>? = null
    private var transferJob: kotlinx.coroutines.Job? = null
    private var pendingTransfer: Triple<TransferKind, List<VideoItem>, String>? = null
    private var pickingFor: Pair<TransferKind, List<VideoItem>>? = null
    private var pendingMoveItems: List<VideoItem> = emptyList()
    private var pendingMoveFolder = ""
    private var pendingMoveFailed = 0

    private fun selectedFolders(): List<VideoFolder> =
        visibleFolders().filter { it.id in _state.value.selection.ids }

    private fun selectedVideos(): List<VideoItem> {
        val folders = selectedFolders()
        val videoIds = FolderActionPolicy.videoIds(folders, allVideos())
        return allVideos().filter { it.id in videoIds }.distinctBy { it.id }
    }

    fun onAction(action: FolderActionsAction) {
        when (action) {
            is FolderActionsAction.LongPress -> _state.update { it.copy(selection = it.selection.longPress(action.folder.id)) }
            is FolderActionsAction.Toggle -> _state.update { it.copy(selection = it.selection.toggle(action.folder.id)) }
            FolderActionsAction.SelectAll -> _state.update { it.copy(selection = it.selection.selectAll(visibleFolders().map(VideoFolder::id))) }
            FolderActionsAction.ClearSelection -> _state.update { it.copy(selection = it.selection.cleared()) }
            is FolderActionsAction.Prune -> _state.update { it.copy(selection = it.selection.pruned(action.visibleIds)) }
            FolderActionsAction.Share -> {
                val uris = selectedVideos().map { it.uri }
                if (uris.isNotEmpty()) scope.launch { _effects.send(FolderActionsEffect.Share(uris)) }
                else scope.launch { _effects.send(FolderActionsEffect.NoContents) }
            }
            FolderActionsAction.Delete -> {
                val items = selectedVideos()
                if (items.isEmpty()) {
                    scope.launch { _effects.send(FolderActionsEffect.NoContents) }
                    return
                }
                pendingDeleteItems = items
                _state.update { it.copy(pendingDelete = files.deleteRequest(items)) }
            }
            is FolderActionsAction.DeleteResult -> onDeleteResult(action.confirmed)
            FolderActionsAction.ShowInfo -> selectedFolders().singleOrNull()?.let(::showInfo)
            FolderActionsAction.StartRename -> selectedFolders().singleOrNull()?.let { folder ->
                _state.update { it.copy(renameFor = folder, renameError = null) }
            }
            is FolderActionsAction.Rename -> rename(action.folder, action.newName)
            is FolderActionsAction.RenameConsentResult -> {
                _state.update { it.copy(pendingRenameConsent = null) }
                val pending = pendingRename
                pendingRename = null
                if (action.granted && pending != null) rename(pending.first, pending.second)
            }
            FolderActionsAction.DismissDialog -> _state.update {
                it.copy(infoFor = null, info = null, renameFor = null, renameError = null, chooseDestinationFor = null, destinations = emptyList())
            }
            is FolderActionsAction.StartTransfer -> {
                val items = selectedVideos()
                if (items.isEmpty()) {
                    scope.launch { _effects.send(FolderActionsEffect.NoContents) }
                    return
                }
                if (_state.value.transfer != null) return
                _state.update {
                    it.copy(
                        chooseDestinationFor = action.kind,
                        destinations = DestinationPolicy.folders(allVideos(), items, action.kind),
                    )
                }
            }
            is FolderActionsAction.ChooseDestination -> {
                val kind = _state.value.chooseDestinationFor ?: return
                _state.update { it.copy(chooseDestinationFor = null, destinations = emptyList()) }
                transfer(kind, selectedVideos(), action.path)
            }
            FolderActionsAction.PickOtherLocation -> {
                val kind = _state.value.chooseDestinationFor ?: return
                pickingFor = kind to selectedVideos()
                _state.update { it.copy(chooseDestinationFor = null, destinations = emptyList(), pickingFolder = true) }
            }
            is FolderActionsAction.FolderPicked -> {
                _state.update { it.copy(pickingFolder = false) }
                val (kind, items) = pickingFor ?: return
                pickingFor = null
                val tree = action.tree ?: return
                val mapped = DestinationPolicy.pathFromDocumentId(files.treeDocumentId(tree))
                    ?.takeIf { DestinationPolicy.isAllowed(kind, it) }
                if (mapped != null) transfer(kind, items, mapped) else transferToTree(kind, items, tree)
            }
            is FolderActionsAction.MoveDeleteResult -> onMoveDeleteResult(action.confirmed)
            FolderActionsAction.CancelTransfer -> transferJob?.cancel()
            is FolderActionsAction.TransferConsentResult -> {
                _state.update { it.copy(pendingTransferConsent = null) }
                val pending = pendingTransfer
                pendingTransfer = null
                if (action.granted && pending != null) transfer(pending.first, pending.second, pending.third)
            }
        }
    }

    private fun showInfo(folder: VideoFolder) {
        _state.update { it.copy(infoFor = folder, info = FolderInfo(folder.name, folder.path, folder.videoCount, folder.totalSizeBytes, folder.newestDateAddedSec)) }
    }

    private fun onDeleteResult(confirmed: Boolean) {
        val items = pendingDeleteItems
        pendingDeleteItems = emptyList()
        _state.update { it.copy(pendingDelete = null) }
        if (!confirmed || items.isEmpty()) return
        scope.launch {
            progress.delete(items.map { MediaKeys.forMediaStoreId(it.id) })
            _state.update { it.copy(selection = it.selection.cleared()) }
            _effects.send(FolderActionsEffect.Deleted(items.size))
        }
    }

    private fun rename(folder: VideoFolder, newName: String) {
        val items = allVideos()
        scope.launch {
            when (val outcome = files.renameFolder(folder, items, newName)) {
                RenameOutcome.Done -> {
                    _state.update { it.copy(renameFor = null, renameError = null, selection = it.selection.cleared()) }
                    _effects.send(FolderActionsEffect.Renamed(newName))
                }
                is RenameOutcome.NeedsConsent -> {
                    pendingRename = folder to newName
                    _state.update { it.copy(pendingRenameConsent = outcome.intent, renameError = null) }
                }
                RenameOutcome.NameTaken -> _state.update { it.copy(renameError = FolderRenameError.NAME_TAKEN) }
                RenameOutcome.Failed -> _state.update { it.copy(renameError = FolderRenameError.FAILED) }
            }
        }
    }

    private fun transfer(kind: TransferKind, items: List<VideoItem>, destPath: String) {
        if (items.isEmpty() || transferJob?.isActive == true) return
        val folderName = destPath.trimEnd('/').substringAfterLast('/')
        transferJob = scope.launch {
            _state.update { it.copy(transfer = TransferProgress(kind, 1, items.size, items.first().name)) }
            var lastCompleted = 0
            try {
                val outcome = files.transfer(kind, items, destPath) { progress ->
                    lastCompleted = progress.completed
                    _state.update { it.copy(transfer = progress) }
                }
                when (outcome) {
                    is TransferOutcome.Done -> {
                        _state.update { it.copy(selection = it.selection.cleared()) }
                        _effects.send(FolderActionsEffect.Transferred(kind, outcome.done, outcome.failed, folderName))
                    }
                    is TransferOutcome.NeedsConsent -> {
                        pendingTransfer = Triple(kind, items, destPath)
                        _state.update { it.copy(pendingTransferConsent = outcome.intent) }
                    }
                    TransferOutcome.NoSpace -> _effects.send(FolderActionsEffect.TransferNoSpace)
                    TransferOutcome.Failed, is TransferOutcome.NeedsDeleteConfirmation ->
                        _effects.send(FolderActionsEffect.TransferFailed(kind))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _state.update { it.copy(selection = it.selection.cleared()) }
                scope.launch { _effects.send(FolderActionsEffect.TransferCancelled(kind, lastCompleted)) }
                throw e
            } finally {
                _state.update { it.copy(transfer = null) }
            }
        }
    }

    private fun transferToTree(kind: TransferKind, items: List<VideoItem>, tree: Uri) {
        if (items.isEmpty() || transferJob?.isActive == true) return
        transferJob = scope.launch {
            _state.update { it.copy(transfer = TransferProgress(kind, 1, items.size, items.first().name)) }
            var lastCompleted = 0
            try {
                val folder = files.treeFolderName(tree)
                when (val outcome = files.transferToTree(kind, items, tree) { progress ->
                    lastCompleted = progress.completed
                    _state.update { it.copy(transfer = progress) }
                }) {
                    is TransferOutcome.Done -> {
                        _state.update { it.copy(selection = it.selection.cleared()) }
                        _effects.send(FolderActionsEffect.Transferred(kind, outcome.done, outcome.failed, folder))
                    }
                    is TransferOutcome.NeedsDeleteConfirmation -> {
                        pendingMoveItems = outcome.copied
                        pendingMoveFolder = folder
                        pendingMoveFailed = outcome.failed
                        _state.update { it.copy(pendingMoveDelete = outcome.intent) }
                    }
                    TransferOutcome.NoSpace -> _effects.send(FolderActionsEffect.TransferNoSpace)
                    else -> _effects.send(FolderActionsEffect.TransferFailed(kind))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _state.update { it.copy(selection = it.selection.cleared()) }
                scope.launch { _effects.send(FolderActionsEffect.TransferCancelled(kind, lastCompleted)) }
                throw e
            } finally {
                _state.update { it.copy(transfer = null) }
            }
        }
    }

    private fun onMoveDeleteResult(confirmed: Boolean) {
        val items = pendingMoveItems
        val folder = pendingMoveFolder
        val failed = pendingMoveFailed
        pendingMoveItems = emptyList()
        pendingMoveFailed = 0
        _state.update { it.copy(pendingMoveDelete = null) }
        if (items.isEmpty()) return
        scope.launch {
            _state.update { it.copy(selection = it.selection.cleared()) }
            if (confirmed) {
                progress.delete(items.map { MediaKeys.forMediaStoreId(it.id) })
                _effects.send(FolderActionsEffect.Transferred(TransferKind.MOVE, items.size, failed, folder))
            } else {
                _effects.send(FolderActionsEffect.MoveKeptOriginals(items.size, folder))
            }
        }
    }
}
