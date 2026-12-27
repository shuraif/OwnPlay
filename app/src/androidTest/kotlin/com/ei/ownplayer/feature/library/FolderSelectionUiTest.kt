package com.ei.ownplayer.feature.library

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.ei.ownplayer.R
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.feature.library.components.FolderRow
import com.ei.ownplayer.ui.theme.OwnPlayTheme
import org.junit.Rule
import org.junit.Test

class FolderSelectionUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun selectedFolderShowsHighlightAndFolderName() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = VideoFolder(
            id = 10,
            name = "Camera",
            path = "Camera/",
            videoCount = 3,
            newCount = 0,
            totalSizeBytes = 1024,
            newestDateAddedSec = 100,
        )

        compose.setContent {
            OwnPlayTheme {
                FolderRow(folder = folder, onClick = {}, selected = true)
            }
        }

        compose.onNodeWithText("Camera").assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.cd_selected)).assertIsDisplayed()
    }

    @Test
    fun unselectedFolderShowsUnselectedIndicator() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = VideoFolder(10, "Downloads", "Download/", 0, 0, 0, 0)

        compose.setContent {
            OwnPlayTheme {
                FolderRow(folder = folder, onClick = {}, selected = false)
            }
        }

        compose.onNodeWithText("Downloads").assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.cd_not_selected)).assertIsDisplayed()
    }
}
