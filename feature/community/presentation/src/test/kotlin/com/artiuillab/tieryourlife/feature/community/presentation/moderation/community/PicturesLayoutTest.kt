package com.artiuillab.tieryourlife.feature.community.presentation.moderation.community

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureLook
import com.artiuillab.tieryourlife.feature.community.domain.model.ReadyPicture
import com.artiuillab.tieryourlife.feature.community.domain.model.Section
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.model.TopicStatus
import com.artiuillab.tieryourlife.feature.community.presentation.R
import com.artiuillab.tieryourlife.feature.tier.domain.model.CatalogueItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.CoverFocus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Pictures tab and its window on a phone (BRIEF v2, after-2a and after-2b). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w411dp-h891dp-xhdpi")
class PicturesLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val birds = Section(id = "birds", name = "Birds", pictureUrl = "https://example.invalid/birds.webp")
    private val beer = Section(id = "beer", name = "Beer")
    private val owl = Topic("owl", "Owls", "birds", TopicStatus.Approved, pictureUrl = "https://example.invalid/owl.webp")
    private val crow = Topic("crow", "Crows", "birds", TopicStatus.Approved)
    private val ready = PicturesState.Ready(
        sections = listOf(birds, beer),
        chosen = "birds",
        topics = listOf(owl, crow),
        looks = mapOf(birds.pictureUrl!! to PictureLook(dim = true, narrow = false), owl.pictureUrl!! to PictureLook(dim = false, narrow = false)),
    )

    private val chosen = mutableListOf<String>()
    private val edited = mutableListOf<PictureTarget>()
    private val calls = PicturesCalls(onChoose = { chosen += it }, onEdit = { edited += it }, onRetry = {})

    private fun text(id: Int) = context.getString(id)

    @Test
    fun theOwnerSeesEverySectionWithChange_andEachPicturesLook() {
        composeRule.setContent { TierYourLifeTheme { Pictures(ready, owner = true, calls) } }

        composeRule.onNodeWithText(text(R.string.admin_pictures_sections_note)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.admin_pictures_look_dim)).assertIsDisplayed()
        composeRule.onNodeWithTag(PicturesTags.change("beer")).performClick()

        assertEquals("beer", (edited.single() as PictureTarget.OfSection).section.id)
    }

    @Test
    fun staffChangeTopics_andATopicWithoutAPictureSaysSo() {
        composeRule.setContent { TierYourLifeTheme { Pictures(ready, owner = false, calls) } }

        composeRule.onNodeWithText(text(R.string.admin_pictures_sections_owner_only)).assertIsDisplayed()
        composeRule.onNodeWithTag(PicturesTags.change("birds")).assertDoesNotExist()
        composeRule.onNodeWithTag(PicturesTags.TAB).performScrollToNode(hasTestTag(PicturesTags.topic("crow")))
        composeRule.onNodeWithText("Crows · ${text(R.string.admin_pictures_no_picture)}").assertIsDisplayed()
        composeRule.onNodeWithTag(PicturesTags.topic("crow")).performClick()
        composeRule.onNodeWithTag(PicturesTags.chip("beer")).performClick()

        assertEquals(crow, (edited.single() as PictureTarget.OfTopic).topic)
        assertEquals(listOf("beer"), chosen)
    }

    @Test
    fun theWindow_offersUploadFindAndSave_onlyOnceSomethingChanged() {
        var window by mutableStateOf(PictureWindow(PictureTarget.OfSection(birds, "Birds")))
        val saved = mutableListOf<Unit>()
        composeRule.setContent {
            TierYourLifeTheme {
                PictureWindowContent(
                    window = window,
                    calls = PictureWindowCalls(
                        onTake = { source, link -> window = window.copy(fresh = ReadyPicture(source, 1600, 1000), link = link, finding = null) },
                        onMove = { window = window.copy(focus = it) },
                        onUseOld = { window = PictureWindow(window.target) },
                        onFind = { query -> window = window.copy(finding = query?.let { Finding(it) }) },
                        onSearch = { window = window.copy(finding = window.finding?.copy(found = listOf(CatalogueItem("1", "Owl", null, "https://example.invalid/owl.jpg")))) },
                        onSave = { saved += Unit },
                        onClose = {},
                    ),
                    onUpload = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.admin_pictures_tile_phone)).assertIsDisplayed()
        composeRule.onNodeWithTag(PicturesTags.SAVE).assertIsNotEnabled()
        composeRule.onNodeWithTag(PicturesTags.FIND).performClick()
        composeRule.onNodeWithTag(PicturesTags.FIND_FIELD).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.admin_pictures_find_go)).performClick()
        composeRule.onNodeWithTag(PicturesTags.found(0)).performClick()
        composeRule.onNodeWithTag(PicturesTags.SAVE).assertIsEnabled().performClick()
        composeRule.onNodeWithTag(PicturesTags.USE_OLD).performClick()

        assertEquals(1, saved.size)
        assertEquals(birds.pictureUrl, window.shown)
    }

    @Test
    fun aTopicsWindow_showsItsTileAndTheHeaders() {
        composeRule.setContent {
            TierYourLifeTheme {
                PictureWindowContent(
                    window = PictureWindow(PictureTarget.OfTopic(owl), focus = CoverFocus(0.3f, 0.2f, 1f), trouble = PictureTrouble.TooSmall(900, 700)),
                    calls = PictureWindowCalls({ _, _ -> }, {}, {}, {}, {}, {}, {}),
                    onUpload = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.admin_pictures_topic_tile)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.admin_pictures_too_small, "900", "700", "960", "600")).assertIsDisplayed()
        assertTrue(PictureTarget.OfTopic(owl).places.none { it == PicturePlace.TilePhone })
    }
}
