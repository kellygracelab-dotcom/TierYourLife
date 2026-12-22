package com.artiuillab.tieryourlife.feature.tier.presentation.tierlists

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.ui.HomeBarTestTags
import com.artiuillab.tieryourlife.core.theme.ui.OnResumeEffect
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListSummary
import com.artiuillab.tieryourlife.feature.tier.domain.model.summary
import com.artiuillab.tieryourlife.feature.tier.presentation.R
import com.artiuillab.tieryourlife.feature.tier.presentation.tierlists.components.HomeTabs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.artiuillab.tieryourlife.core.theme.R as ThemeR
import com.artiuillab.tieryourlife.feature.tier.board.R as BoardR

@RunWith(AndroidJUnit4::class)
class TierListsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun successState_displaysTitleSummaryAndTierLists() {
        val lists = initialLists()
        setScreen(successState(lists))

        composeRule.onNodeWithText(string(ThemeR.string.tier_lists_title)).assertIsDisplayed()
        composeRule.onNodeWithText(summary(listCount = 2, rankedCount = 19)).assertIsDisplayed()
        composeRule.onNodeWithText("Sci-fi films").assertIsDisplayed()
        composeRule.onNodeWithText("Every A24 film").assertIsDisplayed()
        composeRule.onNodeWithText(cardCounts(ranked = 7, pool = 6)).assertIsDisplayed()
        composeRule.onNodeWithText(cardCounts(ranked = 12, pool = 4)).assertIsDisplayed()
    }

    @Test
    fun settingsButton_clickInvokesCallback() {
        var calls = 0
        setScreen(successState(emptyList()), onSettingsClick = { calls++ })

        composeRule.onNodeWithContentDescription(
            string(ThemeR.string.tier_lists_content_description_settings),
        ).performClick()

        composeRule.runOnIdle { assertEquals(1, calls) }
    }

    @Test
    fun tierListCard_clickPassesIdToCallback() {
        var clickedId: Long? = null
        setScreen(
            successState(listOf(tierList(7L, "Sci-fi films", intArrayOf(1, 0, 0, 0, 0, 1)))),
            onTierListClick = { clickedId = it },
        )

        composeRule.onNodeWithTag("tier_list_card_7").performClick()

        composeRule.runOnIdle { assertEquals(7L, clickedId) }
    }

    @Test
    fun loadingState_displaysProgressIndicator() {
        setScreen(TierListsUiState.Loading)

        composeRule.onNodeWithTag(TierListsTestTags.LOADING).assertIsDisplayed()
    }

    @Test
    fun errorState_displaysErrorMessage() {
        setScreen(TierListsUiState.Error)

        composeRule.onNodeWithText(string(R.string.tier_lists_load_error)).assertIsDisplayed()
    }

    @Test
    fun emptySuccessState_hidesSummaryLine_andShowsTheEmptyState() {
        setScreen(successState(emptyList()))

        composeRule.onNodeWithText(string(ThemeR.string.tier_lists_title)).assertIsDisplayed()
        composeRule.onNodeWithText(summary(listCount = 0, rankedCount = 0)).assertDoesNotExist()
        composeRule.onNodeWithTag(TierListsTestTags.EMPTY_STATE).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.home_empty_title)).assertIsDisplayed()
    }

    @Test
    fun search_filtersByTitle_caseInsensitiveAndAnywhereInTheName() {
        val lists = listOf(
            tierList(1L, "Pizza in Lisbon", intArrayOf(0, 0, 0, 0, 0, 0)),
            tierList(2L, "Sushi tour", intArrayOf(0, 0, 0, 0, 0, 0)),
        )
        setLiveScreen(lists)

        composeRule.onNodeWithContentDescription(
            string(ThemeR.string.tier_lists_content_description_search),
        ).performClick()
        composeRule.onNodeWithTag(HomeBarTestTags.SEARCH_FIELD).performTextInput("piz")

        composeRule.onNodeWithText("Pizza in Lisbon").assertIsDisplayed()
        composeRule.onNodeWithText("Sushi tour").assertDoesNotExist()
        composeRule.onNodeWithText(
            plural(R.plurals.search_results_count, 1) + " · " + string(R.string.search_names_only),
        ).assertIsDisplayed()
    }

    // A found board is starred as any other: by the card's own action, the one TalkBack offers.
    @Test
    fun search_inPictures_theCardsActionStarsTheBoard() {
        val starred = mutableListOf<Long>()
        composeRule.setContent {
            TierYourLifeTheme {
                TierListsScreenContent(
                    state = TierListsUiState.Success(
                        listOf(tierList(1L, "Pizza in Lisbon", intArrayOf(0, 0, 0, 0, 0, 0))),
                        1,
                        0,
                        HomeMode.Searching("piz"),
                        asPictures = true,
                    ),
                    onTierListClick = {},
                    onToggleFavourite = { starred += it },
                )
            }
        }

        composeRule.onNodeWithTag(TierListsTestTags.star(1L), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag(TierListsTestTags.tile(1L)).performCustomAction(string(R.string.lists_favourite_add))

        assertEquals(listOf(1L), starred)
    }

    @Test
    fun search_withNoMatches_showsTheNoResultsState() {
        val lists = listOf(tierList(1L, "Pizza in Lisbon", intArrayOf(0, 0, 0, 0, 0, 0)))
        setLiveScreen(lists)

        composeRule.onNodeWithContentDescription(
            string(ThemeR.string.tier_lists_content_description_search),
        ).performClick()
        composeRule.onNodeWithTag(HomeBarTestTags.SEARCH_FIELD).performTextInput("sushi")

        composeRule.onNodeWithTag(TierListsTestTags.SEARCH_NO_RESULTS).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.search_no_results_title, "sushi")).assertIsDisplayed()
    }

    @Test
    fun search_closeButton_returnsToBrowsingAndRestoresTheFab() {
        val lists = listOf(tierList(1L, "Pizza in Lisbon", intArrayOf(0, 0, 0, 0, 0, 0)))
        setLiveScreen(lists)

        composeRule.onNodeWithContentDescription(
            string(ThemeR.string.tier_lists_content_description_search),
        ).performClick()
        composeRule.onNodeWithTag(HomeBarTestTags.SEARCH_CLOSE).performClick()

        composeRule.onNodeWithTag(TierListsTestTags.FAB).assertIsDisplayed()
        composeRule.onNodeWithText(string(ThemeR.string.tier_lists_title)).assertIsDisplayed()
    }

    // Searching is a detour: back from it, the boards are where they were left.
    @Test
    fun closingASearch_findsTheBoardsWhereTheyWereLeft() {
        val lists = (1..30).map { n -> tierList(n.toLong(), "Board number $n", intArrayOf(1, 0, 0, 0, 0, 1)) }
        setLiveScreen(lists)
        composeRule.onNodeWithTag(TierListsTestTags.LISTS).performScrollToNode(hasText("Board number 25"))
        composeRule.onNodeWithText("Board number 1").assertDoesNotExist()

        composeRule.onNodeWithContentDescription(
            string(ThemeR.string.tier_lists_content_description_search),
        ).performClick()
        composeRule.onNodeWithTag(HomeBarTestTags.SEARCH_FIELD).performTextInput("number 3")
        composeRule.onNodeWithText("Board number 30").assertIsDisplayed()
        composeRule.onNodeWithTag(HomeBarTestTags.SEARCH_CLOSE).performClick()

        composeRule.onNodeWithText("Board number 25").assertIsDisplayed()
        composeRule.onNodeWithText("Board number 1").assertDoesNotExist()
    }

    @Test
    fun longPress_entersSelectionMode_showingTheContextualBarAndHidingTheFab() {
        val lists = listOf(tierList(7L, "Sci-fi films", intArrayOf(1, 0, 0, 0, 0, 1)))
        setLiveScreen(lists)

        composeRule.onNodeWithTag("tier_list_card_7").performTouchInput { longClick() }

        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_BAR).assertIsDisplayed()
        composeRule.onNodeWithText(plural(R.plurals.selection_count, 1)).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.FAB).assertDoesNotExist()
    }

    @Test
    fun deselectingTheLastCard_exitsSelectionMode() {
        val lists = listOf(tierList(7L, "Sci-fi films", intArrayOf(1, 0, 0, 0, 0, 1)))
        setLiveScreen(lists)

        composeRule.onNodeWithTag("tier_list_card_7").performTouchInput { longClick() }
        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_BAR).assertIsDisplayed()

        composeRule.onNodeWithTag("tier_list_card_7").performClick()

        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_BAR).assertDoesNotExist()
        composeRule.onNodeWithTag(TierListsTestTags.FAB).assertIsDisplayed()
    }

    @Test
    fun enteringSelectionMode_showsACheckboxOnEveryCard_checkedOnlyOnTheSelectedOne() {
        val lists = listOf(
            tierList(1L, "First", intArrayOf(0, 0, 0, 0, 0, 0)),
            tierList(2L, "Second", intArrayOf(0, 0, 0, 0, 0, 0)),
        )
        setLiveScreen(lists)

        composeRule.onNodeWithTag("tier_list_card_1").performTouchInput { longClick() }

        composeRule.onNodeWithTag("tier_list_card_1").assertIsOn()
        composeRule.onNodeWithTag("tier_list_card_2").assertIsOff()
    }

    @Test
    fun selectionMode_keepsTheHeadingAndSummaryInPlace() {
        val lists = listOf(tierList(7L, "Sci-fi films", intArrayOf(1, 0, 0, 0, 0, 1)))
        setLiveScreen(lists)

        composeRule.onNodeWithTag("tier_list_card_7").performTouchInput { longClick() }

        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_BAR).assertIsDisplayed()
        composeRule.onNodeWithText(string(ThemeR.string.tier_lists_title)).assertIsDisplayed()
        composeRule.onNodeWithText(summary(listCount = 1, rankedCount = 1)).assertIsDisplayed()
    }

    @Test
    fun selectionMode_tappingAnotherCard_addsItRatherThanOpeningIt() {
        var openedId: Long? = null
        val lists = listOf(
            tierList(1L, "First", intArrayOf(0, 0, 0, 0, 0, 0)),
            tierList(2L, "Second", intArrayOf(0, 0, 0, 0, 0, 0)),
        )
        setLiveScreen(lists, onTierListClick = { openedId = it })

        composeRule.onNodeWithTag("tier_list_card_1").performTouchInput { longClick() }
        composeRule.onNodeWithTag("tier_list_card_2").performClick()

        composeRule.onNodeWithText(plural(R.plurals.selection_count, 2)).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(null, openedId) }
    }

    // Deleting takes the public copy down too; the snackbar says so rather than leaving it to be found out.
    @Test
    fun deletingAPublicList_saysItsPublicCopyCameDownToo() {
        val lists = listOf(
            tierList(1L, "Sci-fi films", intArrayOf(1, 0, 0, 0, 0, 1)).copy(publishedId = "pub-1"),
            tierList(2L, "Every A24 film", intArrayOf(1, 0, 0, 0, 0, 1)),
        )
        setLiveScreen(lists)

        composeRule.onNodeWithTag("tier_list_card_1").performTouchInput { longClick() }
        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_DELETE).performClick()

        composeRule.onNodeWithText(plural(R.plurals.snack_lists_deleted_and_taken_down, 1)).assertIsDisplayed()
    }

    @Test
    fun delete_removesTheCardsAndShowsTheUndoSnackbar_andUndoRestoresThem() {
        val lists = listOf(
            tierList(1L, "Sci-fi films", intArrayOf(1, 0, 0, 0, 0, 1)),
            tierList(2L, "Every A24 film", intArrayOf(1, 0, 0, 0, 0, 1)),
        )
        setLiveScreen(lists)

        composeRule.onNodeWithTag("tier_list_card_1").performTouchInput { longClick() }
        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_DELETE).performClick()

        composeRule.onNodeWithTag("tier_list_card_1").assertDoesNotExist()
        composeRule.onNodeWithTag("tier_list_card_2").assertIsDisplayed()
        composeRule.onNodeWithText(plural(R.plurals.snack_lists_deleted, 1)).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_BAR).assertDoesNotExist()

        composeRule.onNodeWithText(string(R.string.action_undo)).performClick()

        composeRule.onNodeWithTag("tier_list_card_1").assertIsDisplayed()
    }

    @Test
    fun onResumeEffect_firesOnResumeButNotOnPlainRecomposition() {
        var resumeCount = 0
        lateinit var lifecycleOwner: ManualLifecycleOwner
        var recomposeTrigger by mutableIntStateOf(0)

        composeRule.setContent {
            val owner = remember {
                ManualLifecycleOwner().apply {
                    registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
                    registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
                    registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
                }
            }
            lifecycleOwner = owner
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                recomposeTrigger
                OnResumeEffect(onResume = { resumeCount++ })
            }
        }

        composeRule.runOnIdle { assertEquals(1, resumeCount) }

        recomposeTrigger++
        composeRule.runOnIdle { assertEquals(1, resumeCount) }

        composeRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.runOnIdle { assertEquals(2, resumeCount) }
    }

    @Test
    fun emptyState_offersStartingPointsRatherThanJustSayingItIsEmpty() {
        setScreen(TierListsUiState.Success(emptyList(), 0, 0))

        composeRule.onNodeWithTag(TierListsTestTags.EMPTY_STATE).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.suggestion(0)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.suggestion(4)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun emptyState_aSuggestionCreatesTheBoardUnderItsOwnName() {
        var created: Pair<String, String>? = null
        setScreen(TierListsUiState.Success(emptyList(), 0, 0), onCreateNamedList = { title, section -> created = title to section })

        composeRule.onNodeWithTag(TierListsTestTags.suggestion(0)).performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(string(R.string.home_suggestion_films) to "film_tv", created) }
    }

    @Test
    fun withLists_theSuggestionsAreGone() {
        setScreen(TierListsUiState.Success(listOf(tierList(1, "Sci-fi films", intArrayOf(1, 0, 0, 0, 0, 0))), 1, 1))

        composeRule.onNodeWithTag(TierListsTestTags.EMPTY_STATE).assertDoesNotExist()
        composeRule.onNodeWithTag(TierListsTestTags.suggestion(0)).assertDoesNotExist()
    }

    // Searching narrows which boards are on screen. It does not change what a
    // board looks like -- and having them turn from pictures into rows made
    // the results read as somebody else's list rather than a subset of yours.
    @Test
    fun searching_keepsTheBoardsAsPicturesWhenThatIsHowTheyWereShown() {
        setScreen(
            TierListsUiState.Success(
                lists = listOf(tierList(1, "Sci-fi films", intArrayOf(1, 0, 0, 0, 0, 0))),
                totalListCount = 1,
                rankedCount = 1,
                mode = HomeMode.Searching("sci"),
                asPictures = true,
            ),
        )

        composeRule.onNodeWithTag(TierListsTestTags.tile(1)).assertIsDisplayed()
    }

    @Test
    fun searching_keepsTheBoardsAsRowsWhenThatIsHowTheyWereShown() {
        setScreen(
            TierListsUiState.Success(
                lists = listOf(tierList(1, "Sci-fi films", intArrayOf(1, 0, 0, 0, 0, 0))),
                totalListCount = 1,
                rankedCount = 1,
                mode = HomeMode.Searching("sci"),
                asPictures = false,
            ),
        )

        composeRule.onNodeWithTag(TierListsTestTags.tile(1)).assertDoesNotExist()
        composeRule.onNodeWithText("Sci-fi films").assertIsDisplayed()
    }

    // Without headings the top cards read as the newest, and the sort control
    // directly above says exactly that.
    @Test
    fun starredBoards_areShownUnderTheirOwnHeading() {
        setScreen(
            TierListsUiState.Success(
                lists = listOf(tierList(2, "Ordinary", intArrayOf(1, 0, 0, 0, 0, 0))),
                totalListCount = 2,
                rankedCount = 2,
                favourites = listOf(tierList(1, "Kept at the top", intArrayOf(1, 0, 0, 0, 0, 0))),
                grouped = true,
            ),
        )

        composeRule.onNodeWithTag(TierListsTestTags.FAVOURITES_HEADING).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.OTHERS_HEADING).assertIsDisplayed()
        composeRule.onNodeWithText("Kept at the top").assertIsDisplayed()
    }

    @Test
    fun withNothingStarred_thereAreNoHeadings() {
        setScreen(
            TierListsUiState.Success(
                lists = listOf(tierList(1, "Ordinary", intArrayOf(1, 0, 0, 0, 0, 0))),
                totalListCount = 1,
                rankedCount = 1,
            ),
        )

        composeRule.onNodeWithTag(TierListsTestTags.FAVOURITES_HEADING).assertDoesNotExist()
        composeRule.onNodeWithTag(TierListsTestTags.OTHERS_HEADING).assertDoesNotExist()
    }

    // Nothing to order or narrow until there is more than one board.
    @Test
    fun withOneBoard_thereIsNothingToSortOrFilter() {
        setScreen(
            TierListsUiState.Success(
                lists = listOf(tierList(1, "Only one", intArrayOf(1, 0, 0, 0, 0, 0))),
                totalListCount = 1,
                rankedCount = 1,
            ),
        )

        composeRule.onNodeWithTag(TierListsTestTags.BOARD_CONTROLS).assertDoesNotExist()
    }

    @Test
    fun withSeveralBoards_theSortAndTheFiltersAreThere() {
        setScreen(
            TierListsUiState.Success(
                lists = listOf(
                    tierList(1, "One", intArrayOf(1, 0, 0, 0, 0, 0)),
                    tierList(2, "Two", intArrayOf(1, 0, 0, 0, 0, 0)),
                ),
                totalListCount = 2,
                rankedCount = 2,
            ),
        )

        composeRule.onNodeWithTag(TierListsTestTags.BOARD_SORT).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.BOARD_FILTER_BUTTON).assertIsDisplayed()
    }

    // As on the site (artboard 42): a star says a favourite, it is not a button on every card.
    @Test
    fun onlyAFavourite_wearsAStar_inPicturesAndInRows() {
        val lists = listOf(
            tierList(1, "One", intArrayOf(1, 0, 0, 0, 0, 0)).copy(favouritedAt = 5L),
            tierList(2, "Two", intArrayOf(1, 0, 0, 0, 0, 0)),
        )
        var asPictures by mutableStateOf(true)
        composeRule.setContent {
            TierYourLifeTheme {
                TierListsScreenContent(TierListsUiState.Success(lists, 2, 2, asPictures = asPictures), onTierListClick = {})
            }
        }

        composeRule.onNodeWithTag(TierListsTestTags.star(1), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.star(2), useUnmergedTree = true).assertDoesNotExist()

        asPictures = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TierListsTestTags.star(1), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.star(2), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun theCardsOwnAction_starsOrUnstarsThatBoard() {
        val starred = mutableListOf<Long>()
        setScreen(
            TierListsUiState.Success(
                lists = listOf(
                    tierList(1, "One", intArrayOf(1, 0, 0, 0, 0, 0)).copy(favouritedAt = 5L),
                    tierList(7, "Seven", intArrayOf(1, 0, 0, 0, 0, 0)),
                ),
                totalListCount = 2,
                rankedCount = 2,
            ),
            onToggleFavourite = { starred += it },
        )

        composeRule.onNodeWithTag("tier_list_card_7").performCustomAction(string(R.string.lists_favourite_add))
        composeRule.onNodeWithTag("tier_list_card_1").performCustomAction(string(R.string.lists_favourite_remove))

        assertEquals(listOf(7L, 1L), starred)
    }

    // A long press, then the star beside the bin: for every list ticked. All of them favourites takes them out.
    @Test
    fun theSelectionBarsStar_actsOnTheTickedLists() {
        val lists = listOf(
            tierList(1, "One", intArrayOf(1, 0, 0, 0, 0, 0)).copy(favouritedAt = 5L),
            tierList(2, "Two", intArrayOf(1, 0, 0, 0, 0, 0)),
        )
        var selected by mutableStateOf(setOf(1L, 2L))
        val asked = mutableListOf<Set<Long>>()
        composeRule.setContent {
            TierYourLifeTheme {
                TierListsScreenContent(
                    state = TierListsUiState.Success(lists, 2, 2, HomeMode.Selecting(selected)),
                    onTierListClick = {},
                    onFavouriteSelected = { asked += it },
                )
            }
        }

        composeRule.onNodeWithContentDescription(string(R.string.lists_favourite_add)).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.SELECTION_FAVOURITE).performClick()
        selected = setOf(1L)
        composeRule.onNodeWithContentDescription(string(R.string.lists_favourite_remove)).performClick()

        assertEquals(listOf(setOf(1L, 2L), setOf(1L)), asked)
        composeRule.onNodeWithTag(TierListsTestTags.star(1), useUnmergedTree = true).assertDoesNotExist()
    }

    // The counts, the lists begun, then the sort right above the boards, as on the site.
    @Test
    // Codex review 22.12, point 3: the counts stand in the sort's row, and Continue above that row.
    fun continue_standsAboveTheRowOfCountsAndSort() {
        val begun = StartedList("films", "Every A24 film", placed = 14, total = 22, gameSaved = false)
        val lists = listOf(tierList(1, "One", intArrayOf(1, 0, 0, 0, 0, 0)), tierList(2, "Two", intArrayOf(1, 0, 0, 0, 0, 0)))
        composeRule.setContent {
            TierYourLifeTheme {
                TierListsScreenContent(TierListsUiState.Success(lists, 2, 2, started = listOf(begun)), onTierListClick = {})
            }
        }

        val summary = composeRule.onNodeWithTag(TierListsTestTags.SUMMARY).getUnclippedBoundsInRoot()
        val begunBlock = composeRule.onNodeWithTag(TierListsTestTags.CONTINUE_BLOCK).getUnclippedBoundsInRoot()
        val sort = composeRule.onNodeWithTag(TierListsTestTags.BOARD_CONTROLS).getUnclippedBoundsInRoot()
        assertTrue(begunBlock.bottom <= sort.top)
        assertTrue(summary.top >= sort.top && summary.bottom <= sort.bottom)
    }

    // Danylo's phone, 569: with one list begun, Undo after a swipe flashed and brought nothing back. The block
    // leaves the grid when its last row goes, and the row came back with Undo already swiped away.
    @Test
    fun undoAfterASwipe_bringsTheOnlyBegunListBack_andTheTabsStayPut() {
        val begun = StartedList("films", "Every A24 film", placed = 14, total = 22, gameSaved = true)
        val discarded = mutableListOf<String>()
        var undone = 0
        composeRule.setContent {
            var started by remember { mutableStateOf(listOf(begun)) }
            TierYourLifeTheme {
                TierListsScreenContent(
                    state = TierListsUiState.Success(listOf(tierList(1, "Sci-fi films", intArrayOf(1, 0, 0, 0, 0, 0))), 1, 1, started = started),
                    onTierListClick = {},
                    onDiscardStarted = { id ->
                        discarded += id
                        started = emptyList()
                    },
                    onUndoDiscardStarted = {
                        undone++
                        started = listOf(begun)
                    },
                    tabs = { HomeTabs(selected = HomeTab.Mine, onSelect = { error("the swipe moved the tabs") }) },
                )
            }
        }

        composeRule.onNodeWithTag(TierListsTestTags.started("films")).performTouchInput { swipeLeft() }
        composeRule.onNodeWithTag(TierListsTestTags.CONTINUE_BLOCK).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.started_discarded)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.action_undo)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(TierListsTestTags.started("films")).assertIsDisplayed()
        composeRule.onNodeWithTag(TierListsTestTags.resumeGame("films")).assertExists()
        assertEquals(listOf("films"), discarded)
        assertEquals(1, undone)
    }

    private fun setScreen(
        state: TierListsUiState,
        onTierListClick: (Long) -> Unit = {},
        onSettingsClick: () -> Unit = {},
        onCreateNamedList: (String, String) -> Unit = { _, _ -> },
        onToggleFavourite: (Long) -> Unit = {},
    ) {
        composeRule.setContent {
            TierYourLifeTheme {
                TierListsScreenContent(
                    state = state,
                    onTierListClick = onTierListClick,
                    onSettingsClick = onSettingsClick,
                    onCreateNamedList = onCreateNamedList,
                    onToggleFavourite = onToggleFavourite,
                    // The tab row is the home screen's, handed in the way the app does on a phone.
                    tabs = { HomeTabs(selected = HomeTab.Mine, onSelect = {}) },
                )
            }
        }
    }

    private fun setLiveScreen(
        initialLists: List<TierListSummary>,
        onTierListClick: (Long) -> Unit = {},
    ) {
        composeRule.setContent {
            var lists by remember { mutableStateOf(initialLists) }
            var mode by remember { mutableStateOf<HomeMode>(HomeMode.Browsing) }
            val query = (mode as? HomeMode.Searching)?.query
            val visibleLists = if (query != null) {
                lists.filter { it.title.contains(query, ignoreCase = true) }
            } else {
                lists
            }
            val rankedCount = lists.sumOf { it.rankedCount }

            TierYourLifeTheme {
                TierListsScreenContent(
                    state = TierListsUiState.Success(visibleLists, lists.size, rankedCount, mode),
                    onTierListClick = onTierListClick,
                    onSearchClick = { mode = HomeMode.Searching("") },
                    onSearchQueryChange = { newQuery -> mode = HomeMode.Searching(newQuery) },
                    onCloseSearch = { mode = HomeMode.Browsing },
                    onLongPressCard = { id -> mode = HomeMode.Selecting(setOf(id)) },
                    onToggleSelected = { id ->
                        val current = mode as? HomeMode.Selecting
                        if (current != null) {
                            val updated = if (id in current.selectedIds) {
                                current.selectedIds - id
                            } else {
                                current.selectedIds + id
                            }
                            mode = if (updated.isEmpty()) HomeMode.Browsing else HomeMode.Selecting(updated)
                        }
                    },
                    onCloseSelection = { mode = HomeMode.Browsing },
                    onDeleteLists = { ids ->
                        lists = lists.filterNot { it.id in ids }
                        mode = HomeMode.Browsing
                    },
                    onUndoDelete = { ids ->
                        lists = lists + initialLists.filter { it.id in ids }
                    },
                    tabs = { HomeTabs(selected = HomeTab.Mine, onSelect = {}) },
                )
            }
        }
    }

    private fun successState(lists: List<TierListSummary>, mode: HomeMode = HomeMode.Browsing): TierListsUiState.Success {
        val rankedCount = lists.sumOf { it.rankedCount }
        return TierListsUiState.Success(lists, lists.size, rankedCount, mode)
    }

    private fun summary(listCount: Int, rankedCount: Int): String = string(
        R.string.tier_lists_summary,
        plural(ThemeR.plurals.tier_lists_count, listCount),
        plural(ThemeR.plurals.tier_lists_ranked_count, rankedCount),
        string(R.string.tier_lists_private),
    )

    private fun cardCounts(ranked: Int, pool: Int): String = string(
        BoardR.string.tier_lists_card_ranked_and_in_pool,
        plural(ThemeR.plurals.tier_lists_ranked_count, ranked),
        plural(BoardR.plurals.tier_lists_in_pool_count, pool),
    )

    /** What TalkBack does with an action from a card's menu. */
    private fun SemanticsNodeInteraction.performCustomAction(label: String) {
        val action = fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == label }
        composeRule.runOnIdle { action.action() }
    }

    private fun string(resourceId: Int, vararg formatArgs: Any): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(resourceId, *formatArgs)

    private fun plural(resourceId: Int, count: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.resources
            .getQuantityString(resourceId, count, count)

    private fun initialLists(): List<TierListSummary> = listOf(
        tierList(1L, "Sci-fi films", intArrayOf(2, 2, 1, 1, 1, 6)),
        tierList(2L, "Every A24 film", intArrayOf(3, 3, 3, 2, 1, 4)),
    )
}

private class ManualLifecycleOwner : LifecycleOwner {
    val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry
}

private fun tierList(id: Long, title: String, counts: IntArray): TierListSummary = TierList(
    id = id,
    title = title,
    tiers = listOf("S", "A", "B", "C", "D", "Pool").mapIndexed { index, label ->
        Tier(
            id = id * 100 + index,
            label = label,
            colorLight = "#000000",
            colorDark = "#000000",
            items = List(counts[index]) { itemIndex ->
                TierItem(
                    id = id * 10_000 + index * 100 + itemIndex,
                    title = "item_$itemIndex",
                    imageUrl = null,
                )
            },
            isPool = label == "Pool",
        )
    },
).summary()
