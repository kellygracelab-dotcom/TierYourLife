package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.SiteModule
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptRankingLink
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptRankingLinks
import com.artiuillab.tieryourlife.feature.community.data.remote.api.RankingLinksApi
import com.artiuillab.tieryourlife.feature.community.domain.model.LinkTurnedOff
import com.artiuillab.tieryourlife.feature.community.domain.model.NoSuchLink
import com.artiuillab.tieryourlife.feature.community.domain.model.SharedRanking
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SiteSharedRankingsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val accounts = FakeAccountRepository(Account.Guest)
    private val kept by lazy { KeptRankingLinks(folder.root.resolve("links.json")) }
    private val asked = mutableListOf<String>()
    private var status = 200
    private var body = answer()

    private val links by lazy {
        val client = OkHttpClient.Builder().addInterceptor {
            asked += it.request().url.encodedPath
            Response.Builder().request(it.request()).protocol(Protocol.HTTP_1_1).code(status).message("-")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        SiteSharedRankings(SiteModule.siteRetrofit("https://site.test/", client).create(RankingLinksApi::class.java), kept, accounts)
    }

    private fun answer(rest: String = "") =
        """{"code":"abc","listId":"list","listAvailable":true,"createdAt":5,"snapshot":{"title":"Pizza","authorName":"Ann","category":"food",
        "tiers":[{"label":"Love","colorLight":"#111111","colorDark":"#EEEEEE"},{"label":"Fine","colorLight":"#111111","colorDark":"#EEEEEE"}],
        "items":[{"title":"A"},{"title":"B"},{"title":"C"},{"title":"Mine"}]},"rows":[[1,0],[]],"poolOrder":[3]$rest}"""

    private suspend fun opened(): SharedRanking = links.open("abc").getOrThrow()

    @Test
    fun aPlacing_isReadAsItWasSent() = runTest {
        val ranking = opened()
        assertEquals(listOf("/api/rank/abc"), asked)
        assertEquals("Pizza", ranking.list.summary.title)
        assertEquals("Ann", ranking.author)
        assertEquals(listOf(listOf(1, 0), emptyList()), ranking.rows)
        assertEquals("one the answer leaves out is still shown", listOf(3, 2), ranking.pool)
        assertTrue(ranking.listAvailable)
        assertFalse(ranking.hasOwnCards || ranking.mine)
    }

    @Test
    fun theLanguageOfTheList_isSaidWhenTheSiteKnowsIt() = runTest {
        assertNull(opened().list.language)
        body = answer().replace(""""title":"Pizza"""", """"title":"پیتزا","language":"fa"""")
        assertEquals("fa", opened().list.language)
    }

    @Test
    fun cardsOfTheirOwn_andAListWithoutAnAuthor() = runTest {
        body = answer(""","ownCards":1""").replace(""""authorName":"Ann"""", """"editorial":true""")
        val ranking = opened()
        assertTrue(ranking.hasOwnCards)
        assertNull(ranking.author)
    }

    @Test
    fun aCardNamedTwiceOrNotThere_isShownOnce() = runTest {
        body = answer().replace(""""rows":[[1,0],[]]""", """"rows":[[1,0,9],[0,-1]]""")
        val ranking = opened()
        assertEquals(listOf(listOf(1, 0), emptyList()), ranking.rows)
        assertEquals(listOf(3, 2), ranking.pool)
    }

    @Test
    fun theServerKnowsAnAccountsOwn() = runTest {
        body = answer(""","yours":true""")
        assertTrue(opened().mine)
    }

    @Test
    fun aGuestKnowsTheirOwnByWhatIsKeptHere() = runTest {
        kept.keep(KeptRankingLink(listId = "list", owner = null, code = "abc", claimToken = "token"))
        assertTrue(opened().mine)
        accounts.accounts.value = Account.SignedIn(email = null, photoUrl = null, uid = "ann")
        assertTrue("not claimed yet", opened().mine)
        kept.keep(KeptRankingLink(listId = "list", owner = null, code = "other", claimToken = "token"))
        assertFalse(opened().mine)
    }

    @Test
    fun aLinkThatIsOff_namesItsListWhileItIsThere() = runTest {
        status = 410
        body = """{"code":"LINK_OFF","listId":"list"}"""
        assertEquals("list", (links.open("abc").exceptionOrNull() as LinkTurnedOff).listId)
        body = """{"code":"LINK_OFF"}"""
        assertNull((links.open("abc").exceptionOrNull() as LinkTurnedOff).listId)
    }

    @Test
    fun onlyAnAnswerThatNothingIsThere_saysSo() = runTest {
        status = 404
        body = """{"code":"NOT_FOUND"}"""
        assertTrue(links.open("abc").exceptionOrNull() is NoSuchLink)
        status = 503
        body = "{}"
        val failure = links.open("abc").exceptionOrNull()
        assertFalse(failure is NoSuchLink || failure is LinkTurnedOff)
    }
}
