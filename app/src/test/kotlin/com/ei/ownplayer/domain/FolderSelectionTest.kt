package com.ei.ownplayer.domain

import com.ei.ownplayer.domain.model.FolderSelection
import com.ei.ownplayer.domain.model.FolderActionPolicy
import com.ei.ownplayer.domain.model.FolderTransferPolicy
import com.ei.ownplayer.domain.model.TransferKind
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.domain.model.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderSelectionTest {
    @Test fun `starts empty and inactive`() {
        assertFalse(FolderSelection().isActive)
        assertEquals(0, FolderSelection().count)
    }

    @Test fun `long press starts a folder selection`() {
        val selection = FolderSelection().longPress(10)
        assertTrue(selection.isActive)
        assertTrue(10L in selection)
        assertEquals(setOf(10L), selection.ids)
    }

    @Test fun `long press while selecting toggles folders`() {
        val selection = FolderSelection().longPress(10).longPress(20)
        assertEquals(setOf(10L, 20L), selection.ids)
        assertEquals(setOf(20L), selection.longPress(10).ids)
    }

    @Test fun `deselecting the last folder leaves selection mode`() {
        assertFalse(FolderSelection(setOf(10)).toggle(10).isActive)
    }

    @Test fun `select all and prune folders`() {
        val visible = listOf(10L, 20L, 30L)
        val selection = FolderSelection().selectAll(visible)
        assertTrue(selection.allSelected(visible))
        assertEquals(setOf(10L, 30L), selection.pruned(setOf(10L, 30L)).ids)
        assertFalse(selection.pruned(emptySet()).isActive)
    }

    @Test fun `prune returns the same instance when unchanged`() {
        val selection = FolderSelection(setOf(10, 20))
        assertSame(selection, selection.pruned(setOf(10, 20, 30)))
    }

    @Test fun `nested folder selections deduplicate affected video ids`() {
        val videos = listOf(
            VideoItem(1, "content://1", "a.mp4", 10, "Parent", "Parent/", 1, 1, 1, 1, 10, "video/mp4"),
            VideoItem(2, "content://2", "b.mp4", 20, "Child", "Parent/Child/", 1, 1, 1, 1, 20, "video/mp4"),
            VideoItem(3, "content://3", "c.mp4", 30, "Other", "Other/", 1, 1, 1, 1, 30, "video/mp4"),
        )
        assertEquals(setOf(1L, 2L), FolderActionPolicy.videoIds(setOf(10, 20), videos))
        assertEquals(setOf(1L), FolderActionPolicy.videoIds(setOf(10), videos))
    }

    @Test fun `selecting a parent includes descendant folder videos`() {
        val videos = listOf(
            VideoItem(1, "content://1", "a.mp4", 10, "Parent", "Parent/", 1, 1, 1, 1, 10, "video/mp4"),
            VideoItem(2, "content://2", "b.mp4", 20, "Child", "Parent/Child/", 1, 1, 1, 1, 20, "video/mp4"),
            VideoItem(3, "content://3", "c.mp4", 30, "Sibling", "ParentSibling/", 1, 1, 1, 1, 30, "video/mp4"),
        )
        val parent = VideoFolder(10, "Parent", "Parent/", 1, 0, 1, 10)
        assertEquals(setOf(1L, 2L), FolderActionPolicy.videoIds(listOf(parent), videos))
    }

    @Test fun `empty folders are reported as having no action contents`() {
        val empty = VideoFolder(10, "Empty", "Empty/", 0, 0, 0, 0)
        assertFalse(FolderActionPolicy.hasContents(listOf(empty)))
        assertTrue(FolderActionPolicy.hasContents(listOf(empty.copy(videoCount = 1))))
    }

    @Test fun `folder transfer preserves nested paths and folder name`() {
        val parent = VideoFolder(10, "Trip", "Movies/Trip/", 1, 0, 10, 10)
        val child = VideoFolder(20, "Season", "Movies/Trip/Season/", 1, 0, 20, 20)
        val videos = listOf(
            VideoItem(1, "content://1", "a.mp4", 10, "Trip", "Movies/Trip/", 1, 1, 1, 10, 10, "video/mp4"),
            VideoItem(2, "content://2", "b.mp4", 20, "Season", "Movies/Trip/Season/", 1, 1, 1, 20, 20, "video/mp4"),
        )

        assertEquals(
            mapOf(1L to "Movies/Archive/Trip/", 2L to "Movies/Archive/Trip/Season/"),
            FolderTransferPolicy.targetPaths(TransferKind.COPY, listOf(parent, child), videos, "Movies/Archive/"),
        )
        assertEquals(
            mapOf(1L to "Trip/", 2L to "Trip/Season/"),
            FolderTransferPolicy.relativePaths(listOf(parent, child), videos),
        )
    }

    @Test fun `folder transfer chooses a unique root name when destination already contains it`() {
        val folder = VideoFolder(10, "Trip", "Movies/Trip/", 1, 0, 10, 10)
        val video = VideoItem(1, "content://1", "a.mp4", 10, "Trip", "Movies/Trip/", 1, 1, 1, 10, 10, "video/mp4")

        assertEquals(
            mapOf(1L to "Movies/Archive/Trip (1)/"),
            FolderTransferPolicy.targetPaths(
                kind = TransferKind.COPY,
                selectedFolders = listOf(folder),
                videos = listOf(video),
                destination = "Movies/Archive/",
                existingFolderPaths = listOf("Movies/Archive/Trip/Child/"),
            ),
        )
    }

    @Test fun `copying a folder into its current parent creates a sibling copy`() {
        val folder = VideoFolder(10, "Trip", "Movies/Trip/", 1, 0, 10, 10)
        val video = VideoItem(1, "content://1", "a.mp4", 10, "Trip", "Movies/Trip/", 1, 1, 1, 10, 10, "video/mp4")

        assertEquals(
            mapOf(1L to "Movies/Trip (1)/"),
            FolderTransferPolicy.targetPaths(
                kind = TransferKind.COPY,
                selectedFolders = listOf(folder),
                videos = listOf(video),
                destination = "Movies/",
                existingFolderPaths = listOf("Movies/Trip/"),
            ),
        )
        assertEquals(
            mapOf(1L to "Movies/Trip/"),
            FolderTransferPolicy.targetPaths(
                kind = TransferKind.MOVE,
                selectedFolders = listOf(folder),
                videos = listOf(video),
                destination = "Movies/",
                existingFolderPaths = listOf("Movies/Trip/"),
            ),
        )
    }

    @Test fun `empty and multi-folder selections do not enable single-folder actions`() {
        assertFalse(FolderActionPolicy.renameAllowed(0))
        assertFalse(FolderActionPolicy.renameAllowed(2))
        assertTrue(FolderActionPolicy.renameAllowed(1))
        assertEquals(emptySet<Long>(), FolderActionPolicy.videoIds(setOf(10), emptyList()))
    }
}
