package com.artiuillab.tieryourlife.feature.tier.board.share

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.SuccessResult
import com.artiuillab.tieryourlife.core.theme.TierYourLifeTheme
import com.artiuillab.tieryourlife.core.theme.layout.LocalBoardLayoutMemory
import com.artiuillab.tieryourlife.core.theme.layout.LocalWindowShape
import com.artiuillab.tieryourlife.core.theme.layout.WindowShape
import com.artiuillab.tieryourlife.core.usage.LocalUsage
import com.artiuillab.tieryourlife.core.usage.RecordingUsage
import com.artiuillab.tieryourlife.feature.tier.board.R
import com.artiuillab.tieryourlife.feature.tier.board.TierDetailTestTags
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.awaitCancellation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Share as one window for every list (Designer, 01.01.2027): the picture at once, and the link beside it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class ShareWindowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val usage = RecordingUsage()
    private val told = mutableListOf<String>()

    private val long = board(listOf(13, 29, 34, 19, 12))
    private val published = long.copy(publishedId = "pub-1")

    private val theList = ShareBeside.TheList(context.getString(R.string.share_link_sub), onShare = { told += "link" })
    private val notOut get() = ShareBeside.NotOut(onPublish = { told += "publish" })

    @After
    fun tearDown() {
        SharedPictures.forget()
        SingletonImageLoader.reset()
    }

    @Test
    fun aPublishedList_sendsItsPictureOrItsLink() {
        show(published, theList)
        composeRule.onNodeWithText("Share your ranking").assertIsDisplayed()
        composeRule.onNodeWithTag(ShareTestTags.WHOLE_LIST).assertIsSelected()
        composeRule.onNodeWithTag(ShareTestTags.PUBLISH).assertDoesNotExist()
        capture("share_window_published")

        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).performClick()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).performClick()

        assertEquals(listOf("done", "link", "done"), told)
        assertEquals(listOf("share.image"), usage.counted)
    }

    @Test
    fun withChangesNotOut_theLineSaysWhatTheLinkOpens() {
        show(published, ShareBeside.TheList(context.getString(R.string.share_link_sub_behind), onShare = {}))
        composeRule.onNodeWithText("Opens the published list, without your latest changes").assertIsDisplayed()
        capture("share_window_behind")
    }

    @Test
    fun aListNotOut_sendsItsPicture_andIsCountedApart() {
        show(long, notOut)
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).assertDoesNotExist()
        composeRule.onNodeWithText("Everyone will be able to see this list and your name.").assertIsDisplayed()
        capture("share_window_not_out")

        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).performClick()

        assertEquals(listOf("share.image", "share.image.unpublished"), usage.counted)
    }

    @Test
    fun publishAndGetALink_onlyOpensThePublishWindow() {
        show(long, notOut)
        composeRule.onNodeWithTag(ShareTestTags.PUBLISH).performClick()
        assertEquals(listOf("done", "publish"), told)
        assertEquals(listOf("share.publish"), usage.counted)
    }

    @Test
    fun tooFewCardsToPublish_leaveOnlyThePicture() {
        show(board(listOf(2)), ShareBeside.NotOut(onPublish = null))
        composeRule.onNodeWithTag(ShareTestTags.PUBLISH).assertDoesNotExist()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).assertIsEnabled()
    }

    @Test
    fun theShortPicture_isAChoice_andMovesNothing() {
        show(published, theList)
        val before = heightOfSheet()
        composeRule.onNodeWithTag(ShareTestTags.SHORT).performClick()
        waitForThePicture()
        composeRule.onNodeWithTag(ShareTestTags.SHORT).assertIsSelected()
        assertEquals(before, heightOfSheet())
        capture("share_window_short")
    }

    @Test
    fun upToFortyCards_areAlwaysWhole_withNoChoice() {
        show(board(listOf(4, 10, 18, 5, 3)).copy(publishedId = "pub-1"), theList)
        composeRule.onNodeWithTag(ShareTestTags.WHOLE_LIST).assertDoesNotExist()
        capture("share_window_forty")
    }

    @Test
    fun moreThanSixHundred_areOnlyShort() {
        show(board(listOf(301, 300)).copy(publishedId = "pub-1"), theList)
        composeRule.onNodeWithTag(ShareTestTags.WHOLE_LIST).assertDoesNotExist()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).assertIsEnabled()
    }

    @Test
    fun thePicture_opensOnTheWholeScreen_andCloses() {
        show(published, theList)
        for (opens in listOf(ShareTestTags.PREVIEW, ShareTestTags.WHOLE_SCREEN)) {
            composeRule.onNodeWithTag(opens).performClick()
            composeRule.onNodeWithTag(TierDetailTestTags.PICTURE_VIEWER).assertIsDisplayed()
            if (opens == ShareTestTags.WHOLE_SCREEN) capture("share_window_full_screen")
            composeRule.onNodeWithTag(TierDetailTestTags.PICTURE_CLOSE).performClick()
            composeRule.onNodeWithTag(TierDetailTestTags.PICTURE_VIEWER).assertDoesNotExist()
            composeRule.onNodeWithTag(ShareTestTags.SHEET).assertIsDisplayed()
        }
    }

    @Test
    fun somebodyElsesRows_areSentWithTheListsAddress_notAsMine() {
        show(published, theList, mine = false)
        composeRule.onNodeWithText("Share this list").assertIsDisplayed()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).performClick()

        val chooser = shadowOf(context as Application).nextStartedActivity

        @Suppress("DEPRECATION")
        val sent = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!.getStringExtra(Intent.EXTRA_TEXT)
        assertEquals("Films and series I've seen — ranked in TierYourLife\nhttps://tieryourlife.com/l/pub-1", sent)
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun on360_theLongestPicture_standsInTheMiddle() {
        show(board(listOf(26, 36, 109, 73, 23)).copy(publishedId = "pub-1"), theList)
        assertBeside()
        capture("share_window_360_267")
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun on360_aWidePicture_makesRoomForTheButton_whichStaysWhereItIs() {
        show(published, theList)
        assertBeside()
        capture("share_window_360_107")
        val before = bounds(ShareTestTags.WHOLE_SCREEN)
        composeRule.onNodeWithTag(ShareTestTags.SHORT).performClick()
        waitForThePicture()
        assertBeside()
        assertEquals(before, bounds(ShareTestTags.WHOLE_SCREEN))
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun on360_thirtyCards() {
        show(board(listOf(4, 9, 8, 5, 4)).copy(publishedId = "pub-1"), theList)
        assertBeside()
        capture("share_window_360_30")
    }

    @Test
    fun whileItIsDrawn_theProgressStandsInTheLine_andNothingMoves() {
        coversOfTheFirst(60)
        show(published, theList, drawn = false)
        composeRule.waitUntil(WAIT_MS) { composeRule.onAllNodes(hasTestTag(ShareTestTags.PROGRESS)).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("Drawing the picture… 60 of 107").waitFor()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).assertIsNotEnabled()
        composeRule.onNodeWithTag(ShareTestTags.WHOLE_SCREEN).assertIsNotEnabled()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).assertIsEnabled()
        // The preview follows the count by a moment.
        repeat(5) {
            composeRule.mainClock.advanceTimeBy(200)
            Thread.sleep(100)
            composeRule.waitForIdle()
        }
        capture("share_window_drawing")
    }

    @Test
    fun dark() {
        show(published, theList, dark = true)
        capture("share_window_dark")
    }

    @Test
    fun notOut_inTheDark() {
        show(long, notOut, dark = true)
        capture("share_window_not_out_dark")
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 1.3f)
    fun onTheSmallestPhone_inLargeType_bothButtonsAreSeenAtOnce() {
        show(long, notOut)
        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).assertIsDisplayed()
        composeRule.onNodeWithTag(ShareTestTags.PUBLISH).assertIsDisplayed()
        capture("share_window_320_ru_large_not_out")
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 1.3f)
    fun aPublishedOne_onTheSmallestPhone_inLargeType() {
        show(published, theList)
        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).assertIsDisplayed()
        composeRule.onNodeWithTag(ShareTestTags.SHARE_LINK).assertIsDisplayed()
        assertBeside()
        capture("share_window_320_ru_large")
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-w320dp-h640dp-xhdpi")
    fun inArabic() {
        // The app's manifest says so; without it a window of its own stays left to right.
        context.applicationInfo.flags = context.applicationInfo.flags or ApplicationInfo.FLAG_SUPPORTS_RTL
        show(published, theList, direction = LayoutDirection.Rtl)
        assertBeside(toTheLeft = true)
        capture("share_window_ar")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun onATablet_itStandsInTheMiddle_andAllOfItIsSeen() {
        show(published, theList, shape = WindowShape.Wide)
        val picture = composeRule.onNodeWithTag(ShareTestTags.PREVIEW).fetchSemanticsNode().size.height
        assertTrue("picture $picture", picture >= 200)
        listOf(ShareTestTags.SHARE_IMAGE, ShareTestTags.SHARE_LINK, ShareTestTags.LINE).forEach { composeRule.onNodeWithTag(it).assertIsDisplayed() }
        capture("share_window_tablet")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-mdpi")
    fun onAPhoneHeldSideways_allOfItIsReached() {
        show(published, theList, shape = WindowShape.Wide)
        capture("share_window_sideways")
        composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).performScrollTo().assertIsDisplayed()
    }

    /** The button's circle level with the picture's top, and eight at least between them. */
    private fun assertBeside(toTheLeft: Boolean = false) {
        val picture = bounds(ShareTestTags.PREVIEW)
        val circle = bounds(ShareTestTags.WHOLE_SCREEN)
        val between = if (toTheLeft) picture.left - circle.right else circle.left - picture.right
        assertTrue("$picture $circle", between >= 8.dp - 1.dp)
        assertEquals(picture.top.value, circle.top.value, 1f)
    }

    private fun bounds(tag: String) = composeRule.onNodeWithTag(tag).getBoundsInRoot()

    private fun heightOfSheet() = composeRule.onNodeWithTag(ShareTestTags.SHEET).fetchSemanticsNode().size.height

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.waitFor() =
        composeRule.waitUntil(WAIT_MS) { runCatching { assertExists() }.isSuccess }

    private fun waitForThePicture() = composeRule.waitUntil(WAIT_MS) {
        runCatching { composeRule.onNodeWithTag(ShareTestTags.SHARE_IMAGE).assertIsEnabled() }.isSuccess
    }

    private fun coversOfTheFirst(count: Int) {
        val answer = Interceptor { chain ->
            val at = chain.request.data.toString().substringAfterLast('/').toInt()
            if (at > count) awaitCancellation()
            SuccessResult(cover(at).asImage(), chain.request, DataSource.DISK)
        }
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(context).components { add(answer) }.build())
    }

    private fun cover(at: Int) = Bitmap.createBitmap(132, 198, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.HSVToColor(floatArrayOf(at * 37f % 360, .5f, .7f))) }

    private fun show(list: TierList, beside: ShareBeside, dark: Boolean = false, drawn: Boolean = true, direction: LayoutDirection = LayoutDirection.Ltr, shape: WindowShape = WindowShape.Narrow, mine: Boolean = true) {
        composeRule.setContent {
            TierYourLifeTheme(darkTheme = dark) {
                if (drawn) AlreadyDrawn(list)
                CompositionLocalProvider(LocalUsage provides usage, LocalLayoutDirection provides direction, LocalWindowShape provides shape) { ShareWindow(list, beside, onDone = { told += "done" }, ownName = "Mia", mine = mine) }
            }
        }
        if (drawn) waitForThePicture()
    }

    /** Both pictures drawn a moment ago: the provider that lends the file out is the app's, and this module has none. */
    @Composable
    private fun AlreadyDrawn(list: TierList) {
        val names = LocalBoardLayoutMemory.current.namesOnCards
        val resources = LocalResources.current
        remember(list) {
            val words = pictureWords(resources, list, "Mia")
            fun keep(whole: Boolean, picture: Bitmap) {
                val file = File(context.cacheDir, "drawn-$whole.png")
                file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
                SharedPictures.keep(PictureKey(list, whole, names, words.byLine, words.footer).digest(), KeptPicture(Uri.fromFile(file), file))
            }
            val cards = list.tiers.flatMap { it.items }
            if (cards.size <= WholeLayout.MOST_CARDS) {
                keep(true, WholePicture(list, words, names).apply { cells.forEach { put(it, cover(it.item.id.toInt())) } }.bitmap)
            }
            keep(false, BoardPicture.render(list, words, cards.associate { it.id to cover(it.id.toInt()) }, names))
            cards.size
        }
    }

    private fun board(sizes: List<Int>): TierList {
        var id = 0L
        val colours = listOf("#F1948C", "#E8A76A", "#D6C15C", "#82C495", "#85B7DC")
        val tiers = sizes.mapIndexed { i, n ->
            Tier(i + 1L, "SABCD"[i].toString(), "#B03A32", colours[i], List(n) { TierItem(++id, "Card $id", "https://img.test/$id") })
        }
        return TierList(1, "Films and series I've seen", tiers)
    }

    private fun capture(name: String) = captureScreenRoboImage(
        "src/test/screenshots/$name.png",
        roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01F)),
    )

    private companion object {
        const val WAIT_MS = 15_000L
    }
}
