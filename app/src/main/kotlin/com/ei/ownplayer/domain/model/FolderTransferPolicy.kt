package com.ei.ownplayer.domain.model

/** Path planning for moving/copying selected folder trees while preserving their relative structure. */
object FolderTransferPolicy {
    fun roots(selected: Collection<VideoFolder>): List<VideoFolder> {
        val sorted = selected.distinctBy { normalize(it.path) }.sortedBy { normalize(it.path).length }
        return sorted.filter { folder ->
            val path = normalize(folder.path)
            sorted.none { parent ->
                parent.id != folder.id && path.startsWith(normalize(parent.path)) &&
                    path != normalize(parent.path)
            }
        }
    }

    fun targetPaths(
        kind: TransferKind,
        selectedFolders: Collection<VideoFolder>,
        videos: Collection<VideoItem>,
        destination: String,
        existingFolderPaths: Collection<String> = emptyList(),
    ): Map<Long, String>? {
        val destinationPath = DestinationPolicy.normalize(destination) ?: return null
        val selectedRoots = roots(selectedFolders)
        if (selectedRoots.isEmpty()) return null

        val takenNames = existingFolderPaths.mapNotNull { folderPath ->
            val path = DestinationPolicy.normalize(folderPath) ?: return@mapNotNull null
            if (!path.startsWith(destinationPath)) return@mapNotNull null
            path.removePrefix(destinationPath).substringBefore('/').takeIf { it.isNotBlank() }?.lowercase()
        }.toMutableSet()
        val targetRootById = mutableMapOf<Long, String>()
        selectedRoots.forEach { folder ->
            val sourcePath = normalize(folder.path)
            val name = folderName(folder)
            val sameLocation = sourcePath == DestinationPolicy.normalize(destinationPath + name)
            val targetName = if (sameLocation && kind == TransferKind.MOVE) name else UniqueName.pick(name, takenNames)
            takenNames += targetName.lowercase()
            targetRootById[folder.id] = DestinationPolicy.normalize("$destinationPath$targetName") ?: return null
        }

        val result = linkedMapOf<Long, String>()
        videos.forEach { video ->
            val sourcePath = normalize(video.folderPath)
            val root = selectedRoots
                .filter { sourcePath.startsWith(normalize(it.path)) }
                .maxByOrNull { normalize(it.path).length }
                ?: return@forEach
            val rootPath = normalize(root.path)
            val relative = sourcePath.removePrefix(rootPath)
            val target = DestinationPolicy.normalize((targetRootById.getValue(root.id) + relative))
                ?: return null
            result[video.id] = target
        }
        if (result.keys != videos.map { it.id }.toSet()) return null
        return result
    }

    /** Destination-relative paths such as `Trips/` and `Trips/Season 1/` for a document-tree transfer. */
    fun relativePaths(
        selectedFolders: Collection<VideoFolder>,
        videos: Collection<VideoItem>,
    ): Map<Long, String> {
        val selectedRoots = roots(selectedFolders)
        val rootNames = mutableSetOf<String>()
        val targetRootNames = selectedRoots.associate { folder ->
            val name = UniqueName.pick(folderName(folder), rootNames)
            rootNames += name.lowercase()
            folder.id to "$name/"
        }
        return videos.mapNotNull { video ->
            val sourcePath = normalize(video.folderPath)
            val root = selectedRoots
                .filter { sourcePath.startsWith(normalize(it.path)) }
                .maxByOrNull { normalize(it.path).length }
                ?: return@mapNotNull null
            val relative = sourcePath.removePrefix(normalize(root.path))
            video.id to (targetRootNames.getValue(root.id) + relative)
        }.toMap()
    }

    private fun normalize(path: String): String =
        path.replace('\\', '/').trim().trim('/').let { if (it.isEmpty()) "" else "$it/" }

    private fun folderName(folder: VideoFolder): String =
        normalize(folder.path).trimEnd('/').substringAfterLast('/').ifBlank { folder.name }
}
