package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Your lists, as on the website: a long press, Rename, and the name is typed over where it stands (rename brief 11.12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp")
class RenameInYourListsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val renames = mutableListOf<Pair<Long, String>>()

    private fun show(asPictures: Boolean) {
        var mode: HomeMode by mutableStateOf(HomeMode.Browsing)
        composeRule.setContent {
            TierYourLifeTheme {
                TierListsScreenContent(
                    state = TierListsUiState.Success(
                        lists = listOf(board(1), board(2)),
                        totalListCount = 2,
                        rankedCount = 0,
                        mode = mode,
                        asPictures = asPictures,
                    ),
                    onTierListClick = {},
                    onLongPressCard = { mode = HomeMode.Selecting(setOf(it)) },
                    onToggleSelected = { id ->
                        val now = (mode as HomeMode.Selecting).selectedIds
                        mode = HomeMode.Selecting(if (id in now) now - id else now + id)
                    },
                    onCloseSelection = { mode = HomeMode.Browsing },
                    onRenameList = { id, name -> renames += id to name },
                )
            }
        }
    }

    private fun renameTheSecond(asPictures: Boolean) {
        show(asPictures)
        composeRule.onNodeWithText("Board 2").performTouchInput { longClick() }
        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_RENAME).performClick()

        val field = composeRule.onNodeWithTag(TierListsTestTags.RENAME_FIELD)
        field.assertIsFocused()
        field.performTextReplacement("Road trips")
        field.performImeAction()

        composeRule.runOnIdle { assertEquals(listOf(2L to "Road trips"), renames) }
        composeRule.onNodeWithTag(TierListsTestTags.RENAME_FIELD).assertDoesNotExist()
    }

    @Test
    fun aListInRows_isRenamedWhereItStands() = renameTheSecond(asPictures = false)

    @Test
    fun aListAsAPicture_isRenamedWhereItStands() = renameTheSecond(asPictures = true)

    @Test
    fun twoTicked_offerNoRename() {
        show(asPictures = false)
        composeRule.onNodeWithText("Board 1").performTouchInput { longClick() }
        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_RENAME).assertExists()
        composeRule.onNodeWithText("Board 2").performClick()
        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_RENAME).assertDoesNotExist()
    }

    @Test
    fun anEmptyName_keepsTheOldOne() {
        show(asPictures = false)
        composeRule.onNodeWithText("Board 1").performTouchInput { longClick() }
        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_RENAME).performClick()
        composeRule.onNodeWithTag(TierListsTestTags.RENAME_FIELD).performTextReplacement("   ")
        composeRule.onNodeWithTag(TierListsTestTags.RENAME_FIELD).performImeAction()

        composeRule.runOnIdle { assertEquals(emptyList<Pair<Long, String>>(), renames) }
        composeRule.onNodeWithText("Board 1").assertExists()
    }

    private fun board(id: Long) = TierListSummary(id = id, title = "Board $id", tiers = emptyList(), editedAt = id)
}
