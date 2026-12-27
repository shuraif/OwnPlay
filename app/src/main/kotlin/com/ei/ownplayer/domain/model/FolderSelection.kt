package com.ei.ownplayer.domain.model

/** Multi-select state for folder lists. It intentionally mirrors VideoSelection. */
data class FolderSelection(val ids: Set<Long> = emptySet()) {
    val isActive: Boolean get() = ids.isNotEmpty()
    val count: Int get() = ids.size

    operator fun contains(id: Long): Boolean = id in ids

    fun longPress(id: Long): FolderSelection =
        if (isActive) toggle(id) else FolderSelection(setOf(id))

    fun toggle(id: Long): FolderSelection =
        FolderSelection(if (id in ids) ids - id else ids + id)

    fun selectAll(visible: Collection<Long>): FolderSelection =
        FolderSelection(visible.toSet())

    fun allSelected(visible: Collection<Long>): Boolean =
        visible.isNotEmpty() && ids.containsAll(visible)

    fun pruned(visible: Set<Long>): FolderSelection =
        if (ids.all { it in visible }) this else FolderSelection(ids intersect visible)

    fun cleared(): FolderSelection = FolderSelection()
}
