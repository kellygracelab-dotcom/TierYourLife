package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.SiteModule
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptOwnCards
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptRankingLink
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptRankingLinks
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.RankingLinksApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.SharedCardsApi
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.SharedCardDto
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefusal
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkRefused
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SiteRankingLinksTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val ann = Account.SignedIn(email = null, photoUrl = null, uid = "ann")
    private val accounts = FakeAccountRepository(Account.Guest)
    private val calls = mutableListOf<String>()
    private val bodies = mutableListOf<String>()

    /** What the next call of that kind is answered with, once; then all goes well again. */
    private val refusals = mutableMapOf<String, ArrayDeque<Pair<Int, String>>>()
    private var made = 0
    private var revision = 0

    private val kept by lazy { KeptRankingLinks(folder.root.resolve("links.json")) }
    private val links by lazy {
        val client = OkHttpClient.Builder().addInterceptor { answer(it.request()) }.build()
        val retrofit = SiteModule.siteRetrofit("https://site.test/", client)
        SiteRankingLinks(
            retrofit.create(RankingLinksApi::class.java), retrofit.create(SharedCardsApi::class.java), retrofit.create(CommunityApi::class.java),
            Uploaded, kept, accounts, boards,
        )
    }

    private var copies = emptyList<TierList>()
    private val boards = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(TierRepository::class.java)) { _, method, _ ->
        check(method.name == "getCopiesOf") { method.name }
        copies
    } as TierRepository

    private object Uploaded : OwnPictures {
        override fun pictureIdOf(imageUrl: String?) = imageUrl?.takeIf { it.startsWith("file:") }?.substringAfterLast('/')
        override suspend fun sendNow(pictureIds: List<String>) = pictureIds.toSet()
    }

    private fun answer(request: Request): Response {
        val call = "${request.method} ${request.url.encodedPath.removePrefix("/")}"
        if (request.method != "GET") {
            calls += call
            bodies += Buffer().also { request.body?.writeTo(it) }.readUtf8()
        }
        val (code, body) = refusals[call]?.removeFirstOrNull() ?: (200 to allWell(request))
        return Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("-")
            .body(body.toResponseBody("application/json".toMediaType())).build()
    }

    /** What the account has on the site, as code to list. */
    private val onTheSite = mutableListOf<Pair<String, String>>()

    private fun allWell(request: Request): String = when (request.method) {
        "GET" -> if (request.url.encodedPath == "/api/me/rankings") {
            onTheSite.joinToString(",", """{"more":false,"rankings":[""", "]}") { (code, list) -> """{"code":"$code","listId":"$list","title":"-"}""" }
        } else {
            """{"id":"list","title":"Pizza","authorName":"Ann","updatedAt":7,
            "tiers":[{"label":"Love","colorLight":"#111111","colorDark":"#EEEEEE"}],"items":[{"title":"A"},{"title":"B"}]}"""
        }
        "POST" -> """{"code":"code${++made}","claimToken":"token$made"}"""
        "PUT" -> """{"revision":${++revision}}"""
        else -> "{}"
    }

    private fun refuse(call: String, status: Int, code: String, more: String = "") {
        refusals.getOrPut(call) { ArrayDeque() } += status to """{"code":"$code"$more}"""
    }

    private val board = TierList(
        1, "Pizza",
        listOf(
            Tier(1, "Love", "#111111", "#EEEEEE", listOf(TierItem(1, "A", null, sourceIndex = 0))),
            Tier(2, "Pool", "#111111", "#EEEEEE", listOf(TierItem(2, "B", null, sourceIndex = 1)), isPool = true),
        ),
        originVersion = 7,
    )
    private val withPhoto = board.copy(
        tiers = board.tiers.map { if (it.isPool) it else it.copy(items = it.items + TierItem(3, "", "file:///me/photo", uid = "mine")) },
    )

    private val draft = PlacingVersion.Draft()
    private val draftBesideCopy = PlacingVersion.Draft(besideCopy = true)
    private val copy = PlacingVersion.Copy("copy")

    private suspend fun shared(what: TierList = board, from: PlacingVersion = draft) = links.share(what, "list", from).getOrThrow()
    private suspend fun refusalOf(what: TierList = board) = (links.share(what, "list", draft).exceptionOrNull() as RankingLinkRefused).reason

    @Test
    fun sharingAgain_changesTheSameLink() = runTest {
        assertFalse(links.has("list"))
        assertEquals("https://tieryourlife.com/r/code1", shared())
        assertTrue(links.has("list"))
        assertEquals("https://tieryourlife.com/r/code1", shared())

        assertEquals(listOf("POST api/rank", "PUT api/rank/code1"), calls)
        assertTrue(bodies.first(), """"listId":"list"""" in bodies.first())
        assertFalse(bodies.last(), "listId" in bodies.last())
        assertTrue(bodies.last(), """"version":7,"rows":[[0]],"poolOrder":[1]""" in bodies.last())
    }

    @Test
    fun aLinkThatIsOffOrNotTheirsAnyMore_givesWayToANewOne() = runTest {
        listOf(410 to "LINK_OFF", 404 to "NOT_FOUND", 403 to "NOT_YOURS").forEachIndexed { index, (status, code) ->
            shared()
            refuse("PUT api/rank/code${index + 1}", status, code)
            assertEquals("https://tieryourlife.com/r/code${index + 2}", shared())
        }
    }

    @Test
    fun aLinkMadeOnTheWebsite_isTheOneSharedHere() = runTest {
        accounts.accounts.value = ann
        onTheSite += listOf("other" to "another list", "site" to "list")
        assertEquals("https://tieryourlife.com/r/site", shared())
        assertEquals("https://tieryourlife.com/r/site", shared())
        assertEquals(listOf("PUT api/rank/site", "PUT api/rank/site"), calls)
        assertTrue(links.has("list"))
    }

    @Test
    fun turnedOffOnTheWebsite_theNextShareMakesANewOne() = runTest {
        accounts.accounts.value = ann
        shared()
        refuse("PUT api/rank/code1", 410, "LINK_OFF")
        assertEquals("https://tieryourlife.com/r/code2", shared())
    }

    @Test
    fun turnedOffAndMadeAnewOnTheWebsite_theNewOneIsShared() = runTest {
        accounts.accounts.value = ann
        shared()
        onTheSite += listOf("code1" to "list", "anew" to "list")
        refuse("PUT api/rank/code1", 410, "LINK_OFF")
        assertEquals("https://tieryourlife.com/r/anew", shared())
        assertEquals(listOf("POST api/rank", "PUT api/rank/code1", "PUT api/rank/anew"), calls)
    }

    @Test
    fun withoutWordFromTheWebsite_noSecondLinkIsMade() = runTest {
        accounts.accounts.value = ann
        refuse("GET api/me/rankings", 503, "UNAVAILABLE")
        assertEquals(RankingLinkRefusal.Failed, refusalOf())
        assertTrue(calls.isEmpty())
    }

    @Test
    fun cardsOfOnesOwn_goToTheLinkMadeOnTheWebsite() = runTest {
        accounts.accounts.value = ann
        onTheSite += "site" to "list"
        shared(withPhoto)
        assertEquals(listOf("PUT lists/list/shared-cards/mine", "PUT api/rank/site"), calls)
        assertTrue(bodies.last(), """"ownCards":{"revision":1,"keys":["mine"]}""" in bodies.last())
    }

    @Test
    fun aRefusalThatPasses_neverCostsTheLinkItsAddress() = runTest {
        shared()
        refuse("PUT api/rank/code1", 503, "UNAVAILABLE")
        assertEquals(RankingLinkRefusal.Failed, refusalOf())
        assertEquals("https://tieryourlife.com/r/code1", shared())
    }

    @Test
    fun askedToWait_itWaitsOnce() = runTest {
        refuse("POST api/rank", 429, "BUSY")
        shared()
        assertEquals(listOf("POST api/rank", "POST api/rank"), calls)

        repeat(2) { refuse("PUT api/rank/code1", 429, "BUSY") }
        assertEquals(RankingLinkRefusal.Failed, refusalOf())
    }

    @Test
    fun aGuestsLink_isClaimedByTheAccountTheySignInTo() = runTest {
        shared()
        accounts.accounts.value = ann
        assertTrue(links.has("list"))
        assertEquals("https://tieryourlife.com/r/code1", shared())

        assertEquals(listOf("POST api/rank", "PATCH api/rank/code1", "PUT api/rank/code1"), calls)
        assertEquals("""{"claimToken":"token1"}""", bodies[1])
        with(kept.read("list", "ann")!!) { assertEquals(Triple("ann", "code1", null), Triple(owner, code, claimToken)) }
        assertNull(kept.read("list", null))
    }

    @Test
    fun aGuestsLinkAnotherAccountHas_isLeft_andThisOneMakesItsOwn() = runTest {
        shared()
        accounts.accounts.value = ann
        refuse("PATCH api/rank/code1", 409, "CLAIMED")
        assertEquals("https://tieryourlife.com/r/code2", shared())
        assertNull("an account needs no token", kept.read("list", "ann")!!.claimToken)
    }

    @Test
    fun onesOwnCards_areKeptFirst_thenTheLinkNamesThem() = runTest {
        accounts.accounts.value = ann
        shared(withPhoto)

        assertEquals(listOf("PUT lists/list/shared-cards/mine", "POST api/rank"), calls)
        assertEquals("""{"addedCards":[{"key":"mine","pictureId":"photo"}]}""", bodies.first())
        assertTrue(bodies.last(), """"rows":[[0,2]]""" in bodies.last() && """"ownCards":{"revision":1,"keys":["mine"]}""" in bodies.last())
    }

    @Test
    fun ownCardsReplacedInBetween_areKeptOnceMore_andTheLinkNamesTheNewOnes() = runTest {
        accounts.accounts.value = ann
        refuse("POST api/rank", 409, "OWN_CARDS_GONE")
        shared(withPhoto)
        assertEquals(listOf("PUT lists/list/shared-cards/mine", "POST api/rank", "PUT lists/list/shared-cards/mine", "POST api/rank"), calls)
        assertTrue(bodies.last(), """"revision":2""" in bodies.last())

        repeat(2) { refuse("PUT api/rank/code1", 409, "OWN_CARDS_GONE") }
        assertEquals("no more than once", RankingLinkRefusal.Failed, refusalOf(withPhoto))
    }

    @Test
    fun aGuestWithOwnCards_isAskedToSignIn_andNothingIsSent() = runTest {
        assertEquals(RankingLinkRefusal.SignInForOwnCards, refusalOf(withPhoto))
        assertTrue(calls.isEmpty())
    }

    @Test
    fun aPhotographRefused_makesNoLink() = runTest {
        accounts.accounts.value = ann
        refuse("PUT lists/list/shared-cards/mine", 422, "PICTURE_REFUSED")
        assertEquals(RankingLinkRefusal.AsPublishing(PublishError.PictureRefused), refusalOf(withPhoto))
        assertFalse(links.has("list"))
    }

    @Test
    fun aCopyOfAnOlderVersion_isNotSent() = runTest {
        assertEquals(RankingLinkRefusal.ListChanged, refusalOf(board.copy(originVersion = 6)))
        assertTrue(calls.isEmpty())
    }

    @Test
    fun theSitesRefusals_haveTheirReasons() = runTest {
        listOf(
            Triple(409, "LIST_CHANGED", RankingLinkRefusal.ListChanged),
            Triple(409, "LIST_GONE", RankingLinkRefusal.AsPublishing(PublishError.OriginalGone)),
            Triple(503, "DAILY_CEILING", RankingLinkRefusal.Limit),
            Triple(429, "TOO_MANY", RankingLinkRefusal.Limit),
            Triple(404, "NOT_FOUND", RankingLinkRefusal.AsPublishing(PublishError.OriginalGone)),
            Triple(400, "INVALID", RankingLinkRefusal.Failed),
            Triple(401, "APP_UNVERIFIED", RankingLinkRefusal.Failed),
        ).forEach { (status, code, reason) ->
            refuse("POST api/rank", status, code)
            assertEquals(code, reason, refusalOf())
        }
    }

    @Test
    fun turnedOff_theLinkIsForgotten_andTheNextIsNew() = runTest {
        shared()
        links.turnOff("list").getOrThrow()
        assertEquals("DELETE api/rank/code1", calls.last())
        assertEquals("""{"claimToken":"token1"}""", bodies.last())
        assertFalse(links.has("list"))
        assertEquals("https://tieryourlife.com/r/code2", shared())
    }

    @Test
    fun notTurnedOff_theLinkStaysKnown_butOneAlreadyGoneIsOff() = runTest {
        shared()
        refuse("DELETE api/rank/code1", 503, "UNAVAILABLE")
        assertTrue(links.turnOff("list").isFailure)
        assertTrue(links.has("list"))
        refuse("DELETE api/rank/code1", 410, "LINK_OFF")
        assertTrue(links.turnOff("list").isSuccess)
        assertFalse(links.has("list"))
    }

    @Test
    fun theLinksOutliveTheApp_eachPersonsApart() = runTest {
        accounts.accounts.value = ann
        shared()
        accounts.accounts.value = Account.Guest
        assertFalse(links.has("list"))
        assertEquals("code1", KeptRankingLinks(folder.root.resolve("links.json")).read("list", "ann")!!.code)
    }

    private fun TierList.returned() = copy(
        tiers = tiers.map { tier -> tier.copy(items = if (tier.isPool) tiers.flatMap { it.items } else emptyList()) },
    )

    private fun TierList.allLoved() = copy(
        tiers = tiers.map { tier -> tier.copy(items = if (tier.isPool) emptyList() else tiers.flatMap { it.items }) },
    )

    @Test
    fun aLaterChange_goesToTheLinkThereIs_andNoneIsMadeForIt() = runTest {
        links.refresh(board, "list", draft).getOrThrow()
        assertTrue("no link, nothing to say", calls.isEmpty())

        shared()
        links.refresh(board.allLoved(), "list", draft).getOrThrow()
        assertEquals(listOf("POST api/rank", "PUT api/rank/code1"), calls)
        assertTrue(bodies.last(), """"rows":[[0,1]]""" in bodies.last())
    }

    @Test
    fun whatTheLinkSaysAlready_isNotSentAgain_andIsNoLongerUnsent() = runTest {
        shared()
        links.noteUnsent("list", draft)
        assertTrue(links.hasUnsent("list", draft))
        links.refresh(board, "list", draft).getOrThrow()
        assertEquals(listOf("POST api/rank"), calls)
        assertFalse(links.hasUnsent("list", draft))
    }

    @Test
    fun anEmptiedBoard_leavesTheLinkAsItWas() = runTest {
        shared()
        links.refresh(board.returned(), "list", draft).getOrThrow()
        assertEquals(listOf("POST api/rank"), calls)
        assertTrue(links.has("list"))
    }

    @Test
    fun aChangeThatDidNotGo_staysUnsent_andTheLinkKnown() = runTest {
        shared()
        links.noteUnsent("list", draft)
        refuse("PUT api/rank/code1", 503, "UNAVAILABLE")
        assertTrue(links.refresh(board.allLoved(), "list", draft).isFailure)
        assertTrue(links.hasUnsent("list", draft))
        assertTrue(links.has("list"))
    }

    @Test
    fun aLinkThatIsGone_isForgotten_andNoNewOneIsMade() = runTest {
        shared()
        refuse("PUT api/rank/code1", 410, "LINK_OFF")
        links.refresh(board.allLoved(), "list", draft).getOrThrow()
        assertFalse(links.has("list"))
        assertEquals(1, calls.count { it.startsWith("POST") })
    }

    @Test
    fun aNewCardOfOnesOwn_waitsForAPress() = runTest {
        accounts.accounts.value = ann
        shared()
        links.refresh(withPhoto, "list", draft).getOrThrow()
        assertEquals("the photograph was not agreed to", listOf("POST api/rank"), calls)

        shared(withPhoto)
        assertTrue("PUT lists/list/shared-cards/mine" in calls)
    }

    @Test
    fun aCardAlreadySent_movesAndLeavesByItself_withNoNewKeepingOfAMove() = runTest {
        accounts.accounts.value = ann
        shared(withPhoto)
        calls.clear()

        links.refresh(withPhoto.allLoved(), "list", draft).getOrThrow()
        assertEquals(listOf("PUT api/rank/code1"), calls)
        assertTrue(bodies.last(), """"revision":1,"keys":["mine"]""" in bodies.last())

        links.refresh(board, "list", draft).getOrThrow()
        assertEquals("PUT api/rank/code1", calls.last())
        assertFalse(bodies.last(), "mine" in bodies.last())
    }

    private fun TierList.withSecondPhoto() = copy(
        tiers = tiers.map { if (it.isPool) it else it.copy(items = it.items + TierItem(4, "", "file:///me/second", uid = "second")) },
    )

    @Test
    fun someOfTheCardsTakenOff_areLeftOut_underTheSameKeeping_andOnePutBackWaitsForAPress() = runTest {
        accounts.accounts.value = ann
        shared(withPhoto.withSecondPhoto())
        calls.clear()

        links.refresh(withPhoto, "list", draft).getOrThrow()
        assertTrue(bodies.last(), """"ownCards":{"revision":1,"keys":["mine"]}""" in bodies.last())
        links.refresh(withPhoto.withSecondPhoto(), "list", draft).getOrThrow()
        assertEquals("without a press no card is kept anew", listOf("PUT api/rank/code1"), calls)
    }

    @Test
    fun cardsGoneFromTheServer_areNotKeptAgainWithoutAPress() = runTest {
        accounts.accounts.value = ann
        shared(withPhoto)
        calls.clear()
        refuse("PUT api/rank/code1", 409, "OWN_CARDS_GONE")

        links.refresh(withPhoto.allLoved(), "list", draft).getOrThrow()
        assertEquals(listOf("PUT api/rank/code1", "PUT api/rank/code1"), calls)
        assertTrue(bodies.last(), """"rows":[[0,1]]""" in bodies.last() && "ownCards" !in bodies.last())
        assertTrue(bodies.last(), """"knownRevision":null""" in bodies.last())
        assertFalse(links.hasUnsent("list", draft))
    }

    private fun keptElsewhere(revision: Int, vararg keys: String) =
        refuse("PUT api/rank/code1", 409, "OWN_CARDS_GONE", ""","ownCards":{"revision":$revision,"keys":[${keys.joinToString(",") { "\"$it\"" }}]}""")

    @Test
    fun cardsSharedFromAnotherDeviceSince_goUnderThatKeeping_andTheNextPressKeepsThemAnew() = runTest {
        accounts.accounts.value = ann
        shared(withPhoto.withSecondPhoto())
        assertFalse("a press replaces them whole", "knownRevision" in bodies.last())
        calls.clear()
        keptElsewhere(9, "unknown here", "second")

        links.refresh(withPhoto.withSecondPhoto().allLoved(), "list", draft).getOrThrow()
        assertEquals(listOf("PUT api/rank/code1", "PUT api/rank/code1"), calls)
        assertTrue(bodies[bodies.lastIndex - 1], """"knownRevision":1""" in bodies[bodies.lastIndex - 1])
        assertTrue(bodies.last(), """"rows":[[0,2,1]]""" in bodies.last() && """"knownRevision":9""" in bodies.last())
        assertTrue(bodies.last(), """"ownCards":{"revision":9,"keys":["second"]}""" in bodies.last())

        calls.clear()
        links.refresh(withPhoto.withSecondPhoto().allLoved(), "list", draft).getOrThrow()
        assertTrue("it says so already", calls.isEmpty())
        shared(withPhoto.withSecondPhoto())
        assertEquals(listOf("PUT lists/list/shared-cards/mine", "PUT api/rank/code1"), calls)
    }

    @Test
    fun cardsAddedToTheLinkOnTheWebsite_stayWhenThisDeviceMovesThem() = runTest {
        accounts.accounts.value = ann
        shared()
        keptElsewhere(4, "mine")
        links.refresh(withPhoto.allLoved(), "list", draft).getOrThrow()
        assertTrue(bodies[bodies.lastIndex - 1], """"knownRevision":null""" in bodies[bodies.lastIndex - 1])
        assertTrue(bodies.last(), """"ownCards":{"revision":4,"keys":["mine"]}""" in bodies.last() && """"knownRevision":4""" in bodies.last())
    }

    @Test
    fun cardsKeptElsewhereTwiceOver_waitForTheNextTime_underTheLatestKeeping() = runTest {
        accounts.accounts.value = ann
        shared(withPhoto)
        calls.clear()
        keptElsewhere(9, "mine")
        keptElsewhere(10, "mine")
        assertTrue(links.refresh(withPhoto.allLoved(), "list", draft).isFailure)
        assertEquals(List(2) { "PUT api/rank/code1" }, calls)
        assertTrue(links.hasUnsent("list", draft))

        links.refresh(withPhoto.allLoved(), "list", draft).getOrThrow()
        assertTrue(bodies.last(), """"ownCards":{"revision":10,"keys":["mine"]}""" in bodies.last() && """"knownRevision":10""" in bodies.last())
        assertFalse(links.hasUnsent("list", draft))
    }

    @Test
    fun cardsKeptElsewhere_noneOfThemHere_leaveTheLink() = runTest {
        accounts.accounts.value = ann
        shared(withPhoto)
        calls.clear()
        keptElsewhere(11, "of another board")
        links.refresh(withPhoto.allLoved(), "list", draft).getOrThrow()
        assertEquals(List(2) { "PUT api/rank/code1" }, calls)
        assertTrue(bodies.last(), "ownCards" !in bodies.last() && """"knownRevision":11""" in bodies.last())
    }

    @Test
    fun aCardNamedAnewBySaving_isTheSameCardToTheLink() = runTest {
        accounts.accounts.value = ann
        fun named(uid: String) = withPhoto.copy(
            tiers = withPhoto.tiers.map { tier -> tier.copy(items = tier.items.map { if (it.sourceIndex == null) it.copy(uid = uid) else it }) },
        )
        fun TierList.own() = tiers.flatMap { it.items }.single { it.sourceIndex == null }
        val page = named("")
        val saved = named("saved")
        shared(page)
        links.renamed("list", page.own(), saved.own())
        calls.clear()

        links.refresh(saved.allLoved(), "list", draft).getOrThrow()
        assertEquals(listOf("PUT api/rank/code1"), calls)
        assertTrue(bodies.last(), """"keys":["card3"]""" in bodies.last())
    }

    private fun withFound(uid: String) = board.copy(
        tiers = board.tiers.map { if (it.isPool) it else it.copy(items = it.items + TierItem(3, "The Matrix", "https://pictures.test/603", uid = uid)) },
    )

    /** A link made while the server took no ':' in a card's name, and the card went as `card3`. */
    private suspend fun sharedUnderTheFormerName() {
        accounts.accounts.value = ann
        val card = SharedCardDto("card3", "The Matrix", "https://pictures.test/603")
        kept.keep(KeptRankingLink("list", "ann", "code1", own = KeptOwnCards(5, listOf(card))))
    }

    @Test
    fun aCardFoundBySearch_isKeptUnderItsUid() = runTest {
        accounts.accounts.value = ann
        shared(withFound("tmdb:603"))
        assertTrue(bodies.first(), """"key":"tmdb:603"""" in bodies.first())
        assertTrue(bodies.last(), """"ownCards":{"revision":1,"keys":["tmdb:603"]}""" in bodies.last())
    }

    @Test
    fun aCardSentUnderItsFormerName_staysInTheLinkWhenMoved_andThePressNamesItAnew() = runTest {
        sharedUnderTheFormerName()
        repeat(2) { time ->
            val placed = withFound("tmdb:603").let { if (time == 0) it else it.allLoved() }
            links.refresh(placed, "list", draft).getOrThrow()
            assertTrue(bodies.last(), """"ownCards":{"revision":5,"keys":["card3"]}""" in bodies.last() && """"rows":[[0,""" in bodies.last())
        }
        assertEquals(List(2) { "PUT api/rank/code1" }, calls)
        calls.clear()

        shared(withFound("tmdb:603"))
        assertEquals(listOf("PUT lists/list/shared-cards/mine", "PUT api/rank/code1"), calls)
        assertTrue(bodies.last(), """"keys":["tmdb:603"]""" in bodies.last())
    }

    @Test
    fun aCardSentUnderItsFormerName_isFoundByItsUid_onceTheWebsiteKeptIt() = runTest {
        sharedUnderTheFormerName()
        keptElsewhere(6, "tmdb:603")
        links.refresh(withFound("tmdb:603"), "list", draft).getOrThrow()
        assertTrue(bodies.last(), """"ownCards":{"revision":6,"keys":["tmdb:603"]}""" in bodies.last() && """"knownRevision":6""" in bodies.last())
    }

    @Test
    fun anotherDevicesFormerName_isNoCardHere() = runTest {
        sharedUnderTheFormerName()
        keptElsewhere(6, "card3")
        kept.keep(kept.read("list", "ann")!!.copy(own = KeptOwnCards(5, emptyList())))
        links.refresh(withFound("tmdb:603"), "list", draft).getOrThrow()
        assertTrue(bodies.last(), "ownCards" !in bodies.last())
    }

    private fun found(uid: String) = TierItem(3, "The Matrix", "https://pictures.test/603", uid = uid)

    @Test
    fun aCardSentUnderItsFormerName_andNamedAnewBySaving_staysInTheLink() = runTest {
        sharedUnderTheFormerName()
        links.renamed("list", found("tmdb:603"), found("saved"))
        links.refresh(withFound("saved"), "list", draft).getOrThrow()
        assertTrue(bodies.last(), """"ownCards":{"revision":5,"keys":["card3"]}""" in bodies.last())
    }

    @Test
    fun aCardNamedAnewTwice_staysInTheLink() = runTest {
        accounts.accounts.value = ann
        shared(withFound("first"))
        links.renamed("list", found("first"), found("second"))
        links.renamed("list", found("second"), found("third"))
        links.refresh(withFound("third").allLoved(), "list", draft).getOrThrow()
        assertTrue(bodies.last(), """"ownCards":{"revision":1,"keys":["first"]}""" in bodies.last())
    }

    @Test
    fun madeFromTheCopy_itIsNotChangedByAnOldDraft_untilThatIsShared() = runTest {
        shared(from = copy)
        links.noteUnsent("list", draftBesideCopy)
        links.refresh(board.allLoved(), "list", draftBesideCopy).getOrThrow()
        assertEquals(listOf("POST api/rank"), calls)
        assertFalse(links.hasUnsent("list", copy))

        shared(board.allLoved(), from = draftBesideCopy)
        assertEquals(PlacingVersion.Draft(), links.sharedFrom("list"))
        calls.clear()
        links.refresh(board, "list", copy).getOrThrow()
        assertTrue("and now the copy is the one that waits for a press", calls.isEmpty())
    }

    @Test
    fun whatTheCopyDidNotSend_isNotSentByTheDraft_norByAnotherCopy() = runTest {
        shared(from = copy)
        links.noteUnsent("list", copy)
        listOf(draftBesideCopy, PlacingVersion.Copy("another")).forEach { assertFalse("$it", links.hasUnsent("list", it)) }
        assertTrue(links.hasUnsent("list", copy))
    }

    @Test
    fun aDraftThatWasSaved_isFollowedAsTheCopy_withWhatItHadNotSent() = runTest {
        shared()
        links.noteUnsent("list", draft)
        links.saved("list", draft, "copy")
        assertEquals(copy, links.sharedFrom("list"))
        assertTrue(links.hasUnsent("list", copy))
        links.refresh(board.allLoved(), "list", copy).getOrThrow()
        assertEquals("PUT api/rank/code1", calls.last())

        links.saved("list", draft, "another")
        assertEquals("a link to one copy is not moved by saving another", copy, links.sharedFrom("list"))
    }

    @Test
    fun aPressThatWasRefused_leavesTheVersionAsItWas() = runTest {
        shared(from = copy)
        refuse("PUT api/rank/code1", 503, "UNAVAILABLE")
        assertTrue(links.share(board.allLoved(), "list", draftBesideCopy).isFailure)
        assertEquals(copy, links.sharedFrom("list"))
    }

    @Test
    fun aLinkFromBeforeVersionsWereKept_isTheCopys_andTheDraftsOnlyWithNoCopy() = runTest {
        accounts.accounts.value = ann
        val former = KeptRankingLink("list", "ann", "code1")
        kept.keep(former)
        assertNull(links.sharedFrom("list"))
        links.refresh(board.allLoved(), "list", draftBesideCopy).getOrThrow()
        assertTrue(calls.isEmpty())
        links.refresh(board.allLoved(), "list", copy).getOrThrow()
        assertEquals(listOf("PUT api/rank/code1"), calls)
        assertEquals(copy, links.sharedFrom("list"))

        copies = listOf(TierList(1, "Films", emptyList(), uid = "copy", editedAt = 9), TierList(2, "Films", emptyList(), uid = "main", rankingOf = "list"))
        kept.keep(former)
        links.refresh(board, "list", copy).getOrThrow()
        assertFalse(links.follows("list", copy))
        assertEquals("of several copies it is the main one's", listOf("PUT api/rank/code1"), calls)
        links.refresh(board, "list", PlacingVersion.Copy("main")).getOrThrow()
        assertEquals(PlacingVersion.Copy("main"), links.sharedFrom("list"))

        kept.keep(former)
        links.refresh(board, "list", draft).getOrThrow()
        assertEquals(PlacingVersion.Draft(), links.sharedFrom("list"))
    }

    @Test
    fun aDraftBegunAnew_isNotTheOneThatWasShared() = runTest {
        val first = PlacingVersion.Draft("first")
        val second = PlacingVersion.Draft("second")
        shared(from = first)
        links.refresh(board.allLoved(), "list", second).getOrThrow()
        assertEquals(listOf("POST api/rank"), calls)
        links.saved("list", second, "copy")
        assertEquals(first, links.sharedFrom("list"))
        assertTrue(links.follows("list", first) && !links.follows("list", second))
    }

    @Test
    fun aLinkFromAnotherDevice_isKeptUpFromTheCopyOpenedHere_andOneKnownHereIsLeft() = runTest {
        links.adopt("list", "site", "copy")
        assertFalse("a guest has none elsewhere", links.has("list"))
        accounts.accounts.value = ann
        links.adopt("list", "site", "copy")
        links.adopt("list", "other", "another")
        links.refresh(board, "list", copy).getOrThrow()
        assertEquals(listOf("PUT api/rank/site"), calls)
        assertTrue(bodies.last(), """"knownRevision":null""" in bodies.last())
    }
}
