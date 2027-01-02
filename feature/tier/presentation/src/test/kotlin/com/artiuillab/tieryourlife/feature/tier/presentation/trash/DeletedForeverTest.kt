package com.artiuillab.tieryourlife.feature.tier.presentation.trash

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.tier.domain.model.TrashEntry
import com.artiuillab.tieryourlife.feature.tier.presentation.trash.components.EmptyTrashDialog
import com.artiuillab.tieryourlife.feature.tier.presentation.trash.components.RemoveConfirmDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Deleting for good says that the person's own words go too, and only where there are any. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class DeletedForeverTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun films(withNotes: Int) = TrashEntry.DeletedList(id = 1, title = "Films", itemCount = 9, deletedAtMillis = 1, cardsWithNotes = withNotes)

    @Test
    fun oneList_saysHowManyCardsHaveWords() {
        composeRule.setContent { TierYourLifeTheme { RemoveConfirmDialog(films(withNotes = 1), onDismiss = {}, onConfirm = {}) } }
        composeRule.onNodeWithText("Your text on 1 card will be deleted too.").assertIsDisplayed()
    }

    @Test
    fun oneListWithoutWords_saysWhatItDid() {
        composeRule.setContent { TierYourLifeTheme { RemoveConfirmDialog(films(withNotes = 0), onDismiss = {}, onConfirm = {}) } }
        composeRule.onNodeWithText("Your text", substring = true).assertDoesNotExist()
    }

    @Test
    fun theWholeTrash_countsTheCardsOfEveryList() {
        val lists = listOf(films(withNotes = 2), films(withNotes = 3).copy(id = 2, title = "Books"))
        composeRule.setContent { TierYourLifeTheme { TrashScreenContent(TrashUiState.Success(lists), onBack = {}) } }
        composeRule.onNodeWithTag(TrashTestTags.MORE).performClick()
        composeRule.onNodeWithTag(TrashTestTags.MENU_EMPTY_TRASH).performClick()
        composeRule.onNodeWithText("Your text on 5 cards will be deleted too.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi", fontScale = 1.3f)
    fun inRussian_onTheSmallestPhone() {
        composeRule.setContent { TierYourLifeTheme { EmptyTrashDialog(entryCount = 3, cardsWithNotes = 21, onDismiss = {}, onConfirm = {}) } }
        composeRule.onNodeWithText("Вместе с этим удалится ваш текст у 21 карточки.").assertIsDisplayed()
    }
}
