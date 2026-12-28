package com.ei.ownplayer.domain

import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.FolderSortField
import com.ei.ownplayer.domain.model.FolderTreeNode
import com.ei.ownplayer.domain.model.SortDirection
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.domain.usecase.BuildFolderTreeUseCase
import com.ei.ownplayer.domain.usecase.sortTreeEntries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildFolderTreeUseCaseTest {
    private val useCase = BuildFolderTreeUseCase()

    @Test
    fun `builds pruned path tree with same-named children kept under distinct parents`() {
        val tree = useCase.invoke(
            listOf(
                folder(1, "Movies/Season 1/", 2, size = 200),
                folder(2, "Shows/Season 1/", 3, size = 300),
            ),
            FolderSort(),
        )

        assertEquals(listOf("Movies", "Shows"), tree.map(FolderTreeNode::name))
        assertEquals(listOf("Season 1"), tree[0].children.map(FolderTreeNode::name))
        assertEquals(listOf("Season 1"), tree[1].children.map(FolderTreeNode::name))
        assertEquals("Movies/Season 1/", tree[0].children.single().path)
        assertEquals(2, tree[0].children.single().videoCount)
        assertEquals(3, tree[1].children.single().videoCount)
        assertEquals(200L, tree[0].totalSizeBytes)
        assertEquals(300L, tree[1].totalSizeBytes)
    }

    @Test
    fun `keeps direct videos alongside child branches and aggregates folder counts`() {
        val tree = useCase.invoke(
            listOf(
                folder(1, "Movies/", 2, size = 120),
                folder(2, "Movies/Extras/", 4, size = 450),
            ),
            FolderSort(),
        )
        val movies = tree.single()

        assertEquals(2, movies.directFolders.single().videoCount)
        assertEquals(1, movies.children.size)
        assertEquals(4, movies.children.single().directFolders.single().videoCount)
        assertEquals(6, movies.videoCount)
        assertEquals(570L, movies.totalSizeBytes)
        assertTrue(movies.hasNew)
    }

    @Test
    fun `sorts tree siblings using selected aggregate field and direction`() {
        val tree = useCase.invoke(
            listOf(
                folder(1, "Small/Season/", 2, size = 120),
                folder(2, "Large/Season/", 4, size = 450),
            ),
            FolderSort(FolderSortField.TOTAL_SIZE, SortDirection.DESC),
        )

        assertEquals(listOf("Large", "Small"), tree.map(FolderTreeNode::name))
    }

    @Test
    fun `sortTreeEntries interleaves subfolders and direct videos by active sort`() {
        val folders = listOf(
            FolderTreeNode(
                name = "Anime",
                path = "Movies/Anime/",
                directFolders = emptyList(),
                children = emptyList(),
                videoCount = 3,
                newCount = 0,
                totalSizeBytes = 300,
                newestDateAddedSec = 100,
            ),
            FolderTreeNode(
                name = "Comedy",
                path = "Movies/Comedy/",
                directFolders = emptyList(),
                children = emptyList(),
                videoCount = 2,
                newCount = 0,
                totalSizeBytes = 150,
                newestDateAddedSec = 300,
            ),
        )
        val videos = listOf(
            video(id = 10, name = "Bambi.mp4", size = 200, added = 200),
        )

        val byNameAsc = sortTreeEntries(folders, videos, FolderSort(FolderSortField.NAME, SortDirection.ASC))
        assertEquals(listOf("Anime", "Bambi.mp4", "Comedy"), byNameAsc.map { it.name })

        val byDateDesc = sortTreeEntries(folders, videos, FolderSort(FolderSortField.DATE_ADDED, SortDirection.DESC))
        assertEquals(listOf("Comedy", "Bambi.mp4", "Anime"), byDateDesc.map { it.name })

        val bySizeDesc = sortTreeEntries(folders, videos, FolderSort(FolderSortField.TOTAL_SIZE, SortDirection.DESC))
        assertEquals(listOf("Anime", "Bambi.mp4", "Comedy"), bySizeDesc.map { it.name })
    }

    private fun folder(id: Long, path: String, count: Int, size: Long) = VideoFolder(
        id = id,
        name = path.trimEnd('/').substringAfterLast('/'),
        path = path,
        videoCount = count,
        newCount = if (id == 1L) 1 else 0,
        totalSizeBytes = size,
        newestDateAddedSec = id,
    )
}
