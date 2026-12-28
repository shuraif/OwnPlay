package com.ei.ownplayer.data.media

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.MetadataRetriever
import com.ei.ownplayer.core.common.DispatcherProvider
import com.ei.ownplayer.core.common.awaitOnMain
import com.ei.ownplayer.domain.model.DestinationPolicy
import com.ei.ownplayer.domain.model.FileInfo
import com.ei.ownplayer.domain.model.StreamInfo
import com.ei.ownplayer.domain.model.StreamKind
import com.ei.ownplayer.domain.model.TransferKind
import com.ei.ownplayer.domain.model.TransferProgress
import com.ei.ownplayer.domain.model.UniqueName
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.domain.model.VideoItem
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface RenameOutcome {
    data object Done : RenameOutcome

    /** The app does not own the file: the user must approve via this system dialog, then the rename is retried. */
    data class NeedsConsent(val intent: PendingIntent) : RenameOutcome

    data object NameTaken : RenameOutcome
    data object Failed : RenameOutcome
}

sealed interface TransferOutcome {
    /** [done] files were moved or copied; [failed] could not be (the others in the batch still went through). */
    data class Done(val done: Int, val failed: Int) : TransferOutcome

    /** Move only: the app does not own the files, so the user must approve write access; the move is then retried. */
    data class NeedsConsent(val intent: PendingIntent) : TransferOutcome

    /**
     * Move through the folder picker: [copied] were copied, and deleting their originals needs the user's confirmation
     * ([intent]); until then both exist. [failed] could not be copied and are untouched.
     */
    data class NeedsDeleteConfirmation(val intent: PendingIntent, val copied: List<VideoItem>, val failed: Int) : TransferOutcome

    data object NoSpace : TransferOutcome
    data object Failed : TransferOutcome
}

