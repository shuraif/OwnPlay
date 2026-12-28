package com.ei.ownplayer.feature.library.folders

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.ei.ownplayer.R
import com.ei.ownplayer.domain.model.FolderTransferMode
import com.ei.ownplayer.domain.model.TransferKind
import com.ei.ownplayer.ui.theme.OwnPlayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FolderTransferModeDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun offersFolderStructureAndVideosOnlyChoices() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var selected: FolderTransferMode? = null
        compose.setContent {
            OwnPlayTheme {
                FolderTransferModeDialog(
                    kind = TransferKind.MOVE,
                    onChoose = { selected = it },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText(context.getString(R.string.folder_move_mode_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.folder_transfer_mode_folders)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.folder_transfer_mode_videos)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.folder_transfer_mode_folders)).performClick()
        compose.runOnIdle { assertEquals(FolderTransferMode.FOLDERS, selected) }
    }

    @Test
    fun videosOnlyChoiceIsReturnedSeparately() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var selected: FolderTransferMode? = null
        compose.setContent {
            OwnPlayTheme {
                FolderTransferModeDialog(
                    kind = TransferKind.COPY,
                    onChoose = { selected = it },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText(context.getString(R.string.folder_transfer_mode_videos)).performClick()
        compose.runOnIdle { assertEquals(FolderTransferMode.VIDEOS, selected) }
    }
}
