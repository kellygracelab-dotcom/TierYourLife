package com.artiuillab.tieryourlife.feature.tier.board.share

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefusal
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefused
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Share on a saved copy of someone else's list (UX review 23.12, item 1). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-mdpi")
class ShareMyRankingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val told = mutableListOf<String>()

    private val pizzas = TierList(
        id = 1,
        title = "Pizza styles",
        takenFrom = "source",
        tiers = listOf(
            tier(1, "S", "#B03A32", "#F1948C", "Margherita", "Al taglio"),
            tier(2, "A", "#C06A25", "#E9A867", "Capricciosa", "Pan pizza", "Lahmacun"),
            tier(3, "B", "#A98B1F", "#D8C05A", "Stromboli"),
            tier(9, "Pool", "#DAD7E0", "#46464F").copy(isPool = true),
        ),
    )

    @After
    fun forget() = SharedPictures.forget()

    @Test
    fun thePictureFirst_thenTheLinkToOnesOwnRows_thenTheListsOwn_thenTheRankings() {
        show(pizzas)
        val top = listOf(ShareTestTags.PREVIEW, ShareTestTags.SHARE_LINK, ShareTestTags.ORIGINAL_LINK, ShareTestTags.SHOW_IN_RANKINGS)
            .map { composeRule.onNodeWithTag(it).fetchSemanticsNode().positionInRoot.y }
        assertEquals(top.sorted(), top)
        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).assertIsEnabled()
        capture("share_ranking")

        composeRule.onNodeWithTag(ShareTestTags.ORIGINAL_LINK).performScrollTo().performClick()
        composeRule.onNodeWithTag(ShareTestTags.SHOW_IN_RANKINGS).performScrollTo().performClick()

        assertEquals(listOf("original", "done", "done", "rankings"), told)
    }

    @Test
    fun withNothingRanked_thereIsOnlyTheLink() {
        show(pizzas.copy(tiers = pizzas.tiers.map { row -> row.copy(items = if (row.isPool) pizzas.tiers.flatMap { it.items } else emptyList()) }))

        listOf(ShareTestTags.SHARE_LINK, ShareTestTags.PREVIEW, ShareTestTags.SHARE_IMAGE, ShareTestTags.SHOW_IN_RANKINGS).forEach {
            assertTrue(it, composeRule.onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isEmpty())
        }
        composeRule.onNodeWithText("Share this list").assertExists()
        composeRule.onNodeWithTag(ShareTestTags.ORIGINAL_LINK).assertExists()
        capture("share_ranking_nothing_placed")
    }

    @Test
    fun thePictureSaysItIsMine_andItsWordsLeadToTheList() {
        val resources = ApplicationProvider.getApplicationContext<Context>().resources

        assertEquals("My ranking · 6 cards", pictureWords(resources, pizzas, ownName = null).byLine)
        assertTrue(captionFor(resources, pizzas, mine = true).endsWith("/l/source"))
    }

    @Test
    fun dark() {
        show(pizzas, dark = true)
        capture("share_ranking_dark")
    }

    @Test
    @Config(qualifiers = "de-w320dp-h640dp-mdpi")
    fun onTheSmallestPhone_inGerman() {
        links.exists = true
        show(pizzas)
        capture("share_ranking_320_de")
        composeRule.onNodeWithTag(ShareTestTags.TURN_OFF_LINK).performScrollTo().assertIsDisplayed()
        capture("share_ranking_320_de_end")
        composeRule.onNodeWithTag(ShareTestTags.SHOW_IN_RANKINGS).performScrollTo().performClick()
        assertEquals("rankings", told.last())
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h800dp-mdpi", fontScale = 1.3f)
    fun inRussian_inLargeType() {
        show(pizzas)
        capture("share_ranking_360_ru_large")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun onATablet() {
        show(pizzas, shape = WindowShape.Wide)
        capture("share_ranking_tablet")
    }

    @Test
    fun tapped_theLinkIsMade_andGoesToTheSystemsShareSheet() {
        show(pizzas)
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).performClick()
        composeRule.onNodeWithText("Making the link…").assertExists()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).assertIsNotEnabled()

        links.answer.complete(Result.success("https://tieryourlife.com/r/abc"))
        composeRule.waitUntil(5_000) { told.isNotEmpty() }

        assertEquals("My S tier: Margherita, Al taglio. What’s yours?\nhttps://tieryourlife.com/r/abc", sentText())
        assertEquals(listOf("done"), told)
    }

    @Test
    fun aListChangedMeanwhile_isSaid_andTheRowIsNotAskedAgain() {
        links.answer.complete(Result.failure(RankingLinkRefused(RankingLinkRefusal.ListChanged)))
        show(pizzas)
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasText("The author changed this list", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).assertIsNotEnabled()
        capture("share_ranking_link_refused")
        assertNull(shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity)
    }

    @Test
    fun aLinkThatFailed_canBeAskedForAgain() {
        links.answer.complete(Result.failure(RankingLinkRefused(RankingLinkRefusal.Failed)))
        show(pizzas)
        repeat(2) {
            composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).assertIsEnabled().performClick()
            composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasText("Could not make the link", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
        assertEquals(2, links.shared)
    }

    @Test
    fun ownCards_areSaidBeforeTheLinkIsSent() {
        show(withOwnCard)
        composeRule.onNodeWithText("Anyone with the link will see your own cards, their photos and how you move them later").assertExists()
    }

    @Test
    @Config(qualifiers = "tr-w320dp-h640dp-mdpi")
    fun ownCards_onTheSmallestPhone_areSaidWhole() {
        show(withOwnCard)
        capture("share_ranking_own_cards_320_tr")
    }

    @Test
    fun aLinkToAnotherVersion_isSaidBeforeItIsMovedHere() {
        links.exists = true
        links.followed = false
        show(pizzas)
        composeRule.onNodeWithText("Your link shows another version of your ranking now. Share it from here, and it will show this one.").assertExists()
        capture("share_ranking_another_version")
    }

    @Test
    @Config(qualifiers = "tr-w320dp-h640dp-mdpi")
    fun aLinkToAnotherVersion_leavesTheWordAboutOwnCards() {
        links.exists = true
        links.followed = false
        show(withOwnCard)
        composeRule.onNodeWithText("Bağlantıyı açan herkes", substring = true).assertExists()
        composeRule.onNodeWithText("başka bir sürümünü gösteriyor", substring = true).assertExists()
        capture("share_ranking_another_version_own_cards_320_tr")
    }

    @Test
    fun aGuestWithOwnCards_isTakenToSignIn() {
        show(withOwnCard, signedIn = false)
        composeRule.onNodeWithText("Sign in to share a link with your own cards").assertExists()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).performClick()
        assertEquals(listOf("sign in"), told)
        assertEquals(0, links.shared)
    }

    @Test
    fun theLinkMadeBefore_canBeTurnedOff() {
        links.exists = true
        show(pizzas)
        composeRule.onNodeWithTag(ShareTestTags.TURN_OFF_LINK).performScrollTo()
        capture("share_ranking_turn_off")
        composeRule.onNodeWithTag(ShareTestTags.TURN_OFF_LINK).performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasText("The link is off")).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag(ShareTestTags.TURN_OFF_LINK).assertDoesNotExist()
    }

    private fun sentText(): String? {
        val chooser = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity

        @Suppress("DEPRECATION")
        return chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!.getStringExtra(Intent.EXTRA_TEXT)
    }

    private val withOwnCard = pizzas.copy(
        originVersion = 7,
        tiers = pizzas.tiers.mapIndexed { row, tier -> if (row == 0) tier else tier.copy(items = tier.items.mapIndexed { at, card -> card.copy(sourceIndex = row * 10 + at) }) },
    )

    private val links = object : RankingLinks by RankingLinks.None {
        val answer = CompletableDeferred<Result<String>>()
        var exists = false
        var followed = true
        var shared = 0
        override suspend fun has(listId: String) = exists
        override suspend fun follows(listId: String, version: PlacingVersion) = followed
        override suspend fun share(board: TierList, listId: String, from: PlacingVersion): Result<String> {
            shared++
            return answer.await()
        }
        override suspend fun turnOff(listId: String) = Result.success(Unit)
    }

    /** Drawn a moment ago: the provider that lends the file out is the app's, and this module has none. */
    @Composable
    private fun AlreadyDrawn(list: TierList) {
        val names = LocalBoardLayoutMemory.current.namesOnCards
        val words = pictureWords(LocalResources.current, list, ownName = null)
        val cache = LocalContext.current.cacheDir
        remember(list) {
            val file = File(cache, "drawn.png")
            file.outputStream().use { WholePicture(list, words, names).bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            SharedPictures.keep(PictureKey(list, true, names, words.byLine, words.footer).digest(), KeptPicture(Uri.fromFile(file), file))
            file
        }
    }

    private fun show(list: TierList, dark: Boolean = false, signedIn: Boolean = true, shape: WindowShape = WindowShape.Narrow) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalWindowShape provides shape) {
                AlreadyDrawn(list)
                val scope = rememberCoroutineScope()
                val link = remember { OwnRankingLink(links, scope) }
                val ownLink = OwnLinkActions(
                    link, signedIn,
                    onOpened = { link.opened("source", PlacingVersion.Copy("copy")) },
                    onShare = { link.share("source", PlacingVersion.Copy("copy")) { send -> send(list) } },
                    onTurnOff = { link.turnOff("source") },
                    onSignIn = { told += "sign in" },
                )
                ShareWindow(
                    list,
                    ShareBeside.MyRanking(ownLink, onShareOriginal = { told += "original" }, onShowInRankings = { told += "rankings" }),
                    onDone = { told += "done" },
                )
                }
            }
        }
        val drawn = list.tiers.any { !it.isPool && it.items.isNotEmpty() }
        composeRule.waitUntil(10_000) {
            !drawn ||
                composeRule.onAllNodes(hasTestTag(ShareTestTags.PREVIEW)).fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodes(hasTestTag(ShareTestTags.PROGRESS)).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun capture(name: String) = captureScreenRoboImage(
        "src/test/screenshots/$name.png",
        roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F)),
    )

    private fun tier(id: Long, label: String, light: String, dark: String, vararg cards: String) =
        Tier(id, label, light, dark, cards.mapIndexed { at, name -> TierItem(id * 10 + at, name, null) })
}