/** "View info", "Rename", "Copy" and "Move" for library videos. MediaStore is the source of truth, so both go through it. */
@Singleton
class MediaFileActions @Inject constructor(
    @ApplicationContext private val context: Context,
    private val contentResolver: ContentResolver,
    private val dispatchers: DispatcherProvider,
) {
    /**
     * Reads container and stream details with Media3's own extractors, the same ones playback uses. The platform
     * `MediaExtractor` was tried first and silently drops streams the device cannot decode (AC-3, SRT in MKV, ...), so
     * the dialog listed fewer tracks than the file has. Never throws; unreadable parts stay empty.
     */
    suspend fun info(video: VideoItem): FileInfo {
        val base = FileInfo(
            name = video.name,
            path = video.folderPath.ifBlank { null },
            sizeBytes = video.sizeBytes,
            durationMs = video.durationMs,
            mimeType = video.mimeType.ifBlank { null },
            dateAddedSec = video.dateAddedSec,
        )
        val groups = try {
            withContext(dispatchers.main) {
                MetadataRetriever.Builder(context, MediaItem.fromUri(video.uri)).build().use { it.retrieveTrackGroups().awaitOnMain(context) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return base // unreadable or unsupported container: show what MediaStore knows
        }
        val streams = (0 until groups.length).flatMap { g ->
            val group = groups[g]
            (0 until group.length).map { t -> stream(group.getFormat(t)) }
        }
        return base.copy(streams = streams)
    }

    private fun stream(format: Format): StreamInfo {
        val mime = if (format.sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) format.codecs ?: format.sampleMimeType else format.sampleMimeType
        val kind = when (MimeTypes.getTrackType(mime)) {
            C.TRACK_TYPE_VIDEO -> StreamKind.VIDEO
            C.TRACK_TYPE_AUDIO -> StreamKind.AUDIO
            C.TRACK_TYPE_TEXT -> StreamKind.SUBTITLE
            else -> StreamKind.OTHER
        }
        return StreamInfo(
            kind = kind,
            mimeType = mime,
            language = format.language?.takeIf { it.isNotBlank() && it != "und" },
            width = format.width.coerceAtLeast(0),
            height = format.height.coerceAtLeast(0),
            frameRate = format.frameRate.takeIf { it > 0f } ?: 0f,
            bitrate = format.bitrate.takeIf { it > 0 } ?: 0,
            channels = format.channelCount.coerceAtLeast(0),
            sampleRate = format.sampleRate.coerceAtLeast(0),
        )
    }

    /** Renames a MediaStore video in place, keeping its folder. [newName] must already be validated. */
    suspend fun rename(video: VideoItem, newName: String): RenameOutcome = withContext(dispatchers.io) {
        val uri = Uri.parse(video.uri)
        if (nameTaken(video, newName)) return@withContext RenameOutcome.NameTaken
        try {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, newName) }
            if (contentResolver.update(uri, values, null, null) > 0) RenameOutcome.Done else RenameOutcome.Failed
        } catch (e: RecoverableSecurityException) {
            RenameOutcome.NeedsConsent(e.userAction.actionIntent)
        } catch (_: SecurityException) {
            // Not ours and not recoverable from the exception: ask for write access explicitly (Android 11+).
            RenameOutcome.NeedsConsent(MediaStore.createWriteRequest(contentResolver, listOf(uri)))
        } catch (_: IllegalStateException) {
            // MediaStore refuses a name that already exists in the folder.
            RenameOutcome.NameTaken
        } catch (_: IllegalArgumentException) {
            RenameOutcome.Failed
        }
    }

    /** Renames a MediaStore folder by moving every video in that exact folder to the sibling destination. */
    suspend fun renameFolder(folder: VideoFolder, videos: List<VideoItem>, newName: String): RenameOutcome =
        withContext(dispatchers.io) {
            val selected = videos.filter { it.folderId == folder.id }
            if (selected.isEmpty()) return@withContext RenameOutcome.Failed

            val cleanPath = folder.path.trim().trimEnd('/')
            val slash = cleanPath.lastIndexOf('/')
            val parent = if (slash >= 0) cleanPath.substring(0, slash + 1) else ""
            val destination = "$parent$newName/"

            if (cleanPath != destination.trimEnd('/') && folderNameTaken(destination)) {
                return@withContext RenameOutcome.NameTaken
            }

            val uris = selected.map { Uri.parse(it.uri) }
            try {
                var changed = 0
                selected.forEach { video ->
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, destination)
                    }
                    changed += contentResolver.update(Uri.parse(video.uri), values, null, null)
                }
                if (changed > 0) RenameOutcome.Done else RenameOutcome.Failed
            } catch (e: RecoverableSecurityException) {
                RenameOutcome.NeedsConsent(e.userAction.actionIntent)
            } catch (_: SecurityException) {
                RenameOutcome.NeedsConsent(MediaStore.createWriteRequest(contentResolver, uris))
            } catch (_: IllegalStateException) {
                RenameOutcome.NameTaken
            } catch (_: IllegalArgumentException) {
                RenameOutcome.Failed
            }
        }

    /**
     * A system confirmation for deleting [videos] (CLAUDE.md §5.1.4: delete is always confirmed by the system dialog).
     * Nothing is deleted until the user approves it; the result is delivered to the activity result launcher.
     */
    fun deleteRequest(videos: List<VideoItem>): PendingIntent =
        MediaStore.createDeleteRequest(contentResolver, videos.map { Uri.parse(it.uri) })

    /**
     * Copies or moves [videos] into [destPath] (MediaStore `RELATIVE_PATH`, e.g. `Movies/Trips/`), or into
     * per-video paths from [destinationPaths] to preserve the selected folder tree.
     *
     * Move changes the folder of the same MediaStore row, so the video keeps its id, its watch progress and its
     * thumbnail, and no bytes are copied. Copy writes a new row: the bytes are streamed in 256 KB chunks into a
     * pending row (invisible to other apps until finished), after a free-space check, and a cancelled or failed copy
     * deletes its half-written row. A name already used in the destination gets ` (1)`, ` (2)`, ... added.
     * [onProgress] is called at most about ten times a second.
     */
    suspend fun transfer(
        kind: TransferKind,
        videos: List<VideoItem>,
        destPath: String,
        destinationPaths: Map<Long, String>? = null,
        onProgress: (TransferProgress) -> Unit,
    ): TransferOutcome = withContext(dispatchers.io) {
        val dest = DestinationPolicy.normalize(destPath)
        if (dest == null || videos.isEmpty() || !DestinationPolicy.isAllowed(kind, dest)) return@withContext TransferOutcome.Failed
        val destinations = videos.associate { video ->
            val path = DestinationPolicy.normalize(destinationPaths?.get(video.id) ?: dest)
            video.id to (path?.takeIf { DestinationPolicy.isAllowed(kind, it) } ?: return@withContext TransferOutcome.Failed)
        }
        if (kind == TransferKind.COPY) {
            val needed = videos.sumOf { it.sizeBytes }
            if (needed > freeBytes() - SPACE_MARGIN_BYTES) return@withContext TransferOutcome.NoSpace
        }
        val totalBytes = if (kind == TransferKind.COPY) videos.sumOf { it.sizeBytes } else 0L
        // Names chosen so far in each destination directory, so batch items never overwrite one another.
        val chosen = mutableMapOf<String, MutableSet<String>>()
        var done = 0
        var failed = 0
        var bytesBefore = 0L
        videos.forEachIndexed { i, video ->
            val itemDestination = destinations.getValue(video.id)
            val namesChosen = chosen.getOrPut(itemDestination) { mutableSetOf() }
            val base = TransferProgress(kind, i + 1, videos.size, video.name, bytesBefore, totalBytes, completed = done)
            onProgress(base)
            // A move ignores the video's own row, so it is not renamed against itself (also when the batch is retried
            // after consent, when some of its videos have already moved).
            val own = if (kind == TransferKind.MOVE) video.id else null
            if (kind == TransferKind.MOVE && DestinationPolicy.normalize(video.folderPath) == itemDestination) {
                done++ // already in the destination
            } else {
                val name = UniqueName.pick(video.name, namesIn(itemDestination, own) + namesChosen)
                val result = when (kind) {
                    TransferKind.MOVE -> move(video, itemDestination, name, videos)
                    TransferKind.COPY -> copy(video, itemDestination, name) { copied -> onProgress(base.copy(bytesDone = bytesBefore + copied)) }
                }
                when (result) {
                    is FileResult.Ok -> { done++; namesChosen.add(name.lowercase()) }
                    is FileResult.Consent -> return@withContext TransferOutcome.NeedsConsent(result.intent)
                    FileResult.NoSpace -> return@withContext if (done == 0) TransferOutcome.NoSpace else TransferOutcome.Done(done, videos.size - done)
                    FileResult.Failed -> failed++
                }
            }
            bytesBefore += video.sizeBytes
        }
        if (done == 0 && failed > 0) TransferOutcome.Failed else TransferOutcome.Done(done, failed)
    }

    private sealed interface FileResult {
        data object Ok : FileResult
        data class Consent(val intent: PendingIntent) : FileResult
        data object NoSpace : FileResult
        data object Failed : FileResult
    }

    private fun move(video: VideoItem, dest: String, name: String, all: List<VideoItem>): FileResult = try {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.RELATIVE_PATH, dest)
            if (name != video.name) put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        }
        if (contentResolver.update(Uri.parse(video.uri), values, null, null) > 0) FileResult.Ok else FileResult.Failed
    } catch (_: SecurityException) {
        // Not our files: one system dialog covers the whole batch (Android 11+), then the move is retried.
        FileResult.Consent(MediaStore.createWriteRequest(contentResolver, all.map { Uri.parse(it.uri) }))
    } catch (_: IllegalStateException) {
        FileResult.Failed
    } catch (_: IllegalArgumentException) {
        FileResult.Failed
    }

    private suspend fun copy(video: VideoItem, dest: String, name: String, onBytes: (Long) -> Unit): FileResult {
        val collection = if (dest.substringBefore('/') == "Download") {
            MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.RELATIVE_PATH, dest)
            video.mimeType.takeIf { it.isNotBlank() }?.let { put(MediaStore.MediaColumns.MIME_TYPE, it) }
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val target = try {
            contentResolver.insert(collection, values)
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        } ?: return FileResult.Failed
        var finished = false
        try {
            if (!pipe(Uri.parse(video.uri), target, onBytes)) return FileResult.Failed
            contentResolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            finished = true
            return FileResult.Ok
        } catch (e: java.io.IOException) {
            return ioFailure(e)
        } catch (_: SecurityException) {
            return FileResult.Failed
        } finally {
            // Cancelled, failed or unreadable: never leave a half-written copy behind.
            if (!finished) withContext(NonCancellable) { runCatching { contentResolver.delete(target, null, null) } }
        }
    }

    /** Streams [from] into [to] in 256 KB chunks, checking for cancellation each time. `false` if a stream would not open. */
    private suspend fun pipe(from: Uri, to: Uri, onBytes: (Long) -> Unit): Boolean {
        val input = contentResolver.openInputStream(from) ?: return false
        val output = contentResolver.openOutputStream(to) ?: run { input.close(); return false }
        input.use { src ->
            output.use { dst ->
                val buffer = ByteArray(CHUNK_BYTES)
                var copied = 0L
                var lastReport = 0L
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = src.read(buffer)
                    if (n < 0) break
                    dst.write(buffer, 0, n)
                    copied += n
                    val now = System.nanoTime()
                    if (now - lastReport > REPORT_EVERY_NS) { lastReport = now; onBytes(copied) }
                }
                dst.flush()
                onBytes(copied)
            }
        }
        return true
    }

    /** A full disk shows up as an `IOException` while writing. */
    private fun ioFailure(e: java.io.IOException): FileResult =
        if (e.message?.contains("ENOSPC", ignoreCase = true) == true || freeBytes() < SPACE_MARGIN_BYTES) FileResult.NoSpace else FileResult.Failed

    /** The document id of a folder picked with the system folder picker, e.g. `primary:Movies/Trips`. */
    fun treeDocumentId(tree: Uri): String = DocumentsContract.getTreeDocumentId(tree)

    /** The picked folder's own name, for the "Copied 2 videos to X" message. */
    fun treeFolderName(tree: Uri): String {
        val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val fromProvider = try {
            contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (_: Exception) {
            null
        }
        return fromProvider?.takeIf { it.isNotBlank() } ?: DocumentsContract.getTreeDocumentId(tree).substringAfterLast('/').substringAfterLast(':')
    }

    /**
     * Copies [videos] into a folder the user picked with the system folder picker ([tree]); the app was granted write
     * access to that folder only. Used for places MediaStore will not take, such as `Documents` or an SD card.
     *
     * Copy writes the files and is done. Move cannot change a MediaStore row's folder here, so it copies first and then
     * asks, with one system dialog for the whole batch, to delete the originals ([TransferOutcome.NeedsDeleteConfirmation]);
     * an original is never deleted unless its copy finished. The moved file is a new file, so its watch progress is
     * not carried over. The free space of an arbitrary folder is not known up front, so a full disk is caught as it happens.
     */
    suspend fun transferToTree(
        kind: TransferKind,
        videos: List<VideoItem>,
        tree: Uri,
        relativeFolderPaths: Map<Long, String>? = null,
        onProgress: (TransferProgress) -> Unit,
    ): TransferOutcome = withContext(dispatchers.io) {
        if (videos.isEmpty()) return@withContext TransferOutcome.Failed
        val treeId = DocumentsContract.getTreeDocumentId(tree)
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, treeId)
        val totalBytes = videos.sumOf { it.sizeBytes }
        val rootTaken = treeChildNames(tree, parent).toMutableSet()
        val resolvedRoots = mutableMapOf<String, String>()
        val takenByParent = mutableMapOf<String, MutableSet<String>>()
        val copied = mutableListOf<VideoItem>()
        var failed = 0
        var bytesBefore = 0L
        var diskFull = false
        for ((i, video) in videos.withIndex()) {
            val base = TransferProgress(kind, i + 1, videos.size, video.name, bytesBefore, totalBytes, completed = copied.size)
            onProgress(base)
            val relativePath = relativeFolderPaths?.get(video.id)?.trim('/')?.takeIf { it.isNotBlank() }
            var destinationParent = parent
            var directoryReady = true
            if (relativePath != null) {
                val segments = relativePath.split('/').filter { it.isNotBlank() }
                if (segments.isEmpty()) directoryReady = false
                else {
                    val requestedRoot = segments.first()
                    val rootName = resolvedRoots.getOrPut(requestedRoot.lowercase()) {
                        val unique = UniqueName.pick(requestedRoot, rootTaken)
                        rootTaken += unique.lowercase()
                        unique
                    }
                    destinationParent = ensureTreeDirectory(tree, destinationParent, rootName) ?: run {
                        directoryReady = false
                        parent
                    }
                    for (segment in segments.drop(1)) {
                        if (!directoryReady) break
                        destinationParent = ensureTreeDirectory(tree, destinationParent, segment) ?: run {
                            directoryReady = false
                            destinationParent
                        }
                    }
                }
            }
            if (!directoryReady) {
                failed++
                bytesBefore += video.sizeBytes
                continue
            }
            val parentKey = destinationParent.toString()
            val taken = takenByParent.getOrPut(parentKey) { treeChildNames(tree, destinationParent).toMutableSet() }
            val name = UniqueName.pick(video.name, taken)
            when (copyToTree(video, destinationParent, name) { done -> onProgress(base.copy(bytesDone = bytesBefore + done)) }) {
                FileResult.Ok -> { copied.add(video); taken.add(name.lowercase()) }
                FileResult.NoSpace -> { diskFull = true; failed += videos.size - i; break }
                else -> failed++
            }
            bytesBefore += video.sizeBytes
        }
        when {
            copied.isEmpty() -> if (diskFull) TransferOutcome.NoSpace else TransferOutcome.Failed
            kind == TransferKind.COPY -> TransferOutcome.Done(copied.size, failed)
            else -> TransferOutcome.NeedsDeleteConfirmation(deleteRequest(copied), copied, failed)
        }
    }

    private fun ensureTreeDirectory(tree: Uri, parent: Uri, name: String): Uri? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(parent))
        return try {
            val existing = contentResolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, null,
            )?.use { cursor ->
                var directory: Uri? = null
                while (cursor.moveToNext()) {
                    if (cursor.getString(1) == name) {
                        if (cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
                            directory = DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))
                        } else {
                            return null
                        }
                    }
                }
                directory
            }
            existing ?: DocumentsContract.createDocument(
                contentResolver,
                parent,
                DocumentsContract.Document.MIME_TYPE_DIR,
                name,
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun copyToTree(video: VideoItem, parent: Uri, name: String, onBytes: (Long) -> Unit): FileResult {
        val target = try {
            DocumentsContract.createDocument(contentResolver, parent, video.mimeType.ifBlank { "application/octet-stream" }, name)
        } catch (_: Exception) {
            null
        } ?: return FileResult.Failed
        var finished = false
        try {
            if (!pipe(Uri.parse(video.uri), target, onBytes)) return FileResult.Failed
            finished = true
            return FileResult.Ok
        } catch (e: java.io.IOException) {
            return ioFailure(e)
        } catch (_: SecurityException) {
            return FileResult.Failed
        } finally {
            if (!finished) withContext(NonCancellable) { runCatching { DocumentsContract.deleteDocument(contentResolver, target) } }
        }
    }

    /** Lower-cased names already in the picked folder, so a copy never lands on top of a file. */
    private fun treeChildNames(tree: Uri, parent: Uri): Set<String> = try {
        contentResolver.query(
            DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(parent)),
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { c -> buildSet { while (c.moveToNext()) c.getString(0)?.let { add(it.lowercase()) } } } ?: emptySet()
    } catch (_: Exception) {
        emptySet()
    }

    /** Lower-cased file names already in [relativePath], except the row [excludeId]; so a copy or move never clashes. */
    private fun namesIn(relativePath: String, excludeId: Long?): Set<String> = try {
        val exclude = excludeId != null
        contentResolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
            arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?" + if (exclude) " AND ${MediaStore.MediaColumns._ID} != ?" else "",
            if (exclude) arrayOf(relativePath, excludeId.toString()) else arrayOf(relativePath),
            null,
        )?.use { c ->
            buildSet { while (c.moveToNext()) c.getString(0)?.let { add(it.lowercase()) } }
        } ?: emptySet()
    } catch (_: SecurityException) {
        emptySet()
    }

    @Suppress("DEPRECATION") // the external storage root is the volume a copy is written to; no replacement API exists for it
    private fun freeBytes(): Long = StatFs(Environment.getExternalStorageDirectory().path).availableBytes

    private fun nameTaken(video: VideoItem, newName: String): Boolean = try {
        contentResolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns._ID} != ?",
            arrayOf(video.folderPath, newName, video.id.toString()),
            null,
        )?.use { it.count > 0 } ?: false
    } catch (_: SecurityException) {
        false
    }

    private fun folderNameTaken(destination: String): Boolean = try {
        contentResolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(destination),
            null,
        )?.use { it.count > 0 } ?: false
    } catch (_: SecurityException) {
        false
    }

    private companion object {
        const val CHUNK_BYTES = 256 * 1024
        const val REPORT_EVERY_NS = 100_000_000L
        /** Kept free after a copy so the phone is not left at zero bytes. */
        const val SPACE_MARGIN_BYTES = 50L * 1024 * 1024
    }
}
